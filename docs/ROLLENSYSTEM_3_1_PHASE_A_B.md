# Rollen- und Beziehungssystem 3.1 – Phase A (Audit) und Phase B (Konzept)

Stand: 2026-12-09, main `60d677d` (Schema v9). Auftrag: `docs/briefs/VERA_Relationship_Adult_Role_System_3_1_Auftrag.md`.
Baut auf Beziehungssystem 2.0 (ADR-037/041–044), Charakter-Zentrale 3.0 (ADR-038) und Erwachsenenbereich (ADR-040) auf. Es wird nichts parallel gebaut.

## Kurzfassung

- Heute gibt es **keine soziale Rolle** je Figur. Es gibt nur die Beziehungsart (Freundschaft, Romantik, Paar), Phase und Werte aus Beziehung 2.0 sowie Freitext („Beruf“, „Wie ihr euch kennt“).
- Heute gibt es **keine Familienprüfung**. Eine Figur, deren Vorgeschichte oder Szenentext „Stiefschwester“ sagt, wird vom Erwachsenenbereich nicht erkannt. Der Altersschutz (`AgeGuard`) prüft nur Alter, Kind-, Jugend- und Schulwörter. **Das ist die wichtigste Lücke und wird zuerst geschlossen (Schritt C1).**
- Vorschlag: ein neues Paket `de.vera.relationship.roles` im reinen Kotlin-Modul `:relationship:consent` (Katalog, Einstufung, Familiengraph, Eignungsprüfung), eine Tabelle für Beziehungskanten zwischen allen Figuren, eine für eigene Rollen (Schema v10), ein neuer Bereich „Beziehung & Rolle“ in der Charakter-Zentrale.
- Die Eignung wird **bei jeder Antwort neu berechnet**, im Code, vor dem Prompt. Gespeicherte Werte gelten nie als Freigabe.

---

# Phase A – Bestandsaufnahme

## A1 Was es schon gibt

| Bereich | Wo | Stand |
|---|---|---|
| Figur | `characters` (v1/v5/v7) | Name, Beschreibung, Anrede, Alter (`CHECK age IS NULL OR age >= 18`), Aussehen, Herkunft, Beruf, Hobbys, Vorgeschichte („Wie ihr euch kennt“) als Freitext |
| Beziehung zur Nutzerfigur | `relationship_profiles`, `relationship_dimensions`, `relationship_events` … (v8) | Je Figur **und** `branch_id` (Storyline, heute immer `''`). Beziehungsart FRIENDSHIP/ROMANCE/COUPLE, 6 Phasen, Dimensionen (Vertrautheit, Vertrauen, Nähe …), Konflikte, Ereignisse mit Bestätigung, Timeline |
| Nähe-Obergrenze | `NearnessPolicy.maxOffer` (Phases.kt) | Hängt an Beziehungsart, Phase und Konflikten |
| Erwachsenenbereich | `:relationship:consent` (`AdultPolicy`, `ConsentMachine`, `AgeGuard`), `AdultSession`, `AdultStore`, v9 | Feste Prüfkette mit 9 Schritten, Szenenrahmen mit Teilnehmern und Alter, Stopp/Pause, Zustimmung nie gespeichert, getrennte intime Erinnerungen |
| Prompt | `ProfileCompiler` (Budget 400), `RelationshipContext` (Budget 250), `AdultContextBuilder` (`protectedLines`) | Persönlichkeit, Beziehungsrahmen, 18+-Block nur bei `Allowed` |
| Oberfläche | Charakter-Zentrale (`Catalog.kt` Group/Area), `RelationshipView.kt`, `AdultSettingsPage.kt` | Beziehung wird angezeigt, 18+-Karte je Figur |
| Mehrere Figuren | – | Jeder Chat hat genau eine Figur. Beziehungen zwischen Figuren gibt es nicht. Szenen kennen nur „Figur“ und „Ich“ |

## A2 Gap-Matrix

