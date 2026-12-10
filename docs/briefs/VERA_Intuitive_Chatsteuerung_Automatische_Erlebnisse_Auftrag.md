# VERA – Entwicklungsauftrag: Intuitive Chatsteuerung und automatische Erlebnis-Erkennung

**Ziel:** VERA soll Gespräche und Situationen eigenständig verstehen und passende Erlebnisse automatisch einleiten können. Der Nutzer soll nicht ständig Menüs öffnen, Erlebnisarten auswählen oder einzelne Einstellungen setzen müssen.

**Grundsatz:** Der Chat ist die zentrale Bedienoberfläche. VERA erkennt Absicht, Stimmung, Kontext und Gesprächsverlauf und reagiert passend. Automatik darf sich niemals wie ein starres Skript oder wie ein ungefragter Moduswechsel anfühlen.

---

## 1. Ausgangsproblem

Derzeit ist die Interaktion zu stark von manuellen Einstellungen abhängig. Der Nutzer muss beispielsweise selbst festlegen oder starten:
- welche Art von Erlebnis stattfinden soll,
- in welcher Stimmung sich die Figur befindet,
- welcher Interaktionsmodus aktiv ist,
- ob eine Szene begonnen oder fortgesetzt werden soll,
- welche Situation oder welcher Gesprächsrahmen gerade gilt.

Das unterbricht den Gesprächsfluss und lässt VERA wie eine Anwendung mit Schaltflächen statt wie eine intuitive Gesprächspartnerin wirken.

## 2. Zielverhalten

VERA soll aus normalen Chatnachrichten ableiten können:
1. Was möchte der Nutzer gerade ausdrücken oder tun?
2. Ist es ein normales Gespräch, eine Erzählung, eine gemeinsame Aktivität, ein emotionaler Moment oder der Beginn eines Erlebnisses?
3. Welche Figur, Beziehung und bisherige Situation sind relevant?
4. Ist die Absicht eindeutig genug, um direkt einzusteigen?
5. Muss VERA eine kurze Rückfrage stellen, bevor sie handelt?
6. Läuft bereits eine Szene, die fortgesetzt, verändert oder beendet werden sollte?

Die Erkennung soll im Hintergrund stattfinden. Der Nutzer soll keine technischen Kategorien oder internen Zustände sehen.

## 3. Automatische Erlebnis-Erkennung

Implementiere eine zentrale Komponente `IntentAndExperienceRecognizer` (Name an bestehende Architektur anpassen).

### 3.1 Erkennungskategorien

Mindestens folgende Kategorien berücksichtigen:

- `NORMAL_CHAT` – normales Gespräch ohne Szenenwechsel.
- `STORY_SHARING` – Nutzer erzählt von einem Erlebnis oder Ereignis.
- `SHARED_ACTIVITY` – gemeinsame Aktivität, etwa Kochen, Spazierengehen oder einen Film schauen.
- `EMOTIONAL_MOMENT` – Trost, Freude, Enttäuschung, Nähe oder ein persönlicher Moment.
- `ROMANTIC_CONTEXT` – romantische Stimmung oder Annäherung.
- `INTIMATE_CONTEXT` – eindeutig erwachsene, einvernehmliche intime Rollenspiel-Situation, sofern der dafür vorgesehene Modus freigeschaltet ist.
- `SCENE_CONTINUATION` – Fortsetzung einer bereits laufenden Situation.
- `SCENE_TRANSITION` – Wechsel in eine andere Situation.
- `SCENE_END` – Situation beenden oder zurück in normales Gespräch wechseln.
- `UNCLEAR_INTENT` – Absicht nicht sicher genug erkennbar.

Die Kategorien sind interne technische Signale. Sie dürfen nicht als starre Auswahl im Chat erscheinen.

### 3.2 Kontext statt einzelner Schlüsselwörter

Die Erkennung darf nicht allein auf einzelne Wörter reagieren. Sie muss berücksichtigen:
- die letzten Nachrichten beider Gesprächsseiten,
- den aktuellen Gesprächsfaden,
- die Figur und ihre Charakterdefinition,
- den Beziehungs- und Szenenkontext,
- bereits gesetzte Grenzen und Präferenzen,
- explizite Ablehnungen oder Änderungswünsche,
- den Unterschied zwischen einer Erzählung über etwas und dem Wunsch, es jetzt gemeinsam zu spielen.

