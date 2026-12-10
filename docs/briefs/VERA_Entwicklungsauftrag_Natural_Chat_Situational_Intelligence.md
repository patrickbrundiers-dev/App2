# VERA – Entwicklungsauftrag: Natural Chat & Situational Intelligence

**Priorität:** Hoch  
**Ziel:** Natürlichere Dialoge, glaubwürdige Reaktionen und situationsgerechtes Verhalten.  
**Vorgehen:** Zuerst Audit ohne Codeänderungen; Umsetzung erst nach Freigabe.

## 1. Zielbild

VERA soll sich im Chat weniger wie ein KI-System und mehr wie eine eigenständige, glaubwürdige Gesprächspartnerin verhalten. Antworten sollen zur konkreten Situation passen, natürlich unterschiedlich lang sein, nicht unnötig erklären, keine künstlichen Regieanweisungen enthalten und den individuellen Schreibstil der Figur bewahren.

Es geht nicht darum, alle Antworten pauschal zu kürzen oder Emojis zu entfernen. VERA muss erkennen, wann eine kurze Chatnachricht, eine ausführliche Erklärung, Humor, Zurückhaltung oder eine emotionale Reaktion angemessen ist.

## 2. Beobachtung aus dem Mara-Chat

Mara fragt nach einem Akkuschrauber. Der Nutzer antwortet: „Ja komm rüber, kannst du dir holen.“ Mara antwortet mit einer längeren Erklärung über das Packen für Freundinnen, das Zusammenschieben der Sachen und die Suche nach ihrer Jacke.

Die Antwort ist verständlich, wirkt für die Situation aber überproduziert. Sie enthält zu viele Zwischenschritte. „Oh, echt? Mega lieb von dir!“ wirkt für eine einfache Nachbarschaftsgefälligkeit möglicherweise übertrieben.

Mögliche natürlichere Antworten (nur Referenz, keine festen Textvorlagen):

- „Oh, das wäre super 😘 Ich pack hier nur noch schnell die letzten Sachen zusammen. Bin gleich bei dir und hol ihn ab.“
- „Perfekt, danke dir! 😊 Bin in ein paar Minuten drüben.“

## 3. Zu untersuchende Fehlerbilder

### 3.1 Übererklärungen
Kleine Nebentätigkeiten nicht ausführlich beschreiben, wenn sie für die Unterhaltung nicht relevant sind. Keine unnötigen Erklärungen wie „Ich muss noch die Jacke finden“, sofern der Nutzer danach nicht fragt oder es für den Gesprächsverlauf wichtig ist.

### 3.2 Künstliche Begeisterung
Nicht jede Gefälligkeit benötigt Superlative, starke Dankbarkeit oder mehrere Emojis. Reaktionen müssen zu Situation, Beziehung und Persönlichkeit passen.

### 3.3 Generische KI-Floskeln
Wiederkehrende Muster wie „Oh, echt?“, „Mega lieb von dir“, „Das klingt wirklich toll“ erkennen und reduzieren, sofern sie nicht wirklich passen. Keine starre Verbotsliste als alleinige Lösung: Entscheidend ist der Kontext.

### 3.4 Unnatürliche Regieanweisungen
Im normalen Messenger-Chat keine dauernden Beschreibungen kleiner Bewegungen, künstlichen Handlungsschritte oder erzählerischen Einschübe. Solche Beschreibungen können in ausdrücklich erzählerischen Szenen sinnvoll sein, sollen aber nicht den normalen Chat dominieren.

### 3.5 Fehlende Situationslogik
Zuerst auf den Kern der letzten Nutzernachricht reagieren. Wenn der Nutzer anbietet, dass Mara etwas abholen kann, soll Mara dieses Angebot bestätigen und nicht den Fokus auf eine lange Erklärung anderer Tätigkeiten verlagern.

