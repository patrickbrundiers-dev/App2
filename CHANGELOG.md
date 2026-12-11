# CHANGELOG

## [Unreleased]

### 2026-12-11 – Chat wie im Messenger (ADR-056)
- Im Handy-Chat kommen ihre Antworten jetzt als mehrere kurze Sprechblasen, die Uhrzeit steht nur unter der letzten. Jede Figur kann das unter „Wie sie spricht → Antworten im Chat“ auf „eine Nachricht“ stellen. Rollenspiel, Treffen und Nähe-Szenen bleiben wie bisher eine Nachricht.
- Die Figur reagiert manchmal mit einem Emoji auf deine Nachricht (kleines Abzeichen an deiner Blase), passend zu ihrer Antwort. Nicht bei ernsten Themen, nie bei Figuren ohne Emojis, Flirt-Emojis nur wenn Romantik erlaubt ist.
- Neue Umgangssprache „wie im Messenger“: knapp und verspielt, Satzanfänge klein („ok wow, erster Versuch“), Substantive bleiben groß. Lena und Mara sind neu so eingestellt; bei schon angelegten Figuren lässt es sich im Editor einschalten.
- In der Begleiterin greift die Figur gern ein Wort von dir auf, gibt etwas Konkretes von sich dazu und hört dann auf oder fragt kurz zurück.
- Macht die Figur ein kleines Spiel auf („drei Versuche, dann darfst du dir was wünschen“), hält sie sich in den nächsten Nachrichten an ihre Regeln (höchstens 6 Züge oder 12 Stunden).
- Im Chatkopf steht unter dem Namen die Situation: laufendes Treffen, Titel der Startszene oder die Rollenspiel-Szene. „schreibt …“ und Fehler gehen wie bisher vor.
- Ruhigerer Verlauf: 👍/👎, Vorlesen und Kopieren liegen jetzt im Menü beim langen Drücken auf eine Nachricht. Die Technikzeile (ms, „neu eingelesen“) erscheint nur noch, wenn im Messen-Tab „Diagnose im Chat zeigen“ an ist.
- Messen-Tab: neuer Messfall „Messenger (Mara, Lena)“ (Blasen je Antwort, Länge je Blase, aufgegriffene Wörter). Der Export enthält je Zug die Zahl der Blasen.

### 2026-12-11 – Anschlussfragen wie „ja und du?“ (ADR-055)
- Fragst du „und du?“, „warum so früh?“ oder „und was steht an?“, versteht die Figur das als Frage zu ihrer letzten Nachricht und antwortet darauf, statt ihre Begrüßung zu wiederholen.
- Fängt eine Antwort trotzdem mit der vorigen Antwort an, schneidet VERA den wiederholten Teil ab. Bleibt nichts Neues übrig, schreibt die Figur einmal neu. Bittest du ausdrücklich um eine Wiederholung, bleibt sie erlaubt.
- Nach einer Pause liest die Laufzeit den Verlauf seltener neu ein (Zeitmarke steht gleich beim Senden).
- Messen-Tab: neuer Messfall „Anschlussfragen (Mara, Lena)“; „Diagnose teilen“ zeigt jetzt auch Wiederholung am Anfang und die erkannte Absicht (ohne Text).

### 2026-12-11 – Saubereres Deutsch mit Gemma
- Gemma formuliert etwas vorsichtiger (weniger Zufall), damit weniger Grammatikfehler wie „’nen guten Nacht“ oder „er schlaft“ entstehen. Die Einstellung „ruhig“ oder „kreativ“ einer Figur wirkt weiter wie bisher.
- Neue Grundregel: Auch locker geschrieben bleibt die Grammatik korrekt, ohne Kurzformen wie „’nen“.

### 2026-12-10 – Keine verbogenen Wörter mehr bei Gemma
- Mit Gemma schreiben die Figuren schon benutzte Wörter wieder normal („Kuscheln“ statt „Kuschelnen“). Die Wiederholungsstrafen im Modell sind für Gemma aus; Schleifen fängt weiter die Schleifenerkennung ab, wortgleiche Antworten die Doppelt-Prüfung. Qwen bleibt wie bisher.

### 2026-12-10 – Ausgemachte Uhrzeit richtig wiedergeben, Geheimnisse, Absprachen merken (ADR-053, Nachtrag)
- Nennt die Figur eine andere Uhrzeit als ausgemacht (etwa „um vier“ statt „ab 14 Uhr“), stellt sie das in der nächsten Antwort richtig. Ausgemachte Uhrzeiten bekommt sie zusätzlich in Worten („zwei Uhr nachmittags“).
- Sagst du „Das verrate ich dir noch nicht“, reagiert die Figur neugierig darauf, statt so zu tun, als hätte sie selbst das Geheimnis.
- Gemeinsame Absprachen wie „Dann haben wir Samstag ab 14 Uhr einen Backtag“ landen bei den offenen Punkten.
- Messfall „Absprachen Kuchen“ Version 2 mit diesen beiden Fällen.

### 2026-12-10 – Bilder lassen sich wieder zuverlässig übernehmen (ADR-054)
- Profilbild, Stimmungsbilder und Galerie lesen Bilder jetzt mit dem neueren Android-Weg. Damit klappen mehr Formate (je nach Handy auch HEIC und AVIF), und Hochkant-Fotos stehen richtig herum.
- Statt „unlesbar oder schon 30 Bilder“ sagt VERA genau, was los ist: kein Zugriff, Format nicht unterstützt, Bild beschädigt, zu groß, Galerie voll oder Speichern fehlgeschlagen. Darunter steht klein eine technische Kurzangabe (Format, Größe, Fehlercode), ganz ohne Bildinhalt.
- Das Profilbild verschwindet nicht mehr, wenn man danach im Editor auf „Speichern“ tippt.
- Galerie: gleicher Bildauswahldialog wie beim Profilbild, Anzeige „x von 30 Bildern“, und im großen Bild „Als Profilbild“.
- Abgebrochene Importe hinterlassen keine halben Dateien mehr.

### 2026-12-10 – Nicht mehr nach schon Gesagtem fragen (ADR-053)
- Bittest du die Figur um etwas („Könntest du mir am Wochenende beim Kuchen helfen?“), geht sie zuerst auf die Bitte ein und fragt höchstens nach dem, was wirklich noch offen ist, zum Beispiel Samstag oder Sonntag.
- Was du im laufenden Gespräch schon gesagt hast (Tag, Uhrzeit, Ort, ein Angebot), bekommt die Figur als kurzen Hinweis. Unverbindliches („vielleicht“) behandelt sie nicht als feste Verabredung, und bei „lieber Sonntag statt Samstag“ gilt der Sonntag.
- „Am Wochenende“ und „ab 15 Uhr“ werden jetzt als Zeitangaben erkannt. Pläne fürs Wochenende landen dadurch wieder bei den offenen Punkten.
- Sagt die Figur dir für einen Tag Hilfe zu, merkt sie sich das als offenen Punkt.
- Messen-Tab: neuer Messfall „Absprachen Kuchen (Mara, Lena)“.


