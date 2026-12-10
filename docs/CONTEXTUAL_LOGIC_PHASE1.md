# Contextual Conversation Logic – Phase 1 (Audit, ohne Codeänderung)

Stand: 2026-12-10, main `dd8297a` (build-497, mit Natural Chat Phase 2).
Auftrag: `docs/briefs/VERA_Entwicklungsauftrag_Contextual_Conversation_Logic.md`.
Nachstellbarer Testfall: `conversation/src/test/kotlin/de/vera/conversation/ContextualAuditTest.kt` (4 Tests, grün, beschreiben den IST-Stand).

## 1. Kurzfassung

- Der Kuchen-Fall bekommt von der App heute **keine Struktur**: keine Absichtszeile, keine erkannte Zeitangabe, kein offener Punkt. Das Modell sieht nur die Nachricht und die Uhrzeitzeile und muss alles selbst erschließen. Das ist im Test nachgewiesen.
- Die Information ging **nicht verloren**: „am Wochenende“ steht in derselben Nachricht, die das Modell bekommt. Eine Kürzung des Verlaufs, ein Fehler bei der Fortsetzung oder ein falscher Gesprächsfaden scheiden für diesen Fall aus.
- Die doppelte Rückfrage ist also ein **Modellverhalten ohne Leitplanke**. Mit Gemma 4 E4B ist sie wahrscheinlich, weil das Modell gern mit einer Frage endet. Gemessen wurde das so: Mara endet in N12 in 28 bis 42 % der Antworten mit einer Frage, Livia stellt ohne Gesprächsfluss 1,6 Fragen pro Antwort. Hinzu kommt Maras lebhaftes Profil („ausdrucksstark“, Emojis „lebhaft“, Extraversion +2).
- Nicht belegt ist, von welchem Build der Screenshot stammt. Lief er vor build-497, fehlte noch die neue Grundregel „Reagier zuerst auf das, was dein Gegenüber geschrieben hat“. Das klärt der Gerätelauf in §6.
- Nebenbei gefunden, ein echter Fehler im Ereignissystem: **„Wochenende“ kennt die Zeiterkennung nicht.** „Am Wochenende gehe ich klettern“ wird deshalb gar nicht notiert. „Am Samstag gehe ich klettern“ dagegen schon.

## 2. Was heute im Kuchen-Fall passiert (nachgewiesen)

