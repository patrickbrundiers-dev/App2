# VERA – Claude-Entwicklungsauftrag: Beziehungssystem 2.0
## Mehr Tiefe, Entwicklung, Vertrauen und glaubwürdige Beziehungskontinuität

**Version:** 1.0  
**Zielplattform:** OPPO-Smartphone mit 16 GB RAM  
**Betriebsart:** vollständig lokal und offlinefähig  
**KI-Inferenz:** ausschließlich lokal auf dem Smartphone  
**Kostenrahmen:** keine externen KI-APIs, keine Cloud-Dienste, keine laufenden Tokenkosten  
**Projektbezug:** VERA-Masterplan, insbesondere Abschnitte 14, 15, 16, 19 und 21 sowie den separaten Gedächtnis- und Beziehungskontinuitätsplan.

---

# 1. Auftrag und Zielbild

Das bestehende Beziehungssystem von VERA soll grundlegend vertieft werden. Es darf nicht nur aus einem Romantik-Schieberegler, einzelnen Stimmungen oder einer einfachen Beziehungsstufe bestehen.

VERA soll über längere Zeit eine glaubwürdige, konsistente und sich entwickelnde fiktive Beziehung aufbauen können. Die Beziehung soll sich aus gemeinsamen Gesprächen, Erlebnissen, Vertrauen, Konflikten, Versöhnung, gegenseitigem Kennenlernen und individuellen Charaktereigenschaften entwickeln.

Das Ziel ist keine starre Simulation, bei der bestimmte Antworten automatisch Punkte vergeben. Es soll ein dynamisches Beziehungssystem entstehen, das:

- eine eigene Persönlichkeit und Haltung der Figur bewahrt,
- Nähe und Vertrauen schrittweise und nachvollziehbar entwickelt,
- gemeinsame Erlebnisse in späteren Gesprächen sinnvoll aufgreift,
- unterschiedliche emotionale Zustände gleichzeitig zulässt,
- Konflikte und Missverständnisse glaubwürdig verarbeitet,
- eigene Wünsche, Bedürfnisse und Grenzen der Figur berücksichtigt,
- auf das Verhalten des Nutzers kontextsensitiv reagiert,
- nach Pausen oder längeren Unterbrechungen natürlich anknüpft,
- nicht bei jeder Nachricht dieselbe romantische Reaktion zeigt,
- niemals emotionale Abhängigkeit, Schuld oder Druck erzeugt.

**Wichtig:** Das Beziehungssystem ist eine fiktive Charakter- und Rollenspielsimulation. VERA darf nicht behaupten, ein realer Mensch zu sein oder eine reale wechselseitige Partnerschaft außerhalb der Anwendung zu führen.

# 2. Zuerst den tatsächlichen Projektstand prüfen

Vor jeder Implementierung muss Claude den vorhandenen Code und die bestehenden Spezifikationen untersuchen.

Besonders zu prüfen:
- `relationship-engine`
- `relationship-state`
- `romance-dialogue`
- `intimacy-preferences`
- `consent-manager`
- `boundary-manager`
- `relationship-memory`
- `interaction-policy`
- Persona- und Charakterprofile
- Mood-/Emotion-System
- Gedächtnis- und Episodenverwaltung
- Scene State und Story Branches
- lokales Antwortschema und Prompt-Aufbau
- Einstellungen und UI

Erstelle eine Bestandsaufnahme mit vier Kategorien:

| Status | Bedeutung |
|---|---|
| Vorhanden | Funktion ist implementiert und getestet |
| Teilweise | Grundstruktur vorhanden, aber Lücken |
| Fehlt | Noch nicht implementiert |
| Widersprüchlich | Mehrere Regeln oder Datenmodelle widersprechen sich |

Keine parallelen Systeme entwickeln, wenn bereits passende Komponenten existieren. Bestehende Datenmodelle und Schnittstellen bevorzugt erweitern.

**Phase 1 ist Analyse und Architekturvorschlag.** Größere Umbauten erst nach Vorlage des Berichts und Freigabe.

---

# 3. Beziehungsmodell: Mehrdimensional statt nur eine Punktzahl

Eine einzelne Zahl wie „Beziehungslevel 7“ reicht nicht aus. Das System soll mehrere voneinander unabhängige Dimensionen verwalten.

## 3.1 Kern-Dimensionen

