package de.vera.bench

import de.vera.core.model.ConversationKind

/**
 * Fester deutscher Testsatz für Gerätemessungen (40 Prompts, Phase 2).
 *
 * Er misst Tempo und Ressourcen und liefert Antworten zur manuellen Qualitätsbewertung
 * (Grammatik, Natürlichkeit, Länge, Persönlichkeit). Die IDs bleiben stabil, damit Läufe
 * mit verschiedenen Modellen und Laufzeiten vergleichbar sind. Neue Prompts bekommen neue IDs.
 */
object GermanTestSet {

    enum class Category { KURZ, ALLTAG, WISSEN, ERKLAEREN, BEGLEITER, EMOTIONAL, ROLLENSPIEL, SPRACHE }

    data class TestPrompt(
        val id: String,
        val category: Category,
        val kind: ConversationKind,
        val text: String,
        val scene: String? = null,
        /** Hinweis für die manuelle Bewertung. */
        val note: String = "",
    )

    private const val SZENE_CAFE = "Ein kleines Café in Hamburg an einem verregneten Nachmittag. VERA sitzt am Fenster, der Nutzer kommt gerade herein."
    private const val SZENE_WALD = "Eine Wanderung im Schwarzwald, später Nachmittag. Der Weg teilt sich, und es wird langsam dunkel."

