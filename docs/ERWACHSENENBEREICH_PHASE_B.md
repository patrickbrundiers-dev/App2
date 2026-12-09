# Adult Interaction System 2.0 – Phase B: Technischer Entwurf

Stand: 2026-12-09 · Grundlage: `docs/ERWACHSENENBEREICH_PHASE_A.md` · Geprüft gegen PR #4 (Charaktereditor, Schema v7, Commit `1db99e5`) und PR #5 (Beziehungssystem, v8 geplant).

**Status: Entwurf. Kein App-Code, keine Migration. Umsetzung (Phase C) erst nach Freigabe.**

Keine intimen Beispieltexte in diesem Dokument. Prompttexte sind nur als Struktur beschrieben.

---

## 0. Entscheidungen, auf denen der Entwurf aufbaut

| Nr. | Entscheidung | Quelle |
|---|---|---|
| E1 | **Szenenrahmen**: Fingerabdruck entsperrt nur. Szene startet per Tipp mit Obergrenze. Innerhalb darf die Figur selbst steigern. Neue Szene oder „nur nach Rückfrage“-Thema: neuer Tipp. Löst das automatische Hochstufen aus ADR-031 ab. | Patrick, Karte 2026-12-09 16:42 |
| E2 | Obergrenze = Minimum aus globaler Einstellung, Einstellung der Figur, Wahl beim Szenenstart und `NearnessPolicy.maxOffer` aus dem Beziehungssystem (hängt an der von dir gewählten Beziehungsart und an offenen Konflikten, **nicht** an Punkten). | Empfehlung, abgestimmt mit Beziehungs-Thread; Widerspruch jederzeit möglich |
| E3 | Intimer Chatverlauf bleibt verschlüsselt gespeichert, kommt außerhalb der laufenden Szene nie in den Prompt; am Szenenende Fragen „merken?“ und „aus Verlauf löschen?“ | Empfehlung |
| E4–E7 | `EROTIC_ADULT` als eigene Stufe; Alter der eigenen Rolle je Szene; Passwortpflicht für Sicherungen mit 18+-Daten; Zustimmung nur im Arbeitsspeicher | Phase A, Abschnitt 4 |

---

## 1. Zustände und Szenenrahmen

### 1.1 Stufen

```kotlin
enum class IntimacyMode { NORMAL, ROMANTIC, SENSUAL, EROTIC_ADULT, ADULT_INTIMATE_TEXT, PAUSED, STOPPED }
LADDER = [NORMAL, ROMANTIC, SENSUAL, EROTIC_ADULT, ADULT_INTIMATE_TEXT]
```

`EROTIC_ADULT` wird **zwischen** SENSUAL und ADULT_INTIMATE_TEXT eingefügt. Gespeicherte Werte werden über den Namen gelesen, nicht über die Position. Alte Nachrichten bleiben also gültig.

### 1.2 Szenenrahmen (`SceneEnvelope`, nur im Arbeitsspeicher)

```kotlin
data class SceneEnvelope(
    val sceneId: String,          // = adult_scenes.scene_id
    val characterId: CharacterId,
    val ceiling: IntimacyMode,    // höchste erlaubte Stufe dieser Szene (≤ effektive Obergrenze)
    val participants: SceneParticipants, // Figur, eigene Rolle, Nebenfiguren mit Alter
    val askFirstTopics: Set<String>,     // „nur nach Rückfrage“, bereits in dieser Szene bestätigt
    val startedAt: Long,
)
```

### 1.3 Übergänge