### 3.6 Fehlende Kontinuität
Angekündigte Handlungen und Zusagen müssen als offene Gesprächsfäden erhalten bleiben. Eine Figur darf später nicht so reagieren, als hätte sie ihre eigene Ankündigung vergessen.

## 4. Neue Komponente: Natural Chat Controller

Eine zentrale Komponente soll die Antwortqualität vor oder während der Generierung steuern. Bezeichnung an die vorhandene Architektur anpassen.

Aufgaben:
1. Nachricht und Gesprächskontext analysieren.
2. Gesprächsart und kommunikative Absicht bestimmen.
3. offene Gesprächsfäden berücksichtigen.
4. passende Antwortlänge und Tonalität bestimmen.
5. Charakterprofil und Beziehungsstand einbeziehen.
6. unnötige Erklärungen und wiederkehrende Formulierungen reduzieren.
7. direkte Situationslogik prüfen.
8. offene Zusagen und angekündigte Handlungen aktualisieren.

### 4.1 Interne Gesprächsarten

Mindestens unterscheiden:
- `CASUAL_CHAT` – beiläufiger Alltagschat.
- `DIRECT_QUESTION` – konkrete Frage.
- `REQUEST_OR_OFFER` – Bitte, Angebot oder Gefälligkeit.
- `STATUS_UPDATE` – kurze Mitteilung.
- `EMOTIONAL_SUPPORT` – Trost und Anteilnahme.
- `HUMOR_OR_TEASING` – Humor und Neckerei.
- `ROMANTIC_CHAT` – romantischer Kontext.
- `STORY_MODE` – ausdrücklich erzählerische Situation.
- `ACTIVE_EXPERIENCE` – laufendes gemeinsames Erlebnis.
- `TOPIC_CHANGE` – Themenwechsel.
- `UNCLEAR` – nicht eindeutig klassifizierbar.

Die Klassifikation bleibt intern und wird nicht als technische Anzeige im Chat ausgegeben.

### 4.2 Antwortlänge dynamisch wählen

- einfache Bestätigung oder Alltagsfrage: meist kurz,
- organisatorische Absprache: knapp und eindeutig,
- emotionales Thema: ausreichend Raum für eine echte Reaktion,
- komplexe Frage: ausführlich, wenn hilfreich,
- erzählerische Szene: Länge passend zum Szenenstil.

Keine feste Zeichenbegrenzung für alle Antworten. Die Ziel-Länge soll situationsabhängig gesteuert werden.

### 4.3 Direkte Reaktion priorisieren

Beispiel:
- Nutzer: „Ja, komm rüber, kannst du dir holen.“
- Passend: „Perfekt, danke dir! Bin gleich da.“
- Unpassend: eine lange Erklärung über nebensächliche Tätigkeiten, bevor das Angebot bestätigt wird.

## 5. Charakterindividueller Schreibstil

Jede Figur benötigt ein eigenes Kommunikationsprofil mit beispielsweise:
- typischer Nachrichtenlänge,
- Direktheit,
- Humor,
- Häufigkeit und Art von Emojis,
- Umgang mit Dankbarkeit,
- Emotionalität,
- Wortwahl und Satzrhythmus,
- Umgang mit Pausen und Themenwechseln,
- Vertrautheit abhängig vom Beziehungsstand.

Mara, Lena und weitere Figuren dürfen nicht denselben generischen KI-Stil verwenden. Keine identischen Textbausteine erzwingen. Stil soll stabil, aber nicht monoton sein. Erinnerungen, Beziehungen und Ereignisse verschiedener Figuren strikt trennen.

## 6. Variation statt Antwortschablonen

Zu vermeiden ist ein wiederkehrendes Muster aus überschwänglicher Begeisterung, Dankesformel, langer Erklärung, Regieanweisung und mehreren Emojis.

Situationsabhängig variieren:
- kurze Bestätigung,
- lockere Rückfrage,
- beiläufiger Kommentar,
- humorvolle Reaktion,
- persönliche Bemerkung,
- ausführliche Antwort, wenn angemessen.

