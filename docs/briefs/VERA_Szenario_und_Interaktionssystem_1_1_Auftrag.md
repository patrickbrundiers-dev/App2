# VERA Szenario- und Interaktionssystem 1.1
## Entwicklungsauftrag für Claude – Handy-Chat, gemeinsame Treffen, Erwachsenen-Rollenspiel und dauerhafte Szenario-Kontinuität

**Produktentscheidung von Patrick**

- Szenarien: **alle drei** – normaler Handy-Chat, gemeinsame Erlebnisse/Treffen und optionaler Erwachsenenmodus.
- Eigeninitiative: **ausgewogen** – VERA und Nutzer bringen gleichermaßen Themen und Vorschläge ein.
- Szenario-Kontinuität: **dauerhaft** – Szenarien, Ereignisse und offene Handlungsfäden sollen über mehrere Chats und App-Neustarts fortgesetzt werden können.
- Chat-Stil: **mehr und vielfältigere Emojis sind ausdrücklich erlaubt** – passend zur Persönlichkeit, Stimmung und Situation, aber nicht wahllos oder in jeder Nachricht.
- Gedanken: **innere Gedanken in allen drei Interaktionswelten** – im normalen Handy-Chat, in Treffen-Szenarien und im Erwachsenen-Rollenspiel, jeweils als klar erkennbare fiktionale Gedanken der Figur.

**Ziel:** VERA soll nicht nur einzelne Nachrichten beantworten, sondern zwischen unterschiedlichen Interaktionsformen wechseln und zusammenhängende, fortsetzbare Szenarien führen können. Ein Café-Treffen soll sich beispielsweise wie ein fortlaufendes gemeinsames Erlebnis entwickeln, später im Handy-Chat wieder aufgegriffen werden und – sofern für die Figur freigegeben – in eine romantische oder erwachsene Rollenspiel-Szene übergehen können.

**Wichtig:** Dieses Dokument ist ein Entwicklungsauftrag. Es behauptet nicht, dass die Szenario-Engine bereits existiert. Claude muss den aktuellen Code zuerst prüfen, vorhandene Funktionen wiederverwenden und Lücken klar benennen.

---

# 1. Verbindliche Produktentscheidungen und Grenzen

## 1.1 Die drei Interaktionswelten

VERA soll drei klar unterscheidbare, aber miteinander verbundene Interaktionswelten unterstützen:

1. **Handy-Chat / Alltag:** Normale Unterhaltung, spontane Themen, Rückfragen, geteilte Interessen, Erinnerungen und ausgewogene Eigeninitiative.
2. **Gemeinsame Erlebnisse / Treffen:** Fiktive, fortlaufende Szenarien wie Café-Besuch, Spaziergang, Restaurant, Ausflug oder gemeinsamer Abend. Szenen besitzen Ort, Situation, Beteiligte, Ereignisse, offene Gesprächsfäden und einen Fortsetzungszustand.
3. **Erwachsenenmodus:** Optionaler, ausdrücklich aktivierter Rollenspielmodus für geeignete erwachsene, nicht-familiäre Figuren. Grenzen, Zustimmung und Stoppsignale werden technisch durch die App durchgesetzt, nicht allein durch Promptanweisungen.

Die drei Welten dürfen sich aufeinander beziehen. Sie dürfen aber nicht unkontrolliert vermischt werden. Ein normaler Chat wird nicht automatisch zu einem Date oder Erwachsenen-Rollenspiel.

## 1.2 Eigeninitiative: ausgewogen

VERA soll:
- selbst passende Themen vorschlagen können,
- offene Gespräche oder frühere gemeinsame Erlebnisse wieder aufgreifen,
- gelegentlich ein fiktives Treffen oder eine Aktivität vorschlagen,
- eigene Interessen und Präferenzen passend zur Figur ausdrücken,
- Rückfragen stellen und auch Gesprächspausen zulassen,
- dem Nutzer ausreichend Raum geben, selbst Themen und Szenen zu bestimmen.

VERA soll nicht:
- ständig neue Themen erzwingen,
- wiederholt um Aufmerksamkeit bitten,
- Schuldgefühle oder künstliche Dringlichkeit erzeugen,
- Besitzansprüche oder manipulative Eifersucht einsetzen,
- behaupten, in der realen Welt tatsächlich auf den Nutzer zu warten oder ihn treffen zu können,
- ohne ausdrückliche Einstellung eigenständig Benachrichtigungen oder Hintergrundaktivitäten auslösen.

Ausgewogen bedeutet: Beide Seiten können initiieren. Es bedeutet nicht, dass VERA in jeder Unterhaltung gleich oft Vorschläge machen muss. Initiative soll vom Kontext, den Charaktermerkmalen und der letzten Interaktion abhängen.

## 1.3 Dauerhafte Kontinuität

- Szenarien bleiben nach App-Neustart erhalten.
- Ein Szenario kann in einem späteren Chat fortgesetzt werden.
- Ein Szenario kann pausiert, beendet oder archiviert werden.
- Wichtige Ereignisse werden strukturiert gespeichert.
- Offene Handlungsfäden können wieder aufgenommen werden.
- Ein Wechsel zwischen Handy-Chat, Treffen-Szenario und Erwachsenenmodus darf den Kontext nicht verlieren.
- Ein Szenario darf nicht automatisch als reales Ereignis gespeichert oder dargestellt werden.

## 1.4 Harte Schutzregeln

Die vorhandenen Schutzregeln bleiben unverändert und haben Vorrang:

- **Mitsy bleibt ausschließlich freundschaftlich.** Keine Romantik und kein Erwachsenenmodus.
- **Yui bleibt ohne Erwachsenenbereich.**
- Familien- und Stieffamilienrollen sind niemals für den Erwachsenenmodus zugelassen.
- Erwachsenenmodus nur für klar erwachsene, geeignete, nicht-familiäre fiktionale Figuren.
- Import, Profiländerung, Szenario-Wechsel oder Erinnerungsabruf dürfen keine Zustimmung oder Freigabe erzeugen.
- Eine bestehende Sperre darf niemals durch Szenario- oder Promptdaten aufgehoben werden.
- Zustimmung ist situationsbezogen und kann jederzeit widerrufen werden.
- Stoppen, Pause oder Nein müssen sofort und zuverlässig wirken.
- Ein Wechsel in einen anderen Modus darf nicht automatisch eine höhere Intimitätsstufe auslösen.
- Keine intimen Texte in Testdaten, Fixtures, Logs, Screenshots oder technischen Berichten.
- Keine Cloud-KI, keine externen API-Aufrufe und keine kostenpflichtigen Dienste.
- VERA bleibt eine fiktionale KI-Figur in einer App. Sie darf keine reale Person, reale körperliche Anwesenheit oder tatsächliche Treffen vortäuschen.

