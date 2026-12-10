# DATABASE_SCHEMA.md – Gedächtnis- und Datenbankentwurf

Stand: 2026-12-08 · Phase 1 (Entwurf v1, nicht implementiert)

> **Historisches Planungsdokument (Phase 1).** Der Code ist inzwischen deutlich weiter. Aktueller Ist-Stand: [docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md)

## 1. Technik

| Baustein | Wahl | Begründung / Status |
|---|---|---|
| ORM | AndroidX Room (Migrationen, exportierte Schemata, Tests) | Standard, testbar |
| SQLite-Build | Variante A: SQLCipher for Android (verschlüsselt) · Variante B: `BundledSQLiteDriver` + Dateiverschlüsselung | Android-System-SQLite hat **kein FTS5** (bestätigt: Room-FTS5 benötigt `BundledSQLiteDriver`). Ob SQLCipher-Android FTS5 einkompiliert hat und mit Room-3/Driver-API zusammenspielt: **Spike in Phase 4** |
| Volltext | FTS5 (Fallback FTS4, das Android nativ hat) | |
| Vektoren | Embeddings als BLOB (float16/int8, 256 Dim.) + Brute-Force-Cosinus in Kotlin/NEON | 10.000 Erinnerungen × 256 × 2 B ≈ 5 MB → Suche im ms-Bereich (zu messen). `sqlite-vec` (MIT/Apache-2.0) erst, wenn Brute-Force nicht reicht – Laden als Extension in SQLCipher ungeprüft |
| Embedding-Modell | Kandidat EmbeddingGemma (LiteRT, 270–740M Varianten), multilingual; Alternative ONNX via sherpa-onnx/ONNX Runtime | Deutsch-Qualität und Lizenz prüfen |
| Schlüssel | Zufälliger 256-bit DB-Schlüssel, gewrappt mit Android-Keystore-Schlüssel (hardwaregestützt, falls verfügbar) | siehe `PRIVACY_AND_SECURITY.md` |

## 2. Gedächtnisbereiche → Tabellen

Taxonomie und Zuordnung zu §4.4/§14.4/§15.8 siehe `docs/PRODUCT_REQUIREMENTS.md` §3. Grundregeln:
- **Jede** Nutzer- und Gedächtniszeile trägt `character_id` (getrennte Gedächtnisse, PRD-2), ab Schema v1.
- Gespräche sind **Bäume** aus Branches (Chat-Verzweigung, §15.7), ab Schema v1.
- Erinnerungen, Überzeugungen und Handlungsfäden haben `origin` aus §16.3.1 (`user_stated`, `roleplay_established`, `character_assumed`, `derived`, `unknown_or_conflicting`; siehe `CHARACTER_REASONING.md` §3), `confidence` (0..1), `is_user_confirmed`, `status` und `scope` (global/branch).
- Unbestätigte oder unsichere Erinnerungen gehen nie als Tatsache in den Prompt, sondern ausdrücklich markiert.

## 3. DDL-Entwurf (v1)