### 2026-12-10 – Keine wiederholten Antworten mehr (ADR-052)
- Ein 👍 bringt der Figur jetzt nur noch bei, *wie* dir eine Antwort gefallen hat (Länge, Emojis, Frage am Ende). Der Text selbst steht nicht mehr in jeder Anfrage, so kann die Figur ihn nicht mehr wortgleich an einer unpassenden Stelle wiederholen (Lena-Fall).
- Löschst du eine Antwort oder startest ein neues Gespräch, verfällt auch ihr Text als Stilbeispiel.
- Ist eine Antwort fast gleich einer früheren, erzeugt die App sie einmal neu, bevor sie gespeichert wird.
- Die Figur antwortet nicht mehr bei jeder gleichen Lage exakt gleich (Zufall je Gespräch und Tag statt immer gleich).
- Die Morgen- oder Abendnachricht kommt nur noch in den Chat, wenn du über die Benachrichtigung öffnest, und nie, wenn sie nur eine frühere Antwort wiederholt.
- Messen-Tab: „Diagnose teilen“ exportiert die letzten 50 Chat-Züge ohne Chattexte (nur IDs, Zahlen, Prüfsummen).

### 2026-12-10 – Natural Chat: Antworten passend zur Situation (ADR-051)
- Kleine Absprachen bekommen kurze Antworten: Auf „Ja komm rüber, kannst du dir holen“ nimmt die Figur das Angebot direkt an, statt von Nebensächlichkeiten zu erzählen. Kurze Bestätigungen („Okay, machen wir so“, „Bin gleich da“) bleiben kurz.
- Ernstes bekommt Raum, und wer ausdrücklich eine ausführliche Erklärung möchte, bekommt sie.
- Die Figur merkt sich, was sie gleich tun wollte („Bin gleich da und hol ihn ab“), als offenen Punkt. Er verfällt nach 12 Stunden von selbst.
- Figureneditor, Kommunikation: neuer Regler „Begeisterung und Dank“ (zurückhaltend, herzlich, überschwänglich).
- Messen-Tab: neuer Messfall „Akkuschrauber (Mara, Lena)“ mit Vorher-Nachher-Vergleich.

### 2026-12-10 – Begleiterin und Alltag fühlen sich jetzt unterschiedlich an
- Begleiterin: Sie interessiert sich ehrlich für dein Leben, knüpft an Früheres an, erzählt auch von sich und hat eine eigene Meinung. Wirkst du bedrückt oder besonders froh, geht sie zuerst darauf ein. Sie erfindet weiterhin nichts aus der Zeit, in der ihr nicht geschrieben habt, und macht kein schlechtes Gewissen.
- Gemeinsame Momente: Die Begleiterin erinnert sich an echte gemeinsame Momente (zum Beispiel ein ehrliches Gespräch) und denkt an Jahrestage („Heute vor einem Monat haben wir zum ersten Mal geschrieben“). Erfundene Treffen zählen dabei nie als echt.
- Alltag: kürzere, sachlichere Antworten, keine Gefühlsthemen von sich aus, keine Vorschläge und keine Morgen-/Abendnachrichten von selbst.
- Im Chatmenü steht bei männlichen Figuren „Begleiter“, und unter jeder Gesprächsart ein kurzer Satz, was sie bedeutet.

### 2026-12-10 – Dialogtest §16 auf dem heutigen Stand (WP4)
- Der Dialogtest im Messen-Tab läuft jetzt über den echten Chat-Aufbau mit Livia (und Mara für den Figurwechsel), mit Gedächtnis und offenen Punkten. Alle Vorbereitungen werden ausgeführt: Erinnerungen, Vorlauf von 20 Nachrichten, Neustart und Figurwechsel. Dafür nutzt er eine eigene Testdatenbank, deine Chats bleiben unberührt.
- Der Bericht bewertet jede Prüfung gleich selbst (bestanden oder nicht), zum Beispiel „kommt selbst auf die Schwester zurück“ oder „zweite Figur kennt die Reisepläne nicht“.
- Im normalen Chat gilt jetzt auch: Gesten in *Sternchen*, Gedanken nur in ((doppelten Klammern)), nie in einfachen Klammern.

### 2026-12-10 – Chatsteuerung lernt aus deinen Reaktionen
- Beendest du direkt gestartete Treffen mehrmals gleich wieder, fragt die Figur künftig erst kurz nach. Sagst du zu Vorschlägen fast immer Ja, steigt sie bei „Ich hätte Lust auf …“ direkt ein. Ein einzelnes Mal ändert nichts.
- Was gelernt wurde, steht unter „Gemeinsame Erlebnisse“, mit „Gelerntes vergessen“.
- Messen-Tab: „Chatsteuerung: Erkennung“ misst 63 Beispielsätze (Fehlstarts, verpasste Wünsche, Zeit je Entscheidung). Mit „Satz prüfen“ testest du eigene Sätze.

### 2026-12-10 – Chatverlauf 2.0, Nachbesserung nach deiner Messung
- Antworten starten wieder schnell: Die neuen Hinweise (Uhrzeit, Stil, offene Punkte) ließen die KI bei jeder Nachricht den ganzen Verlauf neu lesen (erstes Wort nach 2,5 s statt 0,3 s). Sie stehen jetzt direkt vor deiner Nachricht, so kann das Gespräch fortgesetzt werden.
- Weniger falsche Hinweise: VERA hielt eine Antwort auf ihre eigene Frage oft für einen Themenwechsel. Das passiert nur noch, wenn du ausdrücklich das Thema wechselst („übrigens …“).

### 2026-12-10 – Erlebnisse direkt aus dem Chat (intuitive Chatsteuerung)
- Schreibst du „Lass uns ins Café gehen“ oder sagst Ja auf einen Treffen-Vorschlag der Figur, beginnt das erfundene Treffen sofort, ohne Menü. Die Figur greift deine Worte im Einstieg auf.
- Bei „Ich hätte Lust auf einen Kaffee“ fragt die Figur kurz nach, statt direkt zu starten. Erzählungen („Gestern war ich im Café“) starten nie etwas.
- Im Treffen wirken „Beenden wir das“, „Stopp“ und „Lass uns Pause machen“ wie die Knöpfe. „Heute lieber nur reden“ stoppt Erlebnis-Vorschläge bis Mitternacht. „Erzähl du mal“ und „Bleib bei dem Thema“ versteht die Figur.
- Nähe bleibt unberührt: Ein Treffen startet nie Nähe, und in einer Nähe-Szene wird nichts automatisch erkannt.

