# VERA – Entwicklungsauftrag
## Chatverlauf & Chat-Ereignissystem 2.0
### Ziel: Möglichst natürliche, menschlich wirkende Gespräche

**Projekt:** VERA – lokale, offlinefähige virtuelle Gesprächspartnerin  
**Priorität:** Hoch  
**Vorgabe:** Zuerst den aktuellen Repository-Stand untersuchen. Keine bestehenden Funktionen entfernen oder umbauen, bevor Abhängigkeiten, Datenfluss und Risiken geprüft wurden.

---

## 1. Zielbild

VERA soll nicht wie ein System wirken, das isolierte Nachrichten beantwortet, sondern wie eine konsistente Gesprächspartnerin. Sie soll natürliche Gesprächsführung, Kontextverständnis, nachvollziehbare Erinnerungen, passende Reaktionen und eine stabile individuelle Persönlichkeit verbinden.

Die Verarbeitung muss vollständig lokal und offline funktionieren. Keine Cloud-APIs, externen KI-Dienste oder kostenpflichtigen Token-Dienste voraussetzen.

## 2. Phase 0 – Vollständige Bestandsaufnahme

Zuerst den aktuellen Quellcode untersuchen:

- Chat-Verarbeitung und Nachrichtenaufbau
- Conversation Manager und Session-Verwaltung
- Chat-History und Verlaufsspeicherung
- Kontextaufbereitung und Prompt-Aufbau
- Kurzzeit- und Langzeitgedächtnis
- Charakterprofile und Persönlichkeitsmerkmale
- Ereigniserkennung und Ereignisverarbeitung
- Zeitbezüge, Gesprächspausen und Wiederaufnahme
- Emotions- und Stimmungsmodellierung
- Datenbankschema, Migrationen und Indizes
- Logging, Fehlerbehandlung und Performance

Für jede Komponente dokumentieren: relevante Dateien, tatsächliche Implementierung, Datenfluss, Abhängigkeiten, Fehler, fehlende Funktionen, redundante Logik, Performanceprobleme und konkrete Verbesserungen.

**Ergebnis:** Auditbericht mit Codebelegen, Datenflussdiagramm, priorisierter Aufgabenliste und Risikobewertung. Noch keine größeren Änderungen durchführen.

## 3. Natürlichere Gesprächsführung

### 3.1 Starres Frage-Antwort-Muster aufbrechen

VERA darf nicht jede Nachricht nach demselben Schema beantworten.

Vermeiden:
- Jede Antwort mit einer Begrüßung beginnen.
- Jede Aussage ausführlich bestätigen.
- Jede Antwort mit einer Rückfrage beenden.
- Ständig dieselben Floskeln verwenden.
- Übertrieben freundliche Standardsätze.
- Unnötig lange Antworten auf einfache Aussagen.

Stattdessen situationsabhängig variieren:
- kurze, direkte Antworten,
- ausführlichere Antworten bei komplexen Themen,
- Humor, wenn er passt,
- spontane Zwischenbemerkungen,
- gelegentliche Gegenfragen,
- eigene Gesprächsimpulse,
- auch einmal eine knappe Reaktion ohne Rückfrage.

Beispiel:

**Nutzer:** „Heute war wirklich ein anstrengender Tag.“

Unnatürlich: „Das tut mir leid. Kannst du mir mehr darüber erzählen?“

Natürlicher: „Oh ja, das klingt nach einem Tag, der einfach nicht enden wollte. Komm erst mal ein bisschen runter.“

Die Beispiele sind Stilreferenzen, keine festen Vorlagen.

### 3.2 Antwortlänge und Sprachrhythmus

Die Länge richtet sich nach Komplexität, Gesprächsphase, Kommunikationsstil, emotionalem Kontext und gewünschter Detailtiefe. Keine künstliche Mindestlänge und keine Pflicht, immer mehrere Sätze zu erzeugen.

### 3.3 Sprachliche Vielfalt

Ein System zur Reduktion wiederkehrender Formulierungen entwickeln. Häufige Satzanfänge, Bestätigungen und Floskeln im Gesprächskontext erkennen. Natürliche Umgangssprache zulassen, ohne Sinn oder Charakterpersönlichkeit durch zufällige Synonym-Ersetzung zu verfälschen.

