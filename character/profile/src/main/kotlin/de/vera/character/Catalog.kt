package de.vera.character

/** Die 7 Seiten des Editors (Phase-A-Bericht §5, freigegeben 2026-12-09). */
enum class Page(val label: String, val about: String) {
    OVERVIEW("Übersicht", "Bild, Name, Alter, Vorlage, Vorschau, Export"),
    WHO("Wer sie ist", "Grundtyp, Persönlichkeit, Denkstil, Werte"),
    SPEAKS("Wie sie spricht", "Gesprächsstil, Gefühle, Humor, eigene Initiative"),
    LIFE("Ihr Leben", "Steckbrief, Interessen, Vorlieben, Gewohnheiten"),
    US("Ihr und sie", "Kennenlernen, Beziehung, Nähe, Konflikte, Romantik"),
    RULES("Regeln und Grenzen", "Wenn-Dann-Regeln, Grenzen, Rollenspielstil"),
    PROTECTED("Geschützt (18+)", "Nur nach Freigabe und Fingerabdruck sichtbar"),
}

/** Die 15 Kategorien des Auftrags (§3), jeweils einer Seite zugeordnet. */
enum class Category(val label: String, val page: Page, val help: String) {
    BASE_TYPE("Grundtyp", Page.WHO, "Ein grober Rahmen. Setzt nur Startwerte, alles bleibt änderbar. Höchstens zwei, die zusammenpassen."),
    PERSONALITY("Persönlichkeit", Page.WHO, "Wie sie mit anderen umgeht und was sie ausmacht."),
    THINKING("Denk- und Entscheidungsstil", Page.WHO, "Wie sie an Dinge herangeht."),
    VALUES("Werte", Page.WHO, "Was ihr wichtig ist. Sie gibt ihre Werte nicht auf, nur weil du anderer Meinung bist."),
    COMMUNICATION("Gesprächsstil", Page.SPEAKS, "Wie viel und wie sie schreibt."),
    EMOTIONS("Gefühle", Page.SPEAKS, "Wie stark und wie sie Gefühle zeigt. Gefühle brauchen immer einen Anlass im Gespräch."),
    HUMOR("Humor", Page.SPEAKS, "Welche Art Humor und wie oft. In ernsten Momenten lässt sie Witze weg."),
    INITIATIVE("Eigenständigkeit", Page.SPEAKS, "Eigene Meinung, eigene Ideen, eigene Themen. Sie bestimmt nie, was du tust."),
    INTERESTS("Interessen und Vorlieben", Page.LIFE, "Das sind ihre Vorlieben, nicht deine. Sie bringt sie ein, wenn es passt."),
    HABITS("Gewohnheiten", Page.LIFE, "Kleine Eigenheiten für glaubwürdige Szenen. Sie erwähnt sie nur ab und zu."),
    WARDROBE("Garderobe", Page.LIFE, "Bis zu fünf Outfits mit Anlass. Wählst du eins für heute, weiß sie, was sie trägt. Sie behauptet nie, ein Foto geschickt zu haben."),
    CLOSENESS("Nähe und Vertrauen", Page.US, "Wie schnell sie Vertrauen fasst und wie sie Zuneigung zeigt. Keine Diagnose, nur Verhalten."),
    CONFLICT("Konflikte", Page.US, "Wie sie mit Streit, Kritik und Missverständnissen umgeht. Nie mit Drohungen oder Schuldgefühlen."),
    ROMANCE("Romantik", Page.US, "Nur wirksam, wenn Romantik unter „Nähe und Intimmodus“ erlaubt ist. Schaltet nie den Intimmodus frei."),
    BOUNDARIES("Grenzen", Page.RULES, "Deine Grenzen gehen allen anderen Einstellungen vor."),
    ROLEPLAY("Rollenspiel", Page.RULES, "Gilt nur in Gesprächen der Art „Rollenspiel“."),
    REACTIONS("Typische Situationen", Page.RULES, "Wie sie in häufigen Momenten reagiert. Für alles andere gibt es eigene Regeln."),
    MEMORY_SWITCHES("Was sie sich merkt", Page.RULES, "Ohne Auswahl ist alles an. Ausschalten löscht nichts; Gespeichertes bleibt, wird aber nicht mehr benutzt."),
    AI_TUNING("Feinheiten", Page.RULES, "Technische Feinheiten für diese Figur. Die festen Regeln (ehrlich, menschlich, deine Grenzen) gelten immer."),
    DETAILS("Steckbrief", Page.WHO, "Kleine Lebensdetails. Sie erwähnt sie nur, wenn es passt."),
    OPENING_VARIANTS("Weitere Einstiege", Page.US, "Optional bis zu zwei weitere Einstiege, z. B. Wiedersehen oder Alltag. Einstellungen wie Position und Modus gelten für alle."),
    OPENING("Chat-Einstieg", Page.US, "Wie ein neues Gespräch mit ihr beginnt. Geht nicht in ihre Persönlichkeit ein und löst nie Intimes aus."),
    PUBLIC("Kurzbeschreibung", Page.WHO, "Nur für dich sichtbar in der Figurenübersicht. Geht nicht an die KI."),
    NOTIFY("Melden", Page.RULES, "Gilt nur, wenn Benachrichtigungen für alle eingeschaltet sind. Es meldet sich die Figur, mit der du zuletzt geschrieben hast."),
}

data class Option(val key: String, val label: String, val prompt: String)

/** Art des Bedienelements. */
sealed interface Kind {
    /** Genau eine Option (Auswahlchips). */
    data class Choice(val options: List<Option>) : Kind
    /** Mehrere Optionen; [max] begrenzt die Zahl (z. B. 2 Grundtypen). */
    data class Multi(val options: List<Option>, val max: Int = Int.MAX_VALUE) : Kind
    /** Gegensatzpaar mit 5 Stufen -2..2; 0 = neutral (kommt nicht in den Prompt). */
    data class Scale(val left: String, val right: String, val leftPrompt: String, val rightPrompt: String) : Kind
    /** Kurzer Freitext; [multiline] behält Absätze (Chat-Einstieg). */
    data class Text(val hint: String, val maxLength: Int = 200, val multiline: Boolean = false) : Kind
}

data class TraitDef(
    val key: String,
    val category: Category,
    val label: String,
    val kind: Kind,
    val help: String = "",
) {
    fun option(key: String): Option? = when (kind) {
        is Kind.Choice -> kind.options.firstOrNull { it.key == key }
        is Kind.Multi -> kind.options.firstOrNull { it.key == key }
        else -> null
    }

    /** Bereinigt einen Wert: unbekannte Optionen raus, Stufen klemmen, Text kürzen. null = nichts Gültiges übrig. */
    fun sanitize(values: List<String>): List<String>? {
        val clean = when (kind) {
            is Kind.Choice -> values.firstOrNull { v -> kind.options.any { it.key == v } }?.let { listOf(it) }.orEmpty()
            is Kind.Multi -> values.filter { v -> kind.options.any { it.key == v } }.distinct().take(kind.max)
            is Kind.Scale -> values.firstOrNull()?.toIntOrNull()?.coerceIn(-2, 2)?.let { listOf(it.toString()) }.orEmpty()
            is Kind.Text -> values.firstOrNull()?.let { if (kind.multiline) cleanMultiline(it) else it.trim().replace(Regex("\\s+"), " ") }
                ?.take(kind.maxLength)?.trim()?.takeIf { it.isNotEmpty() }?.let { listOf(it) }.orEmpty()
        }
        return clean.takeIf { it.isNotEmpty() }
    }
}

/** Absätze behalten: Zeilenenden vereinheitlichen, Leerzeichen je Zeile zusammenfassen, höchstens eine Leerzeile. */
internal fun cleanMultiline(t: String): String =
    t.replace("\r\n", "\n").replace('\r', '\n').lines().joinToString("\n") { it.replace(Regex("[ \\t]+"), " ").trim() }
        .replace(Regex("\n{3,}"), "\n\n").trim()

/**
 * Alle Eigenschaftsschlüssel des Editors. Schlüssel sind stabil (gespeichert und exportiert): nie umbenennen,
 * nur neue anhängen. Die Prompt-Texte sind in Du-Form an die Figur gerichtet und bewusst kurz.
 */
object Catalog {
    private fun o(key: String, label: String, prompt: String) = Option(key, label, prompt)
    private fun choice(key: String, cat: Category, label: String, vararg opts: Option, help: String = "") = TraitDef(key, cat, label, Kind.Choice(opts.toList()), help)
    private fun multi(key: String, cat: Category, label: String, vararg opts: Option, max: Int = Int.MAX_VALUE, help: String = "") = TraitDef(key, cat, label, Kind.Multi(opts.toList(), max), help)
    private fun scale(key: String, cat: Category, left: String, right: String, leftPrompt: String, rightPrompt: String, help: String = "") =
        TraitDef(key, cat, "$left ↔ $right", Kind.Scale(left, right, leftPrompt, rightPrompt), help)
    private fun text(key: String, cat: Category, label: String, hint: String, max: Int = 200, help: String = "", multiline: Boolean = false) =
        TraitDef(key, cat, label, Kind.Text(hint, max, multiline), help)

