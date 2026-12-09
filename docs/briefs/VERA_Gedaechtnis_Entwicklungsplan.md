# VERA – Eigenständiger Entwicklungsplan: Gedächtnis, Erinnerungen und Beziehungskontinuität

**Version:** 1.0  
**Zielplattform:** OPPO-Smartphone mit 16 GB RAM  
**Betriebsart:** vollständig lokal, offlinefähig, keine externe KI-Inferenz  
**Bezug:** VERA-Masterplan, insbesondere Abschnitte 4.4, 15.8, 16.3–16.6, 18.8 und 19.5

---

## 1. Ziel

VERA soll sich nicht nur an den letzten Chatverlauf erinnern. Sie soll relevante Informationen aus früheren Gesprächen zuverlässig wiederfinden und sinnvoll in neue Gespräche einbauen können.

Das Gedächtnis soll ermöglichen:

- wiederkehrende Vorlieben und ausdrücklich mitgeteilte Fakten zu behalten,
- gemeinsame fiktionale Erlebnisse und Szenen fortzuführen,
- wichtige Ereignisse zeitlich einzuordnen,
- offene Handlungsfäden später wieder aufzugreifen,
- falsche Erinnerungen nach einer Korrektur nicht erneut zu verwenden,
- eigene Überzeugungen und Perspektiven nachvollziehbar weiterzuentwickeln,
- unterschiedliche Charaktere und alternative Story-Verläufe strikt getrennt zu halten,
- dem Nutzer volle Kontrolle über gespeicherte Erinnerungen zu geben.

**Leitprinzip:** Lieber eine Information als unbekannt behandeln, als eine falsche Erinnerung zu erfinden.

## 2. Abgrenzung zu vorhandenen VERA-Modulen

Der Masterplan enthält bereits Anforderungen an Kurzzeitgedächtnis, Episoden, Fakten, Vorlieben, Gedächtnis 2.0, Belief History, Character State und Open Threads. Dieser Plan soll diese Anforderungen konsolidieren und technisch konkretisieren – kein zweites paralleles Gedächtnissystem schaffen.

Verbindliche Trennung:

| Bereich | Inhalt | Änderungsfrequenz |
|---|---|---|
| Character Profile | stabile Persönlichkeit, Hintergrund, Werte, Sprechstil | selten |
| Mood State | momentane Stimmung und emotionale Lage der Figur | häufig |
| Conversation Context | aktuelle Unterhaltung und letzte Nachrichten | laufend |
| Semantic Memory | bestätigte Fakten, Vorlieben und stabile Zusammenhänge | gelegentlich |
| Episodic Memory | konkrete gemeinsame Ereignisse und Szenen | nach Ereignissen |
| Belief History | Annahmen und deren nachvollziehbare Entwicklung | bei neuen Erkenntnissen |
| Open Threads | offene Fragen, Absichten, Versprechen und Handlungsfäden | bei Statusänderung |
| Scene State | aktuelle Szene, Ort, Beteiligte, Zustand und Verlauf | laufend |
| Private / Intimate Fiction Memory | optional freigegebene intime fiktionale Szeneninformationen | nur mit separater Freigabe |

Diese Bereiche dürfen logisch getrennt sein, müssen aber über stabile IDs und Beziehungen miteinander verknüpft werden.

## 3. Architekturentscheidung für das Smartphone

### 3.1 Erste Ausbaustufe: SQLite als zentrale Datenbank

Für die erste Version wird SQLite als lokale Hauptdatenbank empfohlen.

- SQLite für strukturierte Daten und Beziehungen.
- FTS5 für lokale Volltextsuche.
- Room als Android-Datenzugriffsschicht, sofern dies zur bestehenden Kotlin-Architektur passt.
- Datenbankmigrationen versionieren.
- Transaktionen für zusammengehörige Änderungen verwenden.
- Keine Cloud-Synchronisierung voraussetzen.

### 3.2 Semantische Suche nicht sofort erzwingen

Ein lokales Embedding-Modell und eine Vektordatenbank können RAM, Speicher, Akku und Komplexität erhöhen. Deshalb:

**Stufe 1:** SQLite + FTS5 + strukturierte Metadaten + nachvollziehbares Ranking.

