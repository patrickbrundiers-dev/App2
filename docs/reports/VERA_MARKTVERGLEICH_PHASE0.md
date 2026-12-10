# VERA im Vergleich mit Kindroid, Nomi, Replika und Character.AI – Phase 0

Stand: 2026-12-10 · geprüft auf `main` @ `7707ca1` (Merge PR #44)
Auftrag: Upload „VERA_Marktvergleich_und_Entwicklungsplan_Erwachsenenmodus.md“ (Phase 0: Abgleich, Lückenliste, Architekturvorschlag, Aufwand)

In diesem Schritt wurde **kein App-Code geändert**. Es ist nur dieser Bericht dazugekommen.

## 1. Kurz gesagt

- Der Plan beschreibt fünf „Engines“ (Gespräch, Gedächtnis, Ereignisse, Charakter/Beziehung, Szene) und einen Erwachsenenmodus. **Davon ist das meiste in VERA schon gebaut** und am Code belegt (Abschnitt 3). Der Erwachsenenmodus erfüllt die Regeln aus Plan §6 bereits fast vollständig.
- Was andere Apps haben und VERA wirklich fehlt, sind vor allem **fünf Dinge**: getrennte Schalter für „merken“ und „erinnern“, Eigeninitiative nach einer Pause mit Bezug auf etwas Erzähltes, ein Gesprächsmodus mit Stimme („Anruf“), Fotos an die Figur schicken (Bildkontext) und echte Gruppenszenen mit zwei KI-Figuren.
- Viele weitere Punkte des Plans sind **schon in Arbeit** in anderen Threads (Gedächtnis WP1, Gespräche/Ereignisse 2.0, WP3 Beziehung/Szene). Ich schlage vor, sie dort zu lassen und nichts doppelt zu bauen (Abschnitt 4).
- Bewusst **nicht** übernehmen würde ich: Video/Avatar (von dir am 8.12. verworfen), KI-erzeugte Selfies, Kalender-Anbindung und externe Altersprüfung (Abschnitt 6).

## 2. Was ich geprüft habe

- Code auf `main` gelesen und Aufrufe per Textsuche verfolgt; die heutigen Audits genutzt statt sie zu wiederholen:
  WP0-Audit (`docs/audit/`), WP1-Gedächtnis-Messung (`docs/WP1_GEDAECHTNIS_2_KONZEPT.md`, PR #45), Gespräche 2.0 Phase A (`docs/CHATVERLAUF_2_PHASE_A.md`, PR #43), Berichte zu Erwachsenenbereich, Szenario, Rollen, Drei Figuren.
- Die Angaben über die anderen Apps stammen aus deinem Upload. Ich habe sie **nicht** selbst getestet und behandle sie nur als Vergleichswunsch.
- Nichts auf dem Handy gemessen.

## 3. Was VERA schon kann (mit Beleg im Code)

| Plan-Punkt | Stand | Beleg |
|---|---|---|
| Charakter-Backstory, Persönlichkeit, Sprachstil getrennt | ✅ | `character/profile` (`ProfileCompiler`, `ProfileCodec` mit `backstory`, Traits, Regeln, Versionen) |
| Kurzzeitgedächtnis (aktueller Chat) | ✅ | Verlauf im Prompt mit Kürzung (`ContextBudget`) |
| Langzeitgedächtnis mit Herkunft, Figur, Zeit, Vertrauen, Status | ✅ | `core/memory/Models.kt`: `MemoryType`, `SourceType`, `Confirmation`, `MemoryStatus`; Datenbank-Regeln in `Schema.kt` |
| „Key Memories“ (immer dabei) | ✅ | Gedächtnis-Ansicht „Wichtig“ (`MemoryScreen.kt`); Abruf nimmt wichtige Einträge immer mit (`MemoryRepository.retrieve`, `alwaysIncludeImportance`) |
| Episoden / Szenen-Erinnerungen | ✅ teilweise | `EPISODE`, `STORY_EVENT`, `SCENE`; Szenen-Zusammenfassung am Ende (`summarizeScene`) |
| Journal | ✅ | Gesprächstagebuch (`diary_entries`) |
| Widersprüche und Korrekturen | ✅ | neuere Angabe ersetzt ältere (`SUPERSEDED`), `memory_corrections` |
| Figuren sauber getrennt | ✅ | jede Abfrage filtert nach `character_id`; Test mit 48 Fakten (WP1) |
| Wissen zwischen Figuren | ✅ | `KnowledgeStore`: nur per Tipp „… erfährt davon“ |
| Beziehungszustand getrennt vom Gedächtnis | ✅ | Beziehungssystem 2.0 (`RelationshipEngine`, Tabellen `relationship_*`), Rollennetz |
| Schrittweise Entwicklung ohne Sprünge | ✅ | `Phases.kt`: ein Ereignis überspringt nie mehrere Phasen |
| Szenen mit Ort, Beteiligten, Fortsetzen | ✅ | Szenario 1.0 (`scenarios`, `ScenarioTransitions`) |
| Eigeninitiative (Nachricht von selbst) | ✅ einfach | `notify/Proactive.kt`: Morgen- und Abendnachricht, standardmäßig aus |
| Stimme (Ausgabe und Eingabe), offline | ✅ | Supertonic-Stimme (`ai/voice`), Whisper-Spracheingabe (`app/voice/SpeechInput.kt`), Stimmlage je Stimmung (`VoiceMood`) |
| Bilder je Stimmung | ✅ | `files/avatars/<id>__<ausdruck>.png`, Auswahl über `Expression.forAnswer` |
| Keine Wiederholungen | ✅ teilweise | `RepeatGuard`, `HumanStyle`; Ausbau läuft (Gespräche 2.0, Phase C) |
| Alles lokal, kein Internet | ✅ | keine `INTERNET`-Berechtigung, Build bricht sonst ab (WP0-Audit §5) |

**Erwachsenenmodus (Plan §6):**

| Plan-Regel | Stand | Beleg |
|---|---|---|
| Standardmäßig aus, eigene Freischaltung | ✅ | Fingerabdruck-Sperre `AdultLock.kt`, Einstellungen je Figur |
| Alle Figuren eindeutig erwachsen | ✅ | `SceneParticipants.allClearlyAdult`, `AgeGuard` (prüft auch während der Antwort, Fix T15) |
| Zustimmung je Szene, nie gespeichert | ✅ | `ConsentMachine`, Start nur per Tipp oder klarem Ja |
| Zustandsautomat | ✅ | `IntimacyMode` (NORMAL → ROMANTIC → SENSUAL → EROTIC_ADULT → ADULT_INTIMATE_TEXT, PAUSED, STOPPED) + `SceneEnvelope` + `adult_scenes`. Das deckt die neun Zustände aus Plan §6.3 ab, nur unter anderen Namen |
| Stopp hat Vorrang vor allem | ✅ | `consent.onUserText` läuft **vor** dem Modell |
| Grenzen und Vorlieben sichtbar, änderbar, löschbar | ✅ | 18+-Seite mit Tabs, `BoundaryChecker`, Vorlieben nie als Zustimmung |
| Pause, Fortsetzen nach Neustart | ✅ | „Szene fortsetzen“ (`ResumableScene`, 24 h, nur per Tipp) |
| Nachklang ohne Pflichtformel | ✅ | `Aftercare`, nie nach Stopp |
| Rolle/Familie gesperrt | ✅ | `RoleGate`, bleibt unangetastet |
| Keine realen Personen | ✅ teilweise | Regel im Prompt; keine technische Erkennung (für eine private App ausreichend) |

## 4. Lückenliste: was wirklich fehlt, und wer es übernimmt

Aufwand: S = bis ein halber Tag, M = ein bis zwei Tage, L = mehrere Tage, XL = großer Umbau.

### 4a. Schon in einem laufenden Thread geplant (nichts Neues bauen)

| Lücke | Wo geplant | Thread |
|---|---|---|
| Fakten werden nur bei gleichem Wort gefunden (62,5 %) | WP1 G1–G3 | „VERA-Stand prüfen und Weiterentwicklung planen“ |
| „Vergiss …“ erreicht das Tagebuch nicht | WP1 G2 | dasselbe |
| Zeitgefühl, Pausen, Gesprächszustand, Bezug auf Früheres | Gespräche 2.0 A2–A7 | „Gespräche natürlicher machen mit Ereignissystem“ |
| Ereignisse mit Status (angekündigt, erledigt, abgesagt), nie als eingetreten erfunden | Gespräche 2.0 A11–A15, Schema v13 | dasselbe |
| Floskeln, Pflicht-Rückfrage, Antwortlänge | Gespräche 2.0 A8–A10 | dasselbe |
| Zwei Stimmungen, alte Beziehungslogik, drei Szenenbegriffe | WP3 (T03–T05) | „VERA-Stand prüfen …“ |
| Messung Natürlichkeit, Langzeittests | Gespräche 2.0 A18, WP1 G4, WP4 | beide |

### 4b. Echte neue Lücken aus dem Vergleich

| Nr. | Lücke | Vorbild | Heute in VERA | Vorschlag | Aufwand | Wer |
|---|---|---|---|---|---|---|
| **M1** | Merken und Erinnern getrennt schalten | Kindroid | ein Schalter steuert beides (`TurnMemory.Switches.remember` sperrt Lernen **und** Abruf) | zwei Schalter je Figur: „Neues merken“ und „Erinnerungen benutzen“ | S | an WP1 anhängen (gleiche Datei `TurnMemory.kt`) |
| **M2** | Eigeninitiative nach einer Pause, mit Bezug auf Erzähltes | Nomi | feste Uhrzeiten morgens/abends, Text ohne Bezug auf offene Ereignisse | Nachricht erst nach einer echten Pause, greift ein offenes Ereignis auf („Wie war das Vorstellungsgespräch?“), höchstens 1 pro Tag, nie während du aktiv schreibst | S–M | Gespräche 2.0, nach Phase D (braucht `chat_events`) |
| **M3** | „Ausblenden“ als eigene Wahl in einer intimen Szene | Plan §6.6 | nur „Szene beenden“ oder Stopp; kein eigener Zeitsprung-Tipp gefunden | Tipp „Ausblenden“: Figur beschreibt in einem Satz den Übergang, Szene endet normal, Nachklang wie gewohnt | S | „Erwachsenenbereich pro Charakter ausbauen“ |
| **M4** | Gesprächsmodus mit Stimme („Anruf“) | Kindroid, Nomi, Replika | Sprachnachricht aufnehmen + Vorlesen, aber kein freihändiges Hin und Her | Vollbild „Anruf“: hören → antworten → vorlesen → wieder zuhören; kurze Antworten; Stopp-Wort wirkt sofort | M | WP6 (Audio) im Weiterentwicklungsplan; vorher Gerätetest der Stimme |
| **M5** | Foto an die Figur schicken (Bildkontext) | Kindroid, Nomi, Replika | Figur sieht keine Bilder | Foto aus der Galerie anhängen; das Modell beschreibt es lokal; gespeichert wird nur eine kurze Textnotiz, nicht das Bild; in 18+-Szenen gesperrt | M–L | eigenes Paket, erst Machbarkeit am Handy messen |
| **M6** | Gruppenszene mit zwei KI-Figuren | Kindroid, Nomi | ein Gespräch = eine Figur, andere nur als Nebenfigur (Entscheidung Drei Figuren E1) | eigener Szenentyp „Gruppe“ mit Sprecherwechsel, jede Figur nur mit eigenem Gedächtnis; **ohne 18+** | L–XL | eigenes Paket, frühestens nach WP3 |

### 4c. Kleinere Beobachtungen

- **Figurenstimme „typische Wendungen / nie sagen“** (entspricht Kindroids Direktiven): schon als A10 in Gespräche 2.0 geplant.
- **Blindtest durch Menschen** (Plan §9): Du bist der einzige Nutzer. Eine einfache A/B-Bewertung im Messen-Tab (zwei Antworten, du wählst die natürlichere) wäre möglich, S, passt zu Gespräche 2.0 A18.

## 5. Architekturvorschlag für die neuen Lücken

Grundsatz wie in allen Threads: **vorhandene Bausteine erweitern**, neue Logik im Modul `:conversation`, keine zweite Architektur.

**M1 Merken/Erinnern getrennt**
- `TurnMemory.Switches` bekommt `recall` neben `remember`. `learn()` fragt `remember`, `retrieve` fragt `recall`.
- Speichern in den bestehenden Figuren-Einstellungen, keine Migration. Standard: beide an (Verhalten wie heute).
- Tests: Lernen aus + Abruf an, Lernen an + Abruf aus. Das Tagebuch hat schon einen eigenen Schalter und bleibt, wie es ist.

**M2 Initiative nach Pause**
- `Proactive` fragt beim Planen den neuen `ResumeComposer`/`chat_events` aus Gespräche 2.0 ab. Gibt es ein offenes, fälliges Ereignis, wird daraus die Nachricht; sonst wie heute.
- Bremse: frühestens 6 h nach deiner letzten Nachricht, höchstens 1 pro Tag, nie über Intimes, nie über Fiktion aus Treffen.
- Keine eigene Tabelle (nutzt v13).

**M3 Ausblenden**
- Neue Nutzeraktion `UserAction.FadeOut` in `ConsentMachine`: endet wie „Szene beenden“, aber mit einer festen Anweisung für die letzte Antwort (ein Übergangssatz, nichts Explizites).
- Tests: Ausblenden aus jeder Stufe, kein Nachklang nach Stopp, Frage „merken?“ wie bisher.

**M4 Anrufmodus**
- Neuer Bildschirm über `VoiceManager` + `SpeechInput`; Pausen-Erkennung (Stille ≥ 1,2 s) beendet die Aufnahme.
- Läuft über denselben Weg wie eine getippte Nachricht (`send()`), damit Stopp, Altersprüfung und Grenzen gleich wirken.
- Risiko: Akku und Wärme (Gerät erreichte schon 44,8 °C beim Benchmark). Messung vorher.

**M5 Bildkontext**
- Gemma 4 E4B kann laut Google Bilder lesen, und die LiteRT-LM-Laufzeit hat dafür eine Bild-Eingabe ([LiteRT-LM API](https://developers.google.com/edge/litert-lm/api_overview), [Android](https://developers.google.com/edge/litert-lm/android)). Ob das mit unserer Modelldatei und Version 0.20.0 auf dem OPPO läuft, ist **nicht geprüft**.
- Schritt 1 (S): Messfall im Messen-Tab „Bild beschreiben“ mit Zeit und Speicher.
- Schritt 2 (M): `GenerationRequest` bekommt ein optionales Bild; nur LiteRT. Die llama.cpp-Laufzeit bliebe ohne Bilder.
- Datenschutz: Bild nur im Arbeitsspeicher, danach nur die Textnotiz in `messages`; keine Kamera-Berechtigung, nur Dateiauswahl.

**M6 Gruppenszene**
- Neuer Szenentyp in `scenarios` (Feld für Teilnehmer), Sprecher wird je Zug gewählt (Regel: wer angesprochen ist, sonst abwechselnd).
- Jede Antwort mit dem Profil und Gedächtnis **nur der sprechenden Figur**; die andere Figur erscheint im Prompt nur mit Name und Rolle.
- Doppelte Rechenzeit pro Runde und knappes Kontextfenster (8192) sind das Hauptrisiko.
- 18+ in Gruppen bleibt gesperrt (Zustimmung und Grenzen sind je Figur gebaut).
- Braucht Schema-Migration (Nummer nach v13, mit WP1/Gespräche 2.0 abstimmen).

## 6. Bewusst nicht übernehmen

| Punkt | Warum |
|---|---|
| Video, 3D-Avatar, Videoanruf | Du hast Unity und Avatare am 8.12. verworfen; Avatar bleibt ein Bild |
| KI-erzeugte Selfies | Bildgenerator auf dem Handy wäre groß, langsam und hält das Aussehen nicht gleich. Stattdessen gibt es schon Bilder je Stimmung; mehr eigene Bilder je Situation wären die einfache Variante |
| Kalender-Anbindung | bräuchte Zugriff auf deinen Kalender; widerspricht „so wenig Berechtigungen wie möglich“ |
| Externe Altersprüfung, Recht bei Veröffentlichung (Plan §6.2, §10) | VERA ist privat, nur für dich, ohne Internet. Fingerabdruck-Sperre plus Altersangabe je Figur und eigener Rolle reichen dafür. Erst bei einer Weitergabe an andere wäre das neu zu prüfen |

## 7. Vorgeschlagene Reihenfolge

1. Laufende Arbeit zuerst fertig: WP1 (Gedächtnis), Gespräche 2.0 B–D.
2. **M1** (S) gleich mit WP1, **M3** (S) im Erwachsenenbereich: klein, unabhängig.
3. **M2** (S–M) direkt nach Gespräche 2.0 Phase D.
4. **M5 Schritt 1** (S): nur messen, ob Bilder auf dem Handy gehen.
5. **M4** (M) mit WP6, nach Gerätetest der Stimme.
6. **M5 Schritt 2** und **M6** nur, wenn du sie willst und nach WP3.

Gesamt für die neuen Lücken: etwa 2–3 Tage für M1–M3 und M5-Messung, weitere 1–2 Wochen für M4, M5 und M6.

## 8. Entscheidungen für dich

- **F1** Lücken M1, M2, M3 an die jeweiligen Threads geben, wie in Abschnitt 4 vorgeschlagen? (Empfehlung: ja)
- **F2** Bildkontext (M5): erst messen, ob es auf dem Handy geht? (Empfehlung: ja, nur Messung)
- **F3** Gruppenszenen (M6): wollen oder vorerst streichen? (Empfehlung: zurückstellen bis nach WP3)
- **F4** Anrufmodus (M4) in WP6 aufnehmen? (Empfehlung: ja)

Bis zu deiner Antwort baue ich nichts.
