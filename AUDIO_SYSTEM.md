# AUDIO_SYSTEM.md – Offline-Sprache (STT, TTS, Lip-Sync-Daten)

Stand: 2026-12-08 · Phase 1 (Analyse, keine Implementierung, nichts gemessen)

## 1. Framework: sherpa-onnx

- Lizenz **Apache-2.0** (LICENSE im Repo `k2-fsa/sherpa-onnx` geprüft), aktuelle Version 2.0.3 (PyPI, 22.11.2026).
- Bietet auf Android (arm64): VAD (silero-vad), Streaming- und Nicht-Streaming-ASR (Whisper, Zipformer, Paraformer, Moonshine, NeMo-Transducer u. a.), TTS (Piper/VITS, Kokoro, Matcha).
- Vorteil: **eine** native Bibliothek/ONNX-Runtime für STT, TTS und VAD → weniger Speicher, ein Integrationspfad.

Alternativen: whisper.cpp (MIT) für STT; Android-System-TTS wird bewusst **nicht** als primäre Lösung verwendet (Offline-Verfügbarkeit hängt von Sprachpaketen ab, Stimme nicht kontrollierbar).

## 2. Spracherkennung (STT)

Ansatz: **VAD + Äußerungs-Erkennung** (nicht-streamend). Erst nach Sprechpause wird erkannt; Teilergebnisse sind für VERA nicht nötig, weil das LLM ohnehin die ganze Äußerung braucht.

| Kandidat | Lizenz | Deutsch | Größe | Bemerkung |
|---|---|---|---|---|
| Whisper small / large-v3-turbo (via sherpa-onnx oder whisper.cpp) | MIT | ja, multilingual | small ~0,25 GB int8; turbo deutlich größer | bewährt; turbo evtl. zu langsam/zu groß |
| NVIDIA Parakeet TDT 0.6B v3 | **CC-BY-4.0** (Namensnennung nötig) | ja (25 europäische Sprachen) | ~0,6 B Parameter, int8 ~0,9 GB | Verfügbarkeit als fertiges sherpa-onnx-Paket **noch zu verifizieren** |
| Zipformer/Paraformer | Apache-2.0 | kein offizielles deutsches Modell gefunden | – | ausgeschieden |

Auswahl nach Messung (B6): deutsche WER auf eigenem Testset (≥ 50 Sätze, Patricks Stimme + 1–2 weitere Sprecher, Umgebungslärm), Real-Time-Factor, RAM.

## 3. Sprachsynthese (TTS)

| Kandidat | Lizenz Engine | Stimme / Datensatz | Bewertung |
|---|---|---|---|
| Piper-Stimme `de_DE-kerstin-low` | Modell MIT, Datensatz CC0 | weiblich, **low** (16 kHz) | lizenzrechtlich sauber, Qualität vermutlich unzureichend |
| `de_DE-eva_k-x_low` | Lizenz je MODEL_CARD prüfen | weiblich, **x_low** | Qualität vermutlich unzureichend |
| `de_DE-ramona-low` | Lizenz je MODEL_CARD prüfen | weiblich, **low** | Qualität vermutlich unzureichend |
| `de_DE-thorsten-medium/high` | Datensatz CC0 | **männlich** | passt nicht zur Figur |
| Kokoro-82M deutsche Community-Feintunes | Modell Apache-2.0, Feintunes einzeln prüfen | gemischt | Kandidat, Lizenz und Qualität offen |
| **Eigene Piper-Stimme** trainieren/feintunen | – | weiblicher Datensatz mit freier Lizenz (oder eigene Sprecherin mit schriftlicher Einwilligung) | beste Kontrolle, aber Aufwand (Training auf PC-GPU) |

**Wichtige Feststellung:** Für Deutsch gibt es in `rhasspy/piper-voices` nur männliche Stimmen in Medium/High-Qualität; die weiblichen Stimmen (kerstin, eva_k, ramona) sind *low* bzw. *x_low*. Eine „natürlich klingende weibliche deutsche Stimme" ist damit **ein offenes Kernrisiko**. Empfehlung: in Phase 5 zuerst Hörtest (kerstin-low, ramona-low, Kokoro-de-Varianten), parallel Machbarkeit eines Piper-Feintunings klären.

### Lizenzhinweis espeak-ng (GPL-3.0)

Piper-/VITS-Stimmen nutzen espeak-ng zur Phonemisierung; espeak-ng steht unter **GPL-3.0** (COPYING im Repo geprüft). Nach unserem Kenntnisstand bindet sherpa-onnx dafür einen espeak-ng-Fork ein – **vor Integration im Build verifizieren**. Folge: Wird die App *weitergegeben*, gelten GPL-3.0-Pflichten für das Gesamtwerk (Quellcode-Angebot). Für rein private Nutzung ohne Weitergabe ist das unkritisch. → **Entschieden (2026-12-08):** nur private Nutzung, daher unkritisch.