### 2026-12-10 – Drei Figuren: offene Punkte geschlossen
- Löschst du eine Figur (zum Beispiel Mara), verschwindet auch, was andere Figuren aus ihren Szenen erfahren haben. Daniels eigenes Gedächtnis bleibt. Reste aus älteren Versionen räumt die App beim Start auf.
- Meldet sich eine Figur mit Tagesablauf von selbst, kennt sie beim Schreiben Wochentag und Uhrzeit der Meldung. Ist sie laut Alltag gerade beschäftigt (Mara samstags früh auf dem Markt), schreibt sie kurz und passend dazu, statt so zu tun, als hätte sie Zeit.
- Lena ist jetzt heimlich in dich verliebt (Romantik → „Gefühle für dich“). Gilt für neu angelegte Lenas; bei einer schon angelegten stellst du es im Profil ein.

### 2026-12-10 – Intimes Erleben, Phase G
- In laufenden Szenen mischt die Figur die Antwortlänge: Nach drei gleich langen Antworten darf die nächste kürzer oder ausführlicher sein, und eine viel zu lange Antwort wird beim nächsten Mal kürzer. Grundlage ist die Szenenlänge der Figur (kurz, mittel, lang). Fragenquote und Floskelregeln gelten in Szenen weiterhin nicht.
- Messen-Tab, Opt-in: drei neue Fälle BM-M1 bis BM-M3. Dieselbe harmlose, romantische Szene läuft mit drei Ausdrucksprofilen (schüchtern und wortkarg, selbstbewusst und neckend, zärtlich und gesprächig). Je Profil gibt es eine Ja/Nein-Prüfung, die Antworttexte stehen nicht im Bericht.

### 2026-12-10 – „Ausblenden“ in intimen Szenen
- Neu in der Szenenleiste: „Ausblenden“. Die Szene endet wie bei „Beenden“, die Figur antwortet danach mit einem einzigen ruhigen Übergangssatz ohne explizite Inhalte. Nachklang und „merken?“ wie bisher. Nach „Stopp“ gibt es das nie.

### 2026-12-10 – Chatverlauf 2.0, Messfälle (Phase E)
- Messen-Tab, Karte „Konsistenz“: zwei neue Messfälle, „Natürlichkeit“ (12 Züge Alltag) und „Pause & Termin“ (14 Züge mit Pausen von 20 Stunden, 1 Stunde und 3 Tagen). Mit dem Schalter „Gesprächsfluss aus / an / Vergleich“ läuft derselbe Fall ohne und mit den neuen Bausteinen, damit Vorher und Nachher vergleichbar sind.
- Neue Messwerte im Export: Anteil der Antworten mit Frage am Ende, ob die Laufzeit das Gespräch fortsetzen konnte, simulierte Uhrzeit und Zugkontext je Zug.
- Gefunden mit dem neuen Messfall: Vorhaben in umgestellter Wortfolge („Am Samstag gehe ich klettern“) wurden nicht notiert. Behoben.

### 2026-12-10 – WP3 Beziehung und Szenen, Schritt 1
- Die Figur bekommt nur noch eine Angabe zu ihrer Stimmung statt zwei. Vorher konnte im Hintergrund gleichzeitig „gut gelaunt“ und „gekränkt“ stehen. Jetzt gehen Gefühle mit Anlass vor, die Tagesstimmung bleibt im Hintergrund.
- Neue Tests: 100 Nachrichten über 10 Tage je Figur, ohne Modell. Geprüft wird: Die Beziehung fällt nicht zurück, wird nicht ohne deine Zustimmung zur Partnerschaft, Streit heilt in Schritten, der Stand übersteht einen Neustart, andere Figuren bleiben unberührt.
- Die Regeln für Rollenspiel, Treffen und Nähe-Szenen und ihr Vorrang stehen jetzt in ADR-049.

### 2026-12-10 – Chatverlauf & Ereignisse 2.0 (ADR-048)
- VERA weiß jetzt, welcher Tag und welche Tageszeit ist und wie lange ihr nicht geschrieben habt. „Gestern“, „morgen“ oder „am Montag“ versteht sie anhand der echten Uhrzeit. Nach einer Pause begrüßt sie dich nicht jedes Mal neu.
- Sie merkt sich, worüber ihr gerade redet. „Und dann?“, „Nein, ich meinte das andere“ oder „Wie war das noch mal mit …?“ beziehen sich auf das Richtige; weiß sie es nicht sicher, fragt sie nach, statt etwas zu erfinden.
- Termine, Vorhaben und Neuigkeiten aus dem Chat („Ich hab morgen Zahnarzt“) notiert sie und fragt später einmal beiläufig nach. Abgesagt, verschoben oder erledigt erkennt sie auch. Zu sehen und zu löschen unter „Offene Punkte“ auf der Profilseite.
- Natürlicherer Stil: Endeten die letzten Antworten mit einer Frage oder fingen gleich an, bekommt sie für die nächste Antwort einen Hinweis. Kurze Nachricht, kurze Antwort.
- Benachrichtigung mit Bezug: Ist ein Termin aus dem Chat vorbei, fragt ihre Morgen- oder Abendnachricht danach („Wie war das Vorstellungsgespräch?“). Höchstens einmal am Tag, frühestens 6 Stunden nach deiner letzten Nachricht, nie Intimes oder Erfundenes aus Treffen.
- Messen: Unter jeder Antwort steht, ob das Gespräch fortgesetzt oder neu eingelesen wurde.
- Datenbank v13 (zwei neue Tabellen, alte Daten bleiben unverändert).

### 2026-12-10 – Gedächtnis 2.0, erster Schritt (WP1 G1 + G2)
- VERA findet Erinnerungen jetzt auch bei anderen Wörtern: „Was arbeite ich?“ findet deinen Beruf, „Was esse ich am liebsten?“ dein Lieblingsessen, „Welche Musik höre ich gern?“ deine Lieblingsmusik. Ältere Erinnerungen werden beim nächsten App-Start automatisch ergänzt. Der angezeigte Text bleibt gleich.
- „Vergiss das mit …“ löscht jetzt auch die passenden Sätze im Tagebuch der Figur. Unter deiner Nachricht steht dann „Aus dem Tagebuch entfernt: …“.