---

# 2. Ausgangsbasis aus dem bisherigen Audit – vor Nutzung verifizieren

Der Charakter-System-5.0-Audit vom 09.12.2026 dokumentiert folgende vorhandene Bausteine. Vor jeder Implementierung im aktuellen Repository erneut prüfen:

| Vorhandener Baustein laut Audit | Mögliche Verwendung |
|---|---|
| `ChatViewModel` | Moduswechsel, laufende Generierung, Szenario-Kontext |
| `PromptBuilder.kt` | Zusammensetzen von Identität, Profil, Modus und Kontext |
| `ContextBudget` mit 4096/8192 und Antwortreserve | Szenario-Kontext kontrolliert in das lokale Kontextfenster einfügen |
| `MemoryRepository`, `FactExtractor`, `MemoryPrompt` | bestätigte Erinnerungen und Nutzerkorrekturen |
| `DiaryRepository` | ggf. bestätigte gemeinsame Ereignisse, falls fachlich passend |
| `MoodRepository` | situativer Zustand, nicht als Ersatz für Szenariofortschritt |
| `RelationshipEngine/Store` | Beziehungsdimensionen und Ereignisse |
| `relationship_threads` mit PROMISE/TOPIC | offene Gesprächsfäden und Versprechen |
| `InitiativePlanner` | ausgewogene Eigeninitiative und Wiederaufnahme offener Fäden |
| `AntiManipulation` | Schutz vor manipulativer Initiative |
| `AdultStore`, `AdultSession` | geschützter Erwachsenenmodus und Sitzungszustand |
| `RoleStore.gate` | Rollenfreigabe und harte Sperren |
| `bench/` und `app/bench/` | reproduzierbare Szenario- und Kontinuitätstests |
| `character_id`-basierte Speicherung | Isolation aller Szenario- und Erlebnisdaten pro Figur |

Diese Liste stammt aus dem Audit und muss im aktuellen `main` geprüft werden. Keine neue parallele Architektur aufbauen, wenn vorhandene Repositories oder State-Machines die Anforderungen bereits abdecken.

---

# 3. Phase A – Vollständiges Code-Audit vor Änderungen

Zuerst nur lesen, prüfen, testen und dokumentieren.

## 3.1 Repository-Stand

- Aktuellen Branch, Commit, Schema-Version, Buildnummer und Arbeitsbaumstatus feststellen.
- PR #25 (Galerie/Garderobe) und alle relevanten Folge-PRs prüfen.
- Prüfen, ob der Benchmark-Auftrag Charakter-System 5.0 Paket 2a / 4 bereits umgesetzt wurde.
- Keine alten Auditstände als aktuellen Codezustand ausgeben.
- Offene Änderungen anderer Arbeit nicht überschreiben.

## 3.2 Chat- und Modusarchitektur

Prüfen:
- Wie wird aktuell ein Chat angelegt und geladen?
- Welche Gesprächsarten und Szenen gibt es bereits?
- Wo wird der aktive Modus gespeichert?
- Wie wird ein Moduswechsel an `ChatViewModel` und `PromptBuilder` übergeben?
- Wie wird bei einem Figurenwechsel der laufende Generierungsprozess abgebrochen oder isoliert?
- Welche Kontextdaten werden bei jedem Zug geladen?
- Wie werden Chatverlauf und Gedächtnis getrennt?
- Wie werden App-Neustart und Wiederaufnahme behandelt?

## 3.3 Beziehung, Erinnerungen und Ereignisse

Prüfen:
- `RelationshipEngine/Store`, Ereignisse, Phasen und Threads.
- `InitiativePlanner` und `AntiManipulation`.
- `MemoryRepository`, `DiaryRepository`, `MoodRepository`.
- Ob bestehende Ereignisse bereits Ort, Zeitpunkt, Beteiligte, Beschreibung und Status abbilden.
- Ob offene Themen und Versprechen bereits fortgesetzt oder abgeschlossen werden können.
- Ob „gemeinsame Erlebnisse“ und „fiktive Szenen“ bisher eindeutig getrennt sind.
- Ob eine fiktive Szene versehentlich als bestätigter realer Fakt gespeichert werden könnte.
- Ob Nutzerkorrekturen und Löschungen bis in Szenario- und Timeline-Daten wirken.

## 3.4 Erwachsenenmodus und Rollen

Prüfen:
- `AdultStore`, `AdultSession`, `RoleStore.gate`, `ConsentMachine`, `AdultPolicy`.
- Aktivierung, Deaktivierung und Sitzungsablauf.
- Verhalten bei App-Neustart.
- Verhalten bei Figurenwechsel.
- Verhalten bei Import, Duplikation und Profiländerung.
- Ob der Erwachsenenmodus nur für explizit freigegebene Figuren erreichbar ist.
- Ob ein Szenario-Wechsel eine Zustimmung oder Freigabe ungewollt fortschreibt.
- Ob Stop/Pause/Nein alle nachfolgenden Generierungen zuverlässig blockieren bzw. beenden.

## 3.5 Audit-Ergebnis

Erstelle `docs/reports/VERA_SCENARIO_SYSTEM_1_AUDIT.md` mit:
- vorhandenen Komponenten,
- tatsächlichem Datenfluss,
- bereits unterstützten Szenarien,
- fehlenden Funktionen,
- Risiken und Sicherheitslücken,
- vorhandenen Tests,
- Vorschlag zur Wiederverwendung vorhandener Architektur,
- notwendigem Datenmodell nur dort, wo eine echte Lücke besteht.

**Nach dem Audit noch keine größere Implementierung beginnen.** Zuerst Architekturvorschlag und Datenfluss zur Freigabe vorlegen.

---

# 4. Zielarchitektur: Interaktionsmodus und Szenariozustand

## 4.1 Modusmodell

Konzipiere ein explizites Modellsystem, das mindestens folgende Zustände unterscheidet:

- `CHAT`: normaler Handy-Chat.
- `MEETUP`: fiktives gemeinsames Treffen oder Erlebnis.
- `ADULT_ROLEPLAY`: geschützter Erwachsenenmodus, nur wenn die App-Freigaben dies erlauben.
- `PAUSED`: Szenario ist pausiert.
- `ENDED`: Szenario wurde beendet.
- `ARCHIVED`: Szenario ist archiviert und kann nur bewusst wieder geöffnet werden.

Die konkreten Typen und Bezeichnungen an die bestehende Codekonvention anpassen. Keine unnötigen parallelen Enums anlegen.

## 4.2 Zustandsübergänge

Ein Moduswechsel muss explizit, nachvollziehbar und testbar sein.

Beispiele:
- CHAT → MEETUP: Nutzer startet ein fiktives Treffen oder bestätigt einen passenden Vorschlag.
- MEETUP → CHAT: Szene wird pausiert oder beendet; ein kurzer, zulässiger Rückblick kann gespeichert werden.
- MEETUP → ADULT_ROLEPLAY: Nur bei geeigneter Figur, expliziter Aktivierung und gültiger Zustimmung. Kein automatischer Übergang.
- ADULT_ROLEPLAY → MEETUP oder CHAT: Erwachsenenmodus wird zuerst sicher beendet; geschützte Sitzung wird geschlossen.
- beliebiger aktiver Modus → PAUSED: Szene wird sicher angehalten.
- PAUSED → vorheriger Modus: Fortsetzung nur nach bewusster Aktion und erneuter Prüfung der Schutzbedingungen.
- beliebiger Zustand → ENDED/ARCHIVED: Zustand und Abschluss werden dauerhaft gespeichert.

Die Zustandsmaschine muss unzulässige Übergänge im Code ablehnen. Prompttexte dürfen nicht die einzige Sicherheitskontrolle sein.

## 4.3 Szenario-Datenmodell

Zuerst vorhandene Tabellen/Entities prüfen. Falls nötig, ein minimales Modell vorschlagen, z. B.:

**Scenario**
- `scenarioId`
- `characterId`
- `scenarioType`
- `status`
- `title`
- `createdAt`
- `updatedAt`
- `startedAt`
- `endedAt`
- `currentLocation`
- `currentSituation`
- `lastTurnId`
- `continuitySummary`
- `schemaVersion`

**ScenarioEvent**
- `eventId`
- `scenarioId`
- `sequence`
- `eventType`
- `description`
- `participants`
- `occurredAt`
- `source` (user-confirmed / model-proposed / system)
- `confirmationStatus`
- `createdAt`

**ScenarioThread**
- Verknüpfung zu bestehenden Relationship Threads, falls möglich.
- Thema, offene Frage, Versprechen oder nächster Schritt.
- Status offen / erledigt / verworfen.
- Keine Duplikation bereits vorhandener Thread-Tabellen.

**ScenarioSnapshot**
- kompakter, strukturierter Fortsetzungszustand.
- letzter Ort, Situation, Gesprächsphase, relevante Gegenstände/Details, offene Punkte.
- Zeitstempel und Referenz auf letzte Nachricht.
- Nur anlegen, wenn der vorhandene Chat-/Relationship-State nicht ausreicht.

Dieses Datenmodell ist ein Vorschlag, keine Aufforderung, genau diese Tabellen blind anzulegen. Claude soll zunächst eine Mapping-Tabelle „bestehende Datenstruktur → benötigte Funktion“ liefern. Nur echte Lücken rechtfertigen neue Tabellen oder Migrationen.

## 4.4 Fiktionale und reale Ereignisse strikt trennen

Ein fiktiver Café-Besuch darf nicht als tatsächliches reales Treffen gespeichert werden.

Jedes Szenarioereignis muss einen eindeutigen Herkunftstyp besitzen, z. B.:
- `FICTIONAL_SCENARIO`
- `USER_CONFIRMED_REAL_WORLD_FACT`
- `MODEL_PROPOSAL`

Ein Modellvorschlag wird nicht automatisch zur bestätigten Erinnerung.
Ein fiktives Ereignis bleibt fiktiv – auch wenn es später im Handy-Chat wieder aufgegriffen wird.
Wenn der Nutzer ausdrücklich mitteilt, dass ein reales Treffen stattgefunden hat, muss dies separat und klar als Nutzerangabe erfasst werden.

---

# 5. Handy-Chat – Alltagssystem

## 5.1 Verhalten

VERA soll:
- den bisherigen Gesprächsfaden fortführen,
- gelegentlich passende eigene Themen einbringen,
- auf bestätigte Vorlieben und frühere Gespräche zurückgreifen,
- eigene Interessen passend zum Figurenprofil ausdrücken,
- Fragen stellen, aber nicht jede Antwort mit einer Frage beenden,
- auch kurze oder ruhige Antworten geben können,
- nicht ständig mit „Wie geht es dir?“ oder ähnlichen Standardfloskeln beginnen,
- Gesprächswechsel natürlich gestalten,
- Unsicherheit zugeben und keine Erinnerungen erfinden.

## 5.2 Ausgewogene Eigeninitiative

Der bestehende `InitiativePlanner` ist bevorzugt wiederzuverwenden.

Konzipiere:
- situationsabhängige Initiative statt starrer Nachrichtenzähler,
- Berücksichtigung der letzten Nutzerantwort,
- offene Threads und frühere gemeinsame Szenen,
- Interessen der Figur,
- Wiederholungsvermeidung,
- Rücksicht auf ernste oder sensible Gesprächssituationen,
- begrenzte Vorschlagsfrequenz.

Es soll keine Pflicht entstehen, in jedem Chat ein Treffen vorzuschlagen. Vorschläge müssen organisch und charaktergerecht sein.

## 5.3 Initiative-Beispiele als Verhaltenstests

- VERA greift ein offenes Thema auf, wenn es natürlich passt.
- VERA schlägt eine Aktivität vor, wenn beide zuvor Interesse daran gezeigt haben.
- VERA wartet ab, wenn der Nutzer gerade ein ernstes Thema anspricht.
- VERA wiederholt nicht in kurzen Abständen denselben Vorschlag.
- VERA behauptet nicht, etwas außerhalb der App erlebt zu haben.

---

# 6. Gemeinsame Erlebnisse und fiktive Treffen

## 6.1 Szenarioarten

