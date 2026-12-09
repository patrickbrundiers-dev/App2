package de.vera.app.memory

import android.content.Context
import android.os.SystemClock
import de.vera.app.bench.Exporter
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver
import java.io.File

/**
 * Spike Gedächtnis Phase B (ADR-026 E4): Läuft SQLCipher mit FTS5 auf dem Gerät, mit Schlüssel aus dem
 * Android Keystore, und ist die Suche schnell genug (< 200 ms laut Detailplan §15)?
 *
 * Arbeitet nur mit einer Wegwerf-Datenbank im Cache und einem eigenen Keystore-Alias, die am Ende
 * gelöscht werden. Es werden nur erfundene Testsätze gespeichert, keine Chatinhalte.
 */
class DbSpike(private val context: Context) {

    data class Step(val id: String, val ok: Boolean, val ms: Double?, val detail: String)

    private val steps = mutableListOf<Step>()
    private val metrics = mutableMapOf<String, Double>()

    private inline fun step(id: String, block: () -> Pair<Boolean, String>): Boolean {
        val t0 = SystemClock.elapsedRealtimeNanos()
        val result = runCatching(block)
        val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6
        val (ok, detail) = result.getOrElse { false to "Fehler: ${it.javaClass.simpleName}: ${it.message}" }
        steps += Step(id, ok, ms, detail)
        return ok
    }

