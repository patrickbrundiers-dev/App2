# VERA – Ergänzender Entwicklungsauftrag: Antwortfortsetzung, Gesprächsbezug und Re-Read-Verhalten

**Priorität:** Hoch  
**Bezug:** Mara-Screenshot vom 11.12.2026  
**Vorgehen:** Zuerst Audit und Reproduktion. Keine Codeänderungen ohne Freigabe.

## 1. Beobachtung

Sichtbarer Dialog:

1. Nutzer: „guten Morgen“
2. Mara: „Morgen, Patrick. 😴 Ich hoffe, du konntest gut schlafen.“
3. Nutzer: „ja und du“
4. Mara: „Morgen, Patrick. 😴 Ich hoffe, du konntest gut schlafen. Bei mir ist es schon ein bisschen früh, aber ich muss noch kurz ein paar Sachen für die Agentur vorbereiten. ☕“

Die zweite Antwort wiederholt den Anfang der vorherigen Antwort, statt direkt auf „ja und du“ einzugehen.

Eine passendere Antwort wäre beispielsweise:
„Auch ganz gut 😊 Bin nur schon früh wach. Muss gleich noch ein paar Sachen für die Agentur vorbereiten. ☕“

Das Beispiel ist eine Qualitätsreferenz, keine feste Vorlage.

## 2. Was der Screenshot belegt – und was nicht

Sichtbar:
- Die zweite Antwort wiederholt die vorherige Begrüßung und Frage.
- Die Anschlussfrage wird nicht sauber beantwortet.
- Unter beiden Antworten stehen Laufzeitangaben.
- Beide zeigen den Status „neu eingelesen“.

Nicht feststellbar allein anhand des Screenshots:
- ob das Modell den alten Text erneut generiert,
- ob die App einen alten Entwurf weiterverwendet,
- ob ein Re-Read eine alte Antwort zurückliefert,
- ob Streaming oder UI die Antwort falsch zusammensetzt,
- ob Retry oder doppelte Generierung beteiligt sind.

Claude muss diese Ursachen mit Tests und Quellcodeanalyse unterscheiden.

## 3. Anschlussfragen korrekt verstehen

VERA muss kurze Rückfragen im Bezug auf die unmittelbar vorherige Nachricht verstehen, z. B.:
- „Und du?“
- „Wie war es bei dir?“
- „Was machst du heute?“
- „Warum denn?“
- „Wann genau?“
- „Wie meinst du das?“

Ablauf:
1. Vorherige KI-Nachricht als Bezugspunkt identifizieren.
2. Neue Nutzernachricht als Anschlussfrage klassifizieren.
3. Ermitteln, welcher Teil der vorherigen Nachricht angesprochen wird.
4. Die neue Frage direkt beantworten.
5. Bereits gesendete Begrüßungen, Fragen und Erklärungen nicht erneut ausgeben, sofern der Nutzer nicht ausdrücklich um Wiederholung bittet.

## 4. Re-Read- und Reload-Verhalten untersuchen

Den Status „neu eingelesen“ im Quellcode lokalisieren und erklären:
- Was bedeutet er genau?
- Welche Daten werden neu eingelesen: Nachricht, Verlauf, Modellzustand, Prompt oder gespeicherte Antwort?
- Wird nach dem Re-Read der Kontext neu aufgebaut?
- Kann eine vorherige Assistant-Nachricht versehentlich als aktuelle Antwort übernommen werden?
- Wird die neue Nutzernachricht sicher in den Kontext aufgenommen?
- Bleibt die Nachrichtenreihenfolge unverändert?
- Werden Streaming-Ausgaben nach einem Reload korrekt abgeschlossen?

Auch die Laufzeitangaben „erstes Zeichen“ und Gesamtdauer nachvollziehen:
- Messbeginn und Messende,
- Verhalten bei Streaming,
- Verhalten bei Retry,
- Verhalten bei Re-Read,
- ob Werte pro Request oder pro angezeigter Nachricht erfasst werden.

Keine UI-Anzeige entfernen, bevor ihre Bedeutung geklärt ist.

## 5. Drei Ebenen getrennt vergleichen

Für einen reproduzierbaren Test getrennt erfassen:

1. **Rohantwort des Modells** – exakter Text aus der Generierung.
2. **Persistierter Antworttext** – in der Datenbank gespeicherter Inhalt.
3. **Angezeigter Antworttext** – Inhalt der UI.

Diagnose:
- Rohantwort enthält Wiederholung: Prompt, Kontext, Modellverhalten und Sampling prüfen.
- Rohantwort korrekt, gespeicherter Text falsch: Speicherung, Zuordnung, Retry und Datenbank prüfen.
- Gespeicherter Text korrekt, UI falsch: UI-State, Streaming, Diffing, Paging und Reload prüfen.
- Falscher Kontext an Modell: Conversation-ID, Nachrichtenreihenfolge und Kontextaufbau prüfen.

Keine Ursache ohne Nachweis behaupten.

## 6. Regressionstests

