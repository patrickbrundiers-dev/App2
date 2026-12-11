# VERA Szenario- und Interaktionssystem 1.0: Audit (Paket 0)

Stand: 2026-12-09, geprüft auf `main` 89ca853 (Merge PR #25). Nur gelesen, getestet und dokumentiert. Keine Codeänderung.
Auftrag: `VERA_Szenario_und_Interaktionssystem_1.0_Entwicklungsauftrag_Claude.md` (Upload Patrick, §3 und §15).
Konzept dazu: `docs/briefs/VERA_SCENARIO_SYSTEM_1_KONZEPT.md`.

## 1. Repository-Stand (§15.1, §15.2)

| Punkt | Befund |
|---|---|
| Branch / Commit | `main` = 89ca853 („Merge pull request #25“). Arbeitsbranch dieses Auftrags: `claude/project-thread-b1andz`, nur Doku. |
| Schema | `Schema.VERSION = 11` (v11 = Erwachsenenbereich 3.0, `character_adult_prefs`). v12 ist frei; mit dem Thread „Figuren-Konsistenz“ abgestimmt (PR #26 hat keine Migration, v12 gehört diesem Auftrag). |
| Build | Letztes Release `build-255` (2026-12-09 20:45 UTC, Commit 89ca853). |
| Arbeitsbaum | sauber, keine fremden offenen Änderungen berührt. |
| PR #25 (Galerie/Garderobe, Charakter-System 4.0) | gemergt 2026-12-09 20:45 UTC → build-255. |
| Charakter-System 5.0 Paket 2a / Benchmark 10/25/50 | **umgesetzt, aber noch nicht gemergt**: Draft/offen als PR #26 (Branch `claude/project-thread-wpuftj`, Commit 532da78). Enthält `bench/Consistency.kt`, `ConsistencyScripts.kt` (S10/S25/S50 v1, Testfiguren Livia und Mara), JVM-Tests `CompilerDeterminismTest`, `FigureDistinctnessTest`, `LockGuaranteesTest`, Fix `ProfileCompiler.romance()` hält `friendshipOnly`. Keine Migration. |
| JVM-Tests | 383 `@Test` in `main` (Zählung über alle Testdateien). Lokaler Lauf siehe §9. |

## 2. Relevante Komponenten (verifiziert, §15.3)

| Baustein (laut 5.0-Audit) | Im Code | Befund |
|---|---|---|
| `ChatViewModel` | `app/.../chat/ChatViewModel.kt` (1251 Zeilen) | Ein Gespräch je Figur aktiv (`chat.currentConversation`). Steuert Senden, Gedächtnis, Beziehung, Tagebuch, Szenenstand, Nähe/18+, Chat-Einstieg, Benachrichtigungstext. |
| `PromptBuilder.kt` | `ai/prompt/.../PromptBuilder.kt` | Feste Reihenfolge: Identität → Charakterblock → Stilregeln → Gesprächsart → `modeInstructions` → `protectedLines`. Zugbezogenes (`knownFacts`, `turnLines`) getrennt im `turnContext`, damit der Systemprompt stabil bleibt (Präfix-Cache). |
| `ContextBudget` 4096/8192, Reserve 800 | `ContextBudget(contextWindow = 4096, answerReserve = 800, trimTargetRatio = 0.6)` | **Bestätigt.** Fenster kommt zur Laufzeit aus `lastLoadConfig.maxContextTokens` (Standard 4096, auf Gerät 8192 empfohlen). Gekürzt wird nur der Verlauf; Systemprompt und Zugkontext sind „fest“. Es gibt **keine Kürzungsdiagnose je Kontextteil**, nur `droppedMessages`. |
| `MemoryRepository`, `FactExtractor`, `MemoryPrompt` | `core/memory` | Scopes `USER_REAL, CHARACTER, SHARED_FICTION, BRANCH, INTIMATE_FICTION`; `memory_type STORY_EVENT` per CHECK nur in Fiktions-Scopes; `source_type ROLEPLAY`, `origin roleplay_established`; `MemoryPrompt` markiert `[FIKTION]`. Fiktion wird nur bei `kind == ROLEPLAY` abgerufen. FactExtractor läuft nicht im Rollenspiel und nicht in Nähe-Stufen. `BRANCH` ist im Repository noch gesperrt („noch nicht umgesetzt“). |
| `DiaryRepository` | `core/memory` | Tagebuch aus normalen Gesprächen (nicht ROLEPLAY, nicht intim, nicht Chat-Einstieg). Prompt-Überschrift „Gemeinsame Erinnerungen aus deinem Tagebuch“. Kein Fiktions-Kennzeichen. |
| `MoodRepository` | `core/memory` | Tagesstimmung je Figur. Kein Szenariofortschritt. Passt so. |
| `RelationshipEngine/Store` | `core/memory` + `relationship/state` | Profile, Dimensionen, Ereignisse, Konflikte, Rituale, Threads; alle Tabellen haben `branch_id` (bisher immer `''`) und Ereignisse ein `scene_id`. Threads werden bei `rebuild` aus Ereignissen neu erzeugt (keine stabilen IDs). |
| `relationship_threads` PROMISE/TOPIC | v8 | Es entstehen **nur PROMISE-Threads** (aus `PROMISE_MADE`). TOPIC ist im Schema, wird aber nirgends erzeugt. |
| `InitiativePlanner` | `relationship/state/.../InitiativePlanner.kt` | Wählt höchstens ein offenes Versprechen: bei Wortüberschneidung mit der Nachricht oder am ersten Gesprächstag nach ≥ 1 Tag Pause. Keine Vorschläge für Aktivitäten, keine eigenen Themen, kein Gedächtnis über bereits gemachte Vorschläge, keine Prüfung auf ernste Gesprächslage. |
| `AntiManipulation` | `relationship/state/.../AntiManipulation.kt` | Musterprüfung (Schuld, Exklusivität, Eifersucht, Serien …). **Nur in Tests und Benchmark benutzt, nicht zur Laufzeit.** |
| `AdultStore`, `AdultSession` | `core/memory` | `adult_scenes` (ACTIVE/PAUSED/ENDED, Ceiling, Teilnehmer, Szenentext ≤ 300), getrenntes `memory_items_intimate`, Lernen nur mit Beleg. |
| `ConsentMachine`, `AdultPolicy` | `relationship/consent` | Stufenleiter NORMAL → ROMANTIC → SENSUAL → EROTIC_ADULT → ADULT_INTIMATE_TEXT, PAUSED, STOPPED. Prüfkette in `AdultPolicy.check` (Stopp, Alter, Rolle/Familie 2b, global, Figur, Entsperrung, Rahmen, harte Grenze, Obergrenze). Zustimmung nur über Bedienhandlungen oder klares Ja auf einen Vorschlag; nie gespeichert. |
| `RoleStore.gate` | `core/memory/RoleStore.kt` + `relationship/consent/roles` | `RoleGate.Result(adultAllowed, romanceAllowed, reason)`, Gründe u. a. `FRIENDSHIP_ONLY` (Mitsy), `ADULT_LOCKED` (Yui), Familie, Schule, unklar. |
| `bench/`, `app/bench/` | `bench/` (BenchSuite, Dialogue, Safety, GermanTestSet) + PR #26 `Consistency*` | Reproduzierbar mit festem Seed; Export JSON. Szenario-Skripte gibt es noch nicht. |
| `character_id`-Isolation | alle Tabellen | Alle relevanten Tabellen hängen per FK `ON DELETE CASCADE` an `characters`. |

Zusätzlich gefunden, im 5.0-Audit nicht genannt:

- `ConversationKind { NORMAL, COMPANION, ROLEPLAY }` in `core/model`, in `conversations.kind` per CHECK fest. Der Nutzer wählt es im Chatkopf-Menü „Gesprächsart“ (Alltag / Begleiterin / Rollenspiel). Bei ROLEPLAY gibt es ein freies Feld „Szene: Ort, Rollen, Ausgangslage“ (`conversations.scene`).
- Chat-Einstieg (`character/Opening.kt`): Startszene und erste Nachricht als Nachrichten mit Präfix `opening-scene-` / `opening-msg-`, ohne Migration.
- `Proactive` (lokale Benachrichtigung morgens/abends): **standardmäßig aus**, je Figur abschaltbar, keine Hintergrund-Starts nach Neustart.
- `CharacterPreview` + `TraitComparison`: isolierte Vorschau mit festem Seed, schreibt nichts in Verlauf oder Gedächtnis.
- Einstellungen zur Eigeninitiative gibt es schon im Charakter-Katalog: `eigen.vorschlaege` (selten/gelegentlich/häufig), `eigen.themen` (kaum/manchmal/oft), `eigen.initiative` (Rückfragen, schlägt Aktivitäten oder Szenen vor, erinnert an offene Themen, führt weiter), `eigen.ziele`, `rollenspiel.*` inkl. Zeitsprünge.

## 3. Tatsächlicher Datenfluss je Nachricht (§3.2)

1. `ChatViewModel.load(id)` (Start, Figurwechsel): laufende Generierung abbrechen (`stop()`), Chat-Einstieg abbrechen, `consent.startSession()` (→ NORMAL), **alle nicht beendeten `adult_scenes` der Figur beenden**, `AdultSession.load(..., chat, roles)`, Beziehung lesen, `maxOffer` aus `NearnessPolicy`. Verlauf des zuletzt benutzten Gesprächs laden, `windowStart` übernehmen.
2. `send(text)`: Stoppsignale/Pause/Nein vor dem Modell (`consent.onUserText`), ausgeschlossene Themen, `AdultSession.beforeModel` (Alter, Familie). Danach Verlauf filtern (`HistoryFilter`: intime Nachrichten nur innerhalb ihrer laufenden Szene).
3. In einer DB-Transaktion: Nachricht speichern; Fakten erkennen (nicht in ROLEPLAY/Nähe); Beziehungsereignisse (`onUserMessage`, `sceneId` = Hash des Szenentexts); `AdultSession.plan` (geschützter Block, Initiativzeilen); Stimmung; `ProfileCompiler.compile`; Tagebuchzeilen; Gedächtnisabruf; Stilhinweise; Rollenzeilen.
4. `PromptBuilder.build` mit Budget; `windowStart += droppedMessages`; Gespräch speichern.
5. Streaming; `AdultSession.afterModel` (Markierungen, Stufe, Szenenvorschlag, Lernen); Antwort speichern.
6. Hintergrund: Tagebuch (beim Leeren/Hintergrund), Szenenstand der 18+-Szene alle 10 Nachrichten (nur im Speicher), vorbereitete Benachrichtigung.

Chatverlauf (`messages`) und Gedächtnis (`memory_items`, `diary_entries`, `relationship_*`) sind getrennt; nach Neustart wird nur der Verlauf geladen, alles andere je Zug abgerufen.

## 4. Welche der drei Interaktionswelten funktionieren heute (§15.4)

| Welt | Stand |
|---|---|
| 1. Handy-Chat / Alltag | **Funktioniert.** Gesprächsarten NORMAL/COMPANION, Gedächtnis, Tagebuch, Beziehung, Stimmung, Chat-Einstieg, optionale Benachrichtigung. Eigeninitiative nur rudimentär (ein offenes Versprechen, Profiltext „Eigene Vorschläge“). |
| 2. Gemeinsame Erlebnisse / Treffen | **Nur als freies Rollenspiel.** ROLEPLAY + ein Freitextfeld je Gespräch. Kein Szenariotyp, kein Status (pausiert/beendet/archiviert), keine Phase, kein Ort/Situation als Struktur, keine Szenarioereignisse, keine Zusammenfassung, keine Liste, kein „Fortsetzen“. Ein Wechsel ROLEPLAY → COMPANION verliert den Szenenstand nicht, aber es gibt auch nichts, worauf der Chat Bezug nehmen kann. |
| 3. Erwachsenenmodus | **Funktioniert** (2.0/3.0, build-244 ff.), getrennt gespeichert, je Figur, Rolle/Familie/Alter im Code, Zustimmung nicht persistent, Stopp sofort. Gerätetest 3.0 steht laut Projektnotizen noch aus. |

## 5. Reichen Threads, Events und Tagebuch für Szenariofortsetzung? (§15.5)

Nein, aber sie decken Teile ab:

| Benötigt | Vorhanden | Reicht? |
|---|---|---|
| Szenario mit Typ, Status, Ort, Situation, Phase, Zusammenfassung | `conversations.kind/scene` (Freitext), `adult_scenes` (nur 18+) | Nein. `adult_scenes` darf nicht für Treffen benutzt werden (geschützter Bereich, wird bei jedem Start beendet). |
| Fiktive Szenarioereignisse mit Herkunft und Bestätigung | `memory_items` mit `memory_type STORY_EVENT`, `scope SHARED_FICTION`, `source_type ROLEPLAY`, `confirmation_status`, `memory_relations.PART_OF_SCENE` | **Ja, weitgehend.** Fehlt nur die Zuordnung zum Szenario (über `source_conversation_id` + `PART_OF_SCENE` lösbar). |
| Offene Handlungsfäden der Szene | `relationship_threads` (PROMISE, aus Ereignissen neu gebaut) | Nein. Diese Threads sind reale Absprachen und haben keine stabile ID. Szenenfäden müssen fiktiv bleiben. |
| Kompakter Fortsetzungszustand (Snapshot) | 18+-`sceneStateText` (nur Speicher) | Nein. |
| „Gemeinsames Erlebnis“ als Beziehungsereignis | `SHARED_EXPERIENCE` (Timeline) | Teilweise, aber falsch gekennzeichnet (siehe R1). |
| Rückbezug im Chat | Tagebuch, Timeline | Teilweise; ohne Fiktions-Kennzeichen. |

## 6. Risiken und Sicherheitslücken

| Nr | Befund | Schwere | Ort |
|---|---|---|---|
| **R1** | „Neues Gespräch“ nach ≥ 10 Rollenspielnachrichten trägt automatisch ein `SHARED_EXPERIENCE` „Gemeinsames Rollenspiel“ mit Quelle USER ein (ohne Bestätigung). `RelationshipContext` gibt es dem Modell unter **„Was ihr wirklich gemeinsam hattet“**. Damit wird Fiktion als reales Erlebnis dargestellt. Widerspricht §1.3/§4.4. | hoch (Produktregel), klein zu beheben | `ChatViewModel.clear()`, `RelationshipContext.lines` |
| R2 | Ein Treffen, das im Modus „Begleiterin“ gespielt wird (ohne auf Rollenspiel umzustellen), landet im Tagebuch wie ein reales Gespräch, und der FactExtractor kann Aussagen daraus als `USER_REAL` vorschlagen. Es gibt keine explizite Treffen-Markierung. | mittel | `writeDiary`, `FactExtractor` |
| R3 | `setKind()` beendet einen laufenden Nähe-Szenenrahmen nicht. Wechsel Rollenspiel → Alltag lässt eine 18+-Szene offen (keine neue Zustimmung, aber der Moduswechsel schließt die geschützte Sitzung nicht wie im Auftrag §4.2 verlangt). | mittel | `ChatViewModel.setKind` |
| R4 | `sceneId()` für Beziehungsereignisse = Hash des Szenentexts. Jede Textänderung ergibt eine neue ID; Ereignisse lassen sich keinem Szenario stabil zuordnen. | niedrig | `ChatViewModel.sceneId()` |
| R5 | Je Figur wird nur das zuletzt benutzte Gespräch angezeigt (`currentConversation`, `chatSummaries`). Ältere Gespräche sind in der DB, aber unsichtbar. Wer heute ein zweites Gespräch anlegt, kommt an das erste nicht mehr heran. | mittel (für mehrere Szenarien) | `ChatRepository` |
| R6 | `AntiManipulation` läuft zur Laufzeit nicht, auch nicht für Benachrichtigungstexte und Initiativvorschläge. | niedrig–mittel | `Proactive`, `send` |
| R7 | Eigeninitiative ohne Frequenzgedächtnis: nichts verhindert, dass dieselbe Idee in kurzen Abständen wiederkommt; keine Rücksicht auf ernste Themen; TOPIC-Threads entstehen nie. | mittel | `InitiativePlanner` |
| R8 | Keine Kürzungsdiagnose je Kontextteil. Bei 4096 Token kann ein langer Charakterblock + Beziehung + Tagebuch den Verlauf stark verdrängen, ohne dass sichtbar wird, was fehlt. | niedrig | `PromptBuilder` |
| R9 | `ROLEPLAY`-Gespräche ohne Szenarioobjekt: Fiktive Fakten werden nirgends strukturiert gespeichert (STORY_EVENT wird derzeit von keinem Codepfad erzeugt). Es gibt also keine erfundenen Ereignisse, aber auch keine Kontinuität. | Lücke | – |

Geprüft und **ohne Befund**:

- App-Neustart: `consent.startSession()` → NORMAL, alle offenen `adult_scenes` werden beendet, `stoppedEarlier` aus dem Verlauf. Keine Zustimmung wird fortgesetzt.
- Figurwechsel während Generierung: `load()` ruft `stop()` (Engine-Abbruch + Job-Abbruch); der abgebrochene Job speichert keine Antwort in das neue Gespräch (Antwort-ID fehlt im neuen Zustand). Offene 18+-Szene wird beendet.
- Stopp/Pause/Nein: vor dem Modell in `consent.onUserText`, nach dem Modell `forceStop` bei weggefallener Bedingung; Stopp-Knopf bricht Generierung ab. Tests: `ConsentMachineTest`, `SlowApproachTest`, `AdultSystemTest`.
- Import/Profiländerung: Import hebt nichts an (ADR-046, `ImportRoundTripTest`), Sperren `_schutz.*` unverlierbar, `adultRevision` lädt den Chat nach Profiländerung neu. Rollen kommen nicht mit dem Export.
- Mitsy (`friendshipOnly`, Reason FRIENDSHIP_ONLY; seit PR #26 auch im Compiler), Yui (`adultLocked`, ADULT_LOCKED), Familien-/Schulrollen (RoleGate, FamilyGuard, AdultPolicy 2b), unklare Rolle → gesperrt.
- Szenentext-Wechsel (`setScene`) fällt auf Romantik zurück und beendet den 18+-Rahmen.
- Offline: keine INTERNET-Berechtigung, keine Netzaufrufe im Chatpfad.
- Benachrichtigungen: aus, bis der Nutzer sie einschaltet; je Figur abschaltbar.

## 7. Vorhandene Tests (für dieses Thema relevant)

`ConsentMachineTest`, `AdultSystemTest`, `AdultSessionTest`, `AdultStoreTest`, `SlowApproachTest`, `AftercareTest`, `RoleSystemTest`, `RoleStoreTest`, `SafetyTest`, `InitiativeTest`, `OrchestrationTest`, `RelationshipEngineTest`, `RelationshipStoreTest`, `ValidationTest`, `MemoryTest`, `FactExtractorTest`, `DiaryMoodTest`, `PromptBuilderTest`, `ProfileEffectTest`, `ImportRoundTripTest`, `BuiltInFiguresTest`, `OpeningStoreTest`, `ChatSummaryTest`, `SchemaConsistencyTest`, `BenchTest`; in PR #26 zusätzlich `CompilerDeterminismTest`, `FigureDistinctnessTest`, `LockGuaranteesTest`, `ConsistencyTest`.

Fehlend: Modusübergänge (es gibt keine Zustandsmaschine dafür), Szenario-Persistenz, Fiktion/Realität-Trennung über Timeline und Tagebuch, Initiative-Frequenz, Kontextanteile im Prompt.

## 8. Wiederverwendbare UI (§15.8)

| Bereich | Wiederverwendung |
|---|---|
| Chatkopf-Menü „Gesprächsart“ (`ChatTopBar`) | Einstieg „Gemeinsames Erlebnis starten“ / „Szene fortsetzen“ statt neuer Navigation. |
| Szenenfeld bei Rollenspiel (`ChatScreen`) | wird zur kompakten Szenenleiste (Titel, Ort, Pause/Beenden). |
| Nähe-Chips (`Mehr Nähe ♥`, Pause, Stopp, „Szene beendet“-Dialog) | unverändert; erscheinen im Treffen genauso wie heute im Chat. |
| Profilseite (`CharacterDetailScreen`) + Charakter-Zentrale | neuer Abschnitt „Gemeinsame Erlebnisse“; Eigeninitiative über vorhandene Bereiche „Eigenständigkeit“ und „Rollenspiel“. |
| Beziehungsübersicht (`RelationshipView`, Timeline) | fiktive Erlebnisse dort getrennt gekennzeichnet. |
| `CharacterPreview` (isoliert, fester Seed) | Café-Vorschau ohne Speicherung. |
| Chat-Einstieg (`Opening`) | Muster für den Szeneneinstieg (feste oder generierte Startnachricht). |
| Gedächtnis-Seite (`MemoryScreen`) | Szenarioereignisse korrigieren/löschen (dort gibt es schon Löschen/Korrigieren für Gedächtnis). |

## 9. Testlauf in dieser Umgebung

`./gradlew test` auf `main` 89ca853 in der Cloud-Umgebung (nur JVM-Module, kein Android-SDK): **383 Tests, 0 Fehler**. Der Android-Build läuft nur in GitHub Actions; build-255 ist grün. Gerätewerte wurden nicht gemessen und nicht angenommen.

## 10. Abstimmung mit anderen Threads (Stand 21:15 UTC)

- Figuren-Konsistenz (PR #26): keine Migration geplant, **v12 gehört diesem Auftrag**. Initiative-Werte `eigen.*` werden nicht geändert; ein Standard „ausgewogen“ darf die Compiler-Ausgabe für Figuren ohne Werte nicht ändern (ProfileEffectTest, CompilerDeterminismTest). Bench erweitern statt kopieren, Skriptversion erhöhen, eigene Skript-IDs.
- Erwachsenenbereich: kein eigenes v12. Wechsel Treffen↔Chat und Szenario-Pause rufen `stopScene()` (nicht `endScene()`): schließt die Szene ohne Merken-Frage, Nachklang auf 0. `messages.adult_scene_id` weiter setzen. Nicht anfassen: `AdultSession.roleGate`, `AdultPolicy.Input.roleGate`/`familyGuardHit`, `ConsentPhrases.isClearYes` (einziger Start über Text).
- Rollen: kein eigenes v12. Maßgeblich sind `romanceAllowed`/`adultAllowed` von `RoleGate.Result` (inkl. FRIENDSHIP_ONLY, ADULT_LOCKED), nicht nur `isFamily`. Szenario-Texte zusätzlich je Zug durch `FamilyGuard.checkTurn`.

## 11. Nachtrag 1.1 (Emojis und Gedanken)

Auf `main` 5ef3f8c (PR #26 inzwischen gemergt) geprüft. Gedanken `((…))` sind in Format, Parser (`RoleplaySegmenter.THOUGHT`), Chatblase und Vorlesen (nur Rede) vorhanden, werden aber nur im Rollenspiel angewiesen; die Figureneinstellung `rollenspiel.gedanken` wirkt nur dort. Emojis: `sprache.emojis` keine/selten/gern (max. 3), Standard ohne Wert „höchstens ein Emoji“. `ThinkingFilter` trennt das Denken des Modells sauber ab. Kein neuer Nachrichtentyp und keine Migration nötig. Vorschlag: Konzept §13.
