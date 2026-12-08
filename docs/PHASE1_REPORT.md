# VERA – Phase-1-Bericht: Machbarkeit und Architektur

Datum: 2026-12-08 · Grundlage: `docs/VERA_Master_Entwicklungsauftrag.md` (Version mit Abschnitt 14 „Beziehungsmodul")

> **Wichtig:** In Phase 1 wurde nichts implementiert und **nichts auf dem Zielgerät gemessen**. Alle Leistungszahlen stammen aus Herstellerdokumentation oder Model Cards anderer Geräte und sind als solche gekennzeichnet. Sie dienen nur der Planung.

## Entscheidungen von Patrick (2026-12-08, nach Vorlage des Berichts)

- **Unity verworfen.** Avatar ist vorerst ein Bild; Animation kommt später (ADR-011, `AVATAR_SYSTEM.md`).
- **Nur private Nutzung.** GPL-3.0 (espeak-ng) damit unkritisch (ADR-012).
- **Alle Empfehlungen umsetzen** und Phase 2 starten.

Die Abschnitte 4, 8, 10 und 11 unten sind entsprechend angepasst.

## Aktualisierung 3 (2026-12-08): §16 Charakterdenken, 16 GB, Builds auf GitHub

**Neue Angaben von Patrick:** Das Gerät hat **16 GB RAM** (ADR-021). Entwickelt und gebaut wird **auf GitHub** (ADR-022): GitHub Actions baut und testet und stellt die APK als Download bereit. Die Installation erfolgt per Sideloading, Modelle werden einmalig auf das Telefon kopiert und in der App importiert. Benchmarks und Dialogtests mit dem echten Modell laufen auf dem Telefon, die Ergebnisse kommen als JSON-Export zurück.

**§16 – Ergebnis der Prüfung** (Details: [`CHARACTER_REASONING.md`](../CHARACTER_REASONING.md), Abgleich in [`PRODUCT_REQUIREMENTS.md` §8](PRODUCT_REQUIREMENTS.md)):
- **Architektur:** Ich habe mich gegen ein Agentensystem entschieden. Stattdessen gibt es ein kleines, deterministisches Zustandsmodell, einen LLM-Aufruf pro Antwort und eine asynchrone, regelgeprüfte Nachbereitung (ADR-018). Der Reflexionszyklus aus §16.4 ist Schritt für Schritt darauf abgebildet.
- **Datenmodell:** Neu sind Überzeugungen mit Revisionen und Belegen, Anliegen und innere Konflikte, offene Handlungsfäden (mit getrennter Rollenspiel- und Systemzeit), Entitäten sowie eine flüchtige Stimmung. Ein einheitliches Herkunftsfeld mit fünf Werten (ADR-020) sorgt dafür, dass Vermutungen nie zu Fakten werden. Überzeugungen ändern sich nur mit Belegen und in kleinen Schritten (ADR-019).
- **Ablauf vom Nutzereingang bis zur Speicherung:** in zehn Schritten beschrieben (`CHARACTER_REASONING.md` §8).
- **Schreibstil:** Ein lokaler StyleGuard und eine „Vermeiden"-Liste sorgen gegen wiederholte Gesten und Floskeln. Neu generiert wird höchstens einmal.
- **Dialog-Testsuite:** acht reproduzierbare Szenarien A–H mit Zustands-, Automatik- und Blindbewertungs-Checks, drei Seeds und Protokollformat nach §16.9 (`tests/dialogue/`).
- **Machbarkeit:** Kontinuität und offene Fäden sind mit 4B voraussichtlich gut, weil der Abruf deterministisch ist. **Voraussichtlich unsicher mit 4B** sind dagegen begründeter Widerspruch (Test B), Ambivalenz ohne Sofortauflösung (D) und die Stilqualität über viele Antworten (H). Da das Gerät 16 GB RAM hat, wird ein **8–9B-Modell** gezielt dagegen getestet. Später ist auch LoRA-Feintuning möglich. Grenzwerte für RAM, Latenz und Temperatur werden erst auf dem Gerät gemessen.

### Konsolidierte Roadmap v3 (ersetzt alle früheren Fassungen, Charakterdenken vor Sprache und Medien)

| Phase | Inhalt | Abnahme (Auszug) |
|---|---|---|
| 2 | GitHub-Actions-Build mit APK-Artefakt, Gradle-Gerüst, lokale KI (LiteRT-LM, dann llama.cpp A/B, 4B und 8–9B), Streaming, Modellimport, Gesprächsarten-Grundlage, **Kontextverwaltung mit Token-Budget**, Avatarbild, Ressourcen-Grundwerte, Benchmark- und Dialogtest-Export | GT-1 bis 4, B0–B3 auf dem Gerät |
| 3 | Charakterprofil und Editor, Persona, Mood, strukturierte Ausgabe v2 (`stance`), **Überzeugungen, Konflikte und Perspektivwechsel**, StyleGuard, §14 Consent/Policy, Dialog-Runner | DLG-A, B, D, H; PRD-1, 3, 4; REL-1 bis 6, 9 |
| 4 | Gedächtnis 2.0, Belief History, **offene Fäden mit Neustart-Persistenz**, getrennte Charaktergedächtnisse, Verzweigung, §14-Präferenzen | DLG-C, E, F; GT-7, 8; PRD-2, 7, 8, 14; MEM-1 bis 6 |
| 5 | **Eigeninitiative im Gespräch**, Gesprächsfortsetzung und Langzeitkontinuität, Modellentscheidung (4B vs. 8–9B, ggf. LoRA) | DLG-G, Wiederholung aller DLG |
| 6 | Sprache: Push-to-talk, dann Live Voice, Voice Notes, Stimme pro Charakter | GT-9, PRD-5, 6 |
| 7 | Ausdrucksbilder passend zum Zustand ohne Überzeichnung, Mediengalerie, Presets, proaktive Impulse (Opt-in) | GT-10*, PRD-9 bis 12, REL-10 |
| 8 | Gerätebenchmark komplett, Optimierung, Sicherheit/Netzwerk, Langzeit-, Stil-, Datenschutz- und Missbrauchstests, optionale Bildgenerierung | GT-11 bis 16, REL-11, 12, PRD-15 |
| 9 | Release, getrennte Backups/Restore, Doku | PRD-13, Gesamtabnahme |

Die Roadmap-Tabelle in „Aktualisierung 2" unten ist damit überholt.

## Aktualisierung 2 (2026-12-08): Auftragsfassung mit §15 Produktanalyse

Die neue Fassung ergänzt Charaktereditor, User Persona, Gesprächsarten und Chat-Verzweigung, Mood Control, proaktive Interaktion, Gedächtnis 2.0, Voice Notes, Media Studio, lokale Bild- und Videoerzeugung sowie eine Ressourcenanzeige. Patricks Entscheidungen (oben) gehen vor. Die genannten Fremdprodukte dienen nur als Kontext.

**Ergebnisse der Konsolidierung** (Details: [`docs/PRODUCT_REQUIREMENTS.md`](PRODUCT_REQUIREMENTS.md)):
- **15 Überschneidungen und Widersprüche aufgelöst (K1–K15).** Die wichtigsten: 3D-Avatar und „Avatar-Screenshots" werden durch Ausdrucks- und Szenenbilder ersetzt. „Modus" hatte vier Bedeutungen und ist jetzt auf sechs unabhängige Achsen verteilt (ADR-013). Es gibt jetzt eine Gedächtnis-Taxonomie statt drei und drei klar getrennte Präferenzspeicher.
- **Datenmodell ab v1 zukunftsfest:** `character_id` überall sowie Branch-Baum für Verzweigungen (ADR-014); Gedächtnis 2.0 mit allen Pflichtfeldern aus §15.8, Konflikt- und Veraltungsstatus (`DATABASE_SCHEMA.md`).
- **Neue Planungsdokumente:** [`CONVERSATION_AND_CHARACTERS.md`](../CONVERSATION_AND_CHARACTERS.md) (Editor, Persona, Arten, Branches, Mood, Proaktivität) und ein Media-Studio-Abschnitt in [`AVATAR_SYSTEM.md`](../AVATAR_SYSTEM.md).
- **Bildgenerierung (P2):** SD1.5 quantisiert ist auf Snapdragon-Geräten grundsätzlich lauffähig (Qualcomm AI Hub, ca. 1 GB, OpenRAIL-M). Für das Find X9 Ultra fehlt aber jeder Nachweis. Die Bildgenerierung kommt deshalb erst nach Benchmark B11 und läuft nie gleichzeitig mit dem LLM (ADR-015).
- **Bild-zu-Video (P3):** Es gibt nur Forschungsergebnisse auf anderer Hardware (iPhone 16 Pro), die Lizenzen sind unklar. Die Funktion ist nicht im Umfang (ADR-016).
- **Abnahmetests:** §10, §14.9 und §15.14 sind zu einer Liste zusammengeführt (`TEST_REPORT.md`).

### Konsolidierte Roadmap (ersetzt §9, §14.10 und §15.15 sowie die Kurzfassung unten)

| Phase | Inhalt | Abnahme (Auszug) |
|---|---|---|
| 2 | Gradle-Gerüst, lokale KI (LiteRT-LM, dann llama.cpp A/B), Streaming, Modellimport, Gesprächsarten-Grundlage (NORMAL/COMPANION/ROLEPLAY als Kontextvarianten), Avatarbild, Ressourcen-Grundwerte, erste Benchmarks | GT-1 bis GT-4 offline, deutsches Gespräch |
| 3 | Charakterprofil und Editor (Export/Import, Volljährigkeit), Persona, Mood Control, Persönlichkeitsentwicklung, strukturierte Ausgabe, **§14** Consent/Policy | PRD-1, 3, 4, REL-1 bis 6, 9 |
| 4 | Gedächtnis 2.0 (DB, FTS5, Embeddings, Extraktion, Konflikte), getrennte Charaktergedächtnisse, Chat-Verzweigung mit Branch-Isolation, §14-Präferenzen | GT-7, 8, PRD-2, 7, 8, 14, REL-7, 8 |
| 5 | STT/TTS, Voice Notes, Live Voice mit Unterbrechung, Stimme pro Charakter | GT-9, PRD-5, 6 |
| 6 | Ausdrucksbilder je Zustand, Szenen-/Outfit-Presets, Mediengalerie (verschlüsselt), §14-Ausdrücke | GT-10 (angepasst), PRD-9, 10, REL-10 |
| 7 | Mood-zu-Ausdruck, Visem-Daten (ohne Darstellung), proaktive Impulse (Opt-in, Ruhezeiten, Limits) | PRD-11, 12 |
| 8 | Gerätebenchmark komplett, Optimierung, Sicherheit/Netzwerkprüfung, Langzeittest, optionale Bildgenerierung nach B11, §14-Missbrauchstests | GT-11 bis 16, REL-11, 12, PRD-15 |
| 9 | Release-Build, Erstinstallation, Modellinstallation, getrennte Backups/Restore, Doku | PRD-13, Gesamtabnahme |
| später | 3D- oder 2D-animierter Avatar mit Lip-Sync, mehrere Charaktere in der Oberfläche, Bild-zu-Video | neu entscheiden |

### Aktualisierter Plan für Phase 2

Wie im Abschnitt 11 unten, ergänzt um:
- 2.1: Die Datentypen aus ADR-013 (Achsen) und ADR-014 (`CharacterId`, `BranchId`) werden von Anfang an in `core:model` angelegt.
- 2.2: Im Chat lässt sich die Gesprächsart wählen (NORMAL/COMPANION/ROLEPLAY mit einfachem Szenenfeld). Die Wahl beeinflusst vorerst nur den Prompt.
- 2.5: Ein Bildschirm „Modelle & Ressourcen" zeigt Modellgröße, Ladezeit, tok/s und den Thermal-Status.
- Eine **Vorarbeit** ist bereits erstellt, aber noch nicht eingecheckt (Gradle-Gerüst, `core:model`, `LlmEngine`, Streaming-Parser). Sie wird nach der Freigabe an die neuen Typen angepasst.

## 0. Bestandsaufnahme

**Repository `patrickbrundiers-dev/App2`:** am 2026-12-08 angelegt, **leer** (kein Commit, kein Code, keine Lizenzdatei, Default-Branch `main`). Es gibt keinen vorhandenen Code, der berücksichtigt oder migriert werden müsste.

**Cloud-Entwicklungsumgebung (in der dieser Bericht entstand):**

| Werkzeug | Status |
|---|---|
| JDK | OpenJDK 21.0.13 ✔ |
| Gradle | 8.14.3 ✔ |
| Kotlin | nur als Gradle-intern (2.0.21) |
| Android SDK / NDK / adb | **nicht vorhanden** |
| Unity | **nicht vorhanden** (nur Desktop) |
| Google Maven / `dl.google.com` | **durch Netzwerk-Richtlinie blockiert** (HTTP 403 vom Proxy) |
| Hardware | 4 CPU-Kerne, 15 GB RAM, keine GPU |

Folge: Android-Builds, Gerätetests und das Unity-Projekt müssen auf **Patricks PC** laufen (Android Studio, Unity Hub, Gerät per USB). Die Cloud-Umgebung eignet sich für Dokumentation, reine Kotlin-Module (Consent-Manager, Parser, Prompt-Aufbau) und deren Unit-Tests. **Patricks PC-Umgebung ist unbekannt** (offene Frage).

**Zielgerät laut OPPO-Datenblatt:** Snapdragon 8 Elite Gen 5, Adreno 840 @ 1,2 GHz, 12 GB + 512 GB oder 16 GB + 1 TB (LPDDR5X, UFS 4.1), 7.050 mAh, ColorOS 16. Die tatsächliche Variante ist noch zu erfassen.

---

## 1. Empfohlene Gesamtarchitektur

Kotlin/Compose-App, Gradle-Multimodul, alle Fachmodule hinter Interfaces; ein `ConversationOrchestrator` verbindet STT → Kontextaufbau → LLM → Parser → Consent/Policy → TTS/Avatar/Gedächtnis. Leitsatz: **„Die KI schlägt vor, die App entscheidet."** Details, Modulbaum und Datenfluss: [`ARCHITECTURE.md`](../ARCHITECTURE.md). Abweichung vom Strukturvorschlag: Tests liegen in den Modulen; Unity-Projekt außerhalb von Gradle; `relationship-engine` → `:relationship:*`.

## 2. KI-Runtime

LiteRT-LM (Apache-2.0, Maven-AAR, Kotlin-`Flow`-Streaming, GPU via OpenCL, NPU-Pfad) und llama.cpp (MIT, GGUF, OpenCL-Backend mit offiziell verifiziertem Adreno 840, GBNF-Grammatiken) sind beide geeignet. Ohne Messung gibt es keinen belastbaren Sieger.
**Empfehlung:** LiteRT-LM zuerst integrieren (geringstes Integrationsrisiko), llama.cpp als zweite Implementierung für den A/B-Benchmark; Entscheidung nach festen Kriterien (Deutsch-Qualität, Decode-Rate im Kombibetrieb, TTFT, RAM, Stabilität). → [`AI_ENGINE.md`](../AI_ENGINE.md), ADR-002.

## 3. Sprachmodell

| Rang | Modell | Lizenz | Warum |
|---|---|---|---|
| Primär | Qwen3-4B-Instruct-2507 | Apache-2.0 | Vorgabe; Nicht-Thinking; GGUF direkt verfügbar (Q4_K_M 2,5 GB). Für LiteRT-LM eigene Konvertierung nötig |
| gleichwertig testen | Gemma 4 E4B-it | Apache-2.0 | offiziell in LiteRT-LM; Referenz S26 Ultra GPU 22 tok/s Decode |
| gleichwertig testen | Qwen3.5-4B | Apache-2.0 | neuer, fertige `.litertlm`-Dateien; Referenz S26 GPU ~15 tok/s |
| Fallback | Gemma 4 E2B, Qwen3-1.7B, Qwen3.5-2B | Apache-2.0 | bei RAM-/Wärmeproblemen |

Auswahl über festes deutsches Testset (Blindbewertung durch Patrick) + B2/B3. → [`AI_ENGINE.md`](../AI_ENGINE.md) §3, ADR-003.

## 4. Avatar-Integration (geändert)

Ursprünglich empfohlen: Unity 6 LTS + URP als Library (offiziell nur Vollbild auf Android, eine Instanz, 80–180 MB Restspeicher nach Unload). **Am 2026-12-08 von Patrick verworfen.** Jetzt: Avatar als Compose-Bild, optional ein Bild pro Ausdruck aus der Positivliste; `AvatarController` bleibt als Schnittstelle für spätere Animation (Option: Google Filament, Apache-2.0). → [`AVATAR_SYSTEM.md`](../AVATAR_SYSTEM.md), ADR-011.

## 5. Offline-Audio

sherpa-onnx (Apache-2.0) für VAD, STT und TTS. STT: Whisper vs. Parakeet TDT 0.6B v3 (CC-BY-4.0, Deutsch) nach WER/RTF-Messung. TTS: Piper-Stimmen über sherpa-onnx. **Kernrisiko:** Die freien weiblichen deutschen Piper-Stimmen (kerstin, eva_k, ramona) gibt es nur in *low/x_low*-Qualität; Medium/High nur männlich (thorsten). Lip-Sync: Audioanalyse des abgespielten PCM → Viseme (echte Synchronisation), später Phonem-Zeitleiste. → [`AUDIO_SYSTEM.md`](../AUDIO_SYSTEM.md), ADR-006.

## 6. Gedächtnis und Datenbank

Room + SQLite mit FTS5 (Android-System-SQLite hat kein FTS5 → eigene SQLite-Variante), Verschlüsselung via SQLCipher (Kombination mit FTS5 und Room noch zu prüfen), Embeddings als BLOB mit Brute-Force-Suche. Jede Erinnerung trägt Gewissheit (`stated`/`inferred`/`fictional`) und Status (`proposed`/`confirmed`/…); unbestätigte Erinnerungen gehen nie als Tatsache in den Prompt. Echte Löschung inkl. FTS, Vektoren und abhängigen Zusammenfassungen. Beziehungspräferenzen in eigener Tabelle. → [`DATABASE_SCHEMA.md`](../DATABASE_SCHEMA.md).

## 7. Sicherheit und Datenschutz

Keine `INTERNET`-Berechtigung; Build-Check auf das gemergte Manifest; Modellimport per Datei; `allowBackup=false`; DB-Schlüssel im Android Keystore; redigierendes Logging; keine Sperrbildschirm-Inhalte. Nachweis der Netzwerkfreiheit statisch (APK-Scan), zur Laufzeit (Socket-Test) und am Gerät (`dumpsys netstats`, PCAPdroid). → [`PRIVACY_AND_SECURITY.md`](../PRIVACY_AND_SECURITY.md).

**Beziehungsmodul (§14):** deterministischer `ConsentManager` mit der vorgegebenen Zustandsmaschine; Hochstufung nur durch UI-Aktion (typgesichert über `UiSource`), Stoppbefehle werden vor dem LLM erkannt, Zustimmung ist sitzungs-/szenengebunden und wird nie gespeichert; kein Zustand für explizite Inhalte; zusätzliche lokale `InteractionPolicy` für die Modellausgabe. → [`RELATIONSHIP_ENGINE.md`](../RELATIONSHIP_ENGINE.md), ADR-005.

## 8. Ressourcen- und Speicherplanung

Planungsbudget (nicht gemessen): LLM 3,0–5,5 GB, Avatar (Bild) < 0,1 GB, STT 0,2–1,0 GB, TTS 0,1–0,2 GB, Embedding 0,2–0,4 GB, App 0,2–0,3 GB → **≈ 3,8–7,5 GB**. Auch ohne Unity ist Vollbetrieb auf der 12-GB-Variante am oberen Rand nicht gesichert → abgestufte Qualitätsprofile und Lade-/Entlade-Strategie. Speicherplatz unkritisch (3–6 GB Modelle). Ohne 3D-Avatar ist das LLM der Hauptverbraucher. → [`ARCHITECTURE.md`](../ARCHITECTURE.md) §6.

## 9. Hardware-Benchmark-Plan

Hardware-Profil (Variante, RAM, SoC, GPU, OpenCL, Thermik-API) + Benchmarks B0–B10 (Speicherspielraum, Modellladen, LLM-Durchsatz je Runtime/Modell/Backend, 30-min-Dauerlast, Avatar-FPS, Kombibetrieb, STT/TTS, Gedächtnislatenz, Ende-zu-Ende-Latenz, Akku) unter festgelegten, reproduzierbaren Bedingungen. → [`PERFORMANCE_REPORT.md`](../PERFORMANCE_REPORT.md).

## 10. Risiken, offene Fragen und Alternativen

| # | Risiko | Wahrsch. | Auswirkung | Gegenmaßnahme / Alternative |
|---|---|---|---|---|
| R1 | LLM-Dauerlast überlastet Thermik/Akku (Unity entfällt) | mittel | Ruckeln, Drosselung, Akku | Qualitätsprofile, Avatar-FPS dynamisch, 2B-Fallback, LLM auf CPU/NPU testen, Filament |
| R2 | RAM reicht auf 12 GB nicht für Vollbetrieb | mittel | Abstürze/LMK | Lade-/Entladestrategie, kleinere Modelle, B0 früh messen |
| R3 | Keine hochwertige freie weibliche deutsche Stimme | hoch | Kernanforderung „natürlich" verfehlt | Hörtest, Kokoro-de, eigenes Piper-Feintuning |
| R4 | espeak-ng GPL-3.0 | sicher (falls eingebunden) | keine (nur private Nutzung, entschieden) | bei späterer Weitergabe neu bewerten |
| R5 | Deutsche Gesprächsqualität eines 4B-Modells reicht nicht | mittel | Charakter wirkt flach | Modellvergleich, Prompt-/Persönlichkeitsdesign, ggf. LoRA-Feintuning (späte Phase) |
| R6 | Lokales Modell hält Inhaltsgrenzen (§14) nicht zuverlässig ein | hoch | Grenzverletzung | Mehrstufig: Consent-Kappung + Policy-Filter + Ersatzantwort + Red-Team-Tests |
| R7 | Qwen3-4B-Instruct-2507 nicht für LiteRT-LM verfügbar | sicher | Konvertierungsaufwand | llama.cpp-Pfad oder Gemma 4/Qwen3.5 |
| R8 | NPU in der Praxis nicht nutzbar für LLM auf SM8850 | mittel | kein Effizienzgewinn | GPU/CPU-Pfad; NPU nur als Bonus |
| R9 | ~~Unity-UaaL~~ | entfällt | – | Unity verworfen |
| R10 | Avatar-Bild(er): Herkunft/Rechte | niedrig | Verzögerung/Kosten | Asset-Entscheidung früh, Mobile-Budget festlegen |
| R11 | SQLCipher + FTS5 + Room nicht kombinierbar | mittel | Mehraufwand | Bundled-SQLite + Datei-/Feldverschlüsselung |
| R12 | Bibliothek bringt Netzwerkcode/Berechtigung mit (Unity, AARs) | mittel | Offline-Anforderung verletzt | Manifest-Check im Build, APK-Scan, Laufzeittest |
| R13 | Barge-in ohne gute Echo-Unterdrückung | mittel | VERA unterbricht sich selbst | Push-to-talk / Button-Unterbrechung |
| R14 | Build-Umgebung: Cloud ohne Android-SDK, Google Maven blockiert | sicher | Kein Android-Build in der Cloud | Builds auf Patricks PC oder Netzwerk-Richtlinie erweitern |

**Offene Fragen an Patrick:**
1. ~~Welche Gerätevariante?~~ → 16 GB (entschieden)
2. ~~Private Nutzung oder Weitergabe?~~ → nur privat (entschieden)
3. ~~Entwicklungs-PC?~~ → Entwicklung und Builds auf GitHub (entschieden, ADR-022)
4. ~~Avatar-Asset~~ → vorerst Bild (entschieden); welches Bild, liefert Patrick
5. Soll die Cloud-Umgebung Zugriff auf Google Maven bekommen (Netzwerk-Einstellung der Umgebung), oder laufen Android-Builds ausschließlich lokal?

## 11. Konkreter Umsetzungsplan Phase 2 (Android-Grundgerüst und lokale KI)

| Schritt | Inhalt | Abnahme |
|---|---|---|
| 2.1 | Gradle-Multimodul-Skelett (`app`, `core:*`, `ai:engine-api`, `ai:prompt`, `ai:response-parser`, `bench`), Version Catalog, Lint/Detekt, Manifest-Check-Task (kein `INTERNET`) | Build grün auf Patricks PC; Manifest-Check schlägt bei absichtlich eingefügtem `INTERNET` fehl |
| 2.2 | Compose-Grundgerüst: Navigation, Dark-Theme, Home (Avatar-Platzhalter), Chat, Modelle, Datenschutz-Seite; Fehler-/Ladezustände | App startet ohne Modell kontrolliert mit verständlichem Hinweis |
| 2.3 | Modellverwaltung: Import über SAF, SHA-256-Prüfung, Registry (Datei/JSON, DB folgt in Phase 4), Aktivieren/Entfernen | Import einer `.litertlm`-/`.gguf`-Datei funktioniert offline; falsche Prüfsumme wird abgelehnt |
| 2.4 | `LlmEngine`-Interface + LiteRT-LM-Implementierung (GPU, CPU-Fallback), Streaming in den Chat, Abbrechen | Deutsches Gespräch im Flugmodus, Token erscheinen gestreamt, UI bleibt flüssig |
| 2.5 | `bench`: Hardware-Profil + B0/B1/B2 für LiteRT-LM (Gemma 4 E4B, Qwen3.5-4B) | Messwerte mit Rohdaten in `PERFORMANCE_REPORT.md` |
| 2.6 | llama.cpp-Implementierung (NDK, OpenCL) mit Qwen3-4B-Instruct-2507 Q4_K_M; B2/B3 für alle Kandidaten | A/B-Tabelle; ADR-002/003 auf „angenommen" |
| 2.7 | Deutsch-Testset (40 Prompts) + Blindbewertung | Ergebnis in `TEST_REPORT.md` |
| 2.8 | Unit-Tests: Parser-Grundlagen, Prompt-Budget, Engine-Fakes; Instrumented: Offline-Start, Socket-Test | Tests grün, keine deaktivierten Tests |

Zusätzlich in 2.2: Home-Screen mit importierbarem Avatar-Bild (ADR-011).

Nicht in Phase 2: Persönlichkeit, Beziehungsmodul, Gedächtnis-DB, Audio (gemäß Roadmap).

## Roadmap Phasen 3–9 (Kurzfassung)

- **Phase 3:** Persönlichkeitsprofil, strukturierte Ausgabe/Validierung, Konsistenztests **+ §14: Beziehungszustände, Consent-Zustandsmaschine, InteractionPolicy (inkl. Tests 1–6, 9)**
- **Phase 4:** DB-Schema, Migrationen, FTS5, Embeddings, Extraktion, Zusammenfassungen, Löschung **+ §14: getrennte Präferenzspeicherung (Tests 7, 8)**
- **Phase 5:** STT/TTS/VAD, Stimmenauswahl, Barge-in, Berechtigungen
- **Phase 6 (neu zugeschnitten):** Ausdrucksbilder je Zustand, Überblendungen, Zustandsanzeige **+ §14: nicht explizite Ausdrücke, Positivliste (Test 10)**; 3D/Animation später neu entscheiden
- **Phase 7:** Emotionszuordnung, Viseme-Erzeugung (Darstellung erst mit animiertem Avatar), Ausdruck-Sprache-Sync **+ §14**
- **Phase 8:** Gerätebenchmark, Optimierung, Verschlüsselung, Netzwerkprüfung, Langzeittest **+ §14: Datenschutz-, Grenz- und Missbrauchstests (Tests 11, 12, Red-Team)**
- **Phase 9:** Release-Build, Erstinstallation, Modellinstallation, Backup/Restore, Doku

## Abnahme Phase 1 – Selbsteinschätzung

- Architektur nachvollziehbar dokumentiert: **ja**
- Kritische Risiken untersucht: **auf Basis offizieller Quellen ja; Gerätemessungen fehlen naturgemäß** (Phase 2)
- Technologieentscheidungen begründet: **ja, als „vorläufig" wo Messungen ausstehen**
- Offene Punkte ausdrücklich aufgeführt: **ja** (oben, sowie je Dokument)

## Geänderte / neue Dateien

`README.md`, `ARCHITECTURE.md`, `TECHNICAL_DECISIONS.md`, `AI_ENGINE.md`, `AUDIO_SYSTEM.md`, `AVATAR_SYSTEM.md`, `DATABASE_SCHEMA.md`, `RELATIONSHIP_ENGINE.md`, `PRIVACY_AND_SECURITY.md`, `PERFORMANCE_REPORT.md`, `TEST_REPORT.md`, `CHANGELOG.md`, `docs/PHASE1_REPORT.md`, `docs/LICENSES.md`, `docs/VERA_Master_Entwicklungsauftrag.md`, `schemas/vera_response.v1.schema.json`.

## Hauptquellen

- LiteRT-LM Overview & Android-Guide: https://developers.google.com/edge/litert-lm/overview · https://developers.google.com/edge/litert-lm/android
- LiteRT Qualcomm-NPU-Blog (24.11.2025): https://developers.googleblog.com/en/unlocking-peak-performance-on-qualcomm-npu-with-litert/
- llama.cpp OpenCL-Backend: https://github.com/ggml-org/llama.cpp/blob/master/docs/backend/OPENCL.md
- Qwen3-4B-Instruct-2507: https://huggingface.co/Qwen/Qwen3-4B-Instruct-2507
- LiteRT-Community Qwen3.5-4B: https://huggingface.co/litert-community/Qwen3.5-4B
- Gemma 4 auf LiteRT-LM: https://developers.google.com/edge/litert-lm/models/gemma-4
- OPPO Find X9 Ultra Spezifikationen: https://www.oppo.com/en/smartphones/series-find-x/find-x9-ultra/specs/
- Unity as a Library (6000.3): https://docs.unity.com/en-us/engine/6000.3/manual/platform-specific/cross-platform-features/unityasa-library
- Unity Pricing: https://unity.com/products/pricing-updates
- sherpa-onnx: https://github.com/k2-fsa/sherpa-onnx
- Piper-Stimmen (de_DE): https://huggingface.co/rhasspy/piper-voices
- Parakeet TDT 0.6B v3: https://huggingface.co/OpenASR/parakeet-tdt-0.6b-v3
- Room + FTS5 / BundledSQLiteDriver: https://developer.android.com/reference/androidx/sqlite/driver/bundled/BundledSQLiteDriver
