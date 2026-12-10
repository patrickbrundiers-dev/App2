# PERFORMANCE_REPORT.md – Hardware-Profil und Benchmark-Plan

Stand: 2026-12-08 · **Es liegen noch keine Messwerte vor.** Dieses Dokument enthält in Phase 1 nur den Plan. Messergebnisse werden ab Phase 2 mit Datum, Build, Gerätezustand und Rohdaten eingetragen.

> **Historisches Planungsdokument (Phase 1).** Der Code ist inzwischen deutlich weiter. Aktueller Ist-Stand: [docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md) · Messwerte: [docs/VERA_SMARTPHONE_KI_BENCHMARK.md](docs/VERA_SMARTPHONE_KI_BENCHMARK.md)

## 1. Hardware-Profil (vor erstem Benchmark zu erfassen)

| Feld | Quelle | Wert |
|---|---|---|
| Modell / Variante | `Build.MODEL`, `Build.DEVICE` | offen |
| SoC | `Build.SOC_MODEL` (erwartet SM8850 / Snapdragon 8 Elite Gen 5 laut OPPO-Datenblatt) | offen |
| RAM gesamt | `ActivityManager.MemoryInfo.totalMem` (12 oder 16 GB laut Datenblatt) | offen |
| Speicher frei | `StatFs` | offen |
| GPU / Treiber | `GLES20.glGetString(GL_RENDERER/GL_VERSION)`, Vulkan-Info (erwartet Adreno 840) | offen |
| OpenCL vorhanden | Laden von `libOpenCL.so` über `uses-native-library` | offen |
| OS | ColorOS-Version, Android-API, Sicherheitspatch | offen |
| Thermik-API | `PowerManager.getThermalHeadroom()` verfügbar? | offen |
| Akku | `BatteryManager` (Ladezähler µAh verfügbar?) | offen |

Werkzeug: Benchmark-Modul `:bench` schreibt `hardware_profile.json`.

## 2. Messbedingungen (reproduzierbar)

- Flugmodus, Bildschirmhelligkeit fest (z. B. 50 %), Akku 60–90 %, nicht am Ladegerät (außer Ladetests), Raumtemperatur notiert, Hülle notiert.
- Vor jedem Lauf Abkühlen bis Thermal-Status `NONE` und Headroom-Wert notiert.
- Leistungsmodus von ColorOS notiert (Standard / Hochleistung).
- Jede Messung 3×, Median + Min/Max; Rohdaten als CSV/JSON ins Repo (`bench/results/<datum>/`).
- Build: Release-Build (R8), gleiche Modell-Datei (SHA-256 notiert).

## 3. Benchmarks

| ID | Was | Kennzahlen | Werkzeug |
|---|---|---|---|
| B0 | Speicher-Spielraum | max. allokierbarer nativer Speicher bevor LMK/`onTrimMemory`, Basis-PSS der leeren App | eigener Test, `dumpsys meminfo` |
| B1 | Modell laden (kalt/warm) | Zeit bis bereit, Peak-RSS | `:bench`, Perfetto |
| B2 | LLM-Durchsatz je Runtime × Modell × Backend (CPU/GPU/[NPU]) | Prefill tok/s bei 256/1024/2048 Token, Decode tok/s, TTFT, Peak-RSS | `:bench` |
| B3 | LLM-Dauerlast 30 min | tok/s über Zeit, Thermal-Status/Headroom, Akku-Δ, Abstürze, Wiederholungsschleifen | `:bench` |
| B4 | UI mit Avatar-Bild | Frame-Time Compose (Jank), RAM | Macrobenchmark / Perfetto |
| B5 | Kombination LLM + Avatar + Audio | alle obigen gleichzeitig, 30 min | `:bench` + Perfetto |
| B6 | STT | Real-Time-Factor, Latenz Sprechende→Text, deutsche WER auf Testset, RAM | `:bench` |
| B7 | TTS | Zeit bis erstes Audio, RTF, RAM | `:bench` |
| B8 | Gedächtnis | Abfragelatenz FTS/Vektor/kombiniert bei 1k/10k/50k Einträgen | Instrumented Benchmark (Jetpack Microbenchmark) |
| B9 | Ende-zu-Ende Sprachzug | Sprechende → erste hörbare Antwort | Zeitstempel-Log |
| B11 | Bildgenerierung (nur Stufe 2) | Zeit/Bild, Peak-RAM, Temperatur, mit entladenem LLM | `:bench` |
| B10 | Akku | mAh/10 min je Szenario (Leerlauf, Text-Chat, Sprachgespräch mit Avatar) | `BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER`, `dumpsys batterystats` |

## 4. Erste Zielwerte (aus Auftrag; Validierung ausstehend)

- UI flüssig (keine Jank-Frames beim Streamen; Avatar ist vorerst ein Bild)
- UI nie blockiert (keine Frames > 100 ms im Compose-Thread durch App-Logik)
- Decode ≥ 10 tok/s im Kombi-Betrieb (eigener Vorschlag, entspricht gut lesbarem Streaming)
- Sprachzug Ende-zu-Ende < 2,5 s bis erste Silbe (eigener Vorschlag)
- Gedächtnisabfrage < 50 ms bei 10k Einträgen (eigener Vorschlag)

## 5. Ergebnisse

_Noch keine._

## 6. In-App-Ressourcenanzeige (§15.12)

Das Modul `:resources` erfasst dieselben Größen wie der Benchmark im Normalbetrieb leichtgewichtig: Modellgrößen, Speicherbelegung (Modelle, Medien, Gedächtnis), Peak-RAM der letzten Antwort, Antwortzeit, tok/s, Thermal-Status und Akku-Delta je Sitzung. Die Werte landen in `resource_samples` und werden auf dem Bildschirm „Modelle & Ressourcen" angezeigt, zusammen mit einer Liste, welche Funktionen auf dem Gerät laufen und welche Modelle oder Assets noch fehlen.
