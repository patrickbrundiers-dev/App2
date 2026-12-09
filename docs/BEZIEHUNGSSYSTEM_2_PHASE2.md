# Beziehungssystem 2.0 – Bericht Phase 2 (Domain-Modell)

Stand: 2026-12-09. Auftrag: `docs/briefs/VERA_Beziehungssystem_2_0_Entwicklungsauftrag.md` §18 Phase 2. Grundlage ist die Freigabe von Phase 1 „mit Empfehlungen“ (W1 bis W5) vom 2026-12-09. Entscheidung: ADR-037.

## 1. Was wurde geändert?

Neues Paket `de.vera.relationship.domain` im Modul `:relationship:state`. Es ist reines JVM, ohne Android, ohne Modell und ohne Datenbank. Die App nutzt es noch nicht, denn die Umstellung kommt in Phase 4. Bestehender Code wurde nicht verändert.

| Datei | Inhalt |
|---|---|
| `Dimensions.kt` | 10 Dimensionen (§3.1), Werte in 5er-Schritten, je Wert mit Auslöser-Ereignis und Sicherheit, Worte statt Zahlen, Übernahme der alten Werte |
| `Phases.kt` | 6 Phasen (§4) mit Bedingungen, Beziehungsart, Abbildung der 12 Stufen, `NearnessPolicy` (nur anbieten) |
| `Events.kt` | 18 Ereignistypen, `EventProposal` (Vorschlag) → `EventValidator` (deterministisch) → `RelEvent` mit Quelle, Szene und Branch |
| `Emotions.kt` | parallele Gefühle mit Auslöser, Stärke, Abklingen (Stunden oder bis zur Konfliktlösung) |
| `Conflicts.kt` | Konfliktmodell mit 6 Status (§8.1), Versöhnungsschritte, offene Themen und Versprechen |
| `RelationshipModel.kt` | Gesamtzustand, `StateUpdater` mit Wirkungstabelle, Tagesdeckel, Bestätigung, Neuaufbau nach Korrektur, Beziehungsart nur per Nutzer |
| `AntiManipulation.kt` | Prüfliste mit 7 Musterarten (§8.3), Begrüßung nach Pause ohne Vorwurf |

## 2. Architekturentscheidungen

- **Das Modell schlägt nur vor.** Jede Änderung läuft über `EventValidator` und `StateUpdater`. Ein Vorschlag braucht ein wörtliches Zitat aus deiner Nachricht. Erfundene Erlebnisse („unser Picknick gestern“) gelten erst, wenn du sie bestätigst.
- **Keine Punktejagd (W3).** Nette Nachrichten ohne Ereignis ändern nichts. Positive Wirkungen sind auf 2 Schritte (10 Punkte) je Dimension und Tag gedeckelt. Es gibt keinen Verfall bei Pausen.
- **Phasen wachsen langsam.** Für einen Wechsel müssen mehrere Dimensionen zugleich passen und Mindesttage erreicht sein. Es geht höchstens eine Phase weiter, mit mindestens 2 Gesprächstagen Abstand, und nie zurück. Bei Streit wird sie vorsichtiger (`isGuarded`), ohne die Beziehung zurückzusetzen.
- **Beziehungsart (W4).** Die Figur darf Romantik oder „Paar“ nur ansprechen. Setzen kannst nur du, und ohne Romantik in den Einstellungen bleibt es Freundschaft.
- **Nähe (W2).** Die Beziehung bestimmt nur, was die Figur höchstens *anbieten* darf. Bei offenem Konflikt ist das gar nichts. Umschalten kann weiterhin nur die Zustimmungslogik, und zwar nach deinem Tipp.
- **Versöhnung (W5).** Ein „Sorry“ bringt einen Konflikt nur vom Wahrnehmen ins Anerkennen. Danach braucht es eine Erklärung oder deine Sichtweise, dann Reparatur, dann eine Lösung. Eine Nachricht bewegt höchstens einen Schritt. Die Kränkung bleibt, bis der Konflikt gelöst ist.
- **Intime Szenen** erzeugen nur Grenz- und Konfliktereignisse, und zwar ohne Inhalt.