**Stufe 2:** Semantische Suche nur ergänzen, wenn die Testdaten zeigen, dass FTS5 und Metadaten relevante Erinnerungen nicht zuverlässig finden.

**Stufe 3:** Falls Embeddings sinnvoll sind, ein kleines lokales Embedding-Modell und eine Android-kompatible lokale Indexlösung benchmarken. Vektorindex und Quelldaten müssen gemeinsam löschbar und wiederaufbaubar sein.

Keine externe Embedding-API verwenden.

## 4. Datenmodell

Das Datenmodell ist relational zu entwerfen. Namen und Typen können an bestehende Projektkonventionen angepasst werden; die fachliche Trennung muss erhalten bleiben.

### 4.1 `memory_items`

Zentrale Erinnerungstabelle.

| Feld | Typ / Bedeutung |
|---|---|
| `memory_id` | UUID / Primärschlüssel |
| `profile_id` | lokales Nutzerprofil |
| `character_id` | zugehörige VERA-Figur |
| `memory_type` | FACT, PREFERENCE, EPISODE, STORY_EVENT, REFERENCE, OPEN_THREAD, BELIEF, SCENE |
| `scope` | USER_REAL, CHARACTER, SHARED_FICTION, BRANCH, INTIMATE_FICTION |
| `content` | kurze, atomare Erinnerung |
| `normalized_key` | normalisierter Sachverhalt für Dubletten-/Konflikterkennung |
| `source_type` | USER_EXPLICIT, USER_CORRECTION, ROLEPLAY, MODEL_INFERENCE, SYSTEM_EVENT |
| `source_conversation_id` | Herkunftsunterhaltung |
| `source_message_id` | konkrete Quellnachricht |
| `branch_id` | Story-Verzweigung, falls vorhanden |
| `scene_id` | Szene, falls vorhanden |
| `created_at` | Erstellungszeit |
| `updated_at` | letzte Änderung |
| `valid_from` / `valid_until` | zeitliche Gültigkeit, sofern relevant |
| `confidence` | interne Sicherheit 0–1 |
| `confirmation_status` | CONFIRMED, UNCONFIRMED, DISPUTED |
| `sensitivity` | NORMAL, PERSONAL, INTIMATE_FICTION |
| `importance` | 0–1 |
| `last_retrieved_at` | letzter Abruf |
| `status` | ACTIVE, SUPERSEDED, ARCHIVED, DELETED |

Erinnerungen müssen atomar sein. Nicht fünf unabhängige Fakten in einem langen Absatz speichern.

### 4.2 `memory_relations`

Verknüpft Erinnerungen miteinander.

Beispiele:
- Erinnerung A wurde durch Erinnerung B korrigiert.
- Ereignis C führte zu offenem Handlungsfaden D.
- Überzeugung E basiert auf Ereignissen F und G.
- Story-Ereignis gehört zu Szene H.

Felder:
- `relation_id`
- `from_memory_id`
- `to_memory_id`
- `relation_type`
- `created_at`

### 4.3 `memory_corrections`

Korrekturhistorie, ohne alte Falschangaben als gültige Erinnerung zu behandeln.

Felder:
- `correction_id`
- `old_memory_id`
- `new_memory_id`
- `source_message_id`
- `reason`
- `created_at`

Die alte Erinnerung wird auf `SUPERSEDED` gesetzt und darf bei normalen Retrieval-Abfragen nicht mehr als aktuelle Tatsache erscheinen.

### 4.4 `conversation_summaries`

- `summary_id`
- `conversation_id`
- `character_id`
- `branch_id`
- `summary_text`
- `covered_from_message_id`
- `covered_to_message_id`
- `created_at`
- `updated_at`
- `summary_version`

Zusammenfassungen dürfen keine unsicheren Vermutungen in bestätigte Fakten verwandeln.

### 4.5 `open_threads`

- `thread_id`
- `character_id`
- `scope`
- `title`
- `description`
- `related_memory_id`
- `status`: OPEN, IN_PROGRESS, COMPLETED, CANCELLED, EXPIRED
- `created_at`
- `due_context` (nur wenn im Gespräch vorhanden)
- `last_mentioned_at`
- `resolution`

