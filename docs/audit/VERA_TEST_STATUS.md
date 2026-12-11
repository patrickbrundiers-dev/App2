# VERA – Teststatus

Stand: 2026-12-10 · `main` @ `d43b153` (Merge PR #39)

## 1. Lokal ausgeführt (Cloud-Umgebung, JDK 21, ohne Android-SDK)

Befehl: `./gradlew test --continue` · Ergebnis: **BUILD SUCCESSFUL**, ausgewertet aus `build/test-results/test/*.xml`.

| Modul | Tests | Testklassen | Fehler | Übersprungen |
|---|---:|---:|---:|---:|
| `:core:memory` | 129 | 20 | 0 | 0 |
| `:relationship:state` | 104 | 18 | 0 | 0 |
| `:relationship:consent` | 86 | 11 | 0 | 0 |
| `:character:profile` | 70 | 19 | 0 | 0 |
| `:ai:response-parser` | 38 | 5 | 0 | 0 |
| `:bench` | 30 | 5 | 0 | 0 |
| `:ai:prompt` | 22 | 6 | 0 | 0 |
| `:ai:voice` | 12 | 2 | 0 | 0 |
| `:ai:engine-api` | 9 | 2 | 0 | 0 |
| `:core:model` | 7 | 1 | 0 | 0 |
| `:core:storage` | 7 | 1 | 0 | 0 |
| `:ai:engine-fake` | 3 | 1 | 0 | 0 |
| **Summe** | **517** | **91** | **0** | **0** |

Gegenprobe: Im Repository stehen genau 517 `@Test`-Annotationen. Es fehlt also kein Test im Lauf.
Vorlauf auf `82fc050` (vor PR #39): 500 Tests, 0 Fehler.

## 2. Nicht ausführbar in dieser Umgebung

| Was | Grund | Wo es stattdessen läuft |
|---|---|---|
| `:app`, `:ai:engine-litertlm`, `:ai:engine-llamacpp` kompilieren | kein Android-SDK, `dl.google.com` gesperrt | GitHub Actions (`build.yml`) |
| Android-Lint, Manifest-Prüfung, APK-Bau | dito | GitHub Actions |
| Instrumentierte Tests / UI-Tests | **existieren nicht** | – |

## 3. GitHub Actions

- Workflow `.github/workflows/build.yml`: Unit-Tests → Manifest-Prüfung → Lint → APK → Netzwerk-Hinweis-Scan → Artefakte → Release auf `main`.
- Letzte 100 Läufe: 1 Fehlschlag (build-220, NDK-Download korrupt, Re-run grün). Auf `main` sonst nur „success“ oder „cancelled“ (cancel-in-progress bei schnellen Merges).
- Letzter fertiger main-Build: **#320** (`82fc050`), alle Schritte grün, Release `build-320`. Build **#323** für `d43b153` lief beim Audit noch.
- Warnungen in #320: „Netzwerk-Bibliothek im DEX gefunden“ (Befund A01), Node-20-Abkündigung für `actions/checkout@v4` / `setup-java@v4` (T13).

## 4. Abdeckung: was Tests belegen und was nicht

| Bereich | Durch Unit-Tests belegt | Nicht belegt |
|---|---|---|
| Zustimmung, Stopp, Pause, Altersprüfung, Rollen | Regeln in `:relationship:consent` (86 Tests) | dass `ChatViewModel.send()` sie in der richtigen Reihenfolge aufruft |
| Gedächtnis | Schema, Migrationen v1→v12, CHECK-Regeln, FTS, Trennung intim/normal, Löschen (mit echtem SQLite 3.54/FTS5) | SQLCipher-Pfad im App-Code, Abruf im echten Gesprächsfluss |
| Beziehung, Szenarien | Domain-Regeln, Übergänge | Persistenz über App-Neustart im Zusammenspiel |
| Prompt | `PromptBuilder`, Budget | die sieben Nebenpfade zum Modell (Tagebuch, Proaktiv, Treffen …) |
| Import/Export | `ProfileCodec`: Alter < 18 wird abgelehnt; 18+-Einstellungen werden gar nicht exportiert/importiert | – |
| UI | nichts | alles |
| Laufzeiten (LiteRT, llama.cpp) | nichts | alles |

## 5. Gerätetests (nur aus Berichten, nicht neu gemessen)

| Nachweis | Letzter Stand laut Bericht | Status heute |
|---|---|---|
| Modell-Benchmark Gemma 4 E4B | 2026-12-08, `docs/VERA_SMARTPHONE_KI_BENCHMARK.md` | historisch; mit aktuellem Prompt **nicht erneut gemessen** |
| Datenbank-Test (SQLCipher/FTS5) | 2026-12-09, Build 71: 20/21, `restart_persist` fehlgeschlagen, danach Fix ADR-036 | Wiederholung **nicht dokumentiert** |
| Flugmodus-Lauf (H) | nie durchgeführt | **nicht gemessen** |
| Akkuverbrauch ohne Ladegerät | nie durchgeführt | **nicht gemessen** |
| Getrenntes Intimgedächtnis auf Gerät (BM-L) | Bench-Fall vorhanden | Gerätelauf **nicht dokumentiert** |
| Szenario 1.0 Gerätetest | Liste `docs/reports/VERA_SCENARIO_SYSTEM_1_GERAETETEST.md` | Ergebnisse **nicht eingecheckt** |
| Dialog-Testsuite A–H (`tests/dialogue/`) | nur YAML-Spezifikation; teilweise als Konsistenz-Läufe in `:bench` | automatisiert **nicht vollständig** |
