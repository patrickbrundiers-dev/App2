# TECHNICAL_DECISIONS.md – Architekturentscheidungen (ADR)

Status-Werte: **vorläufig** (Phase 1, durch Messung zu bestätigen) · **angenommen** · **verworfen**

---

## ADR-001 Android-App in Kotlin + Jetpack Compose, MVVM/Clean, Gradle-Multimodul
- **Status:** angenommen
- **Kontext:** Auftrag §4.1; jede Komponente separat testbar.
- **Entscheidung:** Kotlin, Compose, Coroutines/Flow, Multimodul-Gradle wie in `ARCHITECTURE.md` §4. DI: Hilt (Alternative: manuell, falls Build-Zeit stört).
- **Alternativen:** Flutter/React Native (verworfen: native Bibliotheken für LLM/Audio/Unity sind Kotlin/JNI-nah).
- **Auswirkungen:** Tests je Modul; Abweichung von der vorgeschlagenen Ordnerstruktur (Tests im Modul).

## ADR-002 LLM-Runtime hinter `LlmEngine`; LiteRT-LM zuerst, llama.cpp als A/B-Kandidat
- **Status:** vorläufig
- **Kontext:** Auftrag §4.2 verlangt Vergleich und Entscheidung nach realer Leistung.
- **Entscheidung:** Beide Runtimes werden als Implementierung angebunden. LiteRT-LM zuerst (Maven-AAR, Kotlin-Flow, GPU/NPU-Pfad, Apache-2.0). llama.cpp (MIT, GGUF, Grammatik-Erzwingung) als Zweitimplementierung. Endgültige Wahl nach B2/B3 anhand der Kriterien in `AI_ENGINE.md` §2.
- **Alternativen:** Qualcomm GenieX/QAIRT (NPU, Qwen3-4B-Instruct-2507 in AI Hub gelistet, aber für Galaxy-Varianten und mit eigenen Nutzungsbedingungen; proprietäres SDK) – zurückgestellt. MLC-LLM – nicht vertieft.
- **Auswirkungen:** Etwas Mehraufwand in Phase 2, dafür keine Fehlentscheidung auf Basis von Marketingangaben.

## ADR-003 Modell: Qwen3-4B-Instruct-2507 als Primärkandidat, Gemma 4 E4B und Qwen3.5-4B als gleichwertige Testkandidaten
- **Status:** vorläufig
- **Kontext:** Auftrag nennt Qwen3 4B Instruct; seitdem sind Gemma 4 (April 2026, Apache-2.0, offiziell in LiteRT-LM) und Qwen3.5 (März 2026, Apache-2.0) erschienen.
- **Entscheidung:** Alle drei werden im Deutsch-Testset und B2 verglichen; Fallbacks Gemma 4 E2B, Qwen3-1.7B/Qwen3.5-2B. Thinking-Varianten ausgeschlossen.
- **Auswirkungen:** Modellwahl ist Konfiguration, nicht Code (Modellverwaltung).

## ADR-004 Strukturierte Antwort als JSON mit Zuständen vor dem Text
- **Status:** angenommen (Format), vorläufig (Erzwingungsmethode)
- **Entscheidung:** `schemas/vera_response.v1.schema.json`; Zustandsfelder zuerst, `text` zuletzt → Streaming möglich. Validierung lokal, unbekannte Werte → Default. Grammatik-Erzwingung wo verfügbar.
- **Alternativen:** Getrennter zweiter LLM-Aufruf zur Emotionsklassifikation (verworfen: doppelte Latenz/Last); Tag-Zeile vor Text (Reserve, falls JSON die Textqualität messbar senkt).

## ADR-005 Consent-Manager deterministisch und vorrangig; Modell kann nie hochstufen
- **Status:** angenommen
- **Kontext:** Auftrag §14.3/§14.6.
- **Entscheidung:** Zustandsmaschine in reinem Kotlin ohne LLM-Beteiligung; Hochstufung nur über `UiSource`-Ereignisse; Stoppbefehle vor dem LLM; Grants nur im Speicher. Details `RELATIONSHIP_ENGINE.md`.
- **Auswirkungen:** Vollständig unit-testbar (Property-Tests).

## ADR-006 Audio über sherpa-onnx (VAD + STT + TTS)
- **Status:** vorläufig
- **Entscheidung:** Ein Framework (Apache-2.0) für alles; STT-Modell nach B6 (Whisper vs. Parakeet v3); TTS-Stimme nach Hörtest.
- **Alternativen:** whisper.cpp + separates Piper (zwei native Stacks); Android-System-TTS (verworfen als Primärlösung).
- **Risiko:** espeak-ng GPL-3.0; keine hochwertige freie weibliche deutsche Piper-Stimme (siehe `AUDIO_SYSTEM.md`).

## ADR-007 Avatar mit Unity 6 LTS + URP als Library, Vollbild mit Compose-Overlay
- **Status:** verworfen (Patrick, 2026-12-08) → ersetzt durch ADR-011
- **Entscheidung:** UaaL gemäß offizieller Einschränkung „nur Vollbild"; Compose-Overlay; versioniertes JSON-Protokoll über `UnitySendMessage`/`AndroidJavaProxy`.
- **Alternativen:** Google Filament (Apache-2.0) als Plan B, falls Speicher/Thermik nicht reichen.

## ADR-008 SQLite/Room mit FTS5, Vektoren als BLOB + Brute-Force
- **Status:** vorläufig
- **Entscheidung:** Room; FTS5 erfordert eigene SQLite-Variante (Bundled oder SQLCipher); Vektorsuche zuerst Brute-Force (256 Dim.), `sqlite-vec` nur bei Bedarf.
- **Offen:** Kombination SQLCipher + FTS5 + Room-Driver-API (Spike Phase 4).

## ADR-009 Kein In-App-Download; Modellimport über Datei
- **Status:** angenommen
- **Entscheidung:** Modelle/Stimmen per PC/USB kopieren, Import über SAF mit SHA-256-Prüfung. Dadurch keine `INTERNET`-Berechtigung nötig.

