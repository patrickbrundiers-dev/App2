# WP1 Gedächtnis 2.0 – Messung und Konzept

Stand: 2026-12-10 · `main` @ `7707ca1` · Plan: `VERA_Weiterentwicklungsplan_2.0` §4 P1 · Audit: `docs/audit/`
In diesem Schritt wurde **nur gemessen und geplant**. Die App ist unverändert, neu ist eine Messung in den Tests (`conversation/src/test/.../MemoryBenchTest.kt`).

## 0. Ergebnis nach dem Bau von G1 + G2 (Patrick: „Ja, G1 und G2 bauen“, 2026-12-10)

| Messung | vorher | nachher |
|---|---|---|
| Wiederfinden, Messfragen (30/100/300 Züge) | 62,5 % | **100 %** (jetzt harter Test: mindestens 90 %) |
| Wiederfinden, andere Formulierungen (Gegenprobe, beim Bau nicht verwendet) | nicht gemessen | **87,5 %** (7 von 8; „Was ist mein Lieblingsgericht?“ fehlt: zusammengesetztes Wort) |
| Tagebuch nennt Vergessenes weiter | ja | **nein** (`forget.json`: `diary_still_mentions: false`) |

Alle 551 Unit-Tests grün. Nicht gemessen: Wirkung auf dem Handy und in echten Antworten (G4).
G3 (Bedeutungssuche) bleibt vorerst zurückgestellt; Anlass wäre, wenn die Gegenprobe im Alltag deutlich schlechter ausfällt.

## 1. Kurzfassung (Messung vor dem Bau)

- Das Gedächtnis hält Figuren sauber getrennt, Korrekturen ersetzen alte Angaben, „Vergiss …“ wirkt, und Rollenspiel wird nie als echte Erinnerung gespeichert. Diese Regeln sind jetzt als Tests festgeschrieben.
- **Die Schwäche ist das Wiederfinden:** Von 8 typischen Rückfragen findet VERA heute **5 (62,5 %)**, egal ob nach 30, 100 oder 300 Zügen. Sie findet einen Fakt nur, wenn die Frage dasselbe Wort enthält wie die Erinnerung. „Was arbeite ich?“ findet „Beruf: Elektriker“ nicht, „Was esse ich am liebsten?“ findet „Lieblingsessen: Käsespätzle“ nicht, „Welche Musik höre ich gern?“ findet „mag Jazz“ nicht.
- **Löschen reicht nicht weit genug:** Nach „Vergiss das mit Jazz“ ist der Fakt weg, aber ein Tagebucheintrag mit Jazz taucht weiter im Prompt auf.
- Vorschlag: zuerst zwei kleine, gut prüfbare Verbesserungen (Suchwörter je Fakt-Art, Löschen auch im Tagebuch), dann neu messen. Erst wenn das nicht reicht, ein kleines lokales Sprachmodell für Bedeutungssuche.

## 2. Messung (reproduzierbar, ohne Modell)

`./gradlew :conversation:test --tests '*MemoryBenchTest*'` → `conversation/build/reports/memory-bench/report.json`

Aufbau: eine Figur, 8 Kernfakten am Anfang, danach Füllsätze und bis zu 40 weitere Vorlieben („Ich mag Wandern.“). Am Ende je Fakt eine natürliche Rückfrage. Treffer = der erwartete Wert steht in den abgerufenen Fakten (höchstens 8).

| Fakt | Rückfrage | 30 Züge | 100 Züge | 300 Züge |
|---|---|---|---|---|
| Name | Wie heiße ich? | ✅ | ✅ | ✅ |
| Wohnort | Wo wohne ich? | ✅ | ✅ | ✅ |
| Beruf | Was arbeite ich? | ❌ | ❌ | ❌ |
| Haustier | Wie heißt mein Hund? | ✅ | ✅ | ✅ |
| Lieblingsessen | Was esse ich am liebsten? | ❌ | ❌ | ❌ |
| Musik | Welche Musik höre ich gern? | ❌ | ❌ | ❌ |
| Alter | Wie alt bin ich? | ✅ | ✅ | ✅ |
| Notiz („Merk dir …“) | Wie heißt meine Schwester? | ✅ | ✅ | ✅ |
| **Quote** | | **62,5 %** | **62,5 %** | **62,5 %** |

Weitere Prüfungen (alle bestanden, jetzt harte Tests): zwei Figuren mit 48 Fakten ohne Übertritt · Widerspruch Köln → Bonn: nur Bonn wird abgerufen · „Vergiss …“ entfernt den Fakt aus dem Abruf · Rollenspiel-Aussage wird nicht gespeichert.
Gemessen, nicht bestanden: Tagebuch nennt den vergessenen Fakt weiter (`forget.json`: `diary_still_mentions: true`).

Nicht gemessen (braucht Modell oder Gerät): ob die Figur abgerufene Fakten in der Antwort richtig benutzt, Abruf mit echter Modell-Zusammenfassung im Tagebuch, Tempo auf dem Handy.

## 3. Abgleich mit dem Plan (P1)

