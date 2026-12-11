package de.vera.ai.prompt

import de.vera.character.Area
import de.vera.character.CharacterSettings
import de.vera.character.ProfileCompiler
import de.vera.character.TraitComparison
import de.vera.core.model.ConversationKind
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Charakter-System 4.0 §5.3: Jede testbare Einstellung muss im tatsächlichen Systemprompt ankommen, nicht nur im Editor.
 * Weg wie in der App (ChatViewModel): ProfileCompiler → characterLines/characterStyle → PromptBuilder.systemPrompt.
 * Gesprächsart Rollenspiel, damit auch Rollenspiel-Einstellungen wirken dürfen; Romantik erlaubt, damit Flirt-Stufen zählen.
 */
class ProfileEffectTest {
    private fun prompt(s: CharacterSettings): String {
        val c = ProfileCompiler.compile(s, ProfileCompiler.Context(romanceAllowed = true, roleplay = true))
        val input = PromptInput(
            requestId = "r", character = CharacterBrief("Testfigur", "Test."), kind = ConversationKind.ROLEPLAY, scene = "Ein Café",
            history = emptyList(), userMessage = "Hi", characterLines = c.lines,
            characterStyle = CharacterStyle(c.style.tone, c.style.emojis, c.style.questions, c.style.length, c.style.thoughts, c.style.thoughtsOff),
        )
        return PromptBuilder().systemPrompt(input)
    }

    @Test fun jedeEinstellungVeraendertDenSystemprompt() {
        val silent = mutableListOf<String>()
        Area.entries.flatMap { TraitComparison.testableTraits(it) }.distinctBy { it.key }.forEach { def ->
            if (def.key == "ki.kreativitaet") {
                // Wirkt über die Temperatur, nicht über den Text (FigureSwitches.temperature).
                val t = TraitComparison.variants(CharacterSettings(), def).map { de.vera.character.FigureSwitches.temperature(it.settings, 0.8) }
                if (t.distinct().size < 3) silent += "ki.kreativitaet: Temperatur ändert sich nicht"
                return@forEach
            }
            if (def.key == "sprache.chatformat") {
                // Messenger-Chatgefühl (ADR-056): wirkt nur im Handy-Chat über CharacterStyle.messenger, nie im Rollenspiel dieses Tests.
                val on = TraitComparison.variants(CharacterSettings(), def).map { ProfileCompiler.compile(it.settings).style.messenger }
                if (on.distinct().size < 2) silent += "sprache.chatformat: Messenger-Schalter ändert sich nicht"
                return@forEach
            }
            val prompts = TraitComparison.variants(CharacterSettings(), def).map { it.label to prompt(it.settings) }
            if (prompts.map { it.second }.distinct().size < prompts.size) {
                val same = prompts.groupBy({ it.second }, { it.first }).values.filter { it.size > 1 }
                silent += "${def.key}: gleicher Prompt für ${same.joinToString { it.joinToString(" = ") }}"
            }
        }
        if (silent.isNotEmpty()) fail("Einstellungen ohne Wirkung im Prompt:\n" + silent.joinToString("\n"))
    }

    @Test fun kompilierteZeilenStehenWoertlichImPrompt() {
        val s = CharacterSettings().with("humor.art", "trocken").with("sozial.extraversion", "2").with("sprache.laenge", "kurz")
        val c = ProfileCompiler.compile(s)
        val p = prompt(s)
        c.lines.forEach { assertTrue(it in p, "fehlt im Prompt: $it") }
    }
}