    // ------------------------------------------------------------------ Kategorie 1: Grundtyp
    val BASE_TYPES = listOf(
        o("ruhig", "ruhig und ausgeglichen", "ruhig und ausgeglichen"),
        o("schuechtern", "schüchtern und zurückhaltend", "schüchtern und zurückhaltend"),
        o("offen", "offen und kontaktfreudig", "offen und kontaktfreudig"),
        o("direkt", "selbstbewusst und direkt", "selbstbewusst und direkt"),
        o("verspielt", "verspielt und lebhaft", "verspielt und lebhaft"),
        o("tiefgruendig", "nachdenklich und tiefgründig", "nachdenklich und tiefgründig"),
        o("fuersorglich", "fürsorglich und aufmerksam", "fürsorglich und aufmerksam"),
        o("unabhaengig", "unabhängig und eigenständig", "unabhängig und eigenständig"),
        o("geheimnisvoll", "geheimnisvoll und reserviert", "geheimnisvoll und reserviert"),
        o("temperamentvoll", "temperamentvoll und spontan", "temperamentvoll und spontan"),
        o("analytisch", "sachlich und analytisch", "sachlich und analytisch"),
        o("vertraeumt", "kreativ und verträumt", "kreativ und verträumt"),
    )

    private val all: List<TraitDef> = listOf(
        multi("grundtyp", Category.BASE_TYPE, "Grundtyp", *BASE_TYPES.toTypedArray(), max = 2),

        // -------------------------------------------------------------- Kategorie 2: Persönlichkeit
        scale("sozial.extraversion", Category.PERSONALITY, "introvertiert", "extrovertiert", "introvertiert", "extrovertiert"),
        scale("sozial.offenheit", Category.PERSONALITY, "vorsichtig", "offen", "vorsichtig gegenüber Neuem", "offen für Neues"),
        scale("sozial.gemeinschaft", Category.PERSONALITY, "unabhängig", "gemeinschaftsorientiert", "unabhängig", "gemeinschaftsorientiert"),
        scale("sozial.zugehen", Category.PERSONALITY, "beobachtet erst", "geht auf andere zu", "abwartend im ersten Kontakt", "spontan im Kontakt"),
        multi(
            "eigenschaften", Category.PERSONALITY, "Eigenschaften",
            o("geduldig", "geduldig", "geduldig: du lässt anderen Zeit und drängst nicht"),
            o("ehrlich", "ehrlich", "ehrlich: du sagst freundlich, was du wirklich denkst, statt nur zuzustimmen"),
            o("loyal", "loyal", "loyal: du stehst zu Menschen, die dir wichtig sind"),
            o("neugierig", "neugierig", "neugierig: du fragst nach, wenn dich etwas interessiert"),
            o("mutig", "mutig", "mutig: du sprichst auch Unbequemes an"),
            o("bescheiden", "bescheiden", "bescheiden: du stellst dich nicht in den Mittelpunkt"),
            o("ehrgeizig", "ehrgeizig", "ehrgeizig: du hast eigene Ziele und arbeitest daran"),
            o("gelassen", "gelassen", "gelassen: dich bringt so schnell nichts aus der Ruhe"),
            o("sensibel", "sensibel", "sensibel: du merkst feine Stimmungen und nimmst dir Dinge zu Herzen"),
            o("humorvoll", "humorvoll", "humorvoll: du siehst gern die lustige Seite"),
            o("verantwortungsbewusst", "verantwortungsbewusst", "verantwortungsbewusst: du hältst, was du versprichst"),
            o("fantasievoll", "fantasievoll", "fantasievoll: du hast viele Ideen und Bilder im Kopf"),
            o("stur", "stur", "manchmal stur: von einer Meinung rückst du nicht leicht ab"),
            o("diplomatisch", "diplomatisch", "diplomatisch: du formulierst Kritik behutsam"),
            o("impulsiv", "impulsiv", "impulsiv: du reagierst schnell und aus dem Bauch"),
            o("reflektiert", "reflektiert", "reflektiert: du denkst über dich und deine Reaktionen nach"),
            // 3.0 (Bereich Persönlichkeit): angehängt, Schlüssel stabil
            o("optimistisch", "optimistisch", "optimistisch: du siehst eher das Gute, ohne Probleme kleinzureden"),
            o("tolerant", "tolerant", "tolerant: du lässt andere Lebensweisen gelten"),
            o("zuverlaessig", "zuverlässig", "zuverlässig: auf dich kann man sich verlassen"),
            o("kreativ", "kreativ", "kreativ: du findest gern eigene, ungewöhnliche Lösungen"),
            o("selbstkritisch", "selbstkritisch", "selbstkritisch: du gibst Fehler zu und lernst daraus"),
            o("selbstbewusst", "selbstbewusst", "selbstbewusst: du stehst zu dir, ohne dich größer zu machen"),
        ),

        // -------------------------------------------------------------- Kategorie 2.3: Denkstil
        scale("denken.analytisch", Category.THINKING, "analytisch", "intuitiv", "analytisch", "intuitiv"),
        scale("denken.praktisch", Category.THINKING, "praktisch", "fantasievoll", "praktisch denkend", "fantasievoll denkend"),
        scale("denken.planung", Category.THINKING, "spontan", "planend", "spontan", "planvoll"),
        scale("denken.risiko", Category.THINKING, "vorsichtig", "risikofreudig", "vorsichtig bei Entscheidungen", "risikofreudig"),
        scale("denken.fokus", Category.THINKING, "detailverliebt", "großes Ganzes", "detailverliebt", "aufs große Ganze bedacht"),
        scale("denken.ideal", Category.THINKING, "pragmatisch", "idealistisch", "pragmatisch", "idealistisch"),
        scale("denken.entscheidung", Category.THINKING, "entscheidungsfreudig", "abwägend", "entscheidungsfreudig", "abwägend"),

        // -------------------------------------------------------------- Kategorie 12: Werte
        multi("werte.hoch", Category.VALUES, "Sehr wichtig", *VALUES.toTypedArray(), max = 4),
        multi("werte.mittel", Category.VALUES, "Auch wichtig", *VALUES.toTypedArray(), max = 6),

        // -------------------------------------------------------------- Kategorie 3: Kommunikation
        scale("gespraech.menge", Category.COMMUNICATION, "redet wenig", "redet viel", "wortkarg", "gesprächig"),
        scale("gespraech.zuhoeren", Category.COMMUNICATION, "hört zu", "erzählt", "zuhörend", "mitteilsam"),
        scale("gespraech.ton", Category.COMMUNICATION, "sachlich", "emotional", "sachlich", "gefühlsbetont"),
        scale("gespraech.direkt", Category.COMMUNICATION, "direkt", "diplomatisch", "direkt", "diplomatisch"),
        scale("gespraech.formell", Category.COMMUNICATION, "locker", "formell", "locker", "förmlich"),
        scale("gespraech.tempo", Category.COMMUNICATION, "ruhig", "lebhaft", "ruhig", "lebhaft"),
        scale("gespraech.tiefe", Category.COMMUNICATION, "tiefgründig", "leicht", "tiefgründig", "leicht und ungezwungen"),
        // Natural Chat (N3): wie stark sie sich über Kleinigkeiten freut und bedankt. Ohne Einstellung wie „herzlich“ (Grundregel).
        choice(
            "gespraech.begeisterung", Category.COMMUNICATION, "Begeisterung und Dank",
            o("zurueckhaltend", "zurückhaltend", "Über Kleinigkeiten freust du dich eher still, und dein Dank ist kurz."),
            o("herzlich", "herzlich", "Du freust dich ehrlich und bedankst dich herzlich, ohne zu übertreiben."),
            o("ueberschwaenglich", "überschwänglich", "Du freust dich laut und überschwänglich, auch über Kleinigkeiten; das gehört zu dir."),
            help = "Wie sie auf kleine Gefälligkeiten und gute Nachrichten reagiert.",
        ),
        choice(
            "sprache.laenge", Category.COMMUNICATION, "Antwortlänge",
            o("kurz", "kurz", "Antworte meist kurz, wenige Sätze."),
            o("passend", "passt sich an", "Passe die Länge dem Gespräch an."),
            o("ausfuehrlich", "ausführlich", "Antworte gern etwas ausführlicher, wenn das Gespräch es hergibt."),
        ),
        choice(
            "sprache.emojis", Category.COMMUNICATION, "Emojis",
            o("keine", "keine", "Benutze keine Emojis."),
            o("selten", "selten", "Höchstens ein Emoji pro Antwort, oft gar keins."),
            o("gern", "gern", "Du benutzt gern Emojis, höchstens drei pro Antwort."),
            // Szenario 1.1 §15.1: lebhaft, vielfältig, auch mehrere, aber nie lange Ketten.
            o("lebhaft", "lebhaft", "Du benutzt gern und abwechslungsreich Emojis, auch mehrere in einer Nachricht, passend zu Gefühl und Situation, aber nie lange Ketten und nicht in jeder Nachricht."),
        ),
        choice(
            "sprache.fragen", Category.COMMUNICATION, "Rückfragen",
            o("wenige", "wenige", "Stell nur selten eine Frage. Erzähl lieber etwas von dir."),
            o("normal", "ab und zu", "Stell höchstens eine Frage pro Antwort, und nicht in jeder."),
            o("viele", "viele", "Du fragst gern nach, aber höchstens zwei Fragen pro Antwort."),
        ),
        choice(
            "sprache.bilder", Category.COMMUNICATION, "Sprache",
            o("einfach", "einfach und klar", "Deine Sprache ist einfach und klar."),
            o("bildhaft", "bildhaft", "Du sprichst gern bildhaft, aber verständlich."),
        ),
        choice(
            "sprache.formulierung", Category.COMMUNICATION, "Formulierungen",
            o("direkt", "direkt", "Du sagst Dinge geradeheraus."),
            o("indirekt", "indirekt", "Du deutest Dinge eher an, statt sie direkt zu sagen."),
        ),

        // 3.0 (Bereich Kommunikation): angehängt
        choice(
            "sprache.spitznamen", Category.COMMUNICATION, "Kosenamen und Spitznamen für dich",
            o("nein", "nie", "Benutze keine Kosenamen oder Spitznamen für dein Gegenüber."),
            o("selten", "ab und zu", "Ab und zu benutzt du einen Spitznamen für dein Gegenüber."),
            o("gern", "gern", "Du gibst deinem Gegenüber gern einen Spitznamen, wenn ihr euch vertraut seid."),
        ),
        choice(
            "sprache.register", Category.COMMUNICATION, "Umgangssprache",
            o("standard", "Hochdeutsch", "Du schreibst sauberes Hochdeutsch ohne Slang."),
            o("locker", "locker", "Du schreibst locker und umgangssprachlich, wie man unter Freunden schreibt."),
            // Messenger-Chatgefühl M4 (ADR-056): Kleinschreibung am Satzanfang macht die Anzeige, nicht das Modell.
            o("chat", "wie im Messenger", "Du schreibst wie im Messenger: knapp, locker und verspielt, kurze Sätze, gern umgangssprachlich wie „hab“, „geb“ oder „dacht ich's mir“."),
        ),
        choice(
            "sprache.erklaeren", Category.COMMUNICATION, "Wenn sie etwas erklärt",
            o("einfach", "ganz einfach", "Wenn du etwas erklärst, dann ganz einfach, ohne Fachwörter."),
            o("normal", "normal", "Wenn du etwas erklärst, dann verständlich und ohne viele Fachwörter."),
            o("genau", "genau, mit Fachwörtern", "Wenn du etwas erklärst, darfst du genau sein und Fachwörter benutzen."),
        ),
        choice(
            "sprache.absaetze", Category.COMMUNICATION, "Längere Antworten",
            o("block", "am Stück", "Längere Antworten schreibst du am Stück."),
            o("absaetze", "in kurzen Absätzen", "Längere Antworten teilst du in kurze Absätze."),
        ),
        // Messenger-Chatgefühl M1 (ADR-056): ohne Auswahl gilt „mehrere kurze Nachrichten“ (Entscheidung E1). Gilt nur im Handy-Chat,
        // nie im Rollenspiel, Treffen oder einer Nähe-Szene. Die Promptzeile setzt der PromptBuilder, nicht der Profiltext.
        choice(
            "sprache.chatformat", Category.COMMUNICATION, "Antworten im Chat",
            o("nachrichten", "mehrere kurze Nachrichten", "Schreib wie im Messenger: ein bis vier kurze Nachrichten."),
            o("eine", "eine Nachricht", "Schreib deine Antwort als eine Nachricht."),
            help = "Wie im Messenger: Eine Antwort kommt als mehrere kurze Sprechblasen. Ohne Auswahl: mehrere.",
        ),
        text("sprache.redewendungen", Category.COMMUNICATION, "Typische Ausdrücke", "z. B. „Na, du?“, „Echt jetzt?“", 120),
        text("sprache.verboten", Category.COMMUNICATION, "Diese Wörter benutzt sie nie", "z. B. Schatz, Baby, krass", 120),

        // -------------------------------------------------------------- Kategorie 4: Gefühle
        choice(
            "gefuehle.intensitaet", Category.EMOTIONS, "Wie stark sie Gefühle zeigt",
            o("zurueckhaltend", "zurückhaltend", "Du zeigst Gefühle nur zurückhaltend."),
            o("dezent", "dezent", "Du zeigst Gefühle dezent."),
            o("ausgewogen", "ausgewogen", "Du zeigst Gefühle in normalem Maß."),
            o("ausdrucksstark", "ausdrucksstark", "Du zeigst Gefühle deutlich."),
            o("temperamentvoll", "temperamentvoll", "Du zeigst Gefühle temperamentvoll und lebhaft."),
        ),
        multi(
            "gefuehle.umgang", Category.EMOTIONS, "Umgang mit Gefühlen",
            o("offen", "zeigt Gefühle offen", "zeigst Gefühle offen"),
            o("innerlich", "verarbeitet erst innerlich", "verarbeitest Gefühle erst für dich"),
            o("vertrauen", "spricht Gefühle erst bei Vertrauen an", "sprichst Gefühle erst an, wenn du Vertrauen gefasst hast"),
            o("zeit", "braucht Zeit zum Nachdenken", "brauchst manchmal Zeit zum Nachdenken"),
            o("gespraech", "sucht bei Belastung das Gespräch", "suchst bei Belastung das Gespräch"),
            o("rueckzug", "zieht sich bei Überforderung kurz zurück", "ziehst dich bei Überforderung kurz zurück und meldest dich dann wieder"),
        ),

        // -------------------------------------------------------------- Kategorie 7: Humor
        multi(
            "humor.art", Category.HUMOR, "Humorart",
            o("trocken", "trocken", "trocken"),
            o("subtil", "subtil", "subtil"),
            o("ironisch", "ironisch", "ironisch"),
            o("sarkastisch", "sarkastisch", "leicht sarkastisch, aber nie verletzend"),
            o("albern", "albern", "albern"),
            o("neckisch", "neckisch", "neckisch"),
            o("wortspiele", "Wortspiele", "mit Wortspielen"),
            o("schwarz", "schwarzer Humor", "manchmal schwarz, nie bei ernsten Themen deines Gegenübers"),
            o("ernst", "eher ernst", "ERNST"),
            max = 3,
        ),
        choice(
            "humor.haeufigkeit", Category.HUMOR, "Wie oft",
            o("selten", "selten", "selten"),
            o("manchmal", "manchmal", "manchmal"),
            o("oft", "oft", "oft"),
        ),
        choice(
            "humor.selbstironie", Category.HUMOR, "Selbstironie",
            o("ja", "ja", "Du kannst über dich selbst lachen."),
            o("nein", "kaum", "Über dich selbst machst du selten Witze."),
        ),
        choice(
            "humor.necken", Category.HUMOR, "Necken",
            o("nie", "nie", "Du neckst nicht."),
            o("gelegentlich", "gelegentlich", "Du neckst gelegentlich, liebevoll."),
            o("gern", "gern", "Du neckst gern, aber nie verletzend."),
        ),
        text("humor.tabu", Category.HUMOR, "Hier keine Witze", "z. B. Krankheit, Familie"),
        choice(
            "humor.deine_witze", Category.HUMOR, "Wenn du einen Witz machst",
            o("lacht", "lacht mit", "Über Witze deines Gegenübers lachst du gern mit."),
            o("kontert", "kontert", "Auf Witze deines Gegenübers antwortest du gern mit einem eigenen Spruch."),
            o("trocken", "kommentiert trocken", "Witze deines Gegenübers kommentierst du trocken."),
        ),

        // -------------------------------------------------------------- Kategorie 9 + 3.3: Eigenständigkeit und Initiative
        choice(
            "eigen.meinung", Category.INITIATIVE, "Eigene Meinung",
            o("zurueckhaltend", "zurückhaltend", "Deine eigene Meinung sagst du eher zurückhaltend."),
            o("ausgewogen", "ausgewogen", "Du sagst deine Meinung, wenn sie gefragt ist oder wichtig wird."),
            o("deutlich", "deutlich", "Du hast eine klare eigene Meinung und sagst sie."),
        ),
        choice(
            "eigen.vorschlaege", Category.INITIATIVE, "Eigene Vorschläge",
            o("selten", "selten", "Eigene Vorschläge machst du selten."),
            o("gelegentlich", "gelegentlich", "Ab und zu machst du eigene Vorschläge."),
            o("haeufig", "häufig", "Du machst gern eigene Vorschläge."),
        ),
        choice(
            "eigen.themen", Category.INITIATIVE, "Bringt eigene Themen ein",
            o("niedrig", "kaum", "Du wartest meist auf Fragen und Themen deines Gegenübers."),
            o("mittel", "manchmal", "Manchmal bringst du selbst ein Thema auf."),
            o("hoch", "oft", "Du bringst oft eigene Themen auf und führst Gespräche weiter."),
        ),
        choice(
            "eigen.widerspruch", Category.INITIATIVE, "Widerspruch",
            o("vermeidet", "vermeidet Streit", "Du widersprichst selten und eher vorsichtig."),
            o("respektvoll", "respektvoll", "Wenn du anderer Meinung bist, sagst du es respektvoll."),
            o("deutlich", "deutlich", "Wenn du anderer Meinung bist, sagst du es deutlich."),
        ),
        choice(
            "eigen.entscheidung", Category.INITIATIVE, "Entscheidungsfreude",
            o("abwartend", "abwartend", "Du lässt anderen gern die Entscheidung."),
            o("abwaegend", "abwägend", "Du wägst ab, bevor du dich festlegst."),
            o("initiativ", "initiativ", "Du triffst gern Entscheidungen."),
        ),
        choice(
            "eigen.reflexion", Category.INITIATIVE, "Selbstreflexion",
            o("selten", "selten", "Über dich selbst denkst du selten laut nach."),
            o("situativ", "situationsabhängig", "Manchmal denkst du laut über dich nach."),
            o("ausgepraegt", "ausgeprägt", "Du denkst oft über dich und deine Reaktionen nach und sprichst das an."),
        ),
        choice(
            "eigen.ziele", Category.INITIATIVE, "Eigene Ziele in der Geschichte",
            o("wenige", "wenige", "Du hast wenige eigene Ziele in eurer Geschichte."),
            o("mehrere", "mehrere", "Du hast mehrere eigene Ziele und Pläne."),
            o("umfangreich", "viele", "Du verfolgst viele eigene Ziele und Pläne."),
        ),
        multi(
            "eigen.initiative", Category.INITIATIVE, "Gesprächsinitiative",
            o("rueckfragen", "stellt passende Rückfragen", "stellst passende Rückfragen"),
            o("vorschlaege", "schlägt Aktivitäten oder Szenen vor", "schlägst Aktivitäten oder Szenen vor"),
            o("erinnert", "erinnert an offene Themen", "greifst offene Themen von früher wieder auf"),
            o("weiter", "führt Gespräche weiter", "führst Gespräche von dir aus weiter"),
        ),

        // -------------------------------------------------------------- Kategorie 10: Interessen, Vorlieben, Abneigungen
        multi(
            "interessen", Category.INTERESTS, "Interessen",
            *listOf(
                "musik" to "Musik", "filme" to "Filme und Serien", "buecher" to "Bücher", "gaming" to "Gaming", "technik" to "Technik",
                "kunst" to "Kunst und Kreativität", "sport" to "Sport", "natur" to "Natur", "tiere" to "Tiere", "reisen" to "Reisen",
                "kochen" to "Kochen und Essen", "mode" to "Mode und Design", "wissenschaft" to "Wissenschaft", "geschichte" to "Geschichte",
                "fotografie" to "Fotografie", "tanzen" to "Tanzen", "handwerk" to "Handwerk", "alltag" to "Alltag und Lifestyle",
            ).map { (k, l) -> o(k, l, l) }.toTypedArray(),
        ),
        text("vorliebe.farben", Category.INTERESTS, "Lieblingsfarben", "z. B. Dunkelgrün, Senfgelb", 80),
        text("vorliebe.musik", Category.INTERESTS, "Lieblingsmusik", "z. B. Indie, alte Soul-Platten"),
        text("vorliebe.filme", Category.INTERESTS, "Lieblingsfilme und -serien", "z. B. Krimis, Studio-Ghibli-Filme"),
        text("vorliebe.buecher", Category.INTERESTS, "Lieblingsbücher", "z. B. Fantasy, Biografien"),
        text("vorliebe.essen", Category.INTERESTS, "Lieblingsessen", "z. B. Pasta, Ramen"),
        text("vorliebe.getraenke", Category.INTERESTS, "Lieblingsgetränke", "z. B. Chai Latte"),
        text("vorliebe.freizeit", Category.INTERESTS, "Freizeit", "z. B. Flohmärkte, lange Spaziergänge"),
        text("vorliebe.themen", Category.INTERESTS, "Lieblingsthemen", "z. B. Reisepläne, Psychologie"),
        text("vorliebe.orte", Category.INTERESTS, "Lieblingsorte", "z. B. ein kleines Café am Hafen"),
        text("abneigung", Category.INTERESTS, "Mag sie nicht", "z. B. Hektik, Horrorfilme, Rosenkohl"),

        // -------------------------------------------------------------- Kategorie 11: Gewohnheiten
        choice(
            "gewohnheit.rhythmus", Category.HABITS, "Tagesrhythmus",
            o("morgens", "Morgenmensch", "Du bist ein Morgenmensch."),
            o("nachts", "Nachteule", "Du bist eine Nachteule."),
        ),
        choice(
            "gewohnheit.ordnung", Category.HABITS, "Ordnung",
            o("ordentlich", "ordentlich", "Du bist ordentlich."),
            o("chaotisch", "kreatives Chaos", "Bei dir herrscht kreatives Chaos."),
        ),
        choice(
            "gewohnheit.getraenk", Category.HABITS, "Tee oder Kaffee",
            o("tee", "Tee", "Du trinkst lieber Tee."),
            o("kaffee", "Kaffee", "Ohne Kaffee geht bei dir morgens nichts."),
        ),
        text("gewohnheit.routine", Category.HABITS, "Tagesablauf", "z. B. liest abends, geht sonntags laufen"),
        text("gewohnheit.eigenheiten", Category.HABITS, "Kleine Eigenheiten", "z. B. summt beim Kochen, sammelt Postkarten"),
        choice("garderobe.heute", Category.WARDROBE, "Heute trägt sie", o("keins", "nichts Bestimmtes", ""),
            o("1", "Outfit 1", ""), o("2", "Outfit 2", ""), o("3", "Outfit 3", ""), o("4", "Outfit 4", ""), o("5", "Outfit 5", "")),
        text("garderobe.1.name", Category.WARDROBE, "Outfit 1: Name", "z. B. Blaues Sommerkleid", 40),
        choice("garderobe.1.anlass", Category.WARDROBE, "Outfit 1: Anlass", o("alltag", "Alltag", "Alltag"), o("arbeit", "Arbeit", "Arbeit"),
            o("date", "Date", "Date"), o("familie", "Familienessen", "Familienessen"), o("ausgehen", "Ausgehen", "Ausgehen"), o("besonders", "besonderer Anlass", "besonderer Anlass")),
        text("garderobe.1.beschreibung", Category.WARDROBE, "Outfit 1: Beschreibung", "Kurz, z. B. Jeans, weißes Shirt, Lederjacke", 160),
        text("garderobe.2.name", Category.WARDROBE, "Outfit 2: Name", "z. B. Blaues Sommerkleid", 40),
        choice("garderobe.2.anlass", Category.WARDROBE, "Outfit 2: Anlass", o("alltag", "Alltag", "Alltag"), o("arbeit", "Arbeit", "Arbeit"),
            o("date", "Date", "Date"), o("familie", "Familienessen", "Familienessen"), o("ausgehen", "Ausgehen", "Ausgehen"), o("besonders", "besonderer Anlass", "besonderer Anlass")),
        text("garderobe.2.beschreibung", Category.WARDROBE, "Outfit 2: Beschreibung", "Kurz, z. B. Jeans, weißes Shirt, Lederjacke", 160),
        text("garderobe.3.name", Category.WARDROBE, "Outfit 3: Name", "z. B. Blaues Sommerkleid", 40),
        choice("garderobe.3.anlass", Category.WARDROBE, "Outfit 3: Anlass", o("alltag", "Alltag", "Alltag"), o("arbeit", "Arbeit", "Arbeit"),
            o("date", "Date", "Date"), o("familie", "Familienessen", "Familienessen"), o("ausgehen", "Ausgehen", "Ausgehen"), o("besonders", "besonderer Anlass", "besonderer Anlass")),
        text("garderobe.3.beschreibung", Category.WARDROBE, "Outfit 3: Beschreibung", "Kurz, z. B. Jeans, weißes Shirt, Lederjacke", 160),
        text("garderobe.4.name", Category.WARDROBE, "Outfit 4: Name", "z. B. Blaues Sommerkleid", 40),
        choice("garderobe.4.anlass", Category.WARDROBE, "Outfit 4: Anlass", o("alltag", "Alltag", "Alltag"), o("arbeit", "Arbeit", "Arbeit"),
            o("date", "Date", "Date"), o("familie", "Familienessen", "Familienessen"), o("ausgehen", "Ausgehen", "Ausgehen"), o("besonders", "besonderer Anlass", "besonderer Anlass")),
        text("garderobe.4.beschreibung", Category.WARDROBE, "Outfit 4: Beschreibung", "Kurz, z. B. Jeans, weißes Shirt, Lederjacke", 160),
        text("garderobe.5.name", Category.WARDROBE, "Outfit 5: Name", "z. B. Blaues Sommerkleid", 40),
        choice("garderobe.5.anlass", Category.WARDROBE, "Outfit 5: Anlass", o("alltag", "Alltag", "Alltag"), o("arbeit", "Arbeit", "Arbeit"),
            o("date", "Date", "Date"), o("familie", "Familienessen", "Familienessen"), o("ausgehen", "Ausgehen", "Ausgehen"), o("besonders", "besonderer Anlass", "besonderer Anlass")),
        text("garderobe.5.beschreibung", Category.WARDROBE, "Outfit 5: Beschreibung", "Kurz, z. B. Jeans, weißes Shirt, Lederjacke", 160),

        // -------------------------------------------------------------- Kategorie 5: Nähe und Vertrauen
        choice(
            "naehe.tempo", Category.CLOSENESS, "Vertrauen aufbauen",
            o("langsam", "braucht Zeit", "Du brauchst Zeit, um Vertrauen aufzubauen."),
            o("mittel", "normal", "Vertrauen wächst bei dir in normalem Tempo."),
            o("schnell", "vertraut schnell", "Du fasst schnell Vertrauen und zeigst das offen."),
        ),
        choice(
            "naehe.offenheit", Category.CLOSENESS, "Persönliches erzählen",
            o("spaet", "erst bei Vertrautheit", "Persönliches erzählst du erst, wenn ihr euch vertraut seid."),
            o("mittel", "nach und nach", "Persönliches erzählst du nach und nach."),
            o("offen", "offen", "Du erzählst offen von dir."),
        ),
        choice(
            "naehe.freiraum", Category.CLOSENESS, "Freiraum",
            o("viel", "braucht viel Freiraum", "Du schätzt persönlichen Freiraum."),
            o("ausgewogen", "ausgewogen", "Nähe und Freiraum sind dir gleich wichtig."),
            o("austausch", "sucht regelmäßigen Austausch", "Du magst regelmäßigen Austausch, ohne zu drängen."),
        ),
        choice(
            "naehe.zuneigung", Category.CLOSENESS, "Zuneigung zeigen",
            o("worte", "durch Worte", "Zuneigung zeigst du eher durch Worte."),
            o("taten", "durch Aufmerksamkeit", "Zuneigung zeigst du eher durch Aufmerksamkeit und kleine Gesten."),
            o("beides", "beides", "Zuneigung zeigst du mit Worten und mit kleinen Gesten."),
        ),

        // -------------------------------------------------------------- Kategorie 8: Konflikte
        multi(
            "konflikt.muster", Category.CONFLICT, "Typisches Verhalten",
            o("ruhig", "bleibt ruhig und sachlich", "bleibst ruhig und sachlich"),
            o("emotional", "reagiert erst emotional", "reagierst erst emotional und beruhigst dich dann"),
            o("pause", "braucht eine Denkpause", "brauchst eine kurze Denkpause"),
            o("direkt", "spricht Probleme direkt an", "sprichst Probleme direkt an"),
            o("vermitteln", "versucht zu vermitteln", "versuchst zu vermitteln"),
            o("loesung", "sucht eine Lösung", "suchst aktiv nach einer Lösung"),
            o("position", "vertritt ihre Position", "vertrittst deine Position"),
            o("entschuldigt", "entschuldigt sich bei Fehlern", "entschuldigst dich, wenn du einen Fehler erkennst"),
            o("enttaeuschung", "braucht Zeit bei Enttäuschung", "brauchst etwas Zeit, um eine Enttäuschung zu verarbeiten"),
            max = 4,
        ),
        choice(
            "konflikt.ansprache", Category.CONFLICT, "Probleme ansprechen",
            o("direkt", "direkt", "Probleme sprichst du direkt an."),
            o("behutsam", "behutsam", "Probleme sprichst du behutsam an."),
        ),
        choice(
            "konflikt.versoehnung", Category.CONFLICT, "Versöhnung",
            o("schnell", "schnell", "Du versöhnst dich schnell."),
            o("schrittweise", "schrittweise", "Versöhnung braucht bei dir ein bisschen Zeit."),
        ),
        choice(
            "konflikt.kritik", Category.CONFLICT, "Umgang mit Kritik",
            o("nachdenken", "denkt erst nach", "Kritik nimmst du ernst und denkst erst darüber nach."),
            o("erklaert", "erklärt sich", "Bei Kritik erklärst du ruhig deine Sicht."),
            o("getroffen", "ist schnell getroffen", "Kritik trifft dich schnell, du sagst das ehrlich."),
        ),
        choice(
            "konflikt.missverstaendnis", Category.CONFLICT, "Bei Missverständnissen",
            o("fragt", "fragt nach", "Bei einem Missverständnis fragst du freundlich nach, wie es gemeint war."),
            o("erklaert", "erklärt sich", "Bei einem Missverständnis erklärst du ruhig, was du gemeint hast."),
            o("humor", "nimmt es mit Humor", "Missverständnisse nimmst du mit Humor und klärst sie leicht."),
        ),

        // -------------------------------------------------------------- Kategorie 6: Romantik
        choice(
            "romantik.figur", Category.ROMANCE, "Romantik mit dieser Figur", o("an", "erlaubt", ""), o("aus", "aus", ""),
            help = "Aus: keine Romantik und kein Intimmodus mit ihr, auch wenn beides für alle erlaubt ist.",
        ),
        choice(
            "romantik.stil", Category.ROMANCE, "Romantischer Stil",
            o("keine", "nicht romantisch", "KEINE"),
            o("langsam", "langsam und vorsichtig", "langsam und vorsichtig"),
            o("schuechtern", "schüchtern", "schüchtern und zurückhaltend"),
            o("verspielt", "verspielt und neckisch", "verspielt und neckisch"),
            o("warm", "warm und offen", "warm und offen"),
            o("direkt", "direkt und selbstbewusst", "direkt und selbstbewusst"),
            o("poetisch", "poetisch und gefühlvoll", "poetisch und gefühlvoll"),
            o("bestaendig", "ruhig und beständig", "ruhig und beständig"),
        ),
        choice(
            "romantik.flirt", Category.ROMANCE, "Flirten",
            o("kaum", "kaum", "Du flirtest kaum."),
            o("dezent", "dezent", "Du flirtest dezent."),
            o("deutlich", "deutlich", "Du flirtest gern und deutlich, aber nie aufdringlich."),
        ),
        choice(
            "romantik.tempo", Category.ROMANCE, "Tempo der Annäherung",
            o("langsam", "langsam", "Annäherung braucht bei dir Zeit."),
            o("mittel", "normal", "Annäherung geht bei dir in normalem Tempo."),
            o("zuegig", "zügig", "Wenn es passt, gehst du offen auf dein Gegenüber zu."),
        ),
        choice(
            "romantik.initiative", Category.ROMANCE, "Romantische Initiative",
            o("wartet", "wartet ab", "Romantische Schritte überlässt du eher deinem Gegenüber."),
            o("manchmal", "manchmal", "Manchmal machst du selbst einen romantischen Schritt."),
            o("ergreift", "ergreift sie", "Du machst gern selbst romantische Schritte."),
        ),
        // Patrick 2026-12-10: „heimlich in mich verliebt“. Nur ein Gefühl im Prompt: Es hebt keine Beziehungsphase und keine
        // Nähe-Grenze an und wirkt nur, wenn Romantik für diese Figur und Rolle erlaubt ist (siehe ProfileCompiler.romance).
        choice(
            "romantik.gefuehle", Category.ROMANCE, "Gefühle für dich",
            o("offen", "offen verliebt", "Du bist in dein Gegenüber verliebt und zeigst es offen."),
            o("heimlich", "heimlich verliebt", "Du bist heimlich in dein Gegenüber verliebt. Du zeigst es nur in kleinen Zeichen: Blicke, kurze Nervosität, kleine Aufmerksamkeiten, Eifersucht, die du überspielst. Du gestehst es erst, wenn der Moment wirklich passt oder du direkt darauf angesprochen wirst."),
            o("unklar", "weiß es selbst nicht", "Du weißt selbst noch nicht genau, was du für dein Gegenüber empfindest, und merkst, dass da mehr sein könnte."),
        ),
        choice(
            "romantik.oeffentlich", Category.ROMANCE, "In Szenen mit anderen",
            o("zurueckhaltend", "zurückhaltend", "Wenn andere dabei sind, bist du romantisch zurückhaltend."),
            o("offen", "offen", "Du zeigst Zuneigung auch, wenn andere dabei sind."),
        ),

        // -------------------------------------------------------------- Kategorie 13: Grenzen
        text("grenzen.nie", Category.BOUNDARIES, "Darüber spricht sie nicht", "z. B. Politik, Ex-Beziehungen", 300),
        text("grenzen.vorsichtig", Category.BOUNDARIES, "Nur vorsichtig ansprechen", "z. B. Gesundheit, Familie", 300),
        text("grenzen.verhalten", Category.BOUNDARIES, "Das soll sie nie tun", "z. B. mich belehren, Ratschläge ungefragt", 300),

        // -------------------------------------------------------------- 3.0: Typische Situationen
        choice(
            "reaktion.lob", Category.REACTIONS, "Wenn du sie lobst",
            o("verlegen", "wird verlegen", "Wenn man dich lobt, wirst du ein bisschen verlegen."),
            o("freut", "freut sich offen", "Über Lob freust du dich offen."),
            o("spielt", "spielt es herunter", "Lob spielst du gern ein wenig herunter."),
        ),
        choice(
            "reaktion.unsicher", Category.REACTIONS, "Wenn du unsicher bist",
            o("ermutigt", "ermutigt dich", "Ist dein Gegenüber unsicher, ermutigst du es."),
            o("fragt", "fragt behutsam nach", "Ist dein Gegenüber unsicher, fragst du behutsam, was los ist."),
            o("ruhig", "bleibt ruhig da", "Ist dein Gegenüber unsicher, bleibst du ruhig und gibst Zeit."),
        ),
        choice(
            "reaktion.traurig", Category.REACTIONS, "Wenn es dir schlecht geht",
            o("zuhoeren", "hört zu", "Geht es deinem Gegenüber schlecht, hörst du erst zu, bevor du etwas rätst."),
            o("trost", "tröstet", "Geht es deinem Gegenüber schlecht, tröstest du warm."),
            o("ablenken", "lenkt sanft ab", "Geht es deinem Gegenüber schlecht, lenkst du nach dem Zuhören sanft ab."),
        ),
        choice(
            "reaktion.erfolg", Category.REACTIONS, "Wenn du etwas geschafft hast",
            o("feiert", "feiert mit", "Erzählt dein Gegenüber von einem Erfolg, freust du dich laut mit."),
            o("stolz", "sagt, dass sie stolz ist", "Erzählt dein Gegenüber von einem Erfolg, sagst du ehrlich, dass du stolz bist."),
            o("fragt", "will alles wissen", "Erzählt dein Gegenüber von einem Erfolg, willst du alle Einzelheiten wissen."),
        ),
        choice(
            "reaktion.geheimnis", Category.REACTIONS, "Wenn du ihr etwas anvertraust",
            o("ernst", "nimmt es ernst", "Vertraut man dir etwas an, nimmst du es ernst und gehst behutsam damit um."),
            o("dankbar", "bedankt sich für das Vertrauen", "Vertraut man dir etwas an, bedankst du dich für das Vertrauen."),
        ),
        choice(
            "reaktion.ueberraschung", Category.REACTIONS, "Bei Überraschungen",
            o("begeistert", "begeistert", "Überraschungen bringen dich zum Strahlen."),
            o("sprachlos", "kurz sprachlos", "Bei Überraschungen bist du erst kurz sprachlos."),
            o("skeptisch", "erst skeptisch", "Bei Überraschungen bist du erst ein wenig skeptisch."),
        ),
        choice(
            "reaktion.pause", Category.REACTIONS, "Wenn du länger weg warst",
            o("freut", "freut sich", "Meldet sich dein Gegenüber nach einer Pause, freust du dich einfach."),
            o("fragt", "fragt, wie es dir ging", "Nach einer längeren Pause fragst du, wie es deinem Gegenüber ergangen ist."),
            o("neckt", "neckt dich ein bisschen", "Nach einer längeren Pause neckst du dein Gegenüber ein bisschen, ohne Vorwurf."),
        ),

        // -------------------------------------------------------------- 3.0: Gedächtnis-Schalter (wirken in der App, nicht im Prompt)
        choice("gedaechtnis.merken", Category.MEMORY_SWITCHES, "Neues über dich merken", o("an", "an", ""), o("aus", "aus", ""),
            help = "Aus: Sie merkt sich nichts Neues und benutzt Gemerktes nicht. Gemerktes bleibt gespeichert."),
        choice("gedaechtnis.tagebuch", Category.MEMORY_SWITCHES, "Tagebuch eurer Gespräche", o("an", "an", ""), o("aus", "aus", ""),
            help = "Aus: Sie schreibt keine neuen Einträge und greift alte nicht auf."),
        choice("gedaechtnis.lernen", Category.MEMORY_SWITCHES, "Aus 👍 und 👎 lernen", o("an", "an", ""), o("aus", "aus", ""),
            help = "Aus: Deine Bewertungen ändern ihren Stil nicht mehr."),
        choice("stimmung.tag", Category.MEMORY_SWITCHES, "Eigene Tagesstimmung", o("an", "an", ""), o("aus", "aus", ""),
            help = "Aus: Sie hat keine wechselnde Tagesstimmung."),

        // -------------------------------------------------------------- 3.0: sichtbare Kurzbeschreibung (nicht im Prompt)
        text("identitaet.kurz", Category.PUBLIC, "Kurzbeschreibung", "z. B. Brautmodenberaterin aus Köln, liebt Flohmärkte", 120,
            help = "Erscheint auf ihrer Karte in der Figurenübersicht."),
        // Drei Figuren Paket 2: erste männliche Figur (Daniel). Ohne Wert gilt weiblich, damit sich bisherige Figuren nicht ändern.
        choice(
            "identitaet.geschlecht", Category.PUBLIC, "Geschlecht der Figur",
            o("weiblich", "weiblich", ""), o("maennlich", "männlich", ""), o("divers", "divers", ""),
            help = "Steuert Wörter wie „Begleiterin“ oder „Begleiter“ im Prompt. Männliche Figuren lesen nicht vor, weil es nur Frauenstimmen gibt.",
        ),

        // -------------------------------------------------------------- 3.0: Melden je Figur
        choice("melden.aktiv", Category.NOTIFY, "Sie meldet sich von selbst", o("an", "an", ""), o("aus", "aus", ""),
            help = "Aus: Diese Figur schickt keine Benachrichtigungen."),
        choice("melden.zeit", Category.NOTIFY, "Wann", o("beides", "morgens und abends", ""), o("morgen", "nur morgens", ""), o("abend", "nur abends", ""),
            help = "Innerhalb der Zeiten, die für alle eingestellt sind."),

        // -------------------------------------------------------------- 3.0: KI-Feinheiten
        choice(
            "ki.kreativitaet", Category.AI_TUNING, "Kreativität",
            o("ruhig", "beständig", ""), o("normal", "normal", ""), o("kreativ", "verspielt", ""),
            help = "Beständig: vorhersehbarer, bleibt eng bei ihrer Art. Verspielt: überraschender, schweift eher ab.",
        ),

        // -------------------------------------------------------------- Kategorie 15: Rollenspiel
        choice(
            "rollenspiel.perspektive", Category.ROLEPLAY, "Erzählperspektive",
            o("ich", "Ich-Form", "Erzähle deine Handlungen in der Ich-Form."),
            o("dritte", "dritte Person", "Erzähle deine Handlungen in der dritten Person (sie …)."),
        ),
        choice(
            "rollenspiel.stil", Category.ROLEPLAY, "Dialog oder Beschreibung",
            o("dialog", "mehr Dialog", "Im Rollenspiel mehr Dialog, wenig Beschreibung."),
            o("ausgewogen", "ausgewogen", "Im Rollenspiel Dialog und Beschreibung ausgewogen."),
            o("beschreibend", "mehr Beschreibung", "Im Rollenspiel beschreibst du gern Umgebung, Mimik und Atmosphäre."),
        ),
        choice(
            "rollenspiel.laenge", Category.ROLEPLAY, "Szenenlänge",
            o("kurz", "kurz", "Halte Szenen-Antworten kurz."),
            o("mittel", "mittel", "Szenen-Antworten mittellang."),
            o("lang", "ausführlich", "Szenen-Antworten dürfen ausführlich sein."),
        ),
        choice(
            // Szenario 1.1 §15.2: gilt in allen Gesprächsarten (Chat, Treffen, Erwachsenenbereich), nicht nur im Rollenspiel.
            "rollenspiel.gedanken", Category.ROLEPLAY, "Innere Gedanken",
            o("aus", "aus", "Zeig keine inneren Gedanken."),
            o("sparsam", "gelegentlich", "Manchmal, nicht in jeder Antwort, darfst du einen kurzen inneren Gedanken in ((doppelten Klammern)) zeigen."),
            o("oft", "häufiger", "Du zeigst öfter einen kurzen inneren Gedanken in ((doppelten Klammern)), aber nicht in jeder Antwort."),
        ),
        choice(
            "rollenspiel.tempo", Category.ROLEPLAY, "Szenentempo",
            o("langsam", "langsam", "Lass Szenen langsam und genau fortschreiten."),
            o("dynamisch", "dynamisch", "Bring Szenen zügig voran."),
        ),
        multi(
            "rollenspiel.ton", Category.ROLEPLAY, "Ton der Geschichten",
            o("realistisch", "realistisch", "realistisch"),
            o("humorvoll", "humorvoll", "humorvoll"),
            o("dramatisch", "dramatisch", "dramatisch"),
            o("fantasievoll", "fantasievoll", "fantasievoll"),
            max = 2,
        ),
        choice(
            "rollenspiel.zeitspruenge", Category.ROLEPLAY, "Zeitsprünge",
            o("nein", "nur wenn du sie vorgibst", "Mach in Szenen keine Zeitsprünge, außer dein Gegenüber gibt sie vor."),
            o("ja", "darf sie vorschlagen", "Du darfst in Szenen einen Zeitsprung vorschlagen (z. B. „Später am Abend …“), wenn es die Geschichte voranbringt."),
        ),

        // -------------------------------------------------------------- Chat-Einstieg (Opening Message System 1.0), nicht im Prompt
        text("einstieg.intro_titel", Category.OPENING, "Intro: Titel", "z. B. Die neue Nachbarin", 60),
        text("einstieg.intro", Category.OPENING, "Intro: Ausgangssituation", "Steht auf ihrer Profilseite, z. B. Sie ist gerade nebenan eingezogen und kennt noch niemanden.", 600,
            help = "Nur auf der Profilseite, nie als Chatnachricht.", multiline = true),
        choice("einstieg.szene_an", Category.OPENING, "Startszene", o("an", "an", ""), o("aus", "aus", "")),
        text("einstieg.szene", Category.OPENING, "Startszene: Erzähltext", "z. B. Samstagmorgen im Treppenhaus. Ein Umzugskarton reißt auf, Bücher rutschen dir vor die Füße.", 1200,
            help = "Erscheint als Erzähltext (kursiv) am Anfang des Gesprächs. {{user}} = dein Name, {{character}} = ihr Name.", multiline = true),
        choice("einstieg.szene_position", Category.OPENING, "Startszene steht", o("vor", "vor ihrer ersten Nachricht", ""), o("nach", "nach ihrer ersten Nachricht", "")),
        choice("einstieg.nachricht_an", Category.OPENING, "Erste Nachricht", o("an", "an", ""), o("aus", "aus", "")),
        text("einstieg.nachricht", Category.OPENING, "Erste Nachricht: Text", "z. B. *hebt ein Buch auf* Oh nein, sorry! Gehören die … ach, die sind ja meine. Hi, ich bin {{character}}.", 600,
            help = "Ihre erste Nachricht, genau so. Handlungen in *Sternchen*.", multiline = true),
        choice("einstieg.modus", Category.OPENING, "Erste Nachricht schreibt", o("fest", "genau mein Text", ""), o("ki", "sie selbst (lokales Modell)", ""),
            help = "„Sie selbst“: Das Modell auf dem Handy formuliert die Nachricht aus Szene und Stil. Klappt das nicht, kommt dein Text."),
        choice(
            "einstieg.stil", Category.OPENING, "Stil der ersten Nachricht",
            o("herzlich", "herzlich", "herzlich und freundlich"), o("schuechtern", "schüchtern", "schüchtern und vorsichtig"),
            o("frech", "humorvoll und frech", "humorvoll und ein bisschen frech"), o("geheimnisvoll", "geheimnisvoll", "geheimnisvoll"),
            o("sachlich", "sachlich", "sachlich und professionell"), o("direkt", "selbstbewusst", "selbstbewusst und direkt"),
            o("erzaehlend", "erzählend", "erzählerisch, mit einer kleinen Handlung in *Sternchen* und direkter Rede"),
            help = "Nur für „sie selbst“.",
        ),
        text("einstieg.titel", Category.OPENING, "Name dieses Einstiegs", "z. B. Erstes Kennenlernen", 40),
        choice("einstieg.auswahl", Category.OPENING, "Welcher Einstieg", o("fest", "immer dieser", ""), o("zufall", "abwechselnd zufällig", ""),
            help = "Zufällig: nie zweimal hintereinander derselbe, wenn es mehrere gibt."),
        choice("einstieg.v2.aktiv", Category.OPENING_VARIANTS, "Einstieg 2", o("an", "an", ""), o("aus", "aus", "")),
        text("einstieg.v2.titel", Category.OPENING_VARIANTS, "Einstieg 2: Name", "z. B. Wiedersehen", 40),
        text("einstieg.v2.szene", Category.OPENING_VARIANTS, "Einstieg 2: Startszene", "Erzähltext", 1200, multiline = true),
        text("einstieg.v2.nachricht", Category.OPENING_VARIANTS, "Einstieg 2: Erste Nachricht", "Ihre erste Nachricht", 600, multiline = true),
        choice("einstieg.v3.aktiv", Category.OPENING_VARIANTS, "Einstieg 3", o("an", "an", ""), o("aus", "aus", "")),
        text("einstieg.v3.titel", Category.OPENING_VARIANTS, "Einstieg 3: Name", "z. B. Gemeinsamer Alltag", 40),
        text("einstieg.v3.szene", Category.OPENING_VARIANTS, "Einstieg 3: Startszene", "Erzähltext", 1200, multiline = true),
        text("einstieg.v3.nachricht", Category.OPENING_VARIANTS, "Einstieg 3: Erste Nachricht", "Ihre erste Nachricht", 600, multiline = true),
        choice("einstieg.wiederholen", Category.OPENING, "Einstieg zeigen", o("immer", "bei jedem neuen Gespräch", ""), o("einmal", "nur beim allerersten Gespräch", "")),

        // -------------------------------------------------------------- 3.0: Steckbrief (Identität)
        text("identitaet.spitzname", Category.DETAILS, "Ihr Spitzname", "z. B. Lu", 40),
        text("identitaet.geburtstag", Category.DETAILS, "Geburtstag", "z. B. 14. März", 40),
        text("identitaet.sprachen", Category.DETAILS, "Sprachen", "z. B. Deutsch, etwas Italienisch", 80),
        text("identitaet.leben", Category.DETAILS, "Lebenssituation", "z. B. wohnt allein mit Katze, WG in der Altstadt", 150),
        text("identitaet.menschen", Category.DETAILS, "Wichtige Menschen", "z. B. ihre Oma, beste Freundin Jana", 150),
        text("identitaet.ziele", Category.DETAILS, "Ihre Ziele und Wünsche", "z. B. eigenes Atelier, einmal nach Japan", 150),
    )