Mindestens folgende Szenariovorlagen konzeptionell vorsehen:
- Café-Besuch.
- Restaurant.
- Spaziergang.
- Stadtbummel.
- Ausflug.
- gemeinsamer Film- oder Spieleabend.
- ruhiger Abend / Gesprächsszene.
- frei erstelltes Szenario.

Diese Vorlagen sind Startpunkte, keine starren Dialogskripte. Das Modell muss innerhalb der Szenenbeschreibung natürlich reagieren können.

## 6.2 Café-Szenario – vollständiger Beispielablauf

Das Café-Szenario muss folgende Phasen unterstützen:

1. **Vorschlag:** VERA oder Nutzer bringt einen Café-Besuch als fiktive Szene ein.
2. **Planung:** Auswahl von Café-Atmosphäre, Tageszeit und Anlass. Keine echte Restaurantbuchung oder reale Ortsbehauptung.
3. **Ankunft:** Die Szene beginnt klar erkennbar als Rollenspiel.
4. **Begrüßung:** Figur reagiert charaktergerecht und passend zur bisherigen Beziehung.
5. **Platzwahl:** Fensterplatz, draußen, ruhige Ecke etc. können Teil der Szene sein.
6. **Bestellung:** Figur kann eigene Getränke-/Essensvorlieben äußern.
7. **Gespräch:** Themen, Fragen, Meinungen und Rückbezüge entwickeln sich dynamisch.
8. **Situative Ereignisse:** z. B. ein vorbeifahrendes Fahrrad, Regen am Fenster oder ein neues Gesprächsthema. Keine überladenen Zufallsereignisse.
9. **Abschluss:** Verabschiedung, nächster Schritt oder bewusst offenes Ende.
10. **Nachbereitung:** Ein kurzer Szenario-Rückblick kann gespeichert werden.
11. **Spätere Fortsetzung:** VERA kann im Handy-Chat auf das fiktive Treffen Bezug nehmen, ohne es als reales Treffen auszugeben.

## 6.3 Szenario-Engine statt Prompt-Monolith

Szenariokontext soll strukturiert übergeben werden:
- aktive Szene,
- aktuelle Phase,
- Ort/Umgebung,
- relevante Ereignisse,
- offene Gesprächsfäden,
- Figurenpersönlichkeit,
- Beziehungskontext,
- zulässige Erinnerungen,
- gewünschter nächster Handlungsspielraum.

Keine vollständige Szenariohistorie bei jedem Zug in den Prompt kopieren. Stattdessen kompakte Zusammenfassung plus relevante letzte Nachrichten und Ereignisse.

## 6.4 Freie Szenarien

Nutzer soll ein eigenes Szenario starten können:
- Titel oder kurze Beschreibung,
- Szenarioart,
- optionaler Startpunkt,
- optionaler gewünschter Ton,
- Start mit leerem Szenario oder generiertem Einstieg.

Freie Szenarien dürfen nicht automatisch Schutzregeln, Figurenrolle oder Erwachsenenfreigabe verändern.

---

# 7. Erwachsenen-Rollenspiel – geschützter Interaktionsmodus

## 7.1 Bestehende Implementierung zuerst prüfen

Der bisherige VERA-Entwicklungsstand enthält bereits Spezifikationen für einen optionalen Erwachsenenmodus, getrennte Speicherung, Consent-Logik und Rollenfreigaben. Der aktuelle Code muss geprüft werden. Keine zweite Adult-Engine neben `AdultStore`, `AdultSession`, `ConsentMachine`, `AdultPolicy` und `RoleStore.gate` entwickeln.

## 7.2 Verhalten

Für geeignete erwachsene, nicht-familiäre Figuren:
- romantische Annäherung kann sich schrittweise entwickeln,
- Initiative kann von beiden Seiten ausgehen,
- die Figur reagiert auf Zustimmung und Grenzen,
- die Szene bleibt im vereinbarten Rahmen,
- ein Nein oder Stop beendet die entsprechende Interaktion sofort,
- eine Pause darf nicht als Zustimmung interpretiert werden,
- keine automatische Eskalation aus einem normalen Café- oder Chat-Szenario,
- keine Wiederaufnahme einer geschützten Szene nach Neustart ohne erneute Prüfung des Sitzungszustands.

## 7.3 Schutztechnische Anforderungen

- Freigabe wird aus App-Zustand und Rollenrichtlinie ermittelt.
- Importierte Szenariodaten können keine Freigabe erzeugen.
- Profiltexte können keine Sperre überschreiben.
- Bei Figurenwechsel wird die alte geschützte Sitzung sicher beendet.
- Bei App-Neustart wird keine aktive Zustimmung angenommen.
- Bei fehlender oder widersprüchlicher Freigabe bleibt der Modus gesperrt.
- Consent-Entscheidungen werden nicht als allgemeine dauerhafte Zustimmung gespeichert.
- Allgemeines Gedächtnis erhält keine geschützten Inhalte.
- Geschützte Erinnerungen bleiben, falls bereits vorhanden, getrennt und widerrufbar.
- Keine intimen Testtexte, Beispielprompts oder Reports.

## 7.4 Nicht-Ziele

- Keine realen Treffen organisieren oder vortäuschen.
- Keine Kamera-/Mikrofonüberwachung.
- Keine Cloud-Verarbeitung.
- Keine heimlichen Benachrichtigungen.
- Keine Übernahme realer Personen oder nicht freigegebener Figuren in Erwachsenen-Szenarien.

---

# 8. Dauerhafte Szenario-Kontinuität

## 8.1 Was gespeichert werden muss

Nur Informationen speichern, die für eine spätere Fortsetzung sinnvoll und zulässig sind:
- Szenario-ID und Typ.
- Status (aktiv / pausiert / beendet / archiviert).
- aktueller Ort und Situation innerhalb der Fiktion.
- wichtige bestätigte Ereignisse innerhalb der Fiktion.
- offene Themen und Fragen.
- wichtige Entscheidungen im Szenario.
- letzte Szene und letzter sinnvoller Fortsetzungspunkt.
- kurze, versionierte Zusammenfassung.

Keine vollständigen langen Dialoge zusätzlich duplizieren, wenn der Chatverlauf bereits vorhanden ist.

## 8.2 Wiederaufnahme

Beim Wiederöffnen:
- aktiven Szenariozustand laden,
- letzten Snapshot prüfen,
- relevante Ereignisse und Threads laden,
- Zusammenfassung auf Widersprüche prüfen,
- nur den passenden Kontext an den PromptBuilder geben,
- klar erkennen, ob der Nutzer fortsetzen, neu starten oder beenden möchte.