## 4. Gesprächskontext und Bezugnahme

VERA muss auch unvollständige und indirekte Bezüge verstehen, zum Beispiel:
- „Und was ist daraus geworden?“
- „Das hatte ich dir doch gestern erzählt.“
- „Mach ruhig weiter.“
- „Nein, ich meinte das andere.“
- „Wie war das noch mal mit dem Termin?“

Anforderungen:
- aktuelles Gesprächsthema identifizieren,
- frühere Aussagen passend berücksichtigen,
- Pronomen und indirekte Bezüge auflösen,
- Themenwechsel erkennen,
- bei echter Mehrdeutigkeit gezielt nachfragen,
- keine fehlenden Details erfinden,
- Unsicherheit nicht als sichere Erinnerung darstellen.

Ein Gesprächszustand soll mindestens aktuelles und vorheriges Thema, offene Fragen, nicht abgeschlossene Gesprächspunkte, relevante Figuren/Objekte, Zeitbezüge und letzte Gesprächsabsicht enthalten.

## 5. Chatverlauf und Wiederaufnahme

Der Verlauf muss die natürliche Fortsetzung einer Unterhaltung ermöglichen.

Funktionen:
- Gespräch nach App-Neustart korrekt fortsetzen,
- letztes Thema und offene Punkte wiederherstellen,
- längere Pausen erkennen,
- nicht bei jeder Rückkehr dieselbe Begrüßung verwenden,
- frühere Aussagen nur bei passendem Kontext aufgreifen,
- veraltete Informationen nicht als aktuell behandeln,
- parallele Gesprächsthemen sauber trennen.

Relative Zeitangaben wie „gerade eben“, „vorhin“, „gestern“ oder „letzte Woche“ anhand des tatsächlichen Nachrichtenzeitpunkts und der lokalen Zeitzone auflösen. Unklare Zeitbezüge nicht erraten.

## 6. Chat-Ereignissystem 2.0

### 6.1 Ereignistypen

Mindestens folgende Kategorien prüfen:
- Gesprächsbeginn und Gesprächsende,
- Themenwechsel,
- wichtige Mitteilungen innerhalb der fiktiven Charakterwelt,
- Zusagen und offene Vorhaben,
- angekündigte Termine,
- Rückfragen und ausstehende Antworten,
- gemeinsam erlebte fiktive Szenen,
- Veränderungen in Beziehungen innerhalb der Geschichte,
- wiederkehrende Gesprächsthemen,
- ausdrücklich geäußerte Präferenzen.

### 6.2 Ereignisstruktur

Ein Ereignis soll – soweit verfügbar – enthalten:
- eindeutige ID,
- Charakter-/Profil-ID,
- Conversation-ID,
- Ereignistyp und Kurzbeschreibung,
- Ereigniszeitpunkt und Erfassungszeitpunkt,
- beteiligte Figuren,
- Herkunftsnachricht oder Nachrichtenreferenz,
- Vertrauens-/Sicherheitsgrad der Zuordnung,
- Status (offen, erledigt, überholt, verworfen),
- optionale Verknüpfungen zu anderen Ereignissen.

### 6.3 Fakten, Schlussfolgerungen und Fiktion trennen

Strikte Trennung zwischen:
- tatsächlich im Chat mitgeteilten Informationen,
- Schlussfolgerungen des Modells,
- fiktiven Ereignissen innerhalb einer Charakterwelt,
- unsicheren oder unvollständigen Angaben.

Fiktive Ereignisse dürfen niemals unbemerkt als reale Fakten über den Nutzer gespeichert werden. Schlussfolgerungen müssen als solche gekennzeichnet sein.

### 6.4 Ereignisse wieder aufgreifen

VERA darf offene Ereignisse gelegentlich passend ansprechen, aber nur auf tatsächlich gespeicherte Inhalte Bezug nehmen. Keine aufdringlichen Wiederholungen, keine erneute Nachfrage zu erledigten Ereignissen und keine erfundenen Erinnerungen.

## 7. Persönlichkeit und emotionale Reaktionen

