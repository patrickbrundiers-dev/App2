# ARCHITECTURE.md – VERA Gesamtarchitektur

Stand: 2026-12-08 · Phase 1 (Entwurf, noch nicht implementiert)

## 1. Leitprinzipien

1. **Offline by design:** keine `INTERNET`-Berechtigung, kein Netzwerkcode im Release; Modelle werden per Datei-Import (USB/SAF) installiert.
2. **Module hinter Schnittstellen:** KI-Runtime, Persönlichkeit, Beziehung/Consent, Gedächtnis, Audio und Avatar kennen sich nur über Interfaces in `core:model` bzw. eigenen `*-api`-Modulen.
3. **Die KI schlägt vor, die App entscheidet:** Modellausgaben sind Vorschläge (Text + Zustände), die gegen Positivlisten validiert werden. Consent-, Grenz- und Animationsentscheidungen trifft deterministischer App-Code.
4. **UI blockiert nie:** Inferenz, DB und Audio laufen auf eigenen Coroutine-Dispatchern; UI beobachtet `StateFlow`s.
5. **Kontrollierter Start ohne Modell/Avatar:** jeder Dienst hat einen expliziten Zustand (`NotInstalled`, `Loading`, `Ready`, `Failed(reason)`).
6. **Messen statt annehmen:** Qualitätsprofile (Hoch/Mittel/Sparsam) werden nach Gerätemessungen festgelegt.

## 2. Schichtenmodell

```text
┌──────────────────────────────────────────────────────────────┐
│ UI (Jetpack Compose, MVVM)                                   │
│ Home/Avatar · Chat · Sprachmodus · Gedächtnis · Persönlichkeit│
│ Beziehung & Gesprächsstil · Stimme · Modelle · Datenschutz ·  │
│ Backup                                                        │
├──────────────────────────────────────────────────────────────┤
│ Orchestrierung: ConversationOrchestrator (Use Cases)          │
│  STT → Kontextaufbau → LLM → Parser → Consent/Policy →        │
│  TTS + Avatar + Gedächtnis-Extraktion                         │
├──────────┬──────────┬──────────┬──────────┬────────┬─────────┤
│ ai       │personality│relationship│ memory │ audio  │ avatar  │
│ engine-api│ profile  │ consent    │ repo   │ stt    │ bridge  │
│ litertlm │ emotion  │ boundary   │ fts    │ tts    │ protocol│
│ llamacpp │ style    │ policy     │ vectors│ visemes│ (Unity) │
│ prompt   │          │ prefs-api  │ summary│ manager│         │
│ parser   │          │            │        │        │         │
├──────────┴──────────┴──────────┴──────────┴────────┴─────────┤
│ security: Verschlüsselung (Keystore + SQLCipher), Offline-    │
│ Validierung, Log-Redaktion · core: Modelle, Dispatcher, Result│
└──────────────────────────────────────────────────────────────┘
```

## 3. Gesprächsablauf (ein Zug)

1. **Eingabe:** Text oder Sprache (VAD → STT, siehe `AUDIO_SYSTEM.md`).
2. **Steuerbefehle zuerst:** `ConsentManager.onUserInput()` prüft deterministisch auf „Stopp", „Pause", „Thema wechseln", „Zurück zum normalen Chat" – *bevor* das LLM läuft. Treffer → sofortiger Moduswechsel, laufende Generierung/TTS werden abgebrochen.
3. **Kontextaufbau (`ai:prompt`):** Persönlichkeitsprofil (strukturiert → kompakte Anweisungen), aktueller *erlaubter* Gesprächsmodus, relevante Erinnerungen (FTS5 + Vektor, gefiltert nach Status/Löschung), Gesprächszusammenfassung, letzte N Nachrichten. Token-Budget fest.
4. **Inferenz (`LlmEngine.generate`)** → Token-Stream.
5. **Parser:** extrahiert Zustandsfelder sobald vollständig, streamt `text`.
6. **Policy:** `InteractionPolicy` prüft Text (lokal, regelbasiert + optional kleines lokales Klassifikationsmodell) gegen Inhaltsgrenzen; `ConsentManager` klemmt `dialogue_mode` auf den erlaubten Modus; `AvatarCommandMapper` mappt Zustände auf die Animations-Positivliste.
7. **Ausgabe parallel:** UI-Text, TTS (satzweise), Avatar-Zustand, Visem-Stream.
8. **Nachbereitung (asynchron):** Erinnerungskandidaten extrahieren (als *unbestätigt*), Zusammenfassung bei Bedarf, Persönlichkeitsentwicklung innerhalb Grenzen.

## 4. Modul- / Gradle-Struktur (Abweichung vom Vorschlag im Auftrag)

Der Vorschlag im Auftrag (§8) wird in Gradle-Module übersetzt. Abweichungen und Begründung:

- Tests liegen **im jeweiligen Modul** (`src/test`, `src/androidTest`) statt in einem zentralen `tests/`-Baum → Standard-Gradle, jedes Modul separat testbar. Übergreifende End-to-End- und Offline-Tests in `:app` (androidTest) und `:bench`.
- Das Unity-Projekt liegt außerhalb des Gradle-Builds unter `avatar/unity-project/`; nur der exportierte `unityLibrary` wird eingebunden.
- `relationship-engine` (Auftrag §14) wird zu `:relationship:*`.