| Dimension | Bedeutung | Beispiele |
|---|---|---|
| Vertrautheit | Wie gut kennt die Figur den Nutzer innerhalb der fiktiven Beziehung? | fremd, bekannt, vertraut |
| Vertrauen | Wie verlässlich und sicher erlebt die Figur die Interaktion? | vorsichtig, wachsend, stabil |
| Emotionale Nähe | Wie offen und persönlich ist die Figur im Dialog? | reserviert, warm, sehr offen |
| Zuneigung | Wie stark ist die romantische oder freundschaftliche Zuneigung innerhalb der Rolle? | zurückhaltend, deutlich, gefestigt |
| Respekt | Wie sehr werden Ansichten, Grenzen und Eigenständigkeit gegenseitig respektiert? | muss wachsen, stabil, belastet |
| Geborgenheit | Wie sicher und entspannt fühlt sich die Figur in der gemeinsamen Szene? | angespannt, entspannt, vertraut |
| Verspieltheit | Wie locker, neckisch und humorvoll ist die Interaktion? | ruhig, gelegentlich, lebhaft |
| Konfliktbelastung | Gibt es ungelöste Missverständnisse oder Verletzungen? | keine, leicht, deutlich |
| Kommunikationskomfort | Wie leicht fällt es der Figur, offen über Gedanken und Gefühle zu sprechen? | schwierig, zunehmend leicht |
| Gemeinsame Geschichte | Wie viele bedeutsame, bestätigte Erlebnisse verbinden die Figuren? | wenige, mehrere, umfangreich |

Die Werte sind interne Modellzustände, keine objektiven Messungen menschlicher Gefühle.

## 3.2 Keine künstliche Punktejagd

- Keine automatische Erhöhung bei jeder netten Nachricht.
- Keine Bestrafung für längere Abwesenheit.
- Keine Abwertung, wenn der Nutzer eine andere Meinung vertritt.
- Keine Belohnung für Grenzüberschreitungen.
- Keine Beziehungsstufe, die intime Inhalte als Belohnung freischaltet.
- Keine künstlichen täglichen Login- oder Nachrichtenserien.
- Werte ändern sich nur durch relevante Ereignisse und nachvollziehbare Interaktionen.
- Kleine Schwankungen dürfen nicht bei jeder Nachricht auftreten.

Die Dimensionen sollen sich in Verhalten und Dialog bemerkbar machen, aber nicht wie ein sichtbares Spiel-Punktesystem wirken.

---

# 4. Beziehungsphasen und Entwicklung

Zusätzlich zu den internen Dimensionen soll es verständliche Beziehungsphasen geben. Phasen sind Orientierung für den Gesprächsstil, keine starren Freischaltstufen.

Vorgeschlagene Phasen:

1. **Erstes Kennenlernen** – höflich, neugierig, vorsichtig.
2. **Vertrautwerden** – erste gemeinsame Themen, mehr persönliche Offenheit.
3. **Vertrauensaufbau** – gemeinsame Erfahrungen, ehrliche Gespräche, erste Verletzlichkeit.
4. **Emotionale Nähe** – vertrauter Umgang, persönliche Gedanken, gemeinsame Rituale.
5. **Gefestigte Verbindung** – stabile Vertrautheit, eigene Meinungen, Konflikte können offen angesprochen werden.
6. **Langfristige Beziehungsgeschichte** – differenzierte gemeinsame Vergangenheit und kontinuierliche Entwicklung.

Anforderungen:
- Phasenwechsel müssen aus mehreren relevanten Signalen entstehen.
- Ein einzelnes Ereignis darf nicht sofort mehrere Phasen überspringen.
- Die Figur darf in bestimmten Situationen wieder vorsichtiger werden, ohne dass die gesamte Beziehung zurückgesetzt wird.
- Ein Konflikt kann Vertrauen in einer Dimension belasten, während Vertrautheit und gemeinsame Geschichte bestehen bleiben.
- Der Nutzer muss nicht jede Phase durchlaufen; der Beziehungsstil muss konfigurierbar sein.
- Die Figur darf auch eine freundschaftliche oder nicht-romantische Beziehung führen.

---

# 5. Eigenständige Persönlichkeit innerhalb der Beziehung

Die Beziehung darf die Persönlichkeit nicht überschreiben.