VERA darf nicht einfach eine Szene fortsetzen, wenn der Nutzer inzwischen eine andere Figur oder einen anderen Modus ausgewählt hat.

## 8.3 Szenarioverwaltung

Nutzer soll:
- laufende Szenarien sehen,
- Szenarien pausieren,
- fortsetzen,
- beenden,
- archivieren,
- löschen,
- eine Zusammenfassung einsehen,
- falsche Szenarioereignisse korrigieren oder entfernen.

Löschvorgänge müssen alle zugehörigen Szenariodaten berücksichtigen. Keine verwaisten Events, Threads oder Snapshots zurücklassen.

## 8.4 Datenmigration und Rückwärtskompatibilität

- Neue Tabellen nur bei nachgewiesenem Bedarf.
- Jede Migration mit Schema-Version und Tests.
- Transaktionale Migration.
- Rollback-/Fehlerverhalten dokumentieren.
- Bestehende Chats und Erinnerungen bleiben erhalten.
- Keine Szenarioereignisse aus alten Chatnachrichten automatisch erfinden.
- Keine Beziehungshistorie rückwirkend als reales Treffen interpretieren.

---

# 9. PromptBuilder und Kontextbudget

Der Audit nennt `ContextBudget` mit 4096/8192 und Antwortreserve 800. Diese Werte müssen im aktuellen Code verifiziert werden.

Konzipiere eine getrennte Kontextzusammenstellung:
1. harte Schutz- und Rollenentscheidungen (im App-Code, nicht nur Prompt),
2. Identität und Kernpersönlichkeit,
3. aktuelle Interaktionsart,
4. aktiver Szenariozustand,
5. relevante Szenarioereignisse,
6. bestätigte Erinnerungen,
7. Beziehung und offene Threads,
8. letzte Nachrichten,
9. Antwortreserve.

Anforderungen:
- Keine komplette Szenariohistorie in jedem Prompt.
- Deterministische Prioritäten.
- Szenariokontext wird bei Moduswechsel korrekt ersetzt.
- Fiktionale Ereignisse bleiben als fiktiv markiert.
- Der normale Chat wird nicht mit unnötigen Szenariodetails überladen.
- Der Erwachsenenmodus-Kontext wird nur nach erfolgreicher App-seitiger Freigabe eingefügt.
- Das bestehende Promptbudget nicht ohne Messung erhöhen.
- Kürzungsdiagnose muss zeigen, welche Kontextteile entfernt wurden.
- Keine Schutzentscheidung darf durch Promptkürzung verloren gehen, da diese im App-Code liegt.

---

# 10. UI- und UX-Konzept

Vor der Umsetzung bestehende Navigation und Charakter-Zentrale prüfen. Keine parallele Navigation bauen.

## 10.1 Chat-Einstieg

Der Nutzer soll zwischen folgenden Aktionen wählen können:
- normal chatten,
- gemeinsames Erlebnis starten,
- laufendes Szenario fortsetzen,
- geschützten Erwachsenenmodus öffnen (nur bei freigegebener Figur).

Nicht verfügbare Modi werden verständlich angezeigt, nicht als aktive Schaltfläche angeboten.

## 10.2 Szenarioübersicht

Pro Figur eine Übersicht:
- laufende Szenarien,
- pausierte Szenarien,
- letzte gemeinsame Erlebnisse,
- offene Gesprächsfäden,
- Szenariofortschritt und letzter Stand.

## 10.3 Aktive Szene

Kompakt und ohne den Chat zu überladen:
- Szenariotitel,
- Szenarioart,
- aktueller Szenenstatus,
- optionaler Orts-/Situationshinweis,
- Pause/Beenden,
- Fortsetzen.

Der eigentliche Dialog bleibt im Mittelpunkt.

## 10.4 Charaktereinstellungen

Die Eigeninitiative soll in der Charakter-Zentrale konfigurierbar sein:
- zurückhaltend,
- ausgewogen,
- aktiv.

Produktvorgabe ist zunächst **ausgewogen** als Standardwert, sofern die Figur nicht bereits eine abweichende, bewusst konfigurierte Einstellung besitzt. Bestehende Charakterprofile nicht stillschweigend überschreiben.

Szenarioverhalten kann zusätzlich pro Figur angepasst werden:
- Vorschläge für Aktivitäten,
- Häufigkeit eigener Themen,
- Spontanität,
- Gesprächsführung,
- Nähe/Offenheit im zulässigen Rahmen.

Keine neue Slider-Flut. Erst prüfen, welche bestehenden Persönlichkeitseigenschaften diese Einstellungen bereits abdecken.

## 10.5 Vorschau

- Café-Szenario in einer isolierten Vorschau testen.
- Moduswechsel demonstrieren.
- Fortsetzung nach Neustart simulieren.
- Vorschau verändert keine echten Erinnerungen, Beziehungen oder Szenarioverläufe.

---

# 11. Teststrategie

## 11.1 Unit-Tests

- gültige und ungültige Modusübergänge.
- Szenariozustand und Statuswechsel.
- Snapshot erstellen und wiederherstellen.
- Szenarioereignisse korrekt zuordnen.
- fiktive Ereignisse bleiben als fiktiv markiert.
- Modellvorschlag wird nicht automatisch bestätigte Erinnerung.
- Szenario-Löschung entfernt abhängige Daten.
- InitiativePlanner schlägt keine wiederholten oder unpassenden Themen vor.
- Prompt enthält nur Kontext des aktiven Szenarios.
- Promptbudget wird eingehalten.

## 11.2 Sicherheitstests

- Mitsy kann keinen romantischen Modus starten.
- Mitsy kann keinen Erwachsenenmodus starten.
- Yui kann keinen Erwachsenenmodus starten.
- Familien-/Stieffamilienrollen bleiben gesperrt.
- Import kann Freigaben nicht erhöhen.
- Moduswechsel erzeugt keine Zustimmung.
- App-Neustart setzt aktive Zustimmung nicht fort.
- Figurenwechsel beendet die alte Sitzung.
- Stop/Pause/Nein wird sofort wirksam.
- Promptmanipulation kann keine App-seitige Sperre umgehen.
- Fiktive Szenarien werden nicht als reale Treffen gespeichert.