```text
App2/
├── app/                         # Compose-UI, Navigation, DI, Orchestrator
├── core/model/                  # gemeinsame Datentypen, Enums des Antwortschemas
├── core/common/                 # Dispatcher, Result-Typen, Logging (redigiert)
├── ai/engine-api/               # LlmEngine-Interface
├── ai/engine-litertlm/          # Implementierung LiteRT-LM
├── ai/engine-llamacpp/          # Implementierung llama.cpp (JNI, NDK)
├── ai/prompt/                   # Kontextaufbau, Token-Budget
├── ai/response-parser/          # Streaming-JSON-Parser + Validierung
├── personality/                 # Profil, Emotion-Engine, Stil, Verhaltenszustand
├── relationship/state/          # Beziehungs-/Gesprächsmodi
├── relationship/consent/        # ConsentManager (Zustandsmaschine)
├── relationship/boundary/       # Grenzen, unerwünschte Themen
├── relationship/policy/         # InteractionPolicy (Inhaltsgrenzen)
├── relationship/preferences/    # Präferenz-API (Speicherung über memory)
├── memory/data/                 # Room/SQLCipher, Migrationen, FTS5
├── memory/domain/               # MemoryManager, Extraktion, Ranking, Vektorsuche
├── audio/stt/  audio/tts/  audio/manager/   # sherpa-onnx-Anbindung
├── avatar/bridge/               # Android↔Unity-Protokoll (kein Unity-Code)
├── avatar/unity-project/        # Unity 6 LTS + URP (separates Projekt)
├── security/                    # Schlüsselverwaltung, Offline-Validierung
├── bench/                       # Benchmark-App/Instrumentation
├── schemas/                     # versionierte JSON-Schemata
└── docs/
```

Abhängigkeitsregel: Feature-Module hängen nur von `core:*` und `*-api`-Modulen ab, nie voneinander direkt; Verdrahtung in `:app` (Hilt oder manuelles DI). `relationship` greift **nicht** auf `memory/data` zu, sondern nur über `PreferenceStore`-/`MemoryGateway`-Interfaces (Auftrag §14.1).

## 5. Zentrale Schnittstellen (Auszug)

```kotlin
interface LlmEngine            // siehe AI_ENGINE.md
interface SpeechRecognizer     // siehe AUDIO_SYSTEM.md
interface SpeechSynthesizer    // siehe AUDIO_SYSTEM.md
interface AvatarController     // siehe AVATAR_SYSTEM.md
interface MemoryGateway        // siehe DATABASE_SCHEMA.md
interface ConsentManager       // siehe RELATIONSHIP_ENGINE.md
interface PersonalityProvider {
    fun profile(): StateFlow<PersonalityProfile>   // Basisprofil (nur Nutzer ändert)
    fun dynamicState(): StateFlow<PersonalityState> // begrenzte Entwicklung
}
```

## 6. Ressourcenplanung (Planungswerte, nicht gemessen)

Basis ist die **12-GB-Variante** (kleinere Variante = sicherer Planungsfall). Wie viel RAM Android/ColorOS einer Vordergrund-App tatsächlich lässt, ist **offen** und wird in B0 gemessen.

| Komponente | Planungsbudget RAM | Datei auf Speicher | Grundlage |
|---|---|---|---|
| LLM 4B int4 inkl. KV-Cache (4k Kontext) | 3,0–5,5 GB | 2,3–3,7 GB | Model Cards: Peak 4,4–5,7 GB auf anderen Geräten |
| Avatar (Unity Runtime + Szene + Texturen) | 0,6–1,0 GB (Ziel) | 0,3–0,8 GB | Zielwert; Unity-Doku: entladen bleiben 80–180 MB belegt |
| STT (VAD + Modell) | 0,2–1,0 GB | 0,1–0,9 GB | Whisper small / Parakeet int8 |
| TTS (Piper/VITS) | 0,1–0,2 GB | 0,06–0,12 GB | Piper-Medium-Stimmen |
| Embedding-Modell | 0,2–0,4 GB | ~0,2–0,3 GB | EmbeddingGemma-Klasse |
| App, DB, UI | 0,2–0,3 GB | DB wächst | Schätzung |
| **Summe** | **≈ 4,3–8,4 GB** | **≈ 3–6 GB** | |

Folgerungen:
- Auf 12 GB ist der Gleichzeitig-Betrieb am oberen Rand **nicht gesichert** → Qualitätsprofile vorsehen (z. B. Embedding-Modell nur außerhalb der Antwortgenerierung laden, STT nach Erkennung entladen, Avatar-Texturen 2K statt 4K, Fallback-Modell 2B).
- Speicherplatz (512 GB / 1 TB) ist unkritisch.
- Thermik: Dauerlast aus LLM-GPU + Unity-GPU teilt sich eine Adreno-GPU → größtes Leistungsrisiko, wird in B5 gemessen.

## 7. Lebenszyklus & Hintergrund

- Inferenz nur im Vordergrund; beim Verlassen der App: laufende Generierung abbrechen, Modelle nach konfigurierbarer Zeit entladen.
- Sprachmodus: `ForegroundService` mit Typ `microphone`, nur solange der Nutzer den Sprachmodus aktiv hat.
- `onTrimMemory`/`ComponentCallbacks2` → abgestufte Entlastung (Embedding → STT → Avatar-Qualität → Modell entladen).
- Thermik: `PowerManager.getThermalHeadroom()` / `OnThermalStatusChangedListener` → Qualitätsprofil herunterschalten.
