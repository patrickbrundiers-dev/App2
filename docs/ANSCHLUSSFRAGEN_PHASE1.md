# Anschlussfragen, „neu eingelesen“, Antwortfortsetzung – Phase 1 (Audit, keine Codeänderung)

Auftrag: `docs/briefs/VERA_Ergaenzung_Anschlussfragen_ReRead_Antwortfortsetzung.md` (Mara-Fall vom 11.12.: „guten Morgen“ →
Begrüßung → „ja und du“ → dieselbe Begrüßung noch einmal plus neuer Satz). Stand main 17b819e (nach PR #66, #70, #71).
Geprüft am Code und mit `conversation/src/test/.../AnschlussfragenAuditTest.kt` (4 Befund-Tests, synthetisch, grün).
Der Screenshot lag nicht vor; der Ablauf ist aus der Auftragsbeschreibung nachgestellt.

## 1. Kurzfassung in einfachen Worten

- **„neu eingelesen“ heißt nicht, dass eine alte Antwort geholt wurde.** Die Anzeige unter einer Antwort sagt nur, ob das
  Modell das Gespräch an der Stelle weiterführen konnte („fortgesetzt“, schnell) oder den ganzen Verlauf noch einmal lesen
  musste („neu eingelesen“, 2–3 s langsamer). Der Antworttext entsteht in beiden Fällen neu.
- **Die App setzt keine Antwort aus alten Teilen zusammen.** Jede Blase bekommt nur den Text ihrer eigenen Anfrage. Der
  wiederholte Anfang kam also mit großer Wahrscheinlichkeit vom Modell selbst (Fall 1 des Auftrags). Sicher belegen lässt
  sich das am Gerät mit „Diagnose teilen“ (Feld `raw_equals_shown`, seit build-505).
- **Warum das Modell das tut:** Die App erkennt „ja und du“ nicht als Rückfrage. Es gilt als Smalltalk, und im Zug steht
  kein Hinweis „beantworte jetzt die Frage über dich, wiederhol deine letzte Nachricht nicht“ (**A1**). Das kleine Modell
  nimmt dann den bequemsten Weg und schreibt seine letzte Nachricht noch einmal hin, mit etwas Neuem dahinter.
- **Die Doppelt-Prüfung von gestern fängt das nicht**, weil sie nur ganze Wiederholungen erkennt, nicht „alte Antwort vorne
  dran + neuer Satz“ (gemessen 0,39 statt ≥ 0,8; **A2**).
- **Warum beide Antworten „neu eingelesen“ waren:** nach der Nacht ist das bei der ersten normal (neuer Tag, neuer
  Startwert). Bei der zweiten liegt es an einer kleinen Unstimmigkeit: Deine Nachricht „guten Morgen“ bekam erst im nächsten
  Zug die Zeitmarke „[am nächsten Tag]“ vorangestellt, beim Senden noch nicht. Dadurch passte der Verlauf nicht mehr zum
  Stand im Modell (**A3**). Kostet nur Zeit, keine Inhalte.

## 2. Die Anzeige unter einer Antwort (Auftrag §4)

| Teil | Wo | Bedeutung |
|---|---|---|
| „erstes Zeichen … ms“ | `GenerationStats.timeToFirstTokenMillis`, gemessen in `LiteRtLmEngine.generate` | Ab Start der Anfrage in der Engine (inkl. Gespräch anlegen und Verlauf lesen) bis zum ersten Textstück. |
| „… ms“ (Gesamt) | `totalMillis` | Ab Start bis Ende der Antwort. |
| „fortgesetzt“ / „neu eingelesen“ | `conversationReused`, `ChatScreen.kt:337` | Ob `prepareConversation` das laufende Modellgespräch weiterführen konnte (Systemprompt, Sampler und Verlauf exakt gleich) oder ein neues anlegen musste. |

Die Werte gelten je Anfrage und hängen an der angezeigten Antwort. Sie liegen nur im Arbeitsspeicher: Nach Neustart oder
erneutem Öffnen des Chats steht unter alten Antworten nichts mehr. Erzeugt die Doppelt-Prüfung eine Antwort neu, zeigt die
Blase nur die Werte des zweiten Versuchs. Einen „Re-Read“, der eine gespeicherte Antwort wieder ausgibt, gibt es nicht:
Öffnen oder Neuladen eines Chats (`ChatViewModel.load`) liest nur die Nachrichten aus der Datenbank und startet keine
Anfrage (Test E: erfüllt laut Code).

## 3. Befunde

**A1 – Rückfragen an die Figur werden nicht erkannt (hoch, Hauptursache).** `DialogueStateTracker.intent` kennt keine
Rückfrage: „ja und du“ → SMALLTALK, „Und du?“, „Wie war es bei dir?“, „Warum denn?“, „Wann genau?“, „Wie meinst du das?“,
„Und was steht an?“ → ASK. `promptLines` gibt für beide nichts aus; im Zug steht nur die Uhrzeit
(`heute_keinBezugshinweisImZugNachRueckfrage`). Auch `ChatIntent` (Erlebnis-Erkennung) erkennt nichts davon.

**A2 – Vorangestellte Wiederholung fällt durch die Doppelt-Prüfung (mittel).** `RepeatCheck` misst, wie viel der neuen
Antwort schon in einer alten steht. Steht die alte Antwort vorne und kommt Neues dazu, sinkt der Wert unter die Schwelle.

**A3 – Zeitmarke erst im nächsten Zug (niedrig, nur Tempo).** `send()` setzt die Marke „[am nächsten Tag]“ nur vor
Nachrichten im Verlauf, nicht vor die aktuelle (`TimeLens.marker`). Die Engine merkt sich den Verlauf ohne Marke, beim
nächsten Zug steht er mit Marke da → kein Fortsetzen, alles neu lesen (+2–3 s). Gleiches gilt, wenn der angezeigte Text
vom Rohtext abweicht (Glättung durch `TurnFinisher`).

**Geprüft und unauffällig:** Streaming (Blase wird nur aus der eigenen Anfrage gefüllt, beim zweiten Versuch vorher geleert),
Speichern (einmal, mit eigener ID, angezeigter Text), Laden (keine neue Anfrage, Reihenfolge nach Einfügen), parallele
Anfragen (Senden gesperrt, solange eine Antwort läuft). Explizite Wiederholungswünsche werden heute nirgends blockiert.

## 4. Korrekturplan (Phase 2, nur nach Freigabe)

| Nr | Änderung | Wo | Risiko | Test |
|---|---|---|---|---|
| R1 | Neue Erkennung „Rückfrage“ (z. B. „und du“, „und bei dir“, „und selbst“, „wie war es bei dir“) und kurze Anschlussfragen („warum denn“, „wann genau“, „wie meinst du das“, „und was steht an“). Dazu eine Zugzeile: „Dein Gegenüber fragt zu deiner letzten Nachricht nach. Beantworte genau das, kurz und direkt. Wiederhol deine letzte Nachricht nicht.“ Bei Rückfragen: „… fragt dich dasselbe zurück: erzähl kurz von dir.“ | `DialogueStateTracker` (eine Erkennung, keine zweite Pipeline) | gering | A1-Tests umdrehen, Tests A–C, H |
| R2 | Doppelt-Prüfung erkennt auch „alte Antwort vorne dran“: Beginnt die Antwort mit ≥ 80 % der letzten Antwort, wird dieser Teil abgeschnitten, wenn danach noch ein ganzer Satz bleibt; sonst einmal neu erzeugen. Nicht bei ausdrücklichem Wiederholungswunsch („wiederhol“, „nochmal sagen“). | `RepeatCheck`, Aufruf in `send()` | gering | A2-Test umdrehen, Test D |
| R3 | Zeitmarke schon beim Senden vor die aktuelle Nachricht setzen, damit der nächste Zug fortgesetzt werden kann. | `ChatViewModel.send()` | keins (Modell sieht die Marke einen Zug früher) | Code-Test der Verlaufsbildung |
| R4 | Diagnose ergänzen: `prefix_repeat` (ja/nein) und ob die Antwort gekürzt wurde. | `TurnDiagnostics` | keins | JVM |
| R5 | Messfall „Anschlussfragen“ im Messen-Tab (Mara, Lena): Tests A–D und H als Skript, 3 Startwerte, Texte an. Zählt Antworten, die mit der vorigen beginnen, und ob die Rückfrage beantwortet wurde. | `bench` | keins | Gerät (Phase 3) |

Abstimmung: `DialogueStateTracker` und die Rückfrage-Prüfung aus PR #67 gehören dem Thread „Gespräche natürlicher machen“.
R1 erweitert genau diese Stelle, statt einen eigenen Kontextspeicher aufzubauen.

## 5. Phase 2: umgesetzt (Freigabe Patrick 2026-12-11, R1–R5 wie empfohlen)

In einfachen Worten: Die Figur merkt jetzt, wenn du „und du?“ oder „warum denn?“ fragst, und bekommt dazu einen kurzen
Hinweis. Fängt eine Antwort trotzdem mit der vorigen Antwort an, schneidet VERA diesen Teil ab (oder lässt die Antwort
einmal neu schreiben, wenn sonst nichts übrig bliebe). Nach einer Pause muss die Laufzeit den Verlauf seltener neu einlesen.

| Nr | Umgesetzt |
|---|---|
| R1 | `DialogueStateTracker`: neue Absichten `ASK_BACK` (Rückfrage: „ja und du“, „und bei dir?“, „und selbst?“, „wie war es bei dir?“, „und wie geht's dir?“) und `CLARIFY` (kurze Nachfrage: „warum denn?“, „warum so früh?“, „wann genau?“, „wie meinst du das?“, „und was steht an?“, „echt?“). Nur bei kurzen Nachrichten (bis 8 Wörter); eine lange Erzählung mit „und du“ am Ende bleibt eine Erzählung. Begrüßung, „und dann?“ und „und?“ behalten ihre Einordnung. Zugzeilen: „Dein Gegenüber fragt dich dasselbe zurück. Erzähl kurz von dir, ohne deine letzte Nachricht zu wiederholen.“ bzw. „Dein Gegenüber fragt zu deiner letzten Nachricht nach. Beantworte genau das, kurz und direkt, ohne sie zu wiederholen.“ `SituationLens` wertet beides als direkte Frage (vorher bekam „ja und du“ die Zeile „Antworte kurz“). Rückfragen wechseln nie das Thema. |
| R2 | `RepeatCheck.repeatedPrefix`: sucht den kürzesten Satzanfang der Antwort, der ≥ 80 % der letzten Antwort enthält und selbst zu ≥ 80 % daraus besteht. Bleiben danach mindestens 3 Wörter, wird der Anfang abgeschnitten; sonst einmal neu erzeugt (wie bei der ganzen Wiederholung). Ausnahme: „wiederhol“, „nochmal sagen/schreiben“, „sag das nochmal“, „was hast du gesagt“ (Test D). Nur im normalen Chat, wie die bisherige Doppelt-Prüfung. |
| R3 | `ChatViewModel.send()` setzt die Zeitmarke („[am nächsten Tag]“) schon beim Senden vor die Nachricht an die Laufzeit, genau so, wie sie im nächsten Zug im Verlauf steht. Gespeichert und angezeigt wird weiter nur dein Text. Der Messlauf macht es genauso. |
| R4 | `TurnDiagnostics` (Version `ci-3`): `prefix_repeat`, `trimmed`, `intent` (nur der Name der Absicht, kein Text). |
| R5 | Messen-Tab, Chip „Anschlussfragen (Mara, Lena)“ (Skript NA): Begrüßung der Figur, „Ja, und du?“, „Warum so früh?“, „Und was steht heute an?“, „Was musst du da genau machen?“, Wiederholungswunsch, Gute Nacht, 12 Stunden Pause, „Guten Morgen 😊“, „Ja, und du?“. Neue Probe `NoEcho`: FAIL, wenn die Antwort die vorige ganz oder als Anfang wiederholt. Gesprächsfluss-Vergleich wie bei den anderen Fluss-Skripten. |

Grenzen: Das Abschneiden geschieht nach dem Schreiben; während des Schreibens sieht man den wiederholten Anfang kurz.
Nach dem Abschneiden passt der gemerkte Verlauf der Laufzeit nicht mehr zum gespeicherten Text, der nächste Zug wird dann
einmal neu eingelesen (wie nach jeder Neuerzeugung). Die Zeitmarke rechnet mit dem Sendezeitpunkt; nach einem
App-Neustart kommt der Zeitstempel aus der Datenbank (wenige Millisekunden später), was nur genau an einer Tages- oder
Stundengrenze einen Unterschied machen kann.

Tests: `AnschlussfragenAuditTest` umgedreht (10 Tests, darunter Tests A–D, H als Erkennung), `TurnDiagnosticsTest`.
Dazu Probe-Test `noEchoProbe` im Messlauf. Alle 741 JVM-Tests grün. ADR-055.

Phase 3 (Gerät, Patrick): Messfall „Anschlussfragen“ mit 3 Startwerten und Texten an, dazu im echten Chat einmal
„guten Morgen“ → „ja und du“. Unter der Antwort darf nach einer Pause beim ersten Zug weiter „neu eingelesen“ stehen,
beim Zug danach sollte wieder „fortgesetzt“ stehen.
