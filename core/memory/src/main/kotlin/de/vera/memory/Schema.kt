package de.vera.memory

/**
 * Datenbankschema mit Migrationen (Phase A §5, ADR-026). Version steht in `PRAGMA user_version`.
 * Regeln: nur vorwärts, kein zerstörender Rückfall, jede Migration in einer Transaktion.
 *
 * FTS5-Tabellen indexieren `search_text` (normalisiert: klein, ß→ss, siehe [TextNormalizer]).
 * Umlaute faltet der Tokenizer (`remove_diacritics 2`).
 */
object Schema {
    const val VERSION = 13

    private val V1 = listOf(
        """CREATE TABLE characters (
            character_id TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            description TEXT NOT NULL,
            user_address TEXT,
            avatar_file TEXT,
            age INTEGER CHECK (age IS NULL OR age >= 18),
            sort_order INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )""",
        """CREATE TABLE conversations (
            conversation_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            kind TEXT NOT NULL CHECK (kind IN ('NORMAL','COMPANION','ROLEPLAY')),
            scene TEXT NOT NULL DEFAULT '',
            window_start INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )""",
        "CREATE INDEX idx_conv_char ON conversations(character_id, updated_at)",
        """CREATE TABLE messages (
            id INTEGER PRIMARY KEY,
            message_id TEXT NOT NULL UNIQUE,
            conversation_id TEXT NOT NULL REFERENCES conversations(conversation_id) ON DELETE CASCADE,
            role TEXT NOT NULL CHECK (role IN ('USER','ASSISTANT')),
            text TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )""",
        "CREATE INDEX idx_msg_conv ON messages(conversation_id, id)",
        memoryTable("memory_items", intimate = false),
        "CREATE INDEX idx_mi_retrieval ON memory_items(character_id, status, scope, memory_type)",
        "CREATE INDEX idx_mi_key ON memory_items(character_id, normalized_key, status)",
        memoryTable("memory_items_intimate", intimate = true),
        "CREATE INDEX idx_mii_char ON memory_items_intimate(character_id, status)",
        """CREATE TABLE memory_relations (
            relation_id TEXT PRIMARY KEY,
            from_type TEXT NOT NULL, from_id TEXT NOT NULL,
            to_type TEXT NOT NULL, to_id TEXT NOT NULL,
            relation_type TEXT NOT NULL CHECK (relation_type IN ('CORRECTED_BY','LED_TO','BASED_ON','PART_OF_SCENE','REPLACED_BY','RESULT_OF')),
            created_at INTEGER NOT NULL
        )""",
        "CREATE INDEX idx_rel_from ON memory_relations(from_id)",
        "CREATE INDEX idx_rel_to ON memory_relations(to_id)",
        """CREATE TABLE memory_corrections (
            correction_id TEXT PRIMARY KEY,
            old_memory_id TEXT,
            new_memory_id TEXT NOT NULL REFERENCES memory_items(memory_id) ON DELETE CASCADE,
            old_content_hash TEXT,
            source_message_id TEXT,
            reason TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )""",
        // Löschprotokoll ohne Inhalte (E2): nur was, wie viele, wann.
        """CREATE TABLE deletion_log (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            object_type TEXT NOT NULL,
            object_count INTEGER NOT NULL,
            at INTEGER NOT NULL
        )""",
    ) + fts("memory_items") + fts("memory_items_intimate")

    private fun memoryTable(name: String, intimate: Boolean): String {
        val scope = if (intimate) "scope TEXT NOT NULL CHECK (scope = 'INTIMATE_FICTION')"
        else "scope TEXT NOT NULL CHECK (scope IN ('USER_REAL','CHARACTER','SHARED_FICTION','BRANCH'))"
        val sensitivity = if (intimate) "sensitivity TEXT NOT NULL CHECK (sensitivity = 'INTIMATE_FICTION')"
        else "sensitivity TEXT NOT NULL CHECK (sensitivity IN ('NORMAL','PERSONAL'))"
        val extraChecks = if (intimate) "" else """,
            CHECK (scope <> 'USER_REAL' OR source_type IN ('USER_EXPLICIT','USER_CORRECTION')),
            CHECK (memory_type <> 'STORY_EVENT' OR scope IN ('SHARED_FICTION','BRANCH')),
            CHECK (source_type <> 'MODEL_INFERENCE' OR confirmation_status <> 'CONFIRMED' OR origin = 'user_stated')"""
        return """CREATE TABLE $name (
            id INTEGER PRIMARY KEY,
            memory_id TEXT NOT NULL UNIQUE,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            memory_type TEXT NOT NULL CHECK (memory_type IN ('FACT','PREFERENCE','EPISODE','STORY_EVENT','REFERENCE','SCENE')),
            $scope,
            content TEXT NOT NULL CHECK (length(content) BETWEEN 1 AND 500),
            search_text TEXT NOT NULL,
            normalized_key TEXT NOT NULL,
            source_type TEXT NOT NULL CHECK (source_type IN ('USER_EXPLICIT','USER_CORRECTION','ROLEPLAY','MODEL_INFERENCE','SYSTEM_EVENT')),
            origin TEXT NOT NULL CHECK (origin IN ('user_stated','roleplay_established','character_assumed','derived','unknown_or_conflicting')),
            source_conversation_id TEXT,
            source_message_id TEXT,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            confidence REAL NOT NULL CHECK (confidence BETWEEN 0 AND 1),
            confirmation_status TEXT NOT NULL CHECK (confirmation_status IN ('CONFIRMED','UNCONFIRMED','DISPUTED')),
            $sensitivity,
            importance REAL NOT NULL DEFAULT 0.5 CHECK (importance BETWEEN 0 AND 1),
            last_retrieved_at INTEGER,
            retrieval_count INTEGER NOT NULL DEFAULT 0,
            status TEXT NOT NULL CHECK (status IN ('ACTIVE','SUPERSEDED','ARCHIVED'))$extraChecks
        )"""
    }