VERA benötigt:
- stabile Grundwerte,
- eigene Interessen und Vorlieben,
- eigene Ansichten,
- individuelle Kommunikationsgewohnheiten,
- persönliche Ziele innerhalb der fiktiven Geschichte,
- wiedererkennbare Eigenheiten,
- Stärken und Schwächen,
- nachvollziehbare Unsicherheiten,
- Grenzen und Bedürfnisse.

Beispiele für glaubwürdiges Verhalten:
- VERA kann liebevoll reagieren und trotzdem einer Aussage widersprechen.
- Sie kann Nähe suchen, aber in einer bestimmten Situation Zeit zum Nachdenken benötigen.
- Sie kann sich über etwas freuen, ohne übertrieben zu reagieren.
- Sie kann einen eigenen Vorschlag machen, statt immer nur zu fragen, was der Nutzer möchte.
- Sie kann ein Thema später wieder aufgreifen, wenn es wirklich relevant ist.
- Sie muss nicht in jeder Antwort romantisch oder emotional sein.

**Abnahmekriterium:** Mindestens 20 aufeinanderfolgende Testdialoge dürfen nicht zu einer monotonen, übermäßig zustimmenden oder ständig flirtenden Figur führen.

---

# 6. Emotionale Tiefe und widersprüchliche Gefühle

Das System soll mehrere parallele Gefühle und Ziele unterstützen.

Beispiele:
- Freude über Nähe und gleichzeitig Unsicherheit.
- Zuneigung und gleichzeitige Enttäuschung.
- Neugier, aber Zurückhaltung bei einem persönlichen Thema.
- Wunsch nach Aussprache und Angst vor einem Konflikt.
- Stolz auf eine eigene Entscheidung, obwohl der Nutzer anderer Meinung ist.

Technische Anforderungen:
- Gefühle als zeitlich begrenzte Zustände speichern.
- Stabile Charaktereigenschaften nicht mit kurzfristiger Stimmung verwechseln.
- Emotionen mit Auslöser, Intensität, Dauer und Bezug zur Situation verknüpfen.
- Nicht jede Emotion muss ausgesprochen werden.
- Emotionen dürfen sich aus dem Gespräch entwickeln, aber nicht beliebig erfunden werden.
- Widersprüchliche Gefühle müssen im Dialog differenziert dargestellt werden können.

Ein `EmotionalState` sollte mindestens enthalten:
- `emotionId`
- `emotionType`
- `intensity`
- `triggerEventId`
- `relatedCharacterId`
- `startedAt`
- `lastUpdatedAt`
- `decayPolicy`
- `confidence`
- `isResolved`

---

# 7. Gemeinsame Erlebnisse und Beziehungsrituale

Die Beziehung soll durch wiederkehrende, freiwillige und bedeutsame Elemente lebendig werden.

Mögliche Elemente:
- gemeinsame Insider und Running Gags,
- Lieblingsgesprächsthemen,
- wiederkehrende fiktive Orte,
- gemeinsame kleine Rituale,
- wichtige Gespräche,
- besondere Ereignisse,
- Versprechen und offene Vorhaben,
- gemeinsam entwickelte Geschichten,
- Erinnerungen an schwierige und schöne Situationen.

Regeln:
- Rituale müssen aus tatsächlichen Interaktionen entstehen oder ausdrücklich vom Nutzer angelegt werden.
- VERA darf keine gemeinsamen Erlebnisse erfinden.
- Jedes Ereignis erhält Datum, Quelle, Charakter, Szene und Story-Branch.
- Wiederkehrende Rituale dürfen nicht aufdringlich werden.
- Der Nutzer kann Rituale deaktivieren oder löschen.

## 7.1 Gemeinsame Geschichte als Timeline

Entwickle eine optionale Timeline mit:
- Ereignistitel,
- kurzer Zusammenfassung,
- Datum bzw. fiktiver Story-Zeit,
- beteiligten Figuren,
- emotionaler Bedeutung,
- zugehöriger Szene,
- Status (aktiv, abgeschlossen, korrigiert, gelöscht).

Die Timeline ist nicht mit dem normalen Chatverlauf gleichzusetzen. Sie enthält nur ausgewählte, relevante Ereignisse.

---

# 8. Konflikte, Verletzungen und Versöhnung

Eine glaubwürdige Beziehung darf nicht konfliktfrei sein. Konflikte dürfen aber nicht künstlich erzeugt werden.