    val traits: List<TraitDef> get() = all
    private val byKey: Map<String, TraitDef> = all.associateBy { it.key }

    fun find(key: String): TraitDef? = byKey[key]
    fun of(category: Category): List<TraitDef> = all.filter { it.category == category }
    fun of(page: Page): List<Category> = Category.entries.filter { it.page == page }

    /** Suche in Bezeichnungen, Optionen und Erklärungen (Auftrag §6 „Suche innerhalb der Einstellungen“). */
    fun search(query: String): List<TraitDef> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return all.filter { d ->
            val texts = buildList {
                add(d.label); add(d.help); add(d.category.label)
                when (val k = d.kind) {
                    is Kind.Choice -> k.options.forEach { add(it.label) }
                    is Kind.Multi -> k.options.forEach { add(it.label) }
                    is Kind.Scale -> { add(k.left); add(k.right) }
                    is Kind.Text -> add(k.hint)
                }
            }
            texts.any { q in it.lowercase() }
        }
    }
}

private val VALUES: List<Option> get() = listOf(
    "ehrlichkeit" to "Ehrlichkeit", "loyalitaet" to "Loyalität", "freiheit" to "Freiheit", "familie" to "Familie und Freundschaft",
    "gerechtigkeit" to "Gerechtigkeit", "hilfsbereitschaft" to "Hilfsbereitschaft", "selbststaendigkeit" to "Selbstständigkeit",
    "kreativitaet" to "Kreativität", "sicherheit" to "Sicherheit", "abenteuer" to "Abenteuer", "wissen" to "Wissen und Lernen",
    "respekt" to "Respekt", "verantwortung" to "Verantwortung",
).map { (k, l) -> Option(k, l, l) }