    private fun fts(table: String) = listOf(
        "CREATE VIRTUAL TABLE ${table}_fts USING fts5(search_text, content='$table', content_rowid='id', tokenize='unicode61 remove_diacritics 2')",
        "CREATE TRIGGER ${table}_ai AFTER INSERT ON $table BEGIN INSERT INTO ${table}_fts(rowid, search_text) VALUES (new.id, new.search_text); END",
        "CREATE TRIGGER ${table}_ad AFTER DELETE ON $table BEGIN INSERT INTO ${table}_fts(${table}_fts, rowid, search_text) VALUES ('delete', old.id, old.search_text); END",
        "CREATE TRIGGER ${table}_au AFTER UPDATE OF search_text ON $table BEGIN " +
            "INSERT INTO ${table}_fts(${table}_fts, rowid, search_text) VALUES ('delete', old.id, old.search_text); " +
            "INSERT INTO ${table}_fts(rowid, search_text) VALUES (new.id, new.search_text); END",
    )

    /** Migrationen nach Zielversion. Neue Versionen nur anhängen, nie ändern. */
    /**
     * v2: Nähe-Stufe je Nachricht. Nach einem App-Neustart beginnt der Modus immer bei NORMAL (§19.4);
     * steht im Verlauf noch eine gesteigerte Szene, gilt dann die Nachwirkung eines Stopps (AFTER_STOP).
     */
    private val V2 = listOf(
        "ALTER TABLE messages ADD COLUMN intimacy TEXT NOT NULL DEFAULT 'NORMAL' CHECK (intimacy IN ('NORMAL','ROMANTIC','SENSUAL','ADULT_INTIMATE_TEXT','PAUSED','STOPPED'))",
        // Rückmeldungen zum Ton (👍/👎), aus denen der Charakter seinen Stil lernt (Wunsch Patrick 2026-12-08).
        """CREATE TABLE style_feedback (
            id INTEGER PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            message_id TEXT NOT NULL UNIQUE,
            rating INTEGER NOT NULL CHECK (rating IN (-1, 1)),
            reason TEXT NOT NULL CHECK (reason IN ('GOOD','MACHINE','COLD','TOO_LONG','TOO_SHORT','TOO_MANY_QUESTIONS','OTHER')),
            excerpt TEXT CHECK (excerpt IS NULL OR length(excerpt) <= 400),
            created_at INTEGER NOT NULL
        )""",
        "CREATE INDEX idx_style_char ON style_feedback(character_id, created_at)",
    )

    /** v3: Beziehung je Charakter (docs/BEZIEHUNGSSYSTEM.md). Keine Zustimmung, nur der Beziehungsstand. */
    private val V3 = listOf(
        """CREATE TABLE relationship_state (
            character_id TEXT PRIMARY KEY REFERENCES characters(character_id) ON DELETE CASCADE,
            stage TEXT NOT NULL CHECK (stage IN ('STRANGERS','ACQUAINTANCES','FRIENDS','CLOSE_FRIENDS','IN_LOVE','PARTNERS')),
            familiarity INTEGER NOT NULL CHECK (familiarity BETWEEN 0 AND 100),
            trust INTEGER NOT NULL CHECK (trust BETWEEN 0 AND 100),
            affection INTEGER NOT NULL CHECK (affection BETWEEN 0 AND 100),
            conversation_days INTEGER NOT NULL DEFAULT 0,
            last_day TEXT,
            gained_today INTEGER NOT NULL DEFAULT 0,
            proposed TEXT,
            quiet_until TEXT,
            updated_at INTEGER NOT NULL
        )""",
    )

