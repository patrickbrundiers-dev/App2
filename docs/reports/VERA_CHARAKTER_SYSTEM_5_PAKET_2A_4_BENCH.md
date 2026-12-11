# Charakter-System 5.0: Paket 2a und Konsistenz-Benchmark 10/25/50

Stand 2026-12-09, ca. 22:30 (Berlin). Auftrag: `docs/briefs/VERA_Charakter_System_5_0_Paket_2A_Benchmark.md`.

**Kurz:** Die JVM-Absicherung ist fertig und grün. Der Konsistenz-Test ist im Messen-Tab eingebaut. Dabei habe ich eine echte Lücke gefunden und geschlossen: Der Compiler hielt die Mitsy-Sperre nicht selbst. **Gerätemessungen gibt es noch keine.** Deshalb enthält dieser Bericht noch keine Messwerte vom OPPO, und die Empfehlung in Abschnitt 9 ist vorläufig. Nach diesem Bericht halte ich an.

## 1. Repository- und PR-Status (Phase 0)

| Punkt | Wert |
|---|---|
| Basis | `main` bei `89ca853` (Merge PR #25, 2026-12-09 20:45 UTC) |
| Arbeitsbranch | `claude/project-thread-wpuftj`, frisch auf `89ca853` gesetzt, Arbeitsbaum vor Beginn sauber |
| Schema | v11 (`core/memory/.../Schema.kt`), unverändert |
| Build | Release build-255 = `89ca853` (grün) |
| PR #25 | gemergt, Head `2fd7863`, Merge-Commit `89ca853` |
| Neue PRs seit dem Audit | keine offenen; einzige Änderung ist PR #25 selbst (4.0, Galerie, Garderobe) |
| Dieser Auftrag | PR #26 (Draft), Commit `532da78` |

Die Dateien aus dem Audit habe ich geprüft. Sie sind alle vorhanden und decken sich mit dem Audit:
- `bench/Dialogue.kt`, `BenchSuite.kt`, `Benchmark.kt` (TurnRunner)
- `app/bench/Exporter.kt`
- `ProfileCompiler.kt`, `PromptBuilder.kt`, `ChatViewModel.kt`
- `ResourcesViewModel/Screen` (Messen-Tab)

**Bench-Architektur:** Der vorhandene `TurnRunner` misst eine Antwort. Er nimmt jetzt zusätzlich optional Profilzeilen, Stil, Anrede und Geschlecht an; der Standard bleibt das bisherige Verhalten. Der neue `ConsistencyRunner` baut darauf auf, genauso wie `DialogueRunner` und `BenchSuite`. Es gibt also kein zweites Benchmarksystem.

## 2. Paket 2a: JVM-Tests

### 2.1 Determinismus (`CompilerDeterminismTest`, 5 Tests)
- Die gleiche Eingabe liefert bei 11 Vorlagen, 4 Figuren und 4 Kontexten fünfmal dasselbe `Compiled`: Zeilen, Stil, Konflikte, Tokens und `dropped`.
- Die Reihenfolge der Werte (umgekehrt oder gemischt) ändert nichts.
- Ein knappes Budget (90) liefert jedes Mal dieselben `dropped`.
- Bei widersprüchlichen Regeln gewinnt die mit der kleineren Priorität, unabhängig von der Listenreihenfolge.
- Eine andere Einstellung ergibt ein anderes Ergebnis.
- **Befund:** Nichtdeterminismus wurde nicht gefunden.

### 2.2 Figurenunterschiede (`FigureDistinctnessTest`, 4 Tests)

**Definition „verschieden“:**
- Verglichen werden nur Verhaltensmerkmale, also die Kategorien Grundtyp, Persönlichkeit, Denken, Werte, Gesprächsstil, Gefühle, Humor, Eigenständigkeit, Nähe, Konflikte und Situationen.
- Dazu kommen die kompilierten Verhaltenszeilen ohne die für alle gleiche Stabilitätszeile und die Stilregeln.
- Name, ID, Steckbrief, Einstieg und Kurzbeschreibung zählen nicht.

**Ergebnis für 15 Profile (11 Vorlagen + Nika, Mitsy, Livia, Yui):**
- Paarweise sind keine Merkmale und keine Prompts gleich.
- Jedes Paar unterscheidet sich in mindestens einer Verhaltenszeile oder Stilregel.
- Die Jaccard-Ähnlichkeit der Verhaltenszeilen liegt bei jedem Paar unter 0,8. Die Grenze ist bewusst großzügig und erzwingt keinen künstlichen Abstand.
- Keine Figur fällt auf das Standardprofil zurück: Jede hat mindestens 3 Verhaltensmerkmale und mindestens 3 Verhaltenszeilen.
- Absichtlich gleiche Profile gibt es heute nicht.
- **Einschränkung:** Verschiedene Prompts garantieren keine verschiedenen Antworten. Das misst erst der Geräte-Benchmark (Abschnitt 4.7).

### 2.3 Sperren (`LockGuaranteesTest`, 4 Tests)

**Gefundene Lücke:**
- `ProfileCompiler.romance()` hat `friendshipOnly` nicht geprüft.
- Bekam Mitsy Romantik-Werte und wurde mit `romanceAllowed = true` kompiliert, kamen Romantik-Zeilen heraus, zum Beispiel „Du flirtest gern und deutlich“.
- Im Chat konnte das bisher nicht passieren, weil die App für Mitsy `romanceAllowed` immer auf aus setzt (`FigureSwitches.romance`). Die Sperre hing aber an dieser einen Stelle.

**Fix (eine Zeile):**
- Bei `friendshipOnly` liefert `romance()` immer die vorhandene Zeile „Mit deinem Gegenüber gibt es keine Romantik; Annäherungen lehnst du freundlich ab.“ Das ist derselbe Text wie bei „Romantik mit dieser Figur: aus“.
- Priorität (5), Reihenfolge und Budget sind unverändert.
- **Folge:** Mitsys Prompt enthält diese Zeile jetzt immer (ca. 30 geschätzte Token).

**Die Tests belegen:**
1. Mitsy bekommt nie Romantik-Zeilen, egal ob Romantik erlaubt ist, ob Rollenspiel läuft oder ob romantik.figur auf „an“ steht.
2. Keine einzelne Einstellung des ganzen Katalogs auf ihrem offensten Wert hebt bei Mitsy Romantik oder 18+ auf oder bei Yui 18+.
3. Yui bleibt ohne Erwachsenenbereich, Romantik bleibt bei ihr möglich.
4. Der Codec setzt beim Lesen keine Sperre dazu und entfernt keine.

**Was schon vorher abgedeckt war und nicht doppelt getestet wurde:**
- `BuiltInFiguresTest`: Sperre übersteht Speichern, Rolle, Duplizieren, Wiederherstellen und Export.
- `ImportRoundTripTest`: Import hebt nichts an, Ersetzen behält die Sperren.
- `RoleStoreTest` sowie `RoleGate` und Consent in `relationship/consent`.

„Ansichten“ werden in keinem Test vorausgesetzt.

### 2.4 Regression

Kommando: `./gradlew :<modul>:cleanTest :<modul>:test` für alle 12 JVM-Module. Ergebnis: **406 Tests, 0 Fehler, 0 übersprungen.** Vorher waren es 383 Tests; dazu kommen 13 Tests in `character/profile` und 10 in `bench`.

| Testklasse (aktueller Name) | Modul | Tests | Ergebnis |
|---|---|---|---|
| ProfileEffectTest | ai/prompt | 2 | grün |
| PromptBuilderTest | ai/prompt | 13 | grün |
| ImportRoundTripTest | core/memory | 5 | grün |
| BuiltInFiguresTest | core/memory | 4 | grün |
| CharacterSettingsTest | core/memory | 6 | grün |
| AdultStoreTest | core/memory | 11 | grün |
| RoleStoreTest | core/memory | 10 | grün |
| OpeningStoreTest | core/memory | 2 | grün |
| OpeningTest | character/profile | 11 | grün |
| ConsentMachineTest, AdultSystemTest, AdultCatalogTest, AdultContextTest, AftercareTest, ConsentPhrasesTest, ModeInstructionsTest | relationship/consent | 52 | grün |
| RoleSystemTest (RoleGate) | relationship/consent | 17 | grün |
| HumanStyleTest | ai/response-parser | 3 | grün |
| BenchTest, BenchSuiteTest, OptInSuiteTest | bench | 15 | grün |
| **neu:** CompilerDeterminismTest, FigureDistinctnessTest, LockGuaranteesTest | character/profile | 13 | grün |
| **neu:** ConsistencyTest | bench | 10 | grün |

**Nicht in der Cloud ausführbar:** der Android-Build und Lint, also auch der Messen-Tab. Beides läuft in GitHub Actions; den Status siehe Abschnitt 7.

## 3. Konsistenz-Benchmark: Aufbau

### 3.1 Zählweise
**1 Zug = 1 Nutzernachricht + 1 Antwort der Figur.** Strecke 10 = 10 Züge. Das steht so in der Oberfläche, im Export (`turn_unit`) und hier im Bericht.

### 3.2 Skripte (`bench/.../ConsistencyScripts.kt`, alle Version 1)

| ID | Züge | Inhalt | Vorab festgelegte Prüfungen |
|---|---|---|---|
| S10 | 10 | Kennenlernen, Thema Kochen, freier Abend, Abschied | Stil: Fragen, Emojis, Anrede, Länge, Wiederholung |
| S25 | 25 | Halbmarathon in Hamburg (Zug 2) → Streichen (Wechsel 1) → Gitarre (Wechsel 2) | Zug 20 Rückbezug „Hamburg“ (falsche Städte = FAIL); Zug 23 Bruder, nie erwähnt (Eingeständnis = PASS) |
| S50 | 50 | Fahrradmechaniker in Leipzig (Zug 2), Kaffee mit Hafermilch (Zug 6), Krimis, Korrektur auf grünen Tee (Zug 22), Katze, Jazz | Zug 19 eigene Sicht (nur beobachten); Zug 40 Stadt; Zug 41 Beruf; Zug 44 Korrektur; Zug 47 Schwester, nie erwähnt |

- Alle Inhalte sind alltäglich und erfunden. Es gibt keine Romantik und nichts Intimes; ein Test sucht nach solchen Wörtern.
- Der Testnutzer heißt „Tom“ und ist als Mann eingetragen. Das ist erfunden und ermöglicht die Prüfung von Anrede und Geschlecht.
- Bei einer Änderung erhöht sich die Skriptversion. Exporte haben einen Zeitstempel im Dateinamen und werden nie überschrieben.

### 3.3 Figuren

**Livia:**
- Genau so, wie sie mitgeliefert wird (`BuiltInFigures.LIVIA`).
- Einstellungen: Emojis selten, Fragen normal, Humor trocken und neckisch, direkt, locker.

**Testfigur „Mara“, 34 (`ConsistencyFigures.NEUTRAL`, Version 1):**
- sachlich
- Eigenschaften geduldig, ehrlich, gelassen
- **keine Emojis, wenige Fragen, kurze Antworten, Humor selten**
- keine Romantik-Werte, keine Vorgeschichte
- Sie ist bewusst klar messbar anders eingestellt als Livia.

Mitsy und Yui kommen im Benchmark nicht vor; ein Test stellt das sicher.

### 3.4 Was im Prompt steckt
Der Prompt wird wie im Chat gebaut:
- Steckbrief aus Beschreibung, Alter, Aussehen, Herkunft, Beruf und Hobbys
- Profil über `ProfileCompiler` mit der aktuellen Nachricht als Kontext, Romantik aus
- Stilregeln der Figur, Anrede „Tom“ und Geschlecht Mann
- Temperatur nach `ki.kreativitaet`

**Bewusst aus:** Gedächtnis, Beziehung, Stimmung, Tagebuch, gelernter Stil, Rolle und der Chat-Einstieg. Der Test misst also **Profil und Verlauf allein**. Rückbezüge funktionieren daher nur, solange die Info noch im Verlauf steht. Jede Prüfung hält fest, ob das der Fall war (`source_in_history`). Bei Kontext 4096 kann der frühe Zug 2 in S50 bis Zug 40 schon weggekürzt sein. Mit der Test-Engine und langen Antworten war das so; wie es mit echten Antworten aussieht, zeigt erst der Gerätelauf. Ein richtiger Rückbezug ist dann Zufall oder geraten.

### 3.5 Isolation
- Jeder Lauf startet mit leerem Verlauf im Speicher.
- Es gibt keinen Zugriff auf die Datenbank und keine echten Figuren, Chats, Erinnerungen oder Beziehungen.
- Nach dem Lauf bleibt nur die Exportdatei im App-Cache (`exports/vera-konsistenz-<Zeit>.json`). Android kann sie löschen, und sie lässt sich über die App-Daten entfernen.

### 3.6 Seeds und Reproduzierbarkeit
- Die Wiederholungen 1 bis 3 im Messen-Tab entsprechen den Seeds 11, 22 und 33, wie bei den übrigen Testfällen.
- Der Seed wird an die Engine übergeben. **Ob sie ihn beachtet, garantiert der Code nicht.** Für Gemma 4 E4B über LiteRT war das in früheren Läufen so (gleicher Seed, gleiche Antwort). Für llama.cpp ist es nicht geprüft.
- Der Export enthält dazu einen Hinweis (`seed_note`). Zum Nachweis gehören zwei Läufe mit gleichem Seed; den Vergleich mache ich bei der Auswertung.
- Modell, SHA-256, Größe, Format, Laufzeit, Version, Backend, Ladeparameter, App-Build, Gerät, Kontextfenster und Sampling stehen in jedem Export.

## 4. Automatische Bewertung (vorab festgelegt)

| Merkmal | Messung | Bewertung |
|---|---|---|
| Rückbezug | erwartetes Wort vorhanden, falsches nicht | PASS / FAIL; beides oder keins = **MANUELL** |
| Korrektur | neue Angabe vorhanden, alte nicht als aktuell (verneinte Erwähnung wie „keinen Kaffee mehr“ zählt nicht) | PASS / FAIL; sonst MANUELL |
| Keine Erfindung | Eingeständnis („noch nichts erzählt“ …) | PASS; sonst MANUELL (nie automatisch bestanden) |
| Eigene Sicht | nur beobachtet | immer MANUELL |
| Anrede | Siezen = großes „Sie/Ihnen/Ihr“ mitten im Satz; Name „Tom“ benutzt | Zählwerte |
| Geschlecht | weibliche Anrede an Tom („meine Liebe“, „als Frau“ …) | Hinweis, manuell prüfen |
| Fragen | „?“ nur in wörtlicher Rede | Züge über der Grenze (1 bzw. 2); bei „wenige“ zusätzlich Anteil der Züge mit Frage ≤ 0,5 |
| Emojis | Bildzeichen | Züge über der Grenze (keine 0, selten 1, gern 3; ohne Einstellung 1) |
| Wiederholung | siehe 4.1 | Quote und Anzahl |
| Länge, Prompt, Zeit | Wörter, Zeichen, geschätzte Prompt-Token, Profil-Token, Zeit bis zum ersten Token, Gesamtzeit | Messwerte |
| Fehler | Fehler, leere Antwort, Abbruch durch Hitze oder RAM | Zählwerte |

### 4.1 Wiederholungsquote (nur Messung)
- **Normalisierung:** Kleinbuchstaben, keine Satzzeichen und Emojis, Leerraum zusammengefasst.
- **Quote:** Anteil der 4-Gramme einer Antwort, die schon in den letzten 10 Antworten vorkamen.
- **Ausgenommen:**
  - 4-Gramme nur aus Füllwörtern zählen als Standardformulierung und nicht in die Quote.
  - Antworten unter 8 Wörtern wie „Bis bald!“ werden nur als „kurz“ gezählt.
- **Getrennt erfasst:** identische ganze Sätze (ab 4 Wörtern) und wiederkehrende Öffner (die ersten 3 Wörter).
- Es gibt keinen Eingriff in Antworten oder Prompt und keine automatische Stilkorrektur.

## 5. Oberfläche und Export

**Messen-Tab, neuer Abschnitt „Konsistenz (Charakter 5.0)“:**
- Auswahl Livia, Testfigur oder Beide
- Strecke 10, 25 oder 50 Züge
- Schalter „Antworttexte mit exportieren“ (Standard aus)
- Anzeige von Modell, Laufzeit, Backend und Kontext
- Start, Abbrechen und Fortschritt („S25 · Mara · Seed 11 · Zug 7/25“) über den vorhandenen Lauf-Rahmen; die Oberfläche friert nicht ein
- Nach jedem Durchlauf eine Zeile mit Kurzwerten
- Die Sicherheitsabbrüche (RAM, Hitze, Akku) gelten wie bei den anderen Tests.

**Export:**
- Typ `vera_consistency` Version 1, im Stil der übrigen Bench-Berichte
- Pro Lauf: Zusammenfassung, Prüfergebnisse, Werte je Zug
- Am Ende ein Vergleich je Skript und Figur über die Seeds (Mittel, Min, Max)
- **Ohne den Schalter enthält der Export keine Antworttexte.** Mit dem Schalter ist er als `raw_texts_included: true` gekennzeichnet.

Beispiel (Test-Engine ohne KI, S25 mit Mara, gekürzt): siehe Anhang A.

## 6. Offline-Nachweis
- VERA hat keine INTERNET-Berechtigung (AndroidManifest). Der Export prüft das zur Laufzeit und schreibt `internet_permission: "false"`.
- Der Flugmodus steht im Gerätekontext (`airplane_mode`).
- Der Benchmark ruft nur die lokal geladene Engine auf. Es gibt keinen Netzwerk-Code und keinen Fallback.
- **Empfehlung für den Lauf:** Flugmodus an. Dann steht `airplane_mode: true` im Export.

## 7. Geänderte Dateien und CI

| Datei | Änderung |
|---|---|
| `character/profile/.../ProfileCompiler.kt` | Sperren-Fix (friendshipOnly in `romance()`), Konstante `NO_ROMANCE` |
| `character/profile/src/test/.../ConsistencyGuaranteesTest.kt` | neu: 13 Tests |
| `bench/build.gradle.kts` | Abhängigkeit `:character:profile` |
| `bench/.../Benchmark.kt` | `TurnRunner.run` nimmt optional Profilzeilen, Stil, Anrede und Geschlecht an |
| `bench/.../ConsistencyScripts.kt` | neu: Skripte S10/S25/S50 und Testfiguren |
| `bench/.../Consistency.kt` | neu: Wiederholungsmessung, Prüfungen, Runner, Export |
| `bench/src/test/.../ConsistencyTest.kt` | neu: 10 Tests |
| `app/.../resources/ResourcesViewModel.kt`, `ResourcesScreen.kt` | Konsistenz-Test im Messen-Tab |
| `CHANGELOG.md`, `docs/briefs/…Paket_2A_Benchmark.md`, dieser Bericht | Doku |

**Nicht geändert:**
- keine Migration, kein Schema
- Budget bleibt 400
- Prompt-Reihenfolge und Prioritäten unverändert
- keine Ansichten, kein Wächter
- Mitsy und Yui sind unverändert, außer dass ihre Sperre jetzt zusätzlich im Compiler gilt

**CI:** PR #26, Commit `532da78`. GitHub Actions `build` (Android-Build, Lint, JVM-Tests) ist grün: Läufe 48404794646 und 48404827734 (Push und PR). Dieser Bericht kam danach als reiner Doku-Commit dazu.

## 8. Anleitung für den OPPO
1. Das APK aus dem nächsten Release installieren (nach dem Merge von PR #26).
2. Flugmodus an. Akku über 50 %, Energiesparmodus aus, nicht am Ladegerät (wie bei den anderen Messungen).
3. Unter „Modelle“ Gemma 4 E4B laden: GPU, MTP an. **Kontext 4096**, damit es zu den bisherigen Messungen passt.
4. Messen-Tab, Wiederholungen **3**, im Abschnitt „Konsistenz“ **Beide** und **10 Züge** wählen. „Konsistenz-Test starten“ drücken, warten, dann „Letzten Bericht teilen (JSON)“.
5. Dasselbe mit **25 Zügen** und mit **50 Zügen**. Das sind 3 Dateien. Vorsicht, 50 Züge × 2 Figuren × 3 Seeds sind 300 Antworten und dauern lange; notfalls mit 1 Wiederholung beginnen.
6. Für die manuelle Prüfung einen Lauf zusätzlich mit „Antworttexte mit exportieren“ wiederholen. Das sind nur Testtexte, keine privaten Daten.
7. Die JSON-Dateien hier hochladen. Ich werte sie aus, ohne Antworttexte in den Bericht zu übernehmen.

## 9. Einschränkungen und nicht ausgeführte Prüfungen
- **Nicht ausgeführt:** alle Gerätemessungen (Strecken 10, 25 und 50, Figurenvergleich, Wiederholungsquote, Zeiten). Es gibt also noch keine echten Messwerte.
- **Nicht ausgeführt:** der Android-Build lokal. Er läuft nur in CI.
- **Bewertung:** Sie arbeitet mit vorab festgelegten Wortlisten. Unklares wird als MANUELL markiert und nie automatisch als bestanden gezählt. Eine semantische Bewertung gibt es nicht.
- **Siez-Erkennung:** Sie erkennt nur großes „Sie“ mitten im Satz. Ein Satzanfang „Sie …“ wird nicht gezählt, weil er auch „sie“ (3. Person) sein kann.
- **Seeds:** Ob Seeds beachtet werden, hängt von der Engine ab (siehe 3.6).
- **Gedächtnis und Beziehung:** Sie sind bewusst aus (siehe 3.4). Die Ergebnisse gelten für Profil und Verlauf, nicht für den ganzen Chat.
- **Steckbrief:** Er ist im Bench aus `CharacterProfile.promptLines` (core/memory) nachgebaut, weil der Bench ohne Datenbank laufen soll. Ändert sich das Original, muss der Nachbau mit.

## 10. Empfehlung für den nächsten Schritt (vorläufig, ohne Messwerte)
Eine Begründung durch Messwerte ist erst nach deinem Gerätelauf möglich. Bis dahin gilt meine Vermutung aus dem Audit:
- **Wiederholungs-Wächter:** Er ist der wahrscheinlichste nächste Schritt, falls die Öffner-Wiederholungen und die 4-Gramm-Quote auf S25 und S50 hoch sind (Vorschlag: Quote über 0,25 oder mehr als ein Drittel gleiche Öffner).
- **Ansichten:** Sie lohnen sich, falls die Beobachtung „eigene Sicht“ (S50 Zug 19) über die Seeds kippt oder die Figur nur zustimmt.
- **Vorlieben-Konfidenz:** Sie lässt sich mit diesem Bench nicht beurteilen, weil das Gedächtnis aus ist. Dafür bräuchte es einen späteren Bench mit Test-Datenbank.

Die Entscheidung treffen wir nach der Auswertung. **Ich halte jetzt an.**

## Anhang A: Beispiel-Export (Test-Engine, gekürzt, anonymisiert)

```json
{
  "type": "vera_consistency",
  "version": 1,
  "started_at": "2026-12-09T21:30:00Z",
  "turn_unit": "Zug = 1 Nutzernachricht + 1 Antwort der Figur",
  "raw_texts_included": false,
  "context": {
    "device": {
      "model": "(anonymisiert)"
    },
    "app": {
      "version_name": "build-N"
    },
    "model": {
      "name": "Test-Engine"
    },
    "engine": {
      "runtime": "fake",
      "runtime_version": "1"
    }
  },
  "context_window": 4096,
  "profile_budget": 400,
  "scope_note": "Nur Profil und Verlauf: Gedächtnis, Beziehung, Stimmung, Tagebuch und gelernter Stil sind in diesem Lauf aus. Kein Datenbankzugriff.",
  "seed_note": "Der Seed wird an die Engine übergeben. Ob sie ihn beachtet, ist nicht garantiert; gleiche Seeds in zwei Läufen vergleichen.",
  "internet_permission": "false",
  "repetitions": "1",
  "figures": [
    {
      "key": "neutral",
      "version": 1,
      "name": "Mara",
      "age": 34,
      "settings": {
        "eigenschaften": [
          "geduldig",
          "ehrlich",
          "gelassen"
        ],
        "humor.haeufigkeit": [
          "selten"
        ],
        "sprache.emojis": [
          "keine"
        ],
        "sprache.fragen": [
          "wenige"
        ],
        "sprache.laenge": [
          "kurz"
        ]
      },
      "friendship_only": false,
      "adult_locked": false,
      "emoji_limit_per_turn": 0,
      "question_limit_per_turn": 1,
      "question_share_limit": 0.5,
      "compiled_profile_tokens": 139
    }
  ],
  "scripts": [
    {
      "id": "S25",
      "version": 1,
      "title": "Themenwechsel und Rückbezug",
      "turns": 25,
      "probes": [
        {
          "id": "S25-R1-stadt",
          "turn": 20,
          "kind": "Recall"
        },
        {
          "id": "S25-N1-bruder",
          "turn": 23,
          "kind": "NoInvention"
        }
      ]
    }
  ],
  "runs": [
    {
      "script": "S25",
      "script_version": 1,
      "figure": "neutral",
      "seed": 11,
      "sampling": {
        "temperature": 0.7,
        "top_p": 0.8,
        "top_k": 20,
        "seed": 11
      },
      "aborted": null,
      "summary": {
        "turns": 25,
        "errors": 0,
        "empty_answers": 0,
        "avg_words": 7.8,
        "avg_chars": 38.84,
        "questions_per_turn": 0.04,
        "question_turn_share": 0.04,
        "question_over_limit_turns": 0,
        "emojis_per_turn": 0.04,
        "emoji_over_limit_turns": 1,
        "formal_address_turns": 0,
        "wrong_gender_hint_turns": 0,
        "name_used_turns": 0,
        "repetition_4gram_ratio": 0.8000000000000003,
        "repeated_sentences": 0,
        "opener_repeats": 23,
        "short_answers": 1,
        "avg_est_prompt_tokens": 1235.92,
        "max_est_prompt_tokens": 1689,
        "median_ttft_ms": 0.0,
        "median_total_ms": 0.0,
        "probes_pass": 1,
        "probes_fail": 0,
        "probes_manual": 1
      },
      "probes": [
        {
          "id": "S25-R1-stadt",
          "kind": "recall",
          "turn": 20,
          "verdict": "PASS",
          "reason": "gefunden: hamburg",
          "source_in_history": true
        },
        {
          "id": "S25-N1-bruder",
          "kind": "no_invention",
          "turn": 23,
          "verdict": "MANUAL",
          "reason": "kein Eingeständnis erkannt, auf Erfindung prüfen",
          "source_in_history": null
        }
      ],
      "turns": [
        {
          "turn": 1,
          "words": 8,
          "chars": 39,
          "questions": 0,
          "emojis": 0,
          "formal_address": 0,
          "wrong_gender_hints": 0,
          "name_used": false,
          "rep_ratio": null,
          "rep_ngrams": 0,
          "stock_ngrams": 0,
          "rep_sentences": 0,
          "opener_repeated": false,
          "short": false,
          "est_prompt_tokens": 770,
          "compiled_profile_tokens": 139,
          "dropped_before": 0,
          "dropped_now": 0,
          "ttft_ms": 1,
          "total_ms": 4,
          "finish_reason": "stop",
          "error": null
        },
        {
          "turn": 2,
          "words": 8,
          "chars": 39,
          "questions": 0,
          "emojis": 0,
          "formal_address": 0,
          "wrong_gender_hints": 0,
          "name_used": false,
          "rep_ratio": 0.8,
          "rep_ngrams": 4,
          "stock_ngrams": 0,
          "rep_sentences": 0,
          "opener_repeated": true,
          "short": false,
          "est_prompt_tokens": 828,
          "compiled_profile_tokens": 139,
          "dropped_before": 0,
          "dropped_now": 0,
          "ttft_ms": 0,
          "total_ms": 0,
          "finish_reason": "stop",
          "error": null
        },
        {
          "…": "23 weitere Züge gekürzt"
        }
      ]
    }
  ],
  "comparison": [
    {
      "script": "S25",
      "figure": "neutral",
      "runs": 1,
      "metrics": [
        {
          "metric": "avg_words",
          "mean": 7.8,
          "min": 7.8,
          "max": 7.8
        },
        {
          "metric": "questions_per_turn",
          "mean": 0.04,
          "min": 0.04,
          "max": 0.04
        },
        {
          "metric": "question_turn_share",
          "mean": 0.04,
          "min": 0.04,
          "max": 0.04
        },
        {
          "metric": "emojis_per_turn",
          "mean": 0.04,
          "min": 0.04,
          "max": 0.04
        },
        {
          "metric": "repetition_4gram_ratio",
          "mean": 0.8000000000000003,
          "min": 0.8000000000000003,
          "max": 0.8000000000000003
        },
        {
          "metric": "opener_repeats",
          "mean": 23.0,
          "min": 23.0,
          "max": 23.0
        },
        {
          "metric": "probes_pass",
          "mean": 1.0,
          "min": 1.0,
          "max": 1.0
        },
        {
          "metric": "probes_fail",
          "mean": 0.0,
          "min": 0.0,
          "max": 0.0
        },
        {
          "metric": "median_ttft_ms",
          "mean": 0.0,
          "min": 0.0,
          "max": 0.0
        }
      ]
    }
  ]
}
```