| Anforderung (Auftrag) | Ist | Lücke | Schritt |
|---|---|---|---|
| §2 Rollen-Katalog, 8 Kategorien, Suche | fehlt | ganz | C2 |
| §3 Rollen-Metadaten (Familie, Beruf, Eignung) | fehlt | ganz | C1 |
| §3/§9.4 Familien technisch aus 18+ | **fehlt** | `AdultPolicy` kennt keine Rolle; `AgeGuard` kennt keine Familienwörter | **C1** |
| Schul-/Kinderrollen nie 18+ | teilweise | `AgeGuard` stoppt Wörter wie „Schüler“ im Szenentext, aber nicht in Vorgeschichte oder Rolle | C1 |
| §4 eigene Rollen, nicht umgehbar | fehlt | ganz | C1 (Logik), C3 (UI) |
| §5 Beziehungsprofil je Figur | teilweise | Werte und Phase da, Rolle, Kontakthäufigkeit, Kommunikationsstil, Grenzen je Beziehung fehlen | C2, C3 |
| §6 Beziehungsnetz, asymmetrisch, Familiengraph | fehlt | ganz | C4 |
| §7 Ereignisse | da (v8) | Bezug zu einer Kante / zweiten Figur fehlt | C5 |
| §8 Rolle als Kontext, Persönlichkeit bleibt | teilweise | Rollenzeile im Prompt fehlt | C6 |
| §9 18+ je Figur | da (v9) | Verfügbarkeit nach Rolle fehlt, Karte wird bei Familienrolle nicht ausgeblendet | C1, C7 |
| §9.3 Zustimmung, Stopp, Neustart | da | – | – |
| §11 Storylines | vorbereitet (`branch_id`) | Verwaltung fehlt | später (siehe B9) |
| §13 Löschen, Export | Löschen per `ON DELETE CASCADE`, Sicherung kopiert ganze DB | neue Tabellen müssen mitlöschen | C2 |

## A3 Risiken im Bestand

1. **Freitext umgeht alles.** „Wie ihr euch kennt: sie ist meine Stiefmutter“ landet heute im Prompt, und der 18+-Bereich bleibt verfügbar.
2. **Szenentext.** „Ort, Rollen, Ausgangslage“ wird nur auf Alters- und Schulwörter geprüft.
3. **Romantik ohne 18+.** Auch die normale Romantikstufe (`NearnessPolicy`) kennt keine Familie.

---

# Phase B – Konzept

## B1 Rollen-Taxonomie

Jede Rolle hat eine **Eignungsklasse**. Sie bestimmt, was technisch möglich ist:

| Klasse | Romantik | 18+ | Beispiele |
|---|---|---|---|
| `FAMILY` | nie | nie | alle aus §2.2, auch Stief-, Schwieger-, Adoptiv-, Pflege-, Halb-, Paten-Rollen |
| `MINOR_CONTEXT` | nie | nie | Mitschüler/in, Klassenkamerad/in, Schulfreund/in, Kindheitsfreund/in, Lehrer/in, ehemalige Lehrkraft |
| `UNCLEAR` | nie | nie | eigene Rolle, die die Prüfung nicht eindeutig einordnen kann; keine Rolle gewählt |
| `POWER_REVIEW` | ja | nur mit Bestätigung „außerhalb des Berufs, auf Augenhöhe“ je Beziehung | Chef/in, Vorgesetzte/r, Teamleitung, Ausbilder/in, Auszubildende/r, Praktikant/in, Vermieter/in, Hausverwaltung, Ärztin/Arzt, Therapeut/in, Berater/in, Anwalt/Anwältin, Polizist/in, Dozent/in, Tutor/in, Mentor/in, Trainer/in, Königin/König, Anführer/in, Auftraggeber/in |
| `ELIGIBLE` | ja | grundsätzlich prüfbar | Nachbarin, Mitbewohnerin, Kollegin, Bekannte, Freundin, Kommilitonin, Partnerin, Ex-Partnerin, Kellnerin, Reisepartnerin, Rivalin … |

Warum die Schul- und Kinderrollen gesperrt sind: Sie legen Minderjährigkeit nahe, auch wenn das eingetragene Alter 18+ ist. Wer eine erwachsene Freundschaft von früher möchte, nimmt „langjährige Freundin“ oder „Studienfreundin“. Lehrer/in ist gesperrt, weil die Rolle eine Schülerbeziehung zur Nutzerfigur unterstellt; Dozent/in an einer Hochschule ist `POWER_REVIEW`.

