# VERA – Entwicklungsauftrag: Conversation Integrity & Context Consistency
## Prüfung wiederkehrender Antworten, korrekter Nachrichtenbezüge und zuverlässiger Kontextübergabe

**Priorität:** Kritischer Qualitätsfehler  
**Bereich:** Chat-Pipeline, Nachrichtenpersistenz, Kontextaufbau, Modellaufrufe, Antwortzuordnung und Caching  
**Vorgehen:** Zuerst reproduzieren und analysieren. Keine Codeänderungen ohne Freigabe.

---

## 1. Ziel

VERA muss zuverlässig auf die jeweils aktuelle Nutzernachricht antworten. Frühere Antworten oder Gesprächsinhalte dürfen nicht versehentlich erneut verwendet werden, wenn sie nicht zum aktuellen Kontext passen.

Die beiden bereitgestellten Lena-Screenshots zeigen dieselbe inhaltliche Antwort an unterschiedlichen Stellen im Chat:

> „Oh, du bist so lieb! 🥰 Du musst mir echt das Leben erleichtern. Ich hab heute schon drei verschiedene Sachen in den Wagen geworfen und bin jetzt mitten im Chaos. Wie läuft dein Donnerstag? Hast du heute was Spannendes vor oder bist du auch gerade am Entspannen? ✨“

In einem Screenshot folgt diese Antwort auf:
- Nutzer: „ja ich schicke es dir“

Im anderen Screenshot steht dieselbe Antwort nach einer anderen Gesprächssituation.

**Wichtig:** Die Screenshots belegen, dass derselbe Antworttext in zwei unterschiedlichen Gesprächskontexten angezeigt wird. Sie beweisen allein noch nicht, ob die Ursache im Sprachmodell, im Prompt, in der Kontextübergabe, im Cache oder in der Anzeige liegt. Claude muss die tatsächliche Ursache anhand des Quellcodes und reproduzierbarer Tests ermitteln.

## 2. Erwartetes Verhalten

Jede neue Antwort muss:
1. der richtigen Figur und dem richtigen Chat zugeordnet sein,
2. auf die tatsächlich letzte relevante Nutzernachricht reagieren,
3. den korrekten bisherigen Gesprächsverlauf verwenden,
4. keine unpassende alte Antwort wiederverwenden,
5. keine erfundenen Gesprächsdetails aus einem anderen Kontext übernehmen,
6. nur einmal verarbeitet und gespeichert werden,
7. nach App-Neustart und erneutem Öffnen korrekt angezeigt werden.

Beispiel:

Nutzer: „Ja, ich schicke es dir.“

Eine passende Reaktion könnte sein:
„Super, danke dir! 😊“

Eine Antwort über einen Einkaufswagen und die Frage nach dem Donnerstag wäre nur dann passend, wenn dieser Inhalt tatsächlich zum aktuellen Gespräch gehört.

## 3. Mögliche Fehlerquellen – systematisch prüfen

Nicht vorschnell eine Ursache unterstellen. Folgende Bereiche einzeln untersuchen:

### 3.1 Falscher oder veralteter Gesprächskontext
- Wird beim Erstellen des Prompts wirklich die richtige Conversation-ID verwendet?
- Werden Nachrichten aus einem vorherigen Chat versehentlich übernommen?
- Ist die Nachrichtenreihenfolge korrekt?
- Werden alte Nachrichten mehrfach in den Kontext eingefügt?
- Wird nach einem Charakterwechsel der vorherige Charakterkontext vollständig getrennt?
- Wird ein alter Szenen- oder Erlebniszustand erneut verwendet?

### 3.2 Cache und Antwortwiederverwendung
- Gibt es Prompt-Caching, Response-Caching oder eigene Zwischenspeicher?
- Ist der Cache-Key eindeutig genug?
- Berücksichtigt der Cache-Key mindestens Charakter-ID, Conversation-ID, letzte Nachrichten, Modellkonfiguration und relevante Prompt-Version?
- Kann eine Antwort aus einem anderen Gespräch oder einer früheren Anfrage zurückgegeben werden?
- Werden Cache-Einträge bei Kontextänderungen korrekt invalidiert?
- Gibt es einen Fallback, der versehentlich die letzte erfolgreiche Antwort zurückgibt?

Ein Cache darf keine Antwort liefern, wenn der zugrunde liegende Gesprächskontext nicht exakt dazu passt.

### 3.3 Doppelte oder konkurrierende Verarbeitung
- Wird dieselbe Nutzernachricht durch mehrere Trigger verarbeitet?
- Gibt es doppelte Listener, Observer oder Coroutine-Aufrufe?
- Werden Retries korrekt behandelt?
- Können zwei Modellanfragen gleichzeitig für dieselbe Nachricht laufen?
- Wird eine Antwort nach einem Retry doppelt gespeichert oder einer falschen Nachricht zugeordnet?
- Sind UI- und Backend-Verarbeitung sauber voneinander getrennt?