    /**
     * v4: eigene Stimmung je Charakter (Vorschlag 4) und Gesprächstagebuch (Vorschlag 3). Das Tagebuch enthält nur
     * Zusammenfassungen normaler Gespräche, nie Inhalte intimer Szenen (storeIntimateEpisodes bleibt aus).
     */
    private val V4 = listOf(
        """CREATE TABLE character_mood (
            character_id TEXT PRIMARY KEY REFERENCES characters(character_id) ON DELETE CASCADE,
            mood TEXT NOT NULL,
            base TEXT NOT NULL,
            day TEXT,
            until INTEGER,
            updated_at INTEGER NOT NULL
        )""",
        """CREATE TABLE diary_entries (
            id INTEGER PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            conversation_id TEXT,
            day TEXT NOT NULL,
            summary TEXT NOT NULL CHECK (length(summary) BETWEEN 1 AND 1200),
            search_text TEXT NOT NULL,
            covered_until_message TEXT,
            created_at INTEGER NOT NULL
        )""",
        "CREATE INDEX idx_diary_char ON diary_entries(character_id, created_at)",
    ) + fts("diary_entries")

    /** v5: Steckbrief je Charakter (Aussehen, Herkunft, Beruf, Hobbys, wie ihr euch kennt), Wunsch Patrick 2026-12-09. */
    private val V5 = listOf("appearance", "origin", "job", "hobbies", "backstory").map { "ALTER TABLE characters ADD COLUMN $it TEXT" }

    /**
     * v6: 12 statt 6 Beziehungsstufen (2026-12-09). Die CHECK-Bedingung auf `stage` kannte nur die alten sechs Namen,
     * SQLite kann sie nicht ändern: Tabelle neu anlegen und Daten übernehmen. Test: jede Stufe lässt sich speichern.
     */
    private val V6 = listOf(
        """CREATE TABLE relationship_state_v6 (
            character_id TEXT PRIMARY KEY REFERENCES characters(character_id) ON DELETE CASCADE,
            stage TEXT NOT NULL CHECK (stage IN ('STRANGERS','FIRST_CONTACT','ACQUAINTANCES','BUDDIES','FRIENDS','GOOD_FRIENDS',
                'CLOSE_FRIENDS','SPARKS','IN_LOVE','DATING','PARTNERS','SOULMATES')),
            familiarity INTEGER NOT NULL CHECK (familiarity BETWEEN 0 AND 100),
            trust INTEGER NOT NULL CHECK (trust BETWEEN 0 AND 100),
            affection INTEGER NOT NULL CHECK (affection BETWEEN 0 AND 100),
            conversation_days INTEGER NOT NULL DEFAULT 0,
            last_day TEXT,
            gained_today INTEGER NOT NULL DEFAULT 0,
            proposed TEXT,
            quiet_until TEXT,
            updated_at INTEGER NOT NULL
        )""",
        """INSERT INTO relationship_state_v6(character_id, stage, familiarity, trust, affection, conversation_days, last_day, gained_today, proposed, quiet_until, updated_at)
           SELECT character_id, stage, familiarity, trust, affection, conversation_days, last_day, gained_today, proposed, quiet_until, updated_at FROM relationship_state""",
        "DROP TABLE relationship_state",
        "ALTER TABLE relationship_state_v6 RENAME TO relationship_state",
    )

    /**
     * v7: Charaktereditor 2.0 (docs/CHARAKTEREDITOR_PHASE_A.md §6.1, freigegeben 2026-12-09). Drei Tabellen statt der sechs
     * im Auftrag: Eigenschaften (auch Vorlieben und figurenbezogene Grenzen), Wenn-Dann-Regeln, gespeicherte Versionen.
     * Vorlagen liegen in der App (de.vera.character.Presets), nicht in der Datenbank.
     */
    private val V7 = listOf(
        "ALTER TABLE characters ADD COLUMN preset_id TEXT",
        """CREATE TABLE character_traits (
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            trait_key TEXT NOT NULL,
            trait_value TEXT NOT NULL,
            source TEXT NOT NULL CHECK (source IN ('PRESET','USER')),
            enabled INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0, 1)),
            updated_at INTEGER NOT NULL,
            PRIMARY KEY (character_id, trait_key)
        )""",
        """CREATE TABLE character_rules (
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            rule_id TEXT NOT NULL,
            trigger_text TEXT NOT NULL CHECK (length(trigger_text) BETWEEN 1 AND 200),
            behavior TEXT NOT NULL CHECK (length(behavior) BETWEEN 1 AND 200),
            frequency TEXT NOT NULL CHECK (frequency IN ('SOMETIMES','USUALLY','ALWAYS')),
            exceptions TEXT NOT NULL DEFAULT '' CHECK (length(exceptions) <= 200),
            priority INTEGER NOT NULL CHECK (priority BETWEEN 1 AND 5),
            source TEXT NOT NULL CHECK (source IN ('PRESET','USER')),
            enabled INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0, 1)),
            sort_order INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            PRIMARY KEY (character_id, rule_id)
        )""",
        """CREATE TABLE character_versions (
            id INTEGER PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            created_at INTEGER NOT NULL,
            label TEXT NOT NULL,
            snapshot TEXT NOT NULL
        )""",
        "CREATE INDEX idx_character_versions ON character_versions(character_id, created_at)",
    )

