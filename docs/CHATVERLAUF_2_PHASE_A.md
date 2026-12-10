# Chatverlauf & Chat-Ereignissystem 2.0 – Phase A (Audit und Architekturvorschlag)

Stand: 2026-12-10 · geprüft auf `main` @ `d43b153` (Merge PR #39), dazu der offene PR #42 (`:conversation`, WP1a Schritte 1 und 3)
Auftrag: `docs/briefs/VERA_Chatverlauf_und_Chatereignissystem_2_0_Entwicklungsauftrag.md`
Methode: Code gelesen, Aufrufe per `grep` verfolgt. Nichts auf dem Gerät gemessen. Diese Phase ändert **keinen Code**.
Baut auf dem WP0-Audit auf (`docs/audit/*` in PR #42); dort beschriebene Befunde (T01–T15) werden hier nur genannt, nicht wiederholt.

---

## 0. Kurz und einfach (für Patrick)

**Was schon gut ist:** VERA hat bereits viele Bausteine, die der Auftrag verlangt: Stilregeln gegen Floskeln, einen Hinweis bei wiederholten Wendungen, Eigeninitiative mit Bremse, ein Gedächtnis, das „von dir gesagt“, „Vermutung“ und „Fiktion“ hart trennt, und Beziehungsereignisse mit Beleg aus deiner Nachricht. Treffen und Rollenspiel werden nie als echte Erlebnisse gespeichert.

**Die fünf größten Lücken:**

1. **VERA weiß nicht, wie spät es ist und wie lange du weg warst.** Das Modell bekommt weder Datum noch Uhrzeit (außer bei Figuren mit Tagesablauf) und die Nachrichten im Verlauf haben keine Zeitstempel. „Gestern“, „vorhin“ oder „wie war der Termin?“ kann es deshalb nicht richtig einordnen. Eine Pause von 5 Stunden ist für VERA unsichtbar, erst ab 2 Kalendertagen gibt es einen Hinweis.
2. **Es gibt keinen Gesprächszustand.** Welches Thema gerade läuft, welche Frage offen ist, was „das andere“ meint: Nichts davon wird festgehalten. Fällt alter Verlauf aus dem Kontextfenster, ist er für das Gespräch einfach weg.
3. **Ereignisse gibt es nur für die Beziehung.** Erkannt werden z. B. Entschuldigung, Versprechen, Flirt. Termine („Ich hab morgen Zahnarzt“), Vorhaben, wichtige Neuigkeiten oder offene Fragen werden **nicht** erkannt. Der Typ „offenes Thema“ ist in der Datenbank vorgesehen, wird aber nie angelegt.
4. **Der Stil wird nicht nachgesteuert.** Dass VERA fast jede Antwort mit einer Frage beendet oder immer gleich anfängt, wird nur im Messen-Tab gezählt, im echten Chat aber nicht bemerkt. Eine Stilregel („Benenne Gefühle“) schiebt das Modell eher zu „Das klingt anstrengend, magst du erzählen?“.
5. **Wahrscheinlich unnötig lange Wartezeiten bei langen Chats.** Die Hauptlaufzeit (LiteRT) muss den ganzen Verlauf neu einlesen, sobald sich irgendeine Zusatzzeile ändert, und das passiert fast bei jeder Nachricht. Das ist aus dem Code abgeleitet und muss gemessen werden.

**Was ich vorschlage:** Keine neue große Maschine, sondern vier kleine, testbare Bausteine im neuen Modul `:conversation` (Zeitlage, Gesprächszustand, Ereignisse, Stilsteuerung), die an den laufenden Umbau der Chat-Steuerung (WP1a) andocken. Eine neue Datenbankversion (v13) mit zwei Tabellen. Alles bleibt offline und regelbasiert, das Modell wird nicht zusätzlich aufgerufen.

**Was ich von dir brauche:** Freigabe für Phase B bis D und vier kurze Entscheidungen (Abschnitt 9). Bis dahin baue ich nichts.

---

## 1. Ausgangslage

| Punkt | Stand |
|---|---|
| Repository | `patrickbrundiers-dev/App2`, Branch dieses Auftrags `claude/project-thread-w5dmfj` (von `main` @ `d43b153`) |
| Parallel offen | PR #42 (WP0-Audit, T15-Fix, Modul `:conversation` mit `TurnGate`, `TurnFinisher`, `SidePrompts`, ADR-047). Abgestimmt mit dem Thread: Bausteine dieses Auftrags docken an die geplante Schnittstelle `TurnSources`/`TurnContext` aus WP1a Schritt 2 an; Schema v13 ist für die Ereignisse frei. |
| Tests | 517 JVM-Tests grün auf `d43b153` (WP0, `docs/audit/VERA_TEST_STATUS.md`), PR #42 +16. `:app` hat 0 Tests. |
| Datenbank | SQLCipher, eigenes Schema `core/memory/.../Schema.kt`, Version 12, Migrationen nur anhängend. Kein Wechsel nötig (Auftrag §9). |
| Offline | Keine `INTERNET`-Berechtigung, im Build erzwungen. Nichts in diesem Vorschlag braucht Netz. |

---

## 2. Bestandsaufnahme je Komponente (Auftrag §2)

Zeilenangaben beziehen sich auf `main` @ `d43b153`. `VM` = `app/src/main/kotlin/de/vera/app/chat/ChatViewModel.kt`.

### 2.1 Chat-Verarbeitung und Nachrichtenaufbau
- **Dateien:** `VM.send()` Z. 924–~1300; ab PR #42 Prüfungen vor dem Modell in `conversation/.../TurnGate.kt`, Abschluss in `TurnFinisher.kt`.
- **Ablauf:** Prüfungen → Verlauf filtern (`HistoryFilter.apply`, Z. 998) → Datenbank-Block (Nachricht speichern, Fakten, Beziehung, Initiative, 18+, Stimmung, Profil, Tagebuch, Gedächtnis, Rollen, Wissen, Treffen) → `PromptBuilder.build` (Z. ~1164) → Stream (Z. 1196) → Nachbearbeitung → Speichern (Z. 1271).
- **Befund:** Funktioniert, aber alle Gesprächslogik sitzt im ViewModel (WP0 T01). Neue Bausteine dürfen dort nicht noch hinzukommen, sondern gehören nach `:conversation`.

### 2.2 Conversation Manager und Sitzungen
- **Dateien:** `core/memory/.../ChatRepository.kt` (`currentConversation`, `newConversation`, `updateConversation`), Tabelle `conversations` (`kind`, `scene`, `window_start`, `updated_at`).
- **Befund:** Ein „aktuelles Gespräch“ je Figur (das zuletzt benutzte, ohne Treffen-Gespräche). Es gibt **keinen Sitzungsbegriff**: Wann ein Gespräch „neu beginnt“ (nach Pause), wird nirgends festgehalten. `conversations` speichert keinen Zustand außer `window_start`.

### 2.3 Chat-History und Verlaufsspeicherung
- **Dateien:** Tabelle `messages` (`created_at`, `intimacy`, `adult_scene_id`), Index `idx_msg_conv(conversation_id, id)`; `ChatRepository.messages()` lädt **alle** Nachrichten ohne Grenze; `VM` Z. 299 beim Öffnen.
- **Befunde:**
  - H1 Zeitstempel werden gespeichert, aber **nicht an die Oberfläche** (`UiMessage` hat kein Zeitfeld) und **nicht an das Modell** gegeben (`ChatMessage(role, text)`).
  - H2 Beim Öffnen wird der ganze Verlauf geladen. Bei einigen tausend Nachrichten spürbar (Speicher, Ladezeit); nicht gemessen.
  - H3 Antwort wird erst nach dem Stream gespeichert (WP0 T08): nach einem Absturz fehlt sie, es gibt keinen „Antwort fehlt“-Hinweis.

### 2.4 Kontextaufbereitung und Prompt
- **Dateien:** `ai/prompt/.../PromptBuilder.kt`; `ai/engine-litertlm/.../LiteRtLmEngine.kt` Z. 241–282.
- **Aufbau:** Systemprompt (Identität, Charakterblock, ~15 feste Stilregeln, Gesprächsart, `modeInstructions`, geschützter Block) + Zugkontext `turnContext` (Fakten, Tagebuch, Initiative, Treffen-Ereignisse, Wissen, Tagesablauf) + Verlauf (von hinten aufgefüllt) + Nachricht.
- **Befunde:**
  - P1 `modeInstructions` enthält **wechselnde** Zeilen: Beziehung inkl. Nachfrage-Hinweis (`InitiativePlanner`), Stimmung, Wiederholungshinweis (`RepeatGuard`, VM Z. 1107). Damit ändert sich der Systemprompt oft, obwohl `PromptBuilder` (Kommentar Z. 171) ihn stabil halten will.
  - P2 LiteRT-LM setzt eine Unterhaltung nur fort, wenn Systemprompt **plus** Zugkontext und Verlauf identisch sind (`LiteRtLmEngine.kt` Z. 244–246). Der Zugkontext enthält die abgerufenen Erinnerungen und ändert sich daher fast bei jeder Nachricht. **Folge (Verdacht, nicht gemessen):** Bei jeder Antwort wird der ganze Verlauf neu eingelesen; die Wartezeit bis zum ersten Wort wächst mit der Verlaufslänge. llama.cpp setzt den Zugkontext vor die letzte Nachricht und kann den Anfang wiederverwenden.
  - P3 Kein Datum, keine Uhrzeit, keine Pausendauer im Prompt (Ausnahme: `DayRhythm.line`, nur bei Figuren mit Tagesablauf).
  - P4 Wird Verlauf gekürzt (`windowStart`, Z. 1190), fällt er ersatzlos weg. Das Tagebuch fasst nur beim Verlassen/Leeren zusammen (`writeDiary`, Z. 701/730) und kommt nur über Stichwort-Treffer zurück.
  - P5 Stilregel Z. 199 „Hör zuerst zu … Benenne Gefühle“ plus Z. 212 „höchstens eine Frage“ erlauben (und fördern) das Muster „Gefühl spiegeln + Rückfrage“, das der Auftrag §3.1 als unnatürlich nennt.

### 2.5 Kurzzeit- und Langzeitgedächtnis
- **Dateien:** `MemoryRepository.kt` (`propose`, `retrieve` Z. 156), `FactExtractor.kt`, `MemoryPrompt.kt`, `DiaryRepository.kt`; Tabellen `memory_items` (+FTS5), `memory_items_intimate`, `diary_entries`.
- **Stärken:** CHECK-Regeln trennen echte Nutzerangaben, Fiktion und Modellvermutung hart (`Schema.kt` Z. 81–84); Labels `[BESTÄTIGT]/[KORRIGIERT]/[UNBESTÄTIGT]/[VERMUTUNG]/[FIKTION]` im Prompt; Korrekturen mit Ersetzt-Kette.
- **Befunde:**
  - G1 „Kurzzeitgedächtnis“ ist nur der Verlauf im Kontextfenster. Es gibt keinen Zwischenspeicher für das laufende Gespräch (Thema, offene Fragen).
  - G2 Erinnerungen kommen **ohne Datum** in den Prompt (`MemoryPrompt.lines`). „Dein Gegenüber hat einen Termin“ ist nicht von „hatte vor drei Wochen einen Termin“ unterscheidbar (Auftrag §5 „veraltete Informationen nicht als aktuell behandeln“).
  - G3 Fakten nur über feste Muster (Name, Wohnort, Beruf, Alter, Haustier, Vorlieben). Termine und Vorhaben fehlen. Abruf nur über Stichwörter (WP0 T10, Thema von WP1).

### 2.6 Charakterprofile und Persönlichkeit
- **Dateien:** `character/profile/.../ProfileCompiler.kt`, `Presets`, `BuiltInFigures`; `CharacterStyle` im `PromptBuilder` (Ton, Emojis, Fragen, Länge, Gedanken).
- **Stärken:** Je Figur eigener Ton, Fragen-, Längen- und Emoji-Stil; Konsistenz-Messung im Messen-Tab (`bench/.../Consistency.kt`) prüft Fragen pro Antwort, Emojis, Öffner, wiederholte Sätze, Anrede.
- **Befunde:**
  - C1 Etwa 15 Stilregeln gelten für **alle** Figuren gleich (Z. 198–216). Nur 5 davon kann eine Figur ersetzen. Das macht Figuren ähnlicher als nötig (Auftrag §7).
  - C2 Es gibt keine figurentypischen Wendungen oder Satzmelodie als Daten, nur Freitext im Ton.

### 2.7 Ereigniserkennung und -verarbeitung
- **Dateien:** `relationship/state/.../domain/Events.kt` (17 Typen, `EventValidator`), `RuleDetector.kt`, `RelationshipModel.kt` Z. 119–125 (Versprechen → offener Faden), `RelationshipStore.kt` (Tabellen `relationship_events`, `relationship_threads`), `InitiativePlanner.kt`, `BalancedInitiative.kt`; Treffen-Ereignisse in `scenarios`/`ScenarioStore`.
- **Stärken:** Jedes Ereignis braucht ein wörtliches Zitat aus deiner Nachricht; vom Modell vorgeschlagene Erlebnisse warten auf Bestätigung; in Nähe-Szenen werden keine Inhalte gespeichert; Fiktion (`FICTIONAL_SCENE`) wird nie unter „wirklich gemeinsam“ gezeigt.
- **Befunde:**
  - E1 Ereignisse sind **beziehungsbezogen**. Termine, Vorhaben, Neuigkeiten, offene Fragen, wiederkehrende Themen fehlen als Typen.
  - E2 `ThreadKind.TOPIC` existiert (`Conflicts.kt` Z. 71, CHECK in `relationship_threads`), wird aber **nirgends angelegt**. Nur `PROMISE` entsteht, und nur aus drei Mustern („ich verspreche“, „ich melde mich morgen“, „ich erzähl dir morgen“).
  - E3 Fäden haben **keinen Fälligkeitszeitpunkt** und **keine Gesprächs-ID**. `PROMISE_KEPT` schließt immer den **letzten** offenen Faden, egal welcher gemeint war (`RelationshipModel.kt` Z. 121).
  - E4 Kein Vermerk, wann ein offener Punkt zuletzt angesprochen wurde. `InitiativePlanner.pick` kann denselben Punkt bei jedem neuen Tag wieder vorschlagen, bis er erledigt ist (Auftrag §6.4 „keine aufdringlichen Wiederholungen“).
  - E5 Ereignisse aus Antworten der Figur (z. B. „Ich erinnere dich morgen dran“) werden nie erfasst.

### 2.8 Zeitbezüge, Pausen und Wiederaufnahme
- **Dateien:** `AbsencePolicy` (`AntiManipulation.kt` Z. 62), `RelationshipEngine.gapDays` (Z. 168), `DayRhythm.kt`, `VM.generateOpening` (Z. 1711, nur bei leerem Gespräch), Treffen-Fortsetzung (`ScenarioStore`, Bench SCR).
- **Befunde:**
  - Z1 Pause wird nur in **Kalendertagen** gemessen und erst ab 2 Tagen erwähnt. Kurze und mittlere Pausen (Minuten bis Stunden, über Nacht) sind unsichtbar.
  - Z2 Relative Zeitangaben in Nachrichten („gestern“, „nächste Woche“) werden nirgends aufgelöst.
  - Z3 `AbsencePolicy` sagt „Erzähl höchstens, was du selbst gemacht hast“. Das reibt sich mit Auftrag §8 („keine Behauptung, außerhalb der App etwas erlebt zu haben“), siehe Entscheidung D3.
  - Z4 Nach App-Neustart wird der Verlauf korrekt geladen (gleiche Konversation, `window_start` gespeichert). Thema und offene Punkte gibt es nicht, also kann auch nichts wiederhergestellt werden.

### 2.9 Emotions- und Stimmungsmodell
- **Dateien:** `character_mood` + `MoodRules` und `emotional_states` + `EmotionRules`.
- **Befund:** Zwei Stimmungsquellen im selben Prompt (WP0 T03). Für diesen Auftrag relevant: Stimmungsänderungen sind begründet (Ereignis → Gefühl mit Abklingzeit), das passt zu §7. Keine neue Arbeit hier, nur T03 abwarten.

### 2.10 Datenbankschema, Migrationen, Indizes
- Version 12, Migrationstests v1→v12 vorhanden. Relevante Indizes vorhanden (`idx_msg_conv`, `idx_rel_events`, `idx_mi_retrieval`). `relationship_threads` hat **keinen Index**; bei wenigen Zeilen je Figur unkritisch.
- Löschen einer Figur löscht per CASCADE alles; neue Tabellen müssen `character_id … ON DELETE CASCADE` und den Eintrag in `RelationshipStore.reset`/Löschwege bekommen.

### 2.11 Logging, Fehler, Performance
- Kein `Log.*` mit Inhalten (gut). 48× `runCatching` im ViewModel verschluckt Fehler (WP0 T07). Kartenansicht „Letzter Chat-Prompt“ im Messen-Tab zeigt Token je Teil (`BuiltPrompt.parts`). Die Engine meldet bereits, ob sie fortsetzen konnte (`GenerationStats.conversationReused`, `LlmEngine.kt` Z. 146), aber **kein Bildschirm und kein Bench-Bericht liest diesen Wert**. Das ist die wichtigste fehlende Messgröße für P2 und kostet nur eine Anzeige.

---

## 3. Datenfluss heute

```mermaid
flowchart TD
    U[Nutzernachricht] --> G[TurnGate: Stopp, Alter, Themen]
    G -->|abgelehnt| X[nicht gesendet]
    G --> HF[HistoryFilter: Verlauf ohne fremde Szenen]
    G --> DB[(SQLCipher)]
    DB --> S1[messages: Nutzernachricht speichern]
    DB --> F[FactExtractor → memory_items]
    DB --> R[RelationshipEngine: RuleDetector → relationship_events, threads]
    R --> RL[Beziehungszeilen + Nachfrage-Hinweis + Pausen-Hinweis ab 2 Tagen]
    DB --> M[Stimmung, Tagebuch, Gedächtnisabruf FTS5, Rollen, Wissen, Treffen]
    HF --> PB[PromptBuilder]
    RL --> PB
    M --> PB
    RG[RepeatGuard: 4-Wort-Wiederholungen] --> PB
    PB -->|System + Zugkontext + Verlauf ohne Zeit| E[Engine LiteRT / llama.cpp]
    E --> P[Nachbearbeitung: HumanStyle, ThoughtGuard, 18+-Prüfung]
    P --> S2[messages: Antwort speichern]
```

Was **fehlt** im Fluss: Zeitlage, Gesprächszustand, allgemeine Ereignisse, Stil-Rückkopplung aus der eigenen Antwort.

## 4. Datenfluss vorgeschlagen

```mermaid
flowchart TD
    U[Nutzernachricht + Zeitstempel] --> G[TurnGate]
    G --> TS[TurnSources aus WP1a]
    TS --> TL[TimeLens: Datum, Tageszeit, Pause, Zeitwörter auflösen]
    TS --> DS[DialogueStateTracker: Thema, vorheriges Thema, offene Fragen, Absicht]
    TS --> ED[EventDetector: Termin, Vorhaben, Neuigkeit, Versprechen, offene Frage]
    ED --> EV[(chat_events v13)]
    DS --> CS[(conversation_state v13)]
    EV --> RS[ResumeComposer: Pausenklasse + letztes Thema + höchstens 1 offener Punkt]
    CS --> RS
    TS --> SC[StyleController: Fragen-Ende, Öffner, Länge, Wiederholungen]
    TL --> TC[TurnContext]
    RS --> TC
    SC --> TC
    TC --> TP[TurnPrompt.assemble → PromptBuilder]
    TP --> E[Engine]
    E --> AF[TurnFinisher]
    AF --> DS2[Zustand nach Antwort: VERA-Frage offen? Punkt angesprochen?]
    DS2 --> CS
    DS2 --> EV
```

Alles in **einem** Datenbankzugriff je Zug, alles regelbasiert, kein zusätzlicher Modellaufruf.

---

## 5. Architekturvorschlag

Grundsatz: **Vorhandenes erweitern, nichts doppelt bauen.** Die zehn Namen aus Auftrag §9 werden auf vier Bausteine abgebildet, weil mehrere davon schon existieren:

| Auftrag §9 | Vorschlag | Bemerkung |
|---|---|---|
| `ConversationContextManager` | `TurnSources`/`TurnContext` aus WP1a Schritt 2 | wird vom Audit-Thread gebaut, nicht doppelt |
| `DialogueStateTracker` | **neu** `DialogueStateTracker` (`:conversation`) | |
| `MessageIntentAnalyzer` | Teil von `DialogueStateTracker` | eigene Klasse lohnt sich bei ~10 Mustern nicht |
| `TopicTransitionDetector` | Teil von `DialogueStateTracker` | |
| `EventDetectionService` | **neu** `EventDetector` (`:conversation`) | `RuleDetector` (Beziehung) bleibt, beide laufen nebeneinander |
| `EventRepository` | **neu** `ChatEventStore` (`:core:memory`) | |
| `MemoryRetrievalService` | `MemoryRepository.retrieve` | Ausbau in WP1, hier nur Datum ergänzen |
| `ResponseStyleController` | **neu** `StyleController` (`:conversation`), nimmt `RepeatGuard` auf | |
| `CharacterVoiceProfile` | `ProfileCompiler` + `CharacterStyle` erweitern | keine neue Klasse |
| `ConversationResumeService` | **neu** `TimeLens` + `ResumeComposer` (`:conversation`) | |

### 5.1 TimeLens (Zeitlage)
- Reine Funktion: `(jetzt, Zeitzone, Zeitpunkt letzte Nachricht, Zeitpunkt letzte eigene Nachricht) → TimeFrame`.
- Pausenklassen: `SAME_FLOW` (< 20 min), `SHORT` (< 3 h), `LATER_TODAY`, `NEXT_DAY`, `DAYS` (2–13), `LONG` (≥ 14 Tage).
- Eine Zeile im Zugkontext, z. B. „Jetzt: Donnerstag, 10. Dezember, abends. Letzte Nachricht: gestern Abend.“
- `resolve(text, messageTime)`: erkennt „heute, gestern, vorgestern, morgen, übermorgen, heute Abend, nächste Woche, am Montag, um 15 Uhr, vorhin, gerade eben“ und liefert Datum/Zeitraum **plus Genauigkeit** (`EXACT`, `DAY`, `WEEK`, `VAGUE`). Alles Unklare bleibt `VAGUE` und wird nie geraten.
- Im Verlauf an das Modell: an Stellen mit Pause ≥ 3 h eine feste Markierung (wie heute schon `HistoryFilter.GAP_NOTE`), z. B. „(Pause bis zum nächsten Tag)“. Die Markierung ändert sich nicht mehr, sobald sie gesetzt ist, damit der Verlauf stabil bleibt.

### 5.2 DialogueStateTracker (Gesprächszustand)
Je Gespräch ein Datensatz `conversation_state` (v13):

| Feld | Inhalt |
|---|---|
| `topic`, `topic_terms` | aktuelles Thema (Kurztext + Schlüsselwörter aus den letzten Nachrichten) |
| `previous_topic`, `previous_terms` | Thema davor (für „Nein, ich meinte das andere“) |
| `open_user_question` | Frage von dir, die VERA noch nicht beantwortet hat |
| `open_vera_question` | Frage von VERA, auf die du noch nicht eingegangen bist |
| `pending_items` | IDs offener Punkte aus `chat_events`, die in diesem Gespräch angesprochen wurden |
| `entities` | zuletzt genannte Personen/Dinge (für „sie“, „das“, „der Termin“) |
| `last_intent` | Absicht der letzten Nachricht |
| `last_user_at`, `last_vera_at`, `session_started_at` | Zeitpunkte für Pausen |
| `updated_at` | |

- **Absichten** (Muster, deutsch): `GREETING`, `SMALLTALK`, `SHARE_NEWS`, `ASK`, `FOLLOW_UP` („und dann?“, „was ist daraus geworden?“), `CONTINUE` („mach ruhig weiter“), `CORRECTION` („nein, ich meinte“), `REFERENCE_PAST` („hatte ich dir doch erzählt“, „wie war das noch mal“), `TOPIC_SWITCH` („anderes Thema“, „übrigens“), `FAREWELL`, `EMOTIONAL`.
- **Themenwechsel:** Überschneidung der Schlüsselwörter neue Nachricht ↔ `topic_terms` plus Signalwörter. Bei Wechsel rückt das Thema nach `previous_topic`.
- **Bezüge:** Bei `FOLLOW_UP`, `REFERENCE_PAST`, `CORRECTION` baut der Tracker eine Hinweiszeile aus *gespeicherten* Daten: „Gemeint ist vermutlich: <letztes Thema/Ereignis> (von gestern).“ Findet er **nichts** oder **mehr als einen** gleich guten Kandidaten, lautet die Zeile: „Unklar, worauf sich das bezieht. Frag kurz nach, statt etwas anzunehmen.“ So erfindet VERA nichts (Auftrag §4).
- Die eigentliche Sprachdeutung bleibt beim Modell; der Tracker liefert nur Anker und verbietet das Raten.

### 5.3 Ereignissystem 2.0
**Tabelle `chat_events` (v13)**, ein Eintrag je offenem Punkt oder wichtiger Mitteilung:

| Feld | Bedeutung |
|---|---|
| `event_id` | eindeutig (`<message_id>:<typ>:<n>`) |
| `character_id` | FK, `ON DELETE CASCADE` |
| `conversation_id`, `branch_id` | Herkunft; `branch_id` wie in den Beziehungstabellen |
| `event_type` | `APPOINTMENT`, `PLAN`, `NEWS`, `PROMISE_USER`, `PROMISE_CHARACTER`, `OPEN_QUESTION`, `RECURRING_TOPIC` |
| `summary` | ≤ 200 Zeichen, Satz um den Treffer |
| `occurs_at`, `occurs_precision` | aufgelöster Zeitpunkt + Genauigkeit (`EXACT/DAY/WEEK/VAGUE/NONE`) |
| `recorded_at` | Erfassungszeit |
| `participants` | genannte Personen (Text, optional) |
| `source_message_id` | Pflicht |
| `origin` | `USER_STATED`, `CHARACTER_STATED`, `FICTION`, `INFERRED` |
| `confidence` | 0..1 |
| `status` | `OPEN`, `DONE`, `SUPERSEDED`, `DISCARDED` |
| `linked_event_id` | Verknüpfung (z. B. Verschiebung eines Termins) |
| `last_mentioned_at`, `mention_count` | gegen aufdringliches Nachfragen |

CHECK-Regeln wie beim Gedächtnis: `origin = 'FICTION'` nur, wenn das Gespräch ein Rollenspiel/Treffen ist; `INFERRED` nie mit `confidence > 0.6`; Ereignisse aus Nähe-Szenen werden nicht angelegt (wie `EventValidator` heute).

**Was in welche Tabelle gehört (keine Doppelung):**

| Ereignistyp aus Auftrag §6.1 | Ort |
|---|---|
| Gesprächsbeginn/-ende | **nicht speichern**, aus `messages.created_at` + `conversation_state` ableitbar |
| Themenwechsel | `conversation_state` (Zustand, kein Ereignis) |
| Wichtige Mitteilung | `chat_events` (`NEWS`) |
| Zusagen, offene Vorhaben | `chat_events` (`PROMISE_*`, `PLAN`) |
| Angekündigte Termine | `chat_events` (`APPOINTMENT`) |
| Rückfragen, ausstehende Antworten | `conversation_state` (laufend) und `chat_events` (`OPEN_QUESTION`, wenn sie das Gespräch überdauert) |
| Gemeinsam erlebte fiktive Szenen | bleibt bei `scenarios` + `FICTIONAL_SCENE` |
| Beziehungsveränderungen | bleibt bei `relationship_events` |
| Wiederkehrende Themen | `chat_events` (`RECURRING_TOPIC`, ab dem 3. Gespräch zum selben Thema) |
| Geäußerte Präferenzen | bleibt bei `memory_items` (`PREFERENCE`) |

**Versprechen zusammenführen:** Heute entstehen Versprechen als `relationship_threads`. Vorschlag: Migration v13 kopiert offene Fäden nach `chat_events`; die Beziehung liest „offenes Versprechen?“ künftig dort. `relationship_threads` bleibt bis zu einer späteren Version nur lesbar (kein Löschen ohne Freigabe). Damit gibt es eine Quelle für offene Punkte, und E3 („schließt immer den letzten“) wird über Wortüberschneidung zum richtigen Punkt gelöst.

**Erkennung (`EventDetector`)**: Muster wie beim `RuleDetector`, lieber zu wenig als zu viel:
- Termin: Zeitangabe (`TimeLens.resolve`) **und** Terminwort (Termin, Arzt, Zahnarzt, Vorstellungsgespräch, Prüfung, Meeting, Geburtstag, Flug, Date …) in derselben Satzhälfte, in deiner Nachricht über dich selbst.
- Vorhaben: „ich will/werde/muss/hab vor … (Zeitangabe)“.
- Neuigkeit: „ich hab (endlich) …“, „stell dir vor“, „ich bin jetzt …“ plus Ereigniswort (Job, Umzug, bestanden, gekündigt, Trennung …).
- Erledigt: Rückbezug auf einen offenen Punkt mit Abschlusswort („war gut“, „hab ich hinter mir“, „ist abgesagt“ → `DONE` bzw. `DISCARDED`). Verschoben → neuer Punkt + `SUPERSEDED` + Verknüpfung.
- Eigene Zusagen der Figur (`PROMISE_CHARACTER`) aus der fertigen Antwort, nur außerhalb von Szenen.
- Rollenspiel/Treffen: alles als `FICTION`, nie in den Alltagschat gespiegelt.
- Fragen, Konjunktive und Verneinungen werden übersprungen (wie `FactExtractor`).

**Wiederaufgreifen:** höchstens **ein** offener Punkt pro Antwort, nur wenn
(a) er fällig oder vorbei ist (Termin gestern → „Wie lief's?“) oder die Nachricht ihn berührt, und
(b) er nicht in den letzten 24 h oder den letzten 15 Antworten schon angesprochen wurde, und
(c) `mention_count < 2` ohne Reaktion von dir (danach still `DISCARDED` nach 14 Tagen).
Das ersetzt `InitiativePlanner.pick` und speist `BalancedInitiative` weiter.

**Sichtbarkeit:** Vorschlag „Offene Punkte“ als einfache Liste auf der Profilseite der Figur, mit „erledigt“ und „löschen“ (Entscheidung D2).

### 5.4 StyleController (natürlichere Sprache)
Ausgangspunkt `RepeatGuard` (bleibt, wird Teil davon). Neu, alles aus den letzten 10 eigenen Antworten berechnet, nur Text:
- **Fragen-Ende:** Haben ≥ 3 der letzten 4 Antworten mit Frage geendet, steht im Zugkontext: „Beende diese Antwort ohne Frage.“
- **Öffner:** Gleiche erste 2–3 Wörter in ≥ 2 der letzten 5 Antworten → „Fang nicht wieder mit ‚…‘ an.“ (Messung gibt es schon in `Consistency.opener`.)
- **Bestätigungsfloskeln:** kurze Liste („Oh, das klingt …“, „Das verstehe ich gut“, „Wie schön, dass …“), zählt Häufigkeit, Hinweis wie oben.
- **Länge:** aus Länge der Nutzernachricht, Absicht und Gesprächsphase ein Zielbereich („kurz: 1–2 Sätze“) statt der festen Regel. Keine Mindestlänge.
- **Stilregeln entschlacken (C1, P5):** „Benenne Gefühle“ wird zu „Reagier wie ein Mensch: mal knapp, mal ausführlicher, mal mit Humor; du musst nicht jedes Gefühl ansprechen und nicht mit einer Frage enden.“ Die Wirkung wird **vorher und nachher** mit dem Konsistenz-Test gemessen (Fragen-Anteil, Öffner, Wiederholungen), nicht geschätzt.
- Keine zufällige Synonym-Ersetzung im Text (Auftrag §3.3): Die App ändert nie Wörter in der Antwort, sie gibt nur Hinweise in den Prompt.
- **Figurenstimme:** `CharacterStyle` bekommt zwei optionale Felder „typische Wendungen“ und „nie sagen“ (aus dem Editor), und die Fragen-/Initiative-Einstellungen der Figur steuern die Schwellen oben (zurückhaltende Figur: mehr Antworten ohne Frage).

### 5.5 Prompt-Platzierung und Leistung
- Alle **wechselnden** Zeilen (Zeitlage, Zustand, offener Punkt, Stilhinweise, Beziehungszeilen, Stimmung) wandern in den Zugkontext; der Systemprompt bleibt je Figur und Gesprächsart gleich.
- Für LiteRT-LM wird geprüft, ob der Zugkontext wie bei llama.cpp vor die letzte Nachricht kann, statt an den Systemprompt. Das entscheidet sich nach **Messung** (neue Anzeige „fortgesetzt ja/nein, Token neu eingelesen“ im Messen-Tab), weil ADR-039 das bisherige Verhalten aus Qualitätsgründen so gelassen hat.
- Budget: Zeitlage + Zustand + Ereignis + Stil zusammen ≤ 120 Token; Kürzung in fester Reihenfolge (Stil zuletzt gestrichen, Sicherheitszeilen nie).
- Älterer Verlauf: keine freie Modell-Zusammenfassung (Risiko Verfälschung, Akku). Was aus dem Fenster fällt, bleibt über Ereignisse, Gedächtnis, Tagebuch und `previous_topic` greifbar (Entscheidung D4).

### 5.6 Migration v13
- Neue Tabellen `conversation_state` (PK `conversation_id`, FK auf `conversations ON DELETE CASCADE`) und `chat_events` (+ Index `(character_id, status, occurs_at)`).
- Kopie offener `relationship_threads` nach `chat_events`; alte Tabelle bleibt unverändert lesbar.
- Lösch- und Sicherungswege: Figur löschen, Verlauf leeren (setzt `conversation_state` zurück, Ereignisse bleiben wie Gedächtnis), „Beziehung zurücksetzen“, Backup/Restore.
- Migrationstest v12→v13 mit echten v12-Daten, wie bei den bisherigen Versionen.

---

## 6. Priorisierte Aufgabenliste

| Nr. | Aufgabe | Phase | Prio | Aufwand | Abhängigkeit |
|---|---|---|---|---|---|
| A1 | Vorhandenes `conversationReused` + Zeit bis zum ersten Wort im Messen-Tab und Bench-JSON anzeigen (P2) | B | hoch | S | – |
| A2 | `TimeLens`: Zeitlage + Pausenklasse im Zugkontext, Pausenmarkierungen im Verlauf, Datum an Erinnerungen (P3, H1, G2, Z1) | B | hoch | M | WP1a Schritt 2 (Andocken) |
| A3 | `TimeLens.resolve` für relative Zeitangaben (Z2) | B | hoch | M | – |
| A4 | `DialogueStateTracker` + Tabelle `conversation_state` (v13) | B | hoch | M | A2 |
| A5 | Bezugs-/Unklarheits-Hinweis aus dem Zustand (Auftrag §4) | B | hoch | S | A4 |
| A6 | `ResumeComposer` ersetzt `AbsencePolicy` (Pausenklassen statt nur Tage) | B | mittel | S | A2, A4 |
| A7 | Wechselnde Zeilen aus dem Systemprompt in den Zugkontext (P1) | B | mittel | S | A1 |
| A8 | `StyleController`: Fragen-Ende, Öffner, Floskeln, Länge (+ `RepeatGuard`) | C | hoch | M | – |
| A9 | Stilregeln entschlacken + Vorher/Nachher-Messung (C1, P5) | C | hoch | S | A8 |
| A10 | Figurenstimme: „typische Wendungen“, „nie sagen“ im Editor | C | mittel | M | – |
| A11 | `chat_events` + `ChatEventStore` + Übernahme der Versprechen (E1–E3) | D | hoch | M | A4 (v13) |
| A12 | `EventDetector` für Termin, Vorhaben, Neuigkeit, Erledigt/Verschoben | D | hoch | M | A3, A11 |
| A13 | Wiederaufgreifen mit Bremse, ersetzt `InitiativePlanner.pick` (E4) | D | hoch | S | A11 |
| A14 | Zusagen der Figur aus der Antwort erfassen (E5) | D | niedrig | S | A11 |
| A15 | „Offene Punkte“ auf der Profilseite | D | mittel | S | A11, D2 |
| A16 | „Antwort fehlt – neu erzeugen?“ nach Absturz (H3) | E | mittel | S | – |
| A17 | Verlauf beim Öffnen seitenweise laden (H2) | E | niedrig | M | – |
| A18 | Bench: Natürlichkeits- und Ereignis-Szenarien (Abschnitt 8), Langzeitlauf mit Neustarts | E/F | hoch | M | A2–A13 |

Reihenfolge innerhalb der Phasen wie im Auftrag (B → C → D → E → F). Phase C ist unabhängig von B und könnte parallel laufen, wenn es schneller gehen soll.

---

## 7. Risiken und Rückwärtskompatibilität

| Risiko | Bewertung | Gegenmaßnahme |
|---|---|---|
| Kollision mit WP1a-Umbau (gleiche Stelle im ViewModel) | hoch | Abgestimmt: neue Bausteine nur in `:conversation` als `TurnSources`-Quellen; Einbau ins ViewModel erst nach WP1a Schritt 2 oder in Absprache. |
| Falsch erkannte Ereignisse („morgen“ im Witz) | mittel | Nur Muster mit Zeit **und** Ereigniswort, Konjunktiv/Frage/Verneinung ausgeschlossen, `confidence`, Liste zum Löschen. Lieber verpassen als falsch. |
| Fiktion rutscht in den Alltag | hoch (Schaden) / niedrig (Wahrscheinlichkeit) | CHECK in der Datenbank, `FICTION` nur in Rollenspiel/Treffen, Tests „Treffen-Ereignis nie im Alltagschat“. |
| Intime Inhalte in Ereignissen | hoch (Schaden) | In gesteigertem Modus und Szenen keine Erkennung (wie `FactExtractor`/`EventValidator` heute), Test. |
| Aufdringliches Nachfragen | mittel | Bremse in A13, Messung im Langzeitlauf. |
| Längere Antwortzeit durch mehr Prompt | mittel | Budget ≤ 120 Token, A1 misst; A7 kann die Zeit sogar senken. |
| Stiländerung verschlechtert Qualität | mittel | Vorher/Nachher-Lauf mit festem Seed (Läufe sind deterministisch), Rücknahme per einer Zeile. |
| Migration v13 | niedrig | Nur neue Tabellen + Kopie; alte Tabelle bleibt; Migrationstest. |
| Zeitzone/Sommerzeit | niedrig | `ZoneId.systemDefault()` wie heute, Tests über die Zeitumstellung. |

Nichts Bestehendes wird entfernt. `AbsencePolicy`, `InitiativePlanner` und `relationship_threads` werden erst abgelöst, wenn der Nachfolger getestet ist, und bleiben bis dahin unverändert.

---

## 8. Testkonzept (Auftrag §11)

**Unit-Tests (JVM, je Baustein):** Pausenklassen inkl. Mitternacht und Zeitumstellung; `resolve` für alle Zeitwörter, unklare Angaben bleiben `VAGUE`; Absichten und Themenwechsel an ~40 deutschen Beispielsätzen; Unklarheits-Hinweis bei 0 und bei 2 Kandidaten; Ereignis erkannt/richtige Figur und Gespräch/Zeitstempel/bleibt offen/wird erledigt/Verschiebung verknüpft/Duplikat wird nicht doppelt angelegt/unsicher bleibt `INFERRED`/Fiktion getrennt/keine Erkennung in Szenen; StyleController-Schwellen; Migration v12→v13; Löschwege.

**Bench im Messen-Tab (auf dem Gerät, wie bisher als JSON):** neue Konsistenz-Skripte
- N1 Begrüßung, N2 kurze Alltagsnachricht, N3 belastende Aussage, N4 Humor, N5 längere Diskussion, N6 abrupter Themenwechsel, N7 mehrdeutige Rückfrage („Nein, das andere“), N8 Fortsetzung nach simulierter Pause (Zeit wird im Test gesetzt), N9 wiederholte ähnliche Nachrichten, N10 Korrektur.
- EV1 „Ich hab morgen Zahnarzt“ → nächster simulierter Tag → genau eine Nachfrage, danach nicht mehr.
- Messgrößen pro Lauf: Anteil Antworten mit Frage am Ende, gleiche Öffner, wiederholte 4-Gramme, Wörter pro Antwort im Verhältnis zur Nutzernachricht, Zeit bis zum ersten Wort, „fortgesetzt“-Quote.

**Abnahmeziele (Vorschlag, messbar):** Frage am Ende ≤ 50 % (Standardfigur); gleicher Öffner ≤ 10 %; Wiederholungsquote mindestens 30 % unter dem Ausgangswert; EV-Tests 100 %; Zeit bis zum ersten Wort bei 100 Nachrichten Verlauf nicht schlechter als heute.

**Regression:** alle bestehenden JVM-Tests; Bench-Läufe S10/S25/S50/SC10/SCR/SCM unverändert bestanden.

---

## 9. Entscheidungen für Patrick

- **D1 Erkennung nur per Regeln?** Empfehlung: **Ja.** Schnell, offline, nachvollziehbar, kein Akku. Ein späterer Modell-Vorschlag (im Hintergrund, mit Bestätigung) bleibt möglich.
- **D2 „Offene Punkte“ sichtbar und bearbeitbar?** Empfehlung: **Ja**, schlichte Liste auf der Profilseite mit „erledigt“ und „löschen“, Werte standardmäßig zugeklappt.
- **D3 Eigenes Leben der Figur.** Der Auftrag sagt „keine Behauptung, außerhalb der App etwas erlebt zu haben“. Heute dürfen Figuren mit Tagesablauf erzählen, was sie „gerade machen“, und nach Pausen „was sie selbst gemacht haben“. Empfehlung: **beibehalten, aber klar als ihr fiktiver Alltag**: Sie erfindet nie etwas über dich, deine Welt oder gemeinsame Erlebnisse und behauptet nie, etwas beobachtet zu haben; ohne Tagesablauf erzählt sie nichts aus der Zwischenzeit.
- **D4 Alter Verlauf.** Empfehlung: **keine automatische Modell-Zusammenfassung** des alten Verlaufs; stattdessen Zustand, Ereignisse, Gedächtnis und Tagebuch. Kann nach dem Langzeittest (Phase F) neu bewertet werden.

## 10. Betroffene Dateien (geplant, nach Freigabe)

- neu: `conversation/.../TimeLens.kt`, `DialogueStateTracker.kt`, `ResumeComposer.kt`, `EventDetector.kt`, `StyleController.kt` (+ Tests)
- neu: `core/memory/.../ChatEventStore.kt`, `ConversationStateStore.kt`; `Schema.kt` (v13)
- geändert: `ai/prompt/.../PromptBuilder.kt` (Stilregeln, Platzierung), `core/memory/.../MemoryPrompt.kt` (Datum), `RelationshipModel.kt`/`RelationshipStore.kt` (Versprechen aus `chat_events`), `relationship/consent/.../RepeatGuard.kt` (wird von `StyleController` genutzt), `character/profile` (zwei Stilfelder), `bench/.../ConsistencyScripts.kt` (N1–N10, EV1), Messen-Tab (Fortsetzungsanzeige), `ChatViewModel.kt` nur über die WP1a-Schnittstelle.
- Doku: `TECHNICAL_DECISIONS.md` (ADR-048 Chat-Zustand und Ereignisse), `DATABASE_SCHEMA.md` (v13), `CHANGELOG.md`.