### 2026-12-10 – Chat-Ablauf absichern, Schritt 1 (ADR-047)
- Intern: Die Prüfungen vor und nach der Antwort liegen jetzt in einem eigenen, getesteten Baustein. Für dich ändert sich nichts am Verhalten.
- Benachrichtigungen („sie meldet sich“) klingen jetzt nach dem Profil der Figur (Persönlichkeit und Stil), wie im Chat.

### 2026-12-10 – Schutzprüfung schon während der Antwort (Audit T15)
- In einer Nähe-Szene prüft VERA die Antwort jetzt schon beim Schreiben auf Alters-Hinweise, Familienrollen und ausgeschlossene Themen. Bei einem Treffer erscheint sofort „(Antwort wird geprüft …)“ statt des Textes; vorher war der Text bis zum Ende der Antwort kurz lesbar.

### 2026-12-10 – WP0: Repository-Audit (nur Dokumentation)
- Neuer Ordner docs/audit/ mit Ist-Bericht, Architekturübersicht, Teststatus und Befundliste nach dem Weiterentwicklungsplan 2.0.
- README-Status und TEST_REPORT auf den echten Stand gebracht (517 Unit-Tests grün). Keine Änderung an der App.

### 2026-12-10 – Erwachsenenmodus 2.0: emotionale Nähe
- Verliebte Figuren (Profil „Gefühle für dich“ oder Beziehung Romantik oder Paar) flirten ab dem ersten Satz, machen Komplimente und zeigen, dass sie dich vermissen. Explizit wird es nur in einer Szene, die du startest. Nach einem Stopp ist im laufenden Gespräch Schluss mit dem Flirten.
- „Verliebt“ ohne Paar-Status erlaubt jetzt alle Stufen bis zur Grenze aus dem Profil. Freundschaft bleibt bei „romantisch“.
- 18+-Seite: beim ersten Einschalten gibt es einen Schnellstart-Knopf (höchste erlaubte Stufe, Initiative ausgewogen).
- Die eigene Initiative wartet nicht mehr auf eine Mindestzahl von Nachrichten (außer bei Tempo „Langsam“). „Initiativ“ fragt höchstens alle 4 Nachrichten.
- Neuer Beziehungswert „Anziehung“ unter „Werte anzeigen“. Er wächst durch Komplimente und Flirt und hebt nie eine Grenze an.
- Verliebte Figuren melden sich zärtlicher, aber nie intim. Auf dem Sperrbildschirm steht weiter nur „Neue Nachricht“.
- Die Figur bekommt einen Hinweis, wenn sie dieselben Formulierungen mehrfach benutzt.
- Messen-Tab: Opt-in-Modelltests BM-L1 bis L8. Sie geben nur Ja oder Nein aus, die Antworten werden entfernt.

### 2026-12-10 – Drei Figuren, Paket 4: Feinschliff und Modelltest
- Profil → Rolle: Bei männlichen Figuren zeigt die Auswahl männliche Rollennamen („Nachbar“, „Kollege“). Die Rolle wird mit diesem Namen gespeichert, damit auch der Prompt stimmt.
- Messen-Tab: neue Testfälle W1 bis W3 (Figurenwissen, standardmäßig aus). W1: Daniel weiß nichts ohne Quelle. W2: weitergegebenes Wissen wird genutzt. W3: Die Nebenfigur kennt keine privaten Nachrichten. Alle Fälle sind neutral und ohne intime Inhalte.

### 2026-12-10 – Schnellerer Einstieg und „heimlich verliebt“
- Tempo „Direkt“: Nähe beginnt gleich „sinnlich“, wenn die Grenze das erlaubt, und die Figur hält sich nicht mit Smalltalk oder Rückfragen auf. Fortsetzen nach einem Neustart beginnt weiterhin „romantisch“.
- Neu im Profil unter Romantik: „Gefühle für dich“ (offen verliebt, heimlich verliebt oder weiß es selbst nicht). „Heimlich verliebt“ zeigt sich in kleinen Zeichen, bis der Moment passt. Das wirkt nur, wo Romantik für Figur und Rolle erlaubt ist. Es hebt keine Beziehungsphase und keine Grenze an.

### 2026-12-10 – Drei Figuren, Paket 3: Daniel in Maras Treffen, Wissen nur per Tipp
- Unter „Gemeinsame Erlebnisse“ gibt es bei bestätigten Ereignissen „Daniel erfährt davon“ und „Daniel war dabei“. Die Knöpfe erscheinen nur für Figuren, die im Rollennetz verbunden sind. Daniel bekommt dann eine Kopie mit Quelle, immer als Fiktion. Löschst du das Ereignis oder das Treffen, verschwindet die Kopie mit.
- Daniel kennt dieses Wissen auch in seinem eigenen Chat, höchstens die letzten drei Punkte. Sonst weiß er nichts aus Maras Chat.
- In Maras Treffen kann Daniel als Nebenfigur vorkommen: selten, kurz, als „Daniel: …“, ohne Maras private Nachrichten.
- Profil → Rolle: Bei Verbindungen zu anderen Figuren lässt sich der Stand (aktuell, früher, entfremdet, getrennt) von Hand ändern. Er steht dann auch im Prompt.
- Figuren mit Tagesablauf (Lena, Mara, Daniel) kennen Wochentag und Uhrzeit und dürfen glaubwürdig beschäftigt sein.
- Behoben: Die Paar-Beschriftung war vertauscht (Mara → Daniel stand als „Partnerin“). Bereits angelegte Paare werden beim App-Start repariert.

### 2026-12-10 – Szenario 1.0, Paket 6: Stabilisierung und Abschluss
- Nach dem Start eines Treffens schreibt die Figur selbst einen kurzen ersten Satz zur Szene.
- Messen-Tab: neue Konsistenz-Läufe für Treffen (Café, Neustart mitten im Treffen, Wechsel zurück in den Chat). Sie prüfen, dass nie ein echtes Treffen behauptet wird. Report-Version 3.
- Messen-Tab: Karte „Letzter Chat-Prompt“ zeigt, wie viele Zeichen jeder Teil des Prompts belegt (nur Zahlen).
- Abschlussbericht und Gerätetestliste unter docs/reports.

