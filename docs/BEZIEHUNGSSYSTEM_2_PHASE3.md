# Beziehungssystem 2.0 – Bericht Phase 3 (Speicher)

Stand: 2026-12-09. Freigabe: Patrick 17:00 („alle Empfehlungen umsetzen“). Entscheidung: ADR-041.

## 1. Was wurde geändert?

| Datei | Änderung |
|---|---|
| `core/memory/.../Schema.kt` | Schema v8 mit 8 Tabellen. Alle hängen an Charakter und Story-Branch, mit Prüfungen in der Datenbank (5er-Schritte, Status, Längen). |
| `core/memory/.../RelationshipStore.kt` | neu: laden (mit Übernahme der alten Werte), Turn speichern, Timeline, Vorschläge bestätigen, korrigieren und löschen mit Neuberechnung, zurücksetzen |
| `core/memory/.../RelationshipStoreTest.kt` | 6 Tests gegen echtes SQLite |
| `core/memory/.../CharacterSettingsTest.kt` | erwartet jetzt die aktuelle Schema-Version statt fest 7 (Sinn unverändert: alte Datenbank wird auf den neuesten Stand gebracht) |

## 2. Entscheidungen

- **Kein eigener Timeline-Speicher.** Die Timeline ist eine Abfrage auf die Ereignisse. Dadurch kann eine Korrektur nicht an einer Kopie vorbeigehen.
- **Übernahme in Kotlin statt SQL.** Die Abbildung von Stufe auf Phase und Beziehungsart liegt schon getestet im Domain-Modell. Die übernommenen Werte werden als Grundlinie gespeichert, damit eine spätere Neuberechnung dort ansetzt.
- **Korrektur rechnet neu.** Nach einer Korrektur oder Löschung werden alle gültigen Ereignisse Tag für Tag neu angewendet. Ein falsches Erlebnis verschwindet also auch aus Werten, Gefühlen und Konflikten, nicht nur aus der Liste. Phase und Beziehungsart bleiben, weil sie laut Auftrag nie zurückgehen.
- **Story-Branches** sind im Speicher schon vollständig getrennt (`branch_id`). Verzweigungen im Rollenspiel selbst gibt es noch nicht, wie im Bericht zu Phase 1 vorgeschlagen.

## 3. Tests (tatsächlich ausgeführt)

`./gradlew :core:memory:test` lokal: **51 Tests, 0 Fehler**. Die übrigen JVM-Module sind weiter grün.

| Test | Prüfung | Ergebnis |
|---|---|---|
| D Erinnerung nach Neustart | Datei-Datenbank schließen und neu öffnen: Erlebnis in der Timeline, Wert, offener Konflikt, Versprechen und Kränkung sind noch da; die Versöhnung setzt dort an | grün |
| L Trennung | Zwei Charaktere und ein Branch, keine Vermischung; fremde Ereignisse werden abgewiesen; Charakter löschen entfernt seine Beziehungsdaten | grün |
| M Korrektur | korrigiertes Erlebnis fehlt in Timeline, Wert und Gefühlen; gelöschtes Ereignis hat keinen Text mehr | grün |
| Bestätigung | Modellvorschlag wirkt erst nach Bestätigung | grün |
| Übernahme | alte Stufe „Verliebt“ wird zu Phase „Emotionale Nähe“ und Beziehungsart Romantik, Werte gerundet, keine doppelte Übernahme | grün |
| Datenbankregel | ein Wert wie 42 wird von der Datenbank abgelehnt | grün |

## 4. Gemessen oder geschätzt?

Gemessen sind nur die grünen Tests. Auf dem Gerät läuft das noch nicht, weil die App die neuen Tabellen erst ab Phase 4 nutzt. Speicher: wenige hundert Byte je Ereignis. Die Abfragen laufen über Indizes auf Charakter, Branch und Zeit. Alles bleibt in der verschlüsselten Datenbank und offline.

## 5. Offen

- Phase 4: Gesprächssteuerung. Dazu gehören Regel-Detektoren aus deinen Nachrichten, der Beziehungskontext im Prompt (mit Budget), die Umstellung der App vom alten System und die Stufentexte ohne festgelegte Gefühle.
- Rituale und Vorlieben haben Tabellen, aber noch keine Logik. Sie kommen mit Phase 4 und 5.
- Export in die Sicherung: Die Sicherung kopiert die ganze Datenbank, die neuen Tabellen sind also enthalten. Das muss auf dem Gerät noch geprüft werden.

## 6. Nächster Schritt

Phase 4 (Gesprächssteuerung), dann Phase 5 (Oberfläche).
