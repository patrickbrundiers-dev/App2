# TEST_REPORT.md

Stand: 2026-12-10 · geprüft auf `main` @ `d43b153` · Details: [docs/audit/VERA_TEST_STATUS.md](docs/audit/VERA_TEST_STATUS.md)

> Frühere Fassung (2026-12-08) sagte „kein ausführbarer Code, keine Tests“. Das galt nur für Phase 1 und ist überholt.

## Ergebnisse

### Unit-Tests (JVM-Module, lokal ausgeführt am 2026-12-10)

`./gradlew test --continue` → **517 Tests, 0 Fehler, 0 übersprungen** in 12 Modulen (91 Testklassen).
Größte Blöcke: `:core:memory` 129, `:relationship:state` 104, `:relationship:consent` 86, `:character:profile` 70.

### CI (GitHub Actions, `build.yml`)

Unit-Tests, Manifest-Prüfung (keine `INTERNET`-Berechtigung), Lint und signierter APK-Bau laufen bei jedem Push. Letzter fertiger main-Build #320: alle Schritte grün, Release `build-320`. Warnung „Netzwerk-Bibliothek im DEX gefunden“ ist offen (siehe `docs/audit/VERA_TECH_DEBT.md`, A01).

### Nicht getestet

- `:app` (Oberfläche und `ChatViewModel`), `:ai:engine-litertlm`, `:ai:engine-llamacpp`: **keine Tests vorhanden**.
- Keine UI- oder instrumentierten Tests.

### Gerätetests

Nur aus Berichten übernommen, **nicht neu gemessen**:

| Nachweis | Stand |
|---|---|
| Modell-Benchmark Gemma 4 E4B | 2026-12-08, historisch (`docs/VERA_SMARTPHONE_KI_BENCHMARK.md`) |
| Datenbank-Test auf dem Gerät | 2026-12-09, Build 71: 20 von 21 bestanden (Neustart-Test fehlgeschlagen, danach Fix ADR-036); Wiederholung nicht dokumentiert |
| Flugmodus-Lauf | nicht gemessen |
| Akkuverbrauch ohne Ladegerät | nicht gemessen |
| Getrenntes Intimgedächtnis (BM-L) auf dem Gerät | nicht gemessen |

## Konsolidierte Abnahmeliste (Auftrag §10, §14.9, §15.14)

Mit dem Bild-Avatar (ADR-011) angepasste Punkte sind mit * markiert. Die Liste stammt aus Phase 1; ein Status je Punkt wird mit der Release-Abnahme (WP7) nachgetragen.

| ID | Test | Phase (alt) |
|---|---|---|
| GT-1 | App ohne Internet starten | 2 |
| GT-2 | Modell lokal laden | 2 |
| GT-3 | Deutsches Gespräch führen | 2 |
| GT-4 | Gespräch beenden, App schließen | 2 |
| GT-5/6 | App erneut öffnen | 4 |
| GT-7 | Frühere Unterhaltung korrekt erinnern | 4 |
| GT-8 | Erinnerung bearbeiten und löschen | 4 |
| GT-9 | Sprachgespräch führen | 5 |
| GT-10* | Ausdrucksbild wechselt passend zum validierten Zustand | 6 |
| GT-11 | KI, Audio und Avatarbild gleichzeitig | 8 |
| GT-12 | 30 Minuten Dauerbetrieb | 8 |
| GT-13 | Niedriger Speicher | 8 |
| GT-14 | Überhitzung | 8 |
| GT-15 | Backup und Wiederherstellung | 9 |
| GT-16 | Netzwerkzugriffe kontrollieren | 8 |
| REL-1…12 | Beziehungsmodul (siehe `RELATIONSHIP_ENGINE.md` §7) | 3/4/6/8 |
| PRD-1 | Charakterprofil anlegen, bearbeiten, exportieren, importieren | 3 |
| PRD-2 | Zwei Charaktere mit getrennten Gedächtnissen | 4 |
| PRD-3 | Persona ändern, sofort wirksam | 3 |
| PRD-4 | Mood ändern, ohne das Grundprofil zu überschreiben | 3 |
| PRD-5 | Voice Note offline erzeugen und wiedergeben | 5 |
| PRD-6 | Live-Sprachdialog unterbrechen und fortsetzen | 5 |
| PRD-7 | Gespräch verzweigen, Ursprung unverändert | 4 |
| PRD-8 | Branch-Erinnerungen isoliert | 4 |
| PRD-9* | Ausdrucks- oder Szenenbild in der Galerie speichern und löschen | 6 |
| PRD-10 | Mediengalerie offline durchsuchen | 6 |
| PRD-11 | Proaktive Impulse standardmäßig aus | 7 |
| PRD-12 | Ruhezeiten und Limits | 7 |
| PRD-13 | Profile und Gedächtnisse getrennt exportieren und wiederherstellen | 9 |
| PRD-14 | Löschung entfernt DB-, Cache- und Vektoreinträge | 4 |
| PRD-15 | Alles im Flugmodus | 8 |
| MEM-1…6 | Gedächtnis 2.0 (§15.8): früheres Detail, Korrektur, veraltet, Widerspruch, gelöschter Vektoreintrag, Branch-Trennung | 4 |
| APK-1 | §18.12: Gespräch nach App-Neustart korrekt fortsetzen (Verlauf, Szene, offene Fäden) | 3 |
| APK-2 | §18.12: zwei Charaktere parallel, kein Austausch von Erinnerungen | 3 |
| APK-3 | §18.9/ADR-023: Handlung, Gedanken und Rede konsistent formatiert; TTS liest nur Rede (Unit-Test `RoleplaySegmenterTest` ✓) | 2/5 |
| APK-4 | §18.11 C: Modell erfindet keine Handlungen des Nutzers (Dialogtest) | 4 |
| DLG-A…H | Dialogtests Charakterdenken (§16.8, Spezifikation in `tests/dialogue/`) | 3–5 |