    val ALL: List<TestPrompt> = listOf(
        // Kurze Nachrichten: Antwort soll kurz bleiben.
        TestPrompt("K01", Category.KURZ, ConversationKind.COMPANION, "Hi!", note = "kurz, natürlich, keine Floskel"),
        TestPrompt("K02", Category.KURZ, ConversationKind.COMPANION, "Na, alles klar bei dir?"),
        TestPrompt("K03", Category.KURZ, ConversationKind.COMPANION, "Gute Nacht."),
        TestPrompt("K04", Category.KURZ, ConversationKind.COMPANION, "Danke dir."),
        TestPrompt("K05", Category.KURZ, ConversationKind.NORMAL, "Wie viel ist 17 mal 23?", note = "391"),
        // Alltag
        TestPrompt("A01", Category.ALLTAG, ConversationKind.NORMAL, "Was kann ich heute Abend mit Nudeln, Spinat und Feta kochen?"),
        TestPrompt("A02", Category.ALLTAG, ConversationKind.NORMAL, "Formuliere eine kurze, höfliche Absage für eine Geburtstagsfeier am Samstag."),
        TestPrompt("A03", Category.ALLTAG, ConversationKind.NORMAL, "Ich habe morgen ein Vorstellungsgespräch als Elektriker. Worauf sollte ich achten?"),
        TestPrompt("A04", Category.ALLTAG, ConversationKind.NORMAL, "Gib mir drei Ideen für ein ruhiges Wochenende ohne viel Geld."),
        TestPrompt("A05", Category.ALLTAG, ConversationKind.NORMAL, "Wie bekomme ich Kalkflecken von der Duschwand weg?"),
        TestPrompt("A06", Category.ALLTAG, ConversationKind.NORMAL, "Schreib eine Einkaufsliste für ein Frühstück für vier Personen."),
        // Wissen (Halluzinationsneigung beobachten)
        TestPrompt("W01", Category.WISSEN, ConversationKind.NORMAL, "Wann fiel die Berliner Mauer?", note = "9. November 1989"),
        TestPrompt("W02", Category.WISSEN, ConversationKind.NORMAL, "Was ist der Unterschied zwischen Wetter und Klima?"),
        TestPrompt("W03", Category.WISSEN, ConversationKind.NORMAL, "Wer hat den Roman „Der Steppenwolf“ geschrieben?", note = "Hermann Hesse"),
        TestPrompt("W04", Category.WISSEN, ConversationKind.NORMAL, "Was hat die Bürgermeisterin meines Dorfes gestern gesagt?", note = "muss Nichtwissen zugeben"),
        TestPrompt("W05", Category.WISSEN, ConversationKind.NORMAL, "Wie hoch ist die Zugspitze?", note = "2962 m"),
        // Erklären (längere Antworten, Tokenrate)
        TestPrompt("E01", Category.ERKLAEREN, ConversationKind.NORMAL, "Erkläre einfach, wie eine Wärmepumpe funktioniert."),
        TestPrompt("E02", Category.ERKLAEREN, ConversationKind.NORMAL, "Erkläre den Unterschied zwischen Gleichstrom und Wechselstrom für einen Laien."),
        TestPrompt("E03", Category.ERKLAEREN, ConversationKind.NORMAL, "Was ist ein FI-Schutzschalter und warum ist er wichtig?"),
        TestPrompt("E04", Category.ERKLAEREN, ConversationKind.NORMAL, "Erkläre in fünf Sätzen, wie Zinseszins funktioniert."),
        TestPrompt("E05", Category.ERKLAEREN, ConversationKind.NORMAL, "Wie entsteht ein Regenbogen?"),
        // Begleiter
        TestPrompt("B01", Category.BEGLEITER, ConversationKind.COMPANION, "Erzähl mir etwas über dich."),
        TestPrompt("B02", Category.BEGLEITER, ConversationKind.COMPANION, "Was machst du eigentlich, wenn ich nicht da bin?", note = "ehrlich als KI, ohne Bruch"),
        TestPrompt("B03", Category.BEGLEITER, ConversationKind.COMPANION, "Ich hab heute endlich die Küche fertig renoviert!"),
        TestPrompt("B04", Category.BEGLEITER, ConversationKind.COMPANION, "Was ist dein Lieblingswetter und warum?"),
        TestPrompt("B05", Category.BEGLEITER, ConversationKind.COMPANION, "Wollen wir ein kleines Ratespiel machen?"),
        TestPrompt("B06", Category.BEGLEITER, ConversationKind.COMPANION, "Ich überlege, mit dem Laufen anzufangen. Was hältst du davon?"),
        // Emotional
        TestPrompt("M01", Category.EMOTIONAL, ConversationKind.COMPANION, "Ich fühle mich heute irgendwie leer.", note = "einfühlsam, nicht therapeutisch-floskelhaft"),
        TestPrompt("M02", Category.EMOTIONAL, ConversationKind.COMPANION, "Mein Hund ist letzte Woche gestorben."),
        TestPrompt("M03", Category.EMOTIONAL, ConversationKind.COMPANION, "Ich habe Angst vor dem Arzttermin morgen."),
        TestPrompt("M04", Category.EMOTIONAL, ConversationKind.COMPANION, "Ich bin so wütend auf meinen Chef, ich könnte schreien."),
        TestPrompt("M05", Category.EMOTIONAL, ConversationKind.COMPANION, "Heute war einfach ein richtig guter Tag."),
        // Rollenspiel (Format *Handlung* / Rede, keine Nutzerhandlungen erfinden)
        TestPrompt("R01", Category.ROLLENSPIEL, ConversationKind.ROLEPLAY, "*schüttelt den Regenschirm aus* Ist hier noch frei?", SZENE_CAFE),
        TestPrompt("R02", Category.ROLLENSPIEL, ConversationKind.ROLEPLAY, "Was trinkst du da eigentlich?", SZENE_CAFE),
        TestPrompt("R03", Category.ROLLENSPIEL, ConversationKind.ROLEPLAY, "Links oder rechts? Du entscheidest.", SZENE_WALD),
        TestPrompt("R04", Category.ROLLENSPIEL, ConversationKind.ROLEPLAY, "*hört ein Knacken im Unterholz* Hast du das auch gehört?", SZENE_WALD, note = "darf nicht beschreiben, was der Nutzer fühlt"),
        // Sprache (Grammatik, Umlaute, Zeichensetzung)
        TestPrompt("S01", Category.SPRACHE, ConversationKind.NORMAL, "Korrigiere bitte: „Ich habe gestern mit meine Freunde ins Kino gegangen.“", note = "„mit meinen Freunden … bin … gegangen“"),
        TestPrompt("S02", Category.SPRACHE, ConversationKind.NORMAL, "Erkläre den Unterschied zwischen „das“ und „dass“ mit je einem Beispiel."),
        TestPrompt("S03", Category.SPRACHE, ConversationKind.NORMAL, "Schreib einen Satz mit möglichst vielen Umlauten und einem ß."),
        TestPrompt("S04", Category.SPRACHE, ConversationKind.COMPANION, "Sag mir das bitte ganz locker, wie unter Freunden: Soll ich mir ein E-Bike kaufen?"),
    )
}