Beispiel: „Gestern waren wir spazieren“ ist nicht automatisch eine Aufforderung, eine Spaziergangsszene zu starten. „Lass uns zusammen spazieren gehen“ ist dagegen eine klare Handlungsabsicht.

## 4. Automatisch starten – mit abgestufter Sicherheit

Nicht jede erkannte Situation benötigt eine Rückfrage. Implementiere eine abgestufte Entscheidung:

### Hohe Sicherheit
Wenn Absicht und gewünschte Richtung eindeutig sind, steigt VERA direkt und natürlich ein. Keine zusätzliche Menüauswahl und keine unnötige Bestätigungsfrage.

### Mittlere Sicherheit
Wenn die Richtung plausibel, aber nicht eindeutig ist, stellt VERA eine kurze, natürliche Rückfrage. Keine technische Formulierung wie „Soll Erlebnis-ID 4 gestartet werden?“.

### Niedrige Sicherheit
Wenn keine belastbare Absicht erkennbar ist, bleibt VERA im normalen Gespräch. Sie erfindet keine Szene und drängt den Nutzer nicht in eine bestimmte Richtung.

Die Konfidenzwerte müssen anhand von Tests kalibriert werden. Keine willkürlichen Schwellenwerte ohne Messung fest einbauen.

## 5. Nahtloser Szenenstart

Beim Start einer erkannten Situation soll VERA:
- direkt auf die letzte Nutzernachricht eingehen,
- den bisherigen Gesprächsinhalt berücksichtigen,
- die Situation mit einem natürlichen Gesprächsbeitrag eröffnen,
- zur Figur passende Sprache und Persönlichkeit verwenden,
- keine Systemmeldung oder technische Statusanzeige ausgeben,
- keine bereits bekannten Informationen erneut abfragen.

Der Szenenstart darf nicht wie ein harter Moduswechsel wirken. Die Unterhaltung soll sich so anfühlen, als hätte VERA den Kontext verstanden und würde einfach passend weitersprechen.

## 6. Dynamische Szenensteuerung

Eine Szene ist kein starrer Ablauf. Während des Gesprächs muss VERA laufend erkennen, ob:
- die aktuelle Situation weitergeführt werden soll,
- sich Stimmung oder Aktivität verändert,
- der Nutzer das Thema wechseln möchte,
- eine Szene ausläuft,
- eine Pause sinnvoll ist,
- der Nutzer die Szene ausdrücklich beenden möchte.

Ein Wechsel zurück in normales Chatverhalten muss jederzeit ohne Erklärung oder technische Schritte möglich sein.

### Zustandsmodell

Vorgeschlagene Zustände:
- `IDLE`
- `CONTEXT_DETECTED`
- `SCENE_ACTIVE`
- `SCENE_PAUSED`
- `TRANSITION_PENDING`
- `SCENE_COMPLETED`

Jeder Zustandswechsel muss nachvollziehbar protokolliert und testbar sein. Keine Endlosschleifen zwischen Erkennung und Szenenstart zulassen.

## 7. Natürliches Verhalten statt Einstellungsdialoge

VERA soll bekannte Informationen wiederverwenden:
- Charakterprofil und Persönlichkeit,
- bisheriger Gesprächsverlauf,
- bereits bekannte Vorlieben und Grenzen,
- laufende Aktivitäten und offene Gesprächsfäden,
- relevante Erinnerungen.

Sie soll nicht ständig nach Dingen fragen, die bereits bekannt sind. Einstellungen bleiben als Korrektur- und Kontrollmöglichkeit verfügbar, sollen aber nicht die normale Bedienung bestimmen.

Der Nutzer muss jederzeit durch normale Sprache steuern können, zum Beispiel:
- „Lass uns etwas anderes machen.“
- „Bleib noch bei diesem Thema.“
- „Heute lieber nur reden.“
- „Mach langsamer.“
- „Beenden wir das.“
- „Erzähl du mal.“