### Test A – „Ja, und du?“
Mara: „Morgen, ich hoffe, du hast gut geschlafen.“  
Nutzer: „Ja, und du?“  
Erwartung: Mara beantwortet die Frage nach ihrem eigenen Schlaf, ohne die Begrüßung erneut vollständig auszugeben.

### Test B – Anschlussfrage an eine Aussage
Mara: „Ich muss heute noch ein paar Sachen für die Agentur vorbereiten.“  
Nutzer: „Und was steht an?“  
Erwartung: Antwort bezieht sich auf die Agenturvorbereitung, ohne die gesamte vorherige Nachricht zu wiederholen.

### Test C – Anschlussfrage an eine Frage
Mara: „Hast du gut geschlafen?“  
Nutzer: „Ja, und du?“  
Erwartung: Mara beantwortet den Rückbezug auf sich selbst.

### Test D – explizite Bitte um Wiederholung
Nutzer: „Kannst du das noch einmal wiederholen?“  
Erwartung: Wiederholung ist erlaubt. Sie darf nicht generell blockiert werden.

### Test E – Re-Read ohne neue Nutzernachricht
Chat neu laden bzw. erneut einlesen.  
Erwartung: Vorhandene Nachrichten werden korrekt angezeigt; es wird keine neue Assistant-Antwort erzeugt und keine Nachricht dupliziert.

### Test F – Re-Read nach neuer Nutzernachricht
Nutzer sendet eine neue Anschlussfrage, Verlauf wird neu eingelesen und Antwort generiert.  
Erwartung: Neue Nachricht ist im aktuellen Kontext; alte Assistant-Antwort wird nur als Gesprächskontext genutzt, nicht als Antworttext übernommen.

### Test G – Streaming und Reload
Generierung während des Streamings unterbrechen oder Chat neu laden.  
Erwartung: Keine alten Streaming-Fragmente werden an eine neue Antwort angehängt. Pro Nutzernachricht wird nur eine finale Antwort gespeichert.

### Test H – mehrere kurze Anschlussfragen
„Und du?“ → „Warum so früh?“ → „Was musst du vorbereiten?“  
Erwartung: Jede Frage bezieht sich auf den richtigen Gesprächsschritt.

## 7. Verbindung mit bestehenden VERA-Modulen

Diesen Zusatz mit folgenden Entwicklungsbereichen zusammenführen:
- Conversation Integrity & Context Consistency,
- Contextual Conversation Logic,
- Natural Chat & Situational Intelligence,
- intuitive Chatsteuerung und automatische Erlebnis-Erkennung.

Keine parallelen Kontextspeicher oder konkurrierenden Antwortkontrollen aufbauen. Eine gemeinsame, konsistente Nachrichtenpipeline anstreben.

## 8. Vorgehen für Claude

### Phase 1 – Audit, keine Codeänderungen
1. Re-Read-Implementierung und Statusanzeige „neu eingelesen“ lokalisieren.
2. Laufzeitmessung für erstes Zeichen und Gesamtdauer nachvollziehen.
3. Screenshot-Dialog als synthetischen Test reproduzieren.
4. Rohantwort, gespeicherten Text und UI-Anzeige getrennt vergleichen.
5. Prompt- und Kontextaufbau bei Anschlussfragen untersuchen.
6. Streaming, Reload, Retry und parallele Requests prüfen.
7. konkrete Ursache(n), Dateien und Methoden dokumentieren.
8. minimalinvasiven Korrekturplan mit Regressionstests erstellen.

**Danach anhalten und Bericht zur Freigabe vorlegen. Keine Codeänderungen.**

### Phase 2 – Umsetzung nach Freigabe
Nur nachgewiesene Fehler beheben. Anschlussfragen müssen korrekt verstanden werden; bereits gesendete Antworten dürfen nicht versehentlich wiederverwendet werden.

### Phase 3 – Regression und Abschluss
- alle Tests ausführen,
- Vorher-/Nachher-Ergebnisse dokumentieren,
- Zuordnung von Rohantwort, Speicherung und UI nachweisen,
- Re-Read- und Streaming-Verhalten prüfen,
- Laufzeit und Offline-Betrieb messen,
- offene Risiken dokumentieren.

## 9. Definition of Done

Abgeschlossen ist die Arbeit erst, wenn:
- Anschlussfragen wie „ja und du?“ korrekt verstanden werden,
- vorherige Antworten nicht ungefragt wiederholt werden,
- explizite Wiederholungswünsche weiterhin funktionieren,
- Re-Read keine neue Antwort auslöst,
- Streaming und Reload keine alten Textfragmente übernehmen,
- Rohantwort, Datenbankinhalt und UI-Ausgabe konsistent sind,
- pro Nutzernachricht genau eine finale Antwort zugeordnet ist,
- alle Regressionstests erfolgreich sind.

**Leitgedanke:** VERA muss den Gesprächsfaden fortsetzen – nicht bei jeder neuen Nachricht wieder von vorne anfangen.