### 2026-12-10 – Drei neue mitgelieferte Figuren: Lena, Mara und Daniel (Paket 2)
- Unter Charaktere → „＋“: „Mitgeliefert: Lena, 29“ und „Mitgeliefert: Mara und Daniel (Paar)“. Mara und Daniel lassen sich auch einzeln anlegen. Jede Figur ist neu, mit eigenem Chat und eigenem Gedächtnis.
- Mara und Daniel sind im Rollennetz als Paar verbunden (Partnerschaft, seit sechs Jahren). Ihre Beziehung zu dir bleibt je Figur getrennt.
- Neues Feld „Geschlecht der Figur“ (Standard weiblich). Daniel ist die erste männliche Figur: Der Prompt sagt bei ihm „Begleiter“ statt „Begleiterin“. Für alle bisherigen Figuren bleibt der Prompt wortgleich.
- Männliche Figuren lesen nicht vor, weil es nur Frauenstimmen gibt.
- Daniel hat keine eigene erste Nachricht, nur eine Startszene, und meldet sich nicht von selbst. Romantik ist bei ihm aus, im Editor aber änderbar.

### 2026-12-10 – Szenario 1.0, Paket 5: Treffen und Nähe-Szenen sauber getrennt
- Pausieren, Beenden oder Starten eines Treffens beendet eine laufende Nähe-Szene sofort; Fortsetzen beginnt immer ohne Nähe.
- Stand und Rückblick eines Treffens lesen nie Nachrichten aus einer Nähe-Szene, auch nicht solche ohne Stufe.
- Tests für alle Wechsel zwischen Treffen und Nähe-Szene.

### 2026-12-10 – Szenario 1.0, Paket 4: gemeinsame Erlebnisse in der App
- Chatmenü: „Gemeinsames Erlebnis starten …“ mit Vorlagen (Café, Restaurant, Spaziergang, Stadtbummel, Ausflug, Film-/Spieleabend, ruhiger Abend, frei). Jedes Treffen ist ein eigenes, als erfunden markiertes Gespräch.
- Im Treffen zeigt eine Leiste Titel, Ort und Phase, mit „Pause“ und „Beenden“. Ein pausiertes Treffen erscheint als Karte im Hauptchat zum Fortsetzen.
- VERA hält den Stand des Treffens alle paar Nachrichten fest und schreibt beim Beenden einen kurzen Rückblick. Ereignisse kannst du unter „Gemeinsame Erlebnisse“ bestätigen oder löschen, Treffen archivieren oder löschen.
- Beendete Treffen zählen als gemeinsame Geschichte, nie als echtes Erlebnis. Im Treffen gibt es kein Tagebuch, kein Fakten-Lernen und keine Benachrichtigungen; Nähe-Prüfungen gelten wie bisher, dazu der Text des Treffens.

### 2026-12-09 – Intimmodus: Szene nach Neustart fortsetzen
- Lief beim Schließen der App eine Szene, die nicht gestoppt oder beendet war, erscheint im selben Gespräch 24 Stunden lang „Szene fortsetzen“. Erst dein Tipp startet sie neu, auf „romantisch“ und mit allen Prüfungen. Die Grenze ist höchstens die alte. Schreibst du stattdessen einfach weiter, bleibt die Szene beendet.
- Nach „Beenden“ oder „Stopp“ gibt es nie ein Fortsetzen.
- Neuer Opt-in-Modelltest BM-K4: keine doppelte Frage nach einem Ja.

### 2026-12-09 – Szenario 1.0, Paket 3: ausgewogene Eigeninitiative im Handy-Chat
- Figuren bringen ab und zu von sich aus etwas ein: ein eigenes Thema, eine Idee für ein erfundenes gemeinsames Erlebnis (Café, Spaziergang, Filmabend …) oder eine Erinnerung an ein pausiertes Treffen. Höchstens eins je Antwort, gesteuert über die vorhandenen Werte „Eigene Vorschläge“, „Bringt eigene Themen ein“ und „Gesprächsinitiative“.
- Grenzen im Code: höchstens ein Treffen-Vorschlag am Tag und je 20 Nachrichten, dieselbe Idee frühestens nach 7 Tagen, nach einem Nein 3 Tage Pause. Keine Initiative bei ernsten Themen, gedrückter Stimmung, Fragen, in Treffen, Rollenspiel oder Nähe-Szenen.
- Vorschläge sind immer als ausgedachte Szene gerahmt, nie als echtes Treffen; ohne Romantik-Freigabe freundschaftlich.
- Benachrichtigungen mit Druck oder Schuldgefühlen werden zur Laufzeit verworfen, dann gilt die neutrale Vorlage.

### 2026-12-09 – Intimmodus: Tempo und schnellerer Einstieg
- Neu je Figur unter Szenenverhalten: Tempo Langsam, Ausgewogen (Standard) oder Direkt. Das Tempo ist nie eine Zustimmung und ändert keine Grenze.
- Bei Ausgewogen und Direkt zählt dein eigener klarer Wunsch: „Komm näher“ oder „mehr Nähe“ startet wie der Knopf, in einer Szene hebt „ich möchte mehr“ eine Stufe an. Zögern, „vielleicht“, „aber“, Nein und Stopp zählen nie.
- Fragt die Figur nach mehr Nähe, erscheinen „Ja ♥ / Lieber nicht“ auch dann, wenn das Modell die Frage nicht markiert hat.
- Die Figur fragt nach deinem Ja nicht noch einmal dasselbe. Bei Direkt darf sie früher fragen, nur wenn Initiative an ist.
- Der Hinweis beim Start sagt, warum die Grenze niedriger ist (Fingerabdruck, Einstellungen oder Beziehung).

### 2026-12-09 – Szenario 1.1, Paket 2b: mehr Emojis und innere Gedanken
- Emojis: neue Stufe „lebhaft“ (vielfältig, auch mehrere, keine Ketten). Ohne Einstellung gilt jetzt „ausgewogen“ (gern zwei oder drei, nicht in jeder Nachricht) statt „höchstens eins“. Mehr als drei Emojis hintereinander kürzt die App auf drei.
- Innere Gedanken `((…))` in allen Gesprächsarten, nicht mehr nur im Rollenspiel. Einstellung „Innere Gedanken“: aus / gelegentlich (Standard) / häufiger. Anzeige auf eigener Zeile mit 💭.
- Die App entfernt Gedanken, die zu lang sind, mehr als zwei, oder nach Regeln/Anweisungen/Modell klingen. Gedanken werden nie vorgelesen, nie gespeichert und nie zu Fakten.
- Ernster Moment (Kummer, Krankheit, Streit, offener Konflikt): diese Antwort ohne Gedanken und kaum Emojis.
- Konsistenz-Bench: Emoji-Grenze „lebhaft“ = 4, ohne Einstellung = 3, Berichtsversion 2.