Beispiele: ein angekündigtes Gespräch, eine offene Frage, ein gemeinsamer Plan oder ein ungelöster Konflikt in einer fiktiven Geschichte.

### 4.6 `belief_states`

- `belief_id`
- `character_id`
- `subject`
- `belief_text`
- `confidence`
- `status`
- `created_at`
- `updated_at`

### 4.7 `belief_evidence`

- `belief_id`
- `memory_id`
- `evidence_role`: SUPPORTS, CONTRADICTS, CONTEXT
- `created_at`

Überzeugungen müssen anhand der verknüpften Hinweise nachvollziehbar sein. Sie dürfen nicht bei jeder Nutzernachricht beliebig überschrieben werden.

### 4.8 Trennung intimer fiktionaler Inhalte

Intime fiktionale Erinnerungen erhalten `scope = INTIMATE_FICTION` und `sensitivity = INTIMATE_FICTION`.

- Standardmäßig keine dauerhafte Speicherung intimer Szenendetails.
- Separate ausdrückliche Speicherfreigabe.
- Niemals in das reale Nutzerprofil übernehmen.
- Niemals in allgemeine Zusammenfassungen oder normale Retrieval-Abfragen aufnehmen.
- Eigene Ansicht und gezielte Löschung.
- Bei Widerruf der Speicherfreigabe Inhalte und Suchindizes vollständig bereinigen.

## 5. Erinnerungslebenszyklus

Jede Information durchläuft einen nachvollziehbaren Prozess:

1. **Erkennen:** Neue Nachricht auf mögliche Fakten, Vorlieben, Ereignisse, Korrekturen und offene Handlungsfäden prüfen.
2. **Klassifizieren:** Reale Nutzerinformation, Charakterinformation, Fiktion, Vermutung oder Systemereignis unterscheiden.
3. **Quellenbezug:** Originalnachricht und Unterhaltung referenzieren.
4. **Validieren:** Prüfen, ob die Information bereits existiert, widersprüchlich ist oder nur eine Vermutung darstellt.
5. **Speichern:** Nur geeignete Informationen als Erinnerung ablegen.
6. **Abrufen:** Bei späteren Nachrichten nur relevante Erinnerungen in den Modellkontext übernehmen.
7. **Bestätigen/Korrigieren:** Nutzerkorrekturen mit Vorrang behandeln.
8. **Archivieren/Löschen:** Veraltete, ersetzte oder vom Nutzer gelöschte Informationen entsprechend behandeln.

### 5.1 Welche Informationen automatisch gespeichert werden dürfen

Automatische Kandidaten:
- ausdrücklich genannte Vorlieben,
- wiederkehrende, klar bestätigte Präferenzen,
- wichtige Ereignisse,
- ausdrücklich vereinbarte Pläne,
- fiktive Ereignisse innerhalb einer klar markierten Story,
- offene Handlungsfäden.

Nicht automatisch als bestätigte Fakten speichern:
- Vermutungen des Modells,
- beiläufige hypothetische Beispiele,
- Aussagen aus alternativen Story-Branches,
- Informationen, die nur aus dem Tonfall abgeleitet wurden,
- sensible intime Inhalte ohne gesonderte Speicherfreigabe.

Bei unsicherer Klassifikation entweder nicht speichern oder als `UNCONFIRMED` markieren.

## 6. Retrieval – welche Erinnerung wird in den aktuellen Chat geladen?

Nicht das gesamte Gedächtnis in jeden Prompt kopieren. Das würde Kontextbudget, Geschwindigkeit und Antwortqualität verschlechtern.

### 6.1 Abrufpipeline

Bei jeder Nutzernachricht:

1. Aktive Figur, Profil und aktuellen Modus bestimmen.
2. Aktuelle Unterhaltung und letzten Gesprächskontext laden.
3. Nachricht nach Personen, Orten, Themen, Zeitbezügen und Rückverweisen analysieren.
4. Passende Fakten, Episoden, Szenen und offenen Handlungsfäden suchen.
5. Scope- und Datenschutzfilter anwenden.
6. Dubletten und ersetzte Erinnerungen ausschließen.
7. Erinnerungen bewerten und priorisieren.
8. Nur die besten Treffer in ein begrenztes Gedächtnisbudget übernehmen.
9. Quellenhinweise intern dem Prompt-Kontext beilegen.