```sql
CREATE TABLE schema_info (version INTEGER NOT NULL, migrated_at INTEGER NOT NULL);

-- Profile -------------------------------------------------------------------
CREATE TABLE characters (
  id TEXT PRIMARY KEY,
  profile_json TEXT NOT NULL,              -- CharacterProfile (versioniert, siehe CONVERSATION_AND_CHARACTERS.md)
  profile_version INTEGER NOT NULL,
  age INTEGER NOT NULL CHECK (age >= 18),  -- doppelte Absicherung zur App-Validierung
  is_default INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL
);
CREATE TABLE personas (                    -- User Persona, nur vom Nutzer geschrieben
  id TEXT PRIMARY KEY, persona_json TEXT NOT NULL, updated_at INTEGER NOT NULL
);
CREATE TABLE personality_state (           -- begrenzte Entwicklung je Charakter
  character_id TEXT PRIMARY KEY REFERENCES characters(id) ON DELETE CASCADE,
  state_json TEXT NOT NULL, updated_at INTEGER NOT NULL
);
CREATE TABLE personality_changes (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  trait TEXT NOT NULL, old_value REAL, new_value REAL, reason_code TEXT, at INTEGER NOT NULL
);
CREATE TABLE mood_settings (
  character_id TEXT PRIMARY KEY REFERENCES characters(id) ON DELETE CASCADE,
  mood_style TEXT NOT NULL, updated_at INTEGER NOT NULL
);

-- Gespräche & Verzweigung ----------------------------------------------------
CREATE TABLE conversations (
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  persona_id TEXT REFERENCES personas(id) ON DELETE SET NULL,
  title TEXT, started_at INTEGER NOT NULL, ended_at INTEGER
);
CREATE TABLE branches (
  id TEXT PRIMARY KEY,
  conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
  parent_branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE,  -- NULL = Hauptverlauf
  fork_message_id TEXT,                     -- letzte übernommene Nachricht des Eltern-Branches
  kind TEXT NOT NULL CHECK (kind IN ('normal','companion','roleplay')),
  scene_json TEXT,                          -- Szenenkontext bei roleplay
  title TEXT, archived INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL
);
CREATE TABLE messages (
  id TEXT PRIMARY KEY,
  branch_id TEXT NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
  seq INTEGER NOT NULL,                     -- Reihenfolge innerhalb des Branches
  role TEXT NOT NULL CHECK (role IN ('user','vera','system')),
  text TEXT NOT NULL,
  emotion TEXT, expression TEXT, gesture TEXT, intimacy_level TEXT,
  audio_media_id TEXT,                      -- Voice Note (optional)
  exclude_from_memory INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL,
  UNIQUE (branch_id, seq)
);
CREATE VIRTUAL TABLE messages_fts USING fts5(text, content='messages', content_rowid='rowid', tokenize='unicode61 remove_diacritics 2');

-- Gedächtnis 2.0 (§15.8) ------------------------------------------------------
CREATE TABLE memories (
  id TEXT PRIMARY KEY,                                   -- memory_id
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  persona_id TEXT REFERENCES personas(id) ON DELETE SET NULL,   -- user_id / lokale Profilkennung
  memory_type TEXT NOT NULL CHECK (memory_type IN
    ('user_fact','user_preference','event','project','conversation_ref','character_knowledge','story_event')),
  content TEXT NOT NULL,
  origin TEXT NOT NULL CHECK (origin IN ('user_stated','roleplay_established','character_assumed','derived','unknown_or_conflicting')),
  confidence REAL NOT NULL CHECK (confidence BETWEEN 0 AND 1),
  sensitivity TEXT NOT NULL CHECK (sensitivity IN ('normal','sensitive')),
  is_user_confirmed INTEGER NOT NULL DEFAULT 0,
  status TEXT NOT NULL CHECK (status IN ('active','corrected','outdated','contradicted')),
  scope TEXT NOT NULL CHECK (scope IN ('global','branch')),
  branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE,     -- Pflicht bei scope='branch'
  source_conversation_id TEXT REFERENCES conversations(id) ON DELETE SET NULL,
  source_message_from TEXT, source_message_to TEXT,             -- Quellenbereich
  event_time INTEGER,
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, last_confirmed_at INTEGER,
  last_used_at INTEGER, use_count INTEGER NOT NULL DEFAULT 0,
  importance REAL NOT NULL DEFAULT 0.5,
  supersedes_id TEXT REFERENCES memories(id) ON DELETE SET NULL,
  content_hash TEXT NOT NULL,
  CHECK (scope = 'global' OR branch_id IS NOT NULL),
  CHECK (memory_type <> 'story_event' OR (scope = 'branch' AND origin = 'roleplay_established'))
);
CREATE INDEX idx_memories_char ON memories(character_id, status, memory_type);
CREATE VIRTUAL TABLE memories_fts USING fts5(content, content='memories', content_rowid='rowid', tokenize='unicode61 remove_diacritics 2');

CREATE TABLE memory_conflicts (                          -- Widersprüche werden markiert, nie still gemerged
  memory_a TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
  memory_b TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
  detected_at INTEGER NOT NULL, resolved INTEGER NOT NULL DEFAULT 0,
  PRIMARY KEY (memory_a, memory_b)
);

CREATE TABLE embeddings (
  owner_type TEXT NOT NULL CHECK (owner_type IN ('memory','summary','preference','message','media','belief','concern','thread')),
  owner_id TEXT NOT NULL, character_id TEXT NOT NULL,
  model_id TEXT NOT NULL, dim INTEGER NOT NULL, vector BLOB NOT NULL,
  PRIMARY KEY (owner_type, owner_id, model_id)
);

CREATE TABLE summaries (
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE,
  level INTEGER NOT NULL, content TEXT NOT NULL,
  period_start INTEGER, period_end INTEGER,
  needs_rebuild INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL
);
CREATE TABLE summary_sources (
  summary_id TEXT NOT NULL REFERENCES summaries(id) ON DELETE CASCADE,
  source_type TEXT NOT NULL CHECK (source_type IN ('message','memory','preference','summary')),
  source_id TEXT NOT NULL,
  PRIMARY KEY (summary_id, source_type, source_id)
);

-- Charakterdenken (§16, siehe CHARACTER_REASONING.md) -------------------------------
CREATE TABLE entities (                     -- Personen/Figuren, über die Annahmen bestehen
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK (kind IN ('user','person_mentioned','story_character','place','other')),
  name TEXT NOT NULL, aliases_json TEXT,
  scope TEXT NOT NULL CHECK (scope IN ('global','branch')),
  branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE
);
CREATE TABLE beliefs (
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  scope TEXT NOT NULL CHECK (scope IN ('global','branch')),
  branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE,
  subject_entity_id TEXT REFERENCES entities(id) ON DELETE CASCADE,
  about_memory_id TEXT REFERENCES memories(id) ON DELETE CASCADE,   -- Interpretation einer Erinnerung
  kind TEXT NOT NULL CHECK (kind IN ('opinion','assumption_about_other','interpretation','value_application')),
  content TEXT NOT NULL,
  strength REAL NOT NULL CHECK (strength BETWEEN 0 AND 1),
  origin TEXT NOT NULL CHECK (origin IN ('user_stated','roleplay_established','character_assumed','derived','unknown_or_conflicting')),
  status TEXT NOT NULL CHECK (status IN ('unchanged','shaken','changed','discarded')),
  is_core INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
  CHECK (scope = 'global' OR branch_id IS NOT NULL)
);
CREATE TABLE belief_revisions (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  belief_id TEXT NOT NULL REFERENCES beliefs(id) ON DELETE CASCADE,
  old_strength REAL, new_strength REAL, old_status TEXT, new_status TEXT,
  reason TEXT NOT NULL, message_id TEXT REFERENCES messages(id) ON DELETE SET NULL, at INTEGER NOT NULL
);
CREATE TABLE belief_evidence (
  belief_id TEXT NOT NULL REFERENCES beliefs(id) ON DELETE CASCADE,
  evidence_type TEXT NOT NULL CHECK (evidence_type IN ('message','memory')),
  evidence_id TEXT NOT NULL, direction TEXT NOT NULL CHECK (direction IN ('supports','contradicts')),
  PRIMARY KEY (belief_id, evidence_type, evidence_id)
);
CREATE TABLE concerns (                      -- Ziele, Wünsche, Ängste, innere Konflikte
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  scope TEXT NOT NULL CHECK (scope IN ('global','branch')),
  branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK (kind IN ('goal','desire','fear','value_tension','conflict')),
  content TEXT NOT NULL, intensity REAL NOT NULL CHECK (intensity BETWEEN 0 AND 1),
  status TEXT NOT NULL CHECK (status IN ('active','dormant','resolved')),
  related_entity_id TEXT REFERENCES entities(id) ON DELETE SET NULL,
  related_json TEXT,                         -- verknüpfte beliefs/concerns (bei conflict: genau zwei Pole)
  origin TEXT NOT NULL, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL
);
CREATE TABLE open_threads (
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  scope TEXT NOT NULL CHECK (scope IN ('global','branch')),
  branch_id TEXT REFERENCES branches(id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK (kind IN ('intention','expected_event','open_question','promise')),
  content TEXT NOT NULL, participants_json TEXT,
  story_time_label TEXT, story_order INTEGER,           -- Rollenspielzeit
  real_created_at INTEGER NOT NULL, due_hint TEXT,      -- Systemzeit, getrennt
  status TEXT NOT NULL CHECK (status IN ('open','started','done','changed','dropped')),
  outcome TEXT, affect TEXT,
  outcome_message_id TEXT REFERENCES messages(id) ON DELETE SET NULL,  -- Pflicht für 'done'
  origin TEXT NOT NULL,
  last_mentioned_at INTEGER, mention_count INTEGER NOT NULL DEFAULT 0,
  CHECK (status <> 'done' OR outcome_message_id IS NOT NULL)
);
CREATE TABLE mood_state (                    -- flüchtig: verfällt nach Ablaufzeit, nie Teil der Persönlichkeit
  character_id TEXT PRIMARY KEY REFERENCES characters(id) ON DELETE CASCADE,
  emotion TEXT NOT NULL, intensity REAL NOT NULL, expires_at INTEGER NOT NULL
);

-- Beziehung (§14) – getrennt vom Chatverlauf ----------------------------------
CREATE TABLE interaction_preferences (
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  category TEXT NOT NULL CHECK (category IN ('style','flirt_level','romantic_topics','blocked_topics','address','avatar_expressiveness','romance_enabled')),
  value_json TEXT NOT NULL,
  sensitivity TEXT NOT NULL CHECK (sensitivity IN ('normal','sensitive')),
  status TEXT NOT NULL CHECK (status IN ('proposed','confirmed')),
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL
);
CREATE TABLE boundaries (id TEXT PRIMARY KEY, character_id TEXT REFERENCES characters(id) ON DELETE CASCADE, kind TEXT NOT NULL CHECK (kind IN ('blocked_topic','stop_phrase','custom_rule')), value TEXT NOT NULL, created_at INTEGER NOT NULL);
CREATE TABLE consent_log (id INTEGER PRIMARY KEY AUTOINCREMENT, character_id TEXT NOT NULL, from_level TEXT NOT NULL, to_level TEXT NOT NULL, event TEXT NOT NULL, at INTEGER NOT NULL); -- ohne Inhalte

-- Medien (§15.10, §15.11) ---------------------------------------------------------
CREATE TABLE media (
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK (kind IN ('avatar_image','expression_image','scene_image','generated_image','voice_note','imported')),
  file_path TEXT NOT NULL,                  -- app-intern, verschlüsselt (siehe PRIVACY_AND_SECURITY.md)
  mime TEXT NOT NULL, size_bytes INTEGER NOT NULL, sha256 TEXT NOT NULL,
  expression TEXT, preset_id TEXT,          -- Zuordnung zu Ausdruck/Szenen-Preset
  generator_json TEXT,                      -- bei generated_image: Modell, Parameter (ohne Prompt-Inhalte im Log)
  favorite INTEGER NOT NULL DEFAULT 0,
  source_message_id TEXT REFERENCES messages(id) ON DELETE SET NULL,
  created_at INTEGER NOT NULL
);
CREATE TABLE media_tags (media_id TEXT NOT NULL REFERENCES media(id) ON DELETE CASCADE, tag TEXT NOT NULL, PRIMARY KEY (media_id, tag));
CREATE TABLE scene_presets (id TEXT PRIMARY KEY, character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE, preset_json TEXT NOT NULL); -- Outfit, Umgebung, Licht, erlaubte Pose

-- Proaktivität (§15.9) --------------------------------------------------------------
CREATE TABLE proactive_rules (
  id TEXT PRIMARY KEY,
  character_id TEXT NOT NULL REFERENCES characters(id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK (kind IN ('greeting','topic_reminder','scene_continuation')),
  enabled INTEGER NOT NULL DEFAULT 0,
  schedule_json TEXT NOT NULL, topic_memory_id TEXT REFERENCES memories(id) ON DELETE CASCADE
);
-- globale Grenzen (Ruhezeiten, Max./Tag) liegen in settings

-- Verwaltung ----------------------------------------------------------------------
CREATE TABLE models (id TEXT PRIMARY KEY, kind TEXT NOT NULL CHECK (kind IN ('llm','stt','tts','embedding','vad','imagegen')), name TEXT NOT NULL, file_path TEXT NOT NULL, sha256 TEXT NOT NULL, size_bytes INTEGER NOT NULL, license TEXT NOT NULL, installed_at INTEGER NOT NULL, active INTEGER NOT NULL DEFAULT 0);
CREATE TABLE resource_samples (id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, value REAL NOT NULL, unit TEXT NOT NULL, model_id TEXT, at INTEGER NOT NULL); -- für Ressourcenanzeige §15.12
CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL);
```

