package de.vera.relationship.domain

import de.vera.relationship.state.DayMood
import de.vera.relationship.state.MoodState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Audit T03: genau eine Gefühlszeile, ohne Widerspruch zwischen Tagesstimmung und Gefühlen. */
class FeelingLineTest {
    private fun em(t: EmotionType, i: Int = 1) = EmotionalState("e:${t.name}", t, i, "e", "v", 0, 0, DecayPolicy.Hours(6), Confidence.MEDIUM)

    @Test fun nothingToSay() = assertEquals(emptyList(), FeelingLine.compose(null, emptyList()))

    @Test fun moodOnlyKeepsHintAndComfortFirst() {
        val l = FeelingLine.compose(MoodState(DayMood.TIRED), emptyList()).single()
        assertTrue(l.startsWith(FeelingLine.PREFIX) && "etwas müde" in l && "Trost" in l, l)
    }

    @Test fun emotionsOnlyWithoutComfortSentence() {
        val l = FeelingLine.compose(null, listOf(em(EmotionType.JOY), em(EmotionType.CURIOSITY))).single()
        assertTrue("Freude, Neugier" in l && "gemischt" in l && "Trost" !in l, l)
    }

    @Test fun cheerfulMoodYieldsToHurtFeeling() {
        val l = FeelingLine.compose(MoodState(DayMood.CHEERFUL), listOf(em(EmotionType.HURT, 2))).single()
        assertTrue("Eigentlich bist du heute gut gelaunt, aber gerade überwiegt: Kränkung" in l, l)
    }

    @Test fun hurtMoodAndHurtFeelingAppearOnce() {
        val l = FeelingLine.compose(MoodState(DayMood.HURT, base = DayMood.CALM), listOf(em(EmotionType.HURT, 2), em(EmotionType.DISAPPOINTMENT))).single()
        assertEquals(1, Regex("Kränkung|gekränkt").findAll(l).count(), l)
    }

    @Test fun hurtMoodWithoutRelationshipEventStillShown() {
        val l = FeelingLine.compose(MoodState(DayMood.HURT, base = DayMood.CALM), emptyList()).single()
        assertTrue("Kränkung" in l, l)
    }

    @Test fun compatibleMoodAndFeelingsCombine() {
        val l = FeelingLine.compose(MoodState(DayMood.THOUGHTFUL), listOf(em(EmotionType.GRATITUDE))).single()
        assertTrue("nachdenklich, dazu Dankbarkeit" in l, l)
    }

    @Test fun atMostThreeFeelings() {
        val l = FeelingLine.compose(null, listOf(EmotionType.JOY, EmotionType.RELIEF, EmotionType.CURIOSITY, EmotionType.PRIDE).map { em(it) }).single()
        assertTrue("Stolz" !in l, l)
    }

    @Test fun replaceInKeepsPositionAndLeavesOneLine() {
        val m = RelationshipModel("v", emotions = listOf(em(EmotionType.JOY).copy(lastUpdatedAt = 1_000)))
        val lines = listOf("Beziehung …", "Hintergrund …", "${FeelingLine.PREFIX} Freude. Du musst nicht alles aussprechen.", "Begrüßung …")
        val out = FeelingLine.replaceIn(lines, MoodState(DayMood.CHEERFUL), m, 2_000)
        assertEquals(4, out.size)
        assertTrue(out[2].startsWith(FeelingLine.PREFIX) && "gut gelaunt, dazu Freude" in out[2], out.toString())
        val noFeeling = FeelingLine.replaceIn(listOf("Beziehung …", "Hintergrund …", "Begrüßung …"), MoodState(DayMood.TIRED), RelationshipModel("v"), 2_000)
        assertEquals(1, noFeeling.count { it.startsWith(FeelingLine.PREFIX) })
        assertEquals(2, noFeeling.indexOfFirst { it.startsWith(FeelingLine.PREFIX) })
        assertEquals(listOf("a", "b"), FeelingLine.replaceIn(listOf("a", "b"), null, RelationshipModel("v"), 2_000))
    }
}