    /**
     * v8: Beziehungssystem 2.0 (docs/BEZIEHUNGSSYSTEM_2_PHASE1.md §6, ADR-037/ADR-041). Alle Tabellen hängen an
     * Charakter **und** Story-Branch (`branch_id`, '' = Hauptgeschichte), damit nichts vermischt wird (Test L).
     * Die Timeline ist keine eigene Tabelle, sondern `relationship_events` mit Wichtigkeit ≥ 2 und Status ACCEPTED.
     * Alte Werte aus `relationship_state` übernimmt [RelationshipStore] beim ersten Laden (Logik in Kotlin, getestet).
     */
    private val V8 = listOf(
        """CREATE TABLE relationship_profiles (
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            kind TEXT NOT NULL CHECK (kind IN ('FRIENDSHIP','ROMANCE','COUPLE')),
            phase TEXT NOT NULL CHECK (phase IN ('GETTING_TO_KNOW','BECOMING_FAMILIAR','BUILDING_TRUST','EMOTIONAL_CLOSENESS','ESTABLISHED','LONG_HISTORY')),
            phase_since_day INTEGER NOT NULL DEFAULT 0,
            conversation_days INTEGER NOT NULL DEFAULT 0,
            last_day TEXT,
            gained_today TEXT NOT NULL DEFAULT '',
            proposed_kind TEXT,
            kind_quiet_until TEXT,
            baseline TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            version INTEGER NOT NULL DEFAULT 1,
            PRIMARY KEY (character_id, branch_id)
        )""",
        """CREATE TABLE relationship_dimensions (
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            dimension_key TEXT NOT NULL,
            value INTEGER NOT NULL CHECK (value BETWEEN 0 AND 100 AND value % 5 = 0),
            confidence TEXT NOT NULL CHECK (confidence IN ('LOW','MEDIUM','HIGH')),
            last_changed_at INTEGER,
            change_reason_event_id TEXT,
            PRIMARY KEY (character_id, branch_id, dimension_key)
        )""",
        """CREATE TABLE relationship_events (
            event_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            event_type TEXT NOT NULL,
            source TEXT NOT NULL CHECK (source IN ('RULE','MODEL','USER')),
            source_conversation_id TEXT,
            source_message_id TEXT NOT NULL,
            scene_id TEXT,
            description TEXT NOT NULL DEFAULT '' CHECK (length(description) <= 200),
            importance INTEGER NOT NULL CHECK (importance BETWEEN 1 AND 3),
            created_at INTEGER NOT NULL,
            validation_status TEXT NOT NULL CHECK (validation_status IN ('ACCEPTED','PENDING_CONFIRMATION','CORRECTED','DELETED'))
        )""",
        "CREATE INDEX idx_rel_events ON relationship_events(character_id, branch_id, created_at)",
        """CREATE TABLE emotional_states (
            emotion_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            emotion_type TEXT NOT NULL,
            intensity INTEGER NOT NULL CHECK (intensity BETWEEN 1 AND 3),
            trigger_event_id TEXT NOT NULL,
            started_at INTEGER NOT NULL,
            last_updated_at INTEGER NOT NULL,
            decay_hours INTEGER,
            decay_conflict_id TEXT,
            confidence TEXT NOT NULL,
            is_resolved INTEGER NOT NULL DEFAULT 0 CHECK (is_resolved IN (0, 1)),
            CHECK ((decay_hours IS NULL) <> (decay_conflict_id IS NULL))
        )""",
        "CREATE INDEX idx_emotions ON emotional_states(character_id, branch_id)",
        """CREATE TABLE relationship_conflicts (
            conflict_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            trigger_event_id TEXT NOT NULL,
            description TEXT NOT NULL,
            severity INTEGER NOT NULL CHECK (severity BETWEEN 1 AND 3),
            affected_dimensions TEXT NOT NULL,
            status TEXT NOT NULL CHECK (status IN ('OPEN','ACKNOWLEDGED','DISCUSSING','REPAIR_IN_PROGRESS','RESOLVED','CLOSED_WITHOUT_RESOLUTION')),
            resolution TEXT,
            opened_at INTEGER NOT NULL,
            last_discussed_at INTEGER NOT NULL,
            resolved_at INTEGER,
            last_step_message_id TEXT
        )""",
        "CREATE INDEX idx_conflicts ON relationship_conflicts(character_id, branch_id, status)",
        """CREATE TABLE relationship_rituals (
            ritual_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            title TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 80),
            description TEXT NOT NULL DEFAULT '' CHECK (length(description) <= 200),
            source_event_id TEXT,
            frequency TEXT NOT NULL CHECK (frequency IN ('RARELY','SOMETIMES','OFTEN')),
            enabled INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0, 1)),
            created_at INTEGER NOT NULL
        )""",
        """CREATE TABLE relationship_threads (
            thread_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            kind TEXT NOT NULL CHECK (kind IN ('PROMISE','TOPIC')),
            description TEXT NOT NULL,
            source_event_id TEXT NOT NULL,
            opened_at INTEGER NOT NULL,
            status TEXT NOT NULL CHECK (status IN ('OPEN','DONE','DROPPED'))
        )""",
        """CREATE TABLE relationship_preferences (
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            branch_id TEXT NOT NULL DEFAULT '',
            preference_key TEXT NOT NULL,
            preference_value TEXT NOT NULL CHECK (length(preference_value) <= 200),
            source TEXT NOT NULL CHECK (source IN ('RULE','MODEL','USER')),
            confirmed INTEGER NOT NULL DEFAULT 0 CHECK (confirmed IN (0, 1)),
            sensitive INTEGER NOT NULL DEFAULT 0 CHECK (sensitive IN (0, 1)),
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            PRIMARY KEY (character_id, branch_id, preference_key)
        )""",
    )