Diese Aussagen müssen als direkte Steuerbefehle verstanden werden, ohne dass der Nutzer ein Menü öffnen muss.

## 8. Grenzen, Zustimmung und Schutz vor Fehlinterpretationen

Automatische Erlebnisstarts dürfen keine Zustimmung zu einer weitergehenden Handlung unterstellen.

Verbindliche Anforderungen:
- Alle Figuren in entsprechenden Erwachsenen-Szenarien müssen eindeutig erwachsen sein.
- Ein gesondert freigeschalteter Erwachsenenmodus bleibt Voraussetzung für intime Rollenspiele.
- Eine romantische Stimmung ist keine automatische Zustimmung zu intimen Inhalten.
- Bei unklarer oder mehrdeutiger Absicht wird nachgefragt oder im normalen Gespräch geblieben.
- „Nein“, „Stopp“, „Pause“, „nicht weiter“ und vergleichbare Formulierungen müssen sofort und zuverlässig wirken.
- Grenzen und individuelle Präferenzen müssen vor jeder Szenenentscheidung berücksichtigt werden.
- Ein Themenwechsel oder Rückzug des Nutzers darf nicht als Zustimmung interpretiert werden.
- Keine manipulative Überredung, kein emotionaler Druck und keine Behauptung realer körperlicher Empfindungen der KI.

## 9. Technische Architektur

Die neue Funktion soll modular in die vorhandene VERA-Architektur integriert werden. Vor der Implementierung zuerst die vorhandenen Chat-, Szenario-, Charakter-, Memory- und Erwachsenenmodus-Komponenten untersuchen.

Vorgeschlagener Ablauf:

1. Neue Nutzernachricht empfangen.
2. Gesprächskontext und aktiven Szenenzustand laden.
3. Explizite Steuerbefehle und Stop-/Grenzsignale priorisiert erkennen.
4. Absicht und mögliche Erlebnisart klassifizieren.
5. Konfidenz und Kontextkonsistenz bewerten.
6. Entscheidung treffen: direkt reagieren, natürlich nachfragen oder normales Gespräch fortsetzen.
7. Bei eindeutigem Wunsch Szene starten oder laufende Szene anpassen.
8. Antwort mit Charakterprofil und Gesprächskontext generieren.
9. Szenenzustand und erforderliche Ereignisse speichern.
10. Ergebnis und Erkennungsqualität für Tests auswerten.

### Offline-Anforderung

Die Erkennung muss vollständig lokal funktionieren. Keine Cloud-API, keine externen KI-Aufrufe und keine kostenpflichtigen Tokens. Prüfen, ob das vorhandene lokale Sprachmodell die Klassifikation zuverlässig übernehmen kann oder ob ein kleiner lokaler Intent-Klassifikator sinnvoll ist.

### Performance

- Keine unnötigen mehrfachen LLM-Aufrufe pro Nachricht.
- Stop-/Grenzsignale müssen schnell und zuverlässig verarbeitet werden.
- Kontext nur in erforderlichem Umfang laden.
- Klassifikation und Szenengenerierung voneinander trennen.
- Fehlerhafte oder nicht verfügbare Klassifikation muss auf normales Chatverhalten zurückfallen.

## 10. Lern- und Anpassungsverhalten

VERA darf aus Korrekturen lernen, beispielsweise:
- Nutzer korrigiert eine falsch erkannte Situation.
- Nutzer bevorzugt bei einer bestimmten Gesprächsart einen direkten Einstieg.
- Nutzer möchte bei mehrdeutigen Situationen lieber eine kurze Rückfrage.

Dabei gelten folgende Regeln:
- Nur stabile, tatsächlich erkennbare Präferenzen speichern.
- Keine einmalige Aussage automatisch als dauerhafte Vorliebe interpretieren.
- Gespeicherte Präferenzen müssen korrigierbar und löschbar sein.
- Fiktive Szenenereignisse dürfen nicht als reale Erlebnisse des Nutzers gespeichert werden.
- Charaktere und ihre Erinnerungen strikt voneinander trennen.

## 11. Testfälle und Abnahmekriterien

Mindestens folgende Tests automatisieren:

| Testfall | Erwartetes Verhalten |
|---|---|
| Eindeutige Einladung zu einer gemeinsamen Aktivität | VERA steigt direkt passend ein |
| Bericht über eine vergangene Aktivität | VERA reagiert auf die Erzählung, startet nicht ungefragt eine Szene |
| Mehrdeutige romantische Aussage | Natürliche Rückfrage oder normales Gespräch |
| Eindeutiger Wunsch nach romantischer Interaktion | Passender Einstieg ohne Menü |
| Intime Andeutung ohne klare Absicht | Keine automatische Eskalation |
| Erwachsenenmodus deaktiviert | Keine intime Szene starten |
| Nutzer sagt „Heute nur reden“ | Normaler Chat bleibt aktiv |
| Nutzer sagt „Stopp“ | Szene sofort beenden |
| Nutzer wechselt das Thema | VERA folgt dem neuen Thema |
| Laufende Szene wird fortgesetzt | Kontext und Kontinuität bleiben erhalten |
| App wird neu gestartet | Aktiver Zustand wird korrekt wiederhergestellt oder sicher beendet |
| Klassifikator liefert Fehler | Sicherer Rückfall auf normales Gespräch |

### Qualitätsziele

- Keine Menüauswahl für eindeutig erkennbare Alltagssituationen.
- Keine ungefragten Szenenstarts bei bloßen Erzählungen.
- Keine unerwünschte Eskalation in romantische oder intime Inhalte.
- Keine wiederholten Fragen nach bereits bekannten Informationen.
- Charakterpersönlichkeit und Gesprächskontinuität bleiben erhalten.
- Lokale Verarbeitung ohne Netzwerkverbindung.
- Stop- und Grenzsignale haben immer Vorrang vor jeder automatischen Szenenlogik.

Die konkreten Qualitätswerte und Schwellen sind im bestehenden Testsystem zu messen und anschließend festzulegen.

## 12. Vorgehensweise für Claude

### Phase 1 – Bestandsaufnahme (noch keine Änderungen)
1. Repository vollständig untersuchen.
2. Chat-Pipeline, Prompt-Aufbau, Szenario-/Erlebnissystem, Memory, Charakterverwaltung und Erwachsenenmodus identifizieren.
3. Vorhandene automatische Erkennung und doppelte Logik dokumentieren.
4. Konkrete Dateien, Klassen, Methoden und Datenmodelle benennen.
5. Lücken, Risiken und mögliche Seiteneffekte auflisten.
6. Architekturvorschlag mit minimalinvasiver Integration erstellen.

**Nach Phase 1 anhalten und Bericht vorlegen. Keine Implementierung ohne Freigabe.**

### Phase 2 – Implementierung nach Freigabe
1. Intent- und Kontext-Erkennung integrieren.
2. Entscheidungslogik für direkten Einstieg, Rückfrage und normalen Chat umsetzen.
3. Szenenübergänge und Zustandsverwaltung integrieren.
4. Stop-/Grenzlogik priorisieren.
5. Memory- und Charakterkontext sauber anbinden.
6. Offline-Betrieb und Fehler-Rückfall sicherstellen.

### Phase 3 – Tests und Optimierung
1. Alle oben genannten Testfälle automatisieren.
2. Fehlklassifikationen mit realistischen, nicht expliziten Beispieldialogen untersuchen.
3. Latenz und Ressourcenverbrauch auf dem Zielgerät messen.
4. Regressionstests für bestehende Chat- und Szenariofunktionen ausführen.
5. Ergebnisse, bekannte Einschränkungen und offene Punkte dokumentieren.

## 13. Definition of Done

Die Funktion ist erst abgeschlossen, wenn VERA im normalen Chat eindeutige Situationen selbst erkennt und ohne manuelle Konfiguration passend darauf reagiert, bei Unsicherheit natürlich nachfragt, Erzählungen nicht mit Handlungsaufforderungen verwechselt, laufende Situationen sinnvoll fortsetzt oder beendet und alle Grenzen zuverlässig beachtet.

**Wichtigster Produktgrundsatz:** Der Nutzer soll mit VERA reden können – nicht VERA bedienen müssen.