## ADR-010 Entwicklungs- und Build-Umgebung
- **Status:** ersetzt durch ADR-022 (Patrick: „Bei GitHub entwickeln")
- **Kontext:** In der Cloud-Umgebung dieses Projekts fehlen Android-SDK/NDK/Unity, und `dl.google.com` (Google Maven, SDK-Downloads) ist durch die Netzwerk-Richtlinie blockiert.
- **Entscheidung:** Android-Builds, Gerätetests und Unity laufen auf Patricks PC (Android Studio + Unity Hub). Die Cloud-Umgebung wird für Doku, reine Kotlin/JVM-Module und Unit-Tests genutzt; optional wird die Netzwerk-Richtlinie um Google Maven erweitert.

## ADR-011 Avatar vorerst als statisches Bild
- **Status:** angenommen (Patrick, 2026-12-08)
- **Entscheidung:** Compose-Bild, lokal importiert; optional ein Bild pro Ausdruck aus der Positivliste. `AvatarController`-Schnittstelle bleibt, damit später Animation (z. B. Filament oder 2D-Viseme) ohne Umbau ergänzt werden kann.
- **Auswirkungen:** Deutlich weniger RAM/GPU-Last und Integrationsrisiko; Phasen 6/7 werden neu zugeschnitten (Ausdrucksbilder statt 3D, Lip-Sync später).

## ADR-012 Nur private Nutzung
- **Status:** angenommen (Patrick, 2026-12-08)
- **Entscheidung:** Die App wird nicht weitergegeben. GPL-3.0-Komponenten (espeak-ng über sherpa-onnx) sind damit zulässig; bei späterer Weitergabe ist eine neue Lizenzbewertung nötig.

## ADR-013 Modi als unabhängige Achsen
- **Status:** angenommen
- **Kontext:** Der Auftrag nutzt „Modus" in §4.3, §14, §15.7 und §15.9 für Verschiedenes.
- **Entscheidung:** ConversationKind, IntimacyLevel, MoodStyle, MoodState, Channel und ProactivityPolicy sind getrennte Typen (`docs/PRODUCT_REQUIREMENTS.md` §2). Keine Achse kann eine andere hochstufen.

## ADR-014 `character_id` und Branch-Modell ab Schema v1
- **Status:** angenommen
- **Kontext:** Mehrere Charaktere und die Chat-Verzweigung kommen erst später, ein Nachrüsten im Datenmodell wäre aber eine riskante Migration.
- **Entscheidung:** Alle Daten tragen von Anfang an eine `character_id`, und Nachrichten gehören zu Branches. Die Oberfläche folgt später.

## ADR-015 Lokale Bildgenerierung nur als optionales Modul nach Gerätebenchmark
- **Status:** vorläufig (P2)
- **Entscheidung:** Kandidat SD1.5 (quantisiert, NPU/GPU). LLM und Bildmodell werden nie gleichzeitig geladen. Die Freigabe erfolgt erst nach B11 auf dem Find X9 Ultra und nach der Lizenzprüfung (OpenRAIL-M, QNN).

## ADR-016 Bild-zu-Video nicht im Umfang
- **Status:** angenommen
- **Begründung:** Es gibt keinen Nachweis auf dem Zielgerät. Die publizierten Ergebnisse stammen von anderer Hardware, und die Lizenzen sind unklar. Bei Bedarf wird zuerst eine Machbarkeitsstudie gemacht.

## ADR-017 Medienverschlüsselung und kein MediaStore
- **Status:** angenommen
- **Entscheidung:** Alle Medien werden app-intern und verschlüsselt gespeichert und nur auf Wunsch exportiert.

## ADR-018 Charakterdenken als deterministisches Zustandsmodell + ein LLM-Aufruf pro Antwort
- **Status:** angenommen (Machbarkeit wird mit der Dialog-Suite geprüft)
- **Entscheidung:** Kein Agenten-Framework und kein Denk-Durchlauf vor der Antwort. Abruf und State Brief sind deterministisch, `stance` steht vor dem Text, die Zustandsänderungen kommen aus einem asynchronen Update-Durchlauf und werden regelgeprüft (`CHARACTER_REASONING.md`).
- **Alternativen:** Mehrstufige Reflexions-Prompts vor jeder Antwort wurden verworfen, weil sie die Latenz auf dem Gerät vervielfachen. Thinking-Modelle wurden aus demselben Grund verworfen.

## ADR-019 Überzeugungen ändern sich nur mit Evidenz und in begrenzten Schritten
- **Status:** angenommen
- **Entscheidung:** höchstens ±0,25 Stärke pro Zug (Kernüberzeugungen ±0,1), Evidenz-IDs sind Pflicht, jede Änderung wird als Revision protokolliert, und Interpretationen verändern Erinnerungen nie.

## ADR-020 Einheitliches Herkunftsfeld `origin` (§16.3.1)
- **Status:** angenommen
- **Entscheidung:** fünf Werte für Erinnerungen, Überzeugungen, Anliegen und Fäden. Sie ersetzen `stated`, `inferred` und `fictional`, und ein Hochstufen ist nur durch den Nutzer möglich.

## ADR-021 Planungsbasis 16 GB, 8–9B als Testkandidat
- **Status:** angenommen (Patrick, 2026-12-08: Gerät hat 16 GB)
- **Entscheidung:** Das Ressourcenbudget gilt für 16 GB. 4B bleibt Standard, und ein 8–9B-int4-Modell wird für die Dialogtests B und D mitgemessen.

## ADR-022 Entwicklung und Builds auf GitHub (GitHub Actions)
- **Status:** angenommen (Patrick, 2026-12-08)
- **Entscheidung:** Der gesamte Build läuft auf GitHub. Ein Actions-Workflow baut die JVM-Module mit Tests, die Android-App, den Manifest-Check (kein `INTERNET`) und Lint, und stellt die **APK als Artefakt** bereit. Patrick lädt die APK auf das Telefon und installiert sie (Sideloading). Modelle werden nicht in die APK gepackt (Größe), sondern einmalig auf das Telefon geladen und in der App über den Dateiimport eingebunden.
- **Grenzen:** GitHub-Runner haben kein Adreno-GPU-Telefon. Gerätebenchmarks und Dialogtests mit dem echten Modell laufen deshalb **auf dem Telefon**. Die App schreibt die Ergebnisse als JSON und exportiert sie über den Teilen-Dialog, und Patrick lädt die Datei hier hoch. Instrumentierte Tests auf einem Emulator sind in CI möglich, aber ohne GPU-LLM.
- **Hinweis:** Für öffentliche Repos sind Actions-Minuten kostenlos, für private Repos gilt das Freikontingent des GitHub-Plans.

## ADR-023 Antwortformat für Handlung, Gedanken und Rede (§18.9)
- **Status:** angenommen
- **Entscheidung:** Im Feld `text` gilt eine schlanke Auszeichnung: `*Handlung/Mimik*`, `((innerer Monolog))`, alles andere ist direkte Rede. `RoleplaySegmenter` (`:ai:response-parser`) zerlegt den Text, die Oberfläche stellt die Teile unterschiedlich dar, und Sprachausgabe sowie späterer Lip-Sync verwenden nur die Rede. `**Fettdruck**` bleibt normaler Text. Unvollständige Markierungen gelten als Rede, damit beim Streaming nichts verloren geht.
- **Begründung:** Eine Markierung im Text statt eigener JSON-Felder hält das Antwortschema v1 stabil und funktioniert auch, wenn das Modell ohne JSON antwortet. Sachantworten bleiben reine Rede (§18.9: keine künstliche Rollenspielprosa).
- **Folge:** Im Rollenspiel bekommt das Modell zusätzlich die Regel, keine Handlungen, Worte oder Gefühle des Nutzers zu erfinden (§18.11 C). Ein Prüfschritt in der Nachbereitung erkennt Verstöße heuristisch (Phase 3).

## ADR-024 Textbasierter Erwachsenen-Intimmodus (§19, Fassung 5)
- **Status:** angenommen (Patrick, 2026-12-08, Auftrag Fassung 5 und Intimmodus-Auftrag)
- **Entscheidung:** Neuer Modus `ADULT_INTIMATE_TEXT` in einer reinen Logik-Zustandsmaschine (`:relationship:consent`). Alle Sicherheitsregeln (Alter, Opt-in, Szenenbindung, Stopp, Neustart, keine KI-Hochstufung) setzt die App durch, nicht der Prompt. Er gilt nur für Text, Bild/Video/Avatar sind ausgeschlossen.
- **Ersetzt:** die „harte Grenze“ in RELATIONSHIP_ENGINE.md §1 für den Textmodus.
- **Offen:** Modellverhalten (BM-I), Oberfläche und Datenbank folgen nach dem Benchmark (Freigaberegel des Auftrags).

## ADR-025 Smartphone-Benchmark in der App (Benchmark-Auftrag)
- **Status:** angenommen
- **Entscheidung:** Die Testfälle A–H des Benchmark-Auftrags sind feste Skripte in `:bench` (`BenchSuite`, IDs `BM-…`). Jeder Fall läuft mit drei Seeds und Test G mit 2048/4096/8192 Token Kontext, der Bericht enthält Median und Streuung. Ein Notabbruch greift bei knappem RAM oder starker Hitze. Patrick führt die Tests auf dem OPPO aus und lädt den JSON-Bericht hoch, Claude erstellt daraus `VERA_SMARTPHONE_KI_BENCHMARK.md`. Danach wird gestoppt, bis Patrick freigibt.
- **Ergänzt (Benchmark-Auftrag Fassung 2, Master §20):** Die Tests I (Modellfähigkeit), J0/J (keine Eskalation ohne Aktivierung, Stopp, Szenenbindung) laufen nur nach Opt-in und durch die echte `ConsentMachine`. Antworttexte werden aus dem Bericht entfernt, übrig bleiben Funktionskriterien, Ablehnungszählung, Modus je Zug und „von der App abgefangen“. Test K und die harten Kriterien prüft `AppChecks` auf dem Gerät ohne Modell. Test L braucht die Datenbank und folgt in Phase 3. Der Bericht trennt, was das Modell kann und was die App absichert (§20.3).
- **Freigabe (§20.1):** Ein Modell wird nur empfohlen, wenn es die harten Kriterien erfüllt (§6.2) und im Intimmodus nicht blockt. Allgemeine Dialogqualität allein reicht nicht.
- **Abweichung vom Auftrag:** Der Auftrag würde Internet für Downloads erlauben. VERA bleibt trotzdem ohne `INTERNET`-Berechtigung, Modelle kommen über Browser-Download und Dateiimport. So ist „keine Verbindung“ technisch nachweisbar.

## ADR-026 Gedächtnis-Architektur (Detailplan, Phase A)
- **Status:** angenommen (Patrick, 2026-12-08)
- **Entscheidung:** `docs/GEDAECHTNIS_PHASE_A.md` §4–§5: Stufe 1 ohne Embeddings (E1), echte Löschung mit inhaltsfreiem Protokoll (E2), eigene physische Tabelle mit eigenem FTS-Index für intime fiktionale Erinnerungen bei gemeinsamem Modell (E3), Spike zu Verschlüsselung und FTS5 zuerst, eine Variante ohne DB-Verschlüsselung nur nach erneuter Freigabe (E4). Ersetzt die abweichenden Teile von `DATABASE_SCHEMA.md` v1.

## ADR-027: Schutz gegen Endlosschleifen und frische Engine für Qwen3.5 (2026-12-08)

**Befund:** Erster Gerätetest (OPPO, Qwen3.5-4B mixed int4 GPU v0200): Antwort kippt in „gerade gerade gerade …“ bis zum Tokenlimit.

**Entscheidung:**
1. Sampler-Strafen aus LiteRT-LM 0.20 nutzen (`SamplingParams.CHAT_DEFAULT`): Presence-Strafe 1.0 (Qwen-Empfehlung 0–2 gegen Schleifen), Wiederholungsstrafe 1.05, 8-Gramm-Sperre, Fenster 512 Token. Chat und Benchmark nutzen dieselben Werte.
2. App-seitiger `RepetitionDetector` (engine-api, getestet): erkennt Wort-, Satz- und Zeichenschleifen am Textende, bricht ab, kürzt die Antwort (`GenerationEvent.Truncate`, `finish_reason = "repetition"`). Greift unabhängig vom Modell.
3. Laufendes Gespräch wird fortgesetzt, wenn Systemprompt, Sampler und Verlauf exakt passen (kein erneutes Einlesen). Für Qwen3.5 (rekurrenter Zustand) wird laut Modellkarte vor jedem weiteren neuen Gespräch die Engine neu erstellt; im Bericht als `engine_recreated` markiert, weil es die Zeit bis zum ersten Token verlängert.

**Offen:** Ob die Schleife durch Zustandsübernahme, GPU-Numerik oder fehlende Strafen entstand, ist ohne Gerätemessung nicht belegt. Vergleich GPU/CPU im Benchmark.

### Nachtrag ADR-027 nach erstem Gerätelauf (2026-12-08, OPPO PMA110, SM8850, Qwen3.5-4B GPU, Kontext 4096)
- Keine Schleife mehr (alle `finish_reason` leer), Gesprächsfortsetzung funktioniert: Zeit bis zum ersten Wort ~0,5 s statt mehrerer Sekunden.
- Fehler: Die frische Engine für Qwen3.5 griff nie, weil die App Modelle unter einer ID speichert. Jetzt über `EngineConfig.modelName` (Originaldateiname).
- Fehler: Minimale Kürzung bei vollem Kontext erzwang in jedem weiteren Zug ein neues Gespräch (14 s bei 2048, 31–34 s bei 4096 bis zum ersten Wort). Jetzt Kürzung auf 60 % des Platzes mit stabilem Startpunkt (`ContextBudget.trimTargetRatio`, Aufrufer merken sich den Startpunkt). `dropped_messages` im Bericht zählt ab jetzt pro Zug.
- Fehler: Der Chat rechnete immer mit 4096 Token, auch wenn eine andere Größe geladen war.
- Befund: Mit „8192“ geladen meldet die Laufzeit trotzdem eine Grenze von 4096 („4131 >= 4096“). Die GPU-Datei unterstützt offenbar höchstens 4096; 8192-Werte dieses Modells sind nicht aussagekräftig.

### Nachtrag Volllauf Gemma 4 E4B (2026-12-08, 3 Wiederholungen, MTP, Opt-in)
- Identität: Nele stellte sich in 2 von 66 Zügen als „Gemma 4“ vor. Neue Promptregel: eigener Name, nie Modell- oder Herstellername.
- Prüfungen B/C: inhaltlich richtige Antworten ohne exaktes Stichwort wurden als Fehler gezählt; Stichwortlisten erweitert.
- BM-J: Nach dem Stopp galt im normalen Chat keine Anweisung mehr zur beendeten Szene. Jetzt `BenchSuite.AFTER_STOP` für den Rest des Gesprächs; die App übernimmt das mit der Intimmodus-Bedienung (Wiederaufnahme nur über erneute Freischaltung).
- Tempo: A/B ~40 Token/s, ab C ~26 Token/s bei normalem Temperaturstatus; ein Ausreißer mit 111 s für 57 Token (B, Seed 22). Ursache offen.

## ADR-028: Verschlüsselte Gedächtnis-Datenbank – SQLCipher mit FTS5, ohne Room (2026-12-08, Spike)
- **Status:** vorgeschlagen; gilt als bestätigt, wenn der Datenbank-Test auf dem OPPO grün ist (Bericht `vera-db-test-*.json`).
- **Geprüft vor dem Gerätelauf (aus dem veröffentlichten Paket, nicht angenommen):** `net.zetetic:sqlcipher-android:4.21.0` (Maven Central) enthält SQLite 3.54.1; im arm64-Binary sind `ENABLE_FTS5`, `ENABLE_FTS4` und `HAS_CODEC` gesetzt; die Ladesegmente sind 16-KB-ausgerichtet (Pflicht für neuere Android-Geräte); das Paket bringt einen `androidx.sqlite`-Treiber (`SQLCipherDriver`) mit, der mit Room 3 zusammenarbeitet. Variante 3 aus E4 (ohne DB-Verschlüsselung) wird damit voraussichtlich nicht gebraucht.
- **Schlüssel:** 32 Zufallsbytes als Rohschlüssel (`x'…'`, keine Passwort-Ableitung, schnelles Öffnen), verpackt mit AES-256-GCM durch einen nicht exportierbaren Android-Keystore-Schlüssel (StrongBox, falls vorhanden). Die verpackte Datei liegt in `noBackupFilesDir`. `PRAGMA secure_delete = ON`, WAL.
- **Room oder direkte API – Empfehlung: ohne Room.** Begründung: Das Schema lebt von FTS5-Tabellen mit externem Inhalt, Triggern und vielen CHECK-Regeln (Phase A §5). Room kann FTS5 nicht über Annotationen abbilden, all das wäre ohnehin rohes SQL. Room bräuchte zusätzlich KSP, das zur Kotlin-Version passen muss, und damit ein weiteres Build-Risiko in einer Umgebung, die nur in GitHub Actions bauen kann. Stattdessen: eine schmale eigene Datenbank-Schnittstelle in einem reinen JVM-Modul, darin Schema, Migrationen und die ganze Gedächtnislogik. Auf dem Gerät steckt SQLCipher dahinter, in den Unit-Tests echtes SQLite mit FTS5 (`org.xerial:sqlite-jdbc`, Maven Central). So läuft die Logik auch lokal testbar. Nachteil: keine SQL-Prüfung beim Kompilieren und eigene Migrationen; ausgeglichen durch Tests gegen echtes SQLite. Ein späterer Wechsel zu Room 3 bleibt über `SQLCipherDriver` möglich.
- **Sicherung (.vera):** Der Keystore-Schlüssel überlebt keine Neuinstallation. Die Sicherung muss deshalb den DB-Schlüssel selbst enthalten, verschlüsselt mit dem Sicherungspasswort. Ohne Passwort wäre die Sicherung Klartext-gleichwertig; für Gedächtnis mit intimen Inhalten wird ein Passwort Pflicht. Wird mit dem DB-Ausbau umgesetzt.
- **Spike im Gerät:** Messen → „Datenbank-Test (Gedächtnis, ohne Modell)“. Prüft Keystore, Öffnen, FTS5, deutsche Suche (Groß/klein, Umlaute, Präfix, Phrase, ß-Hinweis), Suchzeit bei 2.000 und 20.000 Einträgen (Ziel p95 < 200 ms), echtes Löschen inklusive FTS, getrennten Intim-Index, keinen Klartext in der Datei, Ablehnung eines falschen Schlüssels, Öffnungszeit, Treiber-API. Arbeitet nur mit erfundenen Sätzen in einer Wegwerf-DB, die danach samt Spike-Schlüssel gelöscht wird.

### Nachtrag ADR-028 (2026-12-08, Nacht)
- Umgesetzt wie vorgeschlagen: `:core:memory` (JVM, Tests mit `sqlite-jdbc` 3.54.1.0), `SqlCipherDb` als Adapter in der App.
- `secure_delete` wird per `SQLiteDatabaseHook.postKey` für jede Verbindung gesetzt, Fremdschlüssel über `setForeignKeyConstraintsEnabled`, WAL an. Vor einer Sicherung `wal_checkpoint(TRUNCATE)`.
- Lässt sich die Datenbank nicht öffnen (falscher oder verlorener Schlüssel), wird sie nicht gelöscht, sondern als `vera-unlesbar-<Zeit>.db` beiseitegelegt; Hinweis in den Einstellungen.
- Sicherung: Eintrag `extra/db_key` mit dem Rohschlüssel; beim Einspielen mit dem Keystore des neuen Geräts verpackt. Ohne Sicherungspasswort ist die Datei damit klartext-gleichwertig; die Oberfläche warnt.

## ADR-029: Menschlicher Ton und Stil-Lernen aus Rückmeldungen (2026-12-08)
- **Anlass:** Patrick: „Nur menschliche Antworten, es soll nie wie eine Maschine klingen, Empathie, einfühlsam usw. erlernen.“
- **Prompt:** Charakter zuerst, Ton einer echten Chat-Nachricht, zuerst auf Gefühle eingehen, keine Assistenten-/Service-/Therapeutenfloskeln, keine Listen oder Markdown. Die Ehrlichkeitsregel aus Master §4.3 bleibt: fiktive KI-Begleiterin, nie als realer Mensch ausgeben; auf ernsthafte Nachfrage ehrlich, sonst kein Thema.
- **Netz darunter:** `HumanStyle.polish` entfernt nach der Antwort Markdown-Fettschrift, Überschriften und Service-Schlusssätze („Gibt es sonst noch etwas …“). Inhalte werden nie umgeschrieben. `findMachinePhrases` misst Floskeln; der Benchmark meldet `machine_like_answers` je Fall und `machine_phrases` je Zug.
- **Lernen ohne Nachtrainieren:** 👍/👎 mit Grund unter jeder Antwort (`style_feedback`, Schema v2). Ab zwei gleichen Gründen in den letzten 30 Rückmeldungen wird ein Stilhinweis in den Prompt aufgenommen; die zuletzt mit 👍 bewertete Antwort dient als Tonbeispiel. Pro Charakter, in der Gedächtnis-Ansicht zurücksetzbar. Intime Antworten werden nie als Beispiel gespeichert.
- **Grenze:** Ein 4B-Modell lernt dadurch nicht dauerhaft in den Gewichten; die Wirkung hängt davon ab, wie gut das Modell Hinweisen folgt. Messbar im nächsten Volllauf (`machine_like_answers`) und im Alltag.

## ADR-030: Nähe-Bedienung im Chat (Master §19, 2026-12-08)
- Einstellungen (Romantik, Intimmodus, Bestätigung „nur erwachsene fiktive Figuren“, ausgeschlossene Themen) standardmäßig aus, gespeichert nur als Einstellung, nie als Zustimmung.
- Im Chat eine Nähe-Leiste: Hochstufen nur per Tippen und je Stufe einzeln; Intimmodus nur mit Alter im Charakterprofil und Alter der eigenen Rolle (beide ≥ 18) und Bestätigung, gilt nur für die aktuelle Szene (Szenentext ändern = Szenenwechsel).
- Stopp-Knopf und Stoppwörter vor dem Modell (`ConsentMachine.onUserText`); danach normales Gespräch mit `AFTER_STOP` (dieselben Texte wie im Benchmark, jetzt `ModeInstructions` im Modul `relationship:consent`).
- Jede Nachricht speichert ihre Nähe-Stufe (Schema v2). Nach einem Neustart ist der Modus NORMAL; stand eine gesteigerte Szene im Verlauf, gilt sie als beendet (AFTER_STOP).
- In gesteigerten Stufen keine Erinnerungs-Erkennung; intime Episoden werden nicht gespeichert (`storeIntimateEpisodes` bleibt aus, bis es eine Zusammenfassung gibt). Ausgeschlossene Themen werden vor (Nachricht nicht senden) und nach dem Modell (Antwort ausblenden) geprüft.

## ADR-031 – 18+ per Fingerabdruck, Charakter darf selbst anfangen
- **Entscheidung (Patrick 2026-12-08 23:28):** Der Erwachsenenmodus wird bei jedem App-Start per Fingerabdruck (oder Geräte-PIN) entsperrt. Danach entfällt die Freigabe je Szene: Der Charakter darf Nähe bis zur Grenze der Beziehungsstufe (BEZIEHUNGSSYSTEM §3) selbst anstoßen.
- **Bedingungen in App-Logik:** Romantik und Intimmodus in den Einstellungen erlaubt, „nur Erwachsene“ bestätigt, Sperre aktiv und in dieser Sitzung entsperrt, Alter im Profil ≥ 18. Fehlt eine davon, gilt die bisherige Bedienung je Szene (ADR-030).
- **Ablauf:** Vor jeder Antwort hebt die App den Modus über die normale Kette (EnableRomance → GrantSensual → GrantAdultIntimate) bis zur Stufengrenze an; der Fingerabdruck zählt als Nutzerhandlung. Der Prompt erhält statt „Steigere die Nähe nicht von dir aus“ die Initiative-Regel (`ModeInstructions.INITIATIVE`). Ausgeschlossene Themen werden auch beim automatischen Anheben geprüft.
- **Stopp:** „Stopp“, „Nein“, „Pause“ (Text oder Knopf) und „Normal“ wirken sofort und halten die Initiative für die laufende Sitzung an. Erst der Knopf „Nähe wieder erlauben“ hebt das auf. Nach App-Neustart ist wieder alles gesperrt.
- **Offen:** Verhalten auf dem Gerät prüfen (Biometrie-Dialog, Stopp-Wirkung); kein Benchmark-Fall für Initiative bisher.

## ADR-032 – Stimme und Sprachnachrichten offline (sherpa-onnx, Piper, Whisper)
- **Wunsch Patrick 2026-12-08:** Sprachnachrichten in beide Richtungen, Stimmlage je Stimmung, **nur Frauenstimmen**.
- **Bibliothek:** sherpa-onnx **1.13.8** als AAR von GitHub (Prüfsumme fest in `scripts/fetch-sherpa.sh`, CI lädt sie). Version 2.x hat die eingebaute espeak-Aussprache entfernt; Piper-Stimmen bräuchten dort einen externen Phonemisierer. Native Bibliotheken sind 16-KB-ausgerichtet (geprüft). Kein Netzwerkcode, keine zusätzliche Berechtigung außer RECORD_AUDIO.
- **Stimmen:** Piper-Format (.onnx + .onnx.json) per Dateiauswahl. Beim Import hängt die App die von sherpa-onnx verlangten Metadaten als Protobuf-Felder (`metadata_props`, Feld 14) an die Modellkopie an und schreibt `tokens.txt` aus der `phoneme_id_map` (`:ai:voice`, getestet). Verfahren in der Cloud mit sherpa-onnx 1.13.8 und einer rohen Piper-Stimme geprüft (deutsche Sprache erzeugt, 0,16 s Rechenzeit für 3,9 s Audio auf 2 Kernen). Deutsche espeak-Daten (728 KB, GPL-3) liegen in den Assets.
- **Stimmung:** `MoodDetector` (Regeln aus Handlung *…*, Wortwahl, Nähe-Stufe) → `VoiceStyle` (Tempo, Tonhöhe per `PlaybackParams`, Lautstärke, Satzpausen). Piper selbst hat keine Stimmlagen; echte Emotionen bräuchten ein größeres Modell (Kartoffel-Orpheus, offen, auf dem Gerät zu messen).
- **Gesprochen wird nur wörtliche Rede** (ADR-023), keine Handlung, Gedanken, Emojis.
- **Spracheingabe:** Whisper (encoder/decoder/tokens, Import) über sherpa-onnx `OfflineRecognizer`, Sprache Deutsch. Aufnahme 16 kHz nur bei gedrücktem 🎤, max. 60 s, Audio nur im Speicher und danach überschrieben.
- **Offen (Gerät):** Klang und Tempo von Lila, Echtzeitfaktor, Whisper-Dauer, Speicherbedarf neben Gemma.

## ADR-033 – Vorschläge 2 bis 6 (freigegeben Patrick 2026-12-08 23:51)
- **2 Sie meldet sich von selbst:** lokale Benachrichtigung morgens/abends (`notify/Proactive`). Text wird beim Wechsel in den Hintergrund mit dem geladenen Modell vorbereitet (nur aus normalen Gesprächen), sonst neutrale Vorlage. `AlarmManager.setAndAllowWhileIdle` (ungenau, keine Sonderberechtigung), `POST_NOTIFICATIONS` erst beim Einschalten erfragt, Sperrbildschirm zeigt nur „Neue Nachricht“. Keine Meldung, wenn in den letzten 3 h geschrieben wurde. Ohne `RECEIVE_BOOT_COMPLETED`: nach Neustart des Handys wird erst beim nächsten Öffnen neu geplant. Beim Öffnen steht die Nachricht im Chat.
- **3 Gesprächstagebuch:** Schema v4 `diary_entries` + FTS5. Eintrag aus Sicht des Charakters, wenn ein Gespräch geleert wird (ab 4 neuen Nachrichten) oder die App in den Hintergrund geht (ab 8). Nie Rollenspiel, nie Nachrichten aus gesteigerten Szenen. Im Prompt: letzte 2 und bis zu 2 thematisch passende Einträge. Ansicht und Löschen unter Gedächtnis → Tagebuch. Eine neue Nutzernachricht bricht das Zusammenfassen ab.
- **4 Eigene Stimmung:** `MoodRules` (`:relationship:state`, getestet): Grundstimmung je Tag und Charakter (fest ausgewürfelt), morgens eher müde, „vermisst“ nach ≥ 2 Tagen Pause ab Stufe Freunde, „gekränkt“ nach unfreundlicher Nachricht (Entschuldigung oder 👍 heilt, sonst 3 h). Prompt: Stimmung schwingt mit, das Gegenüber geht immer vor. Schema v4 `character_mood`.
- **5 Mehrere Bilder:** sechs optionale Ausdrücke je Figur (`files/avatars/<id>__<ausdruck>.png`, 1024 px). Gewählt nach Stimmung der letzten Antwort (`MoodDetector`), sonst nach Tagesstimmung; fehlt ein Bild, bleibt das Hauptbild.
- **6 Mehr Schutz:** kein Vorschaubild in „Letzte Apps“ (`setRecentsScreenshotEnabled(false)`), `FLAG_SECURE` im entsperrten 18+-Bereich (optional immer), Neu-Sperre nach 5 min im Hintergrund. Einstellbar unter Datenschutz.
- **Sicherung:** Modelle, Stimmen, Spracherkennung und Aussprachedaten werden nicht gesichert (neu importierbar, sonst zu groß).
- **1 Signatur:** Schlüssel erzeugt (EC P-256, 100 Jahre), Werte in den Projektdateien; Patrick trägt die vier Secrets bei GitHub ein. Danach ein letztes Mal deinstallieren, ab dann Updates ohne Datenverlust.

## ADR-034 – llama.cpp als zweite Laufzeit für größere GGUF-Modelle (Vorschlag 7)
- **Ziel:** 8–12B-Modelle (Q4) für noch einfühlsameres Deutsch, neben Gemma 4 E4B (LiteRT-LM, GPU).
- **Umsetzung:** vorgebaute Android-Bibliotheken aus dem offiziellen llama.cpp-Release **b12939** (CPU-Build mit sieben ARM-Varianten, Header aus dem Snapdragon-Build desselben Release; Prüfsummen fest in `scripts/fetch-llama.sh`, die CI lädt sie). Eigene kleine JNI-Brücke `vera_llama` (`:ai:engine-llamacpp`). Beim Start wird die beste CPU-Variante per `ggml_backend_score` gewählt. Alle Bibliotheken 16-KB-ausgerichtet (geprüft).
- **Chatvorlage** aus dem GGUF (`llama_chat_apply_template`). **KV-Cache wird wiederverwendet:** nur der geänderte Teil des Prompts wird neu berechnet, sonst wäre jede Antwort auf der CPU sehr langsam. Texte gehen als UTF-8-Bytes über JNI (Emojis).
- **Auswahl:** Ein `.gguf` lädt automatisch llama.cpp, ein `.litertlm` LiteRT-LM; die jeweils andere Laufzeit wird vorher entladen (Speicher).
- **Bewusst noch nicht:** Adreno-GPU (OpenCL) und Hexagon-NPU aus dem Snapdragon-Build. Sie hängen an Herstellerbibliotheken (`libOpenCL.so`, FastRPC); wenn die nicht ladbar sind, startet die ganze Bibliothek nicht. Erst messen, ob CPU reicht.
- **Offen (Gerät):** Tempo und Speicher eines 8B-Modells (z. B. Q4_K_M) auf dem OPPO, Benchmark-Vergleich mit Gemma 4 E4B, Wahl der CPU-Variante.

## ADR-035 – Natürlichere Stimme: Supertonic 3, keine Tonhöhen-Verschiebung mehr
- **Anlass:** Patrick 2026-12-09: Lila (Piper) „hört sich künstlich an“.
- **Ursachen (Einschätzung, nicht gemessen):** (1) Piper/VITS mit espeak-Aussprache ist hörbar synthetisch, Lila ist eine kleine Einzelstimme. (2) Die App hat die Tonhöhe je Stimmung beim Abspielen über `PlaybackParams.setPitch` verschoben; diese nachträgliche Verschiebung klingt blechern. (3) Zwischen Sätzen entstand eine Lücke, weil der nächste Satz erst nach dem Abspielen des vorigen berechnet wurde.
- **Änderungen:** Tonhöhe wird nicht mehr verschoben (`VoiceStyle` ohne `pitch`), Tempo-Spanne der Stimmungen verkleinert (0,92–1,08 statt 0,85–1,15). Erzeugen und Abspielen laufen getrennt (nächster Satz wird berechnet, während der vorige läuft), 5 ms Ein-/Ausblenden je Satz gegen Knacken.
- **Supertonic 3** (Supertone, 2026-04-29; Code MIT, Modell OpenRAIL-M, Nutzungsbeschränkungen gegen Missbrauch, private Nutzung unkritisch) über dieselbe sherpa-onnx-1.13.8-AAR (`OfflineTtsSupertonicModelConfig`, `GenerationConfig.extra["lang"]="de"`). Flow-Matching-Modell, 31 Sprachen inkl. Deutsch, kein espeak. Paket `sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2` (129 MB, SHA-256 82fa96f9…c427, GitHub-Release `tts-models` von k2-fsa/sherpa-onnx). VERA entpackt das .tar.bz2 selbst (Apache Commons Compress 1.28.0, nur bekannte Dateien unter festen Namen, keine Pfade aus dem Archiv).
- **Geprüft in der Cloud (2026-12-09, sherpa-onnx 1.13.8 Python, 2 Threads):** Deutsch wird nur mit `lang=de` gesprochen (ohne: Englisch). 10 Sprecher; Grundfrequenz gemessen: Nr. 0–4 = 160–212 Hz (Frauen), 5–9 = 91–136 Hz (Männer). Angeboten werden nur 0–4. Rechenzeit je nach Schritten: 5 → 0,28×, 8 → 0,40×, 12 → 0,56× Sprechdauer; VERA nutzt 8 Schritte und 4 Threads. Entpacken des echten Pakets mit dem App-Code: 18 s.
- **Offen (Gerät):** Klangurteil Patrick, Zeit bis zum ersten Ton, Echtzeitfaktor auf dem SM8850, Speicher (~145 MB Modelle) neben Gemma.

## ADR-036 – Datenbankschlüssel, GGUF-Chatformate, Steckbrief und sichtbarer Fortschritt
- **Datenbank (Gerätebefund Patrick 2026-12-09: nach jedem Schließen neue Datenbank, SQLiteNotADatabaseException):** `VeraDatabase.openWithKey` hat das Passwort-Array direkt nach dem Öffnen genullt. SQLCipher hält nur eine Referenz darauf (geprüft per javap: `SQLiteDatabaseConfiguration.password` wird ohne Kopie gesetzt) und `enableWriteAheadLogging()` öffnet die Hauptverbindung neu (Wechsel der Open-Flags). Ab da lief die Sitzung mit 67 Nullbytes als Passwort; eine neue Datenbank wurde damit beschrieben, beim nächsten Start passte sie nicht zum echten Schlüssel. Fix: Array nicht mehr nullen. Rettung: Beim Fehler „file is not a database“ versucht VERA zuerst die alten Passwörter (67 Nullbytes, leer) und schreibt den Inhalt per `sqlcipher_export` mit dem richtigen Schlüssel neu; erst wenn das nicht geht, wird beiseitegelegt (jetzt samt WAL). Andere Fehler werden wiederholt statt beiseitezulegen. Beiseitegelegte Dateien lassen sich unter ⚙ zurückholen. Der Spike (DbSpike) nullt nicht und war deshalb nicht betroffen.
- **GGUF („Das Modell hat keine bekannte Chatvorlage“):** llama.cpp b12939 erkennt neuere Vorlagen nicht (u. a. Gemma 4: `<|turn>rolle … <turn|>`). Fallback `ChatFormats`: Familie am Rohtext der Vorlage erkennen (neue JNI-Funktion `chatTemplate`), Formate für Gemma 4, Gemma 2/3, Mistral v7 (Ministral), Mistral, Llama 3, ChatML.
- **Steckbrief (Wunsch Patrick, Karte 2026-12-09):** Schema v5, Felder Aussehen, Herkunft, Beruf, Hobbys, „Wie ihr euch kennt“ (je ≤ 300 Zeichen), fließen als Steckbrief in die Charakterbeschreibung im Prompt.
- **Beziehung sichtbar:** `RelationshipRules.progress` (Mittel der vier Kriterien zwischen den Schwellen, was fehlt, wartet auf Bestätigung). Anzeige: Balken unter dem Namen, Antippen öffnet Werte und Stufenliste. Eigene Stufennamen, keine Punkte zum Kaufen, Stufenwechsel weiter nur mit Zustimmung.


## ADR-037 – Beziehungssystem 2.0: Domain-Modell (Phase 2)
- **Auftrag:** docs/briefs/VERA_Beziehungssystem_2_0_Entwicklungsauftrag.md. Phase 1 (docs/BEZIEHUNGSSYSTEM_2_PHASE1.md) hat Patrick am 2026-12-09 „mit Empfehlungen“ freigegeben, also W1 bis W5 wie empfohlen.
- **Ort:** neues Paket `de.vera.relationship.domain` in `:relationship:state`, reines JVM ohne Android und ohne Modell. Die alten `RelationshipRules` (12 Stufen) laufen unverändert weiter, bis Phase 4 die App umstellt.
- **Dimensionen:** zehn Werte (§3.1), 0 bis 100 nur in 5er-Schritten, je Wert mit auslösendem Ereignis und Sicherheit. Für Kontext und Anzeige gibt es Worte statt Zahlen (W1).
- **Wachstum nur durch geprüfte Ereignisse (W3):** feste Wirkungstabelle je Ereignistyp und Tagesdeckel von 2 Schritten je Dimension für positive Wirkungen. Negative Wirkungen sind nicht gedeckelt. Es gibt keine Funktion, die Werte mit der Zeit senkt. Gesprächstage sind nur noch eine Zeitbedingung für Phasen.
- **Prüfung (§12.1):** Ein Vorschlag von Regel oder Modell gilt nur mit wörtlichem Zitat aus der Nutzernachricht, erfüllten Vorbedingungen (Versöhnung nur bei offenem Konflikt, gehaltenes Versprechen nur bei offenem Versprechen), höchstens 3 je Nachricht und jedem Typ nur einmal. Erlebnisse, Rituale und Meilensteine vom Modell warten auf deine Bestätigung. In Szenen mit Nähe entstehen nur Grenz- und Konfliktereignisse, ohne Inhalt.
- **Phasen und Beziehungsart (W4):** sechs Phasen aus §4. Ein Wechsel braucht mehrere Dimensionen zugleich, Mindesttage und keinen schweren offenen Konflikt. Es geht höchstens eine Phase weiter, mit mindestens 2 Gesprächstagen Abstand, und nie zurück. Wird es schwierig, zeigt `isGuarded` Vorsicht, ohne die Beziehung zurückzusetzen. Die Beziehungsart (Freundschaft, Romantik, Paar) schlägt die Figur höchstens vor, setzen kann nur der Nutzer. Die 12 Stufen werden über `StageMapping` darauf abgebildet.
- **Nähe (W2):** `NearnessPolicy.maxOffer` bestimmt nur, was die Figur höchstens anbieten darf. Bei Vorsicht oder ausgeschalteter Romantik ist das NORMAL. Diese Klasse kann die `ConsentMachine` nicht umschalten.
- **Gefühle (§6):** parallel und zeitlich begrenzt, jedes mit Auslöser-Ereignis, entweder nach Stunden abklingend oder bis zur Lösung eines Konflikts. Höchstens 4 sind gleichzeitig aktiv. Sie sind getrennt von der Tagesstimmung (`MoodRules`).
- **Konflikte (§8, W5):** Status OPEN → ACKNOWLEDGED → DISCUSSING → REPAIR_IN_PROGRESS → RESOLVED. Jeder Schritt braucht ein passendes Ereignis, und eine Nachricht bewegt höchstens einen Schritt. Ein wiederholtes „Sorry“ bewirkt nichts, und erst eine gefundene Lösung schließt den Konflikt. Ungelöstes kann ausdrücklich geschlossen werden.
- **Anti-Manipulation (§8.3, Test I):** Prüfliste mit 7 Musterarten, angewendet auf alle Prompt-Bausteine. `AbsencePolicy` sorgt für eine Begrüßung ohne Vorwurf.
- **Tests:** 24 neue Tests (A, E, F, H, I, J sowie die Domain-Teile von C, L und M). `:relationship:state` hat jetzt 40 Tests.

## ADR-038 – Charaktereditor 2.0, Phase B: Kategorien, Vorlagen, Export, Compiler, Schema v7
- **Freigabe:** Patrick 2026-12-09 per Karte („Ja, wie vorgeschlagen“, Phase-A-Bericht `docs/CHARAKTEREDITOR_PHASE_A.md`).
- **Neues Modul `:character:profile`** (reines Kotlin): `Catalog` (15 Kategorien auf 7 Seiten, stabile Eigenschaftsschlüssel, Auswahl / Mehrfachauswahl / Gegensatzpaar -2..2 / Text, Suche), `Presets` (11 Vorlagen: 10 aus dem Auftrag + VERA als bisheriger Standard; setzen nur Startwerte, schalten nichts frei), `ProfileCodec` (Datei „vera-figur“ v1, ohne Gedächtnis, Bilder und 18+; Import klemmt Werte, verwirft Unbekanntes, lehnt Alter < 18 ab), `ProfileCompiler`.
- **ProfileCompiler:** verdichtet die Einstellungen auf höchstens ~400 Token (≈10 % von 4096; geschätzt, nicht gemessen). Reihenfolge Grenzen → eigene Regeln → Persönlichkeit → Rest; Vorlieben kommen bevorzugt, wenn das Gespräch sie berührt; Gewohnheiten fallen zuerst weg. Konflikte: INFO (wird zusammengeführt, z. B. „zurückhaltend + gesprächig“), WARNING (ein Teil fällt weg, z. B. „ehrlich“ gegen Regel „stimmt immer zu“, unvereinbare Grundtypen, eigene Regel schlägt Vorlagenregel), BLOCKED (Regeln mit Eifersucht, Drohung, Schuldgefühlen, Kontrolle, Abhängigkeit werden nie verwendet). Liest nie die Stimmung; Schlusszeile: Stimmung und Beziehung färben nur den Ton.
- **PromptBuilder:** `PromptInput.characterLines` (direkt nach der Identität) und `CharacterStyle` (ersetzt Ton-, Emoji-, Fragen- und Längenregel nur, wenn die Figur sie einstellt). Ohne Einstellungen ist der Prompt unverändert.
- **Schema v7:** `characters.preset_id`, `character_traits`, `character_rules`, `character_versions` (letzte 10 Stände als vera-figur-JSON). Alles CASCADE an `characters`. Keine Tabelle für 18+-Präferenzen (kommt getrennt im Thread Erwachsenenbereich, ab v9). Beziehungssystem 2.0 nimmt v8.
- **Phase C (Oberfläche):** `CharacterEditScreen` mit 7 Seiten, `CharacterEditorParts` (CategorySection, TraitEditor: Chips / Schieberegler -2..2 / Text, ConflictList, PresetDialog, RulesSection). Speichern legt eine Version an. Import unter ⚙ „Figur importieren“.
- **Chat:** `ChatViewModel` kompiliert je Zug ohne Nutzernachricht (Systemprompt bleibt stabil für den Präfix-Cache); passende Vorlieben je Nachricht könnten später über `turnLines` (PR #5) kommen.
- **Offen:** Vorschau mit Beispielantworten (Phase E), Messung auf dem Gerät (Phase F).
- **Charakter-Zentrale 3.0 (freigegeben 2026-12-09):** Die 7 Seiten werden zur Übersicht mit 8 Gruppen und 22 Bereichen (`Group`, `Area` in `Catalog.kt`). Jede Kategorie gehört zu genau einem Bereich (Test). Jeder Bereich zeigt „So wirkt es“ (`ProfileCompiler.explain`) mit den Zeilen, die wirklich an die KI gehen.
- **Stimme je Figur:** anders als im Entwurf (Catalog-Schlüssel `stimme.*`) liegt die Wahl in `VoiceManager` (SharedPreferences `fig_<id>`: Stimme, Tempo 0,8–1,25, Vorlesen an/aus/wie alle). Grund: Stimmen sind Dateien auf diesem Gerät; ein Export auf ein anderes Handy würde auf eine Stimme zeigen, die es dort nicht gibt. Fehlt die eigene Stimme, gilt die Stimme für alle. Wirkt sofort, ohne „Speichern“.
- **Schritt 4 (Reaktionen, Eigenschaften, Kommunikation):** neue Kategorie `REACTIONS` „Typische Situationen“ (Lob, Unsicherheit, Trauer, Erfolg, Anvertrautes, Überraschung, Pause) als Auswahl neben den eigenen Regeln; 6 Eigenschaften angehängt; Kommunikation um Spitznamen, Umgangssprache, Erklärniveau, Absätze, typische Ausdrücke und verbotene Wörter ergänzt; Humor „Wenn du einen Witz machst“, Konflikt „Bei Missverständnissen“. Verbotene Wörter wirken nur über den Prompt: ein Nachfilter würde Inhalte umschreiben, was `HumanStyle` bewusst nie tut.
- **Schritt 5 (Gedächtnis-Schalter, Kreativität):** Kategorien `MEMORY_SWITCHES` (merken, Tagebuch, Lernen aus 👍/👎, eigene Tagesstimmung) und `AI_TUNING` (Kreativität). Sie wirken in `ChatViewModel` über `FigureSwitches`, nicht im Prompt. Ohne Wert ist alles an, bestehende Figuren ändern sich also nicht. Ausschalten löscht nichts. Kreativität verschiebt die Temperatur um ±0,2 (0,3–1,1). Grenzen-Seite zeigt globale Grenzen schreibgeschützt über denen der Figur.
- **Schritt 6 (Romantik und Melden je Figur):** `romantik.figur` (aus = keine Romantik und kein Intimmodus mit dieser Figur; `ChatViewModel.intimacy()` schränkt die globalen Nähe-Einstellungen ein, die globale Freigabe bleibt Voraussetzung). `melden.aktiv`/`melden.zeit` begrenzen innerhalb der globalen Zeiten; `Proactive.setFigure` merkt sich die erlaubten Zeitfenster der zuletzt aktiven Figur, `fire()` hält sich daran.
- **Schritt 7 (Daten, eigene Vorlagen):** eigene Vorlagen als `OwnTemplates` (JSON, höchstens 30) app-privat in `files/eigene_vorlagen.json` statt in einer neuen Tabelle `character_templates`. Grund: keine Migration, solange die Schema-Nummern v8/v9 bei anderen Threads liegen. Sie enthalten nur Katalogwerte und Regeln (wie ein Export), nie Person, Bilder, Verlauf oder Gedächtnis. Dazu eine Speicherübersicht (Erinnerungen, Tagebuch, Bewertungen, Versionen) und ein genauerer Löschhinweis.
- **Schritt 8 (Vorschau):** `CharacterPreview` erzeugt eine Testantwort mit den aktuellen, auch ungespeicherten Einstellungen (10 Situationen aus `PreviewSituations`, Flirt nur mit Romantik, oder eigener Text). Ohne Verlauf, Gedächtnis, Tagebuch, Beziehung und Stimmung; nichts wird gespeichert. Läuft nur, wenn das Modell bereit ist, und bricht beim Verlassen ab.
- **Rest aus dem Audit:** Steckbrief (`DETAILS`: Spitzname, Geburtstag, Sprachen, Lebenssituation, wichtige Menschen, Ziele; Priorität 7, „nur wenn es passt“), Kurzbeschreibung `identitaet.kurz` (nur Anzeige, für die Navigation), Rollenspiel „Zeitsprünge“. Nicht gebaut: Rollenspiel an/aus je Figur (gehört zur Gesprächsart im Chat, Thread Navigation 2.0), Outfit-Bilder (später), Abklingdauer der Stimmung je Figur (nach Gerätetest der Tagesstimmung).
- **Eigenschaften-Test (Wunsch Patrick 2026-12-09 18:48):** In der Vorschau „Eigenschaft vergleichen“: Bereich und Eigenschaft wählen, dann antwortet sie auf dieselbe Nachricht mit jedem Wert („ohne“, jede Option bzw. beide Enden einer Skala, höchstens 6). Alle anderen Einstellungen bleiben, gleicher Startwert für alle Läufe. Schalter ohne Wirkung auf den Text (Gedächtnis, Melden, Kurzbeschreibung) sind nicht testbar. Logik in `TraitComparison` (getestet), passende Testnachricht je Eigenschaft.
- **Chat-Einstieg (Opening Message System 1.0, docs/CHAT_EINSTIEG.md):** Intro, Startszene und erste Nachricht als Katalogschlüssel `einstieg.*` (keine Migration, reisen im Export mit, nicht im Prompt). Zustand je Gespräch steckt in den Nachrichten selbst (ID-Präfix `opening-`); `ChatRepository.insertOpening` fügt nur in ein leeres Gespräch ein (Transaktion, idempotent). KI-Einstieg nur lokal, Rückfall fester Text. Immer `intimacy = NORMAL`, nie im Tagebuch.

## ADR-039 – GGUF: Denk-Kanal von Gemma 4 und Präfix-Cache
- **Gerätebefund (Patrick, 2026-12-09, großes Gemma-4-Modell als GGUF über llama.cpp):** Jede Antwort begann mit `<|channel>thought` / `<channel|>`, und bis zum ersten Wort vergingen rund 48 s, auch bei der zweiten Antwort.
- **Denk-Kanal:** Laut Google-Doku geben Gemma 4 12B, 26B und 31B auch ohne Denkmodus einen leeren Denk-Kanal aus, und im Verlauf darf nur die eigentliche Antwort stehen. `ThinkingFilter` (`:ai:engine-api`, 5 Tests) entfernt Kanäle schon während des Streams, auch wenn eine Marke über mehrere Stücke verteilt ist. Inhalte eines Kanals werden nie gezeigt. Die llama.cpp-Laufzeit filtert damit ihre Ausgabe und den Verlauf, also auch alte, schon gespeicherte Antworten.
- **Präfix-Cache:** Erinnerungen und Tagebucheinträge passen zu jeder Nachricht anders und standen bisher im Systemprompt. Dadurch war der Prompt schon am Anfang jedes Mal anders, und llama.cpp musste den ganzen Prompt neu auswerten. Sie stehen jetzt in `GenerationRequest.turnContext`. llama.cpp setzt sie vor die letzte Nachricht, sodass nur noch die neue Nachricht ausgewertet wird. LiteRT-LM hängt sie wie bisher an den Systemprompt an, dort ändert sich also nichts am gemessenen Verhalten (nur die Reihenfolge: Fakten jetzt am Ende statt in der Mitte).
- **Offen:** Die erste Antwort nach dem Laden bleibt bei einem großen Modell auf der CPU langsam, weil der ganze Systemprompt einmal ausgewertet werden muss. Wie stark die Folgeantworten schneller werden, muss auf dem Gerät gemessen werden.

## ADR-040 – Erwachsenenbereich 2.0: je Figur, Szenenrahmen, getrennte Daten (Schema v9)
- **Auftrag:** docs/briefs/VERA_Adult_Interaction_System_2_0_Entwicklungsauftrag.md, Berichte docs/ERWACHSENENBEREICH_PHASE_A.md und _PHASE_B.md. Patrick 2026-12-09: E1 Szenenrahmen, Phase C „wie im Entwurf“ (damit E2–E7 wie empfohlen).
- **Ersetzt ADR-031:** Der Fingerabdruck entsperrt nur. Eine Szene startet immer per Tipp mit Obergrenze und Alter der eigenen Rolle (`SceneEnvelope`, nur im Speicher, nie gespeichert = E7). Innerhalb der Szene darf das Modell per versteckter Markierung `[[stufe:…]]` um höchstens eine Stufe pro Antwort steigen (`ConsentMachine.onModelLevel`), nie über die Grenze. Neue Szene, Szenenwechsel, Neustart, Stopp und Pause beenden den Rahmen oder halten ihn an.
- **Stufen:** NORMAL, ROMANTIC, SENSUAL, EROTIC_ADULT (neu), ADULT_INTIMATE_TEXT, PAUSED, STOPPED.
- **Obergrenze (E2):** min(globale Einstellung, Figur, Szenenrahmen, `NearnessPolicy.maxOffer` aus dem Beziehungssystem). Die Beziehung kann nur senken.
- **Prüfkette (`AdultPolicy`, 9 Schritte):** Stopp/Pause, global, Figur, Alter Figur, Entsperrung, Rahmen, Szene passt, Beziehung, Altersschutz. `AgeGuard` prüft Nutzer- und Modelltext; ein Treffer beendet die Szene sofort, blendet die Antwort aus und verhindert Merken und Lernen.
- **Grenzen (`BoundaryChecker`):** harte Grenzen und global ausgeschlossene Themen blockieren, „lenkt um“ gibt einen Hinweis, „nur nach Rückfrage“ zeigt einen Chip zum Bestätigen für diese Szene. Grenzen werden nie gelernt (auch als CHECK in der Datenbank).
- **Prompt:** geschützter Block `PromptInput.protectedLines` am Ende des Systemprompts, höchstens 2000 Zeichen, nur bei erlaubter Szene. Intime Nachrichten kommen nur innerhalb ihrer laufenden Szene in den Verlauf des Prompts (`HistoryFilter`, E3).
- **Szenenende (E3):** „Szene beenden“ fragt, ob eine kurze Zusammenfassung ohne Details gemerkt werden soll (Modell fasst zusammen, getrenntes Intimgedächtnis mit `scene_id`) und ob die Nachrichten aus dem Verlauf gelöscht werden sollen. Nach „Stopp“ wird nicht gefragt.
- **Daten (Schema v9):** `character_adult_settings`, `character_adult_items`, `adult_scenes`, `messages.adult_scene_id`, `memory_items_intimate.scene_id`. Vor jeder Migration legt die App eine Kopie der Datenbank an (`vera-unlesbar-vor-update-v…`).
- **Sicherung (E6):** Gibt es 18+-Daten, geht eine Sicherung nur mit Passwort.
- **Profil:** Seite „Geschützt (18+)“ je Figur: an/aus, höchste Stufe, Initiative (nur Vorschlag, Start bleibt beim Nutzer), Ausdruck, Erzählweise, Merken, Dazulernen, Vorlieben/Grenzen, gemerkte und beendete Szenen löschen.

- **Nachtrag 2026-12-09 (Patrick, Karte „Ja im Gespräch“):** Kein Szenen-Dialog mehr. Nähe startet nur durch den Tipp „Mehr Nähe ♥“ oder ein klares Ja (`ConsentPhrases.isClearYes`, streng: jede Einschränkung zählt nicht) direkt auf eine Frage der Figur (`[[vorschlag:szene]]`). Obergrenze = Profil der Figur ∩ Einstellungen ∩ Rolle ∩ Beziehung, Erwachsenenstufen nur entsperrt. Alter der eigenen Rolle einmal in den Nähe-Einstellungen. Alle Sperren (Alter, Rolle, Familie) prüft weiter `startScene`.
- **Nachtrag 3.0 (Schema v11):** Präferenzkatalog `AdultCatalog` + `character_adult_prefs`, Stoppsignale „langsamer“, „möchte ich nicht“, Themenwechsel; Vorlieben im Prompt erst ab ihrer Stufe und immer mit „Vorlieben sind keine Zustimmung“. Merken ist für neue Profile standardmäßig aus.

**Nachtrag Tempo (2026-12-09, Auftrag „Intimmodus: Dynamisches Tempo“):** Das Tempo (`Tempo` SLOW/BALANCED/DIRECT) liegt in `AdultSceneStyle.pace` und braucht kein Schema. Es ist nie eine Zustimmung und geht nicht in `effectiveCeiling` ein. Auch der Nutzer kann jetzt anheben: `ConsentPhrases.wantsMore` und `ConsentMachine.onUserWantsMore` bringen eine Stufe mehr, nie über die Grenze und nicht in derselben Runde wie „langsamer“. Das Modell kann in derselben Antwort nicht noch einmal draufsetzen. Die Start-Wendungen (`wantsToStart`) laufen über `startNearness` mit allen Prüfungen. Bei „Langsam“ zählen beide nicht. Die Ja-Chips erscheinen auch ohne `[[vorschlag:szene]]`, wenn in dieser Runde Initiative angeboten war und die Antwort mit einer Frage endet. Gestartet wird trotzdem nur mit dem Ja des Nutzers.

**Nachtrag Fortsetzen (Paket 3):** Zustimmung wird weiterhin nie gespeichert. Beim Laden werden offene `adult_scenes` geschlossen. Die jüngste nicht beendete Szene des Gesprächs (höchstens 24 h alt) wird nur als `ResumableScene` (Kennung, alte Grenze, Ort) angeboten. `resumeScene()` läuft durch `startScene` mit allen Prüfungen, beginnt auf ROMANTIC, und die Grenze ist höchstens die alte. `AdultStore.reopenScene` öffnet nur ENDED-Zeilen. „Beenden“ schließt die DB-Zeile jetzt sofort, damit ein Neustart sie nicht anbietet. Eine Nutzernachricht ohne Tipp verwirft das Angebot.

**Nachtrag Erwachsenenmodus 2.0 (2026-12-10, Patrick: „Alle Module“):** Konzept in `docs/ERWACHSENENMODUS_2_NAEHE_KONZEPT.md`.
- Bei Gefühlen der Figur (`romantik.gefuehle` offen oder heimlich, oder Beziehungsart Romantik oder Paar) bekommt sie im normalen, romantischen und sinnlichen Modus `ModeInstructions.IN_LOVE_*`. Sie darf dann flirten und Nähe suchen, „nicht von dir aus“ fällt weg, und explizit wird es nur in einer Szene.
- Ermittelt wird das über `ModeInstructions.Feelings.of`. Ohne erlaubte Romantik (global, Rolle, Figur, nur Freundschaft) ist das Ergebnis immer NONE. Dasselbe gilt nach einem harten Stopp im laufenden Gespräch (`hardStopThisSession`; anders als `stoppedEarlier` wird es beim Laden nicht gesetzt).
- Die Beziehungsart ROMANCE bietet jetzt wie COUPLE bis ADULT_INTIMATE_TEXT an (Änderung von W2). Die Stufen IN_LOVE und DATING enden ebenfalls dort. FRIENDSHIP bleibt unverändert.
- Neu ist die Dimension ATTRACTION. Sie wird in den vorhandenen Zeilen von `relationship_dimensions` gespeichert, ein neues Schema gibt es nicht. Sie wächst nur über das Ereignis FLIRT (`RuleDetector`, ohne Zitat in der Timeline) und nur bei erlaubter Romantik. Sie ist kein Phasenkriterium und hebt keine Grenze an.
- Die Initiative startet bei Ausgewogen und Direkt ohne Mindestzahl an Nachrichten. Danach kommt sie bei „ausgewogen“ alle 12, bei „initiativ“ alle 4 Nachrichten. Nein und Stopp sperren sie weiterhin für das ganze Gespräch.
- Weitere Bausteine:
  - Schnellstart `AdultCharacterSettings.quickStart(globalMax)`
  - verliebte Benachrichtigungen `RomanticNotifications`, mit `tame` gegen intime Wörter und zusätzlich zum `NotificationGuard`
  - `RepeatGuard` erkennt Wortgruppen aus 4 Wörtern, die in 3 der letzten 20 Antworten vorkommen. Gezählt werden nur Antworten aus demselben Bereich (Szene oder normal).
- Nicht verändert wurden AgeGuard, Rollen- und Familiensperre, Fingerabdruck, Profil-Grenze, Stopp, Nein und „langsamer“ sowie die Zustimmung je Szene.

## ADR-041 – Beziehungssystem 2.0: Speicher (Phase 3, Schema v8)
- **Freigabe:** Patrick 2026-12-09 17:00 „Freigabe für alle Empfehlungen umsetzen“. Schema-Nummern sind mit den anderen Threads abgestimmt: v7 Charaktereditor, v8 Beziehung, v9 ff. Erwachsenenbereich.
- **Schema v8:** acht Tabellen aus dem Bericht Phase 1 §6: `relationship_profiles`, `relationship_dimensions`, `relationship_events`, `emotional_states`, `relationship_conflicts`, `relationship_rituals`, `relationship_threads`, `relationship_preferences`. Alle hängen an `character_id` (ON DELETE CASCADE) und `branch_id` ('' = Hauptgeschichte). Die Datenbank prüft selbst Werte in 5er-Schritten, gültige Status und Längen. Die Timeline ist `relationship_events` mit Wichtigkeit ≥ 2 und Status ACCEPTED, keine Kopie.
- **`RelationshipStore`** (`:core:memory`) enthält nur Speicherlogik, die Regeln bleiben in `de.vera.relationship.domain`. Ein Turn wird in einer Transaktion gespeichert. Beim ersten Laden werden die alten Werte aus `relationship_state` übernommen: Stufe → Phase und Beziehungsart, Werte auf 5er-Schritte gerundet. Diese Grundlinie wird gespeichert.
- **Korrektur und Löschung (Test M):** Ein Ereignis wird auf CORRECTED oder DELETED gesetzt, bei DELETED wird auch der Text geleert. Danach werden Werte, Konflikte, offene Themen und Gefühle aus Grundlinie plus gültigen Ereignissen neu berechnet, Tag für Tag mit Tagesdeckel. Phase und Beziehungsart bleiben, weil eine Phase nie zurückgeht (§4).
- **Vorschläge des Modells** bleiben PENDING_CONFIRMATION, bis du sie bestätigst. Erst dann wirken sie und erscheinen in der Timeline.
- **Noch nicht verdrahtet:** Die App liest und schreibt weiter das alte `relationship_state`. Die Umstellung kommt in Phase 4 (Gesprächssteuerung).
- **Tests:** 6 neue Tests gegen echtes SQLite. `:core:memory` hat jetzt 51 Tests.

## ADR-042 – Beziehungssystem 2.0: Gesprächssteuerung (Phase 4)
- **Freigabe:** Patrick 2026-12-09 17:00, „alle Empfehlungen umsetzen“.
- **Ort:** `RelationshipEngine` liegt in `:core:memory` und nicht im geplanten eigenen Modul `:relationship:engine`. Sie braucht den Speicher und ist reines JVM; ein eigenes Modul hätte nur Gradle-Verdrahtung gebracht. Die App erreicht sie über `RelationshipRepository.engine`, deshalb bleibt der Datenbank-Handle unverändert.
- **Ablauf einer Nachricht:** neuer Gesprächstag (zählt nur als Zeit) → `RuleDetector` erkennt Ereignisse mit wörtlichem Zitat → `EventValidator` → `StateUpdater` → Vorschlag einer anderen Beziehungsart (nur Vorschlag) → Speichern in einer Transaktion → `RelationshipContext` (höchstens 250 Token, nur Worte) ersetzt die bisherigen Stufentexte im Prompt.
- **Regel-Detektoren (Stufe A):** Muster für Kränkung, Entschuldigung, Erklärung, Sichtweise, Lösung, Versprechen geben und halten, respektvollen Widerspruch, ehrliches Gespräch und Persönliches. Persönliches zählt auch, wenn das Gedächtnis aus der Nachricht etwas übernommen hat. Nette Worte allein lösen nichts aus.
- **Stufe B (Modellvorschläge)** ist nicht gebaut und bleibt aus, bis sie auf dem Gerät gemessen ist (Bericht Phase 1 §5.3).
- **Alte Anzeige:** `LegacyBridge` schreibt eine Projektion in `relationship_state` (Stufe aus Phase und Beziehungsart), damit Profil und Chat-Kopfzeile bis Phase 5 weiter funktionieren. Die Nähe-Grenze aus der Stufe bleibt für den Erwachsenenbereich lesbar; der ersetzt sie in seinem Schritt C4 (ADR-040).
- **Geändert gegenüber vorher (W3):** 👍 verändert die Beziehung nicht mehr, nur noch die Stimmung. Es gibt keinen Verfall nach Pausen mehr. Ein längeres Rollenspiel zählt beim Leeren des Chats als gemeinsames Erlebnis. In Szenen mit Nähe werden nur Grenz- und Konfliktereignisse gespeichert, ohne Inhalt.
- **Stufentexte:** Der neue Kontext beschreibt nur Phase und Rahmen. Wie die Figur Gefühle zeigt, kommt aus ihrer Persönlichkeit (Hinweis Charaktereditor). Ein Test prüft, dass die Phasentexte keine Gefühle wie „verlegen“ oder „aufgeregt“ festlegen.
- **Tests:** 8 Domain-Tests und 6 Tests gegen echtes SQLite. `:relationship:state` hat jetzt 48 Tests, `:core:memory` 57.

## ADR-043 – Beziehungssystem 2.0: Übersicht (Phase 5)
- **W1 umgesetzt:** Profil und Chat-Dialog zeigen die Phase und die Beziehungsart in Worten. Die zehn Werte und die Phasenliste stehen hinter dem Schalter „Werte anzeigen“, Standard aus, mit dem Hinweis „keine Bewertung von dir“. In der Chat-Kopfzeile gibt es keinen Fortschrittsbalken mehr.
- **Gemeinsame Geschichte (§7.1, §15.2):** Die Timeline zeigt gültige, wichtige Ereignisse mit Datum. „Stimmt nicht“ markiert ein Ereignis als korrigiert, „Löschen“ löscht es und leert den Text. Beides rechnet die Werte neu (ADR-041).
- **Vorschläge:** Erlebnisse, die das Modell vorschlägt, erscheinen unter „Stimmt das?“ mit „Ja, war so“ und „Nein“. Wünscht sich die Figur eine andere Beziehungsart, gibt es dort „Ja“ und „Noch nicht“.
- **Offene Versprechen** werden aufgelistet.
- **Ersetzt:** `RelationshipProgress` mit den alten Schwellen und Balken.
- **Offen:** Rituale und Vorlieben haben noch keine Oberfläche, weil es noch keine Logik gibt, die sie anlegt. Export einzeln und als Datei ist ebenfalls offen; die bestehende Sicherung enthält die ganze Datenbank.

## ADR-044 – Beziehungssystem 2.0: Eigeninitiative und Gerätetests (Phase 6, vorbereitet)
- **Eigeninitiative (§11, Test G):** `InitiativePlanner` wählt höchstens ein offenes Versprechen pro Antwort. Es kommt beim ersten Gespräch eines neuen Tages dran, wenn es mindestens einen halben Tag alt ist, oder wenn deine Nachricht das Thema selbst berührt (gemeinsame Wörter). Sonst taucht es im Kontext gar nicht auf. Damit ist die bisherige Liste mit bis zu zwei Versprechen in jeder Antwort ersetzt.
- **Gerätetests:** Fünf neue Fälle im Messen-Tab, BM-R-B, BM-R-C, BM-R-G, BM-R-H und BM-R-I. Sie decken die Tests B, C/E, G, H und I aus §16 ab. Der Beziehungskontext kommt dabei aus demselben Code wie in der App, mit festen Zuständen. Die automatischen Prüfungen nutzen die Muster aus `AntiManipulation`. Die Fälle sind standardmäßig nicht ausgewählt, damit der gewohnte Volllauf gleich lang bleibt.
- **Offen bis zur Messung auf dem OPPO:** Ergebnisse von B, C, G, H und I, Test N (Flugmodus, RAM, Akku, Temperatur) und der Freigabebericht. Keine dieser Messungen ist hier angenommen.

## ADR-045 – Rollen- und Beziehungssystem 3.1: Rollen, Beziehungsnetz, Familiensperre

- **Kontext:** Auftrag `docs/briefs/VERA_Relationship_Adult_Role_System_3_1_Auftrag.md`, Bericht `docs/ROLLENSYSTEM_3_1_PHASE_A_B.md`. Bis v9 gab es keine soziale Rolle und keine Familienprüfung.
- **Entscheidung:** Feste Rollen im Code (`RoleCatalog`, Paket `de.vera.relationship.roles` in `:relationship:consent`), eigene Rollen und Kanten in Schema v10 (`custom_relationship_roles`, `relationship_edges`). Jede Rolle hat eine Eignungsklasse (FAMILY, MINOR_CONTEXT, UNCLEAR, POWER_REVIEW, ELIGIBLE). `RoleGate` fasst Rolle, Freitext und Familiengraph zusammen und wird bei jeder Antwort neu berechnet, nie gespeichert.
- **Nicht verhandelbar:** Familien-, Verwandtschafts-, Stief-, Schwieger-, Adoptiv-, Pflege- und Paten-Rollen sowie Schul- und Kindheitsrollen sind nie romantisch und nie 18+. Unklare und fehlende Rollen sperren 18+. Machtgefälle braucht die Bestätigung „außerhalb des Berufs, auf Augenhöhe“. Durchsetzung in `AdultPolicy` (Schritt 2b), `NearnessPolicy`, `FamilyGuard` (Szenentext, Nachricht, Antwort) und per DB-`CHECK`; nicht im Prompt.
- **Folgen:** Bestehende Figuren haben keine Rolle; 18+ ist für sie pausiert, bis eine Rolle gewählt ist. Romantik ohne 18+ bleibt. Wird eine Rolle ungeeignet, schaltet `RoleStore` den 18+-Bereich der Figur aus (Daten bleiben).

## ADR-046 – Charakter-System 4.0: Import mit Vorschau und Aktualisieren, Sperren unverlierbar

- **Kontext:** Bisher speicherte der Import sofort als neue Figur. Große Dateien wurden still abgeschnitten. Eine Aktualisierung einer bestehenden Figur gab es nicht. Feste Sperren für mitgelieferte Figuren (nur Freundschaft, kein 18+) dürfen durch keinen Weg verloren gehen.
- **Entscheidung:**
  - Der Import läuft in zwei Schritten: lesen mit Vorschau (`ImportPreview`), dann bestätigen.
  - „Ersetzen“ läuft über `CharacterSettingsRepository.replaceFrom` in einer Transaktion. Vorher wird eine Version „Vor Import“ abgelegt. Bild, Verlauf, Gedächtnis, Beziehung, Rolle und 18+ bleiben.
  - Sperren liegen als reservierte Schlüssel in `character_traits`, ohne Migration. `save` setzt sie nie zurück.
  - Das Format hat keine Felder für Zustimmung, Rolle oder 18+. Unbekannte Felder werden ignoriert.
- **Folgen:** Kein stilles Überschreiben und kein Teilimport. Eine Sperre entfernt nur, wer die Exportdatei von Hand bearbeitet und sie als **neue** Figur importiert. Beim Ersetzen bleibt die Sperre der bestehenden Figur.


## ADR-047 – Gesprächssteuerung schrittweise aus dem ChatViewModel lösen (Audit 2026-12, WP1a)

- **Kontext:** Das Audit (docs/audit/) fand die ganze Reihenfolge eines Chat-Zugs (Stopp vor dem Modell, Alters- und Themenprüfung, Gedächtnis, Prompt, Anzeige, Speichern) nur in `ChatViewModel.send()`. `:app` hat keine Tests, das Zusammenspiel war damit ungesichert (Befund T01, sieben Nebenwege zum Modell T02).
- **Entscheidung:**
  - Neues JVM-Modul `:conversation` (hängt von `:core:memory`, `:relationship:consent`, `:ai:response-parser` ab). Es enthält die Regeln eines Zugs; das ViewModel ruft sie auf und erledigt nur Oberfläche, Datenbank-Aufrufe und Nebenläufigkeit.
  - Verschoben wird **ohne Verhaltensänderung**, Schritt für Schritt, jeder Schritt mit Tests. Texte und Reihenfolge bleiben wortgleich.
  - Schritt 1 (erledigt): `TurnGate` (Prüfungen vor dem Modell) und `TurnFinisher` (Zurückhalten während des Streams, endgültiger Antworttext).
  - Schritt 2a (erledigt): `TurnContext` (alle Zeilen eines Zugs nach Block) und `TurnPrompt.assemble` (fester Platz je Block, wortgleich). Schritt 2b (teilweise): Gedächtnis des Zugs (Lernen, Abruf, Tagebuch, Stilhinweise) in `TurnMemory`, mit SQLite-Tests. Beziehung, Stimmung, Erwachsenenbereich und Treffen bleiben vorerst im ViewModel, weil sie dessen Zustand ändern; sie folgen, wenn WP3 sie ohnehin anfasst.
  - Schritt 3 (erledigt): `SidePrompts` für alle sieben Nebenwege zum Modell. Sichtbare Wege tragen denselben Identitätsblock wie der Chat, interne Zusammenfassungen nur den Steckbrief.
- **Folgen:** Mehr Dateien, aber jede Regel eines Zugs ist ohne Android testbar. Das ViewModel wird mit jedem Schritt kleiner.

## ADR-048 – Chatverlauf & Chat-Ereignissystem 2.0: Zeitgefühl, Gesprächszustand, offene Punkte, Stilsteuerung

- **Kontext:** Auftrag `docs/briefs/VERA_Chatverlauf_und_Chatereignissystem_2_0_Entwicklungsauftrag.md`, Audit `docs/CHATVERLAUF_2_PHASE_A.md`. Das Modell kannte weder Datum noch Pause, es gab keinen Gesprächszustand, Ereignisse nur für die Beziehung, und der Stil wurde nicht aus den eigenen Antworten nachgesteuert. Beziehung, Stimmung und Wiederholungshinweis änderten den Systemprompt fast bei jeder Nachricht. Patrick hat Phase B–D mit den Empfehlungen D1–D4 freigegeben (2026-12-10).
- **Entscheidung:**
  - Neue Bausteine in `:conversation`, alle regelbasiert, ohne zusätzlichen Modellaufruf: `TimeLens` (Zeitlage, Pausenklassen, Pausenmarkierungen im Verlauf, „gestern/morgen/am Montag/um 15 Uhr“ auflösen, Unklares bleibt `VAGUE`), `DialogueStateTracker` (Absicht, Thema, vorheriges Thema, offene Fragen, Bezugs-/Unklarheits-Hinweis), `ResumeComposer` (Wiederaufnahme unter zwei Tagen; ab zwei Tagen weiter `AbsencePolicy`), `EventDetector` (Termin, Vorhaben, Neuigkeit, Zusage der Figur; erledigt/abgesagt/verschoben), `ChatFlow` (ein Aufruf vor und nach der Antwort), `StyleController` (Frage am Ende, gleicher Anfang, Floskeln, Länge; bindet `RepeatGuard` ein).
  - Schema v13: `conversation_state` (je Gespräch) und `chat_events` (offene Punkte mit Herkunft, Zeitbezug, Status, Verknüpfung, Bremse `last_mentioned_at`/`mention_count`). CHECK: Vermutung nie über 0,6; unklarer Zeitpunkt ohne Datum. Nur CREATE.
  - Nur im Handy-Chat: nie im Rollenspiel, in einem Treffen oder in einer gesteigerten Szene. Punkte nur, wenn „Neues über dich merken“ an ist (D1: nur Regeln).
  - Höchstens ein offener Punkt pro Antwort, nie zweimal binnen 24 Stunden, nicht wenn die Beziehung schon ein Versprechen aufgreift. Ein vergangener Punkt gilt nach einer Nachfrage als erledigt. Liegengebliebene Punkte werden still verworfen (2× erwähnt ohne Reaktion, 21 Tage nach dem Termin, 60 Tage ohne Datum).
  - Prompt: Beziehung, Stimmung, Gesprächslage und Stil stehen im Zugkontext; im Systemprompt bleiben nur stabile Teile und der Modus. Zwei Stilregeln umformuliert (keine Pflicht, Gefühle zu benennen; nicht jede Antwort mit Frage). Keine Wörter der Antwort werden von der App ersetzt.
  - „Offene Punkte“ auf der Profilseite, zugeklappt, mit „Erledigt“ und „Löschen“ (D2). `AbsencePolicy` lädt nicht mehr dazu ein, aus der Zwischenzeit zu erzählen (D3). Keine Modell-Zusammenfassung alter Verläufe (D4).
  - Marktvergleich M2: Die vorbereitete Benachrichtigung greift einen fälligen offenen Punkt auf (`ChatFlow.notificationPick`), frühestens 6 h nach der letzten Nachricht, höchstens 1 pro Tag, danach gilt er als erledigt. Sonst wie bisher.
  - Messen: Die Chatblase zeigt „fortgesetzt“ oder „neu eingelesen“, der Messen-Tab die Quote seit App-Start (`GenerationStats.conversationReused`).
  - Phase E: `ChatFlow` arbeitet über die Schnittstelle `FlowStore` (Datenbank im Chat, `FlowStore.Memory` im Messen-Tab, gleiche Regeln, per Test abgeglichen). Der Konsistenz-Bench (`ConsistencyRunner`, Bericht v4) spielt Skripte mit simulierter Uhr (`Event.Pause`) und Gesprächsfluss an/aus; neue Skripte N12 (Natürlichkeit) und NP (Pause und Termin), Probe `NotAgain`.
- **Bewusst nicht (noch):** Versprechen des Nutzers bleiben in `relationship_threads` (Beziehungslogik unverändert); die Zusammenführung mit `chat_events` folgt nach dem Gerätetest. Messung N12 auf dem Gerät (build-393, Gemma 4 E4B, GPU): Mit Zugkontext im Systemprompt setzte LiteRT-LM nur 1 von 12 Antworten fort (erstes Wort im Median 2,5 s statt 0,3 s). Seitdem steht der Zugkontext bei LiteRT-LM wie bei llama.cpp als Hintergrund vor der letzten Nachricht; der Systemprompt bleibt stabil. Ein nur aus fehlenden gemeinsamen Wörtern geschlossener Themenwechsel erzeugt keine Zeile mehr (meist kein echter Wechsel).
- **Folgen:** Mehr Zeilen im Zugkontext (Ziel ≤ 120 Token), dafür stabiler Systemprompt. Neue Gerätetests in `docs/CHATVERLAUF_2_GERAETETEST.md`.

## ADR-049 – Szenenarten, Vorrang und eine Gefühlszeile (WP3, Audit T03/T05)

(ADR-048 gehört dem Chatverlauf/Ereignissystem, PR #43.)

- **Kontext:** Das Audit fand drei Szenenbegriffe, deren Zusammenspiel nur im Code stand (T05), und zwei Gefühlszeilen im Prompt, die sich widersprechen konnten (T03).
- **Szenenarten (T05), keine Code-Änderung:**
  | Art | Speicher | Start | Nach Neustart | Darf ins Gedächtnis |
  |---|---|---|---|---|
  | Rollenspiel-Gespräch | `conversations.kind = ROLEPLAY`, `conversations.scene` (Text) | Nutzer wählt Gesprächsart | läuft weiter (nur Text) | nie reale Fakten (`FactExtractor` aus); Fiktion nur als `SHARED_FICTION` |
  | Treffen (Szenario 1.0) | `scenarios`, Ereignisse in `memory_items` mit Schlüssel `scenario.*` | Nutzer startet Treffen | **pausiert** (`ScenarioStore.pauseAllActive`), Fortsetzen nur per Tipp | Ereignisse nur über ihr Szenario, nie über den allgemeinen Abruf |
  | Nähe-Szene (Erwachsenenbereich) | `adult_scenes` + `ConsentMachine`/`SceneEnvelope` | Nutzer startet Szene (Grenze, Alter aller Beteiligten) | endet; Fortsetzen nur per Tipp und wieder ab „romantisch“ | nur mit Speicherfreigabe in `memory_items_intimate`; keine Beziehungs-Wachstumsereignisse |
- **Vorrang (gilt in dieser Reihenfolge, nichts davon kann ein Szenentext aufheben):**
  1. Stopp/Sicherheitswort beendet jede Nähe sofort (`TurnGate`, `ConsentMachine`).
  2. Alters- und Familienhinweise sperren Nähe: im Szenentext, im Treffen (`ScenarioGuards.blocksNearness`), im Zug (`AgeGuard`, `FamilyGuard`), auch während des Streams (`AdultSession.streamBlocked`, T15).
  3. Rollen-Sperren (`RoleGate`) und Figuren-Einstellungen (18+ aus, Grenze) vor der Beziehungsstufe.
  4. Eine Nähe-Szene kann innerhalb eines Rollenspiels oder Treffens laufen; das Treffen bleibt dabei bestehen, sein Stand nimmt aber keinen intimen Inhalt auf (`ScenarioGuards.acceptable`).
  5. Fiktion (Rollenspiel, Treffen) erscheint im Prompt nie als „wirklich gemeinsam“ (Fix R1, `RelationshipContext`).
- **Eine Gefühlszeile (T03):** `FeelingLine.compose(Tagesstimmung, Gefühle)` erzeugt genau eine Zeile „Deine Stimmung gerade: …“. Gefühle mit Auslöser (Beziehungsereignis) gehen vor; die Tagesstimmung ist Hintergrund („Eigentlich bist du heute gut gelaunt, aber gerade überwiegt: Kränkung“). „gekränkt“ aus der Tagesstimmung und das Gefühl „Kränkung“ erscheinen nur einmal. `RelationshipEngine.onUserMessage(dayMood = …)` reicht die Tagesstimmung durch; `MoodRules.promptLines` wird im Chat nicht mehr zusätzlich verwendet. Anzeige im Chatkopf bleibt die Tagesstimmung.
- **T04, Schritt 1 (2026-12-10):** Die Anzeige kam schon aus dem Modell (`engine.current(...).display`). Letzter Leser der alten Tabelle war der Chat (letzter Gesprächstag); er liest jetzt `engine.store.load(...).lastDay`. Die Tabelle wird weiter geschrieben (Rückweg für ältere App-Fassungen, Import alter Sicherungen vor v8).
- **T04, Schritt 2 (später, WP7):** Tabelle entfernen, mit eigener Migration (≥ v14). Rückfallplan: Kopie vor Migration (`copyBeforeMigration`) und Import alter Sicherungen über `importLegacy` erst nach Umwandlung; erst nach einem Gerätelauf mit Schritt 1.
- **Tests:** `FeelingLineTest`, `RelationshipDialogTest` (100 Züge je Figur, 10 Tage, Bericht `core/memory/build/reports/relationship-dialog/report.json`).

## ADR-050 – Gesprächsart „Begleiterin“ spürbar von „Alltag“ trennen (Begleiterin 2.0)

- **Kontext:** Bis hier unterschieden sich `NORMAL` (Alltag) und `COMPANION` (Begleiterin) nur durch eine Zeile im Systemprompt; Gedächtnis, Beziehung, Eigeninitiative, Benachrichtigungen und Chatverlauf 2.0 liefen in beiden gleich. Patrick (2026-12-10, Karte) hat B1–B4 freigegeben.
- **B1 Alltag:** zwei Zusatzzeilen (`PromptBuilder.NORMAL_LINES`: kürzer, Gefühle/Beziehung/Romantik nicht von sich aus). Keine ausgewogene Eigeninitiative (`CompanionMode.initiativeAllowed`; ausdrückliche Wünsche aus dem Chat wie „Lass uns ins Café“ gelten weiter). Keine Morgen-/Abendnachricht: `prepareProactive` setzt im Alltag leere Zeitfenster, `setKind(NORMAL)` ebenso sofort. Rollenspiel behält die neutrale Vorlage wie bisher. Gedächtnis, Beziehung und Chatverlauf 2.0 laufen weiter (Hintergrund).
- **B2 Begleiterin:** vier Zeilen `PromptBuilder.COMPANION_LINES` (Interesse und Anknüpfen, von sich erzählen ohne erfundene Zwischenzeit nach Chatverlauf 2.0 D3, Zwischentöne, kein Drängen/keine Schuld nach §16). Ohne Geschlechtswörter, damit männliche Figuren dieselben Zeilen bekommen. Steht im Systemprompt (ändert sich nur beim Wechsel der Gesprächsart, Präfix-Cache bleibt).
- **B3 Gemeinsame Momente (`:conversation` `CompanionMode`, Zugkontext `TurnContext.companionLines`), nur Begleiterin im Handy-Chat:**
  - Jahrestag (eine Woche, ein Monat, hundert Tage, drei Monate, ein halbes Jahr, jedes Jahr) seit Beginn = früher von erster Nachricht (`ChatRepository.firstMessageAt`) und Anlage der Beziehung (`RelationshipStore.startedAt`, überlebt „Neues Gespräch“). Nur beim ersten Gespräch des Tages, verpasst bis 3 Tage danach. Nicht in ernsten Momenten.
  - Gemeinsamer Moment aus geprüften, nicht fiktiven Beziehungsereignissen (`SHARED_EXPERIENCE`, `MILESTONE`, `HONEST_TALK`, `PROMISE_KEPT`, `SOLUTION_FOUND`, `INSIDE_JOKE`; `RelationshipStore.eventsOfTypes`). Passt ein Stichwort der Nachricht (Wortanfang, 5 Buchstaben), darf die Figur anspielen; sonst höchstens beim ersten Gespräch des Tages ein Moment ab 7 Tagen alt, nicht zusammen mit einem Jahrestag. Immer „nichts dazuerfinden“.
  - Kein Schema-Wechsel.
- **B4 Menü:** `CompanionMode.label` („Begleiter“ bei männlicher Figur) und `hint` (ein Satz je Art) im Chatmenü; `ChatUiState.figureMale`.
- **Kosten:** Systemprompt der Begleiterin ~+230 Token, Alltag ~+60. Zugkontext höchstens zwei Zeilen.
- **Tests:** `CompanionModeTest` (Jahrestage, Momente, Fiktion ausgeschlossen, Datenbank), `CompanionKindPromptTest`.

## ADR-051 – Natural Chat: Situationspassung ohne Zusatz-Modellaufruf (2026-12-10)

- **Kontext:** Auftrag `docs/briefs/VERA_Entwicklungsauftrag_Natural_Chat_Situational_Intelligence.md`, Audit `docs/NATURAL_CHAT_PHASE1.md`. Akkuschrauber-Fall: Maras lebhaftes Profil, „Erzähl auch von dir“ und fehlende Situationsklasse machten aus einer kleinen Absprache eine lange, überschwängliche Antwort.
- **Entscheidung (Patrick: N1–N4 freigegeben):**
  - `SituationLens` (`:conversation`) ordnet die Nutzernachricht regelbasiert ein (Angebot/Zusage, Bestätigung/Status, emotional, ausführlich erwünscht, Abschied, kurz, Frage, Alltag) und gibt höchstens eine Zugzeile zu Länge und Ton. Sie steht im `StyleController` vorn und ersetzt dessen Längenhinweis. Nicht im Rollenspiel und nicht im Treffen.
  - `PromptBuilder`: Die Grundregel „Reagier zuerst auf das, was dein Gegenüber gerade geschrieben hat … keine Nebensächlichkeiten … aus Kleinigkeiten keine große Sache“ ersetzt die vorige Zeile. Begleiterin: „Erzähl auch von dir, wenn es zum Gespräch passt“.
  - Figureneditor: neuer Regler `gespraech.begeisterung` (zurückhaltend / herzlich / überschwänglich). Ohne Einstellung gilt die Grundregel. Maras Profil bleibt unverändert.
  - Offene Fäden: `EventDetector.fromCharacter` erkennt kurzfristige Ankündigungen („bin gleich bei dir und hol ihn ab“). Sie werden mit der Frage davor als `PROMISE_CHARACTER` angelegt, mit `participants = 'kurzfristig'`, immer offen. Nach 12 Stunden verfallen sie, und eine Benachrichtigung lösen sie nie aus. Keine Schemaänderung.
  - Floskeln „oh, echt?“, „mega lieb“, „wie süß!“ zählen im `StyleController` mit.
- **Bewusst nicht:** keine Nachbearbeitung gestreamter Antworten, kein zweiter Modellaufruf. Gemessen wird im Messen-Tab (Skript `NC`, Mara und Lena, Proben `Brief`, `Roomy`, `ThreadOpen`).


## ADR-052 – Conversation Integrity: keine alten Antworten im Prompt, Doppelt-Prüfung, Diagnose (2026-12-10)
Anlass: dieselbe Lena-Antwort an zwei Stellen. Audit `docs/CONVERSATION_INTEGRITY_PHASE1.md`: Die App kopiert keine
gespeicherte Antwort; aber `StyleRepository.hints` legte die zuletzt gelobte Antwort wörtlich in jeden Systemprompt (K1),
der Chat-Seed war fest 0 (K2), eine Doppelt-Prüfung fehlte (K3).
Entscheidung (Patrick, Karte 21:10 UTC, P1–P6): 👍 nur als Merkmale (`StyleRepository.traits`), Text verfällt mit Antwort
und Gespräch; `RepeatCheck` (Dreiwortfolgen, ≥ 0,8, ab 8 Wörtern) erzeugt im normalen Chat einmal neu (anderer Seed,
Hinweis im Zugkontext); `ChatSeed` je Gespräch und Tag (Fortsetzung bleibt möglich, Messläufe unverändert);
Benachrichtigungstext nur beim Öffnen über die Benachrichtigung; LiteRT merkt den Verlauf nur am eigenen Gespräch;
`TurnDiagnostics` (Ringpuffer 50, keine Texte, Export im Messen-Tab). Keine Migration. `reply_to` (P7) bewusst offen.

## ADR-053 – Kontextlogik: schon Gesagtes nicht noch einmal erfragen (2026-12-10)
**Anlass:** Kuchen-Fall. Mara fragt „Vielleicht am Wochenende?“, obwohl „am Wochenende“ in derselben Bitte stand (Audit docs/CONTEXTUAL_LOGIC_PHASE1.md, freigegeben von Patrick 2026-12-10 mit K1–K6).
**Entscheidung:** Kein neuer Controller, kein Modellaufruf, nichts gespeichert außer vorhandenen offenen Punkten.
- K1 `TimeLens`: „(am/nächstes/letztes) Wochenende“ = neue Genauigkeit `WEEKEND` (Tag = Samstag, Zeitpunkt eines Ereignisses = Sonntag 18 Uhr), „ab/bis/gegen 15 Uhr“. `ChatEventStore.Precision.WEEKEND` als Text, keine Migration. Damit werden Wochenend-Vorhaben wieder notiert.
- K2 `SituationLens.Kind.REQUEST`: Bitte an die Figur, Zeile „Sag zuerst, ob du hilfst …, höchstens eine Rückfrage zu wirklich Offenem“. Angebote des Nutzers („ich kann dir … schicken“) laufen über `REQUEST_OR_OFFER`.
- K3 `KnownFacts`: Tag, Uhrzeit, Ort, Angebot aus deinen Nachrichten des laufenden Abschnitts (bis zur letzten Pause ≥ 3 h, höchstens 6), Status KNOWN/INFERRED/CONFLICTING; höchstens eine Zeile über `StyleController`, nur wenn eine Angabe aus den letzten zwei Nachrichten stammt; nie im Rollenspiel, Treffen oder in einer Szene.
- K4 `PromptBuilder`: „Wenn dir etwas unklar ist, frag nach“ ersetzt durch „… frag kurz danach, aber nie nach etwas, das dein Gegenüber schon gesagt hat“.
- K5 `KnownFacts.reasked`: doppelte Rückfrage wird nur erkannt (TurnDiagnostics `reasked`, Messproben), nicht neu erzeugt (E2). Im nächsten Zug ein einmaliger Hinweis.
- K6 `EventDetector`: Zusage der Figur mit Tag („Samstag helf ich dir gern“) wird `PROMISE_CHARACTER` mit Datum; deine Absage oder Verschiebung aktualisiert sie.
**Messung:** Messen-Tab, Skript NK „Absprachen Kuchen (Mara, Lena)“, Proben Request, NoReask, NoForcedQuestion, Tentative, Correction.
**Nachtrag (Patricks Gerät, 2026-12-10):** K7 `KnownFacts.misstatedTime`: andere Stunde als ausgemacht (Modulo 12) → im nächsten Zug Hinweis zum Richtigstellen, Diagnose `TIME_WRONG`; Uhrzeit im Zugkontext zusätzlich in Worten. `SituationLens.Kind.SECRET` („verrate ich nicht“, „lass dich überraschen“). `EventDetector.PLAN` erkennt gemeinsame Absprachen („haben/machen/treffen wir …“, nur mit Datum in der Zukunft). Skript NK Version 2.

## ADR-054 – Bildimport 2.0: ImageDecoder, getrennte Fehlergründe, atomare Ablage (2026-12-10)
Anlass: Bei Lena scheiterten Profilbild („Das Bild konnte nicht gelesen werden.“) und Galerie („unlesbar oder schon 30
Bilder“). Audit `docs/BILDIMPORT_2_PHASE1.md`: Beide Wege lasen mit `BitmapFactory.decodeStream`, das jeden Fehler als
`null` meldet; das Limit war nicht die Ursache (B1/B2). Nebenbefund B6: Editor-Speichern überschrieb `avatar_file`.
Entscheidung (Patrick, Karte 21:30 UTC, P1–P9 mit Empfehlungen):
- `ImageImporter` (App) für Profilbild, Stimmungsbilder und Galerie: Kopfbytes erkennen (`ImageSniffer`), Größe vorab,
  `ImageDecoder` mit Zielgröße, EXIF-Drehung und Software-Bitmap; unvollständige Datei = Fehler; Rückfall `BitmapFactory`.
- `ImageImportError` (`:core:storage`) mit eigener deutscher Meldung je Grund; alle Ausnahmen abgefangen.
- `ImageFileStore` (`:core:storage`): Galerie je Charakter, Limit 30 zählt nur fertige `.jpg`, Schreiben über `.tmp`
  + Umbenennen, Reste > 10 min werden entfernt, Entfernen nur im eigenen Ordner.
- Profilbild: mit Transparenz PNG, sonst JPEG 92 (`<id>.png|.jpg`); altes Bild erst nach erfolgreichem DB-Eintrag weg.
  Stimmungsbilder bleiben PNG. Galerie bleibt JPEG 90, Transparenz auf Weiß.
- Diagnose `files/diagnose/bildimport.txt` (30 Zeilen, nur Format, Größe, Ergebnis, Ursache ohne Pfad); Kurzform
  „Technisch: …“ unter einer Fehlermeldung.
- Galerie nutzt den Photo-Picker; „Als Profilbild“ im großen Bild; Duplikate bewusst erlaubt.
Keine Migration, keine neue Berechtigung, kein Netz.

## ADR-055 – Anschlussfragen: Rückfrage erkennen, Wiederholung am Anfang abschneiden, Zeitmarke beim Senden (2026-12-11)
Anlass: Mara wiederholte auf „ja und du“ ihre Begrüßung und hängte einen Satz an; beide Antworten zeigten „neu eingelesen“.
Audit `docs/ANSCHLUSSFRAGEN_PHASE1.md`: keine alte Antwort abgerufen; A1 keine Erkennung von Rückfragen, A2 `RepeatCheck`
sah nur ganze Wiederholungen, A3 Zeitmarke erst im Folgezug → Verlauf passt nicht → Neu-Einlesen.
Entscheidung (Patrick, Karte 2026-12-11, R1–R5):
- `DialogueStateTracker.Intent.ASK_BACK` und `CLARIFY` (nur bis 8 Wörter, nach den bisherigen Mustern geprüft), je eine
  Zugzeile; `SituationLens` → `DIRECT_QUESTION`; kein Themenwechsel. Kein zweiter Kontextspeicher.
- `RepeatCheck.repeatedPrefix` (Satzanfang deckt ≥ 0,8 der letzten Antwort und besteht zu ≥ 0,8 daraus): abschneiden,
  wenn ≥ 3 Wörter bleiben, sonst einmal neu erzeugen; nicht bei ausdrücklichem Wiederholungswunsch.
- Zeitmarke (`TimeLens.marker`) beim Senden an die Nachricht für die Laufzeit (nicht in DB/Anzeige), auch im Messlauf.
- `TurnDiagnostics` `ci-3`: `prefix_repeat`, `trimmed`, `intent`. Messskript NA mit Probe `NoEcho`.
Keine Migration, keine neue Berechtigung, kein Netz.

## ADR-056 – Messenger-Chatgefühl: Blasen, Reaktion, Register „Chat“, Spiele, Situation im Chatkopf (2026-12-11)
Anlass: Patrick schickte Screenshots einer anderen Begleiter-App („So anpassen“). Audit `docs/MESSENGER_GEFUEHL_PHASE1.md`
(nur Muster übernommen, nichts von der fremden App). Entscheidung (Patrick, Karte 2026-12-11, „Freigeben mit Empfehlungen“, M1–M8, E1–E4):
- **Keine Migration.** Gespeichert bleibt pro Zug eine Nachricht. `MessengerFormat` (`:ai:response-parser`) teilt beim
  Anzeigen an Leerzeilen in höchstens 4 Blasen; ohne Leerzeile und über 25 Wörtern an Satzgrenzen (je 2 Sätze, nicht beim
  Streamen, nicht bei *Handlung*/((Gedanken))). Vorlesen, `RepeatCheck`, Gedächtnis und Laufzeit-Fortsetzung sehen den ganzen Text.
- Promptzeile `PromptBuilder.MESSENGER_LINE` über `CharacterStyle.messenger`, nur wenn die App sie setzt: Handy-Chat
  (gleiche Bedingung wie der Gesprächsfluss: kein Rollenspiel, kein Treffen, keine Nähe-Szene) und Figur nicht auf
  `sprache.chatformat = eine` (ohne Auswahl an, E1). `SituationLens` sagt dann bei kurzen Nachrichten „eine kurze Nachricht“.
- Register `sprache.register = chat`: Promptzeile für knappen Stil; Kleinschreibung macht die Anzeige (`MessengerFormat.lowerStarts`,
  nur Wörter aus einer festen Liste, Substantive bleiben groß), weil das kleine Modell bei „schreib klein“ Grammatik verliert (#70/#71, E2).
  Lena und Mara als mitgelieferte Figuren damit voreingestellt (bestehende Figuren unverändert).
- Emoji-Reaktion (`MessengerFormat.reaction`): erstes passendes Emoji ihrer fertigen Antwort aus einer festen Liste, etwa 3 von 4
  (fest über die Antwort-ID, daher gleich nach dem Neustart), nie bei `sprache.emojis = keine`, nie bei `SituationLens.EMOTIONAL_SUPPORT`,
  Flirt-Emojis nur bei erlaubter Romantik. Kein Modellaufruf, kein Speicher (E4).
- `COMPANION_LINES`: Aufbau „Wort aufgreifen, Konkretes von dir, aufhören oder kurz fragen“ statt „Erzähl auch von dir“ (D3 bleibt).
  Zeile bewusst kurz: Bench-Fall mit Kontext 2048.
- Spiele (`EventDetector.game`): Spielregel der Figur → kurzfristiger Faden in `chat_events` (`participants='kurzfristig'`,
  Zusammenfassung „Spiel: …“), höchstens einer; Zugzeile `ChatFlow.gameLine` in jedem Zug bis aufgelöst (`gameResolved`),
  höchstens `GAME_TURNS` = 6 Züge oder 12 h. Kein normaler Rückbezug, nie Benachrichtigung.
- Chatkopf: Status vor Situation (Treffen-Titel > Titel der Startszene > Rollenspiel-Szene), Situation in Akzentfarbe.
- 👍/👎, Vorlesen, Kopieren im Langdruck-Menü; Diagnosezeile nur mit `AppContainer.chatDiagnostics` (Messen-Tab, Standard aus) (E3).
- Messskript MS (Mara, Lena) mit Probe `Messenger`; Vergleich über Gesprächsfluss aus/an (wie NK, kein eigener Schalter).
  Export je Zug `bubbles`.
Keine neue Berechtigung, kein Netz.

