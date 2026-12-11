# AI_ENGINE.md – Lokale KI-Engine

Stand: 2026-12-08 · Phase 1 (Analyse, noch keine Implementierung)

> **Historisches Planungsdokument (Phase 1).** Der Code ist inzwischen deutlich weiter. Aktueller Ist-Stand: [docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md)

> Alle Leistungszahlen in diesem Dokument stammen aus **fremden Quellen auf anderen Geräten**
> (z. B. Galaxy S26 / S26 Ultra). Auf dem OPPO Find X9 Ultra wurde **noch nichts gemessen**.
> Solche Zahlen sind nur Orientierung für die Benchmark-Planung, keine Zusagen.

## 1. Anforderungen (aus dem Auftrag)

- Vollständig lokal, keine Cloud, keine Token-Kosten
- Deutsch als Gesprächssprache
- Streaming-Ausgabe
- Austauschbar hinter eigener Schnittstelle
- Strukturierte Zustandsausgabe (Emotion, Ausdruck, Geste, Sprechstil)
- Stabil bei langen Gesprächen, thermisch beherrschbar

## 2. Runtime-Vergleich: LiteRT-LM vs. llama.cpp

| Kriterium | Google LiteRT-LM | llama.cpp |
|---|---|---|
| Lizenz | Apache-2.0 (LICENSE im Repo `google-ai-edge/LiteRT-LM` geprüft) | MIT (LICENSE im Repo `ggml-org/llama.cpp` geprüft) |
| Android-Integration | Fertige AAR über Google Maven: `com.google.ai.edge.litertlm:litertlm-android`; Kotlin-API, laut Doku „Stable" | Eigener JNI-Wrapper + NDK/CMake-Build nötig |
| Streaming | `conversation.sendMessageAsync()` liefert `Flow<Message>` | Token-Callback im eigenen Wrapper |
| Modellformat | `.litertlm` (vorkonvertiert) | GGUF (sehr breite Verfügbarkeit) |
| GPU | OpenCL auf Android (Manifest: `uses-native-library libOpenCL.so`, `libvndksupport.so`) | OpenCL-Backend, Adreno 840 (Snapdragon 8 Elite Gen 5) laut offizieller Backend-Doku „verifiziert" |
| NPU | Android-NPU laut Doku „Stable"; Qualcomm-Blog nennt SM8850 (8 Elite Gen 5) als Benchmark-Ziel. **Unklar**, ob ein Qwen-/Gemma-LLM als NPU-Variante für SM8850 verfügbar ist | Hexagon-Backend existiert (`docs/backend/snapdragon`), eher experimentell |
| Strukturierte Ausgabe | „constrained decoding" für Function Calling | GBNF-Grammatiken / JSON-Schema → Grammatik, ausgereift |
| Qwen3-4B-Instruct-2507 | **Nicht** in der offiziellen Modelltabelle; auf `litert-community` nur Qwen3-4B (hybrid) und Qwen3-4B-Thinking-2507 → für Instruct-2507 wäre eigene Konvertierung nötig | Direkt als GGUF verfügbar (z. B. Q4_K_M 2,5 GB, Q8_0 4,28 GB) |
| Bekannte Probleme | GPU-Dateien an LiteRT-LM-Versionen gebunden; Model Cards berichten GPU-Fehlschläge auf einzelnen Geräten und Ausgabe-Wiederholungen bei int8 auf GPU; Community-Builds mit 4096-Token-KV-Cache | Flash-Attention auf Adreno nicht immer schneller; Adreno-Compiler-Workarounds per Umgebungsvariable |
| Netzwerkcode | Laut Doku keine INTERNET-Berechtigung erforderlich; **AAR-Manifest noch nicht geprüft** (Google Maven ist aus der aktuellen Cloud-Umgebung blockiert) | Kein Netzwerkcode im Inferenzpfad, wenn nur `libllama` gebaut wird (Server/Downloader-Tools weglassen) |

### Fremde Referenzwerte (nur Orientierung)

| Modell / Runtime | Gerät | Prefill tok/s | Decode tok/s | Quelle |
|---|---|---|---|---|
| Gemma 4 E4B, LiteRT-LM GPU | Galaxy S26 Ultra | 1293 | 22 | LiteRT-LM Gemma-4-Seite |
| Gemma 4 E2B, LiteRT-LM GPU | Galaxy S26 Ultra | 3808 | 52 | LiteRT-LM Overview |
| Qwen3.5-4B mixed int4, LiteRT-LM GPU | Galaxy S26 | ~104 | ~14,8 | HF `litert-community/Qwen3.5-4B` |
| Qwen3.5-4B int8, LiteRT-LM CPU | Galaxy S26 | ~179 | ~8,9 (Peak-RAM 5,5 GB) | ebd. |
| Qwen3-4B-Thinking-2507 int4, LiteRT-LM GPU | Galaxy S26 | – | 13,9–20,2 | HF `litert-community/Qwen3-4B-Thinking-2507` |