## 4. Audio-Pipeline

```text
Mikrofon (AudioRecord 16 kHz mono, nur im aktiven Sprachmodus)
  → VAD (silero) → Äußerung → STT → Text → Orchestrator
LLM-Textstream → Satzsegmentierer → TTS (satzweise, Warteschlange)
  → PCM-Puffer → AudioTrack (Low-Latency)  ─┬→ Lautsprecher
                                             └→ Visem-/Amplituden-Analyse → Avatar
```

- **Unterbrechbarkeit (Barge-in):** Während VERA spricht, läuft VAD weiter (mit Echo-Unterdrückung `AcousticEchoCanceler`, falls verfügbar). Erkannte Nutzersprache → TTS-Queue leeren, `AudioTrack` stoppen, Avatar auf `listening`. Ohne zuverlässige AEC: Barge-in nur per Button (Risiko).
- **Latenz-Ziel (zu validieren):** Sprechende → erste hörbare Silbe < 2,5 s (VAD-Pause + STT + TTFT + erster Satz TTS).
- **Audio-Fokus** und Kopfhörer/Bluetooth-Routing über `AudioManager`.

## 5. Lip-Sync-Daten

Anforderung: echte Synchronisierung, keine Zufallsanimation.

Hinweis: Solange der Avatar ein Bild ist, werden Visem-Daten nur erzeugt/getestet, aber nicht dargestellt.

- **Variante A (Basis, empfohlen für Phase 7):** Audioanalyse des tatsächlich abgespielten PCM in festen Fenstern (z. B. 10–20 ms) → Formant-/MFCC-basierte Visem-Klassifikation (Prinzip wie das Unity-Paket uLipSync, Lizenz vor Nutzung prüfen). Funktioniert mit jeder TTS-Engine, inkl. Pausen und Abbruch (kein Audio = neutraler Mund).
- **Variante B (Ausbau):** Phonemfolge + Dauern aus der TTS (Piper/VITS liefert intern Phoneme und Dauern; sherpa-onnx-API muss dafür ggf. erweitert werden) → Visem-Zeitleiste vorab, Abgleich über `AudioTrack.getTimestamp()`.
- Visem-Satz: ca. 12–15 Viseme (Oculus/ARKit-ähnlich), Mapping auf Blend Shapes im Avatar.

## 6. Schnittstellen (Entwurf)

```kotlin
interface SpeechRecognizer {
    val state: StateFlow<SttState>
    fun listen(): Flow<SttEvent>          // SpeechStarted, SpeechEnded, Final(text, confidence)
    suspend fun stop()
}
interface SpeechSynthesizer {
    fun speak(utteranceId: String, text: String, style: SpeakingStyle): Flow<TtsChunk> // PCM + optional Phoneme
    suspend fun stopAll()
}
interface VisemeSource { fun visemes(): Flow<VisemeFrame> }   // (timestampMs, viseme, weight)
```

## 7. Offene Punkte

- [ ] Parakeet v3 als sherpa-onnx-Paket verfügbar? Speicher/RTF auf Gerät
- [ ] Hörtest weibliche deutsche Stimmen; ggf. Feintuning-Plan
- [ ] espeak-ng-Einbindung in sherpa-onnx-Android-AAR bestätigen; GPL-Entscheidung
- [ ] AEC-Qualität auf dem Find X9 Ultra (Barge-in)

## 8. Voice Experience 2.0 (§15.11) – Ergänzungen

- **Ein Stack für alles:** Voice Notes und Live Voice nutzen dieselben `SpeechRecognizer`- und `SpeechSynthesizer`-Instanzen.
- **Stimme pro Charakter:** `CharacterProfile.voice` (Stimm-ID, Tempo, Tonhöhe). Es gibt keine zufällige Stimme pro Sitzung. Fehlt die Stimme, wird das klar angezeigt, ohne stillen Wechsel.
- **Voice Notes:** Eine TTS-Ausgabe wird als komprimierte Datei (Opus/AAC über `MediaCodec`) in `media(kind='voice_note')` gespeichert und mit der Nachricht verknüpft. Eingehende Sprachnachrichten des Nutzers werden per STT transkribiert, und das Audio wird nur gespeichert, wenn der Nutzer es aktiviert.
- **Reihenfolge (aktualisiert):** Push-to-talk ist die erste Ausbaustufe. Danach folgt der kontinuierliche Modus. Mikrofonanzeige und Stummschalter sind immer sichtbar.
- **Live Voice:** VAD-gesteuerter Sprecherwechsel, Unterbrechung (Barge-in), Abbrechen und Fortsetzen (PRD-6).
- **Wiedergabeverlauf:** Liste der Voice Notes je Gespräch, einzeln löschbar.
