# Lizenzprüfung der vorgesehenen Komponenten

Stand: 2026-12-08. „Geprüft" = Original-Quelle (LICENSE-Datei im Repo, offizielle Model Card bzw. Herstellerseite) eingesehen. „Offen" = vor Integration zu prüfen. Keine Rechtsberatung.

| Komponente | Lizenz | Status | Quelle | Pflichten / Hinweise |
|---|---|---|---|---|
| LiteRT-LM | Apache-2.0 | geprüft | github.com/google-ai-edge/LiteRT-LM (LICENSE) | NOTICE weitergeben |
| llama.cpp / ggml | MIT | geprüft | github.com/ggml-org/llama.cpp (LICENSE) | Copyright-Hinweis |
| whisper.cpp | MIT | geprüft | github.com/ggml-org/whisper.cpp (LICENSE) | Copyright-Hinweis |
| sherpa-onnx | Apache-2.0 | geprüft | github.com/k2-fsa/sherpa-onnx (LICENSE), PyPI 2.0.3 | ONNX Runtime (MIT) als Abhängigkeit prüfen |
| espeak-ng (Phonemisierung für Piper/VITS) | **GPL-3.0** | geprüft | github.com/espeak-ng/espeak-ng (COPYING) | App ist **nur für private Nutzung** (Entscheidung 2026-12-08) → keine Weitergabe, GPL-Pflichten greifen nicht. Bei späterer Weitergabe neu bewerten |
| Piper-Engine (neu: OHF-Voice/piper1-gpl) | GPL-3.0 (laut Repo-Name/Release-Seite) | teilweise | github.com/OHF-Voice/piper1-gpl | Wird nicht direkt genutzt (sherpa-onnx führt Piper-Modelle aus) |
| Piper-Stimme thorsten (m) | Datensatz CC0, Repo MIT | geprüft | HF rhasspy/piper-voices MODEL_CARD | – |
| Piper-Stimme kerstin (w, low) | Datensatz CC0, Repo MIT | geprüft | HF rhasspy/piper-voices MODEL_CARD | – |
| Piper-Stimmen eva_k, ramona | – | offen | MODEL_CARD je Stimme | – |
| Supertonic 3 (Stimme, ADR-035) | Code MIT, Modell OpenRAIL-M | teilweise (LICENSE im Paket = MIT; Modelllizenz laut README OpenRAIL-M, Volltext auf HF nicht eingesehen, HF aus der Cloud gesperrt) | github.com/supertone-inc/supertonic, HF Supertone/supertonic-3 | OpenRAIL-M: Nutzungsbeschränkungen (kein Missbrauch, z. B. Täuschung/Identitätsnachahmung); private Nutzung unkritisch |
| Apache Commons Compress 1.28.0 | Apache-2.0 | bekannt | commons.apache.org/compress | NOTICE weitergeben |
| Whisper-Modelle (OpenAI) | MIT | offen (bekannt MIT, Model Card nicht erneut eingesehen) | HF openai/whisper-* | – |
| NVIDIA Parakeet TDT 0.6B v3 | CC-BY-4.0 | geprüft (über Model-Card-Kopie) | HF OpenASR/parakeet-tdt-0.6b-v3 | Namensnennung in der App |
| Qwen3-4B-Instruct-2507 | Apache-2.0 | geprüft | HF Qwen/Qwen3-4B-Instruct-2507 | – |
| Qwen3.5-4B (LiteRT-Community-Datei) | Apache-2.0 | geprüft | HF litert-community/Qwen3.5-4B | – |
| Gemma 4 (E2B/E4B) | Apache-2.0 | geprüft (LiteRT-LM-Modellseite) | developers.google.com/edge/litert-lm | Gemma 4 ist erstmals Apache-2.0 (frühere Gemma-Versionen: eigene Gemma-Terms) |
| EmbeddingGemma | offen | offen | – | Lizenz der konkreten Version prüfen |
| sqlite-vec | MIT / Apache-2.0 (dual) | geprüft (LICENSE-MIT) | github.com/asg017/sqlite-vec | nur falls benötigt |
| SQLCipher for Android | BSD-artig (Community Edition) | offen | zetetic.net | Lizenztext im Release mitliefern |
| AndroidX / Room / Compose | Apache-2.0 | bekannt | – | – |
| Unity 6 (Personal) | proprietär | **nicht mehr verwendet** (verworfen 2026-12-08) | – | – |
| Google Filament (Option für späteren 3D-Avatar) | Apache-2.0 | geprüft | github.com/google/filament (LICENSE) | – |
| Avatar-Asset (CC4 / MetaHuman / eigen) | je nach Quelle | offen | – | Nutzung außerhalb der Herstellerengine, Weitergabe in APK |
| uLipSync (Referenz für Visem-Analyse) | offen (vermutlich MIT) | offen | – | – |
| Stable Diffusion 1.5 (Qualcomm AI Hub, quantisiert) | CreativeML OpenRAIL-M | geprüft (AI-Hub-Seite) | aihub.qualcomm.com/models/stable_diffusion_quantized | Nutzungsbeschränkungen der Lizenz und Qualcomm-Nutzungsbedingungen beachten; nur Stufe 2 |
| local-dream (Referenz für SD auf Android) | offen | offen | github.com/xororz/local-dream | – |
| Jetpack Security / Tink (Medienverschlüsselung) | Apache-2.0 | bekannt | – | – |
