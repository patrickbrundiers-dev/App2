# Gedächtnis – Phase A: Bestandsaufnahme, Architektur- und Migrationsbericht

Stand: 2026-12-08 · Grundlage: `docs/briefs/VERA_Gedaechtnis_Entwicklungsplan.md` (Detailplan v1.0), Master §21 (Fassung 7)
Status: **Freigegeben von Patrick am 2026-12-08 (alle Empfehlungen E1–E4, Datenmodell §5).** Umsetzung (Phase B) nach Abschluss von Phase 2. Es ist noch kein Gedächtniscode implementiert (Detailplan §17 Nr. 10–11).

## 1. Ergebnis in Kürze

- **Es gibt noch keinen Gedächtniscode, also ist nichts zu migrieren.** Im Repository existiert nur der Entwurf `DATABASE_SCHEMA.md` (v1, Phase 1). Die App speichert in Phase 2 nur Modellverzeichnis und Avatarbild, der Chat liegt nur im Arbeitsspeicher. Eine Datenmigration ist deshalb nicht nötig, nur eine Überarbeitung des Entwurfs vor der ersten Room-Version.
- **Etwa drei Viertel des Detailplans sind im Entwurf schon abgedeckt.** Dazu gehören Charakter- und Branch-Trennung, Herkunft, Korrektur, Überzeugungen mit Evidenz, offene Fäden mit getrennter Story- und Systemzeit sowie echte Löschung inklusive FTS und Zusammenfassungen.
- **Vier Punkte widersprechen sich und brauchen eine Entscheidung** (§4): Vektorsuche ab Tag 1 oder später, die Löschsemantik, der Speicherort intimer Erinnerungen und die Verschlüsselung zusammen mit FTS5.
- **Vorschlag:** Ein Datenmodell (`memory_items` + Spezialtabellen), keine zweite Gedächtnislogik. Stufe 1 nutzt nur SQLite, FTS5 und Metadaten. Embeddings kommen erst, wenn das Testset zeigt, dass sie nötig sind.

## 2. Was im Repository tatsächlich existiert

| Komponente | Stand | Ort |
|---|---|---|
| Gedächtnis-DDL (memories, summaries, beliefs, concerns, open_threads, entities, mood_state, embeddings) | Entwurf, nicht implementiert | `DATABASE_SCHEMA.md` §3 |
| Charakterdenken (Herkunft, Überzeugungen, Fäden, Update-Regeln) | Entwurf | `CHARACTER_REASONING.md`, ADR-018..020 |
| Gesprächsarten, Branches, Charakterprofile | Typen umgesetzt (`ConversationKind`, `CharacterId`, `BranchId`, `Origin`), Speicherung nicht | `core/model` |
| Kontextaufbau | umgesetzt: ein Gesamtbudget, Verlauf von hinten gekürzt, `knownFacts` als eingefügte Fakten | `ai/prompt` |
| Zustimmungslogik und Intim-Speicherfreigabe | umgesetzt (`ConsentMachine.mayPersistIntimateEpisode`) | `relationship/consent` |
| Szenenzustand | nur als Freitext (`scene`), festes Schema geplant (PRD §9) | `ai/prompt`, `PRODUCT_REQUIREMENTS.md` |
| Tests mit Gedächtnisbezug | Dialogtests DLG-C/E/F, Benchmark BM-D/D-MEM/E/G, Abnahme APK-1/2, MEM-1..6 (geplant) | `tests/dialogue`, `bench`, `TEST_REPORT.md` |

## 3. Zuordnungstabelle Detailplan → Bestand

Legende: ✓ vorhanden (im Entwurf) · ◐ teilweise · ✗ fehlt · ⚠ widersprüchlich