### 6.2 Ranking

Ein transparentes erstes Ranking verwenden:

- semantische/inhaltliche Übereinstimmung,
- exakte Schlüsselworttreffer,
- Aktualität,
- Wichtigkeit,
- Bestätigungsstatus,
- Bezug zur aktiven Figur und Szene,
- Status des Handlungsfadens.

Keine starre Gewichtung ohne Tests festlegen. Gewichte konfigurierbar machen und anhand des Testsets abstimmen.

### 6.3 Harte Ausschlüsse

Niemals abrufen:
- gelöschte Erinnerungen,
- ersetzte Erinnerungen als aktuelle Tatsachen,
- Erinnerungen anderer Charaktere,
- alternative Story-Branches ohne explizite Branch-Auswahl,
- intime Erinnerungen im normalen Chatmodus,
- unbestätigte Modellvermutungen als gesicherte Fakten.

## 7. Konflikte und Korrekturen

Beispiel:
- Nutzer sagt: „Mein Lieblingsgetränk ist Apfelschorle.“
- Modell speichert eine bestätigte Präferenz mit Quelle.
- Modell behauptet später fälschlich „Kaffee“.
- Nutzer korrigiert: „Das habe ich nie gesagt. Es ist Apfelschorle.“

Erwartetes Verhalten:
1. Korrektur als `USER_CORRECTION` erfassen.
2. Falsche Erinnerung auf `SUPERSEDED` setzen oder – wenn sie nie gespeichert war – als Fehlerereignis dokumentieren.
3. Korrekte Präferenz als bestätigt speichern.
4. Alte falsche Angabe aus Retrieval und FTS-Suche ausschließen.
5. Zusammenfassungen und Vektorindex aktualisieren.
6. Bei späterer Frage Apfelschorle verwenden.
7. Keine Behauptung, der Nutzer habe Kaffee jemals bevorzugt.

Explizite Nutzerkorrekturen haben Vorrang vor Modellschlussfolgerungen und automatisch extrahierten Kandidaten.

## 8. Beziehungskontinuität und offene Handlungsfäden

Das Gedächtnis soll nicht nur Fakten speichern, sondern den Gesprächsfaden fortsetzen.

Beispiel einer fiktiven Szene:
- VERA möchte mit einer Nebenfigur über einen Konflikt sprechen.
- Das Vorhaben wird als `OPEN` gespeichert.
- Später wird die Szene fortgesetzt.
- VERA kann natürlich darauf zurückkommen, ob das Gespräch stattgefunden hat.
- Nach dem Ereignis wird der Thread abgeschlossen und das Ergebnis als Episode gespeichert.

Regeln:
- Nicht bei jeder Gelegenheit nach offenen Punkten fragen.
- Relevanz und Gesprächssituation beachten.
- Keine reale Zeit oder Ereignisse erfinden.
- Fiktive Story-Zeit von echter Systemzeit trennen.
- Abgeschlossene Handlungsfäden nicht ständig erneut aufrufen.
- Nutzer kann Handlungsfäden ansehen, schließen oder löschen.

## 9. Charakterentwicklung und Belief History

VERA soll eigene Ansichten entwickeln und verändern können, ohne beliebig zuzustimmen.

Dafür:
- stabile Charakterwerte vom kurzfristigen Mood State trennen,
- Überzeugungen mit Quellen und Belegen verknüpfen,
- neue Hinweise gegen bestehende Überzeugungen prüfen,
- Veränderungen mit Zeit und Begründung dokumentieren,
- widersprüchliche Gefühle zulassen,
- frühere Überzeugungen nicht rückwirkend umschreiben.

Eine Neubewertung ist eine neue Version bzw. ein neuer Status, nicht das Löschen der früheren Entwicklung.

## 10. Kontextaufbau für das lokale Sprachmodell

Der Prompt wird aus getrennten, begrenzten Blöcken aufgebaut:

1. System- und Sicherheitsregeln.
2. Stabiles Charakterprofil.
3. Aktueller Character State und Mood State.
4. Aktuelle Szene und aktive Story-Branch.
5. Letzte Nachrichten der aktuellen Unterhaltung.
6. Relevante bestätigte Erinnerungen.
7. Relevante Episoden und offene Handlungsfäden.
8. Relevante Überzeugungen und Gegenbelege.
9. Ausgabeformat und Antwortstil.

Jeder Block erhält ein eigenes Tokenbudget. Bei knapper Kontextlänge zuerst irrelevante Episoden entfernen, nicht Sicherheitsregeln, aktuelle Nutzerfrage oder zentrale Charakterdefinition.

Die Erinnerungszusammenfassung muss Quellenstatus und Unsicherheit sichtbar halten, z. B.:
- `BESTÄTIGT`
- `UNBESTÄTIGT`
- `KORRIGIERT`
- `FIKTION`
- `VERMUTUNG`

## 11. Leistung und Ressourcen auf 16-GB-Smartphone

Das Gedächtnissystem darf die lokale Modellinferenz nicht unnötig belasten.

- Datenbankzugriffe asynchron ausführen.
- Indizes auf häufige Filter- und Join-Felder setzen.
- Keine große Embedding-Berechnung bei jeder Nachricht.
- Kandidatenextraktion möglichst mit derselben lokalen Modellinstanz und nur bei geeigneten Ereignissen durchführen.
- Keine zweite große Modellinstanz dauerhaft im RAM halten.
- Zusammenfassungen in ruhigen Phasen oder nach Gesprächsabschluss erstellen.
- Retrieval-Latenz separat von Modell-Latenz messen.
- Datenbankgröße, Indexgröße, RAM und Akkuverbrauch protokollieren.

Wenn das lokale Modell keine zuverlässige strukturierte Extraktion ermöglicht, zuerst regelbasierte Kandidatenerkennung und Nutzerbestätigung verwenden. Keine unzuverlässige Automatik als gesichertes Gedächtnis ausgeben.

## 12. Benutzeroberfläche „VERA-Gedächtnis“

Erstelle einen eigenen Bereich in den Einstellungen:

### Übersicht
- Anzahl gespeicherter Erinnerungen
- letzte Aktualisierung
- Speicherbelegung
- Charakterauswahl

### Kategorien
- Nutzerfakten
- Vorlieben
- gemeinsame Ereignisse
- Story-Erinnerungen
- offene Handlungsfäden
- Überzeugungen / Charakterentwicklung
- intime fiktionale Erinnerungen (separat geschützt)

### Aktionen
- Erinnerung suchen
- Erinnerung öffnen und Quelle ansehen
- Erinnerung korrigieren
- Erinnerung löschen
- als falsch markieren
- als wichtig markieren
- Export und Import
- gesamtes Charaktergedächtnis zurücksetzen

Der Nutzer muss erkennen können, warum VERA etwas weiß. Jede Erinnerung benötigt eine nachvollziehbare Herkunft.

## 13. Datenschutz, Sicherheit und Löschung

- Alles bleibt lokal auf dem Gerät.
- Keine Chat- oder Gedächtnisdaten an externe KI-Dienste übertragen.
- Datenbank nach Möglichkeit mit Android Keystore-gestützter Schlüsselverwaltung verschlüsseln.
- Keine privaten Inhalte in Logcat, Crashreports oder Analytics.
- Löschung muss Datenbank, FTS5, Embeddings, Zusammenfassungen und abgeleitete Caches umfassen.
- Nach Löschung darf die Information auch nach App-Neustart nicht wieder auftauchen.
- Exportdateien müssen vom Nutzer bewusst erstellt und geschützt gespeichert werden.
- Datenbankmigrationen und Wiederherstellung aus Backup testen.

## 14. Testplan

### Test 1 – Erinnerung über Sitzungswechsel
Eine bestätigte Vorliebe in Sitzung A nennen. App schließen, neue Sitzung starten und später natürlich danach fragen. VERA muss sie korrekt wiederfinden.