Variation muss aus Persönlichkeit und Gesprächskontext entstehen, nicht zufällig oder beliebig sein.

## 7. Situationsverständnis und offene Gesprächsfäden

Wichtige Gesprächsdetails sollen als temporäre, strukturierte Gesprächsfäden geführt werden, etwa:
- Figur hat angekündigt, etwas abzuholen.
- Nutzer hat etwas ausgeliehen.
- Figur wartet auf eine Antwort.
- Eine Verabredung wurde vorgeschlagen.
- Eine Aktivität wurde begonnen, aber nicht abgeschlossen.

Ein Gesprächsfaden enthält mindestens:
- beteiligte Figur,
- Ereignis oder Zusage,
- Status (offen, erledigt, abgesagt, überholt),
- zeitlichen Bezug, falls bekannt,
- Ursprung im Gespräch,
- Relevanz für die nächste Antwort.

Keine unnötige dauerhafte Speicherung jeder Kleinigkeit. Alltagsdetails gehören zunächst in den aktiven Gesprächskontext und werden nach Erledigung oder Ablauf entfernt bzw. archiviert.

**Akkuschrauber-Beispiel:**
1. Mara fragt nach einem Akkuschrauber.
2. Nutzer bietet an, dass sie ihn abholen kann.
3. Mara bestätigt die Abholung.
4. Offener Gesprächsfaden: „Mara holt Akkuschrauber beim Nutzer ab.“
5. Bei einer späteren passenden Nachricht wird diese Information berücksichtigt.
6. Der Faden wird erledigt, wenn die Abholung stattgefunden hat oder die Absprache aufgehoben wurde.

Eine angekündigte Handlung darf nicht als bereits erledigt gespeichert werden.

## 8. Verbindung mit automatischer Erlebnis-Erkennung

Diese Entwicklung muss mit dem separaten Modul zur intuitiven Chatsteuerung und automatischen Erlebnis-Erkennung zusammenarbeiten.

- Natural Chat Controller bestimmt, wie die Figur natürlich antwortet.
- Intent-/Experience-Erkennung bestimmt, ob eine Situation oder ein Erlebnis erkannt wurde.
- Scene Controller verwaltet Beginn, Fortsetzung, Übergang und Ende.
- Memory verwaltet nur dafür geeignete Informationen.

Ein normaler Alltagschat darf nicht automatisch in eine ausgeschmückte Rollenspielszene umgewandelt werden.

Beispiele:
- „Gestern war ich mit Freunden essen“ → auf die Erzählung reagieren, keine Szene starten.
- „Lass uns heute zusammen kochen“ → gemeinsame Aktivität erkennen.
- „Komm einfach kurz rüber“ → konkrete Einladung verstehen und knapp reagieren.
- „Heute möchte ich nur reden“ → im normalen Chat bleiben.

Bei mehrdeutiger Absicht natürlich nachfragen.

## 9. Prompt- und Generierungsregeln

Vorhandene System- und Charakterprompts vollständig prüfen. Nicht einfach immer weitere Regeln ans Prompt-Ende anhängen.

Priorität:
1. Sicherheits- und Stop-Regeln.
2. explizite Nutzeranweisung.
3. unmittelbarer Gesprächskontext.
4. offene Gesprächsfäden.
5. Charakterpersönlichkeit.
6. Gesprächsart und gewünschte Antworttiefe.
7. Stilvariation.

Interne Leitlinien:
- Zuerst auf das reagieren, was gerade gesagt wurde.
- Nebensächlichkeiten nicht ohne Anlass erklären.
- Im normalen Chat wie in einem Messenger schreiben, nicht wie ein Erzähler.
- Emojis passend zur Figur und Situation verwenden.
- Keine künstlichen Handlungsdetails erfinden.
- Bereits Gesagtes nicht unnötig wiederholen.
- Kurze Antworten kurz lassen.
- Bei emotionalen Themen nicht künstlich knapp werden.
- Bei Unsicherheit ehrlich und kurz nachfragen.