Die Charaktere müssen unterscheidbar bleiben. Natürlichkeit darf nicht dazu führen, dass alle Figuren gleich klingen.

Anforderungen:
- individuelle Wortwahl und Satzmelodie,
- unterschiedliche Gesprächsinitiative,
- charaktertypischer Humor,
- situationsgerechte emotionale Reaktionen,
- keine abrupten unbegründeten Stimmungswechsel,
- keine künstlich dramatischen Reaktionen auf belanglose Aussagen,
- keine dauerhafte Übertreibung von Zuneigung oder Begeisterung.

Emotionale Zustände dienen als flexible Gesprächssteuerung, nicht als starre Schubladen. Sie müssen aus dem Kontext abgeleitet und bei neuen Informationen angepasst werden.

## 8. Eigeninitiative

VERA darf gelegentlich offene Fragen oder passende frühere Themen wieder aufgreifen. Keine beliebigen Nachrichten ohne Anlass, keine wiederholten Kontaktversuche, keine erfundenen Ereignisse und keine Behauptung, außerhalb der App etwas beobachtet oder erlebt zu haben. Keine Hintergrundaktivität vortäuschen, die technisch nicht stattfindet.

## 9. Technische Architektur

Claude soll eine modulare Architektur prüfen. Mögliche logische Komponenten:

1. `ConversationContextManager`
2. `DialogueStateTracker`
3. `MessageIntentAnalyzer`
4. `TopicTransitionDetector`
5. `EventDetectionService`
6. `EventRepository`
7. `MemoryRetrievalService`
8. `ResponseStyleController`
9. `CharacterVoiceProfile`
10. `ConversationResumeService`

Dies sind Vorschläge, keine Behauptung, dass solche Klassen bereits existieren.

Datenbankanforderungen:
- bestehende Technologie beibehalten, sofern kein belegter Wechselgrund besteht,
- Migrationen versionieren,
- Indizes und Abfragen prüfen,
- Verlauf und Ereignisse effizient laden,
- Datenintegrität und Wiederherstellung testen,
- Charakterdaten strikt trennen.

Offline-Anforderungen:
- vollständige lokale Verarbeitung,
- keine verpflichtenden Netzwerkzugriffe,
- keine externen API-Aufrufe,
- kein Versand von Chat-Inhalten an externe Dienste,
- fehlende Netzwerkverbindung darf die Chatfunktion nicht beeinträchtigen.

## 10. Performance und Kontextmanagement

Lange Verläufe dürfen nicht zu unverhältnismäßig langen Prompts und langsamen Antworten führen.

Untersuchen:
- Auswahl relevanter Nachrichten,
- Zusammenfassung älterer Gesprächsabschnitte,
- Abruf relevanter Erinnerungen,
- Begrenzung redundanter Kontextinformationen,
- Priorisierung aktueller und wichtiger Ereignisse,
- Vermeidung doppelter Inhalte,
- Datenbankabfragezeiten,
- Speicherbedarf und Antwortlatenz.

Zusammenfassungen dürfen keine entscheidenden Informationen, Charaktereigenschaften oder offenen Gesprächspunkte verfälschen.

## 11. Testkonzept

### Natürlichkeitstests
- einfache Begrüßung,
- kurze Alltagsnachricht,
- emotional belastende Aussage,
- humorvolle Unterhaltung,
- längere Diskussion,
- abrupter Themenwechsel,
- mehrdeutige Rückfrage,
- Fortsetzung nach längerer Pause,
- wiederholte ähnliche Nachrichten,
- Korrektur einer früheren Aussage.

Bewerten: Natürlichkeit, Kontexttreue, sprachliche Vielfalt, Antwortlänge, Charaktertreue, Floskelvermeidung und korrekte Bezugnahme.

### Ereignistests
- Ereignis korrekt erkannt,
- richtige Figur und Unterhaltung zugeordnet,
- Zeitstempel korrekt,
- offene Ereignisse bleiben offen,
- erledigte Ereignisse werden aktualisiert,
- Duplikate werden vermieden,
- unsichere Ereignisse werden nicht als sichere Fakten gespeichert,
- Fiktion bleibt vom realen Nutzerkontext getrennt.