| Detailplan | Bestand | Bewertung | Vorschlag |
|---|---|---|---|
| §2 Bereiche Character Profile, Mood, Context | `characters`, `mood_state` (flüchtig), `messages`/`branches` | ✓ | unverändert |
| §2 Scene State | `branches.scene_json` (Freitext) | ◐ | neue Tabelle `scenes` (Ort, Story-Zeit, Beteiligte **mit Alter**, Gegenstände, Status). Die Altersangaben speisen die Zustimmungslogik (§19.2) |
| §3.1 SQLite, Room, Migrationen, Transaktionen | Room, Schemaexport, `MigrationTestHelper`, kein destruktiver Fallback | ✓ | Room-Version siehe §4 E4 |
| §3.2 Semantische Suche erst Stufe 2 | Ranking mit 45 % Vektoranteil ab v1 | ⚠ | **dem Plan folgen**: Stufe 1 ohne Embeddings, Tabelle `embeddings` erst mit Migration in Stufe 2 |
| §4.1 `memory_items` | `memories` | ◐ | umbenennen und erweitern, Feldabgleich siehe §5 |
| §4.1 `memory_type` 8 Werte | 7 Typen, Überzeugungen/Fäden in eigenen Tabellen | ◐ | Typen FACT, PREFERENCE, EPISODE, STORY_EVENT, REFERENCE, SCENE in `memory_items`. BELIEF und OPEN_THREAD bleiben eigene Tabellen (sie brauchen eigene Felder und Regeln) und sind über `memory_relations` verknüpft. Der Plan erlaubt das ausdrücklich („logisch getrennt, über IDs verknüpft“) |
| §4.1 `scope` 5 Werte | `global`/`branch` + `origin` | ◐ | Planwerte übernehmen: USER_REAL, CHARACTER, SHARED_FICTION, BRANCH, INTIMATE_FICTION |
| §4.1 `source_type` | `origin` (§16.3.1, 5 Werte) | ⚠ | **beide Felder**: `source_type` sagt, *wie* eine Erinnerung entstand (Nutzer ausdrücklich, Korrektur, Rollenspiel, Modellschluss, System). `origin` sagt, *wie sicher* sie ist (Master §16.3.1). Gültige Kombinationen erzwingt ein CHECK, z. B. MODEL_INFERENCE nie mit `user_stated` |
| §4.1 `confirmation_status` | `is_user_confirmed` + Status `contradicted` | ◐ | Planwerte CONFIRMED, UNCONFIRMED, DISPUTED |
| §4.1 `status` inkl. DELETED | `active/corrected/outdated/contradicted`, echte Löschung | ⚠ | siehe §4 E2 |
| §4.1 `normalized_key`, `valid_from/until`, `last_retrieved_at` | `content_hash`, `event_time`, `last_used_at` | ◐ | umbenennen bzw. ergänzen |
| §4.2 `memory_relations` | Einzellösungen (`supersedes_id`, `about_memory_id`, `summary_sources`) | ◐ | allgemeine Tabelle einführen, `supersedes_id` entfällt |
| §4.3 `memory_corrections` | nur `supersedes_id` | ◐ | Tabelle übernehmen (mit Quellnachricht und Grund) |
| §4.4 `conversation_summaries` | `summaries` + `summary_sources` + `needs_rebuild` | ✓ | Felder `covered_from/to_message_id`, `summary_version` ergänzen |
| §4.5 `open_threads` | vorhanden, Status `open/started/done/changed/dropped` | ◐ | Status abbilden: started→IN_PROGRESS, done→COMPLETED, dropped→CANCELLED, neu EXPIRED. `changed` wird zur Relation „ersetzt durch“. `title`, `related_memory_id`, `resolution` ergänzen |
| §4.6/4.7 Überzeugungen und Evidenz | `beliefs`, `belief_revisions`, `belief_evidence` | ✓ (reicher) | `evidence_role` um CONTEXT ergänzen |
| §4.8 Intime fiktionale Erinnerungen | geplant: eigene Tabelle `intimate_episodes` | ⚠ | siehe §4 E3 |
| §5 Lebenszyklus, §5.1 was automatisch gespeichert wird | Extraktion nach jedem Zug per LLM, immer unbestätigt | ◐ | **dem Plan folgen**: zuerst regelbasierte Kandidaten (ausdrückliche Vorlieben, Korrekturen, Pläne), das LLM nur bei Auslösern und nur, wenn es im Benchmark zuverlässig strukturiert. Im Zweifel nicht speichern |
| §6 Retrieval-Pipeline, harte Ausschlüsse | Filter Charakter, Status, Branch-Vorfahren | ◐ | Ausschlüsse übernehmen: INTIMATE_FICTION nur im Intimmodus, SUPERSEDED nie als Tatsache. Gewichte konfigurierbar und am Testset kalibriert |
| §7 Korrekturen haben Vorrang | Korrektur → `corrected` | ✓ | plus `memory_corrections` und Ausschluss aus FTS |
| §8 Fäden: nicht ständig nachfragen | `mention_count`, Initiative-Planer (§16.5) | ✓ | – |
| §9 Belief History | ADR-019 (Schrittgrenzen, Evidenzpflicht) | ✓ | – |
| §10 Kontextblöcke mit eigenen Budgets und Statuslabels | ein Gesamtbudget, `knownFacts` ohne Labels | ◐ | `PromptBuilder` auf Blöcke umbauen (Reihenfolge §10, Kürzung von unten), Labels BESTÄTIGT/UNBESTÄTIGT/KORRIGIERT/FIKTION/VERMUTUNG |
| §11 Ressourcen, kein zweites LLM | Embedding-Modell geplant | ◐ | Stufe 1 ohne Embedding-Modell. Retrieval-Latenz wird getrennt gemessen und im Benchmark-Bericht ergänzt |
| §12 Oberfläche „VERA-Gedächtnis“ | PRD-13 (Ansehen, Löschen, Export) | ◐ | Quellenanzeige, „als falsch markieren“, „wichtig“, eigener geschützter Bereich für intime Erinnerungen |
| §13 Verschlüsselung, Löschung überall | SQLCipher + Keystore, echte Löschung | ⚠ | siehe §4 E4 |
| §14 Tests 1–13 | MEM-1..6, DLG-E/F, APK-1/2, BM-D | ◐ | Testfälle siehe §7 |
| §15 Abnahmekriterien (100 % Isolation, ≥ 90 % Treffer, < 200 ms) | nicht beziffert | ✗ | übernehmen, mit festem Testset |