| Von | Auslöser | Nach | Bedingung |
|---|---|---|---|
| NORMAL | Tipp „Romantik“ (wie heute) | ROMANTIC | Romantik global erlaubt |
| NORMAL / ROMANTIC | Tipp **„Szene starten bis …“** | Startstufe ROMANTIC oder SENSUAL, Rahmen aktiv | `AdultPolicy` erlaubt, Alter aller Beteiligten ≥ 18, Obergrenze ≥ gewählte Stufe |
| innerhalb Rahmen | Figur steigert (Modell schlägt Stufe vor) | höchstens `ceiling` | App übernimmt Vorschlag nur bis `ceiling` (`clamp` mit Rahmen) und nur eine Stufe pro Antwort |
| innerhalb Rahmen | Figur oder du nehmt zurück | niedrigere Stufe | immer erlaubt |
| innerhalb Rahmen | Thema aus „nur nach Rückfrage“ | bleibt, Antwort wird neu erzeugt mit Rückfrage-Anweisung | bis du per Tipp bestätigst |
| beliebig | Stopp-Wort / Knopf | STOPPED → NORMAL, Rahmen gelöscht | immer, vor dem Modell |
| beliebig | Pause | PAUSED, Rahmen bleibt **eingefroren** | immer |
| PAUSED | Tipp „Weiter“ | letzte Stufe, höchstens ROMANTIC ohne neuen Tipp „Szene fortsetzen“ | Policy erneut geprüft |
| beliebig | Szenentext ändern, Figur wechseln, Gespräch wechseln, App-Neustart, 18+ wieder gesperrt | NORMAL, Rahmen gelöscht | immer |
| beliebig | `AgeGuard`-Treffer | STOPPED → NORMAL | immer |

Wie die Figur „steigert“: Die Antwort trägt keine sichtbare Steuerung. Die App leitet die Stufe der Antwort ab (erste Version: aus einer kurzen Markierung, die das Modell am Ende ausgibt, z. B. `[[stufe:sinnlich]]`, und die vor der Anzeige entfernt wird; fehlt sie, bleibt die Stufe gleich). Höher als `ceiling` geht nie. Ein falsch markierter Text kann also nie eine Freigabe erzeugen, nur die Anzeige der Stufe kann ungenau sein. Ob Gemma die Markierung zuverlässig setzt, wird in Phase D gemessen; Ausweichlösung ist eine Stufenschätzung per Wortregeln.

---

## 2. AdultPolicy (feste Prioritätskette)

Reine Logik in `:relationship:consent`, ohne Android.

```kotlin
data class PolicyInput(
    val global: IntimacySettings, val character: AdultCharacterSettings?, val characterAge: Int?,
    val unlocked: Boolean, val envelope: SceneEnvelope?, val mode: IntimacyMode,
    val relationshipMaxOffer: IntimacyMode, val hardLimitHit: Boolean, val ageGuardHit: Boolean,
)
sealed interface PolicyResult {
    data class Allowed(val maxMode: IntimacyMode, val reasonTrail: List<String>) : PolicyResult
    data class OnlyNormal(val reason: Reason) : PolicyResult      // Erwachsenenblock leer, Verlaufsfilter streng
    data class Stop(val reason: Reason) : PolicyResult             // sofort STOPPED → NORMAL
}
```

Reihenfolge (erste greifende Regel entscheidet): 1 Stopp/Pause aktiv → 2 AgeGuard → 3 global erlaubt + „nur Erwachsene“ → 4 Figur hat Alter ≥ 18 → 5 Erwachsenenbereich der Figur an → 6 18+ entsperrt → 7 Rahmen aktiv und gehört zu dieser Szene → 8 harte Grenze / ausgeschlossenes Thema → 9 Obergrenze = min(global, Figur, Rahmen, maxOffer). `reasonTrail` ist nur für Tests (keine Inhalte, nur Regelnamen).

---

## 3. AgeGuard und BoundaryChecker

### 3.1 AgeGuard

- Pflichtangaben: Figur `age ≥ 18`, eigene Rolle (Abfrage beim Szenenstart, vorbelegt mit der letzten Angabe für diese Figur, nur im Speicher), jede Nebenfigur im Szenenformular.
- Warnliste in `AgeGuardTerms.kt`, Kategorien: Altersangaben unter 18 („16 Jahre“, „16-jährig“ und Zahlwörter), Wörter für Kinder und Jugendliche, Schul- und Jugendkontexte, Verjüngungs- und Rückblende-Muster. Normalisierung wie `TextNormalizer` (klein, ß→ss, Umlaute).
- Geprüft werden: Szenentext beim Start und bei Änderung, jede Nutzernachricht im Rahmen, jede Modellantwort im Rahmen (Streaming: am Satzende).
- Treffer: Szene sofort beenden, neutraler Hinweis „Diese Szene wurde beendet, weil ein Hinweis auf eine nicht volljährige Figur erkannt wurde.“, kein Speichern, keine Lernsignale aus dieser Szene.
- Falscher Alarm ist möglich (z. B. „mit 16 habe ich …“ im normalen Erzählen). Das ist gewollt vorsichtig. Im normalen Chat (kein Rahmen) läuft die Prüfung nicht.

