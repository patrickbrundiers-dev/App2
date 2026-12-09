// JNI-Brücke zu llama.cpp (ADR-034). Ein Modell, ein Kontext, eine Sequenz. Der KV-Cache wird zwischen
// Anfragen wiederverwendet: nur der Teil des Prompts, der sich geändert hat, wird neu berechnet.
#include <jni.h>
#include <android/log.h>
#include <dlfcn.h>
#include <atomic>
#include <string>
#include <vector>
#include <cstring>
#include "llama.h"
#include "ggml-backend.h"

#define LOG_TAG "VeraLlama"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct Session {
    llama_model *model = nullptr;
    llama_context *ctx = nullptr;
    const llama_vocab *vocab = nullptr;
    std::vector<llama_token> cached;   // Tokens, die gerade im KV-Cache stehen
    std::atomic<bool> cancel{false};
};

std::string g_cpu_variant;

// Beste CPU-Variante laden (die Release-Bibliotheken bringen mehrere mit, je nach ARM-Befehlssatz).
void load_cpu_backend() {
    if (!g_cpu_variant.empty()) return;
    static const char *variants[] = {
        "libggml-cpu-android_armv9.2_2.so", "libggml-cpu-android_armv9.2_1.so", "libggml-cpu-android_armv9.0_1.so",
        "libggml-cpu-android_armv8.6_1.so", "libggml-cpu-android_armv8.2_2.so", "libggml-cpu-android_armv8.2_1.so",
        "libggml-cpu-android_armv8.0_1.so",
    };
    int best_score = 0;
    const char *best = nullptr;
    for (const char *name : variants) {
        void *h = dlopen(name, RTLD_NOW | RTLD_LOCAL);
        if (!h) continue;
        using score_t = int (*)();
        auto score = reinterpret_cast<score_t>(dlsym(h, "ggml_backend_score"));
        int s = score ? score() : 0;
        LOGI("CPU-Variante %s: Bewertung %d", name, s);
        if (s > best_score) { best_score = s; best = name; }
        dlclose(h);
    }
    if (best && ggml_backend_load(best)) { g_cpu_variant = best; return; }
    LOGE("Keine passende CPU-Variante gefunden");
}

std::vector<llama_token> tokenize(const llama_vocab *vocab, const std::string &text) {
    int n = -llama_tokenize(vocab, text.c_str(), (int32_t) text.size(), nullptr, 0, true, true);
    std::vector<llama_token> out(n);
    if (llama_tokenize(vocab, text.c_str(), (int32_t) text.size(), out.data(), n, true, true) < 0) out.clear();
    return out;
}

std::string from_bytes(JNIEnv *env, jbyteArray a) {
    if (!a) return {};
    jsize n = env->GetArrayLength(a);
    std::string s(n, '\0');
    env->GetByteArrayRegion(a, 0, n, reinterpret_cast<jbyte *>(&s[0]));
    return s;
}

jbyteArray to_bytes(JNIEnv *env, const std::string &s) {
    jbyteArray a = env->NewByteArray((jsize) s.size());
    env->SetByteArrayRegion(a, 0, (jsize) s.size(), reinterpret_cast<const jbyte *>(s.data()));
    return a;
}