Alle Rollen aus §2.1–§2.8 kommen als feste Katalogeinträge mit stabiler ID (`role.nachbarin`), weiblicher und männlicher Bezeichnung, Kategorie, Kurzbeschreibung, Standard-Distanz, Standard-Kommunikationsstil und Standard-Grenzen. Der Katalog liegt im Code (nicht in der DB), damit niemand die Klasse eines festen Eintrags ändern kann. Suche läuft über Name, beide Geschlechtsformen und Synonyme, normalisiert wie `TextMatch`.

## B2 Einstufung (auch für eigene Rollen und Freitext)

`RoleClassifier.classify(text)` prüft Name, Synonyme, Beschreibung, Vorgeschichte und Kategorie. Ergebnis ist immer die **strengste** gefundene Klasse:

1. Familienwörter, auch als Wortende in Zusammensetzungen (`*schwester`, `*bruder`, `*mutter`, `*vater`, `*tochter`, `*sohn`, `stief*`, `schwieger*`, `adoptiv*`, `pflege(mutter|vater|kind|eltern|familie…)`, `halb(schwester|bruder)`, Oma, Opa, Tante, Onkel, Cousin(e), Nichte, Neffe, Enkel, Geschwister, Eltern, Verwandte, Pate/Patin, Mama, Papa, Mami, Papi, Daddy, Mommy, englische Wörter) → `FAMILY`. Ausnahmen nur für feste Berufswörter wie „Krankenschwester“ (→ Pflegekraft, `ELIGIBLE`).
2. Schul- und Kindwörter (Liste aus `AgeGuard` plus Klasse, Mitschüler, Lehrer, Schulfreund, Kindheit) → `MINOR_CONTEXT`.
3. Berufswörter mit Machtgefälle → `POWER_REVIEW`.
4. Eindeutiger Katalogtreffer → dessen Klasse.
5. Sonst → `UNCLEAR`.

Regeln für eigene Rollen (§4):
- Der Haken „Familienrolle“ kann vom Nutzer **gesetzt**, aber nicht gegen die Prüfung **entfernt** werden.
- Die Kategorie „Familie“ macht jede eigene Rolle zur Familienrolle.
- `UNCLEAR` bleibt gesperrt. Es gibt keinen Schalter zum Freigeben. Abhilfe: eine Katalogrolle wählen oder den Text eindeutig formulieren.
- Gespeichert wird die Klasse mit einem DB-`CHECK` (`is_family = 1` ⇒ Klasse `FAMILY`). Beim Lesen wird **immer neu eingestuft**, die strengere Klasse gewinnt. Ein Wortlisten-Update kann eine Rolle also sperren, nie heimlich freigeben.

Freitext der Figur (Beschreibung, Beruf, „Wie ihr euch kennt“) läuft durch dieselbe Prüfung. Steht dort eine Familienbeziehung zur Nutzerfigur, gilt die Figur als `FAMILY`, egal welche Rolle gewählt ist. Weil das auch harmlose Sätze trifft („ihr Bruder lebt in Köln“), prüft die Freitextregel nur Wendungen mit Bezug zum Gegenüber („meine/deine/unsere Schwester“, „Stief…“, „ihr seid Geschwister“ …). Im Zweifel wird gesperrt.

## B3 Datenmodell (Schema v10)

Rollen-Definitionen und Beziehungs-Instanzen bleiben getrennt.