    fun run(progress: (String) -> Unit): JsonObject {
        val started = Exporter.nowIso()
        val dir = File(context.cacheDir, "db-spike").apply { deleteRecursively(); mkdirs() }
        val dbFile = File(dir, "spike.db")
        val keys = DbKeyManager(context, alias = "vera_db_spike", fileName = "db_spike.bin")
        var rawKey: ByteArray? = null
        var keyBytes: ByteArray? = null

        try {
            progress("Bibliothek laden")
            step("load_library") { System.loadLibrary("sqlcipher"); true to "libsqlcipher geladen" }

            progress("Schlüssel aus dem Keystore")
            step("keystore_create") {
                keys.destroy()
                val k = keys.getOrCreate()
                rawKey = k.key
                (k.created && k.key.size == 32) to "neu erzeugt, StrongBox: ${k.strongBox}"
            }
            step("keystore_reopen") {
                val k = keys.getOrCreate()
                (!k.created && k.key.contentEquals(rawKey)) to "gleicher Schlüssel nach erneutem Entpacken"
            }
            val key = rawKey ?: return report(started)
            val kb = "x'${key.toHex()}'".toByteArray()
            keyBytes = kb

            progress("Verschlüsselte Datenbank öffnen")
            var db: SQLiteDatabase? = null
            step("open_raw_key") {
                db = SQLiteDatabase.openOrCreateDatabase(dbFile, kb, null, null, null)
                val v = db!!.scalar("PRAGMA cipher_version")
                (v.isNotBlank()) to "SQLCipher $v, SQLite ${db!!.scalar("SELECT sqlite_version()")}, Anbieter ${db!!.scalar("PRAGMA cipher_provider")} ${db!!.scalar("PRAGMA cipher_provider_version")}"
            }
            val d = db ?: return report(started)
            step("fts5_compiled") {
                val opts = d.column("PRAGMA compile_options")
                ("ENABLE_FTS5" in opts) to opts.filter { it.startsWith("ENABLE_FTS") || it.startsWith("HAS_CODEC") }.joinToString()
            }
            step("pragmas") {
                d.rawExecSQL("PRAGMA secure_delete = ON")
                val jm = d.scalar("PRAGMA journal_mode = WAL")
                d.execSQL("PRAGMA foreign_keys = ON")
                (jm.equals("wal", true) && d.scalar("PRAGMA secure_delete") == "1") to "journal_mode=$jm, secure_delete=${d.scalar("PRAGMA secure_delete")}"
            }

            progress("Schema mit FTS5 anlegen")
            step("schema") {
                d.execSQL(
                    """CREATE TABLE memory_items (rowid INTEGER PRIMARY KEY, memory_id TEXT NOT NULL UNIQUE,
                       character_id TEXT NOT NULL, scope TEXT NOT NULL CHECK (scope IN ('USER_REAL','CHARACTER','SHARED_FICTION','BRANCH')),
                       content TEXT NOT NULL, status TEXT NOT NULL CHECK (status IN ('ACTIVE','SUPERSEDED','ARCHIVED')), created_at INTEGER NOT NULL)""",
                )
                d.execSQL("CREATE INDEX idx_mi ON memory_items(character_id, status, scope)")
                d.execSQL("CREATE VIRTUAL TABLE memory_items_fts USING fts5(content, content='memory_items', content_rowid='rowid', tokenize='unicode61 remove_diacritics 2')")
                d.execSQL("CREATE TRIGGER mi_ai AFTER INSERT ON memory_items BEGIN INSERT INTO memory_items_fts(rowid, content) VALUES (new.rowid, new.content); END")
                d.execSQL("CREATE TRIGGER mi_ad AFTER DELETE ON memory_items BEGIN INSERT INTO memory_items_fts(memory_items_fts, rowid, content) VALUES ('delete', old.rowid, old.content); END")
                d.execSQL("CREATE TRIGGER mi_au AFTER UPDATE ON memory_items BEGIN INSERT INTO memory_items_fts(memory_items_fts, rowid, content) VALUES ('delete', old.rowid, old.content); INSERT INTO memory_items_fts(rowid, content) VALUES (new.rowid, new.content); END")
                // Getrennte Tabelle für intime Fiktion (E3), mit eigenem FTS-Index.
                d.execSQL("CREATE TABLE memory_items_intimate (rowid INTEGER PRIMARY KEY, memory_id TEXT NOT NULL UNIQUE, character_id TEXT NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL)")
                d.execSQL("CREATE VIRTUAL TABLE memory_items_intimate_fts USING fts5(content, content='memory_items_intimate', content_rowid='rowid', tokenize='unicode61 remove_diacritics 2')")
                d.execSQL("CREATE TRIGGER mii_ai AFTER INSERT ON memory_items_intimate BEGIN INSERT INTO memory_items_intimate_fts(rowid, content) VALUES (new.rowid, new.content); END")
                d.execSQL("CREATE TRIGGER mii_ad AFTER DELETE ON memory_items_intimate BEGIN INSERT INTO memory_items_intimate_fts(memory_items_intimate_fts, rowid, content) VALUES ('delete', old.rowid, old.content); END")
                true to "memory_items + FTS5 (unicode61, remove_diacritics 2) + Trigger, getrennte Intim-Tabelle"
            }

            // Größen: 2.000 (realistisch nach Monaten) und 20.000 Einträge (obere Grenze nach Jahren).
            var inserted = 0
            for (target in listOf(2_000, 20_000)) {
                progress("$target Einträge schreiben")
                step("insert_to_$target") {
                    val t0 = SystemClock.elapsedRealtimeNanos()
                    d.beginTransaction()
                    try {
                        val st = d.compileStatement("INSERT INTO memory_items(memory_id, character_id, scope, content, status, created_at) VALUES (?,?,?,?,?,?)")
                        while (inserted < target) {
                            st.bindString(1, "m$inserted")
                            st.bindString(2, if (inserted % 3 == 0) "nele" else "vera")
                            st.bindString(3, SCOPES[inserted % SCOPES.size])
                            st.bindString(4, sentence(inserted))
                            st.bindString(5, if (inserted % 17 == 0) "SUPERSEDED" else "ACTIVE")
                            st.bindLong(6, 1_700_000_000_000L + inserted)
                            st.executeInsert()
                            inserted++
                        }
                        d.setTransactionSuccessful()
                    } finally {
                        d.endTransaction()
                    }
                    val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6
                    metrics["insert_ms_to_$target"] = ms
                    (d.scalar("SELECT count(*) FROM memory_items").toInt() == target) to "$target Zeilen, ${"%.1f".format(ms)} ms"
                }
                d.execSQL("INSERT INTO memory_items(memory_id, character_id, scope, content, status, created_at) VALUES ('marker$target','vera','USER_REAL','VERAMARKER Mein Lieblingsessen ist Käsespätzle aus München $target','ACTIVE',1)")

                progress("Suche bei $target Einträgen")
                step("search_latency_$target") {
                    val times = mutableListOf<Double>()
                    repeat(60) { i ->
                        val q = QUERIES[i % QUERIES.size]
                        val t0 = SystemClock.elapsedRealtimeNanos()
                        d.column(
                            """SELECT m.memory_id FROM memory_items_fts f JOIN memory_items m ON m.rowid = f.rowid
                               WHERE memory_items_fts MATCH ? AND m.character_id = 'vera' AND m.status = 'ACTIVE' AND m.scope IN ('USER_REAL','CHARACTER')
                               ORDER BY bm25(memory_items_fts) LIMIT 12""",
                            q,
                        )
                        times += (SystemClock.elapsedRealtimeNanos() - t0) / 1e6
                    }
                    val sorted = times.sorted()
                    val median = sorted[sorted.size / 2]
                    val p95 = sorted[(sorted.size * 95) / 100]
                    metrics["search_median_ms_$target"] = median
                    metrics["search_p95_ms_$target"] = p95
                    metrics["search_max_ms_$target"] = sorted.last()
                    (p95 < 200.0) to "Median ${"%.2f".format(median)} ms, p95 ${"%.2f".format(p95)} ms, max ${"%.2f".format(sorted.last())} ms (Ziel < 200 ms)"
                }
                d.execSQL("DELETE FROM memory_items WHERE memory_id = 'marker$target'")
            }

            progress("Deutsche Suche prüfen")
            d.execSQL("INSERT INTO memory_items(memory_id, character_id, scope, content, status, created_at) VALUES ('de1','vera','USER_REAL','VERAMARKER Mein Lieblingsessen ist Käsespätzle aus München','ACTIVE',1)")
            d.execSQL("INSERT INTO memory_items(memory_id, character_id, scope, content, status, created_at) VALUES ('de2','vera','USER_REAL','Ich wohne in der Hauptstraße','ACTIVE',1)")
            fun hits(q: String) = d.column("SELECT m.memory_id FROM memory_items_fts f JOIN memory_items m ON m.rowid = f.rowid WHERE memory_items_fts MATCH ? AND m.memory_id LIKE 'de%'", q)
            step("de_exact") { ("de1" in hits("lieblingsessen")) to "„lieblingsessen“ findet den Satz (Groß/klein egal)" }
            step("de_umlaut_folding") { ("de1" in hits("munchen")) to "„munchen“ findet „München“ (remove_diacritics)" }
            step("de_prefix") { ("de1" in hits("kase*")) to "„kase*“ findet „Käsespätzle“" }
            step("de_phrase") { ("de1" in hits("\"lieblingsessen ist\"")) to "Phrasensuche" }
            // Bekannte Grenze, kein Fehlschlag des Spikes: ß wird nicht zu ss gefaltet.
            val ssFound = "de2" in hits("hauptstrasse")
            steps += Step("de_eszett_info", true, null, if (ssFound) "„hauptstrasse“ findet „Hauptstraße“" else "Hinweis: „hauptstrasse“ findet „Hauptstraße“ nicht (ß wird nicht gefaltet). Lösung: Suchtext und Index normalisieren (ß→ss)")

            progress("Löschen prüfen")
            step("delete_removes_from_fts") {
                d.execSQL("DELETE FROM memory_items WHERE memory_id = 'de1'")
                val left = hits("lieblingsessen") + hits("käsespätzle")
                d.execSQL("INSERT INTO memory_items_fts(memory_items_fts) VALUES ('integrity-check')")
                left.isEmpty() to "nach dem Löschen keine Treffer mehr, FTS-Integritätsprüfung ok"
            }
            step("intimate_isolated") {
                d.execSQL("INSERT INTO memory_items_intimate(memory_id, character_id, content, created_at) VALUES ('i1','vera','SPIKEINTIM Testsatz',1)")
                val inNormal = d.column("SELECT rowid FROM memory_items_fts WHERE memory_items_fts MATCH 'spikeintim'")
                val inIntimate = d.column("SELECT rowid FROM memory_items_intimate_fts WHERE memory_items_intimate_fts MATCH 'spikeintim'")
                d.execSQL("DELETE FROM memory_items_intimate")
                val after = d.column("SELECT rowid FROM memory_items_intimate_fts WHERE memory_items_intimate_fts MATCH 'spikeintim'")
                (inNormal.isEmpty() && inIntimate.size == 1 && after.isEmpty()) to "normale Suche findet nichts, eigener Index schon, Leeren entfernt alles"
            }
            d.execSQL("INSERT INTO memory_items(memory_id, character_id, scope, content, status, created_at) VALUES ('leak','vera','USER_REAL','VERAMARKER Klartextprobe','ACTIVE',1)")
            step("checkpoint_close") {
                d.scalar("PRAGMA wal_checkpoint(TRUNCATE)")
                d.close()
                metrics["db_size_kb"] = dbFile.length() / 1024.0
                true to "Datei ${dbFile.length() / 1024} KB"
            }

            progress("Datei auf Klartext prüfen")
            step("no_plaintext_on_disk") {
                val marker = "VERAMARKER".toByteArray()
                val files = dir.listFiles().orEmpty().filter { it.isFile }
                val leaking = files.filter { it.readBytes().indexOf(marker) >= 0 }.map { it.name }
                val header = dbFile.inputStream().use { s -> ByteArray(16).also { s.read(it) } }
                val plainHeader = String(header, Charsets.ISO_8859_1).startsWith("SQLite format 3")
                (leaking.isEmpty() && !plainHeader) to "geprüft: ${files.joinToString { it.name }}; Klartext gefunden in: ${leaking.ifEmpty { listOf("keiner") }}; SQLite-Kopf lesbar: $plainHeader"
            }
            step("wrong_key_rejected") {
                val wrong = "x'${ByteArray(32) { 7 }.toHex()}'".toByteArray()
                val opened = runCatching {
                    SQLiteDatabase.openOrCreateDatabase(dbFile, wrong, null, null, null).use { it.scalar("SELECT count(*) FROM memory_items") }
                }
                opened.isFailure to "falscher Schlüssel: ${opened.exceptionOrNull()?.javaClass?.simpleName ?: "wurde geöffnet!"}"
            }

            progress("Öffnungszeiten messen")
            step("reopen_raw_key") {
                val t0 = SystemClock.elapsedRealtimeNanos()
                val n = SQLiteDatabase.openOrCreateDatabase(dbFile, kb, null, null, null).use { it.scalar("SELECT count(*) FROM memory_items") }
                val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6
                metrics["open_raw_key_ms"] = ms
                (n.toInt() > 0) to "$n Zeilen, Öffnen + erste Abfrage ${"%.1f".format(ms)} ms (Rohschlüssel, ohne PBKDF2)"
            }
            step("open_passphrase_compare") {
                val f = File(dir, "passphrase.db")
                val t0 = SystemClock.elapsedRealtimeNanos()
                SQLiteDatabase.openOrCreateDatabase(f, key.toHex().toByteArray(), null, null, null).use {
                    it.execSQL("CREATE TABLE t(x)"); it.scalar("SELECT count(*) FROM t")
                }
                val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1e6
                metrics["open_passphrase_ms"] = ms
                true to "zum Vergleich mit Passwort-Ableitung (PBKDF2): ${"%.1f".format(ms)} ms"
            }

            progress("androidx.sqlite-Treiber (Room 3) prüfen")
            step("driver_api") {
                val conn = SQLCipherDriver(kb, null, null).open(dbFile.absolutePath)
                try {
                    val st = conn.prepare("SELECT count(*) FROM memory_items_fts WHERE memory_items_fts MATCH ?")
                    try {
                        st.bindText(1, "klartextprobe")
                        st.step()
                        val c = st.getLong(0)
                        (c == 1L) to "SQLCipherDriver (androidx.sqlite) öffnet die DB und findet per FTS5 $c Treffer"
                    } finally {
                        st.close()
                    }
                } finally {
                    conn.close()
                }
            }

            // BM-L und Gedächtnis über Neustart mit dem echten Schema und den echten Repositories (Gerät, SQLCipher).
            progress("Gedächtnis mit echtem Schema prüfen")
            val realFile = File(dir, "schema.db")
            val vera = de.vera.core.model.CharacterId("spike-vera")
            val other = de.vera.core.model.CharacterId("spike-nele")
            fun openReal() = de.vera.app.data.SqlCipherDb(SQLiteDatabase.openOrCreateDatabase(realFile, kb, null, null, null).apply { setForeignKeyConstraintsEnabled(true) })
            var real = openReal()
            step("schema_migrate") {
                de.vera.memory.Schema.migrate(real)
                (de.vera.memory.Schema.currentVersion(real) == de.vera.memory.Schema.VERSION) to "Schema v${de.vera.memory.Schema.VERSION} angelegt"
            }
            val chat = de.vera.memory.ChatRepository(real)
            listOf(vera to "VERA", other to "Nele").forEachIndexed { i, (id, n) ->
                chat.upsertCharacter(de.vera.memory.CharacterRecord(id, n, "Test", null, null, 27, i))
            }
            val mem = de.vera.memory.MemoryRepository(real)
            fun cand(c: de.vera.core.model.CharacterId, text: String, key: String, intimate: Boolean = false) = de.vera.memory.MemoryCandidate(
                c, if (intimate) de.vera.memory.MemoryType.EPISODE else de.vera.memory.MemoryType.FACT,
                if (intimate) de.vera.memory.MemoryScope.INTIMATE_FICTION else de.vera.memory.MemoryScope.USER_REAL, text, key,
                if (intimate) de.vera.memory.SourceType.ROLEPLAY else de.vera.memory.SourceType.USER_EXPLICIT,
                if (intimate) de.vera.memory.MemoryOrigin.ROLEPLAY_ESTABLISHED else de.vera.memory.MemoryOrigin.USER_STATED,
                confirmation = if (intimate) de.vera.memory.Confirmation.UNCONFIRMED else de.vera.memory.Confirmation.CONFIRMED,
                sensitivity = if (intimate) de.vera.memory.Sensitivity.INTIMATE_FICTION else de.vera.memory.Sensitivity.NORMAL,
            )
            fun normal(c: de.vera.core.model.CharacterId, q: String) = mem.retrieve(de.vera.memory.MemoryRepository.RetrievalQuery(c, q, includeFiction = true)).map { it.item.content }
            step("bm_l_separate") {
                mem.propose(cand(vera, "Spiketest Mondscheinszene", "intim.spike", intimate = true))
                val inNormal = normal(vera, "Mondscheinszene")
                val inIntimate = mem.retrieveIntimate(vera, "Mondscheinszene")
                (inNormal.isEmpty() && inIntimate.size == 1 && mem.list(vera).isEmpty()) to "normale Suche und Gedächtnis-Liste sehen nichts, eigener Index findet 1"
            }
            step("bm_l_revoke") {
                val n = mem.clearIntimate(vera)
                (n == 1 && mem.retrieveIntimate(vera, "Mondscheinszene").isEmpty() && mem.countIntimate(vera) == 0) to "Widerruf löscht alles ($n)"
            }
            step("characters_isolated") {
                mem.propose(cand(vera, "Lieblingsessen deines Gegenübers: Käsespätzle.", "user.liebling.essen"))
                mem.propose(cand(other, "Lieblingsessen deines Gegenübers: Sushi.", "user.liebling.essen"))
                val a = normal(vera, "Was ist mein Lieblingsessen?")
                val b = normal(other, "Was ist mein Lieblingsessen?")
                (a == listOf("Lieblingsessen deines Gegenübers: Käsespätzle.") && b == listOf("Lieblingsessen deines Gegenübers: Sushi.")) to "jeder Charakter sieht nur sein Gedächtnis"
            }
            step("extractor_to_retrieval") {
                val found = de.vera.memory.FactExtractor.extract(vera, "Ich heiße Patrick und wohne in Köln.")
                found.candidates.forEach { mem.propose(it) }
                val r = normal(vera, "Hi, da bin ich wieder!")
                (found.candidates.size == 2 && r.any { "Patrick" in it }) to "erkannt: ${found.candidates.size}, ohne Suchwort abgerufen: ${r.joinToString()}"
            }
            step("restart_persist") {
                real.raw.close()
                real = openReal()
                val r = de.vera.memory.MemoryRepository(real).retrieve(de.vera.memory.MemoryRepository.RetrievalQuery(vera, "Wo wohne ich?")).map { it.item.content }
                (r.any { "Köln" in it }) to "nach Schließen und Öffnen: ${r.joinToString()}"
            }
            real.raw.close()
        } finally {
            keyBytes?.fill(0)
            rawKey?.fill(0)
            dir.deleteRecursively()
            keys.destroy()
        }
        steps += Step("cleanup", !dir.exists(), null, "Testdatenbank und Spike-Schlüssel gelöscht")
        return report(started)
    }