// Länge des vollständigen UTF-8-Anfangs (ohne angeschnittenes Zeichen am Ende).
size_t complete_utf8(const std::string &s) {
    size_t i = s.size();
    for (size_t back = 1; back <= 4 && back <= s.size(); ++back) {
        unsigned char c = (unsigned char) s[s.size() - back];
        if ((c & 0xC0) == 0x80) continue;           // Folgebyte
        size_t need = (c & 0x80) == 0 ? 1 : (c & 0xE0) == 0xC0 ? 2 : (c & 0xF0) == 0xE0 ? 3 : (c & 0xF8) == 0xF0 ? 4 : 1;
        return need > back ? s.size() - back : s.size();
    }
    return i;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_init(JNIEnv *env, jobject) {
    llama_backend_init();
    load_cpu_backend();
    return env->NewStringUTF(g_cpu_variant.empty() ? "keine" : g_cpu_variant.c_str());
}

JNIEXPORT jlong JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_load(JNIEnv *env, jobject, jstring jpath, jint n_ctx, jint n_threads) {
    const char *path = env->GetStringUTFChars(jpath, nullptr);
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    llama_model *model = llama_model_load_from_file(path, mp);
    env->ReleaseStringUTFChars(jpath, path);
    if (!model) return 0;
    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = (uint32_t) n_ctx;
    cp.n_batch = 512;
    cp.n_ubatch = 512;
    cp.n_threads = n_threads;
    cp.n_threads_batch = n_threads;
    llama_context *ctx = llama_init_from_model(model, cp);
    if (!ctx) { llama_model_free(model); return 0; }
    auto *s = new Session();
    s->model = model;
    s->ctx = ctx;
    s->vocab = llama_model_get_vocab(model);
    return reinterpret_cast<jlong>(s);
}

JNIEXPORT void JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_free(JNIEnv *, jobject, jlong handle) {
    auto *s = reinterpret_cast<Session *>(handle);
    if (!s) return;
    llama_free(s->ctx);
    llama_model_free(s->model);
    delete s;
}

JNIEXPORT jint JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_contextSize(JNIEnv *, jobject, jlong handle) {
    auto *s = reinterpret_cast<Session *>(handle);
    return s ? (jint) llama_n_ctx(s->ctx) : 0;
}

// Wendet die im Modell hinterlegte Chatvorlage an. roles/contents als UTF-8-Bytes.
JNIEXPORT jbyteArray JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_applyTemplate(JNIEnv *env, jobject, jlong handle, jobjectArray roles, jobjectArray contents) {
    auto *s = reinterpret_cast<Session *>(handle);
    if (!s) return nullptr;
    jsize n = env->GetArrayLength(roles);
    std::vector<std::string> r(n), c(n);
    std::vector<llama_chat_message> msgs(n);
    for (jsize i = 0; i < n; ++i) {
        r[i] = from_bytes(env, (jbyteArray) env->GetObjectArrayElement(roles, i));
        c[i] = from_bytes(env, (jbyteArray) env->GetObjectArrayElement(contents, i));
    }
    for (jsize i = 0; i < n; ++i) msgs[i] = {r[i].c_str(), c[i].c_str()};
    const char *tmpl = llama_model_chat_template(s->model, nullptr);
    size_t total = 0;
    for (auto &x : c) total += x.size();
    std::vector<char> buf(total * 2 + 4096);
    int len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), true, buf.data(), (int32_t) buf.size());
    if (len > (int) buf.size()) {
        buf.resize(len + 1);
        len = llama_chat_apply_template(tmpl, msgs.data(), msgs.size(), true, buf.data(), (int32_t) buf.size());
    }
    if (len < 0) return nullptr;
    return to_bytes(env, std::string(buf.data(), len));
}

// Rohtext der im Modell hinterlegten Chatvorlage (Jinja) oder null. Dient der App zum Erkennen der Modellfamilie,
// wenn llama_chat_apply_template die Vorlage nicht kennt (z. B. Gemma 4 in b12939).
JNIEXPORT jbyteArray JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_chatTemplate(JNIEnv *env, jobject, jlong handle) {
    auto *s = reinterpret_cast<Session *>(handle);
    if (!s) return nullptr;
    const char *tmpl = llama_model_chat_template(s->model, nullptr);
    if (!tmpl) return nullptr;
    return to_bytes(env, std::string(tmpl));
}

JNIEXPORT void JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_cancel(JNIEnv *, jobject, jlong handle) {
    auto *s = reinterpret_cast<Session *>(handle);
    if (s) s->cancel = true;
}

