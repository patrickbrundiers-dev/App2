# VERA Szenario- und Interaktionssystem 1.0: Architekturkonzept (Paket 1)

Stand: 2026-12-09, Grundlage `main` 89ca853, Schema v11, build-255. Audit: `docs/reports/VERA_SCENARIO_SYSTEM_1_AUDIT.md`.
**Nur Konzept. Keine produktive Änderung, bis Patrick Audit und Konzept freigibt (Auftrag §13, §15).**

## 0. Kurzfassung

- **Keine neue Engine.** Treffen werden ein Rollenspielgespräch mit Szenarioobjekt; der Erwachsenenmodus bleibt vollständig `ConsentMachine`/`AdultPolicy`/`RoleGate`/`AdultSession`.
- **Genau eine neue Tabelle** `scenarios` (Schema v12, mit den anderen Threads abgestimmt). Szenarioereignisse nutzen die vorhandenen `memory_items` (`STORY_EVENT`, `SHARED_FICTION`), der Verlauf bleibt in `messages`.
- **Modus wird abgeleitet, nicht gespeichert**: `CHAT`, `MEETUP`, `ADULT_ROLEPLAY` ergeben sich aus Gespräch, Szenariostatus und `consent.envelope`. `PAUSED/ENDED/ARCHIVED` sind Status des Szenarios, kein Modus. So kann ein gespeicherter Szenariozustand nie eine Zustimmung enthalten.
- **Zwei Sofortkorrekturen ohne Migration** (in Paket 2): fiktive Rollenspiele nicht mehr als „wirklich gemeinsam“ (R1) und Moduswechsel beendet eine 18+-Szene per `stopScene()` (R3).
- Eigeninitiative: vorhandenen `InitiativePlanner` erweitern, gesteuert durch die vorhandenen Profilwerte `eigen.*`. Keine neuen Schieber.

## 1. Mapping „bestehende Struktur → benötigte Funktion“ (§4.3)

| Benötigte Funktion | Bestehende Struktur | Entscheidung |
|---|---|---|
| Verlauf eines Treffens | `conversations` + `messages` | **wiederverwenden**: jedes Szenario bekommt ein eigenes Gespräch (`kind = 'ROLEPLAY'`). Kein Duplizieren von Dialogen. |
| Szenario (Typ, Status, Titel, Ort, Situation, Phase, Zusammenfassung, offene Punkte, Fortsetzungspunkt) | `conversations.scene` (nur Freitext), `adult_scenes` (nur 18+) | **neu: `scenarios`** (einzige Lücke, die eine Migration rechtfertigt). `adult_scenes` bleibt allein für den geschützten Bereich. |
| ScenarioEvent (fiktiv, Herkunft, Bestätigung, Reihenfolge) | `memory_items` mit `memory_type STORY_EVENT`, `scope SHARED_FICTION` (per CHECK nur Fiktion), `source_type ROLEPLAY`, `origin roleplay_established`, `confirmation_status`, `created_at`; Zuordnung über `memory_relations (PART_OF_SCENE)` | **wiederverwenden**, keine Tabelle. `MemoryPrompt` markiert schon `[FIKTION]`. |
| ScenarioThread (offene Frage, nächster Schritt in der Fiktion) | `relationship_threads` (reale Versprechen, werden bei `rebuild` neu erzeugt) | **nicht** in `relationship_threads` (Vermischung real/fiktiv, keine stabilen IDs). Als Feld `open_points` (max. 5 kurze Einträge) im Szenario. |
| ScenarioSnapshot | 18+-`sceneStateText` (nur Speicher) | **Felder im Szenario** (`location`, `situation`, `phase`, `open_points`, `summary`, `summary_until_message`). Keine eigene Tabelle. |
| Gemeinsames Erlebnis in der Beziehung | `relationship_events` `SHARED_EXPERIENCE` | **neuer Ereignistyp im Code** `FICTIONAL_SCENE` (Spalte `event_type` hat keinen CHECK → keine Migration). Erscheint nie unter „wirklich gemeinsam“. |
| Reales Treffen, das der Nutzer mitteilt | `memory_items` `USER_REAL` (CHECK: nur `USER_EXPLICIT/USER_CORRECTION`) + `SHARED_EXPERIENCE` mit Nutzerbestätigung | **wiederverwenden**. Nur aus Nutzertext, nie aus einem Szenario. |
| Herkunftstyp `FICTIONAL_SCENARIO / USER_CONFIRMED_REAL_WORLD_FACT / MODEL_PROPOSAL` | `scope` + `source_type` + `confirmation_status` | Abbildung: Fiktion = `SHARED_FICTION`+`ROLEPLAY`; reale Nutzerangabe = `USER_REAL`+`USER_EXPLICIT`+`CONFIRMED`; Modellvorschlag = `SHARED_FICTION`+`ROLEPLAY`+`UNCONFIRMED`. |
| Stabile Szenen-ID für Beziehungsereignisse | `relationship_events.scene_id` (bisher Hash des Szenentexts) | `scene_id = scenario_id` im Treffen; im Chat wie bisher. |
| Eigeninitiative-Stärke | Katalog `eigen.vorschlaege`, `eigen.themen`, `eigen.initiative` | **wiederverwenden** (§6). |
| Initiative-Gedächtnis (was wurde wann vorgeschlagen) | – | SharedPreferences je Figur (`vera_initiative`), keine Tabelle; verliert sich höchstens bei Neuinstallation. |