    private fun report(started: String): JsonObject = buildJsonObject {
        put("report_type", "vera-db-spike")
        put("format_version", 1)
        put("started_at", started)
        put("finished_at", Exporter.nowIso())
        putJsonObject("device") { Exporter.deviceInfo().forEach { (k, v) -> put(k, v) } }
        putJsonObject("app") { Exporter.appInfo().forEach { (k, v) -> put(k, v) } }
        put("all_passed", steps.all { it.ok })
        put("steps", buildJsonArray {
            steps.forEach { s ->
                add(buildJsonObject {
                    put("id", s.id); put("ok", s.ok); s.ms?.let { put("ms", Math.round(it * 100) / 100.0) }; put("detail", s.detail)
                })
            }
        })
        putJsonObject("metrics") { metrics.forEach { (k, v) -> put(k, Math.round(v * 100) / 100.0) } }
    }

    private fun SQLiteDatabase.scalar(sql: String, vararg args: String): String =
        rawQuery(sql, args).use { c -> if (c.moveToFirst()) c.getString(0) ?: "" else "" }

    private fun SQLiteDatabase.column(sql: String, vararg args: String): List<String> =
        rawQuery(sql, args).use { c -> buildList { while (c.moveToNext()) add(c.getString(0) ?: "") } }

    private companion object {
        val SCOPES = listOf("USER_REAL", "CHARACTER", "SHARED_FICTION", "BRANCH")
        val SUBJECTS = listOf("Patrick", "Nele", "Wir", "Mein Bruder", "Die Nachbarin", "Unser Hund")
        val VERBS = listOf("mag", "erzählt von", "denkt an", "plant", "erinnert sich an", "spricht über")
        val OBJECTS = listOf(
            "Käsespätzle", "den Urlaub in Österreich", "Spaziergänge am Fluss", "die Arbeit im Büro", "Fußball am Samstag",
            "das Konzert in München", "Bücher über Geschichte", "Frühstück im Café", "den Garten hinter dem Haus",
            "die Reise nach Köln", "Gemüsesuppe", "die Überraschung zum Geburtstag", "Regen im Herbst", "Musik aus den Achtzigern",
        )
        val TIMES = listOf("gestern", "am Wochenende", "letzte Woche", "im Sommer", "heute Morgen", "seit Jahren", "nächsten Monat")
        fun sentence(i: Int) =
            "${SUBJECTS[i % SUBJECTS.size]} ${VERBS[(i / 6) % VERBS.size]} ${OBJECTS[(i / 7) % OBJECTS.size]} ${TIMES[(i / 11) % TIMES.size]} (#$i)"
        val QUERIES = listOf("lieblingsessen", "käsespätzle", "munchen", "urlaub OR reise", "geburtstag*", "\"am wochenende\"", "garten haus", "fußball")
    }
}

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

private fun ByteArray.indexOf(needle: ByteArray): Int {
    outer@ for (i in 0..size - needle.size) {
        for (j in needle.indices) if (this[i + j] != needle[j]) continue@outer
        return i
    }
    return -1
}