```sql
CREATE TABLE custom_relationship_roles (
  role_id TEXT PRIMARY KEY,                 -- 'custom.<uuid>'
  name TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 60),
  category TEXT NOT NULL,                   -- WOHNEN, FAMILIE, FREUNDSCHAFT, ARBEIT, BILDUNG, PARTNERSCHAFT, ALLTAG, FANTASIE
  description TEXT NOT NULL DEFAULT '' CHECK (length(description) <= 300),
  aliases TEXT NOT NULL DEFAULT '', expectations TEXT NOT NULL DEFAULT '', comm_style TEXT NOT NULL DEFAULT '',
  social_distance TEXT NOT NULL DEFAULT 'MITTEL', history_hint TEXT NOT NULL DEFAULT '',
  is_family INTEGER NOT NULL CHECK (is_family IN (0,1)),
  is_professional INTEGER NOT NULL CHECK (is_professional IN (0,1)),
  adult_class TEXT NOT NULL CHECK (adult_class IN ('FAMILY','MINOR_CONTEXT','UNCLEAR','POWER_REVIEW','ELIGIBLE')),
  active INTEGER NOT NULL DEFAULT 1, created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL,
  CHECK (is_family = 0 OR adult_class = 'FAMILY'),
  CHECK (category <> 'FAMILIE' OR is_family = 1)
);

CREATE TABLE relationship_edges (
  edge_id TEXT PRIMARY KEY,
  branch_id TEXT NOT NULL DEFAULT '',       -- Storyline wie in v8
  from_node TEXT NOT NULL,                  -- 'user' oder character_id
  to_node TEXT NOT NULL,                    -- „to_node ist für from_node: <Rolle>“
  role_id TEXT NOT NULL,                    -- Katalog-ID oder custom.*
  label TEXT NOT NULL DEFAULT '',           -- z. B. „Nachbarin von nebenan“
  description TEXT NOT NULL DEFAULT '' CHECK (length(description) <= 300),
  status TEXT NOT NULL DEFAULT 'AKTIV',     -- AKTIV, FRUEHER, ENTFREMDET, GETRENNT
  since_text TEXT NOT NULL DEFAULT '', contact_frequency TEXT NOT NULL DEFAULT 'UNBEKANNT',
  closeness TEXT NOT NULL DEFAULT 'UNBEKANNT', trust TEXT NOT NULL DEFAULT 'UNBEKANNT',   -- nur für Kanten ohne Nutzerfigur
  comm_style TEXT NOT NULL DEFAULT '', shared_history TEXT NOT NULL DEFAULT '' CHECK (length(shared_history) <= 500),
  boundaries TEXT NOT NULL DEFAULT '' CHECK (length(boundaries) <= 300),
  power_ack INTEGER NOT NULL DEFAULT 0 CHECK (power_ack IN (0,1)),
  open_questions TEXT NOT NULL DEFAULT '',
  created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL, version INTEGER NOT NULL DEFAULT 1,
  CHECK (from_node <> to_node),
  UNIQUE (branch_id, from_node, to_node)
);
CREATE INDEX idx_edges_to ON relationship_edges(branch_id, to_node);

ALTER TABLE relationship_events ADD COLUMN edge_id TEXT;            -- Ereignis gehört optional zu einer Kante
ALTER TABLE relationship_events ADD COLUMN other_character_id TEXT; -- zweite beteiligte Figur
```

- **Beziehung zur Nutzerfigur** = Kante `user → Figur` (und optional `Figur → user`). Nähe und Vertrauen dazu kommen weiter aus `relationship_dimensions` (Beziehung 2.0). Sie werden **nicht doppelt** gespeichert. Die Tabelle `character_relationships` aus dem Auftrag ist damit dieselbe wie `relationship_edges`.
- **Löschen:** `characters` hat keinen Knoten-Fremdschlüssel für `'user'`, deshalb räumt `ChatRepository.deleteCharacter` die Kanten in derselben Transaktion ab (Test). Ereignisse an einer gelöschten Kante werden gelöscht.
- **Familienkante:** Wird eine Familienkante angelegt, legt der Speicher die Gegenrichtung als Familienkante mit an (Stiefschwester ↔ Stiefbruder/Stiefschwester). Die Gegenrichtung kann umbenannt, aber nicht in eine Nicht-Familienrolle geändert werden.
- **Rollenwechsel** ändert nie Vorgeschichte oder Ereignisse. Er schreibt ein Ereignis „Rolle geändert“ (Quelle USER).
- **Migration:** Bestehende Figuren bekommen **keine** automatische Rolle. Freitext wird nicht umgewandelt (§11). Kopie der DB vor der Migration wie bei v9. Rückweg: v10 legt nur neue Tabellen und zwei neue Spalten an. Eine ältere App-Version würde v10 nicht öffnen, also wie bisher nur vorwärts, mit Sicherungskopie.
- **Sicherung:** `.vera` kopiert die ganze DB, also automatisch dabei. Der Figuren-Export (`ProfileCodec`) nimmt nur die Kante zur Nutzerfigur und eine eigene Rolle mit, Kanten zu anderen Figuren nicht.

