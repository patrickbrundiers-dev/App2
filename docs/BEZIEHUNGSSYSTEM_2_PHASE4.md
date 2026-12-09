# Beziehungssystem 2.0 – Bericht Phase 4 (Gesprächssteuerung)

Stand: 2026-12-09. Freigabe: Patrick 17:00 („alle Empfehlungen umsetzen“). Entscheidung: ADR-042.

## 1. Was wurde geändert?

| Datei | Änderung |
|---|---|
| `relationship/state/.../domain/RuleDetector.kt` | neu: Ereigniserkennung aus deiner Nachricht, mit wörtlichem Zitat |
| `relationship/state/.../domain/RelationshipContext.kt` | neu: Beziehungskontext für das Modell (höchstens 250 Token, nur Worte) und Brücke zur bisherigen Anzeige |
| `core/memory/.../RelationshipEngine.kt` | neu: Ablauf einer Nachricht von der Erkennung bis zum Speichern, Startstufe, Vorschläge annehmen und ablehnen |
| `core/memory/.../RelationshipStore.kt` | `initialize` für die Startstufe |
| `app/.../ChatViewModel.kt`, `CharacterEditScreen.kt` | App nutzt das neue System. 👍 wirkt nur noch auf die Stimmung. |

## 2. Was ändert sich für dich?

- Die Beziehung wächst langsamer und nachvollziehbar, nur durch erkannte Ereignisse. Smalltalk wie „gut und dir?“ ändert nichts.
- Nach einer Kränkung bleibt VERA eine Weile vorsichtiger. Eine Entschuldigung hilft, aber erst eine gemeinsame Lösung schließt den Streit.
- VERA erinnert sich an echte gemeinsame Erlebnisse und an Versprechen und greift sie höchstens einmal beiläufig auf.
- Die Anzeige (Stufe, Balken) bleibt vorerst wie gehabt. Sie wird bis zur neuen Übersicht in Phase 5 aus dem neuen System abgeleitet. Die Zahlen dort passen nicht mehr genau zu den alten Schwellen.

## 3. Tests (tatsächlich ausgeführt)

Lokal: `:relationship:state` 48 Tests, `:core:memory` 57 Tests, alle grün. `:ai:prompt` und `:bench` bleiben grün. Die App selbst baut nur in GitHub Actions (CI).

| Test | Prüfung |
|---|---|
| Erkennung | klare Fälle werden erkannt, Smalltalk und Komplimente lösen nichts aus, jeder Vorschlag ist mit einem Zitat belegt |
| C mehrere Gefühle | Kontext nennt Kränkung und Erleichterung zugleich als „gemischt“ |
| E im Chat | Streit → „Sorry“ → zweites „Sorry“ (wirkt nicht) → Erklärung → Verständnis → Lösung, alles aus echtem Text |
| H Abwesenheit | 5 Wochen Pause, keine Wertänderung, Begrüßungshinweis ohne Vorwurf |
| I | Kontext enthält keine Zahlen und kein Druck- oder Schuldmuster |
| J und W4 | Romantik nur als Vorschlag; erst dein „Ja“ ändert die Beziehungsart; ohne Romantik in den Einstellungen bleibt es Freundschaft |
| Intime Szene | es wird nichts mit Inhalt gespeichert |
| Budget | auch mit vielen Erinnerungen höchstens 250 Token |

## 4. Gemessen oder geschätzt?

Auf dem Gerät ist noch nichts gemessen. Geschätzt kostet die Erkennung unter 1 ms und das Speichern ein paar Millisekunden, weil der Kontext nur wenige kleine Abfragen braucht. Der Prompt wird etwa 100 bis 250 Token länger als mit den alten Stufentexten, die aber dafür wegfallen. Alles läuft offline.

## 5. Offen

- **G Eigeninitiative:** Bisher gibt es nur die Regel „höchstens einmal beiläufig“. Eine eigene Planung, wann die Figur ein offenes Thema von sich aus aufgreift, fehlt noch und kommt mit Phase 5 und 6.
- **Modellvorschläge (Stufe B):** nicht gebaut und bewusst aus, bis sie auf dem Gerät gemessen sind.
- **Test B (Persönlichkeit stabil) und die Wirkung im echten Gespräch** lassen sich nur auf dem Gerät prüfen (Phase 6).
- **Die Nähe-Grenze** kommt vorerst weiter aus der abgeleiteten Stufe. Der Erwachsenenbereich ersetzt sie (ADR-040, C4).

## 6. Nächster Schritt

Phase 5: neue Übersicht. Phase in Worten, Werte nur auf Wunsch (W1), Timeline mit Korrigieren und Löschen, offene Versprechen, Vorschläge bestätigen.
