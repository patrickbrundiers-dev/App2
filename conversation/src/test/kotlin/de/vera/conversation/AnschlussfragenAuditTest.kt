package de.vera.conversation

import de.vera.core.model.CharacterId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Ergänzung Anschlussfragen/Re-Read (docs/ANSCHLUSSFRAGEN_PHASE1.md). Phase 1 hielt die Befunde A1–A3 fest; nach der
 * Korrektur (Phase 2, R1–R4) prüfen diese Tests den neuen Stand. Synthetische Texte nach dem Muster des Mara-Falls
 * („guten Morgen“ → „ja und du“), keine echten Chattexte.
 */
class AnschlussfragenAuditTest {
    private val zone = java.time.ZoneId.of("Europe/Berlin")
    private val night = java.time.ZonedDateTime.of(2026, 12, 10, 23, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val morning = java.time.ZonedDateTime.of(2026, 12, 11, 7, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val greeting = "Morgen. Ich hoffe, du konntest gut schlafen und bist fit in den Tag gestartet."

    /** R1 (Befund A1): Rückfragen und kurze Nachfragen werden erkannt. */
    @Test fun rueckfrageUndNachfrageWerdenErkannt() {
        listOf("ja und du", "Ja, und du?", "Und du?", "und bei dir?", "Wie war es bei dir?", "gut und selbst?", "Und wie geht's dir?")
            .forEach { assertEquals(DialogueStateTracker.Intent.ASK_BACK, DialogueStateTracker.intent(it), it) }
        listOf("Warum denn?", "Wann genau?", "Wie meinst du das?", "Und was steht an?", "Warum so früh?", "Echt?", "Was meinst du damit?")
            .forEach { assertEquals(DialogueStateTracker.Intent.CLARIFY, DialogueStateTracker.intent(it), it) }
    }

    /** R1: Lange Nachrichten und echte neue Fragen behalten ihre Einordnung. */
    @Test fun langeNachrichtenUndNeueFragenBleibenWieBisher() {
        assertEquals(DialogueStateTracker.Intent.ASK, DialogueStateTracker.intent("Hast du heute Abend Lust auf einen Film?"))
        assertEquals(DialogueStateTracker.Intent.ASK, DialogueStateTracker.intent("Wie das Wetter wohl morgen wird?"))
        assertEquals(DialogueStateTracker.Intent.GREETING, DialogueStateTracker.intent("Hallo, und du?"))
        assertEquals(
            DialogueStateTracker.Intent.SHARE,
            DialogueStateTracker.intent("Ich war heute mit meiner Schwester lange im Park spazieren und es war richtig schön, und du"),
        )
        assertEquals(DialogueStateTracker.Intent.CONTINUE, DialogueStateTracker.intent("Und?"))
        assertEquals(DialogueStateTracker.Intent.FOLLOW_UP, DialogueStateTracker.intent("Und dann?"))
    }

    /** R1: Im Zug nach „ja und du“ steht ein Bezugshinweis, keine Kurz-Zeile „Antworte kurz“. */
    @Test fun bezugshinweisImZugNachRueckfrage() {
        val store = FlowStore.Memory()
        val c = CharacterId("mara")
        ChatFlow.before(store, ChatFlow.Input(c, "conv", "u1", "guten Morgen", morning, night, true, zone = zone))
        ChatFlow.after(store, ChatFlow.Input(c, "conv", "u1", "guten Morgen", morning, night, true, zone = zone), "a1", greeting, morning + 5_000)
        val t2 = ChatFlow.before(store, ChatFlow.Input(c, "conv", "u2", "ja und du", morning + 60_000, morning + 5_000, true, zone = zone, lastAnswer = greeting))
        assertTrue(DialogueStateTracker.LINE_ASK_BACK in t2.lines, t2.lines.toString())
        assertEquals(DialogueStateTracker.Intent.ASK_BACK, t2.intent)
        val kind = SituationLens.classify(SituationLens.Input("ja und du", greeting, DialogueStateTracker.Intent.ASK_BACK))
        assertEquals(SituationLens.Kind.DIRECT_QUESTION, kind)
        val t3 = ChatFlow.before(store, ChatFlow.Input(c, "conv", "u3", "Warum so früh?", morning + 120_000, morning + 65_000, true, zone = zone))
        assertTrue(DialogueStateTracker.LINE_CLARIFY in t3.lines, t3.lines.toString())
    }

    /** R2 (Befund A2): Vorangestellte alte Antwort wird erkannt und abgeschnitten, der neue Teil bleibt. */
    @Test fun vorangestellteWiederholungWirdAbgeschnitten() {
        val tail = "Bei mir ist es noch etwas früh, aber ich muss gleich noch ein paar Sachen für die Arbeit vorbereiten."
        val p = assertNotNull(RepeatCheck.repeatedPrefix("$greeting 😊 $tail", greeting))
        assertEquals(tail, p.rest)
    }

    /** R2: Bleibt nach dem Abschneiden nichts Eigenes, wird neu erzeugt (rest = null). */
    @Test fun nurWiederholungOhneEigenenTeil() {
        assertNull(assertNotNull(RepeatCheck.repeatedPrefix("$greeting Und du?", greeting)).rest)
    }

    /** R2: Normale Antworten und solche, die nur ein Stück aufgreifen, bleiben unangetastet. */
    @Test fun normaleAntwortenBleiben() {
        assertNull(RepeatCheck.repeatedPrefix("Ich hab ganz okay geschlafen, danke! Bin aber noch etwas müde.", greeting))
        assertNull(RepeatCheck.repeatedPrefix("Morgen! Ja, ich konnte gut schlafen. Und jetzt erst mal Kaffee.", greeting))
        assertNull(RepeatCheck.repeatedPrefix("Alles gut hier.", "Kurz."))
    }

    /** R2 (Test D): Eine ausdrückliche Bitte um Wiederholung ist erlaubt. */
    @Test fun ausdruecklicheWiederholungIstErlaubt() {
        listOf("Kannst du das noch einmal wiederholen?", "Sag das nochmal", "Was hast du gerade gesagt?").forEach { assertTrue(RepeatCheck.repetitionAsked(it), it) }
        listOf("ja und du", "Warum so früh?", "Ich mach das nochmal mit dem Kuchen").forEach { assertFalse(RepeatCheck.repetitionAsked(it), it) }
    }

    /** R3 (Befund A3): Die Zeitmarke, die der nächste Zug im Verlauf zeigt, ist dieselbe, die beim Senden vorne steht. */
    @Test fun zeitmarkeBeimSendenGleichWieImVerlauf() {
        // ChatViewModel.send() und der Messlauf rechnen beide TimeLens.marker(letzte Nachricht, jetzt); der Verlauf im nächsten
        // Zug rechnet TimeLens.marker(Nachricht davor, Nachricht). Gleiche Zeitstempel → gleicher Text → Fortsetzung bleibt möglich.
        assertEquals("[am nächsten Tag]", TimeLens.marker(night, morning))
        assertNull(TimeLens.marker(morning, morning + 60_000))
    }

    /** R4: Die Diagnose zeigt Wiederholung am Anfang, Abschneiden und Absicht (ohne Text). */
    @Test fun diagnoseHatNeueFelder() {
        val d = TurnDiagnostics()
        d.add(TurnDiagnostics.Entry(1, "r", "c", "mara", "u", "a", null, 0, 0, "s", null, 1).also { it.intent = "ASK_BACK" })
        d.update("r") { it.prefixRepeat = true; it.trimmed = true }
        val json = d.toJson()
        assertTrue("\"prefix_repeat\": true" in json && "\"trimmed\": true" in json && "\"intent\": \"ASK_BACK\"" in json, json)
        assertTrue("\"prompt_version\": \"ci-3\"" in json, json)
    }
}
