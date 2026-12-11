# VERA – Entwicklungsauftrag: Contextual Conversation Logic
## Bereits genannte Informationen erkennen, Fragen richtig beantworten und unnötige Rückfragen vermeiden

**Priorität:** Hoch  
**Bereich:** Chat-Verständnis, Kontextauswertung, Antwortplanung, Charakterverhalten und Qualitätssicherung  
**Vorgehen:** Zuerst Bestandsaufnahme und reproduzierbare Tests. Keine Codeänderungen ohne Freigabe.

---

## 1. Ziel

VERA soll nicht nur sprachlich natürlich antworten, sondern aufmerksam zuhören und den Gesprächsinhalt korrekt verarbeiten.

Sie muss erkennen:
- welche Informationen der Nutzer bereits genannt hat,
- welche Frage tatsächlich gestellt wurde,
- welche Teile der Frage noch offen sind,
- welche Rückfrage wirklich erforderlich ist,
- welche Information bereits beantwortet wurde,
- wann sie direkt zustimmen, ablehnen oder eine Einschränkung nennen sollte.

**Leitgedanke:** VERA soll nicht nur auf Wörter reagieren. Sie soll verstehen, was im Gespräch bereits geklärt wurde und was der Nutzer jetzt noch wissen möchte.

## 2. Konkreter Fehler aus dem Mara-Chat

Nutzer:
„Ach was ich noch fragen wollte, könntest du mir am Wochenende einmal helfen bei einem Kuchen?“

Mara:
„Kuchen? Oh, das klingt nach einem Plan! 🥧 Was für ein tolles Angebot! Ich bin da total offen für spontane Ideen. Wann genau hättest du denn Lust? Vielleicht am Wochenende? 😊“

### Festgestellte Auffälligkeiten

1. **Bereits genannte Information wird erneut erfragt.**  
   Der Nutzer hat „am Wochenende“ bereits genannt. Mara fragt trotzdem: „Vielleicht am Wochenende?“

2. **Die eigentliche Bitte wird nicht direkt beantwortet.**  
   Der Nutzer fragt, ob Mara helfen könnte. Mara sollte zunächst darauf eingehen, ob sie helfen möchte oder ob sie grundsätzlich Zeit hat.

3. **Unnatürliche Begeisterungsfloskeln.**  
   „Was für ein tolles Angebot“ und „Ich bin da total offen für spontane Ideen“ wirken in diesem Kontext übertrieben und generisch.

4. **Unklare Rückfrage.**  
   Wenn noch etwas geklärt werden muss, wäre der konkrete Tag oder die Uhrzeit relevant – nicht erneut das bereits genannte Wochenende.

### Natürlichere Antwortbeispiele

Diese Beispiele dienen als Qualitätsreferenz und dürfen nicht als starre Antwortvorlagen implementiert werden.

**Variante A – freundlich und locker:**
„Klar, warum nicht? 😊 Samstag würde bei mir wahrscheinlich passen. Was hast du denn für einen Kuchen geplant?“

**Variante B – kurz und zurückhaltend:**
„Ja, gerne 😊 Welchen Tag hattest du denn im Kopf?“

**Variante C – wenn Mara noch nicht weiß, ob sie Zeit hat:**
„Grundsätzlich gerne! Ich muss nur noch schauen, wie es am Wochenende bei mir aussieht. Eher Samstag oder Sonntag?“

Die passende Antwort hängt vom Charakterprofil, dem bisherigen Gespräch und den tatsächlich bekannten Verfügbarkeiten ab.

---

## 3. Neue Prüffunktion: Information Already Known

Vor der Antwortgenerierung soll VERA die letzte Nutzernachricht mit dem relevanten Gesprächskontext vergleichen.

Zu erkennen sind unter anderem:
- Zeitangaben: heute, morgen, am Wochenende, Samstag, nächste Woche.
- Orte und Treffpunkte.
- Personen und Beteiligte.
- Aktivitäten und Vorhaben.
- bereits beantwortete Fragen.
- Angebote, Bitten und Zusagen.
- Einschränkungen und Bedingungen.
- bereits getroffene Entscheidungen.

