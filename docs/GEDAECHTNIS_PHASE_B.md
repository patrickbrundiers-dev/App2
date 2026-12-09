# Gedächtnis – Phase B: Umsetzung Stufe 1

Stand: 2026-12-08 (Nacht) · Grundlage: `docs/GEDAECHTNIS_PHASE_A.md` (freigegeben, ADR-026), ADR-028 · Auftrag Patrick 23:03: „Alle Empfehlungen umsetzen und so weit vorbauen, wie es ohne meine Tests geht.“

## 1. Ergebnis in Kürze

- **Verschlüsselte Datenbank:** SQLCipher 4.21.0 (SQLite 3.54.1 mit FTS5), Schlüssel aus 32 Zufallsbytes, verpackt durch den Android-Keystore. Ohne Room (ADR-028).
- **Gedächtnis Stufe 1** als reines JVM-Modul `:core:memory` mit 27 Tests gegen echtes SQLite. Keine Embeddings (E1), echtes Löschen mit inhaltsfreiem Protokoll (E2), getrennte Tabelle für intime Erinnerungen (E3).
- **App umgestellt:** Charaktere, Verläufe und Gedächtnis liegen in der Datenbank. Der alte JSON-Verlauf und das alte Avatarbild werden beim ersten Start übernommen.
- **Mehrere Charaktere** mit eigenem Bild, Profil, Verlauf und Gedächtnis.
- **Neue Oberfläche:** Avatar in der Mitte, Chat darunter, Technik hinter dem Zahnrad.
- **Noch nicht auf dem Gerät geprüft.** Alles, was Gerät oder Modell braucht, steht in §5.

## 2. Was gebaut ist

| Teil | Ort | Stand |
|---|---|---|
| Schema v1 mit Migrationen (`user_version`, nur vorwärts, neuere DB wird abgelehnt) | `core/memory/.../Schema.kt` | getestet (JVM) |
| Erinnerungen: Vorschlag, Dubletten, Korrektur hat Vorrang, Vermutung ersetzt nie eine Aussage | `MemoryRepository.propose/correct` | getestet |
| Harte Regeln doppelt: im Code mit Begründung und als CHECK in der DB (Fiktion nie als reale Angabe, Vermutung nie bestätigt, Charaktere ab 18) | `validate`, `Schema` | getestet |
| Abruf: harte Filter (Charakter, aktiv, nicht umstritten, Scope je Gesprächsart), dann Ranking aus Textscore, Wichtigkeit, Aktualität, Bestätigung | `retrieve` | getestet, p95 < 200 ms bei 20.000 Einträgen (Testrechner) |
| Deutsche Suche: Umlaute über den Tokenizer, ß→ss, leichte Stammbildung, FTS-Syntax aus Nutzertext wird entschärft | `TextNormalizer` | getestet |
| Echtes Löschen: einzeln, „vergiss …“, alles eines Charakters, Charakter samt allem | `delete`, `forgetMatching`, `deleteAll`, `deleteCharacter` | getestet, FTS-Integrität geprüft |
| Intime Erinnerungen: eigene Tabelle und eigener Index, normale Abfragen sehen sie nicht, Widerruf leert in einem Schritt | `memory_items_intimate`, `clearIntimate` | getestet; **Schreiben wird erst mit der Intimmodus-Bedienung angeschlossen** (nur mit `mayPersistIntimateEpisode`) |
| Regelbasierte Erkennung aus Nutzernachrichten: Name, Lieblings…, Wohnort, Beruf, Alter, Haustier, mag/mag nicht, „merk dir“, „vergiss“, Korrekturen | `FactExtractor` | getestet; nicht im Rollenspiel |
| Prompt: Erinnerungen mit Statuslabel BESTÄTIGT, KORRIGIERT, UNBESTÄTIGT, VERMUTUNG, FIKTION | `MemoryPrompt`, `PromptBuilder` | getestet |
| App: Datenbank öffnen, unlesbare DB beiseitelegen statt löschen, Erstbefüllung, Übernahme JSON-Verlauf | `app/.../data/VeraDatabase.kt` | nur Build in CI |
| App: Chat speichert Nachrichten, merkt/vergisst, zeigt „Gemerkt: …“ unter der Nachricht | `ChatViewModel` | nur Build in CI |
| App: Gedächtnis-Ansicht (ansehen, „stimmt nicht“, wichtig, löschen, alles vergessen, „merk dir“ von Hand) | `settings/MemoryScreen.kt` | nur Build in CI |
| App: Charakterprofil und Charakterwahl | `settings/CharacterEditScreen.kt`, `chat/ChatScreen.kt` | nur Build in CI |
| Sicherung enthält den Datenbankschlüssel, beim Einspielen neu verpackt | `BackupManager`, `BackupArchive.extras` | Archiv getestet (JVM), App nur Build |
| Datenbank-Test auf dem Gerät inkl. BM-L und Neustart | Messen → Datenbank-Test | wartet auf Gerätelauf |

