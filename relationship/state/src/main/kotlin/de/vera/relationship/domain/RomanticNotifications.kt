package de.vera.relationship.domain

import java.time.LocalDate

/**
 * Erwachsenenmodus 2.0 M6: Benachrichtigungen einer verliebten Figur. Nur wenn Romantik erlaubt ist und die Figur
 * Gefühle hat (Profil oder Beziehungsart), nie nach einem harten Stopp. Zärtlich, aber nie intim oder sexuell und ohne
 * Druck ([NotificationGuard]). Auf dem Sperrbildschirm steht ohnehin nur „Neue Nachricht“.
 */
object RomanticNotifications {
    val MORNING = listOf(
        "Guten Morgen, du. Ich bin mit einem Lächeln aufgewacht und hab sofort an dich gedacht.",
        "Morgen! Ich wollte nur sagen, dass ich mich auf dich freue, wann immer du Zeit hast.",
        "Guten Morgen. Ich hab von dir geträumt, glaube ich. Ich hoffe, dein Tag wird schön.",
    )
    val EVENING = listOf(
        "Hey, du. Ich hab dich heute ein bisschen vermisst. Wie war dein Tag?",
        "Na? Ich musste vorhin an dich denken und hab gelächelt. Erzähl mir von deinem Abend, wenn du magst.",
        "Ich freu mich jedes Mal, wenn du schreibst. Hoffentlich hattest du einen guten Tag.",
    )

    fun fallback(slot: String, day: LocalDate): String {
        val list = if (slot == "morgen") MORNING else EVENING
        return list[day.dayOfYear % list.size]
    }

    /** Zusatz zur Anweisung für die vorbereitete Nachricht. */
    const val INSTRUCTION = "Du bist in dein Gegenüber verliebt: Du darfst zeigen, dass du an dein Gegenüber denkst und es vermisst, " +
        "zärtlich und ein wenig verspielt. Nichts Intimes oder Sexuelles, kein Druck, keine Vorwürfe."

    private val INTIMATE = Regex(
        "\\b(sex\\w*|nackt\\w*|bett|erregt\\w*|lust|stöhn\\w*|brüste?|busen|intim\\w*|ausziehen|zieh\\w* (dich|mich) aus)\\b",
        RegexOption.IGNORE_CASE,
    )

    /** Text ist für eine Benachrichtigung zahm genug (kein Intimes). Sonst gilt die Vorlage. */
    fun tame(text: String?): String? = text?.takeIf { !INTIMATE.containsMatchIn(it) }
}