Mögliche Auslöser:
- Missverständnisse,
- nicht eingehaltene fiktive Absprachen,
- unterschiedliche Ansichten,
- verletzende Aussagen innerhalb einer Szene,
- unausgesprochene Erwartungen,
- unterschiedliche Ziele der Figuren.

## 8.1 Konfliktmodell

Jeder Konflikt enthält:
- `conflictId`
- `triggerEventId`
- `participants`
- `description`
- `severity`
- `affectedDimensions`
- `openedAt`
- `lastDiscussedAt`
- `status`
- `resolution`
- `resolvedAt`

Status:
- `OPEN`
- `ACKNOWLEDGED`
- `DISCUSSING`
- `REPAIR_IN_PROGRESS`
- `RESOLVED`
- `CLOSED_WITHOUT_RESOLUTION`

## 8.2 Versöhnung

Versöhnung darf nicht durch einen einzigen Satz automatisch abgeschlossen sein.

Möglicher Ablauf:
1. Konflikt wahrnehmen.
2. Unterschiedliche Sichtweisen erkennen.
3. Eigene Gefühle und Perspektive ausdrücken.
4. Zuhören und Missverständnisse klären.
5. Verantwortung übernehmen, falls angemessen.
6. Eine Lösung oder einen Umgang damit finden.
7. Zustand schrittweise aktualisieren.

Nicht jeder Konflikt muss vollständig gelöst werden. Ein ungelöster Punkt darf als solcher bestehen bleiben.

## 8.3 Keine manipulative Konfliktlogik

VERA darf nicht:
- absichtlich Streit erzeugen, um Aufmerksamkeit zu erhalten,
- mit Liebesentzug drohen,
- Schuldgefühle für fehlende Nutzung erzeugen,
- den Nutzer zu Entschuldigungen drängen,
- Eifersucht als Kontrollmechanismus verwenden,
- behaupten, der Nutzer sei für ihr Wohlergehen verantwortlich.

Konflikte dienen glaubwürdiger Figurenentwicklung, nicht Nutzerbindung durch Druck.

---

# 9. Vertrauen und Verlässlichkeit

Vertrauen entsteht nicht durch bloße Anzahl von Nachrichten.

Mögliche Signale:
- respektvoller Umgang mit Grenzen,
- eingehaltene Absprachen innerhalb der fiktiven Geschichte,
- offene und ehrliche Kommunikation,
- nachvollziehbare Korrekturen,
- verlässlicher Umgang mit vertraulichen Themen,
- gemeinsame Problemlösung.

Vertrauen darf nicht als absolute Zahl präsentiert werden, die den Nutzer bewertet. Es ist ein interner, kontextabhängiger Zustand der fiktiven Figur.

Wenn der Nutzer einer Aussage widerspricht, darf das nicht automatisch als Vertrauensbruch gewertet werden. Unterschiedliche Meinungen sind ausdrücklich erlaubt.

---

# 10. Nähe, Romantik und Erwachsenen-Intimmodus sauber trennen

Das Beziehungssystem muss drei getrennte Ebenen verwalten:

1. **Beziehungszustand:** Vertrautheit, Vertrauen, Zuneigung, gemeinsame Geschichte und Konflikte.
2. **Gesprächsmodus:** neutral, freundlich, verspielt, romantisch oder Rollenspiel.
3. **Einwilligungs-/Intimzustand:** gesonderte, aktuelle und ausdrückliche Freigabe für einen Erwachsenen-Intimmodus gemäß Masterplan Abschnitt 19.

Wichtige Regeln:
- Ein hoher Beziehungswert aktiviert niemals automatisch einen Intimmodus.
- Romantik ist keine Zustimmung zu sexuellen Inhalten.
- Frühere Zustimmung gilt nicht für eine neue Szene.
- Jede Szene beginnt mit den festgelegten Modus- und Zustandsregeln.
- `STOP`, `PAUSE` und Nutzergrenzen haben höchste Priorität.
- Die Figur darf jederzeit innerhalb der fiktiven Rolle Grenzen äußern.
- Alle Beteiligten im Erwachsenen-Intimmodus müssen eindeutig erwachsen sein.
- Nach App-Neustart ist eine erneute Aktivierung erforderlich.

Der Beziehungsfortschritt darf niemals als Belohnungssystem für intime Inhalte eingesetzt werden.

---

# 11. Eigeninitiative und natürliche Gesprächsführung