### Verlauf eines Branches lesen

Rekursiv: Nachrichten des Eltern-Branches bis einschließlich `fork_message_id` (nach `seq`), danach die eigenen Nachrichten. Umgesetzt als rekursive CTE und mit Tests für drei Ebenen Tiefe abgesichert.

## 4. Abruf (Ranking)

`score = 0,45·semantisch + 0,25·FTS(bm25 normiert) + 0,15·Wichtigkeit + 0,15·Aktualität(exp. Zerfall)` – Gewichte sind Startwerte und werden mit einem Abruf-Testset kalibriert. Filter: `character_id` = aktuelle Figur, `status='active'`, `scope='global'` oder `branch_id` ∈ Vorfahren des aktuellen Branches. Nicht bestätigte bzw. `inferred` Einträge werden im Prompt als „unsicher" markiert, `story_event` als „im Rollenspiel", und Einträge mit offenem Konflikt als „widersprüchlich, nachfragen".

## 5. Extraktion, Dubletten, Löschung

- Extraktion nach jedem Zug asynchron per LLM-Prompt mit festem JSON-Ausgabeformat → immer `is_user_confirmed=0`. Bestätigung durch ausdrückliche Nutzeraussage oder UI (setzt `last_confirmed_at`). In ROLEPLAY-Branches nur `story_event`.
- Korrektur: neue Erinnerung mit `supersedes_id`, alte → `status='corrected'`. Veraltung: zeitgebundene Einträge (`event_time`, `project`) → `outdated`.
- Widerspruch: semantisch ähnlicher Eintrag mit gegensätzlicher Aussage → `memory_conflicts` + beide `contradicted`, Nutzer klärt.
- Dubletten: `content_hash` (normalisiert) + Embedding-Ähnlichkeit > Schwellwert → Zusammenführen nur bei gleicher Aussage, sonst Konflikt.
- Löschung einer Figur, eines Branches, eines Gesprächs oder eines Mediums entfernt per Kaskade alle abhängigen Zeilen inkl. `embeddings` (über `owner_id`-Bereinigung im selben Repository-Aufruf), Dateien und Caches (PRD-14).
- **Löschung ist echt** (kein Soft-Delete für Nutzerinhalte): Zeile + FTS + Embeddings; `summaries` mit betroffenen `summary_sources` → `needs_rebuild=1` und werden vor der nächsten Nutzung neu erzeugt oder verworfen. Nach Löschung `PRAGMA secure_delete=ON` (SQLCipher) bzw. `VACUUM` im Wartungsjob.