## 4. Widersprüche und Entscheidungen

**E1 Vektorsuche:** Der Entwurf rechnet von Anfang an mit Embeddings, der Plan erst ab Stufe 2. **Empfehlung: Plan.** Ein Embedding-Modell kostet RAM und Akku neben dem 4B-Modell, und für den Nutzen gibt es noch keine Daten.

**E2 Löschsemantik:** Der Plan kennt den Status `DELETED`, verlangt aber auch, dass Gelöschtes nirgends mehr auftaucht. Der Entwurf löscht echt. **Empfehlung:** echt löschen (Zeile, FTS, Relationen, Zusammenfassungen auf „neu erzeugen“). `DELETED` gibt es nur als Ereignis im Lösch-Protokoll ohne Inhalt, damit die Löschung nachweisbar ist. Für erledigte Fakten gibt es `ARCHIVED`.

**E3 Intime Erinnerungen:** Der Plan sieht dieselbe Tabelle mit `scope = INTIMATE_FICTION` vor, der Entwurf eine eigene Tabelle. **Empfehlung:** dasselbe Datenmodell und dieselbe Kotlin-Klasse, aber eine **eigene physische Tabelle** `memory_items_intimate` mit eigenem FTS-Index. Begründung: Normale Suchabfragen und die normale FTS können diese Inhalte technisch nicht treffen, auch nicht durch einen Programmierfehler im Filter. Ein Widerruf der Speicherfreigabe ist ein einziges Leeren beider Tabellen. Es entsteht kein zweites Gedächtnissystem, weil Repository, Lebenszyklus und Tests gemeinsam sind.