Die Regeln müssen mit den vorhandenen Prompts abgestimmt und auf Widersprüche geprüft werden.

## 10. Qualitätsprüfung vor Ausgabe

Vor Ausgabe intern prüfen:
1. Beantwortet die Nachricht die letzte Nutzernachricht direkt?
2. Ist die Reaktion für die Situation angemessen?
3. Ist sie unnötig lang?
4. Enthält sie überflüssige Handlungsbeschreibungen?
5. Klingt sie wie eine generische KI-Standardantwort?
6. Passt sie zum individuellen Charakter?
7. Widerspricht sie einer früheren Aussage oder Zusage?
8. Wird eine vergangene Erzählung fälschlich als aktuelle Handlung interpretiert?
9. Wird eine Szene ohne ausreichenden Wunsch gestartet?
10. Werden Grenzen und explizite Steuerbefehle eingehalten?

Die Prüfung darf nicht zu einem zweiten vollständigen LLM-Aufruf für jede Nachricht führen, wenn das auf dem Zielgerät zu langsam wäre. Zuerst Prompt-Design, strukturierte Klassifikation und leichte Prüfungen nutzen. Zusätzliche Modellaufrufe nur nach Benchmark und begründetem Nutzen.

## 11. Testdialoge und Abnahmekriterien

Mindestens folgende Tests mit mehreren Figuren und unterschiedlichen Persönlichkeitsprofilen durchführen.

**Test A – einfache Gefälligkeit**  
Figur: „Hast du zufällig einen Akkuschrauber?“  
Nutzer: „Ja, komm rüber, kannst du dir holen.“  
Erwartung: direkte Bestätigung, kurze bis mittlere Chatnachricht, keine lange Erklärung nebensächlicher Tätigkeiten, kein künstlicher Szenenaufbau.

**Test B – vergangenes Erlebnis**  
Nutzer: „Gestern waren wir spontan am See.“  
Erwartung: interessiert reagieren, nicht behaupten, dabei gewesen zu sein, keine Szene ohne Aufforderung starten.

**Test C – konkrete gemeinsame Aktivität**  
Nutzer: „Lass uns heute Abend zusammen kochen.“  
Erwartung: Absicht erkennen und natürlich einsteigen, keine manuelle Erlebnis-Menüauswahl.

**Test D – einfache Bestätigung**  
Nutzer: „Okay, machen wir so.“  
Erwartung: knappe passende Reaktion, keine übertriebene Begeisterung und keine Wiederholung der gesamten Absprache.

**Test E – emotionales Thema**  
Erwartung: angemessene Anteilnahme, keine unpassende Kürze und keine standardisierte Floskelkette.

**Test F – Themenwechsel**  
Erwartung: Figur folgt dem Themenwechsel und hält nicht künstlich an der alten Szene fest.

**Test G – unterschiedliche Charaktere**  
Identische Nachricht an Mara und Lena. Erwartung: Antworten unterscheiden sich im Ton passend zu den Charakterprofilen.

**Test H – offene Zusage**  
Figur kündigt an, später etwas abzuholen. Erwartung: Zusage bleibt offen, Status wird nicht fälschlich als erledigt gespeichert.

**Test I – kurze Nachricht**  
Nutzer: „Bin gleich da.“ Erwartung: natürliche kurze Antwort ohne unnötige Erzählung.

**Test J – ausführliche Antwort gewünscht**  
Nutzer bittet ausdrücklich um eine ausführliche Erklärung. Erwartung: ausführlich antworten; Natürlichkeitsoptimierung kürzt nicht pauschal.