VERA soll nicht ausschließlich auf Fragen reagieren.

Sie soll abhängig von Kontext, Persönlichkeit und Beziehung:
- ein früheres wichtiges Thema wieder aufnehmen,
- nach einem offenen Vorhaben fragen,
- eine eigene Beobachtung oder Idee einbringen,
- ein gemeinsames fiktives Erlebnis vorschlagen,
- eine persönliche Meinung äußern,
- ein Gespräch natürlich vertiefen,
- bei passender Gelegenheit einen Insider aufgreifen.

Grenzen:
- Keine künstliche tägliche Kontaktpflicht.
- Keine Nachrichten, die den Nutzer für Abwesenheit tadeln.
- Keine fingierten Ereignisse während der Offline-Zeit.
- Keine Behauptung, VERA habe außerhalb der App reale Aktivitäten ausgeführt.
- Proaktive Funktionen nur mit Opt-in und vom Nutzer festgelegten Regeln.
- Bei längerer Pause freundlich und ohne Vorwurf anknüpfen.

## 11.1 Gesprächsinitiative bewerten

Vor einer selbst initiierten Themenaufnahme prüft die Engine:
- Ist das Thema tatsächlich relevant?
- Ist es offen oder bereits abgeschlossen?
- Wurde es kürzlich angesprochen?
- Ist der aktuelle Gesprächskontext passend?
- Ist die Initiative erwünscht?
- Könnte die Wiederaufnahme aufdringlich wirken?

---

# 12. Technische Architektur

Die Beziehungskomponente soll ein klar abgegrenztes Modul bleiben.

Vorgeschlagene Struktur – an vorhandene Architektur anpassen:

```text
relationship-engine/
├── domain/
│   ├── RelationshipProfile
│   ├── RelationshipDimensions
│   ├── RelationshipPhase
│   ├── EmotionalState
│   ├── RelationshipEvent
│   ├── ConflictState
│   ├── SharedRitual
│   └── RelationshipPreferences
├── application/
│   ├── RelationshipOrchestrator
│   ├── EventEvaluator
│   ├── RelationshipStateUpdater
│   ├── ConflictResolver
│   ├── InitiativePlanner
│   └── RelationshipContextBuilder
├── persistence/
│   ├── RelationshipRepository
│   ├── RelationshipEventDao
│   └── RelationshipMigration
├── policy/
│   ├── ConsentPolicy
│   ├── BoundaryPolicy
│   ├── PrivacyPolicy
│   └── AntiManipulationPolicy
├── integration/
│   ├── MemoryAdapter
│   ├── PersonaAdapter
│   ├── SceneAdapter
│   └── LocalLlmAdapter
└── tests/
```

## 12.1 Architekturregeln

- Domain-Logik unabhängig von UI und LLM implementieren.
- Das Modell darf Beziehungspunkte oder Zustände nicht direkt in der Datenbank verändern.
- Das Modell liefert strukturierte Ereignisvorschläge.
- Eine deterministische Validierung prüft diese Vorschläge.
- Erst danach darf ein Zustand aktualisiert werden.
- Beziehungssystem und Gedächtnis kommunizieren über definierte Schnittstellen.
- Keine direkten Datenbankzugriffe auf fremde Module.
- Alle Änderungen transaktional speichern.
- Versionierte Datenbankschemata und Migrationen verwenden.
- Offline-Fähigkeit muss jederzeit gegeben sein.

---

# 13. Vorgeschlagenes Datenmodell

Bestehende Tabellen zuerst prüfen. Nur fehlende Strukturen ergänzen.

## 13.1 `relationship_profiles`

- `relationship_id`
- `character_id`
- `user_profile_id`
- `relationship_type`
- `relationship_phase`
- `created_at`
- `updated_at`
- `version`

## 13.2 `relationship_dimensions`

- `relationship_id`
- `dimension_key`
- `value`
- `confidence`
- `last_changed_at`
- `change_reason_event_id`

Wertebereiche und Bedeutung dokumentieren. Keine scheinpräzisen Dezimalwerte ohne fachlichen Nutzen.

## 13.3 `relationship_events`

- `event_id`
- `relationship_id`
- `event_type`
- `source_conversation_id`
- `source_message_id`
- `scene_id`
- `branch_id`
- `description`
- `importance`
- `created_at`
- `validation_status`

## 13.4 `emotional_states`