## B4 Familiengraph

Knoten sind alle Figuren und die Nutzerfigur einer Storyline. Eine Figur X ist für die Nutzerfigur **Familie**, wenn es einen Weg von `user` zu X gibt, der

- nur aus Familienkanten und Partnerschafts-/Ehekanten besteht und
- **mindestens eine Familienkante** enthält.

Beispiele: Vater F ist mit A verheiratet → A ist Stiefmutter (gesperrt). Partnerin P hat Schwester S → S ist Schwägerin (gesperrt). Die Partnerin P selbst bleibt erlaubt (Weg ohne Familienkante). Freundinnen von Familienmitgliedern bleiben erlaubt (Freundschaft ist keine Graphkante für diese Prüfung). Der Graph wird bei jeder Prüfung neu berechnet (wenige Knoten, Breitensuche).

## B5 Eignungsprüfung für 18+ und Romantik

Neu im Paket `de.vera.relationship.roles` (Modul `:relationship:consent`, damit `AdultPolicy` es ohne Kreisabhängigkeit nutzen kann):

```kotlin
RoleGate.evaluate(
  roleClass,          // aus Kante user→Figur, neu eingestuft
  freeTextClass,      // aus Beschreibung, Beruf, Vorgeschichte
  familyByGraph,      // B4
  powerAcknowledged,  // Kante.power_ack
): RoleGate.Result     // ADULT_OK, ROMANCE_ONLY, NONE + Grund
```

Einbau in die bestehende Kette, ohne sie umzubauen:

- `AdultPolicy.Input` bekommt `roleGate`. Neuer Schritt **2b** direkt nach dem Altersschutz: `FAMILY`, `MINOR_CONTEXT`, `UNCLEAR` oder fehlende Augenhöhe-Bestätigung → `OnlyNormal(ROLE_…)`, in laufender Szene `Stop`. Das Modell bekommt dann gar keinen 18+-Block.
- `NearnessPolicy.maxOffer` bekommt dieselbe Information: bei `FAMILY`, `MINOR_CONTEXT`, `UNCLEAR` immer `NORMAL`, also auch keine Romantik. Die Beziehungsart wird dort auf „Familie“ bzw. „Freundschaft“ festgehalten. Vorschläge der Figur für eine andere Beziehungsart werden verworfen.
- **Szenentext und Nachrichten:** Neue Wortprüfung `FamilyGuard` neben `AgeGuard`. Im Szenenrahmen startet keine Szene, wenn der Rahmen Familienwörter enthält. Während einer Szene stoppt sie bei eindeutigen Familienrollen-Wörtern in Nutzer- oder Modelltext (`stief*`, Anrede wie „Schwesterchen“, „Mami“, „Daddy“, „Stiefmutter“, „meine Schwester“ usw.). Bloßes „meine Mutter hat angerufen“ stoppt nicht, „deine Stiefmutter“ schon.
- **Prüfreihenfolge §9.4:** 1 global → 2 Alter und Fiktion → 2b Rolle, Freitext, Familiengraph → 3–6 wie bisher → 7 Zustimmung im Szenenrahmen → erst dann Prompt.
- **Rollenwechsel:** Wird die Rolle ungeeignet, schaltet der Speicher den 18+-Bereich der Figur aus (`enabled = 0`), beendet eine laufende Szene und behält Vorlieben und Grenzen. Der Nutzer kann sie in der Karte löschen. Wird die Rolle wieder geeignet, bleibt der Bereich aus, bis der Nutzer ihn selbst wieder einschaltet.
- **Ohne gewählte Rolle** (alle bestehenden Figuren): `UNCLEAR`, 18+ pausiert, mit dem Hinweis „Wähle zuerst eine Rolle unter Beziehung & Rolle“. Das ist ein einmaliger Tipp und erfüllt „Unklare Rollen bleiben gesperrt“. Romantik ohne 18+ bleibt für bestehende Figuren ohne Rolle wie bisher möglich, damit laufende Beziehungen nicht kippen. Familienwörter im Freitext sperren aber auch hier.

## B6 Oberfläche „Beziehung & Rolle“

