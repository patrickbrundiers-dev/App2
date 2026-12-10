# VERA – Repository-Audit Dezember 2026 (WP0)

Stand: 2026-12-10, 18:15 Uhr (Berlin) · Auftrag: `VERA_Weiterentwicklungsplan_2.0`, Abschnitt 9
Geprüfter Stand: `main` @ **`d43b153b7abeca41d355fe644a54f4d75785722c`** (2026-12-10 18:01, Merge PR #39)
Teildokumente: [Architektur](VERA_ARCHITECTURE_MAP.md) · [Tests](VERA_TEST_STATUS.md) · [Befunde/Schulden](VERA_TECH_DEBT.md)

In diesem Paket wurde **kein App-Code geändert**. Geändert wurden nur Dokumente (`docs/audit/*`, `TEST_REPORT.md`, Status in `README.md`).

## 1. Kurzfassung

- Der Plan geht von einem früheren Stand aus. Fast alles, was er als Ausgangspunkt nennt, ist vorhanden **und** in die App eingebunden: Erwachsenenbereich mit Zustimmung/Stopp/Alter, Beziehungssystem 2.0, Szenario 1.0, Rollensystem, Charaktereditor mit Versionen und Import/Export, verschlüsselte Datenbank (SQLCipher, Schema v12) mit getrenntem Intimgedächtnis, zwei Laufzeiten (LiteRT-LM, llama.cpp), Stimme.
- **517 Unit-Tests, alle grün** (lokal ausgeführt). CI auf `main` grün, letzter Release `build-320`.
- Die größte Schwäche ist nicht fehlende Funktion, sondern **fehlende Absicherung des Zusammenspiels**: Die ganze Gesprächssteuerung steckt in einer 1.825-Zeilen-Klasse ohne Tests (T01), mit sieben eigenen Nebenwegen zum Modell (T02).
- **Ein P1 aus dem Code:** In einer 18+-Szene prüfen Altersfilter und „ausgeschlossene Themen“ die Antwort erst, wenn sie fertig ist; bis dahin ist sie kurz sichtbar (T15, Aufwand S).
- **Ein P0-Verdacht:** Der CI-Scan meldet eine Netzwerk-Bibliothek im APK (A01). Durch die fehlende Internet-Berechtigung abgesichert, Quelle aber unbekannt.
- Gerätenachweise für Flugmodus, Akku, getrenntes Intimgedächtnis und Datenbank nach Fix ADR-036 fehlen weiterhin (A02).
- README und TEST_REPORT waren veraltet („kein Code“, „keine Tests“) und sind jetzt korrigiert. Sechs weitere Konzeptdokumente tragen noch „Phase 1, nicht implementiert“ im Kopf (T14).

## 2. PR-, Branch- und CI-Abgleich (Schritte 1–4)

| Prüfpunkt | Ergebnis |
|---|---|
| `main`-HEAD | `d43b153` (PR #39 „Erwachsenenmodus 2.0: emotionale Nähe“ während des Audits gemergt; Audit auf diesen Stand nachgezogen) |
| Offene PRs | **keine** (außer dem PR dieses Audits) |
| Branches | 22 auf GitHub; außer `main` sind **alle 21 `claude/*`-Branches vollständig in `main` enthalten** (0 Commits voraus) → aufräumbar (T13) |
| Geschlossene, nicht gemergte PRs | keine gefunden |
| GitHub Actions | letzte 100 Läufe: 1 Fehlschlag (build-220, NDK-Download korrupt, Re-run grün); auf `main` sonst „success“ oder „cancelled“ |
| Letzter fertiger main-Build | #320 (`82fc050`), alle Schritte grün; #323 (`d43b153`) lief beim Audit |
| Warnungen | „Netzwerk-Bibliothek im DEX gefunden“ (A01); Node-20-Abkündigung (T13) |

## 3. Ergebnisse der Schritte 5–13

| Schritt | Ergebnis | Details |
|---|---|---|
| 5 Projektbaum/Module | 15 Gradle-Module, ~26.600 Zeilen Kotlin (App ~11.500) | Architektur §1 |
| 6/7 Tests | 517 ausgeführt, 0 Fehler, 0 übersprungen; `:app` und beide Laufzeiten haben keine Tests; Android-Teil nur in CI baubar | Teststatus |
| 8 Datenfluss Chat → Antwort | vollständig nachgezeichnet; Stopp/Pause/Alter vor dem Modell belegt | Architektur §2 |
| 9 Gedächtnis/Prompt/Persistenz | FTS5-Abruf je Figur, Herkunftsfelder mit DB-Regeln, Löschung inkl. Suchindex per Trigger; kein semantischer Abruf | Architektur §3, T10 |
| 10 Doppelte Zustände | Stimmung doppelt (T03), Beziehung alt + neu (T04), drei Szenenbegriffe (T05) | Architektur §4 |
| 11 Datenschutz/Offline | Keine Internet-Berechtigung, im Build erzwungen; `allowBackup=false`; keine Logs im App-Code; offen: A01, T12 | Architektur §5 |
| 12 README/TEST_REPORT/PHASE1 | README und TEST_REPORT widersprachen dem Code → korrigiert; `PHASE1_REPORT.md` ist historisch und bleibt so | T14 |
| 13 Roadmaps/Aufträge | 23 Aufträge in `docs/briefs/`; laut Abschlussberichten (`docs/`, `docs/reports/`) umgesetzt, nicht jeder Punkt einzeln gegen Code geprüft. Navigation 3.0 wurde nach Startabsturz zurückgenommen und ist offen | §4 |

## 4. Abgleich: Plan-Pakete gegen vorhandenen Stand

| Paket | Schon vorhanden (Beleg) | Lücke laut Code |
|---|---|---|
| WP1 Gedächtnis | ADR-026/028/036, Schema v12, `MemoryRepository` mit Herkunft/Korrektur/Status, Intimgedächtnis getrennt, Gedächtnis-Ansicht mit Löschen, Backup (.vera) | Messung FTS vs. semantisch (T10), Verzweigung (T11), Sicherung ohne Passwort (T12), Gerätenachweis (A02), Langzeit-Abruftests 30/100/300 Züge |
| WP2 Charakter | Charaktereditor 2.0, Zentrale 3.0, System 4.0/5.0, `character_versions`, Import/Export mit Schutz, 7 mitgelieferte Figuren | automatisierter 100-Züge-Identitätstest mit echtem Modell |
| WP3 Beziehung/Szene | Beziehungssystem 2.0 (Phasen 1–6), Szenario 1.0 (Pakete 1–6), Rollensystem 3.1 | Stimmung doppelt (T03), Altlogik (T04), 100-Züge-Dialogtests |
| WP4 Modell/Laufzeit | Benchmark 2026-12-08, Messen-Tab mit JSON, llama.cpp eingebaut | Neumessung mit heutigem Prompt, llama.cpp nie gemessen, Akku, Flugmodus |
| WP5 Oberfläche | Navigation 2.0, Charakter- und Chatübersicht, Chatkopf, Profilseite | Navigation 3.0 zurückgenommen; keine UI-Tests |
| WP6 Audio | Supertonic-TTS, Whisper-STT, Stimme je Figur | Gerätetest der Stimme nicht dokumentiert |
| WP7 Release | Signatur, automatische Releases, Manifest-Prüfung | Release-Checkliste, Rückfallplan (Downgrade ist nicht möglich), Restore-Test |

## 5. Vorschlag: Reihenfolge WP1 bis WP7

Leitgedanke: Der Plan will „erst Zuverlässigkeit“. Der Code zeigt, dass die Funktionen da sind, aber ihr Zusammenspiel ungesichert ist. Deshalb kommt vor WP1 ein kurzes Stabilisierungspaket.

| Schritt | Inhalt | Warum jetzt | Aufwand |
|---|---|---|---|
| **1. WP0-Nacharbeit** | T15 (Filter während des Streams), A01 (Netzwerk-Bibliothek klären), T14 (Kopfzeilen alter Dokumente), T13 (CI-Actions) | P1 und P0-Verdacht zuerst (Plan §10) | S |
| **2. Gerätelauf „Abnahme 1“** (Patrick) | Datenbank-Test, BM-L, Test H im Flugmodus, 10 min Akku ohne Ladegerät | schließt die ältesten offenen Nachweise; läuft parallel zu Schritt 3 | ~30 min am Gerät |
| **3. WP1a Gesprächssteuerung absichern** | T01 + T02: `send()` ohne Verhaltensänderung in testbare `TurnPipeline` verschieben, gemeinsame Pflichtblöcke für alle Modellwege | ohne das ist jede WP1-/WP3-Änderung riskant | L |
| **4. WP1 Gedächtnis 2.0** | zuerst messen (T10: Testkorpus 30/100/300 Züge), dann gezielt verbessern; T12 Sicherung; Löschpfade inkl. Tagebuch prüfen; T11 nur wenn gewünscht | Kernversprechen „erinnert zuverlässig“ | L |
| **5. WP3 Beziehung/Szene** | T03, T04, T05; 100-Züge-Dialogtests je Figur im Messen-Tab | baut auf 3 auf | M |
| **6. WP4 Benchmark** | Gemma neu mit aktuellem Prompt, llama.cpp-Vergleich 8–9B, 3 Läufe je Konfiguration | braucht stabile Prompts aus 3–5 | M (+ Gerätezeit) |
| **7. WP2 Charakter-Rest** | automatischer Identitätstest 100 Züge, Abgrenzung der Figuren | Editor ist weitgehend fertig | S–M |
| **8. WP7 Release** | Release-Checkliste, Vorwärts-Reparatur statt Rollback, Restore-Test | vor jeder „1.0“ | M |
| **9. WP5 Oberfläche** | Navigation 3.0 neu (mit Absturz-Lehre), Einstellungen bündeln | Komfort | M–L |
| **10. WP6 Audio** | Gerätetest Stimme, Push-to-talk | zuletzt laut Plan | M |

WP2 rückt nach hinten, weil der größte Teil schon gebaut ist (Charakter-System 4.0/5.0). WP7 rückt vor WP5, weil Downgrades auf dem Gerät nicht gehen und ein Release-Ablauf mit Rückfallplan früh hilft.

## 6. Offene Entscheidungen für Patrick

- **E1** Gesprächsverzweigung (ein Gespräch an einer Stelle abzweigen, Original bleibt): gewünscht oder streichen? (T11)
- **E2** Sicherung immer mit Passwort? Heute nur Pflicht, wenn 18+-Daten existieren. (T12)
- **E3** Freigabe für Schritt 1 (WP0-Nacharbeit) und Schritt 3 (Gesprächssteuerung absichern).
- **E4** Alte `claude/*`-Branches (21, alle gemergt) löschen?

## 7. Grenzen dieses Audits

- Android-Teil (App, Lint, APK) nicht lokal gebaut; Ergebnis aus GitHub Actions übernommen.
- CI-Logs und -Artefakte sind aus der Cloud-Umgebung nicht abrufbar; daher ist A01 nicht aufgelöst.
- Nichts auf dem Gerät gemessen. Alle Gerätewerte stammen aus eingecheckten Berichten und sind als historisch gekennzeichnet.
- „Ungenutzt“ (T06) wurde per Textsuche nach Klassennamen ermittelt; Reflexion wird im Projekt nicht verwendet.
