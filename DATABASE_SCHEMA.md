# DATABASE_SCHEMA.md – Gedächtnis- und Datenbankentwurf

Stand: 2026-12-08 · Phase 1 (Entwurf v1, nicht implementiert)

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

| Bereich (Auftrag §4.4) | Speicherung |
|---|---|
| Kurzzeit | nicht persistiert; letzte N `messages` + laufende Zusammenfassung |
| Episodisch | `memories(kind='episode')` mit Zeitbezug |
| Faktenwissen | `memories(kind='fact')` |
| Vorlieben | `memories(kind='preference')` (allgemein) · intime/Interaktions-Präferenzen **getrennt** in `interaction_preferences` (§14.4) |
| Gemeinsame fiktive Erlebnisse | `memories(kind='fiction')` |
| Zusammenfassungen | `summaries` + `summary_sources` |

Jede Erinnerung hat eine **Gewissheit**: `stated` (ausdrücklich gesagt), `inferred` (vermutet), `fictional` (innerhalb der Rolle) und einen **Status**: `proposed` (unbestätigt, wird nie als Tatsache in den Prompt gegeben), `confirmed`, `corrected`, `superseded`.

## 3. DDL-Entwurf (v1)

```sql
CREATE TABLE schema_info (version INTEGER NOT NULL, migrated_at INTEGER NOT NULL);

CREATE TABLE conversations (
  id TEXT PRIMARY KEY, started_at INTEGER NOT NULL, ended_at INTEGER,
  title TEXT, mode_max TEXT NOT NULL DEFAULT 'neutral'   -- höchster Modus der Sitzung (nur Info)
);

CREATE TABLE messages (
  id TEXT PRIMARY KEY,
  conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
  role TEXT NOT NULL CHECK (role IN ('user','vera','system')),
  text TEXT NOT NULL,
  emotion TEXT, expression TEXT, gesture TEXT, dialogue_mode TEXT,
  exclude_from_memory INTEGER NOT NULL DEFAULT 0,      -- z. B. romantische/sinnliche Modi
  created_at INTEGER NOT NULL
);
CREATE INDEX idx_messages_conv ON messages(conversation_id, created_at);
CREATE VIRTUAL TABLE messages_fts USING fts5(text, content='messages', content_rowid='rowid', tokenize='unicode61 remove_diacritics 2');

CREATE TABLE memories (
  id TEXT PRIMARY KEY,
  kind TEXT NOT NULL CHECK (kind IN ('episode','fact','preference','fiction')),
  content TEXT NOT NULL,
  certainty TEXT NOT NULL CHECK (certainty IN ('stated','inferred','fictional')),
  status TEXT NOT NULL CHECK (status IN ('proposed','confirmed','corrected','superseded')),
  importance REAL NOT NULL DEFAULT 0.5,                -- 0..1
  event_time INTEGER,                                  -- worauf sich die Erinnerung bezieht
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
  last_used_at INTEGER, use_count INTEGER NOT NULL DEFAULT 0,
  supersedes_id TEXT REFERENCES memories(id),
  content_hash TEXT NOT NULL                           -- Dubletten-Vorprüfung
);
CREATE VIRTUAL TABLE memories_fts USING fts5(content, content='memories', content_rowid='rowid', tokenize='unicode61 remove_diacritics 2');

CREATE TABLE memory_sources (                          -- Herkunft: aus welcher Nachricht
  memory_id TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
  message_id TEXT NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
  PRIMARY KEY (memory_id, message_id)
);

CREATE TABLE embeddings (
  owner_type TEXT NOT NULL CHECK (owner_type IN ('memory','summary','preference')),
  owner_id TEXT NOT NULL,
  model_id TEXT NOT NULL, dim INTEGER NOT NULL, vector BLOB NOT NULL,
  PRIMARY KEY (owner_type, owner_id, model_id)
);

CREATE TABLE summaries (
  id TEXT PRIMARY KEY, conversation_id TEXT REFERENCES conversations(id) ON DELETE CASCADE,
  level INTEGER NOT NULL,                              -- 0=Sitzung, 1=Woche, 2=Monat
  content TEXT NOT NULL, period_start INTEGER, period_end INTEGER,
  needs_rebuild INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL
);
CREATE TABLE summary_sources (                         -- für saubere Löschung
  summary_id TEXT NOT NULL REFERENCES summaries(id) ON DELETE CASCADE,
  source_type TEXT NOT NULL CHECK (source_type IN ('message','memory','preference','summary')),
  source_id TEXT NOT NULL,
  PRIMARY KEY (summary_id, source_type, source_id)
);

-- Persönlichkeit
CREATE TABLE personality_profile (id INTEGER PRIMARY KEY CHECK (id=1), profile_json TEXT NOT NULL, version INTEGER NOT NULL, updated_at INTEGER NOT NULL);
CREATE TABLE personality_state  (id INTEGER PRIMARY KEY CHECK (id=1), state_json TEXT NOT NULL, updated_at INTEGER NOT NULL);
CREATE TABLE personality_changes (id INTEGER PRIMARY KEY AUTOINCREMENT, trait TEXT NOT NULL, old_value REAL, new_value REAL, reason TEXT, at INTEGER NOT NULL);

-- Beziehung (Auftrag §14, getrennt vom Chatverlauf)
CREATE TABLE interaction_preferences (
  id TEXT PRIMARY KEY,
  category TEXT NOT NULL CHECK (category IN ('style','flirt_level','romantic_topics','blocked_topics','address','avatar_expressiveness','romance_enabled')),
  value_json TEXT NOT NULL,
  sensitivity TEXT NOT NULL CHECK (sensitivity IN ('normal','sensitive')),
  status TEXT NOT NULL CHECK (status IN ('proposed','confirmed')),
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL
);
CREATE TABLE boundaries (id TEXT PRIMARY KEY, kind TEXT NOT NULL CHECK (kind IN ('blocked_topic','stop_phrase','custom_rule')), value TEXT NOT NULL, created_at INTEGER NOT NULL);
CREATE TABLE consent_log (id INTEGER PRIMARY KEY AUTOINCREMENT, from_mode TEXT NOT NULL, to_mode TEXT NOT NULL, event TEXT NOT NULL, at INTEGER NOT NULL); -- ohne Inhalte

-- Verwaltung
CREATE TABLE models (id TEXT PRIMARY KEY, kind TEXT NOT NULL CHECK (kind IN ('llm','stt','tts','embedding','vad')), name TEXT NOT NULL, file_path TEXT NOT NULL, sha256 TEXT NOT NULL, size_bytes INTEGER NOT NULL, license TEXT NOT NULL, installed_at INTEGER NOT NULL, active INTEGER NOT NULL DEFAULT 0);
CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL);
```

