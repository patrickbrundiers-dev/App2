# VERA – Architekturübersicht (Ist-Stand)

Stand: 2026-12-10 · geprüft auf `main` @ `d43b153` (Merge PR #39) · WP0 aus `VERA_Weiterentwicklungsplan_2.0`
Methode: Code gelesen, Aufrufe per `grep` verfolgt, JVM-Tests lokal ausgeführt. Nichts auf dem Gerät gemessen.

## 1. Module und Abhängigkeiten

Größen = Zeilen Kotlin in `src/main` bzw. Anzahl Tests (lokal ausgeführt, siehe `VERA_TEST_STATUS.md`).

| Modul | Zeilen | Tests | Hängt ab von | Inhalt |
|---|---:|---:|---|---|
| `:app` (Android) | ~11.500 | **0** | alle außer `:character:profile` direkt | Compose-UI, `ChatViewModel`, `AppContainer`, `VeraDatabase` (SQLCipher), Stimme, Backup, Benachrichtigungen |
| `:core:model` | 157 | 7 | – | IDs, Grundtypen |
| `:core:storage` | 289 | 7 | core:model | `BackupArchive` (.vera, optional AES) |
| `:core:memory` | ~3.700 | 129 | core:model, character:profile, relationship:state | `Schema` (v12), `MemoryRepository`, `ChatRepository`, `RelationshipEngine`/`RelationshipStore`, `AdultStore`, `AdultSession`, `ScenarioStore`, `RoleStore`, `KnowledgeStore`, Tagebuch, Stimmung |
| `:ai:engine-api` | 289 | 9 | core:model | `LlmEngine`, `GenerationRequest`, `ThinkingFilter` |
| `:ai:engine-fake` | 75 | 3 | engine-api | Test-Engine |
| `:ai:engine-litertlm` (Android) | 329 | **0** | engine-api, LiteRT-LM 0.20.0 | Hauptlaufzeit (Gemma 4 E4B, GPU) |
| `:ai:engine-llamacpp` (Android/JNI) | 244 | **0** | engine-api | Zweitlaufzeit (GGUF, CPU) |
| `:ai:prompt` | 285 | 22 | engine-api, character:profile | `PromptBuilder`, `ContextBudget` |
| `:ai:response-parser` | 539 | 38 | core:model | `ThoughtGuard`, `ModelMarkers`; `StreamingResponseParser` (ungenutzt, siehe Schulden T06) |
| `:ai:voice` | 299 | 12 | response-parser | Supertonic/Piper-Paketlogik |
| `:relationship:consent` | ~2.100 | 86 | – | `ConsentMachine`, `AdultPolicy`, `AgeGuard`, `BoundaryChecker`, `SceneEnvelope`, `InitiativeBudget`, `PreferenceLearner`, Rollen (`RoleCatalog/Classifier/Gate/Prompt`) |
| `:relationship:state` | ~2.000 | 104 | relationship:consent | Beziehungs-Domain (`de.vera.relationship.domain`), alte Stufen (`…state.Relationship`, `MoodRules`), Szenarien (`de.vera.scenario`) |
| `:character:profile` | ~2.700 | 70 | – | `ProfileCompiler`, `Catalog`, `Presets`, `BuiltInFigures`, `ProfileCodec` (Import/Export) |
| `:bench` | ~2.200 | 30 | engine-api/fake, prompt, parser, profile, consent, state | Messen-Tab: Testfälle, Konsistenz-Läufe, JSON-Report |

Auffällig: Die Beziehungs-*Engine* liegt in `:core:memory`, die Beziehungs-*Domain* in `:relationship:state`, Szenarien ebenfalls in `:relationship:state` (Paket `de.vera.scenario`). Siehe Schulden T09.

## 2. Datenfluss: Nachricht → Antwort

Alles läuft in `app/.../chat/ChatViewModel.kt`, Funktion `send()` (Zeile 924 bis ca. 1300). Reihenfolge laut Code:

1. **Vor dem Modell (App-Logik, deterministisch)**
   - Ja-Erkennung / Wunsch nach Nähe (`ConsentPhrases.isClearYes`, `wantsToStart`) → `startNearness()` mit allen Prüfungen.
   - `consent.onUserText()` (Z. 947) nur wenn Szene läuft oder Modus gesteigert: Stopp/Pause/Nein werden **vor** dem Modellaufruf verarbeitet.
   - Ausgeschlossene Themen (`blockedTopicsIn`) und `AdultSession.beforeModel` (Alters-/Familienrollen-Stopp, `Blocked`) – Nachricht wird ggf. nicht gesendet.
2. **Verlauf filtern**: `HistoryFilter.apply` – intime Nachrichten nur innerhalb ihrer Szene (ADR-040).
3. **Datenbank-Block** (`database.use { h -> … }`, ab Z. ~1038):
   - Nutzernachricht speichern (`h.chat.appendMessage`, Z. 1040).
   - Fakten erkennen: `FactExtractor.extract` (Regeln, kein Modell; Z. 1048) → `h.memory.propose` / `forgetMatching`. Nicht im Rollenspiel, nicht in gesteigerter Szene, nur wenn Schalter „merken“ an.
   - Beziehung: `h.relationship.engine.onUserMessage` → Ereignisse, Phasen, Konflikte, Prompt-Zeilen.
   - Eigeninitiative: `planInitiative` (`BalancedInitiative`), `NearnessPolicy.maxOffer`.
   - Erwachsenenbereich: `adult.plan(...)` (Policy-Kette, geschützter Block, Szenen-Erinnerungen aus `memory_items_intimate`). Fällt eine Bedingung weg → Szene sofort beendet.
   - Stimmung: `h.mood.update` + `MoodRules.promptLines` (Z. 1134).
   - Profil: `ProfileCompiler.compile` (stabil je Zug, für Präfix-Cache).
   - Tagebuch: `h.diary.relevant`.
   - Gedächtnisabruf: `h.memory.retrieve` (Z. 1140; FTS5 + Wichtigkeit + Aktualität + Bestätigung, gefiltert nach `character_id`, Status, Scope).
   - Rollen (`h.roles.promptLines`), Wissen anderer Figuren (`KnowledgeStore`), Tagesablauf, laufendes Treffen (`ScenarioPrompt`).
4. **Prompt bauen**: `PromptBuilder(budget = ContextBudget(contextWindow))` (Z. 1164) mit ca. 15 Eingabeblöcken; Kürzung alter Nachrichten über `windowStart`.
5. **Streamen**: `engine.generate(...)` (Z. 1196). Während des Streams nur `adult.displayText` als Filter.
6. **Nach dem Modell**: `adult.afterModel` (Alters-Stopp, Szenenvorschlag, Lernen), `HumanStyle.polish`, `ThoughtGuard.clean`, Ausblenden bei ausgeschlossenem Thema (Z. 1234).
7. **Speichern** im `finally`: Antwort in `messages` (Z. 1271), Szene/Treffen aktualisieren, ggf. vorlesen, Treffen-Snapshot alle 8 Nachrichten.

Neben `send()` gibt es **sieben weitere Modellaufrufe** im selben ViewModel, jeweils mit eigenem `PromptBuilder`-Aufruf: `summarizeScene` (Z. 568), `prepareProactive` (742), `writeDiary` (813), `updateSceneState` (862), `generateMeetupOpening` (1352), `backgroundAnswer` (1590), `generateOpening` (1711). Siehe Schulden T02.

## 3. Gedächtnis und Persistenz

- Datenbank: eine SQLCipher-Datei, Schlüssel im Android-Keystore (`DbKeyManager`), `secure_delete = ON`, WAL. Zugriff über `VeraDatabase.use {}` (Mutex beim Öffnen).
- Schema: `core/memory/.../Schema.kt`, Version **12**, Migrationen nur anhängend, neuere DB wird abgelehnt.
- Gedächtnis „Stufe 1“ (ADR-026): `memory_items` + FTS5, getrennte Tabelle `memory_items_intimate` + eigener FTS5-Index. CHECK-Regeln: echte Nutzerfakten nur aus Nutzeraussage/-korrektur; Story-Ereignisse nur als Fiktion; Modell-Ableitung darf nicht „bestätigt“ sein, außer vom Nutzer.
- Herkunft je Erinnerung: `source_type`, `origin`, `confidence`, `confirmation_status`, `status` (ACTIVE/SUPERSEDED/ARCHIVED), Korrekturen in `memory_corrections`, Löschprotokoll `deletion_log` (nur Anzahl).
- Löschen: `MemoryRepository.delete/deleteAll` entfernt Relationen und Eintrag, FTS über Trigger. Tagebuch getrennt löschbar.
- Kein semantischer Abruf (keine Embeddings).
- Weitere Speicher mit Inhalt: `diary_entries`, `character_mood`, Beziehungstabellen (v8), `adult_scenes`, `character_adult_*`, `scenarios`, `relationship_edges` (Rollennetz), `style_feedback`.
- Backup: `BackupManager` → `.vera`-Archiv mit DB-Datei **und DB-Schlüssel**; Passwort Pflicht nur, wenn 18+-Daten existieren.

## 4. Wer verwaltet welchen Zustand?

| Zustand | Maßgebliche Quelle | Weitere Stellen | Bewertung |
|---|---|---|---|
| Zustimmung / Intimmodus | `ConsentMachine` (im ViewModel gehalten) | `AdultSession`, `SceneEnvelope`, `adult_scenes` (DB) | eine Quelle, Persistenz der Szene in DB; Wiederaufnahme nach Neustart nur per Tipp |
| Beziehung | `RelationshipEngine` + Tabellen v8 | `relationship_state` als Anzeige-Projektion (`LegacyBridge`), alte Stufenlogik `relationship.state.Relationship` | **doppelt** (T04) |
| Stimmung | `character_mood` (`MoodRules`, Tagesstimmung) | `emotional_states` (`EmotionRules`, Beziehungs-Domain) – beide landen im Prompt | **doppelt** (T03) |
| Szene / Treffen | `scenarios` + `ScenarioTransitions` | `adult_scenes` für 18+-Szenen, `conversations.scene` für Rollenspiel-Szene | drei Szenenbegriffe, fachlich getrennt, aber nicht dokumentiert (T05) |
| Charakterprofil | `characters` + `character_traits/rules/versions` + `CharacterSettings` | `Presets`, `BuiltInFigures` | Versionen vorhanden |
| Rollen | `relationship_edges` + `RoleGate` | `custom_relationship_roles` | eine Quelle |

## 5. Offline und Datenschutz (gegen Code geprüft)

- Manifest: keine `INTERNET`-Berechtigung; `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE` u. a. per `tools:node="remove"` entfernt. Der Build-Task `verify{Debug,Release}Manifest` (`app/build.gradle.kts` Z. 118 ff.) bricht ab, wenn `INTERNET` auftaucht. **Belegt.**
- `allowBackup="false"`, eigene `dataExtractionRules`. Keine `Log.*`-Aufrufe im App-Code gefunden.
- `FLAG_SECURE` / kein Vorschaubild (`PrivacyGuard`).
- **Offen:** Der CI-Schritt „APK auf Netzwerk-Bibliotheken prüfen“ meldet im letzten main-Build die Warnung „Netzwerk-Bibliothek im DEX gefunden“. Welche Bibliothek, ist nicht ausgewertet (Artefakte sind aus dieser Umgebung nicht abrufbar). Ohne `INTERNET`-Berechtigung kann Android keine Verbindung öffnen, trotzdem muss die Quelle geklärt werden (Befund A01).
- Flugmodus-Lauf auf dem Gerät: **nicht gemessen**.