| Plan P1 | Stand im Code | Bewertung |
|---|---|---|
| 1–2 Trennung je Figur (`character_id`) | jede Abfrage filtert nach Figur; Test mit 48 Fakten | ✅ |
| 3 Verzweigung (`branch_id`) | keine Gesprächsverzweigung in der App | offen, Entscheidung E1 |
| 4–6 Herkunft, Konfidenz, Status | `source_type`, `origin`, `confidence`, `confirmation_status`, `status`, DB-Regeln | ✅ |
| 5 Fakt/Vermutung/Wunsch/offenes Anliegen/Szenenereignis | Fakt, Vorliebe, Episode, Story-Ereignis vorhanden; **Wunsch und offenes Anliegen fehlen** | Überschneidung mit Thread „Ereignissystem“ (PR #43): dort geplant, nicht doppelt bauen |
| 7–8 Veraltet, Widerspruch, Korrektur | neuere Angabe ersetzt ältere (`SUPERSEDED`), „Stimmt nicht“ in der Gedächtnis-Ansicht | ✅ |
| 9 Volltext vs. semantisch messen | Messung oben; semantisch noch nicht vorhanden | Schritt G3 |
| 10 Abruf nach Relevanz, Aktualität, Figur | gewichtete Formel in `MemoryRepository.retrieve` | ✅, aber Wortlücke (G1) |
| 11 Änderungen protokollieren | `memory_corrections`; Löschungen nur als Anzahl in `deletion_log` | ausreichend (bewusst ohne Inhalt) |
| 12 Löschen inkl. Index, Cache, Abgeleitetes | Suchindex per Trigger ✅; **Tagebuch nicht** | G2 |
| 13 Geschützter Bereich für Privates | `memory_items_intimate` + eigener Index; Gerätetest „intimate_isolated“ am 9.12. grün | ✅ |
| 14 Backup verschlüsselt mit Prüfung | `.vera` mit AES nur mit Passwort; ohne 18+-Daten ist Passwort optional | Entscheidung E2 |

## 4. Vorschläge

### G1 · Suchwörter je Fakt-Art (Aufwand S)
- **Stelle:** `FactExtractor` (`core/memory/.../FactExtractor.kt`) setzt `search_text`; `TextNormalizer.terms`.
- **Lösung:** Jede Fakt-Art bekommt feste Suchwörter in `search_text` (nicht im angezeigten Text): Beruf → „arbeit job beruf arbeite“; Lieblings-X → „liebsten X“; Vorliebe → „mag gern liebsten“ plus eine kleine Wortliste für häufige Bereiche (Musik, Essen, Sport, Filme). Bestehende Einträge bekommen die Wörter beim App-Start nachgetragen (nur `search_text`, FTS-Trigger aktualisieren den Index). Keine Schema-Änderung.
- **Tests:** Messung oben, Ziel ≥ 90 %; alle bestehenden Gedächtnistests.

### G2 · Vergessen erreicht auch das Tagebuch (Aufwand S–M)
- **Stelle:** `MemoryRepository.forgetMatching`, `DiaryRepository`.
- **Lösung:** Bei „Vergiss …“ werden Tagebuchsätze mit dem Begriff aus den gespeicherten Einträgen entfernt (Satz raus, Eintrag bleibt). Ist danach nichts mehr übrig, wird der Eintrag gelöscht. Hinweis unter der Nachricht: „Vergessen: … (auch im Tagebuch)“.
- **Tests:** `forget.json` muss `diary_still_mentions: false` zeigen; Tagebuch anderer Figuren unverändert.

### G3 · Bedeutungssuche nur bei Bedarf (Aufwand L, später)
- Wenn G1 unter 90 % bleibt: kleines mehrsprachiges Embedding-Modell (Größenordnung 30–120 MB, offline, über die vorhandene sherpa-onnx-/ONNX-Laufzeit) als zweite Trefferquelle neben FTS. Vorher Lizenz und Tempo auf dem Handy prüfen. Gelöschte Einträge müssen auch aus dem Vektorindex verschwinden (Plan P1.12).

### G4 · Langzeittest mit Modell (Aufwand M)
- Messen-Tab: neuer Fall „Gedächtnis 100 Züge“ (feste Eingaben, Rückfragen am Ende, nur Treffer/kein Treffer im Bericht, keine Inhalte). Ergänzt die Messung oben um die Frage, ob die Figur die Fakten auch richtig benutzt.

## 5. Entscheidungen für Patrick

- **E1** Gesprächsverzweigung: gewünscht? (Sonst streiche ich P1.3/PRD-7/8 aus dem Plan.)
- **E2** Sicherung immer mit Passwort?
- **E5** Reihenfolge: G1 + G2 jetzt bauen, danach neu messen; G3 nur, wenn nötig. (Empfehlung)

## 6. Abhängigkeiten

- „Wunsch“ und „offenes Anliegen“ als Erinnerungsart plant der Thread „Gespräche natürlicher machen mit Ereignissystem“ (Draft-PR #43, Schema v13). WP1 legt dafür keine eigenen Tabellen an.
- Gerätelauf `docs/ABNAHME_1_GERAET.md` bestätigt die Datenbank auf dem Handy nach dem Fix vom 9.12.