## 4. Abruf (Ranking)

`score = 0,45·semantisch + 0,25·FTS(bm25 normiert) + 0,15·Wichtigkeit + 0,15·Aktualität(exp. Zerfall)` – Gewichte sind Startwerte und werden mit einem Abruf-Testset kalibriert. Nur `status IN ('confirmed','proposed')`; `proposed`/`inferred` werden im Prompt ausdrücklich als „unsicher" markiert, `fictional` als „im Rollenspiel".

## 5. Extraktion, Dubletten, Löschung

- Extraktion nach jedem Zug asynchron per LLM-Prompt mit festem JSON-Ausgabeformat → immer `status='proposed'`. Bestätigung durch ausdrückliche Nutzeraussage oder UI.
- Dubletten: `content_hash` (normalisiert) + Embedding-Ähnlichkeit > Schwellwert → Zusammenführen/`superseded`.
- **Löschung ist echt** (kein Soft-Delete für Nutzerinhalte): Zeile + FTS + Embeddings; `summaries` mit betroffenen `summary_sources` → `needs_rebuild=1` und werden vor der nächsten Nutzung neu erzeugt oder verworfen. Nach Löschung `PRAGMA secure_delete=ON` (SQLCipher) bzw. `VACUUM` im Wartungsjob.

## 6. Migrationen

Room-Schemaexport ins Repo (`memory/data/schemas/`), jede Version mit `Migration`-Klasse und `MigrationTestHelper`-Test; keine destruktiven Fallbacks (`fallbackToDestructiveMigration` verboten). Vor jeder Migration automatisches lokales Backup.