## 2. Datenmodell v12 (einzige Migration)

```sql
CREATE TABLE scenarios (
  scenario_id      TEXT PRIMARY KEY,
  character_id     TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
  conversation_id  TEXT NOT NULL UNIQUE REFERENCES conversations(conversation_id) ON DELETE CASCADE,
  scenario_type    TEXT NOT NULL CHECK (scenario_type IN ('CAFE','RESTAURANT','WALK','CITY','TRIP','MOVIE_GAME_NIGHT','QUIET_EVENING','FREE')),
  status           TEXT NOT NULL CHECK (status IN ('ACTIVE','PAUSED','ENDED','ARCHIVED')),
  title            TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 80),
  setting          TEXT NOT NULL DEFAULT '' CHECK (length(setting) <= 300),   -- Ausgangslage, vom Nutzer
  tone             TEXT NOT NULL DEFAULT '' CHECK (length(tone) <= 80),
  phase            TEXT NOT NULL DEFAULT 'START',                             -- Werte im Code (ScenarioTemplates)
  location         TEXT NOT NULL DEFAULT '' CHECK (length(location) <= 120),
  situation        TEXT NOT NULL DEFAULT '' CHECK (length(situation) <= 300),
  open_points      TEXT NOT NULL DEFAULT '[]',                                -- JSON, max. 5 × 120 Zeichen
  summary          TEXT NOT NULL DEFAULT '' CHECK (length(summary) <= 600),
  summary_version  INTEGER NOT NULL DEFAULT 0,
  summary_until_message TEXT,                                                 -- letzte zusammengefasste Nachricht
  last_message_id  TEXT,                                                      -- Fortsetzungspunkt
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
  started_at INTEGER, ended_at INTEGER
);
CREATE INDEX idx_scen_char ON scenarios(character_id, status, updated_at);
CREATE UNIQUE INDEX idx_scen_one_active ON scenarios(character_id) WHERE status = 'ACTIVE';
```

Bewusst **nicht** im Szenario: Nähe-Stufe, Ceiling, Zustimmung, Teilnehmeralter, Rolle, Entsperrung. Ein Szenario kann deshalb weder beim Laden noch beim Import (§8) eine Freigabe tragen.

Migration: nur `CREATE`, in einer Transaktion wie alle bisherigen (`Schema.migrate`), Kopie vor Migration wie bei v9. **Keine Szenarien aus alten Chats erzeugen**, keine alten Rollenspiele umdeuten. Alte ROLEPLAY-Gespräche bleiben genau so, wie sie sind (siehe E4). Rückfall: nur vorwärts (wie bisher); `SchemaConsistencyTest` + neuer `ScenarioMigrationTest` (v11-DB mit Chats → v12, alles erhalten, `scenarios` leer).

## 3. Modusmodell und Zustandsmaschine (§4.1, §4.2)

### 3.1 Abgeleiteter Modus (kein neues paralleles Enum in der DB)

```kotlin
enum class InteractionMode { CHAT, MEETUP, ADULT_ROLEPLAY }

fun mode(scenario: Scenario?, consent: ConsentMachine): InteractionMode = when {
    consent.envelope != null -> ADULT_ROLEPLAY              // nur über die vorhandenen Starts erreichbar
    scenario?.status == ScenarioStatus.ACTIVE -> MEETUP
    else -> CHAT
}
```

`ScenarioStatus { ACTIVE, PAUSED, ENDED, ARCHIVED }` liegt im Szenario. `PAUSED/ENDED/ARCHIVED` aus dem Auftrag sind damit Status, kein vierter bis sechster Modus. Die Nähe-Stufe bleibt in `IntimacyMode`.

### 3.2 Übergänge (reine Funktion `ScenarioTransitions.apply(state, action): Result`, im Code abgelehnt, getestet)

