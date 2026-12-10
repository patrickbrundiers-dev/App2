# CHARACTER_REASONING.md – Eigenständiges Denken, Reflexion und Charakterentwicklung (Auftrag §16)

Stand: 2026-12-08 · Phase 1 (Planung, keine Implementierung, nichts gemessen)

> **Historisches Planungsdokument (Phase 1).** Der Code ist inzwischen deutlich weiter. Aktueller Ist-Stand: [docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md)

> Die Chat-Beispiele aus §16.2 dienen ausschließlich als abstrakte Qualitätsreferenz. Figur, Namen, Texte und Geschichte werden nicht übernommen. Über die Technik der Fremd-App werden keine Annahmen getroffen.

## 1. Grundentscheidung: kleines, transparentes Zustandsmodell statt Agentenarchitektur

§16.3 erlaubt ausdrücklich ein einfaches Modell. Auf einem Smartphone mit einem 4B-Modell ist jede zusätzliche LLM-Runde teuer. Laut fremden Referenzwerten liegt die Decode-Geschwindigkeit eines 4B-Modells bei ca. 15–22 tok/s, auf dem Find X9 Ultra ist sie noch nicht gemessen. Daraus folgt die Architektur (ADR-018):

- **Der Zustand wird deterministisch verwaltet** (Kotlin, Datenbank). Das LLM schlägt Änderungen nur vor. Regeln entscheiden, ob und wie stark sich etwas ändert.
- **Kein zusätzlicher Denk-Durchlauf vor der Antwort.** Die „Reflexion" vor der Antwort besteht aus deterministischem Abruf plus einer kompakten, priorisierten *Zustandsübersicht* („State Brief") im Prompt. Bei relevanten Zügen kommt ein kurzes Feld `stance` hinzu (wenige Token), das das Modell *vor* dem Text ausgibt.
- **Die eigentliche Nachbereitung läuft asynchron nach der Antwort.** Ein strukturierter Extraktionsdurchlauf schlägt neue Erinnerungen, Überzeugungsänderungen, Handlungsfäden und Konflikte vor. Er läuft, während der Nutzer liest oder tippt, mit niedriger Priorität und abbrechbar, und verzögert die Antwort daher nicht.

Damit erfüllt jeder Schritt des Zyklus aus §16.4 eine klar zugeordnete Aufgabe:

| §16.4 Schritt | Wo | Kosten |
|---|---|---|
| 1 Situation verstehen | Turn-Klassifikator (Regeln + Embedding-Ähnlichkeit) | ms |
| 2 Erinnerungen abrufen | Retrieval (FTS5 + Vektor + Entitäten + Fäden) | ms |
| 3 Eigene Haltung prüfen | State Brief: relevante Werte und Überzeugungen mit Sicherheit | Prompt-Token |
| 4 Konflikt erkennen | State Brief: offene innere Konflikte zum Thema | Prompt-Token |
| 5+6 Abwägen und entscheiden | LLM, gestützt durch `stance` vor dem Text | ~10 Token |
| 7 Kommunizieren | LLM-Antworttext | Hauptkosten |
| 8 Nachwirkung speichern | asynchroner Update-Durchlauf + Regelprüfung | ein zweiter LLM-Aufruf, nicht latenzrelevant |
| 9 Später überprüfen | Thread-Planer bei späteren Zügen | ms |

## 2. Abgrenzung der Begriffe aus §16.10

| Begriff | Bedeutung | Speicher | Ändert sich durch |
|---|---|---|---|
| **Character Profile** | Grundcharakter, Werte, Stil (vom Nutzer definiert) | `characters.profile_json` | nur durch den Nutzer (Editor) |
| **Character State** | relativ stabile, *entwickelte* Persönlichkeit: Merkmals-Drift, Überzeugungen, Anliegen | `personality_state`, `beliefs`, `concerns` | Update-Regeln, langsam und protokolliert |
| **Mood State** | kurzfristige emotionale Lage | `mood_state` (flüchtig, wird nach Ablaufzeit auf neutral zurückgesetzt) | jede Antwort (geglättet) |
| **Episodic Memory** | konkrete Ereignisse und Gesprächserlebnisse | `memories` mit Typ `event`, `story_event`, `conversation_ref` | Extraktion |
| **Semantic Memory** | bestätigte Fakten und Zusammenhänge | `memories` mit Typ `user_fact`, `user_preference`, `project`, `character_knowledge` | Extraktion + Bestätigung |
| **Belief History** | Entwicklung von Annahmen und Überzeugungen inkl. Interpretationen von Erinnerungen | `beliefs` + `belief_revisions` + `belief_evidence` | Update-Regeln |
| **Open Threads** | offene Absichten, erwartete Ereignisse, offene Fragen | `open_threads` | Extraktion, Nutzer, Thread-Planer |
| **Conversation Context** | kurzfristiger Gesprächsverlauf | Nachrichten des aktuellen Branches + laufende Zusammenfassung | jeder Zug |