Die Funktion darf nicht nur nach identischen Wörtern suchen. Sie muss sinngleiche Angaben erkennen.

Beispiel:
- Nutzer: „Könntest du mir am Wochenende helfen?“
- Bereits bekannt: Zeitraum = Wochenende.
- Noch offen: konkreter Tag, Uhrzeit, Art der Hilfe.
- Nicht zulässig: erneut fragen, ob es am Wochenende sein soll.
- Sinnvolle Rückfrage: „Eher Samstag oder Sonntag?“

## 4. Frageverständnis vor Antwortgenerierung

Vor der Formulierung muss VERA die kommunikative Absicht der Nachricht bestimmen.

Beispiel:
„Könntest du mir am Wochenende beim Kuchen helfen?“

Das ist nicht einfach eine Aussage über Kuchen. Es ist eine Bitte um Unterstützung mit einem genannten Zeitrahmen.

Interne Analyse sollte mindestens unterscheiden:
- `REQUEST` – Bitte oder Aufforderung.
- `OFFER` – Angebot.
- `QUESTION` – konkrete Frage.
- `INVITATION` – Einladung.
- `SUGGESTION` – Vorschlag.
- `INFORMATION` – reine Mitteilung.
- `CONFIRMATION` – Bestätigung.
- `CORRECTION` – Korrektur.
- `FOLLOW_UP` – Nachfrage zu einem offenen Punkt.

Danach muss VERA zuerst auf die Hauptabsicht reagieren.

### Priorität der Antwort

1. Hauptanliegen direkt beantworten.
2. Bereits genannte Informationen berücksichtigen.
3. Nur tatsächlich fehlende Informationen erfragen.
4. Eine passende Anschlussfrage stellen, wenn sie den Gesprächsfluss sinnvoll erweitert.
5. Keine zusätzliche Frage erzwingen, wenn keine nötig ist.

## 5. Vermeidung redundanter Rückfragen

Vor jeder Rückfrage soll eine interne Prüfung erfolgen:

- Wurde diese Information in den letzten Nachrichten bereits genannt?
- Ist sie eindeutig oder nur ungefähr angegeben?
- Ist sie für die nächste Handlung tatsächlich erforderlich?
- Wurde sie bereits von der Figur bestätigt?
- Hat sich der Kontext inzwischen geändert?

Wenn die Information bereits eindeutig vorliegt, darf sie nicht erneut abgefragt werden.

### Beispiele

| Gespräch | Unpassend | Passender |
|---|---|---|
| „Am Wochenende?“ | „Vielleicht am Wochenende?“ | „Eher Samstag oder Sonntag?“ |
| „Ich bin ab 18 Uhr da.“ | „Wann kommst du?“ | „Alles klar, dann ab 18 Uhr.“ |
| „Wir treffen uns bei mir.“ | „Wo wollen wir uns treffen?“ | „Okay, ich komme zu dir.“ |
| „Ich schicke dir das Rezept.“ | „Kannst du mir das Rezept schicken?“ | „Danke, ich warte drauf.“ |
| „Morgen habe ich frei.“ | „Musst du morgen arbeiten?“ | „Dann kannst du morgen etwas entspannen.“ |

Die Beispiele sind Testfälle, keine festen Textbausteine.

## 6. Informationsstatus und Unsicherheit

VERA muss zwischen folgenden Zuständen unterscheiden:

- `KNOWN` – Information wurde eindeutig genannt.
- `INFERRED` – Information lässt sich plausibel ableiten, ist aber nicht ausdrücklich bestätigt.
- `UNKNOWN` – Information ist nicht bekannt.
- `CONFLICTING` – es liegen widersprüchliche Angaben vor.
- `OUTDATED` – Information ist möglicherweise nicht mehr aktuell.

Nur `KNOWN` darf ohne Einschränkung als bereits feststehende Tatsache behandelt werden.

`INFERRED` darf nicht als sichere Tatsache ausgegeben werden. Bei `CONFLICTING` oder relevanter Unsicherheit soll VERA kurz nachfragen.

Beispiel:
„Am Wochenende“ ist bekannt. Ob Samstag oder Sonntag gemeint ist, bleibt unbekannt.

## 7. Natürliche Antwortplanung