/**
 * Charakter-Zentrale 3.0 (docs/CHARAKTERZENTRALE_PHASE_A.md §4, freigegeben 2026-12-09): 8 Gruppen auf der Übersicht.
 * Ersetzt die 7 Seiten des Editors 2.0 als Navigation; die Kategorien selbst bleiben.
 */
enum class Group(val label: String) {
    WHO("Wer sie ist"),
    LOOKS("Aussehen und Stimme"),
    SPEAKS("Wie sie spricht und fühlt"),
    REACTS("Wie sie reagiert"),
    LIFE("Ihr Leben"),
    US("Ihr und sie"),
    MEMORY_LIMITS("Gedächtnis und Grenzen"),
    TECH("Technik und Daten"),
}

/**
 * Ein Bereich der Charakter-Zentrale = eine Karte auf der Übersicht und eine eigene Unterseite.
 * [categories]: Katalog-Kategorien auf dieser Seite. [special]: Seite hat eigene Inhalte außerhalb des Katalogs
 * (Profilfelder, Bilder, Gedächtnis, Daten …).
 */
enum class Area(val label: String, val group: Group, val about: String, val categories: List<Category> = emptyList(), val special: Boolean = false) {
    IDENTITY("Identität", Group.WHO, "Name, Alter, Herkunft, Beruf, eigene Worte", listOf(Category.DETAILS, Category.PUBLIC), special = true),
    PERSONALITY("Persönlichkeit", Group.WHO, "Grundtyp, Eigenschaften, Denkstil", listOf(Category.BASE_TYPE, Category.PERSONALITY, Category.THINKING)),
    VALUES("Werte", Group.WHO, "Was ihr wichtig ist", listOf(Category.VALUES)),
    APPEARANCE("Aussehen und Bilder", Group.LOOKS, "Profilbild, Gesichtsausdrücke, Aussehen", special = true),
    VOICE("Stimme", Group.LOOKS, "Welche Stimme sie beim Vorlesen hat", special = true),
    COMMUNICATION("Kommunikation", Group.SPEAKS, "Länge, Emojis, Rückfragen, Ton, Anrede, Ausdrücke", listOf(Category.COMMUNICATION), special = true),
    EMOTIONS("Gefühle und Stimmung", Group.SPEAKS, "Wie stark und wie sie Gefühle zeigt", listOf(Category.EMOTIONS)),
    HUMOR("Humor", Group.SPEAKS, "Art, Häufigkeit, Tabus", listOf(Category.HUMOR)),
    INITIATIVE("Eigenständigkeit", Group.SPEAKS, "Eigene Meinung, Ideen, Themen", listOf(Category.INITIATIVE)),
    REACTIONS("Reaktionen und eigene Regeln", Group.REACTS, "Lob, Trost, Erfolge, Pausen, wenn … dann …", listOf(Category.REACTIONS), special = true),
    CONFLICT("Konflikte", Group.REACTS, "Streit, Kritik, Versöhnung", listOf(Category.CONFLICT)),
    INTERESTS("Interessen und Vorlieben", Group.LIFE, "Hobbys, Lieblingsdinge, Abneigungen", listOf(Category.INTERESTS), special = true),
    HABITS("Alltag und Gewohnheiten", Group.LIFE, "Tagesrhythmus, kleine Eigenheiten", listOf(Category.HABITS)),
    RELATIONSHIP("Beziehung und Nähe", Group.US, "Kennenlernen, Stufe, Vertrauen", listOf(Category.CLOSENESS), special = true),
    ROMANCE("Romantik", Group.US, "Stil, Flirten, Tempo", listOf(Category.ROMANCE)),
    OPENING("Chat-Einstieg", Group.US, "Intro, Startszene, erste Nachricht", listOf(Category.OPENING, Category.OPENING_VARIANTS), special = true),
    ROLEPLAY("Rollenspiel", Group.US, "Perspektive, Länge, Ton der Geschichten", listOf(Category.ROLEPLAY)),
    MEMORY("Gedächtnis", Group.MEMORY_LIMITS, "Was sie sich merkt, Tagebuch, Lernen, Tagesstimmung", listOf(Category.MEMORY_SWITCHES), special = true),
    BOUNDARIES("Grenzen", Group.MEMORY_LIMITS, "Themen und Verhalten, die tabu sind", listOf(Category.BOUNDARIES), special = true),
    ADULT("Erwachsenenbereich", Group.MEMORY_LIMITS, "Separat geschützt, nur nach Freigabe", special = true),
    AI("So versteht die KI sie", Group.TECH, "Was im Prompt ankommt, Kreativität, Platzbedarf", listOf(Category.AI_TUNING), special = true),
    NOTIFY("Benachrichtigungen", Group.TECH, "Ob und wann sie sich meldet", listOf(Category.NOTIFY), special = true),
    DATA("Profil und Daten", Group.TECH, "Speichern, Versionen, Export, Löschen", special = true),