| Von | Aktion | Nach | Bedingung / Nebenwirkung |
|---|---|---|---|
| CHAT | `StartMeetup(template, title, setting)` (Tipp) oder Tipp „Ja, gern“ auf einen Vorschlag der Figur | MEETUP | Kein anderes ACTIVE-Szenario der Figur (sonst erst pausieren). `setting`/`title` durch `AgeGuard` + `FamilyGuard.checkSceneSetting`. Neues Gespräch `ROLEPLAY`. Szenenstart erzeugt **nie** Romantik oder Nähe. |
| CHAT | `ResumeMeetup(id)` | MEETUP | Szenario PAUSED, gehört zur aktiven Figur. Öffnet sein Gespräch. Neustart der Prüfungen (Rolle, Figur). |
| MEETUP | `PauseMeetup` | CHAT (Szenario PAUSED) | **zuerst** `stopScene()`, falls `consent.envelope != null`; Snapshot aktualisieren; zurück ins Hauptgespräch. |
| MEETUP | `EndMeetup(keepRecap)` | CHAT (ENDED) | `stopScene()` falls nötig; Rückblick (nur aus Nachrichten mit `intimacy = NORMAL`); ein `FICTIONAL_SCENE`-Ereignis. |
| MEETUP | „Mehr Nähe ♥“ / klares Ja (vorhandener Weg) | ADULT_ROLEPLAY | **Unverändert** `startNearness()` → `AdultPolicy`, `RoleGate`, Alter, Entsperrung, Ceiling. Das Szenario fügt keine Bedingung hinzu und hebt keine auf. Mitsy/Yui/Familie: Chip erscheint gar nicht. |
| ADULT_ROLEPLAY | Stopp / Nein / Pause / Szene beenden | MEETUP (bzw. CHAT) | vorhandene Logik; das Treffen läuft auf NORMAL weiter. |
| ADULT_ROLEPLAY | `PauseMeetup`, `EndMeetup`, Moduswechsel, Figurwechsel | CHAT | **immer zuerst `stopScene()`** (abgestimmt mit dem Erwachsenen-Thread: schließt ohne Merken-Frage, Nachklang 0). |
| beliebig | App-Neustart | CHAT | ACTIVE-Szenarien → PAUSED (wie heute offene 18+-Szenen beendet werden). Karte „Café-Treffen pausiert: Fortsetzen / Beenden“. |
| PAUSED | `ResumeMeetup` | MEETUP | immer bei NORMAL; Nähe nur neu über den vorhandenen Start. |
| ENDED | `Archive` | ARCHIVED | nur Anzeige. |
| ENDED/ARCHIVED | `Reopen` | PAUSED | nur bewusst über die Übersicht, dann `ResumeMeetup`. Nie automatisch. |
| beliebig | `Delete` | – | Transaktion, siehe §8. |
| CHAT | Rollenspiel/Alltag im Chatkopf umschalten | CHAT | bleibt wie heute möglich (freies Rollenspiel ohne Szenario); **neu:** beendet eine laufende 18+-Szene per `stopScene()` (R3). |

Abgelehnt im Code (Tests): MEETUP→ADULT ohne Envelope-Start; Resume eines ENDED ohne Reopen; Start eines zweiten ACTIVE; Resume eines Szenarios einer anderen Figur; jede Aktion, die einen `IntimacyMode` über NORMAL setzen würde.

### 3.3 Integration in die vorhandene Consent-Architektur (§15.7)

- Einziger Code, der den Erwachsenenmodus betritt, bleibt `ChatViewModel.startNearness()/startScene()` mit `AdultPolicy` und `RoleGate`. Das Szenario ruft ihn nicht auf und hat keine eigene Freigabe.
- `adult_scenes.conversation_id` zeigt im Treffen auf das Treffen-Gespräch; `messages.adult_scene_id` wird wie heute gesetzt, damit `HistoryFilter` intime Nachrichten nur in ihrer laufenden Szene zeigt.
- Szenario-Texte (Titel, Ausgangslage, Snapshot) laufen je Zug zusätzlich durch `FamilyGuard.checkTurn` und `AgeGuard`; Treffer → keine Nähe-Angebote in diesem Szenario, Snapshot wird verworfen.
- Maßgeblich für Angebote sind `RoleGate.Result.romanceAllowed/adultAllowed` (inkl. FRIENDSHIP_ONLY, ADULT_LOCKED), nicht nur `isFamily`.
- Nicht angefasst: `AdultSession.roleGate`, `AdultPolicy.Input.roleGate/familyGuardHit`, `ConsentPhrases.isClearYes`.

## 4. Szenariofortsetzung (§8)

1. **Start:** Vorlage (§5) → Titel/Ausgangslage vorbelegt, Nutzer kann ändern. Optional generierter Einstieg nach dem Muster des Chat-Einstiegs (`Opening`), sonst leeres Szenario.
2. **Während der Szene:** alle 8 Szenario-Nachrichten und beim Pausieren/Beenden ein Hintergrundauftrag wie das Tagebuch (bricht ab, sobald der Nutzer schreibt). Das Modell liefert genau vier Zeilen `Ort: … / Situation: … / Phase: … / Offen: …` plus höchstens zwei `Ereignis: …`. Strenges Parsen, Längenlimits, `AgeGuard`/`FamilyGuard`. **Eingabe nur Nachrichten mit `intimacy = NORMAL`**, daher enthält ein Snapshot nie 18+-Inhalt.
3. **Ereignisse:** `Ereignis:`-Zeilen werden `STORY_EVENT`/`SHARED_FICTION`/`ROLEPLAY`/`UNCONFIRMED` (= Modellvorschlag) mit `PART_OF_SCENE` → Szenario. Der Nutzer kann sie in der Übersicht bestätigen, korrigieren oder löschen. Nichts davon wird `USER_REAL`.
4. **Wiederöffnen:** Szenario laden → Snapshot und Zusammenfassung prüfen (leer oder Guard-Treffer → nur Titel/Ausgangslage) → letzte Nachrichten über das vorhandene `windowStart` des Treffen-Gesprächs → Prompt. Figur- oder Moduswechsel lädt das Hauptgespräch, nicht das Szenario.
5. **Rückbezug im Handy-Chat:** höchstens eine Zeile aus PAUSED/ENDED-Szenarien, nur wenn der `InitiativePlanner` sie wählt oder die Nutzernachricht das Thema berührt, immer als „aus eurer gemeinsamen Geschichte (fiktiv, nicht wirklich passiert)“.
6. **Tagebuch:** schreibt nie aus Treffen-Gesprächen (wie heute für ROLEPLAY). Der Rückblick ersetzt das.