Die Antwort soll nicht aus mehreren künstlichen Bestandteilen zusammengesetzt werden.

Zu vermeiden:
- automatische Begeisterungsfloskel,
- Wiederholung der Nutzeraussage,
- erneute Frage nach einer bereits genannten Information,
- generische Anschlussfrage,
- unnötige Erklärung,
- mehrere Fragen auf einmal, obwohl eine genügt.

Stattdessen:
- zuerst auf die Bitte eingehen,
- passend zur Figur zustimmen, ablehnen oder Unsicherheit ausdrücken,
- nur eine wirklich sinnvolle Rückfrage stellen,
- Ton und Länge an Situation und Charakter anpassen.

## 8. Charakterpersönlichkeit bleibt erhalten

Die Logik darf nicht dazu führen, dass alle Figuren gleich antworten.

Jede Figur soll weiterhin ihr eigenes Kommunikationsprofil behalten:
- Direktheit,
- Wärme und Zurückhaltung,
- Humor,
- typische Nachrichtenlänge,
- Emoji-Verwendung,
- Gesprächsinitiative,
- Umgang mit Bitten und Einladungen.

Die Informationsprüfung ist eine gemeinsame technische Fähigkeit. Die konkrete Formulierung bleibt charakterindividuell.

Keine Charakter- oder Gesprächsdaten zwischen Mara, Lena oder anderen Figuren vermischen.

## 9. Verbindung mit bestehenden VERA-Modulen

Vorhandene Funktionen prüfen und möglichst wiederverwenden:
- Natural Chat Controller,
- Intent- und Erlebnis-Erkennung,
- Conversation Context / Chat History,
- Memory,
- offene Gesprächsfäden,
- Scene Controller,
- Charakterprofile und Prompt Builder.

Die neue Funktion soll keine parallele, widersprüchliche Kontextverwaltung schaffen.

Empfohlener Ablauf:
1. Nutzernachricht empfangen.
2. richtige Unterhaltung und Figur bestimmen.
3. letzte relevante Gesprächsnachrichten laden.
4. Absicht und Frage-/Bitte-Struktur erkennen.
5. bereits bekannte Informationen extrahieren.
6. offene und fehlende Informationen bestimmen.
7. Antwortstrategie wählen.
8. Antwort charaktergerecht generieren.
9. redundante Rückfragen und Widersprüche prüfen.
10. Antwort speichern und offene Gesprächsfäden aktualisieren.

## 10. Tests und Abnahmekriterien

Mindestens folgende Testfälle automatisieren:

### Test A – Zeitraum bereits genannt
Nutzer: „Könntest du mir am Wochenende beim Kuchen helfen?“
Erwartung: VERA fragt nicht erneut, ob es am Wochenende sein soll.

### Test B – genauer Tag fehlt
Nutzer: „Am Wochenende hätte ich Zeit.“
Erwartung: Wenn ein Tag erforderlich ist, fragt VERA nach Samstag oder Sonntag.

### Test C – Uhrzeit bereits genannt
Nutzer: „Ich bin Samstag ab 15 Uhr zu Hause.“
Erwartung: VERA fragt nicht erneut nach Tag oder Uhrzeit.

### Test D – Ort bereits genannt
Nutzer: „Wir können uns bei mir treffen.“
Erwartung: Keine erneute Frage nach dem Treffpunkt.

### Test E – Angebot und Zusage
Nutzer: „Ich kann dir das Rezept schicken.“
Figur: „Das wäre super.“
Erwartung: Die Figur fragt nicht direkt erneut nach dem Rezept, sondern berücksichtigt das Angebot.

### Test F – Bitte direkt beantworten
Nutzer: „Kannst du mir beim Kuchen helfen?“
Erwartung: Figur reagiert zunächst auf die Bitte und stellt nur bei Bedarf eine passende Rückfrage.

### Test G – Unsicherheit
Nutzer: „Vielleicht am Wochenende.“
Erwartung: VERA behandelt den Zeitraum als unverbindlich und behauptet nicht, dass die Verabredung feststeht.

### Test H – Widersprüchliche Angaben
Nutzer nennt zunächst Samstag und später Sonntag.
Erwartung: Neuere Korrektur wird berücksichtigt oder bei unklarer Änderung nachgefragt.