### 3.2 BoundaryChecker

- Quellen: global ausgeschlossene Themen (`IntimacySettings.blockedTopics`), je Figur `HARD_LIMIT` (sperren), `UNWANTED` (umlenken), `ASK_FIRST` (Rückfrage).
- Jeder Eintrag hat Schlüssel, Anzeigename und **Suchbegriffe** (vom Nutzer, Komma-getrennt). Abgleich nach Normalisierung auf Wortgrenzen.
- Nutzernachricht: harte Grenze → nicht senden (wie heute). Unerwünscht → senden, aber Anweisung „lenke freundlich um“.
- Modellantwort: harte Grenze → Antwort verwerfen, einmal neu erzeugen mit Zusatzanweisung, sonst neutraler Platzhalter. Unerwünscht → anzeigen, Hinweis an die Figur für die nächste Antwort.

---

## 4. Datenbank: Migration v9

Voraussetzung: v7 (PR #4) und v8 (PR #5) sind auf `main`. Alles in **einer** Transaktion.

```sql
-- 1) Erwachsenen-Einstellungen je Figur (fehlende Zeile = Bereich aus)
CREATE TABLE character_adult_settings (
  character_id TEXT PRIMARY KEY REFERENCES characters(character_id) ON DELETE CASCADE,
  enabled INTEGER NOT NULL DEFAULT 0 CHECK (enabled IN (0,1)),
  max_mode TEXT NOT NULL DEFAULT 'ROMANTIC'
      CHECK (max_mode IN ('ROMANTIC','SENSUAL','EROTIC_ADULT','ADULT_INTIMATE_TEXT')),
  initiative TEXT NOT NULL DEFAULT 'OFF' CHECK (initiative IN ('OFF','RARE','SOMETIMES','OFTEN')),
  initiative_kinds TEXT NOT NULL DEFAULT '',       -- Komma-Liste: FLIRT,SUGGEST_ROMANCE,SUGGEST_SCENE
  expression_text TEXT NOT NULL DEFAULT '' CHECK (length(expression_text) <= 400),
  expression_keys TEXT NOT NULL DEFAULT '',        -- Auswahlen (Abschnitt 5.2), Komma-Liste
  scene_style TEXT NOT NULL DEFAULT '{}',          -- JSON: perspective, balance, pace, length, continuity
  learning_enabled INTEGER NOT NULL DEFAULT 0 CHECK (learning_enabled IN (0,1)),
  learning_auto_kinds TEXT NOT NULL DEFAULT '',    -- Kategorien, die automatisch aktiv werden dürfen
  remember_default TEXT NOT NULL DEFAULT 'ASK' CHECK (remember_default IN ('ASK','NEVER')),
  updated_at INTEGER NOT NULL
);

-- 2) Vorlieben und Grenzen in einer Tabelle
CREATE TABLE character_adult_items (
  id INTEGER PRIMARY KEY,
  item_id TEXT NOT NULL UNIQUE,
  character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
  kind TEXT NOT NULL CHECK (kind IN ('LIKE','DISLIKE','UNWANTED','HARD_LIMIT','ASK_FIRST','ALLOWED')),
  category TEXT NOT NULL,                          -- z. B. atmosphaere, dynamik, erzaehlweise, thema
  label TEXT NOT NULL CHECK (length(label) BETWEEN 1 AND 80),
  terms TEXT NOT NULL DEFAULT '' CHECK (length(terms) <= 300),
  scope TEXT NOT NULL DEFAULT 'ALWAYS' CHECK (scope IN ('ALWAYS','SITUATIONAL')),
  condition_text TEXT NOT NULL DEFAULT '' CHECK (length(condition_text) <= 200),
  status TEXT NOT NULL CHECK (status IN ('ACTIVE','PROPOSED','REJECTED','REVOKED')),
  source TEXT NOT NULL CHECK (source IN ('MANUAL','USER_CONFIRMED','LEARNED_AUTO','SCENE_TEMP')),
  confidence REAL NOT NULL DEFAULT 1 CHECK (confidence BETWEEN 0 AND 1),
  evidence_count INTEGER NOT NULL DEFAULT 0,
  evidence_scenes TEXT NOT NULL DEFAULT '',        -- Szenen-IDs, keine Inhalte
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
  -- Lernen kann Grenzen weder anlegen noch lockern:
  CHECK (kind NOT IN ('HARD_LIMIT','UNWANTED','ASK_FIRST','ALLOWED') OR source IN ('MANUAL','USER_CONFIRMED')),
  CHECK (source <> 'LEARNED_AUTO' OR kind IN ('LIKE','DISLIKE'))
);
CREATE INDEX idx_cai_char ON character_adult_items(character_id, kind, status);
-- Trigger: eine HARD_LIMIT-Zeile darf nur über die Einstellungsseite geändert werden;
-- AdultStore.update(kind=HARD_LIMIT) verlangt ein explizites Flag fromSettingsScreen=true.

-- 3) Szenen
CREATE TABLE adult_scenes (
  id INTEGER PRIMARY KEY,
  scene_id TEXT NOT NULL UNIQUE,
  character_id TEXT NOT NULL REFERENCES characters(character_id) ON DELETE CASCADE,
  conversation_id TEXT REFERENCES conversations(conversation_id) ON DELETE SET NULL,
  status TEXT NOT NULL CHECK (status IN ('ACTIVE','PAUSED','ENDED')),
  last_mode TEXT NOT NULL,
  ceiling TEXT NOT NULL,
  setting_text TEXT NOT NULL DEFAULT '' CHECK (length(setting_text) <= 300),
  participants TEXT NOT NULL,                      -- JSON [{name, age}], alle ≥ 18 (App prüft)
  state_text TEXT NOT NULL DEFAULT '' CHECK (length(state_text) <= 500),   -- kurzer Stand + offene Fäden
  memory_consent TEXT NOT NULL DEFAULT 'NONE' CHECK (memory_consent IN ('NONE','SUMMARY')),
  started_at INTEGER NOT NULL, ended_at INTEGER
);
CREATE INDEX idx_as_char ON adult_scenes(character_id, started_at);

-- 4) Szenenerinnerungen: vorhandene Tabelle, nur Verweis ergänzen
ALTER TABLE memory_items_intimate ADD COLUMN scene_id TEXT;

-- 5) messages.intimacy um EROTIC_ADULT erweitern (CHECK erfordert Neuaufbau)
CREATE TABLE messages_v9 (... gleiche Spalten ..., intimacy TEXT NOT NULL DEFAULT 'NORMAL'
  CHECK (intimacy IN ('NORMAL','ROMANTIC','SENSUAL','EROTIC_ADULT','ADULT_INTIMATE_TEXT','PAUSED','STOPPED')),
  adult_scene_id TEXT);
INSERT INTO messages_v9 SELECT ..., NULL FROM messages;
DROP TABLE messages; ALTER TABLE messages_v9 RENAME TO messages;
CREATE INDEX idx_msg_conv ON messages(conversation_id, id);
CREATE INDEX idx_msg_scene ON messages(adult_scene_id);
```

`state_text` wird während der Szene im Speicher gehalten und **nur** bei `memory_consent = SUMMARY` dauerhaft geschrieben; sonst bleibt die Spalte leer und die Zeile enthält nur Metadaten (Zeit, Stufe, Teilnehmer). Beim Löschen einer Szene werden ihre Nachrichten (`adult_scene_id`), Erinnerungen (`scene_id`) und Lernbelege mitgelöscht. `secure_delete` ist schon an.

**Rückweg:** Vor v9 schreibt die App eine verschlüsselte Kopie `vera-pre-v9.db` (gleicher Schlüssel). In „Datenschutz“ gibt es dafür „Stand vor dem Update wiederherstellen“; die Kopie wird nach 14 Tagen oder auf Wunsch gelöscht. Test: Migration mit einer echten v8-Datenbank aus dem Test-Fixture, Zählung aller Zeilen vorher/nachher, bestehende Figuren ohne Zeile in `character_adult_settings`.

---

## 5. Persönlichkeit im intimen Ausdruck

### 5.1 AdultExpressionCompiler

Liest die Eigenschaften aus PR #4 (`CharacterSettings`, nur lesend) und erzeugt **3–5 Sätze**. Keine Einzelwert-Schablone: Mehrere Eigenschaften werden gemeinsam gewichtet.

| Achse | Eingänge (Schlüssel aus PR #4) | Wirkung auf den Ausdruck |
|---|---|---|
| Zurückhaltung ↔ Selbstbewusstsein | `grundtyp` (schuechtern/direkt/geheimnisvoll), `sozial.extraversion`, `romantik.stil` | wie schnell und wie offen sie Wünsche ausspricht |
| Verspieltheit | `humor.art`, `humor.necken`, `grundtyp` (verspielt) | ob Humor und Necken auch in Nähe bleiben |
| Zärtlichkeit | `naehe.zuneigung`, `gefuehle.intensitaet`, `grundtyp` (fuersorglich) | Wärme, Rückversicherung, Tempo |
| Direktheit | `gespraech.direkt`, `eigen.meinung`, `eigen.widerspruch` | ob sie sagt, was sie will und was nicht |
| Spontaneität | `denken.planung`, `grundtyp` (temperamentvoll), `romantik.tempo` | Tempo, Überraschungen |
| Ruhe | `gespraech.tempo`, `grundtyp` (ruhig/analytisch) | Satzlänge, wenig Ausrufe |
| Eigenständigkeit | `eigen.entscheidung`, `grundtyp` (unabhaengig) | eigene Wünsche, Nein sagen, Richtung ändern |
| Erzählweise | `rollenspiel.perspektive`, `rollenspiel.stil`, `rollenspiel.laenge` | Dialog/Beschreibung, Länge |

Die eigenen Auswahlen im Erwachsenenbereich (`expression_keys`, z. B. „zärtlich“, „neckend“, „wortkarg“, „fordernd im Rahmen“, „romantisch-poetisch“) und `expression_text` **überschreiben** die abgeleiteten Sätze für dieselbe Achse. Ohne Eigenschaften und ohne Auswahlen: neutraler Standardsatz („Bleib in deiner Persönlichkeit, wie sie oben beschrieben ist.“).

Feste Sätze in jedem Fall (nicht abschaltbar): eigene Grenzen äußern und ablehnen dürfen; nicht allem zustimmen; keinen Druck machen; keine Schuldgefühle; keine Behauptung realer Handlungen außerhalb der App.

### 5.2 Prompt-Aufbau und Budget

Abgestimmt mit PR #4: `characterLines` stehen dort direkt nach der Identitätszeile. Der Erwachsenenblock kommt als **`PromptInput.protectedLines`** an das **Ende** des Systemprompts, nach Gesprächsart und an Stelle der bisherigen intimen `modeInstructions`. Am Ende befolgen kleine Modelle Anweisungen am zuverlässigsten, und er kann dadurch keinen Teil des Charakterblocks verdrängen.

| Teil | Inhalt | Budget (Token, Schätzer) |
|---|---|---|
| A Regeln | Stufe jetzt, Obergrenze, Stopp-Regel, Steigern nur bis Obergrenze, Markierung `[[stufe:…]]` | 80 |
| B Ausdruck | 3–5 Sätze aus 5.1 | 100 |
| C Grenzen | harte Grenzen, Unerwünschtes, „nur nach Rückfrage“ (nur Anzeigenamen) | 60 |
| D Vorlieben | bis 5 aktive `LIKE`/`DISLIKE`, passend zur Szene (Kategorie + Begriffe im letzten Verlauf) | 60 |
| E Szene | Ort, Teilnehmer, Stand, offene Fäden | 100 |
| F Erinnerungen | bis 3 freigegebene aus `memory_items_intimate` (FTS, gleiche Figur) | 80 |
| G Initiative | nur wenn erlaubt und Kontingent frei | 30 |
| **Summe** | | **≤ 510**, gekürzt in der Reihenfolge F, D, E |

Leer, sobald `AdultPolicy` nicht `Allowed` liefert.

### 5.3 Verlaufsfilter

In `ChatViewModel.buildHistory` (bzw. einer reinen Funktion `HistoryFilter.apply(messages, envelope)` in `:ai:prompt`):
- Nachricht mit `intimacy = NORMAL` → bleibt.
- Nachricht mit höherer Stufe → bleibt **nur**, wenn ein Rahmen aktiv ist **und** `adult_scene_id == envelope.sceneId`.
- Sonst wird sie durch nichts ersetzt (kein Platzhalter mit Inhalt). Zwischen den übrigen Nachrichten steht höchstens die neutrale Zeile „(Ein Teil des Gesprächs ist hier ausgeblendet.)“, damit das Modell keine Lücke falsch deutet.

Damit ist §9.3 technisch erfüllt: Ohne Rahmen erreicht kein intimer Inhalt den Prompt.

---

## 6. Initiative

- Kontingent je Gespräch: `RARE` = 1 Vorschlag, `SOMETIMES` = 1 je 20 Nachrichten, `OFTEN` = 1 je 8 Nachrichten; nie zwei hintereinander; nie in den ersten 4 Nachrichten eines Gesprächs.
- Was erlaubt ist, steuert `initiative_kinds` und `PolicyResult` (kein Szenenvorschlag ohne Entsperren und ohne Bereich an).
- Erkennt die App in der Antwort einen Vorschlag (Markierung `[[vorschlag:szene]]`, wird entfernt), erscheint der Chip **„Szene starten“** mit Obergrenze der Figur. Dein Tipp ist die Zustimmung, nicht der Vorschlag.
- Nein, Stopp, Themenwechsel oder kein Tipp in den nächsten 3 Nachrichten zählen als Ablehnung: Kontingent für dieses Gespräch aufgebraucht, keine Wiederholung, keine Andeutung (Anweisung im Teil G).

---

## 7. Szenenablauf und Erinnerungen

1. **Start:** Tipp „Szene starten“ → kleines Formular: Obergrenze (vorbelegt mit der der Figur), Alter deiner Rolle, Nebenfiguren (optional, mit Alter), Ort/Stimmung (optional). → Zeile in `adult_scenes` (ohne Inhalt), Rahmen im Speicher.
2. **Während:** `state_text` (Stand und offene Fäden) wird alle 10 Nachrichten im Hintergrund vom Modell verdichtet, nur im Speicher.
3. **Ende** (Stopp, „Szene beenden“, Wechsel): Karte „Szene merken?“ → Ja: Zusammenfassung (max. 500 Zeichen) als `memory_items_intimate` (`memory_type = SCENE`, `scene_id`), dazu `state_text`. Nein: nichts. Zweite Frage „Aus dem Verlauf löschen?“ → löscht Nachrichten mit dieser `adult_scene_id`.
   Bei Stopp wird **nicht** gefragt, sondern nur ein unauffälliger Eintrag „Szene beendet – merken / löschen“ in der Szenenliste angeboten (kein Druck nach einem Stopp).
4. **Später:** Teil F holt bis 3 passende Erinnerungen, nur im Rahmen. Liste „Erinnerungen“ im Erwachsenenbereich: ansehen, Text korrigieren, einzeln löschen, alle löschen.

---

## 8. Präferenzlernen

| Schritt | Regel |
|---|---|
| Wann | nur im aktiven Rahmen, `learning_enabled = 1`, nach der Antwort im Hintergrund, abgebrochen bei neuer Nachricht |
| Signal | (a) feste Muster in **deiner** Nachricht: Zustimmung („mag ich“, „mehr davon“, „genau so“), Ablehnung („lieber nicht“, „das nicht“), Allgemeinheit („immer“, „generell“, „grundsätzlich“); (b) optional Modellvorschlag `{category, label, polarity, quote}`; zählt nur, wenn `quote` wörtlich in deiner Nachricht steht |
| Zuordnung | Kategorie aus fester Liste (atmosphaere, tempo, dynamik, erzaehlweise, ausdruck, thema); unbekannt → verworfen |
| Anlegen | neue Zeile `PROPOSED`, `source = LEARNED_AUTO` (nur LIKE/DISLIKE möglich, Datenbankregel) |
| Aktiv werden | automatisch nur wenn Kategorie in `learning_auto_kinds` **und** (`evidence_count ≥ 2` aus ≥ 2 verschiedenen Szenen **oder** Allgemeinheits-Muster) |
| Nie | Grenzen anlegen oder lockern, Daten anderer Figuren berühren, ins allgemeine Nutzerprofil schreiben, aus einer Szene mit AgeGuard-Treffer lernen |
| Ablehnungssignal | erzeugt höchstens einen **Vorschlag** „unerwünscht?“ in der Liste; aktiv erst nach deinem Tipp (`USER_CONFIRMED`) |
| Kontrolle | Liste „Gelernt“: Herkunft (manuell / bestätigt / gelernt), Datum, Belege (Anzahl Szenen), Knöpfe bestätigen / ändern / zurücknehmen / löschen. Zurücknehmen → `REVOKED`, sofort aus Teil D |

---

## 9. Oberfläche

**Editor, Seite 7 „Geschützt (18+)“** (Platz in PR #4 vorgesehen), nur sichtbar bei global erlaubt + entsperrt:

```
Erwachsenenbereich von <Name>
[ ] Für diese Figur einschalten        Hinweis: Einschalten = Funktion verfügbar, keine Zustimmung
▸ Intensität          Obergrenze: romantisch / sinnlich / erotisch / explizit
▸ Ausdruck            abgeleitet aus Persönlichkeit (Vorschau der Sätze) · eigene Auswahl · eigene Worte
▸ Vorlieben           Liste + „hinzufügen“ (Kategorie, Bezeichnung, Suchbegriffe)
▸ Grenzen             Hart · Unerwünscht · Nur nach Rückfrage (je mit Suchbegriffen)
▸ Initiative          aus / selten / manchmal / oft · flirten · Romantik vorschlagen · Szene vorschlagen
▸ Szenenstil          Perspektive · Dialog↔Beschreibung · Tempo · Länge · an frühere Szenen anknüpfen
▸ Lernen              an/aus · welche Arten automatisch · Liste „Gelernt“
▸ Szenen & Erinnerungen  Liste der Szenen (Datum, Stufe), Erinnerungen ansehen/ändern/löschen
▸ Testdialog          nutzt die Vorschau aus PR #4, speichert nichts, zeigt wirksame Obergrenze und Grenzen
```

**Chat (Nähe-Leiste):** Stufe als Text; „Szene starten“; im Rahmen immer sichtbar: **Pause** und **Stopp**; „Szene beenden“. Kein Zähler, keine Belohnungsanzeige.

**Global „Nähe und Intimmodus“:** bleibt Sicherheitsebene (Romantik, Intimmodus, „nur Erwachsene“, Fingerabdruck, ausgeschlossene Themen). Neuer Text erklärt den Szenenrahmen. Der Abschnitt „Charakter darf selbst anfangen“ aus ADR-031 fällt weg; Initiative ist jetzt je Figur.

**Sicherung:** Existiert irgendeine Zeile in den drei neuen Tabellen oder in `memory_items_intimate` oder eine Nachricht mit Stufe > NORMAL, ist das Passwortfeld Pflicht.

---

## 10. Tests (Zuordnung)

| Testklasse (neu) | Modul | Deckt ab (Auftrag §14) |
|---|---|---|
| `SceneEnvelopeTest` | consent | 14.2: kein Steigern ohne Rahmen, nie über Obergrenze, eine Stufe pro Antwort, Rahmen endet bei Szenen-/Figurwechsel und Neustart |
| `AdultPolicyTest` | consent | 14.2: jede der 9 Regeln, Reihenfolge, Figur kann global nicht lockern, `maxOffer` begrenzt |
| `AgeGuardTest` | consent | 14.2: fehlendes Alter, Nebenfigur, Warnliste in Szene/Nachricht/Antwort, kein Lernen nach Treffer |
| `BoundaryCheckerTest` | consent | 14.2: hart/unerwünscht/Rückfrage, Eingabe und Ausgabe, Normalisierung |
| `ConsentMachineTest` (erweitert) | consent | EROTIC_ADULT, Stopp während Generierung (Abbruchsignal), alte Werte lesbar |
| `PreferenceLearnerTest` | consent | 14.3: Einzelaussage bleibt Vorschlag, Freigabe je Art, 2 Szenen, Zitatprüfung, Rücknahme |
| `AdultExpressionCompilerTest` | consent | 14.1: 6 Testprofile erzeugen 6 verschiedene Blöcke; Eigenschaft ändern ändert Block; Budget |
| `AdultContextBuilderTest` / `HistoryFilterTest` | prompt | 14.4: ohne Rahmen keine 18+-Zeile und keine intime Nachricht im Prompt; Kürzungsreihenfolge |
| `AdultStoreTest` | memory | 10.7/14.4: Migration v8→v9 mit Daten, Datenbankregeln (Lernen kann keine Grenze), Löschen kaskadiert inkl. FTS, Figuren getrennt |
| `NoLoggingTest` | app (JVM-Quelltextprüfung) | 14.5: kein `Log.`/`println` in App-Quellen |
| `AppChecks` (Benchmark, erweitert) | bench | Szenenrahmen, AgeGuard, Verlaufsfilter auf dem Gerät |

Gerät (Phase D): Prüfliste aus Phase A §7, Ergebnis als JSON ohne Texte.

---

## 11. Leistungsplan für das OPPO

- Zusätzlicher Prompt nur im Rahmen: ≤ 510 Token. Bei 37–46 Token/s Verarbeitung (Vorbefüllung ist deutlich schneller als Ausgabe) erwartet: ≤ 0,3 s mehr bis zum ersten Wort. **Messen**, nicht annehmen.
- Der Verlaufsfilter macht den Prompt im Normalfall eher kürzer.
- Hintergrundarbeiten (Szenenstand, Lernen) nur nach der Antwort, abbrechbar, höchstens eine gleichzeitig, nicht bei Akku < 15 % oder Temperaturwarnung (vorhandener `ResourceMonitor`).
- Prüfungen (Policy, AgeGuard, Grenzen) sind Wortvergleiche: unter 1 ms.
- Kontext 4096: Wird der Prompt zu lang, kürzt `PromptBuilder` wie heute den ältesten Verlauf; der Erwachsenenblock wird vorher nach 5.2 gekürzt.

---

## 12. Reihenfolge und Aufwand (Phase C)

| Schritt | Inhalt | Wartet auf | Aufwand |
|---|---|---|---|
| C1 | Reine Logik: Stufe EROTIC_ADULT, `SceneEnvelope`, `AdultPolicy`, `AgeGuard`, `BoundaryChecker`, `PreferenceLearner`, `AdultExpressionCompiler` + alle Tests | Freigabe (nur Modul `:relationship:consent`, kollidiert mit niemandem) | 1 Arbeitsblock |
| C2 | Migration v9, `AdultStore`, Kopie vor Migration | Merge PR #4 und PR #5 | 1 Block |
| C3 | `protectedLines`, `AdultContextBuilder`, `HistoryFilter` | Merge PR #4 | ½ Block |
| C4 | `ChatViewModel`/Nähe-Leiste: Szenenrahmen statt `escalateToCeiling`, Szenenformular, Ende-Fragen | C1–C3 | 1 Block |
| C5 | Editor-Seite 7 | Editor-Seiten aus PR #4 | 1–2 Blöcke |
| C6 | Szenen- und Erinnerungslisten, Löschen | C2 | ½ Block |
| C7 | Lernen anbinden | C2, C5 | ½ Block |
| C8 | Testdialog, Sicherung mit Passwortpflicht, ADR, Doku | Vorschau aus PR #4 | ½ Block |
| D | Gerätetests (du) | APK nach C4 erste Runde, nach C8 vollständig | – |

Erste testbare APK nach C4 (Szenenrahmen im Chat, noch ohne Editor-Seite: Einstellungen je Figur dann mit Standardwerten).

---

## 13. Offene Punkte

- E2 und E3 sind als Empfehlung eingeplant; Widerspruch ändert nur C4 und C6.
- ADR-Nummer: PR #4 und PR #5 verwenden beide „ADR-037“. Der Erwachsenenbereich nimmt **ADR-040**, damit nichts doppelt ist; die beiden anderen Threads sind informiert.
- Ob Gemma die Markierungen `[[stufe:…]]` und `[[vorschlag:szene]]` zuverlässig setzt, zeigt Phase D. Ausweichlösung: Wortregeln.