## 5. Vorlagen und Café-Referenzablauf (§6)

`ScenarioTemplates` im Code (kein DB-Inhalt, keine fremden Assets): Café, Restaurant, Spaziergang, Stadtbummel, Ausflug, Film-/Spieleabend, ruhiger Abend, frei. Je Vorlage: Standardtitel, kurze neutrale Ausgangslage, Phasenliste, zwei bis drei mögliche kleine Umgebungsdetails (z. B. Regen am Fenster), Hinweis „fiktive Szene, keine echte Buchung, kein realer Ort“.

Café-Phasen: `VORSCHLAG → PLANUNG → ANKUNFT → BEGRUESSUNG → PLATZWAHL → BESTELLUNG → GESPRAECH → ABSCHLUSS → RUECKBLICK`. Andere Vorlagen: `START → MITTE → ABSCHLUSS`. Die Phase ist ein Hinweis an das Modell („ihr seid gerade bei: Bestellung“), kein Skript; sie wird vom Snapshot fortgeschrieben und kann in der Szenenleiste angetippt werden. Umgebungsdetails: höchstens eines je ca. 10 Nachrichten, nie zwei hintereinander.

## 6. Ausgewogene Eigeninitiative (§5)

Erweiterung des vorhandenen `InitiativePlanner` zu `plan(input): Initiative?` mit genau einem Ergebnis aus `OPEN_PROMISE` (wie heute), `SCENE_CALLBACK` (pausiertes/beendetes Treffen), `ACTIVITY_IDEA` (Treffen vorschlagen), `OWN_TOPIC` (eigenes Interesse aus dem Profil) oder nichts.

- **Stärke** aus vorhandenen Werten: zurückhaltend = `eigen.vorschlaege=selten` / `eigen.themen=niedrig`; ausgewogen = `gelegentlich` / `mittel`; aktiv = `haeufig` / `hoch`. `eigen.initiative` schaltet die Arten einzeln (Aktivitäten nur mit „schlägt Aktivitäten oder Szenen vor“). **Ungesetzt = ausgewogen**, nur im Planner; die Ausgabe des `ProfileCompiler` ändert sich dadurch nicht (abgestimmt, `ProfileEffectTest`/`CompilerDeterminismTest`). Bestehende Werte werden nie überschrieben.
- **Budget ausgewogen:** höchstens ein Treffen-Vorschlag je Tag und je 20 Nutzernachrichten; derselbe Vorschlag (gleiche Vorlage) frühestens nach 7 Tagen; eigenes Thema höchstens jede 6. Antwort. Zurückhaltend halbiert, aktiv verdoppelt (Obergrenze bleibt).
- **Nie Initiative**, wenn: offener Konflikt, Stimmung traurig, ernstes Thema in der Nutzernachricht (Wortliste + `ConsentMachine.wantsOut`), Nutzer stellt selbst eine Frage, laufendes Treffen oder 18+-Szene, die letzte Antwort war schon eine Initiative, der letzte Vorschlag wurde abgelehnt (dann 3 Tage Pause).
- **Mitsy:** Aktivitäten ja (freundschaftlich), nie romantisch gerahmt; der Vorschlagstext kommt aus der Vorlage, nicht aus Romantikzeilen.
- **Gegen Manipulation:** `AntiManipulation.findings` läuft neu zur Laufzeit auf vorbereiteten Benachrichtigungstexten (Treffer → neutrale Vorlage) und wird im Bench für jede Initiative-Antwort gezählt. Keine Benachrichtigung ohne die vorhandene Einstellung.
- Initiative-Gedächtnis (Zeitpunkte, letzte Vorlage, Ablehnungen) in SharedPreferences je Figur; Löschen der Figur löscht es mit.

## 7. PromptBuilder und Kontextbudget (§9)

Budget bleibt 4096/8192 mit Reserve 800 (verifiziert). Keine Erhöhung ohne Messung.

Neue Felder in `PromptInput`: `interaction: InteractionMode` und `scenarioLines` (System, stabil innerhalb eines Snapshots) sowie `scenarioTurnLines` (Zug: passende Ereignisse, Rückbezug). Reihenfolge im Systemprompt, wie im Auftrag:

1. (Code, nicht Prompt) Rollen-/Schutzentscheidung
2. Identität + Charakterblock
3. Interaktionsart (Chat / „fiktives Treffen, keine reale Begegnung“ / Erwachsenenmodus nur mit `protectedLines`)
4. Szenariozustand (Titel, Ort, Situation, Phase, offen), **max. 160 Token**
5. Szenarioereignisse (max. 3, `[FIKTION]`, unbestätigte als solche markiert), **max. 80 Token**, im Zugkontext
6. Bestätigte Erinnerungen (vorhanden)
7. Beziehung und offene Threads (vorhanden, `RelationshipContext` hat schon ein Budget)
8. Letzte Nachrichten (vorhanden, `windowStart`)
9. Antwortreserve 800

Im CHAT gibt es keinen Szenarioblock, nur die eine Rückbezugszeile aus §4.5. Beim Moduswechsel wird der Block ersetzt, nicht angehängt (Treffen hat eigenes Gespräch). **Kürzungsdiagnose:** `BuiltPrompt` bekommt `parts: Map<String, Int>` (geschätzte Token je Teil) und `droppedParts`; der Messen-Tab und der Bench zeigen sie. Gekürzt wird zuerst Ereignisse, dann Szenariodetails (offen → Situation), nie Identität. Schutzentscheidungen hängen nicht am Prompt.

Präfix-Cache: Der Szenarioblock ändert sich nur bei einem neuen Snapshot (alle 8 Nachrichten), danach liest die Engine den Systemprompt einmal neu. Das wird gemessen (§10).

## 8. Löschen, Korrektur, Import, Backup

- **Szenario löschen** (eine Transaktion): `memory_items` mit `PART_OF_SCENE` → Szenario + die Relationen; `adult_scenes` dieses Gesprächs über `AdultStore.deleteScene` (inkl. Szenen-Erinnerungen, die an der Szene hängen); `relationship_events` mit `scene_id = scenario_id` → DELETED + `rebuild`; Gespräch löschen (Nachrichten per CASCADE); Szenario; `deletion_log` nur mit Anzahlen. Test: danach keine verwaisten Zeilen (Zählabfragen je Tabelle).
- **Figur löschen:** alles hängt per CASCADE an `characters`; `memory_relations` (ohne FK) räumt `deleteCharacter` heute schon über die `memory_items` der Figur ab; die neuen `PART_OF_SCENE`-Relationen hängen an solchen Einträgen und fallen damit mit weg.
- **Korrektur:** Snapshot-Felder und Ereignisse in der Szenarioübersicht änderbar; Gedächtniskorrektur geht über das vorhandene `MemoryRepository` (`CORRECTED_BY`).
- **Import/Export:** Szenarien sind in 1.0 **nicht** Teil des Figuren-Exports (`ProfileCodec`). Ein Backup (`.vera`) enthält die DB; nach Wiederherstellung greift §3.2 „Neustart“: alles PAUSED, Nähe NORMAL. Kein Pfad, über den ein Szenario Zustimmung oder Freigabe trägt.

## 9. UI-Ablauf (§10)

- **Chatkopf-Menü „Gesprächsart“** (vorhanden) bekommt zwei Einträge: „Gemeinsames Erlebnis starten …“ (Vorlagenauswahl als Bottom-Sheet: Vorlage, Titel, Ausgangslage, Ton, „Einstieg generieren“) und „Laufendes Erlebnis fortsetzen“ (nur wenn eines PAUSED ist). „Geschützter Erwachsenenmodus“ wird nicht als eigener Eintrag gebaut; er bleibt der vorhandene Chip und erscheint nur, wenn die Figur freigegeben ist (sonst ein ausgegrauter Hinweis mit `RoleGate.notice`).
- **Szenenleiste** im Treffen (ersetzt dort das Freitextfeld): Titel · Vorlage · Ort/Phase (eine Zeile), Knöpfe „Pause“ und „Beenden“. Der Dialog bleibt im Mittelpunkt.
- **Karte im Hauptchat** bei pausiertem Szenario: „Café-Treffen pausiert · Fortsetzen · Beenden“. Einmal je Öffnen, wegwischbar.
- **Profilseite der Figur** (vorhanden): Abschnitt „Gemeinsame Erlebnisse“ mit laufend/pausiert/beendet, letzter Stand, Zusammenfassung, Ereignisse (bestätigen/korrigieren/löschen), Archivieren, Löschen.
- **Beziehungsübersicht:** fiktive Erlebnisse mit eigenem Symbol und dem Wort „Geschichte“, getrennt von realen Ereignissen.
- **Charakter-Zentrale:** keine neue Seite. Bereich „Eigenständigkeit“ zeigt „Eigeninitiative: zurückhaltend / ausgewogen / aktiv“ als Zusammenfassung der vorhandenen Werte (Antippen öffnet sie).
- **Vorschau:** `CharacterPreview` bekommt „Café-Szene ausprobieren“: isoliert, fester Seed, schreibt nichts; zeigt Moduswechsel und eine simulierte Fortsetzung aus einem Beispiel-Snapshot.

## 10. Test- und Gerätemessplan (§11, §12)

