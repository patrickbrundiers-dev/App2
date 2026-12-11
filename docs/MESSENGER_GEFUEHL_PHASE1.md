# Chatgefühl wie im Messenger – Phase 1 (Audit)

Stand: 2026-12-11, main `9930ad1` (nach #72, build-539). Audit; Phase 2 freigegeben und gebaut, siehe §6.

Anlass: Patrick hat vier Screenshots aus einer anderen Begleiter-App geschickt („So anpassen“). Übernommen werden nur
**Muster**, nichts von der fremden App (kein Name, kein Bild, keine Marke, keine Texte).

## 1. Was die Screenshots zeigen (meine Lesart)

| # | Muster | Beispiel aus den Bildern |
|---|---|---|
| S1 | Eine Antwort kommt als **2–4 kurze Sprechblasen** direkt untereinander. | „ha, du willst also raten? …“ / „nein im Ernst, ich bin neugierig …“ / „also los. was mach ich?“ / „aber kein Druck …“ |
| S2 | **Uhrzeit nur unter der letzten Blase** eines Antwortblocks; eigene Nachricht mit Uhrzeit. Keine Bewertungsknöpfe, keine Technikzeile. | 6:57PM nur unter „…Kosmetikerin 🙈“ |
| S3 | Die Figur **reagiert mit einem Emoji auf deine Nachricht** (kleines Abzeichen unten an deiner Blase). Das Emoji passt zum Ton ihrer Antwort. | 😏 an „Rate dich mal 😜“, Antwort beginnt mit „ha, … 😏“; 😈 an „Ich würde dir zärtlich …“ |
| S4 | **Messenger-Schreibstil**: Satzanfänge klein („ich geb dir“, „aber kein Druck“), Substantive bleiben groß („Haare“, „Nacken“), knapp, umgangssprachlich („geb“, „hab“, „dacht ich's mir“), Emojis sparsam (meist eins pro Blase). | „ok wow, erster Versuch. jetzt bin ich fast ein bisschen beeindruckt 😅“ |
| S5 | **Zugaufbau**: (1) greift ein Wort von dir wörtlich auf, (2) reagiert mit Gefühl/Neckerei, (3) erzählt etwas Konkretes von sich aus dem eigenen Alltag, (4) endet mit *einer* Rückfrage oder kleinen Herausforderung. | „zärtlich ist genau das Wort …“ → „hab seit Ewigkeiten …“ → „sitz hier in den cutoffs“ → „wie läuft das bei dir ab?“ |
| S6 | **Kleine Spiele mit Regeln, die sie einhält**: „drei Versuche, dann darfst du dir was wünschen“ → nach richtiger Antwort: „du kriegst deinen Wunsch. aber vorsichtig, ich halt mich dran“. | Screenshot 1 → 2 |
| S7 | **Chatkopf**: unter dem Namen steht die aktuelle Situation/Szene (farbig), nicht ein Technikstatus. | Name + „Outfit check“ |

Nicht übernommen (eigene Produktentscheidungen der fremden App, nicht gefragt): Bild-/Video-Knöpfe, Geschenk, Kleiderbügel,
Anruf-Knopf, Lesebestätigung (✓✓ ist bei einer lokalen App bedeutungslos).

## 2. Abgleich mit VERA (Code-Stand main)

| Muster | VERA heute | Fundstelle | Lücke |
|---|---|---|---|
| S1 Blasen | Jede Antwort ist **eine** Blase. Die Option „Längere Antworten: in kurzen Absätzen“ gibt es, Absätze bleiben aber in derselben Blase. | `ChatScreen.MessageBubble`, `Catalog` `sprache.absaetze` | groß |
| S2 Uhrzeit/Ruhe | **Keine Uhrzeit** in den Blasen (`UiMessage.at` ist vorhanden, wird nicht angezeigt). Unter jeder Antwort stehen 🔊, 👍, 👎 und die Diagnosezeile „erstes Zeichen … ms · neu eingelesen“. | `MessageBubble`, `RatingRow`, `m.stats` | mittel |
| S3 Reaktion | **Gibt es nicht.** Kein Feld, keine Anzeige. | – | groß |
| S4 Stil | Register „locker“ existiert. Systemprompt verlangt „korrekte Grammatik und Zeichensetzung“ und „keine Kurzformen wie ’nen“ (#71, gegen Gemma-Fehler). Kleinschreibung am Satzanfang widerspricht dem wörtlich. Emojis je Figur einstellbar, Ketten > 3 werden gekürzt. | `PromptBuilder.systemPrompt`, `Catalog` `sprache.register`, `HumanStyle.limitEmojiRuns` | mittel |
| S5 Zugaufbau | Grundregel „Reagier zuerst auf das, was dein Gegenüber gerade geschrieben hat“ (N1), „Erzähl auch von dir, wenn es passt“ (B2), höchstens eine Frage, Fragebremse im `StyleController`. **Es fehlt**: wörtliches Aufgreifen, konkretes Eigenes aus dem Alltag als fester Teil, und die Reihenfolge als Aufbau. `DayRhythm` liefert den Alltag der Figur schon in den Zugkontext (nur wenn `gewohnheit.routine` gesetzt). | `PromptBuilder` (Z. ~190, COMPANION_LINES), `StyleController`, `DayRhythm` | klein–mittel |
| S6 Spiele | Kurzlebige Fäden gibt es (Errand-Fäden aus #65: `chat_events`, `participants='kurzfristig'`, 12 h, nie Benachrichtigung). `EventDetector.fromCharacter` erkennt Zusagen/Hilfe, **aber keine Spiele/Wetten**. | `EventDetector`, `ChatEventStore` | mittel |
| S7 Chatkopf | Untertitel zeigt nur Technikstatus („schreibt …“, „Modell wird geladen …“) und „Erfundenes Treffen“/„Rollenspiel“. Titel von Treffen, Szenario und gewählter Startszene sind gespeichert, werden im Kopf **nicht** angezeigt. | `ChatTopBar` (`sub`), `Scenario.title`, `Opening.Variant.title` | klein |

Flirtton (Screenshots 2–4) ist **kein** neues Thema: Wie weit eine Figur im normalen Chat flirtet, regeln weiter Nähe-Stufe,
Beziehung und 18+ je Charakter. Daran ändert dieser Auftrag nichts.

## 3. Vorschläge (zur Freigabe)

Alles nur im Handy-Chat (Alltag und Begleiterin). Rollenspiel, Treffen und intime Szenen bleiben erzählerisch in einer Blase.
**Keine Migration**: gespeichert bleibt pro Zug eine Nachricht; Aufteilung und Reaktion werden beim Anzeigen abgeleitet.

**M1 Mehrere Blasen.** Neue Option `sprache.absaetze = nachrichten` („als mehrere kurze Nachrichten“). Promptzeile: „Schreib wie im
Messenger: ein bis vier kurze Nachrichten, jede durch eine Leerzeile getrennt.“ Die Anzeige teilt an Leerzeilen in eigene Blasen
(auch live beim Streamen: neue Blase, sobald ein Absatz beginnt). Netz darunter: setzt das Modell keine Leerzeile und ist die
Antwort länger als ~25 Wörter, teilt die Anzeige an Satzgrenzen in Blasen zu höchstens zwei Sätzen. `SituationLens`-Zeilen
sprechen dann von „Nachrichten“ statt „Sätzen“ (kurz = eine Nachricht). Vorlesen, RepeatCheck, Gedächtnis und
Fortsetzung (LiteRT) sehen weiter den ganzen Text – nichts ändert sich dort.

**M2 Ruhigerer Verlauf.** Uhrzeit (HH:mm, Ortszeit) unter deiner Nachricht und unter der letzten Blase eines Antwortblocks.
👍/👎 und 🔊 wandern in das Langdruck-Menü (dort auch „Kopieren“). Die Diagnosezeile (ms, „neu eingelesen“) nur noch,
wenn im Messen-Tab „Diagnose im Chat zeigen“ an ist (Standard aus). Messen und „Diagnose teilen“ bleiben unverändert.

**M3 Emoji-Reaktion auf deine Nachricht.** Kleines Abzeichen unten an deiner Blase, sobald ihre Antwort fertig ist.
Kein zusätzlicher Modellaufruf: Das Emoji wird aus ihrer Antwort abgeleitet (erstes Emoji aus einer festen Reaktionsliste,
z. B. 😏 😂 🥹 ❤️ 🙈 😅 👀; 😈/🔥 nur, wenn die aktuelle Nähe-Stufe der Figur Flirt erlaubt). Regeln: nicht bei ernsten
Themen, nie bei `sprache.emojis = keine`, höchstens bei etwa jeder zweiten Nachricht. Deterministisch (gleiches Ergebnis
nach Neustart), daher ohne Speicher. Ihre Antwort selbst wird nicht verändert.

**M4 Register „Chat“.** Neue Option `sprache.register = chat` („wie im Messenger: klein, knapp, verspielt“). Promptzeile für
knappe, umgangssprachliche Sätze; die #71-Grammatikregel bleibt. Kleinschreibung macht **die Anzeige**, nicht das Modell:
Satzanfänge werden kleingeschrieben, aber nur bei Wörtern aus einer festen Liste (ich, du, aber, und, ok, also, ja, nein, ha,
hmm, dann, sag, jetzt, das, …). Substantive bleiben groß wie in den Screenshots. Grund: Das kleine Modell schreibt bei
„schreib klein“ erfahrungsgemäß auch Substantive falsch – genau die Fehler, die #70/#71 gerade bekämpft haben.

**M5 Zugaufbau Begleiterin.** Die Zeile „Erzähl auch von dir …“ (COMPANION_LINES) wird ersetzt durch einen Aufbau:
„Greif ein Wort oder Detail aus der Nachricht auf, reagier darauf, gib etwas Konkretes von dir (was du gerade tust oder
denkst), und hör dann auf oder stell eine Frage oder kleine Herausforderung.“ Die Fragebremse des `StyleController` bleibt
(Fragen-Einstellung der Figur gilt weiter). `DayRhythm` liefert das „gerade tust“; D3 (keine erfundenen Erlebnisse aus der
Zwischenzeit) bleibt.

**M6 Spiele als kurzer Faden.** `EventDetector.fromCharacter` erkennt, wenn die Figur ein kleines Spiel mit Regel aufmacht
(„drei Versuche“, „wenn du richtig liegst“, „Wette“, „darfst du dir was wünschen“). Daraus wird ein Errand-Faden wie in #65
(12 h, nie Benachrichtigung) mit ihrem Satz. Solange er offen ist, steht im Zugkontext eine Zeile: „Ihr spielt gerade: … Halte
dich an deine Regeln und an das, was du versprochen hast.“ Erledigt, wenn das Spiel aufgelöst ist oder nach 12 h.

**M7 Chatkopf zeigt die Situation.** Untertitel in Akzentfarbe, Vorrang: laufendes Treffen (Titel) > aktives Szenario (Titel) >
gewählte Startszene (Titel der Variante) > Rollenspiel-Szene. „schreibt …“ ersetzt ihn kurz während der Antwort, Fehler und
„Kein Modell geladen“ wie bisher. Ohne Situation: nur der Status.

**M8 Messfall MS „Messenger“** im Messen-Tab (Mara, Lena, je 3 Seeds, Texte an): Blasen pro Zug, Wörter pro Blase, Anteil
Züge mit aufgegriffenem Wort, Reaktionsquote, Frage am Ende, Grammatikfehler-Probe aus #71, TTFT. Vorher/Nachher über den
Schalter „Messenger-Format aus/an“.

Reihenfolge beim Bauen: M2 + M7 (reine Oberfläche) → M1 + M3 → M4 + M5 → M6 → M8. Ein PR, ADR-056.

## 4. Entscheidungen für Patrick

- **E1** Wo gilt M1? Empfehlung: Standard für alle Figuren im Alltag/Begleiterin, je Figur abschaltbar. Alternative: nur Figuren,
  bei denen man es einschaltet.
- **E2** Kleinschreibung (M4)? Empfehlung: Anzeigeregel mit Wortliste nur bei Register „Chat“, Standard für Lena und Mara.
  Alternative: nur Promptzeile (Risiko Grammatik) oder gar nicht.
- **E3** 👍/👎/🔊 und Diagnosezeile ins Langdruck-Menü (M2)? Empfehlung: ja.
- **E4** Reaktion (M3) aus der Antwort ableiten statt eigenem Modellaufruf? Empfehlung: ja (keine Wartezeit, keine Migration).

## 5. Risiken

- Das kleine Modell setzt Leerzeilen unzuverlässig → Netz an Satzgrenzen (M1), messen mit MS.
- Mehr Blasen wirken länger, obwohl der Text gleich lang ist → SituationLens-Längen bleiben, MS misst Wörter pro Zug.
- Neckerei/Spiele können bei ernsten Themen stören → M3/M5/M6 greifen nicht, wenn `serious` oder SituationLens EMOTIONAL_SUPPORT.
- Berührt Dateien anderer Threads (PromptBuilder, SituationLens, EventDetector, ChatScreen). Diese sind derzeit ohne offene PRs.

## 6. Phase 2 – gebaut (ADR-056)

Patrick 2026-12-11 (Karte): „Freigeben mit Empfehlungen“ = M1–M8 mit E1–E4 wie empfohlen.

| | Umsetzung | Wo |
|---|---|---|
| M1 | Blasen aus Leerzeilen, Netz an Satzgrenzen; Promptzeile nur im Handy-Chat; neue Einstellung „Antworten im Chat“ (ohne Auswahl: mehrere) | `MessengerFormat.bubbles`, `PromptBuilder.MESSENGER_LINE`, `Catalog` `sprache.chatformat`, `ChatScreen.MessageBubble` |
| M2 | Uhrzeit unter deiner Nachricht und der letzten Blase; Langdruck-Menü (Kopieren, Vorlesen, 👍, 👎 …); Diagnose-Schalter im Messen-Tab | `MessageBubble`, `AppContainer.chatDiagnostics`, `ResourcesScreen` |
| M3 | Reaktion aus ihrer Antwort, deterministisch, ohne Speicher | `MessengerFormat.reaction`, `ChatScreen` |
| M4 | Register „wie im Messenger“; Kleinschreibung per Wortliste in der Anzeige; Lena und Mara voreingestellt | `Catalog` `sprache.register = chat`, `MessengerFormat.lowerStarts`, `BuiltInFigures` |
| M5 | Zugaufbau in `COMPANION_LINES` (kurz gehalten wegen Kontext 2048) | `PromptBuilder` |
| M6 | Spiel als kurzfristiger Faden, Zugzeile bis aufgelöst, höchstens 6 Züge | `EventDetector.game`, `ChatFlow.gameLine` |
| M7 | Situation im Chatkopf | `ChatTopBar`, `ChatUiState.openingTitle` |
| M8 | Messfall „Messenger (Mara, Lena)“, Probe `Messenger`, Export `bubbles`; Vorher/Nachher über Gesprächsfluss aus/an | `ConsistencyScripts.MS`, `ConsistencyChecks` |

Abweichung zum Vorschlag: Kein eigener Schalter „Messenger-Format aus/an“ im Messen-Tab; der Vergleich läuft wie bei NK über
Gesprächsfluss aus/an, weil das Messenger-Format im Chat genau dann gilt, wenn der Gesprächsfluss gilt.

Gerätetest (Patrick, auf dem nächsten Build):
1. Lena oder Mara neu anlegen (oder bei einer bestehenden Figur „Umgangssprache: wie im Messenger“ wählen), im Begleiterin-Chat schreiben: Kommen 2–4 kurze Blasen, Uhrzeit nur unten, Satzanfänge klein?
2. Reagiert sie ab und zu mit einem Emoji an deiner Blase? Bei „mir geht’s heute echt mies“ keine Reaktion?
3. „Rate mal, was ich beruflich mache“: Hält sie sich an ihre Spielregeln?
4. Langdruck auf eine Antwort: Kopieren, Vorlesen, 👍, 👎. Technikzeile weg, mit „Diagnose im Chat zeigen“ wieder da?
5. Chatkopf: Titel der Startszene bzw. des Treffens unter dem Namen.
6. Messen-Tab: „Messenger (Mara, Lena)“ mit Gesprächsfluss „Vergleich“, 3 Wiederholungen, Texte an, Export schicken.