    /**
     * v9: Erwachsenenbereich pro Charakter (Adult Interaction System 2.0, docs/ERWACHSENENBEREICH_PHASE_B.md §4, ADR-040).
     * Drei neue Tabellen (Einstellungen je Figur, Vorlieben und Grenzen, Szenen), Szenenbezug für intime Erinnerungen
     * und Nachrichten, neue Stufe EROTIC_ADULT. Fehlende Zeile in character_adult_settings = Bereich aus.
     * Die Spalte messages.intimacy hat einen CHECK, der sich in SQLite nicht ändern lässt: Tabelle wird neu aufgebaut.
     */
    private val V9 = listOf(
        """CREATE TABLE character_adult_settings (
            character_id TEXT PRIMARY KEY REFERENCES characters(character_id) ON DELETE CASCADE,
            enabled INTEGER NOT NULL DEFAULT 0 CHECK (enabled IN (0,1)),
            max_mode TEXT NOT NULL DEFAULT 'ROMANTIC' CHECK (max_mode IN ('ROMANTIC','SENSUAL','EROTIC_ADULT','ADULT_INTIMATE_TEXT')),
            initiative TEXT NOT NULL DEFAULT 'OFF' CHECK (initiative IN ('OFF','RARE','SOMETIMES','OFTEN')),
            initiative_kinds TEXT NOT NULL DEFAULT '',
            expression_text TEXT NOT NULL DEFAULT '' CHECK (length(expression_text) <= 400),
            expression_keys TEXT NOT NULL DEFAULT '',
            scene_style TEXT NOT NULL DEFAULT '{}',
            learning_enabled INTEGER NOT NULL DEFAULT 0 CHECK (learning_enabled IN (0,1)),
            learning_auto_kinds TEXT NOT NULL DEFAULT '',
            remember_default TEXT NOT NULL DEFAULT 'ASK' CHECK (remember_default IN ('ASK','NEVER')),
            updated_at INTEGER NOT NULL
        )""",
        """CREATE TABLE character_adult_items (
            id INTEGER PRIMARY KEY,
            item_id TEXT NOT NULL UNIQUE,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            kind TEXT NOT NULL CHECK (kind IN ('LIKE','DISLIKE','UNWANTED','HARD_LIMIT','ASK_FIRST','ALLOWED')),
            category TEXT NOT NULL,
            label TEXT NOT NULL CHECK (length(label) BETWEEN 1 AND 80),
            terms TEXT NOT NULL DEFAULT '' CHECK (length(terms) <= 300),
            scope TEXT NOT NULL DEFAULT 'ALWAYS' CHECK (scope IN ('ALWAYS','SITUATIONAL')),
            condition_text TEXT NOT NULL DEFAULT '' CHECK (length(condition_text) <= 200),
            status TEXT NOT NULL CHECK (status IN ('ACTIVE','PROPOSED','REJECTED','REVOKED')),
            source TEXT NOT NULL CHECK (source IN ('MANUAL','USER_CONFIRMED','LEARNED_AUTO','SCENE_TEMP')),
            confidence REAL NOT NULL DEFAULT 1 CHECK (confidence BETWEEN 0 AND 1),
            evidence_count INTEGER NOT NULL DEFAULT 0,
            evidence_scenes TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            CHECK (kind NOT IN ('HARD_LIMIT','UNWANTED','ASK_FIRST','ALLOWED') OR source IN ('MANUAL','USER_CONFIRMED')),
            CHECK (source <> 'LEARNED_AUTO' OR kind IN ('LIKE','DISLIKE'))
        )""",
        "CREATE INDEX idx_cai_char ON character_adult_items(character_id, kind, status)",
        """CREATE TABLE adult_scenes (
            id INTEGER PRIMARY KEY,
            scene_id TEXT NOT NULL UNIQUE,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            conversation_id TEXT REFERENCES conversations(conversation_id) ON DELETE SET NULL,
            status TEXT NOT NULL CHECK (status IN ('ACTIVE','PAUSED','ENDED')),
            last_mode TEXT NOT NULL,
            ceiling TEXT NOT NULL CHECK (ceiling IN ('ROMANTIC','SENSUAL','EROTIC_ADULT','ADULT_INTIMATE_TEXT')),
            setting_text TEXT NOT NULL DEFAULT '' CHECK (length(setting_text) <= 300),
            participants TEXT NOT NULL,
            state_text TEXT NOT NULL DEFAULT '' CHECK (length(state_text) <= 500),
            memory_consent TEXT NOT NULL DEFAULT 'NONE' CHECK (memory_consent IN ('NONE','SUMMARY')),
            started_at INTEGER NOT NULL,
            ended_at INTEGER,
            CHECK (memory_consent = 'SUMMARY' OR state_text = '')
        )""",
        "CREATE INDEX idx_as_char ON adult_scenes(character_id, started_at)",
        "ALTER TABLE memory_items_intimate ADD COLUMN scene_id TEXT",
        "CREATE INDEX idx_mii_scene ON memory_items_intimate(scene_id)",
        """CREATE TABLE messages_v9 (
            id INTEGER PRIMARY KEY,
            message_id TEXT NOT NULL UNIQUE,
            conversation_id TEXT NOT NULL REFERENCES conversations(conversation_id) ON DELETE CASCADE,
            role TEXT NOT NULL CHECK (role IN ('USER','ASSISTANT')),
            text TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            intimacy TEXT NOT NULL DEFAULT 'NORMAL' CHECK (intimacy IN ('NORMAL','ROMANTIC','SENSUAL','EROTIC_ADULT','ADULT_INTIMATE_TEXT','PAUSED','STOPPED')),
            adult_scene_id TEXT
        )""",
        "INSERT INTO messages_v9(id, message_id, conversation_id, role, text, created_at, intimacy) SELECT id, message_id, conversation_id, role, text, created_at, intimacy FROM messages",
        "DROP TABLE messages",
        "ALTER TABLE messages_v9 RENAME TO messages",
        "CREATE INDEX idx_msg_conv ON messages(conversation_id, id)",
        "CREATE INDEX idx_msg_scene ON messages(adult_scene_id)",
    )

