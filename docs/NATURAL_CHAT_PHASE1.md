# Natural Chat & Situational Intelligence – Phase 1 (Audit)

Stand: main 033f692 (nach #59, #61, #62, #63, #64), 10.12.2026. Auftrag: `docs/briefs/VERA_Entwicklungsauftrag_Natural_Chat_Situational_Intelligence.md`.
Nur Bericht, keine Codeänderung. Entscheidungen N1–N4 am Ende.

## 1. Kurzfassung

Viel von dem, was der Auftrag fordert, gibt es schon. Was fehlt, ist kleiner als eine neue Zentrale:

| Auftrag | Vorhanden | Lücke |
|---|---|---|
| Gesprächsart bestimmen (§4.1) | `DialogueStateTracker.Intent` (10 Absichten), `ChatIntent.Category` (Erlebnis, Erzählung, Steuerung), `ConversationKind` (Alltag/Begleiterin/Rollenspiel), `serious` | keine Klasse für **Bitte/Angebot**, **kurze Absprache/Bestätigung**, **Statusmeldung**, **emotional**; die Klassen werden nicht zu einer Antwort-Tiefe zusammengeführt |
| Antwortlänge dynamisch (§4.2) | `StyleController.lengthLine`: nur „≤ 4 Wörter → kurz“ und Abschied | „Ja komm rüber, kannst du dir holen“ hat 6 Wörter → **kein Hinweis**. Kein „ausführlich erwünscht“, kein „emotional: Raum lassen“ |
| Direkte Reaktion zuerst (§4.3) | nichts | keine Regel „zuerst auf das Gesagte reagieren, keine Nebentätigkeiten“ |
| Schreibstil je Figur (§5) | Figureneditor: `sprache.laenge/emojis/fragen/register/formulierung/redewendungen/verboten`, `gespraech.ton/direkt/tempo/menge`, `gefuehle.intensitaet`, `humor.*` → `ProfileCompiler` | kein Regler für **Begeisterung/Dank**; Stil gilt immer gleich stark, auch bei Kleinkram |
| Floskeln (§3.3) | `StyleController.STOCK_PHRASES` (7 Muster), `RepeatGuard` | „Oh, echt?“, „Mega lieb (von dir)“, „Wie süß“ fehlen; wirkt erst nach 2 Treffern |
| Regieanweisungen (§3.4) | `ACTION_FORMAT` nur „wenn ihr kurz etwas spielt“ (seit #63), Dialogtest H | Gedanken `((…))` sind im Chat Standard („manchmal“) |
| Offene Fäden (§3.6, §7) | `chat_events` (v13) mit Status offen/erledigt/abgesagt/überholt, Ursprung, Zeitbezug; `EventDetector.fromCharacter` | erkennt nur „frag ich dich morgen“, „ich erinner dich“. **„Bin gleich bei dir und hol ihn ab“ wird nicht erkannt**, Angebote des Nutzers („kannst du dir holen“) auch nicht. Kein kurzlebiger Faden (Stunden statt Tage) |
| Erlebnis-Erkennung (§8) | `ChatIntent` (#59/#62): Erzählung ≠ Szene, „lass uns …“ = Erlebnis, „heute nur reden“ | passt. „Ja komm rüber“ löst dort heute kein Treffen aus (`MeetupWish` geprüft), siehe R3 |
| Prüfung vor Ausgabe (§10) | `TurnFinisher` (nur Schutzregeln), Bench-Kennzahlen | keine Stilprüfung; ein Nachbearbeiten des schon gestreamten Texts ist nicht möglich |
| Tests A–J (§11) | Konsistenz-Bench (N12, NP), Dialogtest A–H (`tests/dialogue/scenarios`) | keiner der Fälle A–J; Bench kann keine **Figur-Nachricht als Gesprächsbeginn** (Akkuschrauber-Frage kommt von Mara) |

## 2. Der Akkuschrauber-Fall: warum Mara so antwortet

Gebaut wird der Prompt in `ai/prompt/.../PromptBuilder.kt` (`systemPrompt`, `turnContext`) und `conversation/.../TurnPrompt.kt` (`assemble`). Für Mara im Begleiter-Chat steht dort gleichzeitig:

1. **Mara-Profil** (`character/profile/.../BuiltInFigures.kt`, Figur `mara`): `gefuehle.intensitaet = ausdrucksstark` („Du zeigst Gefühle deutlich“), `sprache.emojis = lebhaft` („auch mehrere in einer Nachricht“), `gespraech.ton = 1` (gefühlsbetont), `gespraech.tempo = 1` (lebhaft), `sozial.extraversion = 2`, `eigenschaften` impulsiv. Routinen: „donnerstags Abend mit Freundinnen“. → „Oh, echt? Mega lieb von dir! 😘“ und „ich pack noch für die Mädels“ sind **profiltreu**, nur nicht situationstreu.
2. **Begleiterin-Zeilen** (`PromptBuilder.COMPANION_LINES`, #64): „Erzähl auch von dir: deine Meinung, deine Vorlieben, wie es dir mit etwas geht.“ → lädt ein, Nebentätigkeiten zu erzählen.
3. **Standardton** (`PromptBuilder` Z. 198): „warm, locker, aufmerksam, mit eigener Meinung, eigenen Gefühlen und Humor“.
4. **Länge**: Mara hat kein `sprache.laenge` → „Passe die Länge an das Gespräch an: kurze Nachrichten bekommen kurze Antworten.“ Die Nutzernachricht (6 Wörter) gilt für `StyleController` nicht als kurz → kein Zughinweis.
5. **Gedanken** `((…))` sind Standard („manchmal“, `DEFAULT_THOUGHTS`), Maras `rollenspiel.gedanken = sparsam` gilt nur im Rollenspiel.

Es gibt **keinen Gegenpol** für kleine organisatorische Absprachen. Alle Signale ziehen Richtung „mehr Gefühl, mehr von dir erzählen“. Das Modell (Gemma 4 E4B) gewichtet die Persönlichkeit hoch, deshalb wird die Antwort lang und überschwänglich.

## 3. Widersprüche und Lasten im Prompt

- W1: „Fass dich eher kürzer“ (Alltag) vs. „Erzähl auch von dir“ (Begleiterin). Beides passt, aber es fehlt die Bedingung „wenn es zum Thema passt“.
- W2: Profil „Gefühle deutlich zeigen“ vs. Grundregel „Gefühle musst du nicht jedes Mal aussprechen“. Ohne Situationsbezug gewinnt das Profil.
- W3: Standard-Emoji-Zeile („ruhig auch zwei oder drei“) und `lebhaft` addieren sich.
- Länge des Regelblocks: rund 720 Token (Messung N12), dazu bis zu 150 Token Zugkontext. Neue Regeln nur durch **Ersetzen**, nicht Anhängen (Auftrag §9).
- Seit #61 steht der Zugkontext bei LiteRT vor der Nachricht: Situationshinweise wirken dort am stärksten und kosten keine Fortsetzung.

## 4. Vorschlag (minimalinvasiv, kein zusätzlicher Modellaufruf)

**4.1 `SituationLens` in `:conversation`** (statt eines neuen „Controllers“ neben den vorhandenen). Eingaben: Nutzernachricht, letzte Antwort der Figur, `DialogueStateTracker.Intent`, `ChatIntent.Category`, `ConversationKind`, `serious`. Ergebnis: eine Situationsklasse und **eine** Zugzeile zu Länge und Ton:

| Klasse (Auftrag §4.1) | Erkennung (Regeln) | Zugzeile (Beispiel) |
|---|---|---|
| REQUEST_OR_OFFER | Angebot/Zusage auf eine Frage der Figur („kannst du dir holen“, „komm rüber“, „klar, mach ich“) | „Kurze Absprache: bestätige direkt, ein bis zwei Sätze, keine Nebentätigkeiten, keine übertriebene Dankbarkeit.“ |
| STATUS_UPDATE / Bestätigung | „Bin gleich da“, „Okay, machen wir so“, „ok“ | „Kurz bestätigen, nichts wiederholen.“ |
| DIRECT_QUESTION | Frage an die Figur | „Beantworte zuerst die Frage.“ (nur bei langer Nachricht) |
| EMOTIONAL_SUPPORT | `serious` oder Gefühlswörter | „Nimm dir Raum, keine Floskeln, nicht kurz abfertigen.“ |
| ausführlich erwünscht (Test J) | „erklär ausführlich“, „erzähl genau“ | „Ausführlich antworten ist hier richtig.“ (hebt Kurz-Hinweise auf) |
| STORY / ACTIVE_EXPERIENCE / TOPIC_CHANGE | aus `ChatIntent` / `DialogueStateTracker` | wie bisher |
| CASUAL / UNCLEAR | sonst | keine Zeile |

`StyleController.lengthLine` geht darin auf. Höchstens eine Situationszeile je Zug.

**4.2 Prompt konsolidieren** (`PromptBuilder`): eine Grundregel ersetzt Z. 200 + 207: „Reagier zuerst auf das, was gerade gesagt wurde. Beschreib keine Nebensächlichkeiten, die niemand gefragt hat. Kleine Absprachen bekommen kurze Antworten, ernste Themen Raum.“ `COMPANION_LINES` Zeile 2 bekommt „wenn es zum Gespräch passt“. Netto etwa ±0 Token.

**4.3 Stil je Figur**: vorhandene Regler nutzen, die Profilzeilen für Gefühl und Emojis bei Absprachen gedämpft lassen (die Situationszeile sagt „passend zu dir, aber knapp“). Neu nur ein Regler `gespraech.begeisterung` (zurückhaltend / herzlich / überschwänglich), Standard „herzlich“. Maras Profil bleibt, siehe N2.

**4.4 Offene Fäden**: `EventDetector.fromCharacter` erkennt Ankündigungen („bin gleich (bei dir|da|drüben)“, „ich hol … ab“, „ich bring … vorbei“, „ich meld mich“), `fromUser` erkennt Zusagen und Angebote an die Figur. Ablage in `chat_events` als `PROMISE_CHARACTER` mit `occurs_at = jetzt` und kurzer Frist (verfällt nach 12 h ohne Bezug). **Keine Schemaänderung.** Erledigt durch „danke fürs Abholen“, „hast du ihn noch?“ usw. über `EventDetector.updates`. Nie als erledigt anlegen.

**4.5 Prüfung**: keine Nachbearbeitung des gestreamten Texts. Leichte Prüfungen messen nur (Bench) und steuern den **nächsten** Zug (wie `StyleController`): Floskelliste um „oh, echt“, „mega lieb“, „wie süß“, „voll lieb“ ergänzen; Gedanken/Sternchen im normalen Chat zählen.

## 5. Messfall und Tests

- **Bench (Messen-Tab):** neues Skript `NC` mit den Fällen A, D, H, I, J (A beginnt mit der Figur-Frage: neues Feld `Script.opening` für eine erste Figur-Nachricht). Echte Figuren **Mara und Lena** aus `BuiltInFigures` (Test G); die bisherige Testfigur heißt auch „Mara“ und wird im Bericht umbenannt („Testfigur“), damit nichts verwechselt wird.
- **Kennzahlen je Fall:** Wörter (Ziel je Klasse, z. B. A ≤ 30), Bestätigungswort vorhanden (A/D/I: danke, super, perfekt, gern, bin gleich), Floskeln, Emojis, Sternchen/Gedanken, Frage am Ende, offener Faden angelegt (H, im Speicher), Fortsetzung, Zeit bis zum ersten Wort. Vorher/Nachher mit „Vergleich“ wie bei N12.
- **Dialogtest (Audit-Thread, #63):** B, C, E, F, G als YAML-Szenarien neben A–H, Abstimmung mit „VERA-Stand prüfen“.
- **JVM-Tests:** `SituationLens` (Klassen für alle Beispielsätze des Auftrags), `EventDetector` (Ankündigungen, nie erledigt angelegt), Prompt-Länge unverändert ±20 Token.
- Blindbewertung (§11): Export mit Antworttexten, ich mische Vorher/Nachher und du bewertest ohne Kennzeichnung.

## 6. Risiken

- R1: Zu knapp bei warmen Figuren. Gegenmittel: Klasse nur bei klaren Mustern, sonst keine Zeile, emotional geht immer vor.
- R2: Regeln für Deutsch sind spröde („kannst du dir holen“ vs. „kannst du mir helfen“). Gegenmittel: Testsätze aus dem Auftrag plus Gegenbeispiele als JVM-Tests.
- R3: Überschneidung mit `ChatIntent`: „Komm einfach kurz rüber“ ist für Mara (Nachbarin) eine echte Absprache, kein erfundenes Treffen. Heute greift `MeetupWish` dabei nicht; damit das so bleibt, kommt der Fall als Gegenbeispiel in die Tests beider Threads.
- R4: Latenz: nur Regeln, keine Zusatzaufrufe. Zugkontext +≤30 Token.
- R5: Begleiterin-Zeilen gehören #64. Änderungen dort nur in Absprache.

## 7. Entscheidungen für dich

- **N1** Gesprächsart als `SituationLens` auf den vorhandenen Bausteinen statt eines neuen, parallelen Controllers. *Empfehlung: ja.*
- **N2** Maras Profil bleibt lebhaft und gefühlsstark; gedämpft wird nur bei kleinen Absprachen. *Empfehlung: ja* (Alternative: Mara selbst ruhiger einstellen).
- **N3** Neuer Regler „Begeisterung“ im Figureneditor (zurückhaltend / herzlich / überschwänglich). *Empfehlung: ja, Standard herzlich.*
- **N4** Kurzlebige Fäden in `chat_events` ohne neue Tabelle, sichtbar unter „Offene Punkte“. *Empfehlung: ja.*

Danach Phase 2 in einem PR: SituationLens, Prompt-Konsolidierung, Fäden, Regler, Messfall NC. Phase 3: dein Gerätelauf mit Vergleich und Blindbewertung.