Für llama.cpp auf Adreno 840 liegen keine belastbaren offiziellen Zahlen vor → wird gemessen.

### Bewertung

Keine der beiden Runtimes ist ohne Messung klar überlegen:

- **LiteRT-LM** ist die schnellste Route zu einer funktionierenden, gut integrierten Android-App (Maven-AAR, Kotlin-Flow, GPU/NPU-Pfad, Apache-2.0). Schwäche: Modellauswahl ist auf vorkonvertierte `.litertlm`-Dateien beschränkt, und das Wunschmodell Qwen3-4B-Instruct-2507 gibt es dort nicht fertig.
- **llama.cpp** bietet die größte Modellauswahl (jedes GGUF), die ausgereifteste Grammatik-Erzwingung für das JSON-Antwortformat und volle Kontrolle über KV-Cache und Sampling. Schwäche: eigener JNI-/NDK-Build, mehr Wartung, GPU-Leistung auf Adreno ungewiss.

**Vorläufige Entscheidung (ADR-002):** Beide Runtimes werden in Phase 2 hinter `LlmEngine` angebunden; LiteRT-LM zuerst (geringeres Integrationsrisiko), llama.cpp als zweite Implementierung für den A/B-Benchmark. Die endgültige Wahl fällt nach den Messungen B2/B3 (siehe `PERFORMANCE_REPORT.md`) anhand fester Kriterien:
1. Deutsche Gesprächsqualität (Bewertungsset, siehe unten)
2. Decode ≥ 10 tok/s anhaltend über 10 min bei gleichzeitigem Avatar (Zielwert, zu validieren)
3. Time-to-first-token ≤ 1,5 s bei 1.500 Token Prompt (Zielwert, zu validieren)
4. Peak-RAM im Budget (siehe `ARCHITECTURE.md` §6)
5. Stabilität (keine Abstürze/Wiederholungsschleifen in 30-min-Lauf)

## 3. Modellkandidaten

| Kandidat | Lizenz | Größe (Datei) | Verfügbar für | Notizen |
|---|---|---|---|---|
| **Qwen3-4B-Instruct-2507** (Primärkandidat laut Auftrag) | Apache-2.0 | GGUF Q4_K_M 2,5 GB | llama.cpp direkt; LiteRT-LM nur nach eigener Konvertierung | Nicht-Thinking-Modell, 262.144 Token nativer Kontext (praktisch durch RAM begrenzt), empfohlenes Sampling T=0,7, TopP=0,8, TopK=20 |
| **Gemma 4 E4B-it** | Apache-2.0 | 3,65 GB `.litertlm` | LiteRT-LM offiziell | Offizielle LiteRT-LM-Unterstützung, gute Referenzwerte; Deutschqualität zu prüfen |
| **Qwen3.5-4B** | Apache-2.0 | 2,70 GB mixed int4 `.litertlm` | LiteRT-LM (Community) | Neuer (März 2026), hybrid Thinking/Non-Thinking, multimodal; Thinking muss abgeschaltet werden |
| Fallback: **Gemma 4 E2B-it** | Apache-2.0 | 2,58 GB | LiteRT-LM offiziell | Deutlich schneller; Qualität zu prüfen |
| Fallback: **Qwen3-1.7B** / **Qwen3.5-2B** | Apache-2.0 | ~1–1,5 GB | beide | Notfall-Profil bei Speicher-/Wärmeproblemen |

Hinweis: Qwen3-4B-Thinking-Varianten sind für VERA ungeeignet (Latenz durch Denkphase).

### Deutsch-Qualitätsprüfung (Phase 2/3)

Festes Testset von ca. 40 Prompts (Smalltalk, Humor, Rückfragen, Erinnerungsbezug, Rollenkonsistenz, Grenzfälle). Bewertung blind durch Patrick auf Skala 1–5 für: Grammatik, Natürlichkeit, Charakterkonsistenz, Formattreue (JSON). Ergebnisse werden in `TEST_REPORT.md` dokumentiert, keine automatisch „geschönten" Werte.

## 4. Schnittstelle (Entwurf)

```kotlin
interface LlmEngine {
    val info: EngineInfo                       // Name, Version, Backend, Modell
    suspend fun load(config: EngineConfig): LoadResult
    fun generate(request: GenerationRequest): Flow<GenerationEvent>
    suspend fun cancel(requestId: String)
    suspend fun unload()
    fun capabilities(): EngineCapabilities     // Grammatik, max. Kontext, Backends
}

data class GenerationRequest(
    val requestId: String,
    val messages: List<ChatMessage>,           // bereits fertig gebauter Prompt-Kontext
    val sampling: SamplingParams,
    val outputConstraint: OutputConstraint?,   // z. B. JSON-Schema v1
    val maxNewTokens: Int,
)

sealed interface GenerationEvent {
    data class Token(val text: String) : GenerationEvent
    data class Done(val stats: GenerationStats) : GenerationEvent   // tok/s, TTFT, Tokens
    data class Error(val cause: EngineError) : GenerationEvent
}
```