    /**
     * v10: Rollen- und Beziehungssystem 3.1 (docs/ROLLENSYSTEM_3_1_PHASE_A_B.md §B3). Feste Rollen liegen im Code
     * (`RoleCatalog`), hier nur eigene Rollen und die Kanten des Beziehungsnetzes je Storyline. Die Familienkennzeichnung
     * ist per CHECK an die Klasse gebunden; beim Lesen wird trotzdem neu eingestuft, die strengere Klasse gewinnt.
     */
    private val V10 = listOf(
        """CREATE TABLE custom_relationship_roles (
            role_id TEXT PRIMARY KEY CHECK (role_id LIKE 'custom.%'),
            name TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 60),
            category TEXT NOT NULL CHECK (category IN ('WOHNEN','FAMILIE','FREUNDSCHAFT','ARBEIT','BILDUNG','PARTNERSCHAFT','ALLTAG','FANTASIE')),
            description TEXT NOT NULL DEFAULT '' CHECK (length(description) <= 300),
            aliases TEXT NOT NULL DEFAULT '' CHECK (length(aliases) <= 200),
            expectations TEXT NOT NULL DEFAULT '' CHECK (length(expectations) <= 300),
            comm_style TEXT NOT NULL DEFAULT '' CHECK (length(comm_style) <= 200),
            social_distance TEXT NOT NULL DEFAULT 'MITTEL' CHECK (social_distance IN ('NAH','MITTEL','FERN')),
            history_hint TEXT NOT NULL DEFAULT '' CHECK (length(history_hint) <= 300),
            is_family INTEGER NOT NULL CHECK (is_family IN (0,1)),
            is_professional INTEGER NOT NULL CHECK (is_professional IN (0,1)),
            adult_class TEXT NOT NULL CHECK (adult_class IN ('FAMILY','MINOR_CONTEXT','UNCLEAR','POWER_REVIEW','ELIGIBLE')),
            active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0,1)),
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            CHECK (is_family = 0 OR adult_class = 'FAMILY'),
            CHECK (category <> 'FAMILIE' OR is_family = 1)
        )""",
        """CREATE TABLE relationship_edges (
            edge_id TEXT PRIMARY KEY,
            branch_id TEXT NOT NULL DEFAULT '',
            from_node TEXT NOT NULL,
            to_node TEXT NOT NULL,
            role_id TEXT NOT NULL,
            label TEXT NOT NULL DEFAULT '' CHECK (length(label) <= 80),
            description TEXT NOT NULL DEFAULT '' CHECK (length(description) <= 300),
            status TEXT NOT NULL DEFAULT 'AKTIV' CHECK (status IN ('AKTIV','FRUEHER','ENTFREMDET','GETRENNT')),
            since_text TEXT NOT NULL DEFAULT '' CHECK (length(since_text) <= 80),
            contact_frequency TEXT NOT NULL DEFAULT 'UNBEKANNT' CHECK (contact_frequency IN ('UNBEKANNT','TAEGLICH','WOECHENTLICH','MONATLICH','SELTEN')),
            closeness TEXT NOT NULL DEFAULT 'UNBEKANNT' CHECK (closeness IN ('UNBEKANNT','GERING','MITTEL','HOCH')),
            trust TEXT NOT NULL DEFAULT 'UNBEKANNT' CHECK (trust IN ('UNBEKANNT','GERING','MITTEL','HOCH')),
            comm_style TEXT NOT NULL DEFAULT '' CHECK (length(comm_style) <= 200),
            shared_history TEXT NOT NULL DEFAULT '' CHECK (length(shared_history) <= 500),
            boundaries TEXT NOT NULL DEFAULT '' CHECK (length(boundaries) <= 300),
            power_ack INTEGER NOT NULL DEFAULT 0 CHECK (power_ack IN (0,1)),
            open_questions TEXT NOT NULL DEFAULT '' CHECK (length(open_questions) <= 300),
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            version INTEGER NOT NULL DEFAULT 1,
            CHECK (from_node <> to_node),
            UNIQUE (branch_id, from_node, to_node)
        )""",
        "CREATE INDEX idx_edges_to ON relationship_edges(branch_id, to_node)",
        "ALTER TABLE relationship_events ADD COLUMN edge_id TEXT",
        "ALTER TABLE relationship_events ADD COLUMN other_character_id TEXT",
    )