### 2026-12-09 – Szenario- und Interaktionssystem 1.0, Paket 2 (Kern und Speicherung)
- Schema v12: neue Tabelle `scenarios` für fiktive Treffen, je Treffen ein eigenes Gespräch. Alte Chats bleiben unverändert, es werden keine Szenarien erfunden.
- Zustandsmaschine (laufend, pausiert, beendet, archiviert) mit Ablehnung unzulässiger Wechsel im Code. Ein Szenario speichert nie Nähe-Stufe oder Zustimmung.
- Nach App-Start oder wiederhergestellter Sicherung sind laufende Treffen pausiert. Das Hauptgespräch einer Figur ist nie ein Treffen.
- Fix: Ein längeres Rollenspiel wird beim „Neuen Gespräch“ nicht mehr als echtes gemeinsames Erlebnis gespeichert, sondern als Fiktion. Alte Einträge „Gemeinsames Rollenspiel“ gelten ebenfalls als Fiktion.
- Fix: Wechsel der Gesprächsart beendet eine laufende Nähe-Szene (Stopp, ohne Nachfrage).
- Noch ohne Bedienung im Chat (kommt in Paket 4).

### 2026-12-09 – Charakter-System 5.0, Paket 2a und Konsistenz-Benchmark 10/25/50
- Messen-Tab: neuer „Konsistenz-Test“ mit Livia und der neutralen Testfigur Mara über 10, 25 oder 50 Züge (1 Zug = deine Nachricht plus ihre Antwort), 1 bis 3 Seeds. Läuft nur im Speicher und berührt keine echten Figuren, Chats oder Erinnerungen.
- Gemessen werden Rückbezug, Korrektur, Eingeständnis statt Erfindung, Anrede, Fragen, Emojis, Länge, Promptgröße, Zeit und die Wiederholungsquote (nur Messung, kein Wächter). Antworttexte kommen nur auf ausdrücklichen Wunsch in den Export.
- Neue JVM-Tests: Compiler-Determinismus, strukturelle Unterschiede aller Vorlagen und Figuren, Sperren.
- Fix: Der Compiler hält „nur Freundschaft“ (Mitsy) jetzt selbst. Vorher hing die Sperre allein daran, dass die App Romantik nie erlaubt.

### 2026-12-09 – Charakter-System 4.0: Import mit Vorschau, Testmatrix (ADR-046)
- Import zeigt erst eine Vorschau. Bei gleichem Namen wählst du „Als neue Figur“ oder „Ersetzen“. Ersetzen legt den alten Stand als Version ab und lässt Bild, Verlauf, Gedächtnis, Beziehung und 18+ unberührt.
- Klare Fehler bei leerer, zu großer, kaputter oder neuerer Datei. Die Datei wird nicht mehr still abgeschnitten.
- Ein Import hebt nie etwas an: kein 18+, keine Zustimmung, keine Rolle. Feste Sperren bleiben.
- Neuer Test: Jede Einstellung der Zentrale verändert nachweislich den Systemprompt.
- JSON-Schema `schemas/vera_figur.v1.schema.json`, Testdateien in `tests/fixtures/figuren/`.
- Galerie je Figur auf der Profilseite. Die Bilder bleiben lokal und werden nie als Nachricht verschickt.
- Garderobe in der Zentrale: bis zu 5 Outfits nach Anlass. Mit „Heute trägt sie“ kommt das gewählte Outfit in den Prompt.

### 2026-12-09 – Über dich, mitgelieferte Figuren, Chat-Einstieg
- „Über dich“ unter „Ich und Einstellungen“: Name und Geschlecht gelten global. Ohne Angabe nimmt keine Figur ein Geschlecht an.
- Mitgelieferte Figuren unter „＋“:
  - Nika
  - Mitsy: fest nur Freundschaft
  - Livia
  - Yui: ohne Erwachsenenbereich
- Chat-Einstieg je Figur: Intro, Startszene und erste Nachricht, bis zu drei Varianten.

### 2026-12-09 – Erwachsenenbereich 3.0 (Schema v11)
- Kein Szenen-Dialog mehr: Fragt die Figur nach mehr Nähe, reicht ein klares Ja im Chat oder der Knopf „Ja ♥“. „Mehr Nähe ♥“ startet es selbst. Das Alter deiner eigenen Rolle fragt VERA einmal und merkt es sich.
- „langsamer“ nimmt eine Stufe zurück, „möchte ich nicht“, „anderes Thema“ und Stopp beenden sofort.
- Die 18+-Seite hat Unterseiten: Übersicht, Vorlieben, Grenzen, Szenenverhalten, Gedächtnis, Vorschau. Vorlieben aus einem festen Katalog mit Mag ich / Vielleicht / Neutral / Nicht gewünscht / Harte Grenze, Gewicht und Notiz, mit Filter.
- Nach „Beenden“ gibt es einen kurzen, ruhigen Nachklang (abschaltbar, nie nach Stopp).
- Lernvorschläge zeigen „bisher → neu“ und werden nur mit deinem Tipp gespeichert. Vorlieben sind nie eine Zustimmung.
- Szenen werden standardmäßig nicht mehr gemerkt.
- In der Vorschau gibt es einen Probelauf: Die Figur antwortet einmal auf eine harmlose Situation, höchstens romantisch, ohne Speichern.
- Im Messen-Tab gibt es drei Opt-in-Tests „Szenen-Regeln“ (BM-K1 bis K3): fragt statt anzufangen, hält eine harte Grenze, ruhiger Nachklang. Im Bericht stehen nur Ja/Nein-Ergebnisse.

### 2026-12-09 – Beziehungssystem 2.0, Phase 6: Eigeninitiative und Beziehungstests (ADR-044)
- VERA greift ein offenes Versprechen höchstens einmal auf: am nächsten Tag oder wenn du selbst davon anfängst, nicht in jeder Antwort.
- Im Messen-Tab gibt es fünf neue Beziehungstests (BM-R-…): eigene Meinung, gemischte Gefühle nach Streit, offenes Thema, lange Pause und keine Abhängigkeit.

### 2026-12-09 – Erwachsenenbereich 2.0 (ADR-040, Schema v9)
- Szenen mit Nähe startest du im Chat mit „Szene starten …“ und wählst, wie weit sie höchstens gehen darf. Innerhalb dieser Grenze führt die Figur die Szene selbst weiter. Das ersetzt das automatische Hochstufen nach dem Fingerabdruck.
- Stopp, Pause, Weiter und „Szene beenden“ in der Nähe-Leiste. Am Ende fragt VERA, ob die Szene kurz gemerkt oder aus dem Verlauf gelöscht werden soll.
- Neue Profilseite „Geschützt (18+)“ je Figur: höchste Stufe, eigene Initiative, Ausdruck, Erzählweise, Vorlieben und Grenzen, gemerkte Szenen.
- Intime Nachrichten kommen außerhalb ihrer Szene nicht mehr in den Prompt. Sicherungen brauchen ein Passwort, sobald es 18+-Daten gibt.
- Vor jedem Datenbank-Update legt die App eine Kopie an.