## 6. Migrationen

Room-Schemaexport ins Repo (`memory/data/schemas/`), jede Version mit `Migration`-Klasse und `MigrationTestHelper`-Test; keine destruktiven Fallbacks (`fallbackToDestructiveMigration` verboten). Vor jeder Migration automatisches lokales Backup.

**Stand 2026-12-09:** Umgesetzt ist SQLCipher ohne Room (ADR-028), Migrationen in `core/memory/.../Schema.kt`, je Version getestet. v7 = Charaktereditor 2.0 (ADR-038): `character_traits(character_id, trait_key, trait_value JSON, source, enabled)`, `character_rules`, `character_versions`, Spalte `characters.preset_id`. v8 ist für das Beziehungssystem 2.0 vorgesehen, v9 ff. für den Erwachsenenbereich.

**v9 = Erwachsenenbereich 2.0 (ADR-040):**
- `character_adult_settings(character_id PK, enabled, max_mode, initiative, initiative_kinds, expression_keys, expression_text, scene_style JSON, learning_enabled, learning_auto_kinds, remember_default, updated_at)` – fehlt der Datensatz, ist der Bereich für die Figur aus.
- `character_adult_items(item_id PK, character_id, kind LIKE|DISLIKE|UNWANTED|HARD_LIMIT|ASK_FIRST|ALLOWED, category, label, terms, status ACTIVE|PROPOSED|REJECTED|REVOKED, source MANUAL|USER_CONFIRMED|LEARNED_AUTO|SCENE_TEMP, confidence, evidence_scenes, created_at, updated_at)`. CHECK: Grenzen nur `MANUAL`/`USER_CONFIRMED`; `LEARNED_AUTO` nur `LIKE`/`DISLIKE`.
- `adult_scenes(scene_id PK, character_id, conversation_id, status ACTIVE|PAUSED|ENDED, last_mode, ceiling, setting_text, participants, state_text, memory_consent NONE|SUMMARY, started_at, ended_at)`. CHECK: `state_text` nur bei `memory_consent = 'SUMMARY'`. Die Zustimmung selbst (Szenenrahmen) wird nie gespeichert.
- `messages` neu aufgebaut mit Stufe `EROTIC_ADULT` und Spalte `adult_scene_id` (Index `idx_msg_scene`); `memory_items_intimate.scene_id` (Index `idx_mii_scene`).
- Löschen einer Szene entfernt Nachrichten, Szenenerinnerungen (Suchindex über Trigger) und Lernbelege und schreibt einen Eintrag in `deletion_log`.
- Vor jeder Migration legt die App eine Kopie der Datenbankdatei an (`vera-unlesbar-vor-update-v<alt>.db`, nur die neueste bleibt).

