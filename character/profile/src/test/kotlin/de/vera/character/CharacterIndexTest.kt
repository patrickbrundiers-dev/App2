package de.vera.character

import de.vera.character.CharacterIndex.Entry
import de.vera.character.CharacterIndex.Filter
import de.vera.character.CharacterIndex.Sort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CharacterIndexTest {
    private val now = 1_000_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun e(
        id: String, name: String, job: String = "", origin: String = "", interests: List<String> = emptyList(),
        preset: String? = null, fav: Boolean = false, created: Long = 0, used: Long? = null, short: String? = null,
    ): Entry {
        var s = CharacterSettings(presetId = preset)
        if (interests.isNotEmpty()) s = s.with("interessen", *interests.toTypedArray())
        if (short != null) s = s.with(CharacterIndex.KEY_SHORT, short)
        return Entry(id, name, 27, job, origin, settings = s, favorite = fav, createdAt = created, lastUsedAt = used)
    }

    private val lina = e("1", "Lina", job = "Fotografin", origin = "Köln", interests = listOf("fotografie", "kochen"), fav = true, created = 3, used = now - day)
    private val linda = e("2", "Linda", interests = listOf("musik"), preset = "schuechtern", created = 2, used = now - 30 * day)
    private val mara = e("3", "Mara", created = 1, short = "Spricht leise, lacht laut")
    private val cards = listOf(lina, linda, mara).map(CharacterIndex::card)

    private fun names(query: String = "", filter: Filter = Filter.All, sort: Sort = Sort.ALPHA) =
        CharacterIndex.apply(cards, query, filter, sort, now).map { it.entry.name }

    @Test fun subtitleUsesShortTextThenProfileThenPreset() {
        assertEquals("Fotografin · aus Köln", cards[0].subtitle)
        assertEquals("Die schüchterne Nachdenkliche", cards[1].subtitle)
        assertEquals("Spricht leise, lacht laut", cards[2].subtitle)
        assertEquals(listOf("Fotografie", "Kochen und Essen"), cards[0].tags)
        assertEquals(listOf("Die schüchterne Nachdenkliche", "Musik"), cards[1].tags)
    }

    @Test fun searchMatchesNameInterestJobAndIgnoresUmlauts() {
        assertEquals(listOf("Lina"), names("koln"))
        assertEquals(listOf("Lina"), names("KÖLN"))
        assertEquals(listOf("Lina"), names("foto"))
        assertEquals(listOf("Linda"), names("musik"))
        assertEquals(listOf("Lina", "Linda"), names("lin"))
        assertEquals(listOf("Linda"), names("linda"))
        assertEquals(emptyList(), names("xyz"))
        assertEquals(listOf("Lina", "Linda", "Mara"), names("  "))
    }

    @Test fun filters() {
        assertEquals(listOf("Lina"), names(filter = Filter.Favorites))
        assertEquals(listOf("Lina"), names(filter = Filter.Recent))
        assertEquals(listOf("Linda"), names(filter = Filter.FromPreset))
        assertEquals(listOf("Lina", "Mara"), names(filter = Filter.Own))
        assertEquals(listOf("Linda"), names(filter = Filter.Interest("Musik")))
        val available = CharacterIndex.availableFilters(cards, now)
        assertTrue(Filter.Favorites in available && Filter.Own in available && Filter.Interest("Kochen und Essen") in available)
        assertFalse(CharacterIndex.availableFilters(listOf(cards[2]), now).any { it == Filter.Favorites || it == Filter.Recent || it == Filter.Own })
    }

    @Test fun sorting() {
        assertEquals(listOf("Lina", "Linda", "Mara"), names(sort = Sort.RECENT))
        assertEquals(listOf("Lina", "Linda", "Mara"), names(sort = Sort.ADDED))
        assertEquals(listOf("Lina", "Linda", "Mara"), names(sort = Sort.ALPHA))
        val newFav = cards + CharacterIndex.card(e("4", "Zoe", fav = true, created = 9))
        assertEquals(listOf("Lina", "Zoe", "Linda", "Mara"), CharacterIndex.apply(newFav, "", Filter.All, Sort.FAVORITES, now).map { it.entry.name })
        assertEquals("Zoe", CharacterIndex.apply(newFav, "", Filter.All, Sort.ADDED, now).first().entry.name)
    }

    @Test fun profileLabelsSkipNeutralAndShortText() {
        val s = CharacterSettings()
            .with("sozial.extraversion", "0")
            .with("sozial.offenheit", "2")
            .with("eigenschaften", "humorvoll")
            .with(CharacterIndex.KEY_SHORT, "nicht hier")
        val labels = CharacterIndex.labels(s, Category.PERSONALITY)
        assertTrue("offen" in labels)
        assertTrue(labels.none { it.contains("introvertiert") || it.contains("extrovertiert") })
        assertTrue("nicht hier" !in labels)
    }

    @Test fun manyCharactersStayFast() {
        val many = (1..500).map { CharacterIndex.card(e("$it", "Figur $it", job = "Beruf $it", interests = listOf("musik"), used = now - it * 1000L)) }
        val t = System.nanoTime()
        repeat(10) { CharacterIndex.apply(many, "figur 4", Filter.All, Sort.RECENT, now) }
        assertTrue((System.nanoTime() - t) / 10 < 50_000_000, "Suche über 500 Figuren zu langsam")
    }
}