- Prompt-Aufbau (Persönlichkeit, Erinnerungen, Verlauf) liegt **nicht** in der Engine, sondern im Modul `ai:prompt`.
- Antwort-Parsing liegt im Modul `ai:response-parser` (siehe §5).
- Inferenz läuft auf einem eigenen Dispatcher, nie auf dem Main-Thread.

## 5. Strukturierte Ausgabe

Kanonisches Format: `schemas/vera_response.v1.schema.json`.

Damit Text trotzdem streamen kann (für TTS und UI), erzeugt das Modell die Zustandsfelder **vor** dem Text:

```json
{"schema_version":1,"dialogue_mode":"neutral","emotion":"happy","expression":"smile","gesture":"wave","speaking_style":"playful","text":"Na, da bist du ja wieder!"}
```

- Der Parser liest die Zustandsfelder, sobald sie vollständig sind (→ Avatar reagiert sofort), und streamt danach `text` inkrementell.
- Wo möglich, wird das Format per Grammatik erzwungen (llama.cpp GBNF; LiteRT-LM constrained decoding – Machbarkeit für freien Text noch offen).
- Ungültige/fehlende Felder → sichere Standardwerte (`neutral`/`none`/`calm`), unbekannte Enum-Werte werden verworfen, Ereignis wird lokal protokolliert (ohne Gesprächsinhalt).
- `dialogue_mode` aus der Modellausgabe ist nur ein **Vorschlag**: der `ConsentManager` (siehe `RELATIONSHIP_ENGINE.md`) kann ihn nur gleich halten oder herabstufen, nie hochstufen.
- Fällt das JSON komplett aus, wird die Rohausgabe als `text` mit Standardzustand verwendet.

## 6. Offene Punkte

- [ ] Qwen3-4B-Instruct-2507 nach `.litertlm` konvertieren (LiteRT-LM „File Builder") – Aufwand und Qualität prüfen
- [ ] NPU-Pfad: gibt es ein für SM8850 AOT-kompiliertes LLM? Sonst NPU nicht einplanen
- [ ] AAR-Manifest von `litertlm-android` auf Berechtigungen prüfen (`INTERNET`?)
- [ ] llama.cpp OpenCL auf Find X9 Ultra bauen und messen
- [ ] Verfügbarkeit von `libOpenCL.so` unter ColorOS 16 prüfen (Vendor-Lib, App-Zugriff über `uses-native-library`)

## 7. Ergänzung §16: Kontextbudget, Antwortschema v2 (Vorschlag), Modellgröße

**Kontextbudget (Startwert 4.096 Token, nach B0/B2 ggf. 8.192):**

| Block | Token |
|---|---|
| Systemanweisung (Stilregeln, Format) | 350 |
| Charakterprofil (kompakt) + Persona + MoodStyle | 350 |
| State Brief (Überzeugungen, Konflikt, Faden-/Initiative-Angebot, Vermeiden-Liste) | 400 |
| Erinnerungen (gekennzeichnet) | 450 |
| Gesprächszusammenfassung | 250 |
| Branch-Verlauf (neueste zuerst gekürzt) | 1.500 |
| Reserve für die Antwort | 800 |

**Antwortschema v2 (Vorschlag, Umsetzung Phase 3):** Das optionale Feld `stance` (`agree`, `partly_agree`, `disagree`, `unsure`, `not_applicable`) steht *vor* den Zustandsfeldern. Es kostet wenige Token und zwingt das Modell, sich vor dem Text festzulegen (Test A/B). Dazu kommt optional `thread_refs` (IDs aus dem State Brief, die der Text aufgreift), was den Thread-Planer testbar macht. Die Validierung folgt denselben Regeln wie in v1, unbekannte Werte werden verworfen.

**Modellgröße mit 16 GB RAM (Patrick, 2026-12-08):** Planungsbasis ist jetzt die **16-GB-Variante**. Damit wird ein **8–9B-Modell in int4** (ca. 5 GB Datei, mehr RAM für den KV-Cache) zu einem echten Testkandidaten, z. B. Qwen3-8B oder Qwen3.5-9B. Es wird gezielt geprüft, ob es die Dialogtests B (Widerspruch) und D (Ambivalenz) deutlich besser besteht als 4B. Erwartet wird ungefähr die halbe Decode-Geschwindigkeit. Entschieden wird erst nach Messung (B2/B3 + Dialog-Suite), und 4B bleibt Standard, bis 8–9B nachweislich besser und schnell genug ist.