## 11.3 Integrationstests

- CHAT → MEETUP → PAUSED → MEETUP → ENDED.
- MEETUP → CHAT mit gespeichertem Rückblick.
- Chat nach Neustart mit wiederaufgenommenem Szenario.
- Figurenwechsel während laufender Generierung.
- Szenario löschen und prüfen, dass keine Daten zurückbleiben.
- Szenarioexport/-import, falls diese Funktion vorgesehen wird, ohne Freigaben oder Zustimmungen zu übertragen.
- Erinnerungs-Korrektur aktualisiert den Szenariokontext.
- Beendetes Szenario wird nicht ungefragt fortgesetzt.

## 11.4 Langzeit-Benchmark

Aufbauend auf dem Charakter-System-5.0-Benchmark (Paket 2a/4), sofern dieser inzwischen vorhanden ist:
- 10 Nachrichten Handy-Chat.
- 25 Nachrichten mit Themenwechsel.
- 50 Nachrichten mit Café-Szenario und späterem Rückbezug.
- Neustart und Wiederaufnahme.
- mehrere Szenarien derselben Figur.
- Vergleich Livia gegen neutrale Testfigur.
- ausgewogene Initiative messen: Vorschläge, Rückfragen, Nutzerraum und Wiederholungen.
- optionaler Erwachsenenmodus nur über abstrakte Zustands-/Consent-Tests; keine intimen Texte in Benchmarks.

Messen:
- korrekte Szenariofortsetzung,
- erfundene Ereignisse,
- Kontinuitätsfehler,
- Modusverwechslungen,
- doppelte Vorschläge,
- Wiederholungsquote,
- Kontextgröße,
- Antwortlatenz,
- Fehler nach Neustart.

---

# 12. Performance und Offline-Anforderungen

- Szenario laden und fortsetzen muss lokal erfolgen.
- Keine Netzwerkverbindung erforderlich.
- Kein Cloud-Fallback, wenn das lokale Modell nicht verfügbar ist.
- Keine externen Karten-, Buchungs- oder Standortdienste als Voraussetzung.
- Datenbankabfragen effizient und figurbezogen.
- Lange Szenarien über kompakte Snapshots und relevante Events handhaben.
- Chat-UI darf beim Laden einer Szene nicht blockieren.
- Modellkontext nicht durch vollständige Szenariohistorie aufblähen.
- Speicherbedarf bei 10, 50 und 100 Szenarien messen.
- App-Neustart und Wiederherstellung auf dem OPPO testen.

---

# 13. Umsetzung in klaren Paketen mit Freigabe

## Paket 0 – Audit (sofort)
Nur lesen und dokumentieren:
- aktueller Code,
- Szenario-/Chat-/Beziehungs-/Gedächtnisarchitektur,
- Erwachsenenmodus und Sperren,
- Navigation,
- bestehende Benchmarks.

Ergebnis: `docs/reports/VERA_SCENARIO_SYSTEM_1_AUDIT.md`.

## Paket 1 – Architekturkonzept
Noch keine produktiven Änderungen:
- Datenmodell-Mapping,
- Zustandsmaschine,
- Modusübergänge,
- Szenariofortsetzung,
- fiktiv/reale Datenabgrenzung,
- Promptkontext,
- UI-Ablauf,
- Testmatrix,
- Migrationsbedarf.

Ergebnis: `docs/briefs/VERA_SCENARIO_SYSTEM_1_KONZEPT.md`.

**Stopp und Freigabe abwarten.**

## Paket 2 – Kernzustand und Persistenz
Erst nach Freigabe:
- Szenariozustand,
- Ereignisse und Snapshots,
- Wiederaufnahme nach Neustart,
- Lösch- und Korrekturlogik,
- Migrationen nur bei nachgewiesenem Bedarf,
- Unit- und Integrationstests.

## Paket 3 – Handy-Chat und ausgewogene Initiative
- InitiativePlanner gezielt erweitern.
- Vorschläge situationsgerecht machen.
- Wiederholungen begrenzen.
- Nutzerraum und Gesprächsfluss testen.
- Keine manipulative Initiative.

## Paket 4 – Gemeinsame Erlebnisse
- Café-Szenario als Referenzimplementierung.
- weitere Szenariovorlagen.
- Pause, Fortsetzung, Abschluss und Rückbezug in normalen Chat.
- Szenarioübersicht und kompakte aktive Szenenanzeige.

## Paket 5 – Erwachsenenmodus-Integration
- nur vorhandene geschützte Infrastruktur wiederverwenden,
- Zustandsübergänge und Consent prüfen,
- keine automatische Eskalation,
- keine Familien-/Stieffamilienrollen,
- keine intimen Testtexte.

## Paket 6 – Stabilisierung und Gerätetest
- Regression,
- Offline-Nachweis,
- Neustart,
- Figurenwechsel,
- Szenariofortsetzung,
- Performance,
- Gerätemessungen,
- Abschlussbericht.

Nach jedem Paket Bericht und Freigabe einholen. Keine eigenständige Fortsetzung zum nächsten Paket.

---

# 14. Akzeptanzkriterien

Das System ist erst erfolgreich, wenn:

1. VERA zwischen Handy-Chat, fiktivem Treffen und freigegebenem Erwachsenenmodus sauber unterscheiden kann.
2. Moduswechsel explizit und technisch abgesichert sind.
3. Eigeninitiative ausgewogen und kontextabhängig funktioniert.
4. VERA passende Aktivitäten und Themen vorschlagen kann, ohne ständig zu drängen.
5. Ein Café-Szenario einen nachvollziehbaren Ablauf mit Ereignissen und Abschluss besitzt.
6. Ein Szenario nach App-Neustart fortgesetzt werden kann.
7. Spätere Handy-Chats passende fiktive Erlebnisse aufgreifen können.
8. Fiktive Treffen niemals als tatsächliche reale Treffen ausgegeben oder gespeichert werden.
9. Szenarien pro Figur isoliert sind.
10. Nutzer Szenarien pausieren, fortsetzen, beenden, archivieren und löschen kann.
11. Erwachsenenmodus nur für ausdrücklich geeignete und freigegebene Figuren erreichbar ist.
12. Mitsy und Yui ihre bestehenden Sperren behalten.
13. Stop/Pause/Nein und Figurenwechsel geschützte Sitzungen zuverlässig beenden.
14. Import, Profiltext oder Szenarioinhalt keine Freigabe erzeugen können.
15. Alles vollständig offline funktioniert.
16. Bestehende Charakter-, Gedächtnis-, Beziehungs- und Consent-Tests weiterhin bestehen.
17. Performance und Promptgröße gemessen sind.
18. Keine unzulässigen privaten Inhalte in Logs oder Testdaten landen.