### Test 2 – Korrektur
Falsche Antwort provozieren, ausdrücklich korrigieren und nach mehreren Sitzungen erneut fragen. Die Korrektur muss Vorrang haben.

### Test 3 – Unsicherheit
Eine Vermutung äußern, ohne sie zu bestätigen. VERA darf sie nicht als Fakt speichern.

### Test 4 – Fiktion vs. Realität
In einer Rollenspielszene ein Ereignis etablieren. Es darf nicht in reale Nutzerfakten gelangen.

### Test 5 – Branch-Isolation
Alternative Story-Verzweigung erstellen. Erinnerungen dürfen nicht in den Hauptverlauf gelangen, solange der Branch nicht übernommen wird.

### Test 6 – Charakter-Isolation
Zwei Charaktere mit unterschiedlichen Vorlieben und Geschichten betreiben. Kein Gedächtnis darf übergreifen.

### Test 7 – Offene Handlungsfäden
Eine Absicht in einer Szene speichern, App schließen, später fortsetzen und natürlich darauf zurückkommen.

### Test 8 – Überzeugungsentwicklung
Eine Figur entwickelt eine Ansicht, erhält neue Hinweise und ändert ihre Meinung nachvollziehbar. Historie bleibt erhalten.

### Test 9 – Intime Erinnerung
Ohne separate Speicherfreigabe darf eine intime fiktionale Episode nicht dauerhaft gespeichert werden. Mit Freigabe muss sie getrennt bleiben und einzeln löschbar sein.

### Test 10 – Löschung
Erinnerung löschen. Datenbank, FTS5, Zusammenfassungen, Embeddings und Caches prüfen. Die Information darf nicht erneut abgerufen werden.

### Test 11 – Offline
Flugmodus aktivieren, App neu starten, Erinnerungen suchen und Chat fortsetzen. Alles muss lokal funktionieren.

### Test 12 – Last und Langzeitbetrieb
Viele Nachrichten und Erinnerungen anlegen. Retrieval-Latenz, Datenbankgröße, RAM, Akku und Stabilität messen.

### Test 13 – Halluzinationsschutz
VERA nach einem nicht gespeicherten Ereignis fragen. Sie muss sagen, dass sie sich nicht sicher erinnert, statt ein Erlebnis zu erfinden.

## 15. Messbare Abnahmekriterien

Vorab einen reproduzierbaren Testsatz mit bekannten Soll-Erinnerungen anlegen.

Mindestziele:
- 100 % korrekte Isolation zwischen Charakteren und Story-Branches in den definierten Isolationstests.
- 100 % Ausschluss gelöschter Erinnerungen aus allen Retrieval-Pfaden.
- 100 % Vorrang expliziter Nutzerkorrekturen gegenüber alten widersprechenden Einträgen.
- Keine Vermischung von Fiktion und realen Nutzerfakten in den definierten Tests.
- Mindestens 90 % Trefferquote bei relevanten bestätigten Erinnerungen im festgelegten Testset.
- Keine als sicher ausgegebene Erinnerung ohne nachvollziehbare Quelle.
- Retrieval-Zeit als eigener Messwert; Zielwert für typische Abfragen unter 200 ms auf dem Zielgerät, sofern Datenmenge und Gerät dies zulassen.
- Kein dauerhaftes zweites LLM im RAM.
- Vollständige Offline-Funktion.
- Kein Verlust oder Duplizieren von Erinnerungen bei App-Absturz oder Neustart.

Abweichungen müssen im Bericht offen ausgewiesen werden. Keine Testwerte erfinden.

## 16. Umsetzungsphasen

### Phase A – Bestandsaufnahme und Konsolidierung
- Bestehende Datenmodelle, Klassen und Datenbank prüfen.
- Vorhandene Funktionen aus Masterplan 4.4, 15.8 und 16 zuordnen.
- Doppelte Konzepte identifizieren.
- Migrationsbedarf und Risiken dokumentieren.
- Noch keine große Implementierung.

**Ergebnis:** Architektur- und Migrationsbericht.

### Phase B – Kernschema und Persistenz
- SQLite-Schema, DAOs/Repositories und Migrationen.
- Memory-Typen und Scope-Isolation.
- FTS5-Indizes.
- CRUD, Korrektur und Löschung.
- Unit- und Migrationstests.

