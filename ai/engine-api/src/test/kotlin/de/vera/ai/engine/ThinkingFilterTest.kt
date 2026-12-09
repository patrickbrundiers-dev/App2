package de.vera.ai.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class ThinkingFilterTest {
    private val raw = "<|channel>thought\n<channel|>Mir geht es auch gut, danke der Nachfrage."

    @Test fun stripsEmptyThoughtChannel() {
        assertEquals("Mir geht es auch gut, danke der Nachfrage.", ThinkingFilter.strip(raw))
    }

    @Test fun worksWhenMarkersAreSplitAcrossChunks() {
        for (size in 1..7) {
            val f = ThinkingFilter()
            val out = raw.chunked(size).joinToString("") { f.push(it) } + f.flush()
            assertEquals("Mir geht es auch gut, danke der Nachfrage.", out, "Stückgröße $size")
        }
    }

    @Test fun hidesThoughtContentAndKeepsNormalText() {
        val f = ThinkingFilter()
        val out = listOf("Hallo <", "|channel>thought\nIch überlege ", "lange<chan", "nel|>\nDa bin ich.", " Und < 3 ist ok").joinToString("") { f.push(it) } + f.flush()
        assertEquals("Hallo Da bin ich. Und < 3 ist ok", out)
    }

    @Test fun unclosedChannelShowsNothing() {
        val f = ThinkingFilter()
        assertEquals("", f.push("<|channel>thought\nnoch am Denken") + f.flush())
    }

    @Test fun plainTextIsUntouched() {
        assertEquals("Ganz normaler Text <3", ThinkingFilter.strip("Ganz normaler Text <3"))
    }
}
