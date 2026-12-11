# ARCHITECTURE.md – VERA Gesamtarchitektur

Stand: 2026-12-08 · Phase 1 (Entwurf, noch nicht implementiert)

> **Historisches Planungsdokument (Phase 1).** Der Code ist inzwischen deutlich weiter. Aktueller Ist-Stand: [docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md)

## 1. Leitprinzipien

1. **Offline by design:** keine `INTERNET`-Berechtigung, kein Netzwerkcode im Release; Modelle werden per Datei-Import (USB/SAF) installiert.
2. **Module hinter Schnittstellen:** KI-Runtime, Persönlichkeit, Beziehung/Consent, Gedächtnis, Audio und Avatar kennen sich nur über Interfaces in `core:model` bzw. eigenen `*-api`-Modulen.
3. **Die KI schlägt vor, die App entscheidet:** Modellausgaben sind Vorschläge (Text + Zustände), die gegen Positivlisten validiert werden. Consent-, Grenz- und Animationsentscheidungen trifft deterministischer App-Code.
4. **UI blockiert nie:** Inferenz, DB und Audio laufen auf eigenen Coroutine-Dispatchern; UI beobachtet `StateFlow`s.
5. **Kontrollierter Start ohne Modell/Avatar:** jeder Dienst hat einen expliziten Zustand (`NotInstalled`, `Loading`, `Ready`, `Failed(reason)`).
6. **Messen statt annehmen:** Qualitätsprofile (Hoch/Mittel/Sparsam) werden nach Gerätemessungen festgelegt.

## 2. Schichtenmodell (aktualisiert für §15)

```text
┌──────────────────────────────────────────────────────────────────────────┐
│ UI (Compose, MVVM): Home/Avatarbild · Chat (+Branches) · Live Voice ·      │
│ Gedächtnis · Charaktereditor · Persona · Mood · Beziehung & Stil ·         │
│ Medien · Stimmen · Modelle & Ressourcen · Proaktivität · Datenschutz/Backup│
├──────────────────────────────────────────────────────────────────────────┤
│ Orchestrierung: ConversationOrchestrator (ein Zug), VoiceSession,          │
│ MediaWorkflows, ProactiveWorker                                            │
├────────┬────────┬────────┬────────┬────────┬────────┬────────┬───────────┤
│ ai     │character│conver- │ mood   │relation│ memory │ audio  │ media     │
│ engine │ persona │ sation │        │ ship   │  2.0   │ stt/tts│ avatar    │
│ prompt │ profile │ kinds  │        │ consent│ fts    │ voice  │ gallery   │
│ parser │ editor  │ branch │        │ policy │ vectors│ notes  │ imagegen  │
│        │ import/ │ search │        │ prefs  │ summary│ visemes│ (optional)│
│        │ export  │ export │        │        │        │        │           │
├────────┴────────┴────────┴────────┴────────┴────────┴────────┴───────────┤
│ proactive (Scheduler, Policy) · resources (Messung/Anzeige)               │
├──────────────────────────────────────────────────────────────────────────┤
│ security: Keystore, SQLCipher, Medienverschlüsselung, Offline-Validierung, │
│ Log-Redaktion · core: Modelle, Enums, Dispatcher, Result, Clock            │
└──────────────────────────────────────────────────────────────────────────┘
```

Begriffe der Modi: `docs/PRODUCT_REQUIREMENTS.md` §2 (ADR-013).

## 3. Gesprächsablauf (ein Zug)