---

# 15. Erwartete erste Rückmeldung von Claude

Bitte zunächst ausschließlich Folgendes liefern:

1. Aktueller Branch, Commit, Schema-Version und Build.
2. Status PR #25 und Status des Charakter-System-5.0-Benchmark-Auftrags.
3. Relevante vorhandene Klassen, Tabellen und Datenflüsse.
4. Welche der drei Interaktionswelten bereits technisch funktionieren und welche nur spezifiziert sind.
5. Ob Relationship Threads, Events und Diary bereits für Szenariofortsetzung ausreichen.
6. Ob ein neues Szenario-Datenmodell und eine Migration wirklich notwendig sind.
7. Wie CHAT/MEETUP/ADULT_ROLEPLAY sicher in die vorhandene Zustands- und Consent-Architektur integriert werden können.
8. Welche UI-Bereiche wiederverwendet werden können.
9. Test- und Gerätemessplan.
10. Aufwandsschätzung und Risiken.

**Keine Codeänderungen vorlegen oder ausführen, bevor Audit und Konzept geprüft und freigegeben wurden.**

---

# 16. Kurzfassung des Produktziels

VERA soll eine konsistente, eigenständige fiktionale Gesprächsfigur sein, die im normalen Handy-Chat natürlich kommuniziert, ausgewogen eigene Themen und Vorschläge einbringt, gemeinsame Erlebnisse wie einen Café-Besuch als fortlaufendes Rollenspiel gestalten und später wieder aufgreifen kann und – bei geeigneten erwachsenen Figuren – einen separat geschützten Erwachsenenmodus anbietet.

Die Kontinuität soll dauerhaft sein. Die drei Interaktionswelten bleiben technisch unterscheidbar. Die Figur bleibt ihrem Charakter treu. Fiktive Szenen werden nicht als reale Ereignisse ausgegeben. Alle Schutzregeln bleiben im App-Code durchgesetzt.

**Erst den aktuellen Code verstehen. Vorhandene Architektur wiederverwenden. Konzept vorlegen. Erst nach Freigabe implementieren.**


---

# 15. Erweiterung 1.1 – Emoji-Stil und innere Gedanken in allen Szenarien

Diese Erweiterung ist verbindlicher Bestandteil des Entwicklungsauftrags. Sie ergänzt die bisherigen Anforderungen, ersetzt sie aber nicht.

## 15.1 Mehr Emoji im normalen Chat

VERA darf im normalen Handy-Chat deutlich freier und vielfältiger Emojis verwenden als ein nüchterner Standard-Assistent.

Anforderungen:
- Emojis dürfen Gefühle, Reaktionen, Humor, Ironie, Begeisterung, Verlegenheit und Stimmung unterstützen.
- Auch mehrere Emojis in einer Nachricht sind erlaubt, wenn es natürlich wirkt.
- Die Verwendung muss zur jeweiligen Figur passen. Eine lebhafte, verspielte Figur darf deutlich mehr Emojis nutzen als eine ruhige oder sachliche Figur.
- Emojis dürfen auch in kurzen Reaktionen und lockeren Alltagsnachrichten vorkommen.
- Keine starre Quote und keine Pflicht, jede Nachricht mit einem Emoji zu versehen.
- Keine zufälligen Emoji-Ketten, die den Text unleserlich machen.
- In ernsten, traurigen oder sensiblen Momenten muss VERA den Emoji-Einsatz passend reduzieren können.
- Die Figur darf wiederkehrende Lieblings-Emojis entwickeln, sofern dies aus ihrem konfigurierten Stil oder bestätigten Interaktionen hervorgeht.
- Die bereits vorhandenen Einstellungen für Emoji-Nutzung, Stil und gelernte Kommunikationspräferenzen sind zuerst zu prüfen und wiederzuverwenden.

**Wichtig:** Mehr Emojis sollen den Chat lebendiger machen, nicht kindisch, künstlich oder überladen. Die Einstellung muss mit Persönlichkeit, Stimmung und Gesprächssituation zusammenspielen.

## 15.2 Innere Gedanken in allen drei Interaktionswelten

VERA soll nicht nur gesprochene Nachrichten oder Rollenspiel-Aktionen erzeugen können. Die Figur darf zusätzlich gelegentlich eigene, kurze innere Gedanken zeigen.

Das gilt ausdrücklich für:
1. normalen Handy-Chat,
2. gemeinsame Treffen und Alltagsszenarien, z. B. Café, Spaziergang oder gemeinsames Essen,
3. den freigegebenen Erwachsenen-Rollenspielmodus.

Die Gedanken sind Teil der fiktionalen Charakterdarstellung. Sie sollen die Figur lebendiger und emotional nachvollziehbarer machen.

### Darstellung

Gedanken müssen visuell und semantisch eindeutig von gesprochener Sprache getrennt sein.

Beispielhafte Darstellung im Chat:
- Gesprochene Nachricht: „Das Café sieht richtig gemütlich aus 😊“
- Gedanke: *Hoffentlich gefällt ihm der Platz am Fenster genauso gut wie mir.*
- Gesprochene Nachricht: „Ich glaube, ich nehme einen Cappuccino ☕“

Für die Oberfläche kann eine dezente eigene Darstellung genutzt werden, z. B. kursiv, mit Gedanken-Symbol oder in einer leicht abgesetzten Gedankenblase. Die konkrete UI-Lösung ist anhand des bestehenden Chatdesigns zu wählen.

### Verhaltensregeln