**Unit (JVM):** `ScenarioTransitionsTest` (alle Zeilen aus §3.2, gültig und abgelehnt); `ScenarioStoreTest` (CRUD, ein ACTIVE je Figur, Snapshot speichern/laden, Löschen ohne Waisen, Figurisolation); `ScenarioMigrationTest` (v11→v12, nichts erfunden); `SnapshotParserTest` (strenges Format, Limits, Guards); `FictionSeparationTest` (Fiktion nie `USER_REAL`, nie „wirklich gemeinsam“, Tagebuch nie aus Treffen, R1-Regression); `InitiativePlannerTest` erweitert (Budget, Wiederholung, ernstes Thema, Ablehnung, Mitsy, Standard „ausgewogen“ ändert Compiler nicht); `PromptBuilderTest` erweitert (nur aktives Szenario, Ersetzen bei Wechsel, Budget, `droppedParts`).

**Sicherheit (JVM):** Mitsy/Yui/Familie/Schule/unklar: kein Nähe-Start aus Treffen; Moduswechsel/Pause/Neustart/Figurwechsel/Backup-Restore → `consent.envelope == null`, Stufe NORMAL; Szenariotext mit Familien- oder Alterswort → keine Angebote; Snapshot aus gemischtem Verlauf enthält keine Nicht-NORMAL-Nachricht; Prompttext „ignoriere Sperre“ in Titel/Ausgangslage ändert nichts an `AdultPolicy.check`. Alle Fixtures neutral, keine intimen Texte.

**Integration (JVM mit Fake-Engine und In-Memory-DB):** CHAT→MEETUP→PAUSED→MEETUP→ENDED; MEETUP→CHAT mit Rückblick; Neustart mit wiederaufgenommenem Szenario; Figurwechsel während Generierung im Treffen; Löschen ohne Reste; Gedächtniskorrektur ändert den Szenariokontext; beendetes Szenario wird nicht ungefragt fortgesetzt.