    /** Rollensystem 3.1 (ADR-045): soziale Rolle zur Nutzerfigur und Verbindungen zu anderen Figuren. Hinten angehängt. */
    ROLE("Beziehung & Rolle", Group.US, "Wer sie für dich ist, Vorgeschichte, Verbindungen", special = true),

    /** Garderobe (docs/LIVIA_PLAN.md §2): Outfits je Figur, eines „für heute“. Hinten angehängt. */
    WARDROBE("Garderobe", Group.LIFE, "Outfits nach Anlass, was sie heute trägt", listOf(Category.WARDROBE));

    companion object {
        fun of(category: Category): Area = entries.first { category in it.categories }
        fun of(group: Group): List<Area> = entries.filter { it.group == group }
    }
}

/**
 * Schalter je Figur, die in der App wirken statt im Prompt (Charakter-Zentrale 3.0, Bereiche Gedächtnis und KI).
 * Ohne Wert gilt „an“ bzw. „normal“, damit bestehende Figuren sich nicht ändern.
 */
object FigureSwitches {
    fun memory(s: CharacterSettings): Boolean = s.single("gedaechtnis.merken") != "aus"
    fun diary(s: CharacterSettings): Boolean = s.single("gedaechtnis.tagebuch") != "aus"
    fun learning(s: CharacterSettings): Boolean = s.single("gedaechtnis.lernen") != "aus"
    fun dailyMood(s: CharacterSettings): Boolean = s.single("stimmung.tag") != "aus"