**v10 (2026-12-09, ADR-045):** Rollensystem 3.1. `custom_relationship_roles` (eigene Rollen mit Eignungsklasse, `CHECK is_family = 0 OR adult_class = 'FAMILY'`), `relationship_edges` (Beziehungsnetz je Storyline `branch_id`, Knoten `user` oder Figuren-ID, gerichtet, `UNIQUE(branch_id, from_node, to_node)`), `relationship_events.edge_id` und `.other_character_id`. Kanten werden beim Löschen einer Figur in `ChatRepository.deleteCharacter` mitgelöscht.

**v11 (2026-12-09, ADR-040 Nachtrag):** Erwachsenenbereich 3.0. `character_adult_prefs(character_id, pref_key, rating LIKE|MAYBE|DISLIKE|HARD_LIMIT, weight 1–3, note ≤200, source MANUAL|USER_CONFIRMED, updated_at, UNIQUE(character_id, pref_key))` für die Bewertung der festen Katalogeinträge (`AdultCatalog`). Neutral = kein Datensatz. CHECK: `HARD_LIMIT` nur `MANUAL`. `character_adult_settings` bekommt `aftercare_enabled`, `ask_when_unsure`, `version` (zählt bei jedem Speichern hoch); `remember_default` steht für neue Figuren auf `NEVER`. `character_adult_items.pref_key` (frei, für spätere Zuordnung). Nachklang, Zustimmung und Probelauf werden nie gespeichert.

