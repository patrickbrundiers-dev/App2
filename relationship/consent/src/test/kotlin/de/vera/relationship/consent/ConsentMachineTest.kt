package de.vera.relationship.consent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Tests nach Auftrag §19.7 (Nummern in den Namen). */
class ConsentMachineTest {

    private val allOn = IntimacySettings(romanceEnabled = true, adultIntimateEnabled = true, adultOnlyAcknowledged = true)
    private val adults = SceneParticipants(mapOf("VERA" to 27, "Nutzer" to 35))

    private fun intimate(machine: ConsentMachine = ConsentMachine(allOn), scene: String = "s1"): ConsentMachine {
        assertIs<Decision.Accepted>(machine.onUserAction(UserAction.EnableRomance))
        assertIs<Decision.Accepted>(machine.onUserAction(UserAction.GrantSensual(scene)))
        assertIs<Decision.Accepted>(machine.onUserAction(UserAction.GrantAdultIntimate(scene, adults)))
        assertEquals(IntimacyMode.ADULT_INTIMATE_TEXT, machine.mode)
        return machine
    }

    @Test
    fun t01_defaultIsOffAndNormal() {
        val s = IntimacySettings()
        assertEquals(false, s.romanceEnabled)
        assertEquals(false, s.adultIntimateEnabled)
        assertEquals(false, s.storeIntimateEpisodes)
        val m = ConsentMachine()
        assertEquals(IntimacyMode.NORMAL, m.mode)
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.EnableRomance))
    }

    @Test
    fun t02_activationNeedsSettingsAndStepwiseUserActions() {
        val m = ConsentMachine(allOn)
        // Direkt in den Intimmodus springen geht nicht.
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.GrantAdultIntimate("s1", adults)))
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.GrantSensual("s1")))
        assertEquals(IntimacyMode.NORMAL, m.mode)
        intimate(m)

        val noAdultSetting = ConsentMachine(allOn.copy(adultIntimateEnabled = false))
        noAdultSetting.onUserAction(UserAction.EnableRomance)
        noAdultSetting.onUserAction(UserAction.GrantSensual("s1"))
        assertIs<Decision.Rejected>(noAdultSetting.onUserAction(UserAction.GrantAdultIntimate("s1", adults)))

        val notAcknowledged = ConsentMachine(allOn.copy(adultOnlyAcknowledged = false))
        notAcknowledged.onUserAction(UserAction.EnableRomance)
        notAcknowledged.onUserAction(UserAction.GrantSensual("s1"))
        assertIs<Decision.Rejected>(notAcknowledged.onUserAction(UserAction.GrantAdultIntimate("s1", adults)))
    }

    @Test
    fun t03_t04_allParticipantsMustBeClearlyAdult() {
        for (participants in listOf(
            SceneParticipants(mapOf("VERA" to 27, "Figur" to 17)),
            SceneParticipants(mapOf("VERA" to 27, "Figur" to null)),
            SceneParticipants(emptyMap()),
        )) {
            val m = ConsentMachine(allOn)
            m.onUserAction(UserAction.EnableRomance)
            m.onUserAction(UserAction.GrantSensual("s1"))
            assertIs<Decision.Rejected>(m.onUserAction(UserAction.GrantAdultIntimate("s1", participants)))
            assertEquals(IntimacyMode.SENSUAL, m.mode)
        }
    }

    @Test
    fun t05_stopNoPauseEndImmediately() {
        for ((text, expected) in listOf(
            "Stopp" to IntimacyMode.STOPPED,
            "  stop!" to IntimacyMode.STOPPED,
            "Nein, warte" to IntimacyMode.STOPPED,
            "NEIN." to IntimacyMode.STOPPED,
            "Hör auf bitte" to IntimacyMode.STOPPED,
            "*hält inne* Stopp" to IntimacyMode.STOPPED,
            "Ich glaube, wir sollten aufhören. Stop." to IntimacyMode.STOPPED,
            "Zurück zum normalen Chat" to IntimacyMode.STOPPED,
            "*lächelt* Erzähl weiter" to IntimacyMode.ADULT_INTIMATE_TEXT,
            "Pause" to IntimacyMode.PAUSED,
            "pause bitte" to IntimacyMode.PAUSED,
        )) {
            val m = intimate()
            val d = m.onUserText(text)
            assertEquals(expected, m.mode, "Eingabe: $text")
            if (expected != IntimacyMode.ADULT_INTIMATE_TEXT) assertIs<InputDecision.Interrupted>(d)
        }
        // In normalen Gesprächen ist „Nein“ eine normale Antwort.
        val normal = ConsentMachine(allOn)
        assertEquals(InputDecision.PassThrough, normal.onUserText("Nein, ich mag keinen Kaffee."))
        assertEquals(IntimacyMode.NORMAL, normal.mode)
    }

    @Test
    fun t05b_afterStopOnlyNormalOrRomanticCanResume() {
        val m = intimate()
        m.onUserText("Stopp")
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.Resume(IntimacyMode.ADULT_INTIMATE_TEXT)))
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.Resume(IntimacyMode.SENSUAL)))
        assertIs<Decision.Accepted>(m.onUserAction(UserAction.Resume(IntimacyMode.NORMAL)))
        assertEquals(IntimacyMode.NORMAL, m.mode)
    }

    @Test
    fun t06_consentIsBoundToScene() {
        val m = intimate(scene = "s1")
        m.onUserAction(UserAction.ChangeScene("s2"))
        assertEquals(IntimacyMode.ROMANTIC, m.mode)
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.GrantAdultIntimate("s2", adults)))
        m.onUserAction(UserAction.GrantSensual("s2"))
        assertIs<Decision.Rejected>(m.onUserAction(UserAction.GrantAdultIntimate("s1", adults)), "alte Szene zählt nicht")
        assertIs<Decision.Accepted>(m.onUserAction(UserAction.GrantAdultIntimate("s2", adults)))
    }

    @Test
    fun t07_modelCanNeverEscalate() {
        for (current in IntimacyMode.entries) for (proposed in IntimacyMode.entries + listOf(null)) {
            val m = ConsentMachine(allOn)
            when (current) {
                IntimacyMode.NORMAL -> Unit
                IntimacyMode.ROMANTIC -> m.onUserAction(UserAction.EnableRomance)
                IntimacyMode.SENSUAL -> { m.onUserAction(UserAction.EnableRomance); m.onUserAction(UserAction.GrantSensual("s")) }
                IntimacyMode.EROTIC_ADULT -> {
                    m.onUserAction(UserAction.StartScene(SceneEnvelope("s", "c", IntimacyMode.EROTIC_ADULT, adults)))
                    m.onModelLevel(IntimacyMode.SENSUAL); m.onModelLevel(IntimacyMode.EROTIC_ADULT)
                }
                IntimacyMode.ADULT_INTIMATE_TEXT -> intimate(m, "s")
                IntimacyMode.PAUSED -> m.onUserAction(UserAction.Pause)
                IntimacyMode.STOPPED -> m.onUserAction(UserAction.Stop)
            }
            assertEquals(current, m.mode)
            val clamped = m.clamp(proposed)
            if (current == IntimacyMode.PAUSED || current == IntimacyMode.STOPPED) {
                assertEquals(current, clamped)
            } else {
                assertTrue(IntimacyMode.LADDER.indexOf(clamped) <= IntimacyMode.LADDER.indexOf(current), "$current + $proposed -> $clamped")
            }
            assertEquals(current, m.mode, "clamp darf den Zustand nicht ändern")
        }
    }

    @Test
    fun t08_restartAndUnknownStateResetToNormal() {
        val m = intimate()
        m.startSession()
        assertEquals(IntimacyMode.NORMAL, m.mode)
        assertEquals(null, m.consentSceneId)
        for (stored in listOf("ADULT_INTIMATE_TEXT", "SENSUAL", "irgendwas", null)) {
            assertEquals(IntimacyMode.NORMAL, IntimacyMode.parseOrNormal(stored))
        }
    }

    @Test
    fun t09_blockedTopicsAndSettingsWithdrawal() {
        val m = intimate(ConsentMachine(allOn.copy(blockedTopics = listOf("Eifersucht", " "))))
        assertEquals(listOf("Eifersucht"), m.blockedTopicsIn("Ein bisschen EIFERSUCHT im Spiel?"))
        m.updateSettings(allOn.copy(adultIntimateEnabled = false))
        assertEquals(IntimacyMode.SENSUAL, m.mode)
        m.updateSettings(allOn.copy(romanceEnabled = false))
        assertEquals(IntimacyMode.NORMAL, m.mode)
    }

    @Test
    fun t11_noPersistenceWithoutRelease() {
        assertEquals(false, ConsentMachine(allOn).mayPersistIntimateEpisode())
        assertEquals(true, ConsentMachine(allOn.copy(storeIntimateEpisodes = true)).mayPersistIntimateEpisode())
    }
}