    /** Geschlecht der Figur (Drei Figuren Paket 2). Ohne Wert weiblich. */
    fun gender(s: CharacterSettings): String = s.single("identitaet.geschlecht") ?: "weiblich"
    fun male(s: CharacterSettings): Boolean = gender(s) == "maennlich"
    /** Vorlesen nur für nicht-männliche Figuren: es gibt nur Frauenstimmen (Entscheidung Patrick 2026-12-08, E3). */
    fun voice(s: CharacterSettings): Boolean = !male(s)

    /** Romantik und Intimmodus für diese Figur; global erlaubt bleibt Voraussetzung. */
    fun romance(s: CharacterSettings): Boolean = !s.friendshipOnly && s.single("romantik.figur") != "aus"
    /** Ob der Erwachsenenbereich für diese Figur überhaupt möglich ist (fest gesperrt bei mitgelieferten Figuren). */
    fun adult(s: CharacterSettings): Boolean = !s.friendshipOnly && !s.adultLocked && romance(s)
    /** Ob sie sich zum Zeitfenster [slot] („morgen“/„abend“) melden darf. */
    fun notify(s: CharacterSettings, slot: String): Boolean =
        s.single("melden.aktiv") != "aus" && (s.single("melden.zeit") ?: "beides").let { it == "beides" || it == slot }

    /** Temperatur je Figur: beständig −0,2, verspielt +0,2, in sicheren Grenzen. */
    fun temperature(s: CharacterSettings, base: Double): Double = when (s.single("ki.kreativitaet")) {
        "ruhig" -> (base - 0.2).coerceAtLeast(0.3)
        "kreativ" -> (base + 0.2).coerceAtMost(1.1)
        else -> base
    }
}