**v12 (2026-12-09, Szenario 1.0):** `scenarios(scenario_id, character_id → characters CASCADE, conversation_id UNIQUE → conversations CASCADE, scenario_type, status ACTIVE|PAUSED|ENDED|ARCHIVED, title ≤80, setting ≤300, tone ≤80, phase, location ≤120, situation ≤300, open_points JSON ≤5, summary ≤600, summary_version, summary_until_message, last_message_id, created_at, updated_at, started_at, ended_at)`; Teilindex: höchstens ein ACTIVE je Figur. Keine Nähe-Stufe, keine Zustimmung, keine Rolle. Ereignisse: `memory_items` (STORY_EVENT, SHARED_FICTION, ROLEPLAY, Schlüssel `szenario.<id>.…`) + `memory_relations` PART_OF_SCENE → Szenario; vom allgemeinen Abruf ausgeschlossen. Hauptgespräch und Chatübersicht ignorieren Treffen-Gespräche.

**v13 (2026-12-10, Chatverlauf 2.0, ADR-048):** `conversation_state(conversation_id PK → conversations CASCADE, topic_terms, topic_label ≤120, previous_terms, previous_label ≤120, open_user_question ≤120, open_character_question ≤120, last_intent, last_user_at, last_character_at, session_started_at, updated_at)`; `chat_events(event_id PK, character_id → characters CASCADE, conversation_id, branch_id, event_type APPOINTMENT|PLAN|NEWS|PROMISE_CHARACTER|OPEN_QUESTION|RECURRING_TOPIC, summary 1..200, terms, occurs_at, occurs_precision EXACT|DAY|WEEK|VAGUE|NONE, recorded_at, participants ≤120, source_message_id, origin USER_STATED|CHARACTER_STATED|FICTION|INFERRED, confidence 0..1, status OPEN|DONE|SUPERSEDED|DISCARDED, linked_event_id, last_mentioned_at, mention_count, updated_at)`; CHECK: INFERRED ≤ 0,6; occurs_at genau dann NULL, wenn VAGUE/NONE. Index `(character_id, status, occurs_at)`. Nur CREATE; „Verlauf leeren“ löscht den Zustand, offene Punkte bleiben (wie Gedächtnis).