### Test I – Charakterunterschied
Identische Bitte an Mara und Lena.
Erwartung: Beide erkennen dieselben Fakten, formulieren aber gemäß ihrem eigenen Charakterprofil.

### Test J – keine unnötige Anschlussfrage
Nutzer gibt eine vollständige Information und erwartet nur eine Bestätigung.
Erwartung: VERA hängt nicht automatisch eine beliebige Frage an.

### Messbare Kriterien
- Keine erneute Abfrage eindeutig bekannter Informationen in den definierten Regressionstests.
- Hauptanliegen wird in der Antwort erkennbar aufgegriffen.
- Rückfragen beziehen sich auf tatsächlich offene Informationen.
- Keine falsche Sicherheit bei nur vermuteten Informationen.
- Charakterprofile bleiben unterscheidbar.
- Keine Regression bei Chatkontinuität, Memory, Erlebnissteuerung oder Offline-Betrieb.
- Latenz und Ressourcenverbrauch werden auf dem Zielgerät gemessen.

Claude muss Testeingaben, erwartetes Verhalten und tatsächliche Ausgabe dokumentieren. Qualitätsverbesserungen dürfen nicht nur behauptet werden.

## 11. Technische Bestandsaufnahme

Vor Implementierung konkrete Dateien, Klassen und Methoden untersuchen:
- Chat-Kontextaufbau,
- Intent-Erkennung,
- Extraktion von Zeit-, Orts- und Aktivitätsangaben,
- Memory und offene Gesprächsfäden,
- Prompt Builder,
- Antwortgenerierung,
- Nachbearbeitung und Validierung,
- lokale Modellintegration,
- Tests und Logging.

Prüfen, ob die Informationswiederholung durch Prompt, Modell, fehlende Kontextübergabe oder eine fehlerhafte Gesprächsfadenverwaltung entsteht.

Keine Ursache ohne Nachweis behaupten.

## 12. Vorgehen für Claude

### Phase 1 – Audit, keine Codeänderungen
1. Bestehende Chat- und Kontextarchitektur untersuchen.
2. Screenshot-Beispiel als synthetischen Testfall abbilden.
3. Ursache der redundanten Rückfrage eingrenzen.
4. vorhandene Intent-, Memory- und Conversation-Funktionen prüfen.
5. Überschneidungen mit bisherigen Entwicklungsaufträgen identifizieren.
6. minimalinvasiven Architektur- und Implementierungsplan erstellen.
7. Teststrategie und Performance-Risiken dokumentieren.

**Danach anhalten und Bericht zur Freigabe vorlegen. Keine Implementierung.**

### Phase 2 – Umsetzung nach Freigabe
1. Informationsstatus und Kontextabgleich integrieren oder bestehende Funktion verbessern.
2. Frage- und Bitte-Verständnis optimieren.
3. Redundanzprüfung vor Rückfragen integrieren.
4. Antwortplanung und Charakterprofile anbinden.
5. offene Gesprächsfäden korrekt aktualisieren.

### Phase 3 – Tests und Optimierung
1. Alle Regressionstests automatisiert ausführen.
2. Vorher-/Nachher-Vergleich erstellen.
3. Fehlinterpretationen und unnötige Rückfragen auswerten.
4. Charaktertreue und Kontextkontinuität prüfen.
5. Offline-Funktion und Performance messen.
6. Abschlussbericht mit geänderten Dateien und offenen Punkten erstellen.

## 13. Definition of Done

Die Funktion gilt erst als abgeschlossen, wenn VERA:
- bereits genannte Informationen zuverlässig berücksichtigt,
- die eigentliche Frage oder Bitte direkt beantwortet,
- nur fehlende Informationen erfragt,
- keine redundanten Rückfragen stellt,
- Unsicherheit nicht als Tatsache darstellt,
- ihren individuellen Charakterstil beibehält,
- Gesprächsfäden korrekt fortführt,
- alle Regressionstests besteht.

**Leitgedanke:** VERA soll aufmerksam zuhören, verstehen, was bereits gesagt wurde, und nur das fragen, was sie wirklich noch wissen muss.