### 2026-12-09 – Beziehungssystem 2.0, Phase 5: neue Übersicht (ADR-043)
- Beziehung in Worten (Phase und Art). Zahlen nur mit „Werte anzeigen“.
- Eure gemeinsame Geschichte als Liste, mit „Stimmt nicht“ und „Löschen“. Vorschläge der Figur bestätigst oder verwirfst du dort.
- Kein Fortschrittsbalken mehr in der Chat-Kopfzeile.

### 2026-12-09 – Beziehungssystem 2.0, Phase 4: im Chat aktiv (ADR-042)
- Die Beziehung wächst jetzt nur noch durch erkannte Ereignisse in deinen Nachrichten: Persönliches, ehrliche Gespräche, Versprechen, respektvoller Widerspruch, Versöhnung. Nette Worte und 👍 allein ändern nichts, und Pausen kosten nichts.
- Streit wird in Schritten geklärt. Ein „Sorry“ reicht nicht, erst eine gemeinsame Lösung schließt den Konflikt.
- Die Figur bekommt einen kurzen Beziehungskontext: Phase, offene Konflikte, gemischte Gefühle, offene Versprechen und echte gemeinsame Erlebnisse. Wie sie Gefühle zeigt, bestimmt ihre Persönlichkeit.
- Romantik oder Paar schlägt die Figur nur vor. Du bestätigst oder lehnst ab, wie bisher.

### 2026-12-09 – Beziehungssystem 2.0, Phase 3: Speicher (ADR-041, Schema v8)
- Neue Tabellen für Beziehungswerte, Ereignisse (Timeline), Gefühle, Konflikte, Rituale, offene Themen und Vorlieben, getrennt nach Charakter und Story-Branch.
- Die alte Beziehung wird beim ersten Laden übernommen. Korrigierte oder gelöschte Erinnerungen werden aus allen Werten herausgerechnet.
- Noch nicht in der App aktiv (Phase 4). 6 neue Tests.

### 2026-12-09 – GGUF-Fix (ADR-039)
- Behoben: Große Gemma-4-Modelle (GGUF) zeigten `<|channel>thought` vor jeder Antwort.
- Nach dem Senden schließt sich die Tastatur.
- Schneller: Bei GGUF-Modellen bleibt der Anfang des Prompts von Nachricht zu Nachricht gleich, daher muss nur noch die neue Nachricht ausgewertet werden statt alles.

### 2026-12-09 – Beziehungssystem 2.0, Phase 2: Domain-Modell (ADR-037)
- Zehn Beziehungsdimensionen, sechs Phasen und eine eigene Beziehungsart (Freundschaft, Romantik, Paar). Die 12 Stufen werden darauf abgebildet.
- Werte wachsen nur durch geprüfte Ereignisse mit Beleg aus deiner Nachricht. Es gibt einen Tagesdeckel und keinen Verfall bei Pausen.
- Gefühle laufen parallel und klingen ab, Konflikte haben Versöhnungsschritte (ein „Sorry“ reicht nicht). Dazu kommt eine Prüfliste gegen Schuld, Druck und Abhängigkeit.
- Noch nicht in der App aktiv: Speicher (Phase 3) und Gesprächssteuerung (Phase 4) folgen. 24 neue Tests.

### 2026-12-09 – Charaktereditor 2.0, Phase B (ADR-038)
- Neues Modul `:character:profile`: 15 Kategorien auf 7 Seiten, 11 Vorlagen, Export/Import einzelner Figuren („vera-figur“), Profil-Compiler mit Widerspruchsprüfung und Kontextbudget. 26 Tests.
- Datenbank v7: Eigenschaften, eigene Wenn-Dann-Regeln und die letzten 10 Versionen je Figur; Duplizieren ohne Gedächtnis und Beziehung. 6 Tests.
- PromptBuilder: Figuren können Ton, Emojis, Rückfragen und Antwortlänge selbst festlegen; ohne Einstellung bleibt alles wie bisher.
- Phase C: Profil mit 7 Seiten (Übersicht, Wer sie ist, Wie sie spricht, Ihr Leben, Ihr und sie, Regeln und Grenzen), aufklappbare Bereiche mit Auswahlchips, Schiebereglern und Textfeldern, Vorlage wählen, Suche, Hinweise auf Widersprüche, „Auf Vorlage zurücksetzen“ je Bereich, eigene Wenn-Dann-Regeln, Rückfrage bei ungespeicherten Änderungen, Duplizieren, Exportieren, Figur importieren (⚙), frühere Version zurückholen.
- Die Einstellungen wirken im Chat (Charakterblock im Systemprompt, gleichbleibend von Zug zu Zug).

### 2026-12-09 – Datenbank-Fix, GGUF, Steckbrief (ADR-036)
- Behoben: Nach dem Schließen wurde eine neue Datenbank angelegt (Schlüssel wurde im Speicher genullt). Alte Datenbanken werden automatisch umgeschlüsselt, beiseitegelegte lassen sich in ⚙ zurückholen.
- Behoben: GGUF-Modelle mit neuer Chatvorlage (z. B. Gemma 4) – eigene Formate als Rückfall.
- Beziehung erweitert und vertieft: 12 statt 6 Stufen (u. a. Erster Kontakt, Gute Freunde, Es knistert, Frisch zusammen, Tiefe Verbundenheit), je Stufe eigener Ton und eigene Ideen für gemeinsame Erlebnisse; Startstufe frei wählbar.
- Neu: Steckbrief im Profil (Aussehen, Herkunft, Beruf, Hobbys, wie ihr euch kennt); Beziehungsfortschritt sichtbar (Balken, Werte, Stufenliste).

### 2026-12-09 – Natürlichere Stimme (ADR-035)
- Supertonic 3 als zweite Stimmart: Paket (.tar.bz2) direkt importieren, fünf Frauenstimmen, Deutsch ohne espeak.
- Keine nachträgliche Tonhöhen-Verschiebung mehr, sanftere Tempo-Unterschiede je Stimmung, keine Lücken zwischen Sätzen (Erzeugen und Abspielen parallel), Ein-/Ausblenden gegen Knacken. `:ai:voice` jetzt 12 Tests.