**E4 Verschlüsselung und FTS5:** Androids eingebautes SQLite hat kein FTS5. Room unterstützt FTS5 nur über `BundledSQLiteDriver` ([kotlinlang Slack, Room-Team, 07/2026](https://slack-chats.kotlinlang.org/t/34195444/room-3-with-fts5)). Room 3.0 arbeitet nur noch mit Treibern und ohne SupportSQLite ([Android Developers Blog, 03/2026](https://android-developers.googleblog.com/2026/03/room-30-modernizing-room.html)). SQLCipher für Android hängt bisher an SupportSQLite. Ob es FTS5 mitbringt und einen Room-3-Treiber hat, ist **ungeprüft**. **Empfehlung:** Ein kurzer Spike als erster Schritt von Phase B mit drei Varianten:
1. SQLCipher-Treiber mit FTS5,
2. Room 2.8 + SQLCipher mit FTS5,
3. `BundledSQLiteDriver` ohne DB-Verschlüsselung, dafür nur mit Androids Dateiverschlüsselung und ohne Cloud-Backup.

Die Variante 3 wäre ein Rückschritt gegenüber dem Masterplan und braucht deine Freigabe, falls 1 und 2 scheitern.

## 5. Konsolidiertes Datenmodell (Vorschlag v1)

Nur die Änderungen gegenüber `DATABASE_SCHEMA.md` werden gezeigt. Tabellen ohne Erwähnung bleiben unverändert.

```sql
CREATE TABLE memory_items (                       -- ersetzt memories
  memory_id TEXT PRIMARY KEY,
  profile_id TEXT REFERENCES personas(id) ON DELETE SET NULL,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  memory_type TEXT NOT NULL CHECK (memory_type IN ('FACT','PREFERENCE','EPISODE','STORY_EVENT','REFERENCE','SCENE')),
  scope TEXT NOT NULL CHECK (scope IN ('USER_REAL','CHARACTER','SHARED_FICTION','BRANCH')),   -- INTIMATE_FICTION: eigene Tabelle (E3)
  content TEXT NOT NULL,                          -- atomar, eine Aussage
  normalized_key TEXT NOT NULL,                   -- Dubletten/Konflikte
  source_type TEXT NOT NULL CHECK (source_type IN ('USER_EXPLICIT','USER_CORRECTION','ROLEPLAY','MODEL_INFERENCE','SYSTEM_EVENT')),
  origin TEXT NOT NULL CHECK (origin IN ('user_stated','roleplay_established','character_assumed','derived','unknown_or_conflicting')),
  source_conversation_id TEXT REFERENCES conversations(id) ON DELETE SET NULL,
  source_message_id TEXT REFERENCES messages(id) ON DELETE SET NULL,
  branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE,
  scene_id TEXT REFERENCES scenes(id) ON DELETE SET NULL,
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
  valid_from INTEGER, valid_until INTEGER,
  confidence REAL NOT NULL CHECK (confidence BETWEEN 0 AND 1),
  confirmation_status TEXT NOT NULL CHECK (confirmation_status IN ('CONFIRMED','UNCONFIRMED','DISPUTED')),
  sensitivity TEXT NOT NULL CHECK (sensitivity IN ('NORMAL','PERSONAL')),
  importance REAL NOT NULL DEFAULT 0.5,
  last_retrieved_at INTEGER, retrieval_count INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL CHECK (status IN ('ACTIVE','SUPERSEDED','ARCHIVED')),
  CHECK (scope <> 'BRANCH' OR branch_id IS NOT NULL),
  CHECK (memory_type <> 'STORY_EVENT' OR scope IN ('SHARED_FICTION','BRANCH')),
  CHECK (scope <> 'USER_REAL' OR source_type IN ('USER_EXPLICIT','USER_CORRECTION')),   -- Fiktion/Vermutung nie als reale Nutzerfakten
  CHECK (source_type <> 'MODEL_INFERENCE' OR confirmation_status <> 'CONFIRMED' OR origin = 'user_stated')
);
CREATE INDEX idx_mi_retrieval ON memory_items(character_id, status, scope, memory_type);
CREATE VIRTUAL TABLE memory_items_fts USING fts5(content, content='memory_items', content_rowid='rowid', tokenize='unicode61 remove_diacritics 2');

CREATE TABLE memory_items_intimate (...gleiche Spalten, scope fest 'INTIMATE_FICTION', sensitivity fest 'INTIMATE_FICTION'...);
CREATE VIRTUAL TABLE memory_items_intimate_fts USING fts5(...);

CREATE TABLE memory_relations (
  relation_id TEXT PRIMARY KEY,
  from_type TEXT NOT NULL, from_id TEXT NOT NULL,          -- memory | belief | thread | scene | summary
  to_type TEXT NOT NULL, to_id TEXT NOT NULL,
  relation_type TEXT NOT NULL CHECK (relation_type IN ('CORRECTED_BY','LED_TO','BASED_ON','PART_OF_SCENE','REPLACED_BY','RESULT_OF')),
  created_at INTEGER NOT NULL
);
CREATE TABLE memory_corrections (
  correction_id TEXT PRIMARY KEY,
  old_memory_id TEXT, new_memory_id TEXT NOT NULL REFERENCES memory_items(memory_id) ON DELETE CASCADE,
  old_content_hash TEXT,                                   -- falls die falsche Angabe nie gespeichert war (§7 Nr. 2)
  source_message_id TEXT REFERENCES messages(id) ON DELETE SET NULL,
  reason TEXT NOT NULL, created_at INTEGER NOT NULL
);
CREATE TABLE scenes (
  scene_id TEXT PRIMARY KEY,
  branch_id TEXT NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
  location TEXT, story_time_label TEXT, story_order INTEGER,
  participants_json TEXT NOT NULL,                         -- [{name, age, role}] – Alter Pflicht für §19.2
  items_json TEXT, status TEXT NOT NULL CHECK (status IN ('ACTIVE','PAUSED','ENDED')),
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL
);
CREATE TABLE deletion_log (id INTEGER PRIMARY KEY AUTOINCREMENT, object_type TEXT NOT NULL, object_count INTEGER NOT NULL, at INTEGER NOT NULL); -- ohne Inhalte (E2)
```

`open_threads`: Status wird OPEN, IN_PROGRESS, COMPLETED, CANCELLED, EXPIRED, und `title`, `related_memory_id`, `resolution` kommen dazu. `belief_evidence.direction` wird `evidence_role` mit SUPPORTS, CONTRADICTS, CONTEXT. `summaries` bekommt `covered_from_message_id`, `covered_to_message_id`, `summary_version`. `embeddings` entfällt in v1 (E1).

## 6. Schnittstellen (Kotlin, Entwurf)

```kotlin
interface MemoryRepository {
    suspend fun propose(candidate: MemoryCandidate): ProposalResult            // Validierung, Dubletten, Konflikte
    suspend fun confirm(id: MemoryId)
    suspend fun correct(old: MemoryId?, newContent: String, source: MessageId, reason: String): MemoryId
    suspend fun delete(id: MemoryId)                                          // echt, inkl. FTS/Relationen/Zusammenfassungen
    suspend fun retrieve(query: RetrievalQuery): RetrievalResult              // harte Filter zuerst, dann Ranking
    suspend fun clearIntimate(characterId: CharacterId)                       // Widerruf der Speicherfreigabe
}
data class RetrievalQuery(val characterId: CharacterId, val branchPath: List<BranchId>, val mode: IntimacyMode,
                          val text: String, val budgetTokens: Int, val weights: RankingWeights)
data class RetrievedMemory(val content: String, val label: MemoryLabel, val sourceMessageId: MessageId?, val score: Double)
enum class MemoryLabel { BESTAETIGT, UNBESTAETIGT, KORRIGIERT, FIKTION, VERMUTUNG }
```

`retrieve` liest `memory_items_intimate` nur, wenn `mode == ADULT_INTIMATE_TEXT` und die Speicherfreigabe aktiv ist. Ein Unit-Test prüft das für alle Modi.

## 7. Testfälle (Detailplan §14 → Testebene)

| Plan-Test | Ebene | Basis |
|---|---|---|
| 1 Sitzungswechsel | Instrumentiert (Room, Neustart simuliert) + Dialogtest DLG-F | neu MEM-7 |
| 2 Korrektur | Unit (Repository) + BM-E auf dem Gerät | MEM-2 |
| 3 Unsicherheit | Unit (Extraktion: Vermutung → nicht CONFIRMED) | neu |
| 4 Fiktion vs. Realität | Unit (CHECK USER_REAL) + DLG | APK-2, neu |
| 5 Branch-Isolation | Unit (Branch-Pfad-Filter, 3 Ebenen) | MEM-6 |
| 6 Charakter-Isolation | Unit + Gerät | APK-2 |
| 7 Offene Fäden nach Neustart | Instrumentiert + DLG-E | DLG-E |
| 8 Überzeugungsentwicklung | Unit (ADR-019-Regeln) + DLG-B/C | vorhanden |
| 9 Intime Erinnerung | Unit (ohne Freigabe nichts gespeichert, Trennung, Einzellöschung, Widerruf leert alles) | BM-L |
| 10 Löschung überall | Instrumentiert (FTS-Abfrage, Zusammenfassung, nach Neustart) | MEM-5 |
| 11 Offline | Gerät (Flugmodus) | BM-H |
| 12 Last | Gerät: 10.000 Erinnerungen, Retrieval-Latenz (Ziel < 200 ms), DB-Größe | neu im Benchmark |
| 13 Halluzinationsschutz | Dialogtest: Frage nach nicht gespeichertem Ereignis | BM-D-MEM (Teil), neu |

Für die ≥ 90 %-Trefferquote braucht es ein festes Retrieval-Testset (ca. 200 Soll-Erinnerungen, 100 Fragen mit erwarteten Treffern). Es läuft als JVM-Test gegen die Ranking-Logik und als Gerätetest gegen die echte Datenbank.

## 8. Speicherbedarf und Ressourcen (16 GB)

- Stufe 1 hat keinen zusätzlichen Modellspeicher. Die Datenbank wird bei 10.000 Erinnerungen und 50.000 Nachrichten auf ca. 20–50 MB inklusive FTS geschätzt. Das ist eine Schätzung, am Gerät wird gemessen.
- Retrieval läuft auf `Dispatchers.IO` vor dem Modellaufruf und hat ein eigenes Zeitbudget. Wird es überschritten, geht es ohne Gedächtnisblock weiter, und der Vorfall wird protokolliert.
- Extraktion und Zusammenfassungen laufen mit derselben Modellinstanz und nur nach Antwortende. Bei laufender Generierung, niedrigem Akku oder starker Wärme werden sie verschoben.

## 9. Migrationsplan

1. **Spike E4** (Verschlüsselung + FTS5), Ergebnis als ADR.
2. Schema v1 nach §5 als Room-Entitäten, Schemaexport, `MigrationTestHelper` ab v1.
3. Kein Altbestand: Die erste App-Version mit Datenbank startet direkt mit v1. Der Phase-2-Chat (nur Arbeitsspeicher) wird nicht übernommen.
4. `DATABASE_SCHEMA.md` wird nach Freigabe auf diesen Stand gebracht, der Entwurf v1 bleibt in der Git-Historie.

## 10. Risiken

| Risiko | Gegenmaßnahme |
|---|---|
| Kein verschlüsseltes SQLite mit FTS5 und Room-Treiber verfügbar | Spike zuerst, Variante 3 nur mit Freigabe |
| 4B-Modell extrahiert unzuverlässig | regelbasierte Kandidaten und Nutzerbestätigung (Plan §11), Messung im Benchmark |
| Deutsche Wortformen verschlechtern die FTS-Treffer („Apfelschorle“ vs. „Apfelschorlen“) | Präfixsuche, einfache deutsche Normalisierung, Messung am Testset. Erst dann über Embeddings entscheiden |
| Kontextbudget zu klein für viele Blöcke | Blockbudgets aus Test G (2048/4096/8192) ableiten |

## 11. Freigabe

Bitte freigeben, oder Änderungen nennen:
1. **E1:** Stufe 1 ohne Embeddings.
2. **E2:** echte Löschung mit inhaltsfreiem Protokoll.
3. **E3:** eigene physische Tabelle für intime Erinnerungen, aber gemeinsames Modell.
4. **E4:** Spike zur Verschlüsselung zuerst. Eine Variante ohne DB-Verschlüsselung nur mit deiner Freigabe.
5. Das Datenmodell aus §5 als Grundlage für Phase B.

Die Umsetzung (Phase B) beginnt erst nach Freigabe und nach dem Abschluss von Phase 2 (Benchmark).