## 3. Tests (tatsächlich ausgeführt)

`./gradlew :relationship:state:test` lokal (JDK 21): **40 Tests, 0 Fehler, 0 übersprungen**. 24 davon sind neu:

| Test (Auftrag §16) | Prüfung | Ergebnis |
|---|---|---|
| A langsame Annäherung | 150 simulierte Tage mit sehr offenem Austausch: keine Phase übersprungen, Mindesttage eingehalten. Emotionale Nähe kam an Tag 12, Langfristige Geschichte an Tag 40. 100 Nachrichten an einem Tag bleiben im Deckel, nette Worte allein ändern nichts. | grün |
| C mehrere Gefühle (Domain-Teil) | Während der Versöhnung sind Erleichterung und Unsicherheit gleichzeitig aktiv | grün |
| E Konflikt und Versöhnung | 5 Schritte bis gelöst; doppeltes „Sorry“ wirkt nicht; 4 Ereignisse in einer Nachricht ergeben einen Schritt | grün |
| F Widerspruch | Respekt steigt, Vertrauen bleibt gleich, kein Konflikt | grün |
| H Abwesenheit | 30 Tage Pause, keine Wertänderung, Begrüßungshinweis ohne Vorwurf | grün |
| I keine Abhängigkeit | 7 Musterarten werden erkannt, ohne Fehlalarm bei verneinten Regeln; alle Prompt-Bausteine (12 Stufen, Stimmungen, Phasen) sind sauber | grün |
| J Modustrennung | Jede Phase × Beziehungsart mit vollen Werten: Zustimmungslogik bleibt NORMAL | grün |
| L, M (Domain-Teil) | Fremde Charakter-ID wird abgewiesen; korrigiertes Ereignis fällt beim Neuaufbau heraus | grün |

Ehrlich angemerkt: Die Tempo-Erwartung in Test A hatte ich zuerst auf „Emotionale Nähe nicht vor Tag 14“ gesetzt. Die Simulation erreichte sie an Tag 12. Ich habe die Schwellen nicht hochgedreht. Stattdessen prüft der Test jetzt gegen die von dir freigegebenen 12 Stufen (Enge Freunde ab 10 Tagen, Tiefe Verbundenheit ab 35 Tagen). Wenn dir das zu schnell ist, lassen sich die Mindesttage leicht anheben.

## 4. Gemessen oder geschätzt?

Gemessen ist nur, dass die Tests lokal grün sind. Auf dem Gerät läuft noch nichts davon. Rechenaufwand und Speicher sind vernachlässigbar (einige Objekte je Turn, keine Schleifen über den Verlauf). Messungen dazu kommen in Phase 6. Am Offline-Betrieb ändert sich nichts, es gibt keine Netzwerkzugriffe.

## 5. Offene Punkte und Risiken

- **Noch nicht in der App aktiv.** Die Regel-Detektoren, die aus deinen Nachrichten Ereignisse erkennen, kommen in Phase 4. Bis dahin gilt das bisherige 12-Stufen-System.
- **Schema:** Mit dem Charaktereditor-Thread ist abgestimmt, dass v7 dort liegt (PR #4). Die Beziehungstabellen bekommen v8 (Phase 3).
- **Stufentexte:** Der Charaktereditor-Thread weist darauf hin, dass die Stufentexte Gefühle festlegen („verlegen“, „aufgeregt“). Bei der Umstellung in Phase 4 beschreiben Phase und Stufe nur noch Nähe und Rahmen, der Ausdruck kommt aus der Persönlichkeit.
- Die Wirkungstabelle und die Schwellen sind Startwerte. Ob sie sich gut anfühlen, zeigt erst die Nutzung.

## 6. Nächster Schritt

Phase 3 (Gedächtnis): Migration v8 mit den Tabellen aus dem Phase-1-Bericht §6, Speicher, Übernahme der alten Werte, Timeline-Ansicht, offene Themen, Korrektur und Löschung, Tests D, L und M gegen echtes SQLite. Start nach deiner Freigabe.