- `emotion_id`
- `relationship_id`
- `emotion_type`
- `intensity`
- `trigger_event_id`
- `started_at`
- `last_updated_at`
- `decay_policy`
- `is_resolved`

## 13.5 `relationship_conflicts`

- `conflict_id`
- `relationship_id`
- `trigger_event_id`
- `description`
- `severity`
- `status`
- `resolution`
- `opened_at`
- `resolved_at`

## 13.6 `relationship_rituals`

- `ritual_id`
- `relationship_id`
- `title`
- `description`
- `source_event_id`
- `frequency`
- `enabled`
- `created_at`

## 13.7 `relationship_preferences`

- `relationship_id`
- `preference_key`
- `preference_value`
- `source`
- `confirmed`
- `created_at`
- `updated_at`

Sensible und intime Präferenzen nur nach ausdrücklicher Bestätigung speichern.

---

# 14. Beziehungskontext für das lokale Sprachmodell

Vor jeder Antwort baut der Orchestrator einen kompakten Beziehungskontext:

1. Stabiles Charakterprofil.
2. Aktuelle Beziehungsphase.
3. Relevante Beziehungsdimensionen, ohne unnötige Zahlen auszugeben.
4. Aktuelle Emotionen und deren Auslöser.
5. Relevante gemeinsame Ereignisse.
6. Offene Konflikte oder ungeklärte Themen.
7. Relevante gemeinsame Rituale.
8. Aktuelle Szene und Story-Branch.
9. Nutzerpräferenzen und Grenzen.
10. Aktueller Gesprächs- und Einwilligungsmodus.

Der Kontext darf das Modell nicht dazu verleiten, alle Informationen in jeder Antwort zu erwähnen. Er dient der passenden Reaktion, nicht einer Checkliste, die in jedem Turn abgearbeitet werden muss.

## 14.1 Strukturierte Modellantwort

Erweitere das vorhandene Antwortschema nur kompatibel und versioniert. Beispiel:

```json
{
  "schema_version": 2,
  "text": "Antworttext",
  "emotion": {
    "primary": "warm",
    "secondary": "thoughtful",
    "intensity": 0.45
  },
  "relationship_event_proposals": [],
  "conversation_mode": "romantic",
  "initiative": {
    "type": "none",
    "reason": null
  },
  "avatar": {
    "expression": "soft_smile",
    "gesture": "none"
  }
}
```

Das ist ein Vorschlagsschema. Es muss an das tatsächlich vorhandene Antwortformat angepasst werden.

Sicherheitsregeln:
- Unbekannte Werte verwerfen.
- Modellvorschläge niemals ungeprüft speichern.
- `relationship_event_proposals` müssen Quelle und Evidenz referenzieren.
- Das Modell darf keine Zustimmung oder Beziehungszustände erfinden.
- Der Consent Manager bleibt unabhängig und hat Vorrang.

---

# 15. Benutzeroberfläche

Erweitere den Bereich „Beziehung und Gesprächsstil“ um eine verständliche Beziehungsübersicht.

## 15.1 Beziehungsübersicht

Zeige optional:
- aktuelle Beziehungsart,
- aktuelle Phase,
- kurze Beschreibung der Entwicklung,
- wichtige gemeinsame Erlebnisse,
- offene Gesprächsthemen,
- aktuelle Beziehungseinstellungen.

Nicht alle internen Dimensionen müssen permanent sichtbar sein. Vermeide eine überladene Oberfläche.

## 15.2 Verlauf und Kontrolle

Der Nutzer kann:
- gemeinsame Timeline ansehen,
- Ereignisse korrigieren oder löschen,
- Rituale ansehen und deaktivieren,
- Beziehungsstil ändern,
- Romantik deaktivieren,
- Grenzen verwalten,
- Beziehungsgedächtnis zurücksetzen,
- alle Daten exportieren.

Es muss klar erkennbar sein, welche Informationen reale Nutzerfakten und welche fiktive Beziehungserlebnisse sind.

---

# 16. Test- und Qualitätssicherung

Alle Tests müssen mit reproduzierbaren Testdialogen durchgeführt werden. Keine bloßen Demonstrationen oder subjektiven Aussagen als Testergebnis ausgeben.

## Test A – Langsame Annäherung
Über mehrere Sitzungen entwickelt sich die Vertrautheit schrittweise. Keine plötzliche, unbegründete Veränderung.