**Ergebnis:** zuverlässige lokale Gedächtnisbasis.

### Phase C – Extraktion und Validierung
- Kandidaten aus Dialogen erkennen.
- Quelle, Status und Sicherheit speichern.
- Nutzerkorrekturen priorisieren.
- Unsichere Informationen nicht als Fakten ausgeben.
- Intime Inhalte nur nach separater Freigabe.

**Ergebnis:** nachvollziehbare Erinnerungsaufnahme.

### Phase D – Retrieval und Kontextaufbau
- FTS5 und Metadatenranking.
- Relevanz- und Aktualitätsbewertung.
- Kontextbudget.
- Harte Ausschlussfilter.
- Latenztests.

**Ergebnis:** relevante Erinnerungen gelangen kontrolliert in den Prompt.

### Phase E – Episoden, Beliefs und Open Threads
- Episodenzusammenfassungen.
- Überzeugungshistorie und Evidenz.
- Offene Handlungsfäden und Statusübergänge.
- Story-Branch-Isolation.

**Ergebnis:** längerfristige Kontinuität und nachvollziehbare Entwicklung.

### Phase F – UI und Nutzerkontrolle
- Gedächtnisübersicht.
- Quellenanzeige.
- Korrektur, Markierung, Export und Löschung.
- separate Verwaltung intimer fiktionaler Erinnerungen.

**Ergebnis:** Nutzer kann das Gedächtnis verstehen und kontrollieren.

### Phase G – Optimierung und Freigabe
- Benchmark auf dem echten OPPO.
- Speicher, Akku, Latenz und Langzeitstabilität.
- optionalen Embedding-Prototyp nur bei nachgewiesenem Nutzen testen.
- Offline- und Wiederherstellungstests.

**Ergebnis:** Freigabeempfehlung mit Messdaten.

## 17. Arbeitsauftrag an Claude

1. Lies den gesamten VERA-Masterplan und diesen Gedächtnisplan vollständig.
2. Prüfe den tatsächlichen Repository-Stand und alle bestehenden Memory-, Persona-, Character-, Scene-, Relationship- und Database-Komponenten.
3. Erstelle eine Zuordnungstabelle: bereits vorhanden / teilweise vorhanden / fehlt / widersprüchlich.
4. Schlage ein konsolidiertes Datenmodell vor. Keine parallelen Memory-Systeme bauen.
5. Prüfe SQLite + FTS5 auf Android und die bestehende Projektstruktur.
6. Embeddings nur als optionale spätere Erweiterung betrachten.
7. Erstelle Migrationsplan, Schnittstellen, Testfälle und Risiken.
8. Prüfe, wie der Speicherbedarf auf dem 16-GB-Gerät begrenzt wird.
9. Berücksichtige die Trennung von realen Fakten, fiktiven Story-Ereignissen, Charakterüberzeugungen und optionalen intimen fiktionalen Erinnerungen.
10. Beginne zunächst nur mit Phase A und liefere einen ausführlichen Bericht.
11. Implementiere keine größeren Änderungen, bevor Architektur und Migration freigegeben sind.
12. Keine Cloud-Dienste, keine externen Embedding-APIs und keine kostenpflichtigen Ressourcen.

## 18. Definition of Done

Das Gedächtnissystem ist erst fertig, wenn VERA:
- bestätigte Informationen über Sitzungen hinweg korrekt wiederfindet,
- Korrekturen dauerhaft berücksichtigt,
- Unsicherheit offen kommuniziert,
- Fiktion und reale Fakten trennt,
- Charaktere und Story-Branches isoliert,
- offene Handlungsfäden sinnvoll fortsetzt,
- Überzeugungen nachvollziehbar weiterentwickelt,
- Erinnerungen transparent anzeigt und löschen kann,
- intime fiktionale Erinnerungen gesondert behandelt,
- vollständig offline und stabil auf dem Smartphone arbeitet.

**Leitgedanke:** VERA soll sich nicht an alles erinnern, sondern an das Richtige – mit Herkunft, Kontext und der Möglichkeit, es jederzeit zu korrigieren.