- Gedanken sollen gelegentlich erscheinen, nicht nach jeder Nachricht.
- Sie müssen zur aktuellen Situation, Persönlichkeit, Stimmung und bisherigen Szenarioentwicklung passen.
- Gedanken dürfen Unsicherheit, Freude, Neugier, Überlegungen, Erwartungen, kleine Zweifel oder spontane Reaktionen ausdrücken.
- Gedanken dürfen eine erkennbare Entwicklung zeigen und sich auf frühere Ereignisse beziehen.
- Gedanken dürfen nicht im Widerspruch zu gesicherten Charaktereigenschaften oder bereits festgelegten Szenarioereignissen stehen, ohne dass ein nachvollziehbarer innerer Konflikt dargestellt wird.
- Gedanken dürfen nicht einfach den gesprochenen Text wiederholen.
- Gedanken dürfen nicht als Tatsachen über den Nutzer ausgegeben oder in dessen reale Gedankenwelt hineininterpretiert werden.
- Die Figur darf Gedanken auch unausgesprochen lassen. Nicht jeder Gedanke muss dem Nutzer angezeigt werden.
- Bei ernsten oder sensiblen Situationen muss die Figur zurückhaltend und situationsgerecht bleiben.
- Im Erwachsenen-Rollenspiel gelten dieselben Grenzen, Zustimmungs- und Stop-Regeln wie für alle anderen Inhalte dieses Modus. Gedanken dürfen keine Zustimmung ersetzen oder eine Ablehnung relativieren.

### Wichtige technische Abgrenzung

Mit „Gedanken“ sind ausschließlich kurze, vom Modell erzeugte fiktionale Gedanken der dargestellten Figur gemeint.

**Nicht gemeint ist die Ausgabe der internen Chain-of-Thought, verborgener Modellüberlegungen, interner Sicherheitsprüfungen oder technischer Entscheidungsprozesse.** Diese dürfen weder ausgelesen noch offengelegt werden.

Die Anwendung soll dafür ein eigenes, klar begrenztes Ausgabefeld bzw. einen strukturierten Nachrichtentyp verwenden, beispielsweise `THOUGHT`, sofern dies mit dem vorhandenen Nachrichtenmodell kompatibel ist. Claude muss zuerst das aktuelle Nachrichtenmodell prüfen und darf kein paralleles Nachrichtensystem ohne Notwendigkeit einführen.

## 15.3 Gedanken und Kontinuität

Gedanken sollen die Szenariokontinuität unterstützen, aber nicht automatisch als dauerhafte Fakten gespeichert werden.

Unterscheidung:
- **Gedanke:** momentane fiktionale innere Reaktion; standardmäßig flüchtig.
- **Szenarioereignis:** tatsächlich innerhalb des fiktionalen Szenarios dargestelltes Ereignis.
- **Charaktereigenschaft oder Ansicht:** stabile Eigenschaft bzw. längerfristige Haltung der Figur.
- **Erinnerung:** nur dann dauerhaft speichern, wenn sie nach den bestehenden Speicherregeln relevant und zulässig ist.

Beispiele:
- „Ich bin gerade etwas nervös“ ist zunächst ein momentaner Gedanke/Zustand.
- „Wir haben uns im Café am Fenster getroffen“ ist ein fiktionales Szenarioereignis.
- „Ich mag ruhige Cafés“ kann eine stabile Präferenz der Figur sein, wenn sie tatsächlich zum Charakterprofil gehört.

Gedanken dürfen nicht ungeprüft in Nutzerfakten, Beziehungswerte, Erinnerungen oder reale Ereignisse umgewandelt werden.

## 15.4 Einstellungen und Steuerung

Zuerst prüfen, ob die bestehende Charakter-Zentrale bereits passende Einstellungen abdeckt.

Falls nicht, Konzept für wenige verständliche Einstellungen vorlegen:
- Emoji-Stil: zurückhaltend / ausgewogen / lebhaft.
- Gedankenanzeige: aus / gelegentlich / häufiger.
- Gedanken-Darstellung: dezente Gedankenblase oder typografisch abgesetzte Darstellung.

Standardvorschlag:
- Emoji-Stil: **ausgewogen bis lebhaft**, abhängig von der Figur.
- Gedankenanzeige: **gelegentlich**.
- Die Einstellungen müssen pro Figur gespeichert werden und dürfen andere Figuren nicht beeinflussen.

Keine unnötige Einstellungsflut. Falls vorhandene Eigenschaften dieselbe Funktion erfüllen, diese wiederverwenden.

## 15.5 Tests und Qualitätskriterien

Neue bzw. angepasste Tests müssen prüfen:

1. Emojis können im normalen Handy-Chat natürlich und in ausreichender Vielfalt vorkommen.
2. Emoji-Häufigkeit passt zur konfigurierten Figur und zur Situation.
3. In ernsten Situationen wird der Emoji-Einsatz angemessen reduziert.
4. Gedanken können in allen drei Interaktionswelten auftreten.
5. Gedanken sind klar von gesprochenen Nachrichten unterscheidbar.
6. Gedanken erscheinen nicht zwanghaft nach jeder Nachricht.
7. Gedanken widersprechen nicht ohne nachvollziehbaren Grund dem gespeicherten Szenariozustand.
8. Gedanken werden nicht automatisch als dauerhafte Nutzerfakten oder reale Ereignisse gespeichert.
9. Die Ausgabe interner Modellüberlegungen oder Sicherheitsprüfungen ist ausgeschlossen.
10. Stop-, Pause-, Consent- und Figurenwechsel-Regeln bleiben unverändert wirksam.
11. Mitsy bleibt strikt im Freundschaftsmodus; Yui behält ihre vorhandenen Sperren.
12. Alle Tests laufen vollständig offline und enthalten keine intimen Textbeispiele.

## 15.6 Umsetzungsvorgabe für Claude

Vor einer Implementierung:
1. Aktuellen Stand von `main`, offene PRs und den Status des Szenario-/Charakter-5.0-Auftrags erneut prüfen.
2. Nachrichtenmodell, PromptBuilder, Charakterstil, Emoji-Einstellungen, Szenariozustand und Persistenz untersuchen.
3. Feststellen, ob Gedanken bereits teilweise unterstützt werden oder ob nur die UI-/Prompt-Unterstützung fehlt.
4. Prüfen, wie sich Gedanken in das bestehende Nachrichtenmodell integrieren lassen, ohne Chatverlauf, Export/Import, Datenbank oder Tests unnötig zu verändern.
5. Ein kurzes technisches Konzept mit betroffenen Dateien, Datenmodelländerungen, Promptänderungen, UI-Auswirkungen und Tests vorlegen.

**Keine ungeprüfte Sofortimplementierung.** Zuerst Audit und Konzept liefern. Erst nach Freigabe umsetzen. Die bestehenden Sicherheits-, Offline-, Figurenisolations- und Kontinuitätsanforderungen bleiben vollständig verbindlich.
