package de.vera.character

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Patrick 2026-12-10: „heimlich verliebt“ wirkt nur, wo Romantik erlaubt ist, und nie bei „nur Freundschaft“. */
class SecretLoveTest {
    private val s = CharacterSettings().with("romantik.gefuehle", "heimlich")
    private fun text(c: ProfileCompiler.Compiled) = c.lines.joinToString("\n")

    @Test
    fun secretLoveOnlyWhenRomanceAllowed() {
        assertTrue("heimlich in dein Gegenüber verliebt" in text(ProfileCompiler.compile(s, ProfileCompiler.Context(romanceAllowed = true))))
        assertFalse("verliebt" in text(ProfileCompiler.compile(s, ProfileCompiler.Context(romanceAllowed = false))))
        assertFalse("verliebt" in text(ProfileCompiler.compile(s.copy(friendshipOnly = true), ProfileCompiler.Context(romanceAllowed = true))))
    }
}