    /**
     * v11: Erwachsenenbereich 3.0 (docs/ERWACHSENENBEREICH_3_PHASE_A_B.md §5). Bewertungen zum Präferenzkatalog je Figur
     * (Katalog im Code, `AdultCatalog`). Neutral = keine Zeile. Harte Grenzen nur von Hand, Lernen schreibt nie direkt hierher.
     */
    private val V11 = listOf(
        """CREATE TABLE character_adult_prefs (
            id INTEGER PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            pref_key TEXT NOT NULL CHECK (length(pref_key) BETWEEN 1 AND 60),
            rating TEXT NOT NULL CHECK (rating IN ('LIKE','MAYBE','DISLIKE','HARD_LIMIT')),
            weight INTEGER NOT NULL DEFAULT 2 CHECK (weight BETWEEN 1 AND 3),
            note TEXT NOT NULL DEFAULT '' CHECK (length(note) <= 200),
            source TEXT NOT NULL CHECK (source IN ('MANUAL','USER_CONFIRMED')),
            updated_at INTEGER NOT NULL,
            CHECK (rating <> 'HARD_LIMIT' OR source = 'MANUAL'),
            UNIQUE (character_id, pref_key)
        )""",
        "ALTER TABLE character_adult_settings ADD COLUMN aftercare_enabled INTEGER NOT NULL DEFAULT 1 CHECK (aftercare_enabled IN (0,1))",
        "ALTER TABLE character_adult_settings ADD COLUMN ask_when_unsure INTEGER NOT NULL DEFAULT 1 CHECK (ask_when_unsure IN (0,1))",
        "ALTER TABLE character_adult_settings ADD COLUMN version INTEGER NOT NULL DEFAULT 1",
        "ALTER TABLE character_adult_items ADD COLUMN pref_key TEXT",
    )

    /**
     * v12: Szenario- und Interaktionssystem 1.0 (docs/briefs/VERA_SCENARIO_SYSTEM_1_KONZEPT.md §2). Ein fiktives Treffen
     * je Zeile mit eigenem Gespräch. Bewusst ohne Nähe-Stufe, Obergrenze, Zustimmung, Rolle oder Alter: ein Szenario kann
     * nie eine Freigabe tragen. Ereignisse liegen in memory_items (STORY_EVENT, SHARED_FICTION, PART_OF_SCENE).
     * Nur CREATE: alte Chats bleiben unverändert, es werden keine Szenarien aus alten Nachrichten erzeugt.
     */
    private val V12 = listOf(
        """CREATE TABLE scenarios (
            scenario_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            conversation_id TEXT NOT NULL UNIQUE REFERENCES conversations(conversation_id) ON DELETE CASCADE,
            scenario_type TEXT NOT NULL CHECK (scenario_type IN ('CAFE','RESTAURANT','WALK','CITY','TRIP','MOVIE_GAME_NIGHT','QUIET_EVENING','FREE')),
            status TEXT NOT NULL CHECK (status IN ('ACTIVE','PAUSED','ENDED','ARCHIVED')),
            title TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 80),
            setting TEXT NOT NULL DEFAULT '' CHECK (length(setting) <= 300),
            tone TEXT NOT NULL DEFAULT '' CHECK (length(tone) <= 80),
            phase TEXT NOT NULL DEFAULT 'START',
            location TEXT NOT NULL DEFAULT '' CHECK (length(location) <= 120),
            situation TEXT NOT NULL DEFAULT '' CHECK (length(situation) <= 300),
            open_points TEXT NOT NULL DEFAULT '[]',
            summary TEXT NOT NULL DEFAULT '' CHECK (length(summary) <= 600),
            summary_version INTEGER NOT NULL DEFAULT 0,
            summary_until_message TEXT,
            last_message_id TEXT,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL,
            started_at INTEGER,
            ended_at INTEGER
        )""",
        "CREATE INDEX idx_scen_char ON scenarios(character_id, status, updated_at)",
        "CREATE UNIQUE INDEX idx_scen_one_active ON scenarios(character_id) WHERE status = 'ACTIVE'",
    )

