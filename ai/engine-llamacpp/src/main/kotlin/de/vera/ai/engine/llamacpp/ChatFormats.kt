package de.vera.ai.engine.llamacpp

/**
 * Eigene Chatformate für GGUF-Modelle, deren Vorlage llama.cpp b12939 nicht erkennt (Gerätebefund 2026-12-09:
 * „Das Modell hat keine bekannte Chatvorlage“). Die Familie wird am Rohtext der Vorlage erkannt.
 * Das BOS-Token setzt llama_tokenize selbst (add_special), es steht hier deshalb nie im Text.
 *
 * Quellen: Gemma 4 laut Google-Doku (`<|turn>rolle … <turn|>`, Systemrolle erlaubt), Gemma 2/3
 * (`<start_of_turn>`, keine Systemrolle), Mistral v7/Ministral (`[SYSTEM_PROMPT]`, `[INST]`), ChatML, Llama 3.
 */
object ChatFormats {
    enum class Family { GEMMA4, GEMMA, MISTRAL_V7, MISTRAL, LLAMA3, CHATML }

    fun detect(template: String?): Family = when {
        template == null -> Family.CHATML
        "<|turn>" in template -> Family.GEMMA4
        "<start_of_turn>" in template -> Family.GEMMA
        "[SYSTEM_PROMPT]" in template -> Family.MISTRAL_V7
        "[INST]" in template -> Family.MISTRAL
        "<|start_header_id|>" in template -> Family.LLAMA3
        else -> Family.CHATML
    }

    /** [messages]: (Rolle, Text) mit Rollen system/user/assistant; endet mit der Nutzernachricht. */
    fun format(template: String?, messages: List<Pair<String, String>>): String? {
        if (messages.isEmpty()) return null
        val system = messages.filter { it.first == "system" }.joinToString("\n\n") { it.second }.trim()
        val turns = messages.filter { it.first != "system" }
        val sb = StringBuilder()
        when (detect(template)) {
            Family.GEMMA4 -> {
                if (system.isNotEmpty()) sb.append("<|turn>system\n").append(system).append("<turn|>\n")
                for ((role, text) in turns) sb.append("<|turn>").append(if (role == "assistant") "model" else "user").append('\n').append(text.trim()).append("<turn|>\n")
                sb.append("<|turn>model\n")
            }
            Family.GEMMA -> {
                turns.forEachIndexed { i, (role, text) ->
                    val body = if (i == 0 && role == "user" && system.isNotEmpty()) "$system\n\n${text.trim()}" else text.trim()
                    sb.append("<start_of_turn>").append(if (role == "assistant") "model" else "user").append('\n').append(body).append("<end_of_turn>\n")
                }
                sb.append("<start_of_turn>model\n")
            }
            Family.MISTRAL_V7 -> {
                if (system.isNotEmpty()) sb.append("[SYSTEM_PROMPT]").append(system).append("[/SYSTEM_PROMPT]")
                for ((role, text) in turns) {
                    if (role == "assistant") sb.append(text.trim()).append("</s>") else sb.append("[INST]").append(text.trim()).append("[/INST]")
                }
            }
            Family.MISTRAL -> {
                turns.forEachIndexed { i, (role, text) ->
                    if (role == "assistant") sb.append(text.trim()).append("</s>")
                    else {
                        val body = if (i == turns.indexOfFirst { it.first == "user" } && system.isNotEmpty()) "$system\n\n${text.trim()}" else text.trim()
                        sb.append("[INST] ").append(body).append(" [/INST]")
                    }
                }
            }
            Family.LLAMA3 -> {
                if (system.isNotEmpty()) sb.append("<|start_header_id|>system<|end_header_id|>\n\n").append(system).append("<|eot_id|>")
                for ((role, text) in turns) sb.append("<|start_header_id|>").append(role).append("<|end_header_id|>\n\n").append(text.trim()).append("<|eot_id|>")
                sb.append("<|start_header_id|>assistant<|end_header_id|>\n\n")
            }
            Family.CHATML -> {
                if (system.isNotEmpty()) sb.append("<|im_start|>system\n").append(system).append("<|im_end|>\n")
                for ((role, text) in turns) sb.append("<|im_start|>").append(role).append('\n').append(text.trim()).append("<|im_end|>\n")
                sb.append("<|im_start|>assistant\n")
            }
        }
        return sb.toString()
    }
}