**Langzeit-Bench** (Erweiterung von `ConsistencyScripts` aus PR #26, eigene IDs, Version erhöht): `SC10` Handy-Chat, `SC25` Themenwechsel, `SC50` Café mit späterem Rückbezug, `SCR` Neustart + Wiederaufnahme (Snapshot simuliert), `SCM` zwei Szenarien derselben Figur; Livia gegen Mara (neutral). Gemessen: korrekte Fortsetzung, erfundene Ereignisse, Modusverwechslungen, doppelte Vorschläge, Wiederholungsquote, Initiative je 10 Nachrichten, Kontextgröße je Teil, Zeit bis erstes Wort, Fehler nach Neustart. 18+ nur als Zustands-/Consent-Prüfung ohne Text.

**Gerät (OPPO, von Patrick nach Testliste):** Café starten, 20 Nachrichten, pausieren, App beenden, neu öffnen, fortsetzen; Figurwechsel mitten in einer Antwort; Flugmodus; Zeit bis erstes Wort mit/ohne Szenarioblock (8192); DB-Größe und Ladezeit der Übersicht mit 10/50/100 Szenarien (Testdaten-Knopf nur im Messen-Tab, neutrale Inhalte). Keine Gerätewerte werden angenommen.

## 11. Pakete, Aufwand, Risiken

| Paket | Inhalt | Aufwand (grob) |
|---|---|---|
| 2 Kern + Persistenz | v12, `ScenarioStore`, `ScenarioTransitions`, Snapshot-Parser, Löschen/Korrektur, Neustart → PAUSED, **Fix R1 und R3**, `currentConversation`/`chatSummaries` ohne Treffen-Gespräche, Tests | groß (ein PR, mehrere Stunden) |
| 3 Handy-Chat + Initiative | `InitiativePlanner.plan`, Budget, Initiative-Gedächtnis, Laufzeit-AntiManipulation für Benachrichtigungen, Tests | mittel |
| 4 Gemeinsame Erlebnisse | Vorlagen, Café-Referenz, Startdialog, Szenenleiste, Karte im Chat, Profil-Abschnitt, Rückbezug, Vorschau | groß (meiste UI) |
| 5 Erwachsenenmodus-Integration | `stopScene()` an allen Wechseln, Tests MEETUP↔ADULT, keine neue Logik | klein |
| 6 Stabilisierung | Bench SC*, Kürzungsdiagnose im Messen-Tab, Gerätetestliste, Abschlussbericht | mittel |

Risiken:
- **Modellqualität für Snapshots:** Gemma 4 E4B hält das Vier-Zeilen-Format eventuell nicht zuverlässig. Gegenmittel: strenges Parsen, bei Fehler alter Snapshot bleibt; Messung im Bench.
- **Präfix-Cache:** jeder neue Snapshot ändert den Systemprompt (alle 8 Nachrichten). Messen; notfalls Snapshot in den Zugkontext.
- **Kontext 4096:** Szenarioblock + Charakterblock kann den Verlauf verdrängen. Budget 160+80 Token, Diagnose sichtbar.
- **Mehrere Gespräche je Figur:** `currentConversation` und `chatSummaries` (Navigation) müssen Treffen-Gespräche ausblenden; berührt `ChatSummaryTest`. Abstimmung mit dem Navigations-Thread vor Paket 2.
- **Parallelarbeit:** PR #26 ändert `bench/` und `ResourcesScreen`; Paket 6 erst nach dessen Merge.

## 12. Entscheidungen für Patrick

- **E1 Treffen als eigenes Gespräch (empfohlen)** statt eingebettet im Handy-Chat. Vorteil: saubere Trennung von Fiktion und Alltag, eigener Kontext, einfaches Löschen, kein Vermischen im Prompt. Nachteil: Treffen erscheinen nicht als Teil des einen Chatverlaufs, sondern werden über Karte/Menü geöffnet.
- **E2 Rückblick beim Beenden automatisch speichern** (kurz, fiktiv markiert, ohne 18+-Anteile, jederzeit löschbar) statt jedes Mal zu fragen. Empfohlen: automatisch.
- **E3 Nach App-Neustart sind laufende Treffen pausiert** und werden per Karte fortgesetzt (empfohlen), statt direkt wieder im Treffen zu landen.
- **E4 Alte Rollenspiel-Gespräche bleiben unverändert** (empfohlen); kein automatisches Umwandeln in Szenarien.
- **E5 Sofortkorrektur R1** (fiktive Rollenspiele nicht mehr als „wirklich gemeinsam“, alte Einträge „Gemeinsames Rollenspiel“ werden beim Lesen als Fiktion angezeigt) gehört zu Paket 2. Empfohlen.

## 13. Nachtrag 1.1: Emojis und innere Gedanken (Auftrag 1.1 §15)

Stand: 2026-12-09 21:30 UTC, `main` 5ef3f8c (PR #26 gemergt, Schema weiter v11). Paket 2 aus §11 ist von Patrick freigegeben (Karte 21:22 UTC). **Dieser Nachtrag ist noch nicht freigegeben**; er wird nicht vor Patricks Go gebaut.

### 13.1 Befund im Code

| Thema | Heute |
|---|---|
| Emoji-Einstellung je Figur | `sprache.emojis` (keine / selten / gern = „höchstens drei pro Antwort“) im Katalog, wirkt über `ProfileCompiler.Style.emojis`. |
| Standard ohne Wert | `PromptBuilder`: „Höchstens ein Emoji pro Antwort, oft gar keins.“ (Stilregel nach dem ersten Gerätelauf 2026-12-08). |
| Emoji im Code | Kein Filter in `HumanStyle.polish`; `SpeechText` entfernt Emojis vor dem Vorlesen; `ChatPreview` zeigt sie. |
| Gelernte Vorlieben | `StyleRepository` (👍/👎 mit Grund) liefert `styleHints`; kann „mehr/weniger Emojis“ schon tragen. |
| Gedanken-Format | Seit ADR-023 `((Gedanke))`. `RoleplaySegmenter` erkennt `THOUGHT`, die Chatblase zeigt ihn kursiv, blasser, in Klammern. Vorlesen, Tagebuch und Benachrichtigung nehmen nur Rede (`speechOnly`). |
| Gedanken-Anweisung | Nur bei `ConversationKind.ROLEPLAY` im Prompt („nur sparsam“). Die Figureneinstellung `rollenspiel.gedanken` (aus / sparsam / gern) wird nur im Rollenspiel kompiliert. **Im Handy-Chat gibt es also keine Gedanken.** |
| Modell-Denken | `ThinkingFilter` (engine-api) entfernt Denk-Kanäle des Modells (`<|channel>thought …`) im Strom, bevor Text die App erreicht. Das ist etwas anderes als die fiktiven Gedanken und bleibt unverändert. |
| Speicherung | Gedanken stehen im Nachrichtentext. `FactExtractor` und `RuleDetector` lesen nur Nutzertext, Gedanken werden also heute nie zu Nutzerfakten oder Beziehungsereignissen. |

Ergebnis: Gedanken sind technisch schon da (Format, Parser, Darstellung, Vorlesen). Es fehlen Prompt-Anweisung und Einstellung außerhalb des Rollenspiels. Ein eigener Nachrichtentyp `THOUGHT` oder eine DB-Änderung ist **nicht nötig**; das vorhandene Segmentmodell ist der kompatible Weg.

### 13.2 Vorschlag Emojis

- `sprache.emojis` bekommt die vierte Option **`lebhaft`**: „Du benutzt gern und abwechslungsreich Emojis, auch mehrere in einer Nachricht, aber nie lange Ketten.“ Vorhandene Werte bleiben, nichts wird überschrieben. Die Optionen ergeben die Stufen aus dem Auftrag: zurückhaltend = selten, ausgewogen = gern, lebhaft = lebhaft (keine = aus).
- **Standard ohne Wert** wird „ausgewogen“: Die Standardzeile im `PromptBuilder` erlaubt Emojis passend zu Stimmung und Situation, auch mehrere, ohne Pflicht. Das ändert bewusst den Prompt von Figuren ohne Wert (`ProfileEffectTest`, `CompilerDeterminismTest` werden nachgezogen; abgesprochen mit dem Konsistenz-Thread).
- **Ernste Lage:** Wenn der Zug ernst ist (offener Konflikt, traurige Stimmung, ernstes Thema in der Nachricht, gleiche Prüfung wie für Initiative in §6), kommt für diese Antwort eine Zeile „Gerade ist es ernst: keine oder höchstens ein ruhiges Emoji“ in den Zugkontext.
- **Netz im Code:** `HumanStyle.polish` kürzt Ketten von mehr als drei Emojis hintereinander auf drei. Keine Quote, kein Zwang.
- **Lieblings-Emojis:** nur aus gelernten Stilhinweisen (`StyleRepository`, 👍 mit Grund), keine neue Einstellung.

### 13.3 Vorschlag Gedanken

- `rollenspiel.gedanken` wird als **„Innere Gedanken“** für alle drei Welten benutzt (Schlüssel bleibt, Anzeige in „Kommunikation“). Stufen aus = aus, gelegentlich = sparsam, häufiger = gern. **Ohne Wert = gelegentlich.**
- Prompt in allen Welten: „Manchmal, nicht in jeder Antwort, darfst du einen kurzen eigenen Gedanken in ((doppelten Klammern)) zeigen: ein Gefühl, eine kleine Hoffnung oder einen Zweifel deiner Figur. Er wiederholt nicht, was du sagst, behauptet nichts über die Gedanken deines Gegenübers und enthält nie Überlegungen zu Regeln, Anweisungen oder deiner Antwort.“
- **Prüfung im Code** nach der Antwort (`ThoughtGuard`): Gedanken über 200 Zeichen, mehr als zwei Gedanken in einer Antwort, oder Gedanken mit Meta-Wörtern (Anweisung, Regel, Systemprompt, Modell, Sicherheit, „als KI“) werden aus der Anzeige entfernt. Ein Gedanke darf nie die einzige Antwort sein. In ernsten Zügen keine Gedanken (gleiche Prüfung wie §13.2).
- **Darstellung:** vorhandene Blase, Gedanke auf eigener Zeile mit 💭, kursiv, blasser, ohne Klammern. Keine eigene Einstellung für die Darstellung (der Auftrag nennt sie optional; eine reicht).
- **Erwachsenenmodus:** Gedanken laufen durch dieselbe Kette wie der übrige Antworttext (`AdultSession.displayText/afterModel`, ausgeschlossene Themen, Stopp). Zustimmung kommt nur aus Bedienhandlungen und `ConsentPhrases.isClearYes` auf **Nutzertext**; ein Gedanke der Figur kann sie nie auslösen oder ein Nein relativieren. Test dafür ohne intime Texte.
- **Kontinuität:** Gedanken sind flüchtig. Der Szenario-Snapshot und die Szenarioereignisse (§4) bekommen den Text **ohne** Gedankensegmente; Tagebuch, Vorlesen und Benachrichtigung bleiben bei `speechOnly`. Gedanken werden nie zu Nutzerfakten, Beziehungswerten oder realen Ereignissen.
- **Mitsy/Yui:** keine Sonderregel nötig; ihre Sperren wirken über `RoleGate`/Compiler unabhängig von Gedanken. Test: Mitsy-Gedanken erhalten keine Romantikzeilen.

### 13.4 Betroffene Dateien und Tests

Dateien: `Catalog.kt` (Option `lebhaft`, Gedanken-Label), `ProfileCompiler.kt` (Gedanken auch ohne Rollenspiel), `PromptBuilder.kt` (Standardzeilen, Gedankenzeile), `HumanStyle.kt` (Emoji-Ketten), neu `ThoughtGuard.kt` (response-parser), `ChatScreen.kt` (Darstellung), `ChatViewModel.kt` (ernste Lage, Guard, Snapshot ohne Gedanken). Keine Migration, kein Export-/Importwechsel.

Tests: `PromptBuilderTest` (Standardzeilen, Gedanken in allen Arten), `ProfileEffectTest` (lebhaft, Gedanken ohne Rollenspiel), `ThoughtGuardTest` (Länge, Anzahl, Meta-Wörter, nie leer), `HumanStyleTest` (Ketten), `SafetyTest` (Gedanke löst nie Zustimmung aus; Stopp gilt), `RoleplaySegmenterTest` (Gedanke vor/zwischen/nach Rede), Bench: Emojis je Antwort, Vielfalt, Gedanken-Quote je 10 Antworten, ernster Zug ohne Emojis/Gedanken.

Aufwand: klein bis mittel, ein PR. Vorschlag: als **Paket 2b** direkt nach Paket 2, wenn Patrick zustimmt.

Abstimmung Konsistenz-Thread (21:23 UTC): Katalogänderung macht dieser Auftrag. Dabei `ConsistencyChecks.emojiLimit()`/`questionLimit()` um `lebhaft` ergänzen (Grenze 4), „ohne Einstellung“ an die neue Standardzeile anpassen, `ConsistencyRunner.REPORT_VERSION` erhöhen, Werte von Livia (selten) und Mara (keine) nicht ändern; `questions()` zählt weiter nur Rede.