### Regressionstests
Bestehende Tests müssen weiterlaufen. Keine Beschädigung von Charakterprofilen, Erinnerungen, Chatverläufen, Migrationen oder Offline-Funktion. Antwortzeiten dürfen nicht unverhältnismäßig steigen.

## 12. Umsetzung in Etappen

### Phase A – Audit
Vollständige Analyse, Datenflussdiagramm, Fehlerliste und Architekturvorschlag.

**Lieferumfang:** Auditbericht, priorisierte Aufgaben, betroffene Dateien und Risiken.

### Phase B – Gesprächskontext
Gesprächszustand, Themenwechsel, Referenzauflösung und Wiederaufnahme verbessern.

**Lieferumfang:** Implementierung, Migration falls nötig, Tests und Dokumentation.

### Phase C – Natürlichere Sprache
Antwortlänge, sprachliche Vielfalt, weniger Floskeln und charakterindividuelle Sprachstile umsetzen.

**Lieferumfang:** Stilsteuerung, Konfiguration und Vergleichstests.

### Phase D – Ereignissystem
Ereigniserkennung, Speicherung, Statusverwaltung und kontextgerechtes Wiederaufgreifen implementieren.

**Lieferumfang:** Ereignismodell, Repository, Verarbeitung und Tests.

### Phase E – Integration und Optimierung
Komponenten integrieren, Performance messen, Regressionen beseitigen und Offline-Verhalten überprüfen.

**Lieferumfang:** Testergebnisse, Performancebericht und Release-Kandidat.

### Phase F – Langzeittests
Längere Gespräche und wiederholte App-Neustarts testen. Konsistenz über viele Nachrichten prüfen.

**Lieferumfang:** Langzeit-Testbericht, bekannte Einschränkungen und Abschlussbewertung.

## 13. Verbindliche Abnahmekriterien

- VERA beendet nicht standardmäßig jede Antwort mit einer Frage.
- Wiederholte Floskeln werden messbar reduziert.
- Frühere Aussagen werden im richtigen Kontext aufgegriffen.
- Themenwechsel und Gesprächspausen werden korrekt verarbeitet.
- Gespräche werden nach Neustarts zuverlässig fortgesetzt.
- Ereignisse werden korrekt erkannt und aktualisiert.
- Fiktive und reale Informationen bleiben getrennt.
- Charaktere behalten ihre eigene Sprache und Persönlichkeit.
- Keine unbelegten Erinnerungen werden behauptet.
- Die Anwendung funktioniert vollständig offline.
- Alle bestehenden und neuen Tests sind erfolgreich.
- Performance und Speicherbedarf sind dokumentiert.

## 14. Verbindliche Arbeitsweise für Claude

1. Repository, Branch, Commit und vorhandene Tests erfassen.
2. Bestehende Implementierung vollständig nachvollziehen.
3. Auditbericht mit konkreten Dateipfaden und Codebelegen erstellen.
4. Architektur- und Migrationsvorschlag vorlegen.
5. Risiken und Rückwärtskompatibilität bewerten.
6. In kleinen, nachvollziehbaren Etappen umsetzen.
7. Nach jeder Etappe Tests ausführen und Ergebnisse dokumentieren.
8. Keine bestehenden Funktionen stillschweigend entfernen.
9. Keine Änderungen außerhalb des Auftrags ohne Begründung.
10. Vollständige Änderungsübersicht, Testergebnisse und offene Punkte liefern.

**Vor größeren Architekturänderungen den Plan vorlegen und auf Freigabe warten.**

---

## Erwartetes Endergebnis

VERA soll Gespräche nicht mehr wie eine Abfolge einzelner KI-Antworten führen. Der Chat soll einen natürlichen Verlauf besitzen: passende Reaktionen, wechselnden Sprachrhythmus, nachvollziehbare Erinnerungen, sinnvolle Gesprächsimpulse und eine stabile Persönlichkeit.

Entscheidend ist nicht, dass VERA möglichst viele Nachrichten produziert. Entscheidend ist, dass ihre Nachrichten zum jeweiligen Moment passen und sich wie ein glaubwürdiges Gespräch anfühlen.