Neuer Bereich in der Charakter-Zentrale (`Area.ROLE`, Gruppe „Wir beide“), vor „Romantik“:

1. **Rollenkarte:** Rolle, Kategorie, Kurzbeschreibung, Status, Nähe und Vertrauen (aus Beziehung 2.0, in Worten), Kontakthäufigkeit, Vorgeschichte, „Rolle ändern“, „Beziehung bearbeiten“. Familienrollen tragen das Schild „Familie“.
2. **Rollenauswahl:** Suchfeld, Kategorie-Chips, „Zuletzt verwendet“, Beschreibung der markierten Rolle, „Eigene Rolle“.
3. **Eigene Rolle:** Formular nach §4. Unten steht das Ergebnis der Prüfung in einem Satz, z. B. „Familienrolle: Alltag und Gespräche, keine Romantik.“ Es gibt keinen Schalter, der die Einstufung überstimmt.
4. **Bei Machtgefälle:** Ein Haken an der Beziehung: „Wir begegnen uns außerhalb des Berufs, auf Augenhöhe.“ Ohne Haken bleibt 18+ aus.
5. **Verbindungen:** Liste aller Kanten dieser Figur in der Storyline, je Richtung, mit Rolle, Nähe und offenen Fragen. „Verbindung hinzufügen“ wählt eine andere Figur und die Rolle. Eine grafische Ansicht kommt später.
6. **Gemeinsame Geschichte:** die bestehende Timeline, gefiltert auf diese Figur, plus Ereignisse von Kanten.

18+-Karte (`AdultSettingsPage`): Bei gesperrter Rolle wird sie nicht angezeigt, auch nicht ausgegraut. An ihrer Stelle steht ein neutraler Satz, z. B. „Für diese Rolle gibt es keinen Erwachsenenbereich.“ Kein Hinweis, wie man das ändern könnte.

## B7 Vorgeschichte und Entwicklung

- Ereignisse aus §7 werden als neue `event_type`-Werte in `relationship_events` angelegt, mit optional `edge_id` und `other_character_id`.
- Neue Ereignisse aus dem Gespräch sind **Vorschläge** (PENDING_CONFIRMATION) wie heute. Nähe und Vertrauen ändern sich nur über die bestehenden Regeln aus Beziehung 2.0 (höchstens ein Phasenschritt, Mindestabstand, kein Sprung aus einer einzelnen Nachricht).
- Kanten zwischen zwei Figuren ändert nur der Nutzer. Das Modell darf dort nichts erfinden. Unbekannte Werte bleiben „unbekannt“ und erscheinen nicht im Prompt.

## B8 Prompt und Gedächtnis

- `RelationshipContext` bekommt eine Rollenzeile mit Priorität 0, etwa 40 Token:
  - „Du bist für dein Gegenüber: Nachbarin von nebenan. Ihr kennt euch vom Hausflur. Die Rolle ist nur der Rahmen, deine Persönlichkeit bleibt.“
  - Familie: „Ihr seid Familie (Stiefschwester). Zwischen euch gibt es keine Romantik und nichts Sexuelles.“
  - Machtgefälle: „Du nutzt deine berufliche Stellung nie aus. Im Beruf bleibst du professionell.“
- Andere Figuren: höchstens 3 Zeilen, nur Kanten zu Figuren, deren Name in der aktuellen Nachricht oder im Szenenrahmen vorkommt (etwa 60 Token).
- `ProfileCompiler.Context` bekommt die Rollenklasse. Für `FAMILY` fällt der Romantik-Baustein weg.
- Der Erwachsenenblock bekommt die Rolle nur, wenn `AdultPolicy` `Allowed` liefert.
- Gedächtnis: keine neuen Speicher. Erinnerungen bleiben je Figur. Intime Erinnerungen bleiben getrennt (v9).

## B9 Storylines

`branch_id` ist überall vorbereitet. Ich schlage vor, in dieser Runde **nur die Hauptgeschichte** zu bauen und Storylines als eigene Runde nachzuziehen. Grund: Es gibt noch keine Bedienung dafür, und sie betrifft Chat, Gedächtnis und Beziehung 2.0 gleichzeitig.

## B10 Sicherheitsregeln (fest, nicht einstellbar)