1. **Eingabe:** Text oder Sprache (VAD → STT, siehe `AUDIO_SYSTEM.md`).
2. **Steuerbefehle zuerst:** `ConsentManager.onUserInput()` prüft deterministisch auf „Stopp", „Pause", „Thema wechseln", „Zurück zum normalen Chat" – *bevor* das LLM läuft. Treffer → sofortiger Moduswechsel, laufende Generierung/TTS werden abgebrochen.
2b. **Charakterdenken (`reasoning`, §16):** Turn-Klassifikator, Abruf von Überzeugungen, Anliegen und offenen Fäden, State Brief. Ablauf im Detail in `CHARACTER_REASONING.md` §8.
3. **Kontextaufbau (`ai:prompt`):** Charakterprofil (strukturiert → kompakte Anweisungen), Persona, MoodStyle, Gesprächsart und ggf. Szenenkontext, aktuelles *erlaubtes* IntimacyLevel, Verlauf des aktuellen Branches, relevante Erinnerungen (FTS5 + Vektor, gefiltert nach Status/Löschung), Gesprächszusammenfassung, letzte N Nachrichten. Token-Budget fest.
4. **Inferenz (`LlmEngine.generate`)** → Token-Stream.
5. **Parser:** extrahiert Zustandsfelder sobald vollständig, streamt `text`.
6. **Policy:** `InteractionPolicy` prüft Text (lokal, regelbasiert + optional kleines lokales Klassifikationsmodell) gegen Inhaltsgrenzen; `ConsentManager` klemmt `dialogue_mode` auf den erlaubten Modus; `AvatarCommandMapper` mappt Zustände auf die Animations-Positivliste.
7. **Ausgabe parallel:** UI-Text, TTS (satzweise), Avatar-Zustand, Visem-Stream.
8. **Nachbereitung (asynchron):** Ein UpdateExtractor schlägt Erinnerungen, Überzeugungsänderungen, Fäden und Anliegen vor. Die StateUpdateRules prüfen Evidenz, Änderungsgrenzen und Herkunft. Dazu kommen eine Zusammenfassung bei Bedarf und die Persönlichkeitsentwicklung innerhalb fester Grenzen. Vor der Ausgabe prüft der StyleGuard auf Wiederholungen.

## 4. Modul- / Gradle-Struktur (konsolidiert, inkl. §14 und §15.5)

Die Vorschläge aus §8, §14.1 und §15.5 sind auf Gradle-Module abgebildet. Abweichungen:
- Tests liegen **im jeweiligen Modul** (`src/test`, `src/androidTest`). Übergreifende Abnahmetests liegen in `:app` (androidTest) und `:bench`.
- Unity entfällt (ADR-011); `avatar/` wird Teil von `:media`.
- `voice/` aus §15.5 und `audio/` aus §8 werden zu **einem** Audio-Bereich zusammengelegt.
- `companion-profile/` wird zu `:character`, `user-persona/` zu `:persona`, `mood-engine/` zu `:mood`, `proactive-interaction/` zu `:proactive` und `media-studio/` zu `:media` plus `:imagegen`.
- `conversation-search` und `conversation-export` liegen in `:conversation`.

```text
App2/
├── app/                         # Compose-UI, Navigation, DI, Orchestrator, Abnahmetests
├── core/model/                  # gemeinsame Typen, Enums des Antwortschemas, IDs
├── core/common/                 # Dispatcher, Clock, Result, Logging (redigiert)
├── ai/engine-api/               # LlmEngine
├── ai/engine-litertlm/          # LiteRT-LM (Android)
├── ai/engine-llamacpp/          # llama.cpp (Android, NDK)
├── ai/engine-fake/              # Test-/Entwicklungs-Engine
├── ai/prompt/                   # Kontextaufbau, Token-Budget
├── ai/response-parser/          # Streaming-Parser + Validierung
├── character/                   # CharacterProfile, Editor-Logik, Import/Export
├── persona/                     # UserPersona
├── conversation/                # Gesprächsarten, Branches, Suche, Export
├── mood/                        # MoodEngine (Style + State)
├── personality/                 # PersonalityState (begrenzte Entwicklung)
├── reasoning/                   # Charakterdenken §16: Beliefs, Concerns, Threads, StateBrief, StyleGuard, Update-Regeln
├── relationship/{state,consent,boundary,policy,preferences}/
├── memory/{data,domain}/        # Room/SQLCipher, Gedächtnis 2.0
├── audio/{stt,tts,manager,voice-notes}/
├── media/                       # Avatarbild, Ausdrucksbilder, Galerie, Presets
├── imagegen/                    # optional (P2), separat ladbar
├── proactive/                   # Scheduler, NotificationPolicy, Opt-in
├── resources/                   # Ressourcenmessung und -anzeige
├── security/                    # Schlüssel, Verschlüsselung, Offline-Validierung
├── bench/                       # Benchmark-App/Instrumentation
├── schemas/                     # versionierte JSON-Schemata
└── docs/
```