### 3.4 Nachrichten- und Antwortzuordnung
- Hat jede Nachricht eine stabile, eindeutige ID?
- Ist jede KI-Antwort eindeutig der auslösenden Nutzernachricht zugeordnet?
- Werden Datenbankabfragen korrekt nach Conversation-ID und Zeitstempel sortiert?
- Können gleiche oder ähnliche Zeitstempel die Reihenfolge verfälschen?
- Wird beim Aktualisieren der Chatoberfläche die richtige Nachricht ersetzt bzw. ergänzt?
- Können Paging oder Lazy-Loading Nachrichten aus verschiedenen Abschnitten vermischen?

### 3.5 Prompt-Aufbau und Modellverhalten
- Wird die letzte Nutzernachricht im Prompt eindeutig und vollständig übergeben?
- Sind Systemprompt, Charakterprompt, Memory, Szenariokontext und Chatverlauf sauber getrennt?
- Enthält ein Prompt alte Beispielantworten, die das Modell ungewollt wiederholt?
- Werden automatische Gesprächsöffner oder Standardfragen an jede Antwort angehängt?
- Gibt es Prompt-Regeln, die regelmäßig dieselben Dankes- oder Anschlussformulierungen erzeugen?
- Wird eine Antwort fälschlich als bereits erzeugter Inhalt in den nächsten Prompt eingefügt?

### 3.6 Persistenz und UI
- Ist die gespeicherte Antwort identisch mit der tatsächlich vom Modell gelieferten Antwort?
- Wird beim erneuten Öffnen des Chats eine alte Antwort erneut eingefügt?
- Gibt es doppelte Datenbankeinträge oder fehlerhafte Upserts?
- Zeigt die Oberfläche möglicherweise dieselbe gespeicherte Nachricht an zwei Positionen?
- Werden temporäre Streaming-Nachrichten nach Abschluss korrekt entfernt?

## 4. Technische Prüfanforderungen

Claude soll den vollständigen Ablauf einer Chatnachricht nachvollziehen:

1. Nutzer sendet Nachricht.
2. Nachricht erhält eine eindeutige ID.
3. Nachricht wird genau einmal persistiert.
4. Kontext wird für die richtige Figur und Unterhaltung aufgebaut.
5. Modellanfrage wird mit einer eindeutigen Request-ID gestartet.
6. Antwort wird genau dieser Anfrage zugeordnet.
7. Antwort wird genau einmal persistiert.
8. UI zeigt die gespeicherte Antwort genau einmal an.
9. Nach erneutem Öffnen wird derselbe korrekte Verlauf geladen.

Für jeden Schritt die konkreten Klassen, Methoden, Datenmodelle und Dateipfade dokumentieren.

### 4.1 Eindeutige IDs und Idempotenz

Prüfen und bei Bedarf ein Konzept vorschlagen für:
- `conversationId`
- `characterId`
- `userMessageId`
- `generationRequestId`
- `assistantMessageId`
- `createdAt`
- `replyToMessageId` bzw. eine gleichwertige Zuordnung

Doppelte Verarbeitung derselben Anfrage muss idempotent behandelt werden. Ein Retry darf nicht unkontrolliert eine zweite Antwort erzeugen.

### 4.2 Kontext-Protokollierung

Für Debug-Builds ein datensparsames Diagnoseprotokoll vorsehen:
- Conversation-ID (pseudonymisiert oder Test-ID),
- Character-ID,
- Nachrichten-ID,
- Request-ID,
- Anzahl und IDs der übergebenen Kontextnachrichten,
- Reihenfolge der Nachrichten,
- verwendete Prompt-/Konfigurationsversion,
- Cache-Treffer oder Cache-Fehler,
- Modellstart und Modellende,
- persistierte Assistant-Message-ID.

Keine privaten Chattexte, intimen Inhalte oder vollständigen Prompts standardmäßig in Produktionslogs schreiben. Für Tests dürfen kontrollierte, synthetische Dialoge verwendet werden.

## 5. Reproduzierbare Tests

Die Screenshots als Ausgangspunkt für einen synthetischen Regressionstest verwenden. Keine privaten oder intimen Inhalte in Testdaten übernehmen.

### Test A – unterschiedliche Eingaben, ähnliche Antwortlage
1. Lena erhält eine Frage nach einem Rezept.
2. Nutzer antwortet: „Ja, ich schicke es dir.“
3. Erwartung: Lena bedankt sich passend und bleibt beim Rezeptkontext.
4. In einem separaten Chat wird eine andere Alltagssituation simuliert.
5. Erwartung: Keine Wiederverwendung der Rezept-/Einkaufswagen-Antwort, sofern der Kontext sie nicht begründet.

### Test B – Kontexttrennung
- Zwei getrennte Unterhaltungen mit derselben Figur öffnen.
- Unterschiedliche Themen und Nachrichten verwenden.
- Zwischen den Chats wechseln.
- Erwartung: Keine Vermischung von Nachrichten, Erinnerungen oder Antworten.

### Test C – Charaktertrennung
- Lena und Mara parallel verwenden.
- Unterschiedliche Nachrichten senden.
- Erwartung: Keine Übernahme von Antworten oder Gesprächsfäden zwischen den Figuren.

