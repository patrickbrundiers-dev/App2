# Erwachsenenbereich 2.0 – Abschlussbericht (Phase E, Zwischenstand 2026-12-09)

Grundlage: docs/briefs/VERA_Adult_Interaction_System_2_0_Entwicklungsauftrag.md, Berichte Phase A und B, ADR-040.
Gerätewerte (Phase D) fehlen noch. Sie werden nach Patricks Test auf dem OPPO nachgetragen; hier steht nichts Geschätztes.

## 1. Umgesetzte Funktionen

| Auftrag | Umsetzung | Stand |
|---|---|---|
| Eigener Erwachsenenbereich je Figur (§4) | Profilseite „Geschützt (18+)“: an/aus, höchste Stufe, Initiative, Ausdruck, Erzählweise, Merken, Dazulernen, Vorlieben und Grenzen, gemerkte und beendete Szenen, alles löschen, Vorschau „So wirkt es“ | gebaut, Gerät offen |
| Globale Sperre (§4.2) | Nähe-Einstellungen bleiben Obergrenze; Fingerabdruck nach jedem Start | gebaut |
| Intensitätsstufen (§6.1) | NORMAL, ROMANTIC, SENSUAL, EROTIC_ADULT (neu), ADULT_INTIMATE_TEXT, PAUSED, STOPPED | gebaut |
| Dynamische Entwicklung (§6.2) | Szenenrahmen: Start per Tipp mit Obergrenze, Modell steigt per Markierung höchstens eine Stufe je Antwort | gebaut |
| Persönlichkeit (§5) | AdultExpressionCompiler leitet Ausdruck aus den Eigenschaften des Charaktereditors ab, eigene Auswahl hat Vorrang | gebaut |
| Vorlieben und Grenzen (§8) | BoundaryChecker: Nie, Umlenken, Nur nach Rückfrage (Chip), global Ausgeschlossenes | gebaut |
| Eigeninitiative (§7) | InitiativeBudget: frühestens nach 4 Nachrichten, Häufigkeit je Figur, nach Nein oder Stopp nicht wieder; nur Vorschlag, Start bleibt beim Nutzer | gebaut |
| Szenenkontinuität (§9.2) | Szenenstand alle 10 Nachrichten (ab 16), gemerkte Szenen fließen in passende neue Szenen ein | gebaut |
| Speicherfreigabe (§9.3) | Frage am Szenenende: merken (kurz, ohne Details) und/oder aus Verlauf löschen; nach Stopp keine Frage | gebaut |
| Präferenzlernen (§8.3) | nur bei Wertung in der Nutzernachricht, Vorschlag „Passt / Nein“, automatisch nur freigegebene Arten nach 2 Szenen; Grenzen nie | gebaut |
| Trennung intim/allgemein (§9.1) | eigene Tabellen, HistoryFilter, kein Faktenlernen in Szenen | gebaut |
| Altersschutz (§3.2) | AgeGuard für Nutzer- und Modelltext, Alter aller Beteiligten ≥ 18 Pflicht | gebaut |
| Sicherung (E6) | Passwortpflicht bei 18+-Daten | gebaut |

## 2. Neue und geänderte Dateien (Kern)

- `relationship/consent/…`: ConsentMachine (Stufen, Szenenrahmen), SceneEnvelope, AdultCharacterSettings, AdultPolicy, AgeGuard, BoundaryChecker, PreferenceLearner, AdultExpressionCompiler, AdultContextBuilder + HistoryFilter, ModelMarkers, InitiativeBudget, TextMatch, ModeInstructions.
- `core/memory/…`: Schema (v9), AdultStore, AdultSession, ChatRepository (adult_scene_id).
- `ai/prompt/…`: PromptBuilder (`protectedLines`).
- `app/…`: ChatViewModel, ChatScreen (Nähe-Leiste, Start- und Ende-Dialog), AdultSettingsPage, CharacterEditScreen (Bereich freigeschaltet), IntimacySettingsScreen (Texte), BackupManager/PrivacyScreen (Passwortpflicht), VeraDatabase (Kopie vor Migration), AppContainer (adultRevision).
- Doku: TECHNICAL_DECISIONS.md (ADR-040), DATABASE_SCHEMA.md, PRIVACY_AND_SECURITY.md, CHANGELOG.md.

## 3. Datenbank

Schema v9 (Details in DATABASE_SCHEMA.md): `character_adult_settings`, `character_adult_items`, `adult_scenes`, `messages.adult_scene_id`, `memory_items_intimate.scene_id`. Abweichung vom Auftrag §10: Vorlieben und Grenzen liegen in einer Tabelle (`character_adult_items`, Spalte `kind`), Szenenerinnerungen im bestehenden `memory_items_intimate`, und `adult_consent_state` gibt es bewusst nicht (E7: Zustimmung wird nie gespeichert). Rollback: Kopie der Datenbank vor der Migration.

## 4. Tests

Automatisch (JVM, laufen in CI): AdultSystemTest 30, AdultSessionTest 9, AdultStoreTest 9, dazu ConsentMachine-, PromptBuilder- und Migrationstests. Abgedeckt: Standard aus, unklares Alter blockiert, Stopp hat Vorrang, keine Wiederaufnahme nach Neustart, Grenzen nie gelernt, Widerruf, Löschen inklusive Suchindex, Budget des Blocks. UI-Tests auf dem Gerät fehlen (kein Emulator in CI).

## 5. Bekannte Einschränkungen

- Ob das Modell die Markierungen `[[stufe:…]]` und `[[vorliebe:…]]` zuverlässig setzt, zeigt erst der Gerätetest. Fehlt die Markierung, bleibt die Stufe einfach stehen (sicher).
- Stopp während der Generierung bricht die Antwort ab; die Szene endet sofort. Das Modell kann eine angefangene Zeile noch zu Ende streamen, bis der Abbruch greift.
- Erkennen von Themen arbeitet mit Wörtern und Wortstämmen, nicht mit Bedeutung. Umschreibungen werden nicht erkannt.
- Szenenstand und „Szene merken“ brauchen ein geladenes Modell.

## 6. Offen (Phase D, Gerät)

Offline/Flugmodus, Antwortzeit mit und ohne geschützten Block, RAM, Temperatur in langen Szenen, Neustart und Prozessabbruch mitten in einer Szene, Speicher- und Löschverhalten. Testliste: /mnt/project-files/vera-berichte/2026-12-09-erwachsenenbereich-testliste.md.