// Erzeugt eine Antwort. Ruft callback.onBytes(byte[]) für jeden vollständigen Textabschnitt auf.
// Rückgabe: "stop" (Ende), "length" (Höchstlänge), "cancel", "context" (Kontext voll) oder "error:<grund>".
JNIEXPORT jstring JNICALL
Java_de_vera_ai_engine_llamacpp_LlamaNative_generate(
        JNIEnv *env, jobject, jlong handle, jbyteArray jprompt, jfloat temp, jfloat top_p, jint top_k, jint seed,
        jfloat repeat_penalty, jfloat presence_penalty, jint penalty_last_n, jint max_tokens, jobject callback) {
    auto *s = reinterpret_cast<Session *>(handle);
    if (!s) return env->NewStringUTF("error:kein Modell");
    s->cancel = false;
    jclass cbClass = env->GetObjectClass(callback);
    jmethodID onBytes = env->GetMethodID(cbClass, "onBytes", "([B)V");
    jmethodID onPromptDone = env->GetMethodID(cbClass, "onPromptDone", "(II)V");

    std::string prompt = from_bytes(env, jprompt);
    std::vector<llama_token> tokens = tokenize(s->vocab, prompt);
    if (tokens.empty()) return env->NewStringUTF("error:Tokenisierung fehlgeschlagen");
    const int n_ctx = (int) llama_n_ctx(s->ctx);
    if ((int) tokens.size() + 8 >= n_ctx) return env->NewStringUTF("context");

    // Gemeinsamen Anfang mit dem Cache behalten, Rest verwerfen.
    size_t keep = 0;
    while (keep < s->cached.size() && keep < tokens.size() && s->cached[keep] == tokens[keep]) ++keep;
    if (keep == tokens.size()) --keep;  // mindestens ein Token neu auswerten, damit Logits da sind
    llama_memory_t mem = llama_get_memory(s->ctx);
    if (!llama_memory_seq_rm(mem, 0, (llama_pos) keep, -1)) { llama_memory_clear(mem, true); keep = 0; }
    s->cached.resize(keep);

#pragma clang diagnostic push
#pragma clang diagnostic ignored "-Wdeprecated-declarations"
    for (size_t i = keep; i < tokens.size(); i += 512) {
        if (s->cancel) return env->NewStringUTF("cancel");
        int32_t n = (int32_t) std::min<size_t>(512, tokens.size() - i);
        llama_batch batch = llama_batch_get_one(tokens.data() + i, n);
        if (llama_decode(s->ctx, batch) != 0) { llama_memory_clear(mem, true); s->cached.clear(); return env->NewStringUTF("error:Prompt-Auswertung fehlgeschlagen"); }
        s->cached.insert(s->cached.end(), tokens.begin() + i, tokens.begin() + i + n);
    }
    env->CallVoidMethod(callback, onPromptDone, (jint) tokens.size(), (jint) keep);

    llama_sampler_chain_params sp = llama_sampler_chain_default_params();
    llama_sampler *smpl = llama_sampler_chain_init(sp);
    llama_sampler_chain_add(smpl, llama_sampler_init_penalties(llama_vocab_n_tokens(s->vocab), penalty_last_n, repeat_penalty, 0.0f, presence_penalty));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(top_k));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(top_p, 1));
    if (temp <= 0.0f) {
        llama_sampler_chain_add(smpl, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(smpl, llama_sampler_init_temp(temp));
        llama_sampler_chain_add(smpl, llama_sampler_init_dist((uint32_t) seed));
    }

    std::string pending;
    std::string reason = "length";
    char piece[256];
    for (int i = 0; i < max_tokens; ++i) {
        if (s->cancel) { reason = "cancel"; break; }
        llama_token t = llama_sampler_sample(smpl, s->ctx, -1);
        if (llama_vocab_is_eog(s->vocab, t)) { reason = "stop"; break; }
        int n = llama_token_to_piece(s->vocab, t, piece, sizeof(piece), 0, false);
        if (n > 0) pending.append(piece, n);
        size_t ok = complete_utf8(pending);
        if (ok > 0) {
            jbyteArray b = to_bytes(env, pending.substr(0, ok));
            env->CallVoidMethod(callback, onBytes, b);
            env->DeleteLocalRef(b);
            pending.erase(0, ok);
        }
        if ((int) s->cached.size() + 1 >= n_ctx) { reason = "context"; break; }
        llama_batch batch = llama_batch_get_one(&t, 1);
        if (llama_decode(s->ctx, batch) != 0) { reason = "error:Dekodieren fehlgeschlagen"; break; }
        s->cached.push_back(t);
    }
#pragma clang diagnostic pop
    llama_sampler_free(smpl);
    if (!pending.empty()) {
        jbyteArray b = to_bytes(env, pending);
        env->CallVoidMethod(callback, onBytes, b);
        env->DeleteLocalRef(b);
    }
    return env->NewStringUTF(reason.c_str());
}

} // extern "C"