### Test D – App-Neustart
- Nachricht senden und Antwort abwarten.
- App vollständig schließen.
- App erneut öffnen und denselben Chat laden.
- Erwartung: Jede Nachricht erscheint genau einmal und in richtiger Reihenfolge.

### Test E – Retry und langsame Generierung
- Modellantwort künstlich verzögern.
- Retry oder erneute UI-Aktualisierung auslösen.
- Erwartung: Keine doppelte Generierung und keine falsche Zuordnung.

### Test F – schnelle Nachrichtenfolge
- Mehrere Nutzernachrichten kurz hintereinander senden.
- Erwartung: Antworten bleiben den korrekten Nachrichten zugeordnet oder werden kontrolliert sequenziert.

### Test G – Cache-Verhalten
- Gleiche Nachricht in zwei unterschiedlichen Gesprächskontexten senden.
- Erwartung: Kein unpassender Cache-Treffer.
- Cache deaktivieren und Ergebnis vergleichen.

### Test H – Verlauf und Paging
- Langen Chat mit mehreren Seiten laden.
- Zwischen älteren und neuen Nachrichten scrollen.
- Erwartung: Keine Duplikate, keine falsche Reihenfolge, keine Vermischung.

## 6. Diagnose: Modellfehler oder App-Fehler?

Claude muss anhand eines reproduzierbaren Testfalls unterscheiden:

**Fall 1 – Modell liefert bereits falschen Text:**  
Wenn die rohe Modellantwort schon vor Speicherung und UI-Anzeige unpassend ist, müssen Prompt, Kontextaufbau, Sampling und Modellverhalten untersucht werden.

**Fall 2 – Modell liefert korrekten Text, App zeigt falschen Text:**  
Wenn die rohe Modellantwort korrekt ist, aber eine andere Antwort gespeichert oder angezeigt wird, liegt der Fehler wahrscheinlich in Zuordnung, Persistenz, Cache, Streaming oder UI.

**Fall 3 – falscher Kontext wird übergeben:**  
Wenn die Modellantwort zum übergebenen, aber nicht zum sichtbaren Chatverlauf passt, liegt der Schwerpunkt auf Kontextaufbau, IDs, Charakter-/Conversation-Auswahl oder Nachrichtenreihenfolge.

Diese Unterscheidung ist zwingend. Keine reine Prompt-Optimierung durchführen, bevor die Datenfluss- und Zuordnungsfehler ausgeschlossen wurden.

## 7. Abnahmekriterien

Die Fehlerbehebung gilt erst als abgeschlossen, wenn:
- jede Modellantwort eindeutig einer Anfrage und Unterhaltung zugeordnet ist,
- Antworten nicht aus fremden oder veralteten Kontexten übernommen werden,
- doppelte Verarbeitung zuverlässig verhindert wird,
- Chatverläufe nach Neustart korrekt bleiben,
- Charaktere und Unterhaltungen strikt getrennt sind,
- Cache-Treffer nachweislich kontextkorrekt sind,
- die Screenshot-Situation als Regressionstest zuverlässig besteht,
- Logs die Fehlerursache nachvollziehbar machen, ohne private Inhalte offenzulegen,
- alle relevanten Tests erfolgreich durchlaufen.

## 8. Vorgehen für Claude

### Phase 1 – vollständiges Audit, keine Änderungen
1. Chat-Pipeline vom Eingang der Nutzernachricht bis zur UI-Anzeige verfolgen.
2. IDs, Datenbankmodelle, Repository-Abfragen und Sortierung prüfen.
3. Kontextaufbau und Prompt-Zusammensetzung untersuchen.
4. Caching, Retries, parallele Generierung und Streaming prüfen.
5. Charakter- und Conversation-Trennung prüfen.
6. Screenshot-Fall als synthetischen Test reproduzieren.
7. Ursache anhand von Rohmodellantwort, gespeicherter Antwort und UI-Ausgabe eingrenzen.
8. Konkrete Dateien, Klassen, Methoden und Fehlerstellen dokumentieren.
9. Minimalinvasiven Korrekturplan mit Risiken und Tests erstellen.

**Nach Phase 1 anhalten. Keine Codeänderungen ohne ausdrückliche Freigabe.**

### Phase 2 – Fehlerbehebung nach Freigabe
Nur die nachgewiesenen Fehler beheben. Keine pauschale Neuentwicklung der Chat-Engine, wenn eine gezielte Korrektur genügt.

### Phase 3 – Regression und Bericht
- Alle Tests ausführen.
- Vorher-/Nachher-Ergebnisse dokumentieren.
- Nachweisen, ob die Ursache Modell, Prompt, Kontext, Cache, Persistenz oder UI war.
- Geänderte Dateien und Datenbankmigrationen auflisten.
- Performance und Offline-Betrieb prüfen.
- Verbleibende Risiken nennen.

---

**Leitgedanke:** Eine Figur muss immer wissen, auf welche Nachricht sie gerade antwortet. Keine alte Antwort darf in einem neuen Kontext wieder auftauchen, nur weil sie zuvor einmal gut funktioniert hat.