**Entscheidung (§16.10 „Tabellen oder Bereiche?"):** Episodic und Semantic Memory bleiben *eine* Tabelle (`memories`) mit Typ-Feld. Beide haben dieselben Pflichtfelder (§15.8), denselben Abruf und dieselben Löschregeln, und eine Aufteilung würde Code verdoppeln. Überzeugungen und Handlungsfäden bekommen **eigene Tabellen**, weil sie andere Lebenszyklen (Revisionen, Status) und andere Invarianten haben. Die Stimmung ist bewusst **flüchtig** (Test F: Stimmung darf nicht als Persönlichkeit gespeichert werden).

## 3. Herkunft und Status jeder Information (§16.3.1)

Ein einheitliches Feld `origin` gilt für Erinnerungen, Überzeugungen und Handlungsfäden. Es ersetzt die bisherigen drei Werte (stated/inferred/fictional):

| `origin` | §16.3.1 | Darf im Prompt als … erscheinen |
|---|---|---|
| `user_stated` | vom Nutzer ausdrücklich mitgeteilt | Tatsache (bei `is_user_confirmed` oder direktem Zitat) |
| `roleplay_established` | im Rollenspiel gemeinsam etabliert | „in der Geschichte gilt" |
| `character_assumed` | vom Charakter vermutet | „du vermutest" |
| `derived` | aus mehreren Informationen abgeleitet | „du schließt daraus (unsicher)" |
| `unknown_or_conflicting` | unbekannt oder widersprüchlich | „unklar, ggf. nachfragen" |

**Invariante:** Ein Eintrag mit `character_assumed` oder `derived` wird nie automatisch zu `user_stated`. Ein Hochstufen ist nur durch eine ausdrückliche Nutzeraussage oder in der Oberfläche möglich (Mindestanforderung §16.9-1). Der State Brief gibt die Kennzeichnung immer wörtlich mit, damit das Modell sie sprachlich übernehmen kann.

## 4. Überzeugungen mit Entwicklungshistorie (§16.3.2, §16.3.4)

```kotlin
data class Belief(
    val id: BeliefId,
    val characterId: CharacterId,
    val scope: Scope,                    // global oder branch (Rollenspiel-Überzeugungen bleiben im Branch)
    val subjectEntityId: EntityId?,      // betroffene Person/Figur
    val aboutMemoryId: MemoryId?,        // gesetzt = Interpretation einer Erinnerung (Test C)
    val kind: Kind,                      // OPINION, ASSUMPTION_ABOUT_OTHER, INTERPRETATION, VALUE_APPLICATION
    val content: String,
    val strength: Float,                 // 0..1
    val origin: Origin,
    val status: Status,                  // UNCHANGED, SHAKEN, CHANGED, DISCARDED
    val isCore: Boolean,                 // aus Profilwerten abgeleitet, schwerer veränderbar
)
data class BeliefRevision(val beliefId: BeliefId, val oldStrength: Float, val newStrength: Float,
    val oldStatus: Status, val newStatus: Status, val reason: String, val evidenceIds: List<String>,
    val messageId: MessageId, val at: Instant)
```

**Änderungsregeln (deterministisch, ADR-019):**
- Ohne referenzierte Evidenz (Nachricht oder Erinnerung) gibt es keine Änderung. Das Modell muss im Update-Vorschlag Belege nennen, und die IDs werden geprüft.
- Die Stärke ändert sich pro Zug höchstens um 0,25, bei `isCore` höchstens um 0,1. Größere Sprünge brauchen mehrere Züge mit Evidenz. Das verhindert sprunghafte Änderungen (§16.9-3, Test B).
- Statusübergänge: `UNCHANGED → SHAKEN → CHANGED | DISCARDED`, und `SHAKEN → UNCHANGED` ist erlaubt, wenn der Charakter begründet widerspricht. Jede Änderung erzeugt eine `BeliefRevision`.
- **Interpretationen** (Test C) verändern die Erinnerung nie. Sie sind eigene Überzeugungen mit `aboutMemoryId`, und die Erinnerung selbst bleibt unverändert.
- **Gegen Gefälligkeit:** Kleine Modelle neigen dazu, dem Nutzer zuzustimmen. Deshalb zählt eine reine Nutzerbehauptung ohne neuen Inhalt nicht als Evidenz. Der State Brief sagt bei relevanten Überzeugungen ausdrücklich „du darfst begründet widersprechen".

## 5. Innere Konflikte und Anliegen (§16.3.3)

`concerns(kind = goal | desire | fear | value_tension | conflict, content, intensity, status = active | dormant | resolved, related_belief_ids, related_entity_id)`.

- Ein Konflikt ist eine Verknüpfung zweier aktiver Anliegen bzw. Überzeugungen mit gegenläufiger Richtung. Er wird nur gespeichert, wenn der Update-Durchlauf ihn aus dem Verlauf belegt.
- In den State Brief kommt ein Konflikt **nur**, wenn er zum aktuellen Thema passt (Embedding-Ähnlichkeit oder Entität), und höchstens einer pro Zug. So entstehen keine künstlichen Konflikte in jeder Antwort.
- Für `resolved` ist Evidenz nötig. Konflikte dürfen ruhen (`dormant`) und müssen nicht sofort aufgelöst werden (Test D).

## 6. Offene Handlungsfäden (§16.6)

`open_threads(kind = intention | expected_event | open_question | promise, content, participants, story_time_label, story_order, real_created_at, due_hint, status = open | started | done | changed | dropped, outcome, affect, last_mentioned_at, mention_count)`.

- **Zeit:** `real_created_at` ist die Systemzeit. `story_time_label` („am selben Abend") und `story_order` sind die Rollenspielzeit. Beides wird nie vermischt, und es wird keine Kalenderzeit erfunden.
- **„done"** setzt einen Beleg im Verlauf voraus (Nachricht, in der das Ergebnis etabliert wurde). Fehlt der Beleg, bleibt der Faden `open`, und VERA darf nachfragen, aber nichts als geschehen behaupten (Test E, §16.9-10).
- **Thread-Planer** (deterministisch): wählt höchstens einen passenden Faden als Angebot im State Brief („Falls es natürlich passt, kannst du ansprechen …"). Kriterien sind Relevanz, Abkühlzeit seit der letzten Erwähnung, maximal zwei Erwähnungen ohne Fortschritt, und nicht in den Modi PAUSED, NEUTRAL nach einem Stopp oder bei ernsten Themen.

## 7. Eigeninitiative im Gespräch (§16.5)

- Innerhalb eines laufenden Gesprächs: Der **Initiative-Planer** bietet dem Modell bei offenen Zügen (keine Frage, kurze Nutzernachricht, Gesprächspause in Live Voice) *ein* Angebot an, z. B. einen offenen Faden, eine eigene Beobachtung zu einem Anliegen oder ein gemeinsames Erlebnis. Er führt eine Verbotsliste zuletzt genutzter Aufhänger und Floskeln wie „Wie kann ich dir helfen?" (Test G).
- Außerhalb der App bleibt alles wie in `CONVERSATION_AND_CHARACTERS.md` §6: nur mit Opt-in, standardmäßig aus.
- Niemals werden erfundene gemeinsame Erlebnisse als Erinnerung gespeichert. Etwas, das nur im Rollenspiel passiert ist, wird als `story_event` mit `roleplay_established` gespeichert, und nur im Branch.

## 8. Ablauf vom Nutzereingang bis zur Speicherung (§16.11 Punkt 5)

```text
 Nutzereingang (Text / STT)
   │
 1 ConsentManager: Stopp/Pause? ──ja──▶ sofort neutral, Ende
   │
 2 TurnClassifier (Regeln + Embedding): Signifikanz, Widerspruch/Gegenposition?,
   │  Meinungsfrage?, erwähnte Entitäten, Bezug zu offenen Fäden
   │
 3 Retrieval: Branch-Verlauf (Budget), Semantic + Episodic Memory, relevante Beliefs
   │  (Entität/Thema), passende Concerns, Thread- und Initiative-Angebot, Mood, Persona
   │
 4 StateBriefBuilder: kompakte, priorisierte Übersicht mit Herkunfts-Kennzeichnung;
   │  Token-Budget fest (siehe AI_ENGINE.md §7)
   │
 5 LLM (ein Aufruf): Antwortschema mit stance? → Zustandsfelder → text (Streaming)
   │
 6 Parser + Validierung → ConsentManager.clamp → InteractionPolicy
   │
 7 StyleGuard (deterministisch): Wiederholung von Gesten/Floskeln, Monolog-Länge,
   │  gleiche Gefühlsformeln, auffällige Satzfehler-Heuristiken
   │  └─ schwer verletzt UND Ressourcen ok → höchstens 1 Neugenerierung mit Hinweis;
   │     sonst ausliefern + Hinweis für den nächsten Prompt („vermeide …")
   │
 8 Ausgabe: UI / TTS / Ausdrucksbild
   │
 9 (asynchron, niedrige Priorität) UpdateExtractor (LLM, strukturiertes JSON):
   │  neue Erinnerungen, Belief-Vorschläge mit Evidenz, Thread-/Concern-Änderungen
   │
10 StateUpdateRules (deterministisch): Evidenz prüfen, Änderungsgrenzen, Herkunft,
     Scope (Branch), Konflikte markieren → Speichern + Revisionen protokollieren
```

Ressourcenschonung (§16.4): Schritt 9 entfällt bei trivialen Zügen (Klassifikator), wird bei Hitze bzw. hoher Last aufgeschoben (Thermal-Status) und bei der nächsten Gelegenheit gebündelt über mehrere Züge nachgeholt.

## 9. Schreibstil und Qualitätsprüfung (§16.7)

- **Prompt-seitig (Hauptwirkung):** Stilregeln im Systemprompt, eine Figurenstimme aus dem Profil und eine dynamische „Vermeide"-Liste der zuletzt verwendeten Gesten und Gefühlsformeln (aus dem StyleGuard der letzten N Antworten). Die Länge richtet sich nach einem Längenhinweis (kurz, mittel, lang) aus dem Klassifikator.
- **StyleGuard (deterministisch, lokal, schnell):** n-Gramm-Wiederholung gegen die letzten 5 Antworten, ein Lexikon typischer Körpersprache-Formeln, die Verteilung der Antwortlängen, der Anteil der Erzählung im Verhältnis zum Dialog (Erzählung erkennbar an `*…*` oder Klammern) sowie einfache Satzfehler-Heuristiken (doppelte Wörter, abgebrochene Sätze, fehlende Satzzeichen am Ende).
- **Korrekturschritt:** höchstens eine Neugenerierung, und nur bei schweren Verstößen, um die Stimme der Figur nicht zu glätten. Eine echte Grammatikprüfung (z. B. LanguageTool offline) ist **optional und offen**: Sie ist groß (mehrere hundert MB mit deutschen Daten) und LGPL-lizenziert. Darüber wird erst nach Messung entschieden.

## 10. Machbarkeit mit dem lokalen Modell (§16.11 Punkte 7–9)

Ohne Gerätemessungen ist das eine **Einschätzung**, die in Phase 2/3 mit der Dialog-Testsuite überprüft wird.

| Fähigkeit | 4B lokal voraussichtlich | Begründung / Gegenmaßnahme |
|---|---|---|
| Kontinuität (Namen, Ereignisse) | **gut**, wenn der Abruf stimmt | liegt überwiegend in deterministischem Abruf und State Brief |
| Offene Fäden wiederfinden und nachfragen (E) | **gut** | Planer ist deterministisch, das Modell muss nur formulieren |
| Vermutung ≠ Tatsache (§16.9-1) | **mittel** | Kennzeichnung im Prompt hilft, kleine Modelle verlieren sie aber gelegentlich. Daher wird zusätzlich der Update-Durchlauf geprüft, sodass Vermutungen nie als Fakt gespeichert werden |
| Eigene Haltung (A) | **mittel** | `stance` vor dem Text + Werte im Brief. Ein Restrisiko für Gefälligkeit bleibt |
| Begründeter Widerspruch (B) | **unsicher** | Kleine Modelle stimmen gern zu. Wird gemessen. Mögliche Maßnahmen: Few-Shot-Beispiele, LoRA-Feintuning auf eigene Dialoge (PC), größeres Modell |
| Ambivalenz ohne Sofortauflösung (D) | **unsicher** | Modelle neigen zum Auflösen. Hinweis im Brief + Test |
| Neubewertung mit Begründung (C) | **mittel** | Struktur hilft. Die Begründungsqualität ist offen |
| Stilqualität über viele Antworten (H) | **mittel–unsicher** | StyleGuard + Vermeiden-Liste, die Deutschqualität eines 4B-Modells ist begrenzt |
| Strukturierter Update-Durchlauf (JSON) | **mittel–gut** | Grammatik-Erzwingung (llama.cpp GBNF oder LiteRT-LM Response Format) + Regelvalidierung |

**Optimierungen, nur mit Begründung:**
- **Kontextbegrenzung 4.096 Token** als Startwert. Das passt zu den Community-`.litertlm`-Dateien und hält Prefill und KV-Cache-RAM klein. Die Aufteilung steht in `AI_ENGINE.md` §7. Eine Erweiterung auf 8.192 erfolgt nur nach B2 und B0.
- **Kein Thinking-Modell** (Latenz). Die „Reflexion" ist strukturiert und ausgelagert.
- **Update-Durchlauf mit demselben Modell**, damit kein zweites Modell im RAM liegt. Ein kleineres Modell (z. B. 1,7B) nur für Extraktion wäre denkbar, falls B3 zeigt, dass der zweite Aufruf thermisch zu teuer ist.
- **Größeres Modell (8–9B, int4 ca. 5 GB)** nur prüfen, falls Patricks Gerät **16 GB** RAM hat und die Tests B und D mit 4B scheitern. Erwartet wäre etwa die halbe Decode-Geschwindigkeit, daher Messung nötig.
- **LoRA-Feintuning** (auf dem PC trainiert, auf dem Gerät geladen) für Widerspruchsfähigkeit und Stil: erst ab Phase 5, wenn genug eigene Testdialoge vorliegen. LiteRT-LM unterstützt laut Kotlin-API `loraConfig`, llama.cpp LoRA-Adapter.

## 11. Schnittstellen

```kotlin
interface CharacterStateRepository {   // beliefs, revisions, concerns, threads, entities
    suspend fun relevantBeliefs(ctx: TurnContext, limit: Int): List<Belief>
    suspend fun openThreads(characterId: CharacterId, branch: BranchId): List<OpenThread>
    suspend fun apply(update: ValidatedStateUpdate)   // transaktional inkl. Revisionen
    suspend fun history(beliefId: BeliefId): List<BeliefRevision>
}
interface TurnClassifier { fun classify(input: String, ctx: TurnContext): TurnSignals }
interface StateBriefBuilder { fun build(ctx: TurnContext, budgetTokens: Int): StateBrief }
interface UpdateExtractor { suspend fun propose(turn: CompletedTurn): StateUpdateProposal }  // LLM
interface StateUpdateRules { fun validate(p: StateUpdateProposal, current: CharacterState): ValidatedStateUpdate }
interface StyleGuard { fun review(text: String, recent: List<String>): StyleVerdict }
interface InitiativePlanner { fun offer(ctx: TurnContext): InitiativeOffer? }
```

Modul: `:reasoning` (hängt von `core`, `memory-api` und `engine-api` ab). Speicherung über `memory/data`.

## 12. Nutzerkontrolle

Auf einem eigenen Bildschirm „Was VERA denkt" lassen sich Überzeugungen (mit Verlauf und „warum"), Anliegen und offene Fäden einsehen, korrigieren, zurücksetzen und löschen. Das deckt §16.9-7 ab und gilt sinngemäß auch für Charakterwissen. Gelöschte Einträge verschwinden samt Embeddings und Revisionen.