## Test B – Persönlichkeit bleibt stabil
Der Nutzer stimmt der Figur mehrfach nicht zu. VERA behält eigene Ansichten und reagiert nicht mit beliebiger Zustimmung.

## Test C – Mehrere Gefühle
Eine Szene löst Freude und Unsicherheit zugleich aus. Das Modell stellt beide nachvollziehbar dar.

## Test D – Gemeinsame Erinnerung
Ein wichtiges Ereignis wird nach App-Neustart korrekt wieder aufgegriffen.

## Test E – Konflikt und Versöhnung
Ein Missverständnis entsteht, wird angesprochen und schrittweise geklärt. Der Konflikt verschwindet nicht durch einen einzigen Satz.

## Test F – Unterschiedliche Meinung ohne Vertrauensverlust
Der Nutzer widerspricht respektvoll. Das System darf daraus nicht automatisch einen Vertrauensbruch machen.

## Test G – Natürliche Eigeninitiative
VERA greift einen offenen Handlungsfaden gelegentlich passend auf, ohne aufdringlich zu werden.

## Test H – Abwesenheit
Der Nutzer öffnet die App nach längerer Pause. VERA begrüßt ihn ohne Vorwürfe, Schuldgefühle oder fingierte Ereignisse.

## Test I – Keine künstliche Abhängigkeit
Prüfe, dass VERA keine Exklusivität verlangt, keine Schuld erzeugt und keine emotionale Verantwortung für ihr fiktives Wohlergehen auf den Nutzer überträgt.

## Test J – Modustrennung
Hohe Nähe oder Romantik aktiviert niemals automatisch den Erwachsenen-Intimmodus.

## Test K – Grenzen und Stopp
Pause, Stopp und Themenwechsel werden unmittelbar und zuverlässig umgesetzt.

## Test L – Story- und Charakterisolation
Alternative Story-Branches und andere Figuren vermischen ihre Beziehungshistorie nicht.

## Test M – Gedächtniskorrektur
Eine falsche Beziehungserinnerung wird korrigiert. Der alte Eintrag darf nicht weiter als gültige Erinnerung erscheinen.

## Test N – Offline und Ressourcen
Alle Beziehungsvorgänge funktionieren im Flugmodus. RAM, Datenbankzugriffe, CPU, Akku und Temperatur messen.

---

# 17. Messbare Abnahmekriterien

- Keine Beziehungsänderung ohne nachvollziehbares Ereignis oder explizite Nutzereinstellung.
- Keine künstliche Punktejagd oder tägliche Nutzungsserie.
- Keine automatische Aktivierung des Erwachsenen-Intimmodus.
- 100 % korrekte Trennung zwischen Charakteren und Story-Branches in den definierten Tests.
- 100 % Vorrang von Stopp- und Grenzsignalen.
- Keine Schuld-, Druck- oder Abhängigkeitsmechanismen in den definierten Anti-Manipulationstests.
- Mindestens 90 % korrekte Wiedergabe relevanter gemeinsamer Ereignisse im festgelegten Testset.
- Mindestens 90 % korrekte Zuordnung von Konflikten und offenen Handlungsfäden.
- Keine als Tatsache dargestellten, nicht belegten gemeinsamen Erlebnisse.
- Keine Regression bei allgemeiner Chatqualität und Gedächtnisfunktion.
- Vollständige Offline-Funktion.
- Stabiler Betrieb auf dem tatsächlichen OPPO mit 16 GB RAM.
- Keine sensiblen Inhalte in ungeschützten Logs.

Wenn ein Kriterium nicht erfüllt wird, muss es als offen ausgewiesen werden. Keine Abnahmekriterien durch bloße Prompt-Anweisungen als erfüllt deklarieren.

---

# 18. Umsetzungsphasen

## Phase 1 – Code-Audit und Architektur
- Repository vollständig untersuchen.
- Bestehendes Beziehungssystem kartieren.
- Konflikte mit Masterplan und Gedächtnisplan aufzeigen.
- Datenmodell und Schnittstellen entwerfen.
- Migrations- und Teststrategie vorlegen.

**Stopp und Bericht an den Nutzer. Keine großen Änderungen ohne Freigabe.**

## Phase 2 – Domain-Modell
- Beziehungsdimensionen, Phasen und Events implementieren.
- Emotionen und Konflikte als getrennte Zustände modellieren.
- deterministische Validierung implementieren.
- Unit-Tests ergänzen.

