package de.vera.conversation

import de.vera.core.model.CharacterId
import de.vera.core.model.ConversationKind
import de.vera.memory.DiaryRepository
import de.vera.memory.FactExtractor
import de.vera.memory.MemoryPrompt
import de.vera.memory.MemoryRepository
import de.vera.memory.ProposalResult
import de.vera.memory.StyleRepository

/**
 * Gedächtnis eines Chat-Zugs (Audit 2026-12, ADR-047 Schritt 2b): was VERA aus deiner Nachricht lernt und was sie
 * für die Antwort abruft. Wortgleich aus `ChatViewModel.send()` herausgelöst. Grundlage für WP1 (Gedächtnis 2.0):
 * hier setzen Messungen und Verbesserungen an.
 */
object TurnMemory {

    /** Schalter der Figur (Charakter-Zentrale 3.0), aus `FigureSwitches`. */
    data class Switches(val remember: Boolean, val diary: Boolean, val learning: Boolean)

    /**
     * Neue Fakten aus deiner Nachricht merken, „vergiss …“ umsetzen. Nicht im Rollenspiel und nie in einer gesteigerten
     * Szene (dort spricht eine Rolle). Rückgabe: Hinweise für die Nachricht („Gemerkt: …“, „Korrigiert: …“, „Vergessen: …“).
     */
    fun learn(
        memory: MemoryRepository,
        characterId: CharacterId,
        text: String,
        conversationId: String,
        messageId: String,
        kind: ConversationKind,
        escalated: Boolean,
        switches: Switches,
        diary: DiaryRepository? = null,
    ): List<String> {
        if (!switches.remember || kind == ConversationKind.ROLEPLAY || escalated) return emptyList()
        val notes = mutableListOf<String>()
        val found = FactExtractor.extract(characterId, text, conversationId, messageId)
        found.forget.forEach { q ->
            memory.forgetMatching(characterId, q).forEach { notes += "Vergessen: $it" }
            // WP1 G2: auch aus dem Tagebuch, sonst taucht es dort weiter im Prompt auf.
            val inDiary = diary?.forgetMention(characterId, q) ?: 0
            if (inDiary > 0) notes += "Aus dem Tagebuch entfernt: $inDiary ${if (inDiary == 1) "Stelle" else "Stellen"}"
        }
        found.candidates.forEach { c ->
            when (memory.propose(c)) {
                is ProposalResult.Inserted -> notes += "Gemerkt: ${c.content}"
                is ProposalResult.Superseded -> notes += "Korrigiert: ${c.content}"
                else -> Unit
            }
        }
        return notes
    }

    data class Recall(val knownFacts: List<String>, val diaryLines: List<String>, val styleHints: List<String>)

    /** Was für diese Antwort abgerufen wird: Fakten (Fiktion nur im Rollenspiel), Tagebuch, gelernte Stilhinweise. */
    fun recall(
        memory: MemoryRepository,
        diary: DiaryRepository,
        style: StyleRepository,
        characterId: CharacterId,
        text: String,
        kind: ConversationKind,
        switches: Switches,
    ): Recall {
        val diaryLines = if (!switches.diary) emptyList()
        else DiaryRepository.promptLines(diary.relevant(characterId, text)).let { l ->
            if (l.isEmpty()) l else listOf(DIARY_HEADER) + l
        }
        val retrieved = if (!switches.remember) emptyList() else memory.retrieve(
            MemoryRepository.RetrievalQuery(characterId, text, includeFiction = kind == ConversationKind.ROLEPLAY),
        )
        val hints = if (switches.learning) style.hints(characterId) else emptyList()
        return Recall(MemoryPrompt.lines(retrieved.map { it.item }), diaryLines, hints)
    }

    const val DIARY_HEADER = "Gemeinsame Erinnerungen aus deinem Tagebuch (greif sie auf, wenn es passt):"
}