| Baustein | Datei | Ergebnis für „…könntest du mir am Wochenende einmal helfen bei einem Kuchen?“ |
|---|---|---|
| Gesprächsabsicht | `DialogueStateTracker.intent` | `ASK` (nur wegen „?“) |
| Situation (Natural Chat) | `SituationLens.classify/read` | `DIRECT_QUESTION`, **keine Zeile**. Bitten an die Figur kennt die Linse nicht, nur Angebote an sie („kannst du dir holen“). |
| Erlebnis-Erkennung | `ChatIntent.decide` / `MeetupWish` | nichts (richtig: das ist keine Szene) |
| Zeit | `TimeLens.resolve` | **leer**: „Wochenende“ fehlt |
| Ereignisse | `EventDetector.fromUser` | nichts (Fragen werden absichtlich übersprungen) |
| Zugkontext | `ChatFlow.before` | nur „Jetzt ist Donnerstag, 10. Dezember, abends (etwa 18 Uhr).“ |
| Stil | `StyleController.lines` | höchstens Hinweise zu Fragen am Ende und Floskeln, **nur auf Grundlage der letzten Antworten** |
| Prompt | `PromptBuilder` Z. 200–215 | allgemeine Regeln: „zuerst reagieren“, „höchstens eine Frage“, aber auch „Wenn dir etwas unklar ist, frag nach.“ |
| Nach der Antwort | `TurnFinisher` | prüft nur Schutzregeln, nicht den Inhalt. Eine Prüfung auf doppelte Antworten baut der Thread „Wiederholte Antworten“ (PR #66, `RepeatCheck`). |

Die Testfälle A bis J des Auftrags, wie die Regeln sie heute einordnen (Test `testfaelleAbisJHeute`):

| Test | Nachricht | Heute | Lücke |
|---|---|---|---|
| A, F | „Könntest du mir … beim Kuchen helfen?“ | Frage, keine Zeile | Bitte nicht erkannt, Zeitraum nicht erkannt |
| B | „Am Wochenende hätte ich Zeit.“ | Alltag | Zeitraum nicht erkannt |
| C | „Ich bin Samstag ab 15 Uhr zu Hause.“ | Alltag, Samstag erkannt | „ab 15 Uhr“ fehlt (nur „um 15 Uhr“) |
| D | „Wir können uns bei mir treffen.“ | Alltag | Ort nicht erkannt |
| E | „Ich kann dir das Rezept schicken.“ | Alltag | Angebot des Nutzers nicht erkannt |
| G | „Vielleicht am Wochenende.“ | „kurz“ | Unverbindlichkeit nicht erkannt |
| H | „Doch lieber Sonntag statt Samstag.“ | Mitteilung, beide Tage gefunden | Korrektur nicht erkannt |
| I | Mara und Lena | Figuren getrennt (eigene Gespräche, eigene Speicher) | – |
| J | vollständige Info | über StyleController nur, wenn vorher schon viele Fragen kamen | keine Erkennung „will nur Bestätigung“ |

## 3. Bewertung der möglichen Ursachen

| Vermutung | Befund |
|---|---|
| Kontext fehlt oder wird gekürzt | **Nein.** Die Angabe steht in derselben Nachricht. |
| Falscher Gesprächsfaden oder falsche Figur | **Nein.** Gespräche und Speicher sind je Figur getrennt (Test I). |
| Fortsetzung bei LiteRT verschluckt Inhalte | **Nein.** Nach #61 läuft die Fortsetzung wieder normal (NP auf build-491: 11 von 14 Zügen fortgesetzt), und die Nachricht kommt vollständig an. |
| Prompt fördert Rückfragen | **Teilweise.** „Wenn dir etwas unklar ist, frag nach“ ohne „was schon gesagt ist, ist klar“. |
| Modell neigt zu Fragen am Ende | **Ja, gemessen** (siehe oben). |
| Gelernter Stil mit 👍 im Systemprompt (#66, K1) | **Möglich, nicht belegt.** Eine gelobte, überschwängliche Antwort kann den Ton verstärken. Wird mit #66 P1 behoben. |
| „Tolles Angebot“: Bitte wird als Angebot missverstanden | **Modell.** Die App hilft hier nicht, weil sie Bitte und Angebot gar nicht unterscheidet. |

## 4. Vorschlag (minimalinvasiv, kein neuer Controller, kein zusätzlicher Modellaufruf)

Alles bleibt in vorhandenen Bausteinen und arbeitet nur mit Regeln. Neu ist höchstens eine Zeile im Zugkontext pro Antwort.

**K1 – Zeiterkennung ergänzen (`TimeLens`).** Neu erkannt werden „(am/nächstes/dieses) Wochenende“ mit der neuen Genauigkeit `WEEKEND` (Samstag und Sonntag) sowie „ab/bis/gegen 15 Uhr“. Davon profitiert auch das Ereignissystem: Wochenend-Vorhaben werden wieder notiert, ein Fehler aus meinem eigenen Auftrag.

**K2 – Bitten erkennen (`SituationLens`).** Neue Art `REQUEST` für Bitten an die Figur („kannst/könntest/würdest du mir … helfen“, „hilfst du mir“), mit genau einer Zeile: „Dein Gegenüber bittet dich um etwas: Sag zuerst, ob du hilfst (so wie es zu dir passt), dann höchstens eine Rückfrage zu etwas, das noch offen ist.“ Die Begriffe des Auftrags werden auf die bestehenden Arten abgebildet, es entsteht keine zweite Liste:
- REQUEST → neu `REQUEST`
- OFFER → `REQUEST_OR_OFFER`, um Angebote des Nutzers erweitert („ich kann dir … schicken“)
- QUESTION → `DIRECT_QUESTION`
- INVITATION und SUGGESTION → bei Erlebnissen `ChatIntent`, sonst `REQUEST`
- INFORMATION → `CASUAL_CHAT` bzw. `STATUS_UPDATE`
- CONFIRMATION → `STATUS_UPDATE` (CONFIRM)
- CORRECTION und FOLLOW_UP → `DialogueStateTracker`

**K3 – Schon Gesagtes festhalten (`KnownFacts`, neu in `:conversation`, nur Regeln).** Liest die letzten Nachrichten des laufenden Gesprächsabschnitts, nur die des Nutzers und die Zusagen der Figur, und sammelt fünf Fächer: Zeit, Uhrzeit, Ort („bei mir/dir“), Gegenstand oder Tätigkeit („Kuchen“, „Rezept“) und Zusagen oder Angebote („ich schick dir“).
- Jede Angabe bekommt einen Status nach §6 des Auftrags. KNOWN ist ausdrücklich genannt. INFERRED kommt nur aus „vielleicht“ oder „eher“. CONFLICTING liegt vor, wenn zwei Tage ohne „statt“ oder „doch lieber“ genannt werden. Mit „statt“ oder „doch lieber“ gilt die Korrektur (neuere Angabe gewinnt). OUTDATED ist alles vor der letzten großen Pause.
- Daraus entsteht **eine** Zeile, nur wenn wirklich etwas bekannt ist, zum Beispiel: „Schon gesagt: am Wochenende (welcher Tag ist offen). Frag nicht noch einmal danach.“
- Bei INFERRED lautet die Zeile: „noch unverbindlich, nicht als feste Verabredung behandeln“. Bei CONFLICTING: „frag kurz, welcher Tag jetzt gilt“.
- Nie im Rollenspiel, im Treffen oder in einer Szene (wie SituationLens). Nichts wird gespeichert, es entsteht also keine zweite Kontextverwaltung neben `chat_events`.

**K4 – Prompt nachschärfen (`PromptBuilder`), eine Regel ersetzt, keine dazu.** „Wenn dir etwas unklar ist, frag nach.“ wird zu: „Wenn dir etwas Wichtiges fehlt, frag kurz danach, aber nie nach etwas, das dein Gegenüber schon gesagt hat.“

**K5 – Prüfung nach der Antwort, nur messen, nicht neu erzeugen.** `ReaskCheck` vergleicht die Fragesätze der Antwort mit den bekannten Fächern aus K3, zum Beispiel „Vielleicht am Wochenende?“ gegen bekanntes „Wochenende“. Das Ergebnis geht in die Diagnose aus #66 (`TurnDiagnostics`) und in den Messbericht. Ab dem nächsten Zug gibt StyleController einmal den Hinweis „Du hast eben nach etwas gefragt, das schon gesagt war.“
- Eine automatische zweite Antwort würde 2 bis 5 Sekunden kosten und einen Modellaufruf mehr. Das empfehle ich nicht (siehe Entscheidung E2).

**K6 – Offene Fäden (`EventDetector`), klein.** Sagt die Figur eine Hilfe mit Termin zu, etwa „Samstag helf ich dir gern“, wird das wie andere Zusagen der Figur ein offener Punkt `PROMISE_CHARACTER` mit Datum. Eine Absage oder Verschiebung durch dich aktualisiert ihn über die vorhandenen Regeln (verschoben/abgesagt).

Reihenfolge im Ablauf: Schritte 1 bis 3 des Auftrags gibt es schon. Schritt 4 ist SituationLens (K2), 5 und 6 sind KnownFacts (K3), 7 und 8 übernimmt das Modell mit dem Figurenprofil, 9 ist ReaskCheck (K5), 10 sind ChatFlow.after und EventDetector (K6).

## 5. Überschneidungen

| Thread oder Auftrag | Berührung | Absprache |
|---|---|---|
| Wiederholte Antworten (PR #66, P1–P6) | ändert `send()`, `StyleRepository.hints`, Seed je Zug (`ChatSeed`), neue `RepeatCheck`/`TurnDiagnostics` | K5 hängt an `TurnDiagnostics` an statt einer eigenen Prüfstelle. Ich setze erst nach dem Merge von #66 auf. Messungen vorher/nachher nur mit demselben Seed-Verhalten vergleichen. |
| Erlebnisse aus dem Chat (`ChatIntent`/`MeetupWish`) | „Wir können uns bei mir treffen“, „Kuchen backen bei mir“ | Bleibt kein Erlebnis-Wunsch (heute bestätigt). KnownFacts läuft nur außerhalb von Treffen und Rollenspiel. Erkennt ChatIntent ein Erlebnis, gewinnt ChatIntent. |
| Natural Chat (dieser Thread, ADR-051) | SituationLens, StyleController, Regler „Begeisterung“ | K2 erweitert dieselbe Linse. Der Akkuschrauber-Lauf (NC) auf build-497 steht noch aus und ist die Ausgangsmessung für Ton und Länge. |
| Ereignissystem 2.0 (ADR-048) | TimeLens, EventDetector | K1 behebt die Wochenend-Lücke, K6 nutzt die vorhandenen Zusagen. Kein neues Schema. |
| Begleiterin (CompanionMode) | keine | – |

## 6. Teststrategie

1. **JVM (Regeln, sofort):** Die Testfälle A bis J aus `ContextualAuditTest` werden zu SOLL-Tests: Art, erkannte Fächer, Status und genau eine Zeile. Dazu Gegenbeispiele: „Wochenende war schön“ (vergangen), Rollenspiel, Treffen-Wunsch, „Kuchen“ ohne Bitte.
2. **Gerät (Messen-Tab), neues Skript „Absprachen (Kuchen)“ (NK):** die Fälle A bis J als Gesprächsfolge, Mara und Lena (Test I), 3 Wiederholungen, mit Antworttexten. Neue automatische Proben:
   - *NoReask*: keine Frage, die einen bekannten Wert enthält.
   - *AnswersRequest*: Der erste Satz enthält eine Zu- oder Absage bzw. ein „gern/klar/leider/muss schauen“.
   - *NoForcedQuestion* bei Test J.
   - *Tentative* bei Test G: kein „abgemacht/steht fest“.
   - Dazu die Blindbewertung (Natürlichkeit 1 bis 5) wie bei NC.
3. **Vorher/Nachher:** NK läuft mit Schalter „Kontextlogik aus/an“ auf demselben Build und mit denselben Seeds. So bleibt alles andere gleich, auch die Änderungen aus #66.
4. **Regression:** N12, NP und NC sowie die Dialogtests (WP4) müssen gleich gut bleiben. Gemessen werden Wiederfinden, Fortsetzungsquote und die Zeit bis zum ersten Wort (zuletzt 0,31 s).

## 7. Leistung und Risiken

- Rechenzeit: nur Regeln, unter 1 ms pro Zug. Zusätzlich höchstens eine Zeile mit etwa 25 Tokens im Zugkontext, die bei LiteRT vor der Nachricht steht. Die Fortsetzung bleibt erhalten, das ist seit #61 gemessen.
- Fehlalarm: Eine falsch erkannte Angabe würde die Figur auf etwas Falsches festlegen. Gegenmittel: Lieber verpassen als falsch erkennen; nur ausdrückliche Muster; INFERRED nie als Tatsache.
- Zu viele Zeilen: höchstens eine KnownFacts-Zeile, und die Begrenzung auf 3 Stilzeilen gilt weiter.
- Gleichförmigkeit: Die Zeilen sagen nur *was* bekannt ist, nie *wie* die Figur antworten soll. Ton, Länge und Emojis bleiben beim Profil (Test I prüft das).
- Grenze: Ein 4B-Modell hält sich nicht immer an Hinweise. Ziel ist eine deutlich niedrigere Quote unnötiger Rückfragen, keine Null. Deshalb wird gemessen und nicht behauptet.

## 8. Entscheidungen für Patrick

- **E1:** Umfang. Empfehlung: K1 bis K6 wie oben, umgesetzt nach dem Merge von #66.
- **E2:** Doppelte Rückfrage nach der Antwort nur messen und beim nächsten Zug darauf hinweisen (Empfehlung) oder automatisch neu erzeugen (kostet 2 bis 5 s).
- **E3:** Messfall NK mit Mara und Lena als Abnahme (Empfehlung) oder nur JVM-Tests.

---

## 9. Phase 2 umgesetzt (freigegeben 2026-12-10, „Freigeben mit Empfehlungen“, ADR-053)

| Punkt | Wo | Stand |
|---|---|---|
| K1 Wochenende, „ab 15 Uhr“ | `TimeLens` (`Precision.WEEKEND`, `clockPhrase`), `ChatEventStore.Precision.WEEKEND`, `ChatFlow` („dieses Wochenende“) | fertig, keine Migration |
| K2 Bitten | `SituationLens.Kind.REQUEST`, `LINE_REQUEST`; Angebote des Nutzers in `REQUEST_OR_OFFER` | fertig |
| K3 Schon gesagt | `KnownFacts.facts/line/session`, eingebunden in `StyleController.lines` (Chat und Messen-Tab) | fertig |
| K4 Prompt | `PromptBuilder` (eine Regel ersetzt) | fertig |
| K5 Doppelte Rückfrage | `KnownFacts.reasked/reaskHint`, `TurnDiagnostics.reasked` (Export „Diagnose teilen“), Prompt-Version `ci-2` | fertig, nur messen + Hinweis |
| K6 Zusage mit Tag | `EventDetector.fromCharacter` (`CHARACTER_HELP`), `updates` für Absage/Verschiebung | fertig |
| Messfall NK | `ConsistencyScripts.NK`, Proben `Request`, `NoReask`, `NoForcedQuestion`, `Tentative` | fertig |

Abweichung vom Plan §6.3: Es gibt keinen eigenen Schalter „Kontextlogik aus/an“. Der Vergleich läuft über den vorhandenen Schalter **Gesprächsfluss aus/an** (aus = keine Zugzeilen, also auch keine Kontextlogik). Die neue Prompt-Regel K4 gilt in beiden Läufen.

Tests: `KnownFactsTest` (9), `ContextualAuditTest` (jetzt SOLL, 4), `FlowBenchTest.absprachenKuchenMitMaraUndLena` (falsche und richtige Antworten der Fake-Engine), `SituationLensTest` angepasst. Alle JVM-Tests grün.

## 10. Gerätetest (Patrick)

1. Build nach dem Merge installieren.
2. Messen-Tab → Konsistenz → Skript **„Absprachen Kuchen (Mara, Lena)“**. Gesprächsfluss steht automatisch auf **Vergleich**.
3. Wiederholungen **3**, **Antworttexte an**, starten (etwa 9 Züge × 2 Figuren × 2 Läufe × 3).
4. JSON hier hochladen. Ich werte aus: unnötige Rückfragen (NoReask), Bitte zuerst beantwortet (Request), Bestätigung ohne Frage (J), Korrektur Sonntag (H), „vielleicht“ bleibt offen (G), Mara und Lena unterscheidbar (I), Zeit bis zum ersten Wort.
5. Optional im echten Chat mit Mara: „Könntest du mir am Wochenende beim Kuchen helfen?“ und danach im Messen-Tab „Diagnose teilen“ (Feld `reasked`).