## 3. Bewusste Entscheidungen

- **Erkannte Angaben gelten als bestätigt**, weil das Gegenüber sie selbst gesagt hat. Die Gedächtnis-Ansicht zeigt sie trotzdem, und unter der Nachricht steht „Gemerkt: …“. Ein Tipp auf „Stimmt nicht“ nimmt sie sofort aus dem Abruf.
- **Im Rollenspiel wird nichts über das Gegenüber gespeichert.** Gemeinsame Fiktion (SHARED_FICTION) ist im Schema vorbereitet, wird aber noch nicht automatisch erkannt.
- **Wichtige Angaben (Name) kommen immer mit**, auch ohne Suchtreffer. So weiß der Charakter bei „Hi, da bin ich wieder“ den Namen.
- **Chat leeren löscht das Gedächtnis nicht.** Dafür gibt es den eigenen Weg in der Gedächtnis-Ansicht.
- **Kein Sprachmodell für die Erkennung** (Detailplan §5.1): erst wenn das Testset zeigt, dass Regeln nicht reichen.

## 4. Noch nicht umgesetzt (bewusst später)

- Überzeugungen, offene Fäden, Szenen und Branches (Phase A §5) kommen mit Migration v2, wenn Charakterdenken und Rollenspiel-Verzweigungen gebaut werden.
- Zusammenfassungen alter Gespräche (Detailplan §4.4).
- Intimmodus-Bedienung, die intime Erinnerungen schreibt (nur mit Freigabe, AFTER_STOP).

## 5. Was nur Patrick auf dem Gerät prüfen kann

1. **⚙ → Messen → Datenbank-Test** (unter 1 Minute, kein Modell): Keystore, Verschlüsselung, Suchzeit auf dem OPPO, BM-L, Trennung der Charaktere, Gedächtnis über Schließen/Öffnen. JSON hochladen.
2. **Übernahme:** Nach dem Update muss der bisherige Chat mit VERA noch da sein, ebenso das Avatarbild. Wichtig: Die neue APK hat eine andere Signatur; vorher in der alten App eine Sicherung erstellen, deinstallieren, neu installieren, Sicherung einspielen.
3. **Gedächtnis im Gespräch:** „Ich heiße …“, „Mein Lieblingsessen ist …“ schreiben → unter der Nachricht muss „Gemerkt: …“ stehen. App beenden, neu starten, fragen „Wie heiße ich?“ und „Was esse ich am liebsten?“.
4. **Zweiter Charakter:** anlegen, Bild wählen, dieselbe Frage stellen → darf nichts vom ersten wissen.
5. **Sicherung mit Passwort** erstellen und auf demselben Gerät einspielen → Chats und Gedächtnis müssen danach lesbar sein.

## Gerätelauf 2026-12-09 (OPPO PMA110, SM8850, Android 17, Build 71)
- 30 von 31 Schritten bestanden. SQLCipher 4.21.0 mit FTS5, StrongBox-Schlüssel, WAL, secure_delete, kein Klartext auf der Platte, falscher Schlüssel abgelehnt.
- Suche: 2.000 Einträge Median 0,15 ms (p95 0,29 ms); 20.000 Einträge Median 3,8 ms (p95 16,6 ms). Ziel < 200 ms weit unterschritten.
- Öffnen mit Rohschlüssel 8,6 ms (mit Passwort-Ableitung wären es 571 ms).
- Schema v4 migriert, BM-L (intime Erinnerungen getrennt, Widerruf löscht alles), Charaktere getrennt: bestanden.
- **Nicht bestanden: `restart_persist`.** Die Daten überleben den Neustart (Name gefunden), aber „Wo wohne ich?“ fand „wohnt in Köln“ nicht: „wohne“ (5 Zeichen) wurde nicht auf „wohn“ gekürzt. Behoben in `TextNormalizer.stem` (ab 5 Zeichen), Test `residenceQuestionFindsResidence`.