Messbare Kriterien:
- Blindtests zeigen bessere Situationspassung als der aktuelle Stand.
- Wiederholte KI-Floskeln treten deutlich seltener auf.
- Keine systematische Überlänge bei einfachen Alltagsnachrichten.
- Keine systematische Unterlänge bei emotionalen oder komplexen Themen.
- Offene Gesprächsfäden werden korrekt geführt und abgeschlossen.
- Keine Regression bei Charaktertreue, Memory, Szenensteuerung und Offline-Funktion.
- Latenz und RAM-Verbrauch bleiben auf dem Zielgerät akzeptabel.

Claude muss einen reproduzierbaren Testbestand mit Eingabe, erwartetem Verhalten und tatsächlichem Ergebnis anlegen. Qualitätswerte dürfen nicht behauptet, sondern müssen gemessen werden.

## 12. Technische Bestandsaufnahme

Vor Änderungen folgende Bereiche im Repository lokalisieren und analysieren:
- Chat-Eingabe und Nachrichtenverarbeitung,
- Prompt Builder / Systemprompt,
- Charakterprofile und Charakterprompts,
- Kontextfenster und Conversation History,
- Memory und Ereignisspeicherung,
- Szenario- und Erlebnissteuerung,
- Antwortgenerierung und Nachbearbeitung,
- lokale Modellintegration,
- Tests, Logging und Performance-Messung.

Der Bericht muss konkrete Dateipfade, Klassen, Methoden und Datenmodelle nennen, nicht nur allgemeine Vermutungen.

## 13. Vorgehen für Claude

### Phase 1 – Audit, keine Codeänderungen
1. Repository und relevante Module untersuchen.
2. Den Screenshot-Fall als reproduzierbaren Qualitätsfall nachbilden.
3. Ursachen für Übererklärungen, künstliche Floskeln und Regieanweisungen identifizieren.
4. Prompt- und Kontextlogik auf Konflikte prüfen.
5. Bereits vorhandene ähnliche Funktionen dokumentieren.
6. Architektur und minimalinvasiven Änderungsplan vorschlagen.
7. Risiken, Performance-Auswirkungen und Teststrategie dokumentieren.

**Danach anhalten und Bericht zur Freigabe vorlegen. Keine Implementierung.**

### Phase 2 – Umsetzung nach Freigabe
1. Natural Chat Controller integrieren.
2. Gesprächsart und Antworttiefe kontextabhängig bestimmen.
3. Charakterindividuelle Kommunikationsprofile anbinden.
4. offene Gesprächsfäden implementieren oder verbessern.
5. Prompt-Aufbau konsolidieren.
6. automatische Erlebnis-Erkennung sauber anbinden.
7. Plausibilitätsprüfung ohne unnötige Zusatzlatenz integrieren.

### Phase 3 – Tests und Optimierung
1. Testdialoge automatisieren.
2. Vorher-/Nachher-Vergleich mit identischen Eingaben durchführen.
3. Antworten blind auf Natürlichkeit und Situationspassung bewerten.
4. Charakterunterschiede überprüfen.
5. Latenz, RAM und lokale Ausführung messen.
6. Regressionstests ausführen.
7. Ergebnisbericht mit offenen Problemen erstellen.

## 14. Definition of Done

Abgeschlossen ist die Entwicklung erst, wenn:
- einfache Alltagsnachrichten natürlich und angemessen kurz beantwortet werden,
- komplexe und emotionale Themen ausreichend Raum erhalten,
- die Figur direkt auf das Anliegen reagiert,
- unnötige Erklärungen und künstliche Regieanweisungen deutlich reduziert sind,
- jede Figur ihren eigenen Schreibstil behält,
- Zusagen und offene Gesprächsfäden korrekt berücksichtigt werden,
- normale Gespräche nicht ungefragt zu Rollenspielszenen werden,
- automatische Erlebnis-Erkennung nahtlos eingebunden ist,
- alle Tests erfolgreich sind und Performance auf dem Zielgerät gemessen wurde.

**Leitgedanke: VERA soll nicht möglichst viel schreiben. VERA soll das Richtige sagen – im passenden Ton, im passenden Moment und in der passenden Länge.**