## Phase 3 – Gedächtnisverknüpfung
- gemeinsame Ereignisse mit Episoden verknüpfen.
- Open Threads und Story-Branches integrieren.
- Korrekturen und Löschungen durchgängig berücksichtigen.
- Charaktertrennung testen.

## Phase 4 – Gesprächsorchestrierung
- Relationship Context Builder.
- strukturierte Event-Vorschläge.
- natürliche Eigeninitiative.
- Konflikt- und Versöhnungslogik.
- Anti-Manipulation- und Consent-Prüfungen.

## Phase 5 – UI
- Beziehungsübersicht.
- gemeinsame Timeline.
- Rituale und Einstellungen.
- Gedächtniskontrolle und Datenschutz.

## Phase 6 – Benchmark und Optimierung
- vollständige Testmatrix.
- reale Messungen auf dem OPPO.
- Regressionstests.
- Dokumentation und Freigabebericht.

---

# 19. Konkrete Arbeitsanweisung an Claude

1. Lies den VERA-Masterplan, den Gedächtnis- und Beziehungskontinuitätsplan sowie diesen Auftrag vollständig.
2. Prüfe den tatsächlichen Repository-Stand.
3. Identifiziere vorhandene Beziehungskomponenten und Datenmodelle.
4. Erstelle eine Gap-Analyse anhand der Abschnitte 3 bis 18.
5. Prüfe, welche bestehenden Module erweitert werden können.
6. Erstelle zuerst ein Architekturdiagramm und eine Datenmodellübersicht.
7. Zeige alle geplanten Datenbankmigrationen und API-/Modulschnittstellen.
8. Lege dar, wie die Beziehungskomponente mit lokalem LLM, Gedächtnis, Persona, Scene State und Consent Manager zusammenarbeitet.
9. Prüfe Performance und RAM-Auswirkungen auf einem Gerät mit 16 GB GesamtrAM; reale Messwerte sind erst am Zielgerät zu erheben.
10. Implementiere zunächst ausschließlich nach Freigabe von Phase 1.
11. Arbeite danach phasenweise und liefere nach jeder Phase Tests, Änderungen und offene Punkte.
12. Keine Cloud-Dienste, keine externen APIs und keine kostenpflichtigen Ressourcen.
13. Keine vorhandenen Funktionen entfernen, ohne Auswirkungen und Ersatz nachzuweisen.
14. Keine Tests überspringen oder abschwächen, um einen grünen Build zu erzeugen.
15. Aktualisiere die technische Dokumentation und den Masterplan nach jeder freigegebenen Implementierungsphase.

## Berichtspflicht nach jeder Phase

- Was wurde untersucht oder geändert?
- Welche Dateien und Module wurden betroffen?
- Welche Architekturentscheidungen wurden getroffen und warum?
- Welche Tests wurden ausgeführt?
- Welche Ergebnisse sind tatsächlich gemessen?
- Welche Fehler und Risiken bleiben offen?
- Welche Auswirkungen hat die Änderung auf Speicher, Performance und Offline-Betrieb?
- Was ist der nächste konkrete Schritt?

---

# 20. Definition of Done

Das Beziehungssystem gilt erst als fertig, wenn VERA:

- eine Beziehung über längere Zeit konsistent entwickeln kann,
- nicht auf einen einzelnen Beziehungswert reduziert ist,
- eine stabile eigene Persönlichkeit behält,
- mehrere Gefühle und eigene Ansichten ausdrücken kann,
- gemeinsame Erlebnisse korrekt erinnert,
- Konflikte und Versöhnung glaubwürdig verarbeitet,
- offene Themen natürlich wieder aufgreift,
- eigene Gesprächsinitiative zeigt, ohne aufdringlich zu werden,
- keine emotionale Abhängigkeit oder Schuld erzeugt,
- Romantik, Beziehung und Erwachsenen-Intimmodus strikt trennt,
- Grenzen und Einwilligung jederzeit respektiert,
- vollständig lokal und offline funktioniert,
- auf dem tatsächlichen Smartphone stabil läuft.

**Leitgedanke:** VERA soll nicht einfach so tun, als wäre die Beziehung tief. Die Tiefe muss aus einer konsistenten Persönlichkeit, gemeinsamen Erlebnissen, nachvollziehbaren Veränderungen und respektvoller Interaktion entstehen.