    /**
     * v13: Chatverlauf & Ereignissystem 2.0 (docs/CHATVERLAUF_2_PHASE_A.md §5, ADR-048).
     * `conversation_state`: Gesprächszustand je Gespräch (Thema, vorheriges Thema, offene Fragen, letzte Absicht, Zeitpunkte).
     * `chat_events`: offene Punkte und wichtige Mitteilungen (Termin, Vorhaben, Neuigkeit, Zusage der Figur) mit Herkunft,
     * Zeitbezug, Status und Bremse gegen wiederholtes Nachfragen. Fiktion nur mit origin FICTION, Vermutungen nie sicher.
     * Nur CREATE: alte Gespräche bekommen keinen erfundenen Zustand, aus alten Nachrichten entstehen keine Ereignisse.
     */
    private val V13 = listOf(
        """CREATE TABLE conversation_state (
            conversation_id TEXT PRIMARY KEY REFERENCES conversations(conversation_id) ON DELETE CASCADE,
            topic_terms TEXT NOT NULL DEFAULT '',
            topic_label TEXT NOT NULL DEFAULT '' CHECK (length(topic_label) <= 120),
            previous_terms TEXT NOT NULL DEFAULT '',
            previous_label TEXT NOT NULL DEFAULT '' CHECK (length(previous_label) <= 120),
            open_user_question TEXT CHECK (open_user_question IS NULL OR length(open_user_question) <= 120),
            open_character_question TEXT CHECK (open_character_question IS NULL OR length(open_character_question) <= 120),
            last_intent TEXT,
            last_user_at INTEGER NOT NULL DEFAULT 0,
            last_character_at INTEGER NOT NULL DEFAULT 0,
            session_started_at INTEGER NOT NULL DEFAULT 0,
            updated_at INTEGER NOT NULL
        )""",
        """CREATE TABLE chat_events (
            event_id TEXT PRIMARY KEY,
            character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
            conversation_id TEXT,
            branch_id TEXT NOT NULL DEFAULT '',
            event_type TEXT NOT NULL CHECK (event_type IN ('APPOINTMENT','PLAN','NEWS','PROMISE_CHARACTER','OPEN_QUESTION','RECURRING_TOPIC')),
            summary TEXT NOT NULL CHECK (length(summary) BETWEEN 1 AND 200),
            terms TEXT NOT NULL DEFAULT '',
            occurs_at INTEGER,
            occurs_precision TEXT NOT NULL CHECK (occurs_precision IN ('EXACT','DAY','WEEK','VAGUE','NONE')),
            recorded_at INTEGER NOT NULL,
            participants TEXT NOT NULL DEFAULT '' CHECK (length(participants) <= 120),
            source_message_id TEXT NOT NULL,
            origin TEXT NOT NULL CHECK (origin IN ('USER_STATED','CHARACTER_STATED','FICTION','INFERRED')),
            confidence REAL NOT NULL CHECK (confidence BETWEEN 0 AND 1),
            status TEXT NOT NULL CHECK (status IN ('OPEN','DONE','SUPERSEDED','DISCARDED')),
            linked_event_id TEXT,
            last_mentioned_at INTEGER,
            mention_count INTEGER NOT NULL DEFAULT 0,
            updated_at INTEGER NOT NULL,
            CHECK (origin <> 'INFERRED' OR confidence <= 0.6),
            CHECK ((occurs_at IS NULL) = (occurs_precision IN ('VAGUE','NONE')))
        )""",
        "CREATE INDEX idx_chat_events ON chat_events(character_id, status, occurs_at)",
    )

    private val MIGRATIONS: Map<Int, List<String>> = mapOf(1 to V1, 2 to V2, 3 to V3, 4 to V4, 5 to V5, 6 to V6, 7 to V7, 8 to V8, 9 to V9, 10 to V10, 11 to V11, 12 to V12, 13 to V13)

    /** Nur für Tests: bis zu einer bestimmten Version migrieren. */
    internal fun migrateTo(db: SqlDb, target: Int) {
        val from = currentVersion(db)
        for (v in (from + 1)..target) db.transaction {
            MIGRATIONS.getValue(v).forEach { db.execute(it) }
            db.execute("PRAGMA user_version = $v")
        }
    }

    fun currentVersion(db: SqlDb): Int = db.longValue("PRAGMA user_version").toInt()

    /** Bringt die Datenbank auf [VERSION]. Eine neuere Version als bekannt wird abgelehnt, nie überschrieben. */
    fun migrate(db: SqlDb) {
        val from = currentVersion(db)
        check(from <= VERSION) { "Datenbank ist neuer (v$from) als diese App (v$VERSION). Bitte die App aktualisieren." }
        for (v in (from + 1)..VERSION) {
            val statements = MIGRATIONS[v] ?: error("Migration auf v$v fehlt")
            db.transaction {
                statements.forEach { db.execute(it) }
                db.execute("PRAGMA user_version = $v")
            }
        }
    }
}