Abhängigkeitsregel: Feature-Module hängen nur von `core:*` und `*-api`-Modulen ab, nie direkt voneinander. Die Verdrahtung erfolgt in `:app` per manuellem DI (zunächst kein Hilt, um die Build-Komplexität klein zu halten). `relationship` greift **nicht** auf `memory/data` zu, sondern nur über `PreferenceStore`/`MemoryGateway` (§14.1).

## 5. Zentrale Schnittstellen (Auszug)

```kotlin
interface LlmEngine            // siehe AI_ENGINE.md
interface SpeechRecognizer     // siehe AUDIO_SYSTEM.md
interface SpeechSynthesizer    // siehe AUDIO_SYSTEM.md
interface AvatarController     // siehe AVATAR_SYSTEM.md
interface MemoryGateway        // siehe DATABASE_SCHEMA.md
interface ConsentManager       // siehe RELATIONSHIP_ENGINE.md
interface CharacterRepository, PersonaRepository, BranchManager, MoodEngine, ProactiveScheduler // siehe CONVERSATION_AND_CHARACTERS.md
interface MediaRepository      // siehe AVATAR_SYSTEM.md
interface PersonalityProvider {
    fun profile(): StateFlow<PersonalityProfile>   // Basisprofil (nur Nutzer ändert)
    fun dynamicState(): StateFlow<PersonalityState> // begrenzte Entwicklung
}
```

## 6. Ressourcenplanung (Planungswerte, nicht gemessen)

Basis ist die **16-GB-Variante** (Patricks Gerät, Angabe vom 2026-12-08). Wie viel RAM Android/ColorOS einer Vordergrund-App tatsächlich lässt, ist **offen** und wird in B0 gemessen.

| Komponente | Planungsbudget RAM | Datei auf Speicher | Grundlage |
|---|---|---|---|
| LLM 4B int4 inkl. KV-Cache (4k Kontext) | 3,0–5,5 GB | 2,3–3,7 GB | Model Cards: Peak 4,4–5,7 GB auf anderen Geräten |
| Avatar (Bild/Ausdrucksbilder) | < 0,1 GB | < 0,05 GB | Unity verworfen |
| STT (VAD + Modell) | 0,2–1,0 GB | 0,1–0,9 GB | Whisper small / Parakeet int8 |
| TTS (Piper/VITS) | 0,1–0,2 GB | 0,06–0,12 GB | Piper-Medium-Stimmen |
| Embedding-Modell | 0,2–0,4 GB | ~0,2–0,3 GB | EmbeddingGemma-Klasse |
| App, DB, UI | 0,2–0,3 GB | DB wächst | Schätzung |
| Bildgenerierung (optional, nie gleichzeitig mit LLM) | ~1–2 GB | ~1 GB (SD1.5 quantisiert) | AI-Hub-Angabe; Stufe 2 |
| Medien (Bilder, Voice Notes) | – | wächst, in Ressourcenanzeige sichtbar | – |
| **Summe** | **≈ 3,8–7,5 GB** | **≈ 3–6 GB** | |

Folgerungen:
- Mit 16 GB und ohne Unity ist der Vollbetrieb mit 4B voraussichtlich möglich. Mit einem 8–9B-Modell (§16, Option) wird es wieder knapp, daher gilt weiter: **nicht gesichert** → Qualitätsprofile vorsehen (z. B. Embedding-Modell nur außerhalb der Antwortgenerierung laden, STT nach Erkennung entladen, Fallback-Modell 2B).
- Speicherplatz (512 GB / 1 TB) ist unkritisch.
- Thermik: Ohne 3D-Avatar ist das LLM der Hauptverbraucher; Dauerlast wird in B3/B5 gemessen.

## 7. Lebenszyklus & Hintergrund

- Inferenz nur im Vordergrund; beim Verlassen der App: laufende Generierung abbrechen, Modelle nach konfigurierbarer Zeit entladen.
- Sprachmodus: `ForegroundService` mit Typ `microphone`, nur solange der Nutzer den Sprachmodus aktiv hat.
- `onTrimMemory`/`ComponentCallbacks2` → abgestufte Entlastung (Embedding → STT → Avatar-Qualität → Modell entladen).
- Thermik: `PowerManager.getThermalHeadroom()` / `OnThermalStatusChangedListener` → Qualitätsprofil herunterschalten.