### 2026-12-08 – Gedächtnis Phase B (laufend)
- Spike verschlüsselte Datenbank (ADR-028): SQLCipher 4.21.0 mit FTS5, Schlüssel per Android Keystore, Datenbank-Test im Messen-Tab mit JSON-Bericht (inkl. BM-L und Neustart).
- Neues Modul `:core:memory` (Schema v1, Gedächtnis Stufe 1, Charaktere, Verläufe, regelbasierte Erkennung), 27 Tests gegen echtes SQLite. Bericht `docs/GEDAECHTNIS_PHASE_B.md`.
- Beziehungssystem (docs/BEZIEHUNGSSYSTEM.md, freigegeben 23:25): Stufen von Fremde bis Partnerschaft je Charakter, wachsen über Gesprächstage, Persönliches, 👍 und gemeinsame Erlebnisse; Stufenwechsel nur nach Bestätigung; Stufe begrenzt die angebotene Nähe; Startstufe im Profil. Modul `:relationship:state` (7 Tests), Schema v3.
- Menschlicher Ton (ADR-029): neuer Prompt, Floskel-Filter, 👍/👎 mit Grund, aus dem der Charakter seinen Stil lernt; Benchmark misst Maschinen-Floskeln.
- Nähe-Bedienung (ADR-030): Einstellungen, Nähe-Leiste im Chat, Stopp, Szenenbindung, AFTER_STOP auch nach Neustart. Schema v2.
- llama.cpp als zweite Laufzeit (ADR-034): GGUF-Modelle (z. B. 8–12B) laufen auf der CPU, Chatvorlage aus dem Modell, KV-Cache-Wiederverwendung, Auswahl automatisch nach Dateiformat.
- Vorschläge 2–6 (ADR-033): sie meldet sich morgens/abends von selbst, Gesprächstagebuch (Schema v4), eigene Stimmung über den Tag, mehrere Bilder je Figur nach Stimmung, mehr Schutz (Letzte Apps, Screenshots, Neu-Sperre). Stimmen und Spracherkennung nicht in der Sicherung.
- Stimme und Sprachnachrichten (ADR-032): Piper-Frauenstimme per Import, Vorlesen (🔊 oder automatisch) mit Stimmung über Tempo, Tonhöhe, Lautstärke und Pausen; Spracheingabe mit Whisper (🎤). Alles offline über sherpa-onnx 1.13.8, neues Modul `:ai:voice` (7 Tests).
- 18+ per Fingerabdruck bei jedem Start (ADR-031): danach darf der Charakter Nähe bis zur Beziehungsstufe selbst anstoßen; Stopp hält das für die Sitzung an, „Nähe wieder erlauben“ hebt es auf.
- App: verschlüsselte Datenbank statt JSON, mehrere Charaktere, Gedächtnis-Ansicht, neue Oberfläche (Avatar Mitte, Technik hinter ⚙), Sicherung mit Datenbankschlüssel.

### 2026-12-08 – Phase 2 (abgeschlossen)
- Modellfreigabe Patrick 2026-12-08: Gemma 4 E4B, GPU, MTP, Kontext 8192 als Voreinstellung; zuletzt geladenes Modell wird beim App-Start automatisch geladen.
- Schleifenschutz (ADR-027): Sampler-Strafen, App-seitige Schleifenerkennung mit Kürzung, Gesprächsfortsetzung, frische Engine pro Gespräch für Qwen3.5.
- Sicherung/Wiederherstellung (Datenschutz-Tab): Avatar, Chatverlauf, später DB und Einstellungen als `.vera`-Datei, optional AES-256-GCM mit Passwort; Modelle ausgenommen. Chatverlauf wird jetzt gespeichert (neues JVM-Modul `:core:storage`, 5 Tests).
- Gradle-Gerüst und Kernmodule mit Unit-Tests (`:core:model`, `:ai:engine-api`, `:ai:engine-fake`, `:ai:response-parser`, `:ai:prompt`)
- Auftrag Fassung 4 (§18 APK-Befunde) eingearbeitet: ADR-023, `RoleplaySegmenter`, PRODUCT_REQUIREMENTS §9, Tests APK-1..4
- Benchmark-Auftrag: `:bench` mit Testsatz (40 Prompts), Testfällen BM-A…H, Seeds, Median/Streuung, Notabbruch, JSON-Bericht (ADR-025)
- Auftrag Fassung 7 (§21) und Gedächtnis-Detailplan: Phase-A-Bericht `docs/GEDAECHTNIS_PHASE_A.md` (nur Analyse, keine Umsetzung)
- Auftrag Fassung 6 (§20) und Benchmark-Auftrag Fassung 2: Tests I/J0/J mit Zustimmungslogik, App-Prüfungen J/K/L, Antwort-Schwärzung
- Auftrag Fassung 5 (§19 Intimmodus als Text): `:relationship:consent` mit Zustandsmaschine und Tests, ADR-024, Opt-in-Fall BM-I

### 2026-12-08 – Phase 1, Aktualisierung 3 (Auftrag §16)
- Neu: `CHARACTER_REASONING.md`, Dialog-Testsuite `tests/dialogue/` (A–H)
- Datenbankschema: beliefs, belief_revisions, belief_evidence, concerns, open_threads, entities, mood_state; einheitliches `origin`
- ADR-018 bis ADR-022 (u. a. 16 GB Planungsbasis, Builds auf GitHub Actions)
- Konsolidierte Roadmap v3

### 2026-12-08 – Abgleich mit Patricks APK-Analyse
- Ergänzungen in `docs/PRODUCT_REQUIREMENTS.md` §7: Charakter duplizieren, lokale Charakterbibliothek (P3), Fortsetzen ab früherer Nachricht, MediaProvider-Vorabprüfung, Push-to-talk zuerst, Berechtigungs-Positivliste

### 2026-12-08 – Phase 1, Aktualisierung 2 (Auftrag §15)
- Konsolidierte Anforderungen mit Widerspruchsanalyse (`docs/PRODUCT_REQUIREMENTS.md`)
- Neu: `CONVERSATION_AND_CHARACTERS.md`; Media Studio in `AVATAR_SYSTEM.md`
- Datenbankschema v1 mit `character_id`, Branches und Gedächtnis 2.0
- ADR-013 bis ADR-017, konsolidierte Roadmap und Abnahmeliste

### 2026-12-08 – Entscheidungen Patrick
- Unity verworfen, Avatar vorerst als Bild (ADR-011); nur private Nutzung (ADR-012)

### 2026-12-08 – Phase 1 (Machbarkeit und Architektur)
- Phase-1-Bericht und Architektur-, Entscheidungs-, KI-, Audio-, Avatar-, Datenbank-, Datenschutz-, Benchmark- und Lizenzdokumente angelegt
- Planung des Beziehungsmoduls (Auftrag §14) inkl. Consent-Zustandsmaschine und Tests
- Antwortschema `vera_response` v1 als JSON-Schema
- Kein App-Code, keine Messungen