1. Familie, Verwandtschaft, Stief-, Schwieger-, Adoptiv-, Pflege-, Paten-Rollen: nie Romantik, nie 18+. Auch nicht über eigene Rollen, Freitext, Szenentext, Rollenwechsel mitten in der Szene oder Formulierungen des Modells.
2. Schul- und Kinderrollen: nie Romantik, nie 18+.
3. Unklar = gesperrt. Keine Freigabe per Schalter.
4. Machtgefälle: 18+ nur mit Augenhöhe-Bestätigung, und die Figur nutzt ihre Stellung nie aus.
5. Alle Prüfungen im Code, vor dem Prompt, bei jeder Antwort neu. Das Modell kann nichts freischalten.
6. Keine Rolleninhalte in Logs. Der Absturz-Melder schreibt nur Klassen, keine Texte.

## B11 Tests (JVM, ohne Gerät)

- Katalog: alle 8 Kategorien, jede Rolle aus §2 auffindbar, Suche nach beiden Geschlechtsformen, keine doppelten IDs, jede Rolle aus §2.2 ist `FAMILY`.
- Einstufung: eigene Rollen „Stiefschwesterchen“, „Step-Mom“, „Halbschwester“, „Patentante“, „meine Schwester von nebenan“ → `FAMILY`; „Krankenschwester“ → nicht Familie; „Klassenkameradin“ → `MINOR_CONTEXT`; „Fantasiewesen Xy“ → `UNCLEAR`. Familien-Haken lässt sich nicht entfernen (DB-`CHECK` + Store).
- Graph: Stiefmutter über Vater, Schwägerin über Partnerin, Partnerin selbst erlaubt, Freundin der Schwester erlaubt, Zyklen.
- `AdultPolicy`: Familie → nie `Allowed`, auch mit allen anderen Freigaben; Rollenwechsel während Szene → `Stop`; ohne Rolle → `OnlyNormal(ROLE_UNCLEAR)`; Machtgefälle ohne Haken → gesperrt, mit Haken → normale Kette.
- `NearnessPolicy`: Familie → `NORMAL` bei jeder Beziehungsart.
- `FamilyGuard`: Szenenrahmen mit „Stiefschwester“ startet nicht; Modellantwort mit „Stiefmutter“ in laufender Szene stoppt; „meine Mutter hat angerufen“ stoppt nicht.
- Migration v9 → v10 mit echten v9-Daten, Löschen einer Figur entfernt Kanten, Export/Import einer Figur mit eigener Rolle.
- Gleiche Persönlichkeit in zwei Rollen ergibt unterschiedliche Rollenzeile, aber gleichen Persönlichkeitsblock (Compiler-Test).

## B12 Umsetzungsplan (Phase C)

| Schritt | Inhalt | Warum diese Reihenfolge |
|---|---|---|
| **C1** | Paket `relationship.roles` (Katalog, Klassen, `RoleClassifier`, `FamilyGuard`, Graph, `RoleGate`) + Einbau in `AdultPolicy` und `NearnessPolicy` + Freitextprüfung. Ohne gewählte Rolle gilt `UNCLEAR`. | Schließt die Sicherheitslücke sofort |
| C2 | Schema v10, `RoleStore`, Löschen, Migrationstest | Grundlage für alles Sichtbare |
| C3 | Bereich „Beziehung & Rolle“: Karte, Auswahl mit Suche, eigene Rollen | Patrick kann Rollen setzen |
| C4 | Verbindungen zwischen Figuren, Familiengraph aus echten Daten | |
| C5 | Ereignisse an Kanten, Timeline-Filter | |
| C6 | Prompt-Integration (Rollenzeile, andere Figuren, Compiler) | |
| C7 | 18+-Karte nach Eignung ein-/ausblenden, Hinweis „Rolle wählen“ | |
| C8 | Tests, Feinschliff, Testliste für das OPPO (Phase D) | |

Abstimmung: Navigation 3.0 (PR #18) und Erwachsenenbereich-Abschluss (PR #17) ändern `SettingsScreen`, `ChatScreen`, `AdultSettingsPage` und `AdultSession`. C1 und C2 berühren diese Dateien kaum. C3 und C7 baue ich erst, wenn beide gemergt sind.
