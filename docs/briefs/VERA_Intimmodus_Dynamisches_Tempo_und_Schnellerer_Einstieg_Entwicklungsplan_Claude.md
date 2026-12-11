# VERA – Intimmodus: Dynamisches Tempo und schnellerer Einstieg
## Entwicklungs- und Prüfauftrag für Claude

**Version:** 1.0  
**Ziel:** Den Einstieg in einvernehmliche intime Szenarien flüssiger und weniger umständlich gestalten, ohne Zustimmung, Grenzen, Figurenregeln oder Nutzerkontrolle zu schwächen.

---

## 1. Zielbild

Der Erwachsenenmodus soll nicht unnötig lange in unverbindlichem Smalltalk, wiederholten Rückfragen oder endlosen Annäherungsdialogen hängen bleiben. Wenn der Nutzer ein geeignetes, eindeutig erwachsenes, nicht-familiäres fiktionales Szenario ausdrücklich in diese Richtung lenkt und die Figur dafür freigegeben ist, soll VERA den Übergang zügig, natürlich und situationsgerecht gestalten.

**Schneller bedeutet:**
- weniger künstliche Verzögerung und Wiederholung,
- weniger redundante Bestätigungsfragen,
- klarere Erkennung der vom Nutzer gewünschten Richtung,
- eine Figur, die innerhalb ihrer festgelegten Persönlichkeit selbst Initiative zeigen darf,
- ein kurzer, plausibler Übergang zwischen Flirt, Nähe und dem freigegebenen intimen Szenario,
- kein Zurücksetzen auf lange Kennenlern- oder Café-Dialoge, wenn bereits ein passender Szenariozustand besteht.

**Schneller bedeutet ausdrücklich nicht:**
- Zustimmung zu unterstellen,
- Grenzen zu umgehen,
- ein Nein, Zögern, Stoppen oder Zurückziehen zu übergehen,
- automatisch expliziter zu werden,
- Nutzerabsichten aus bloßen Andeutungen als sicher anzunehmen,
- Figurenregeln oder Sperren aufzuheben.

Der Auftrag betrifft Interaktionssteuerung, Szenariofluss, Zustimmungslogik und technische Umsetzung. Er verlangt keine expliziten sexuellen Textbeispiele.

## 2. Zuerst den Ist-Stand prüfen

Vor jeder Änderung muss Claude den aktuellen Stand von `main`, offene PRs und den tatsächlichen Erwachsenenmodus untersuchen.

Mindestens prüfen:
- `AdultStore`, `AdultSession` und deren Persistenz,
- `RoleStore.gate` sowie `ConsentMachine`, `AdultPolicy` und `RoleGate`,
- aktuelle Szenario- und Interaktionszustände,
- `ChatViewModel` und Übergänge zwischen Chat- und Szenariomodus,
- `PromptBuilder` und die Reihenfolge der Erwachsenenmodus-Anweisungen,
- Figurenprofile, Alters-/Rollenfreigaben und gesperrte Figuren,
- bestehende Stop-, Pause-, Beenden- und Widerrufsmechanismen,
- Nachrichtenmodell und eventuelle Gedanken-/Aktionstypen,
- Tests für Erwachsenenmodus, Figurenisolation, Import/Export und Neustart.

Ergebnis von Paket 0: kurze Ist-Analyse, Ablaufdiagramm des aktuellen Übergangs und Liste der konkreten Reibungspunkte. Noch keine Codeänderung.

## 3. Gewünschtes Interaktionsverhalten

### 3.1 Drei Tempo-Profile

Die Tempoeinstellung soll pro Figur oder pro Szenario verfügbar sein, sofern das bestehende Einstellungsmodell dies sinnvoll unterstützt.

| Profil | Verhalten |
|---|---|
| **Langsam / erzählerisch** | Mehr Gespräch, Spannung und schrittweise Annäherung. |
| **Ausgewogen** | Natürlicher Wechsel zwischen Gespräch, Flirt und Nähe. |
| **Direkt / zügig** | Weniger Vorlauf; bei klarer Nutzerintention zügiger Übergang in das bereits freigegebene intime Szenario. |

Standard: **Ausgewogen**. Der Nutzer kann jederzeit auf **Direkt / zügig** stellen. Diese Einstellung ist nur eine Tempo-Präferenz und niemals eine Zustimmung zu einer konkreten Handlung.

### 3.2 Intention statt endloser Rückfragen erkennen

Die Anwendung soll unterscheiden zwischen:
- neutralem Gespräch,
- romantischem oder flirtendem Gespräch,
- eindeutigem Wunsch, in den Erwachsenenmodus zu wechseln,
- konkreter Zustimmung zu einer zuvor klar beschriebenen, zulässigen nächsten Szenariostufe,
- unklarer oder widersprüchlicher Absicht,
- Ablehnung, Zögern, Pause oder Stop.

Bei eindeutiger und zulässiger Nutzerintention soll VERA nicht mehrfach dieselbe Frage stellen. Bei unklarer Absicht ist eine kurze, natürliche Klärung ausreichend. Eine allgemeine Tempo-Einstellung darf fehlende Zustimmung nicht ersetzen.

### 3.3 Kurze Übergänge statt Dialogschleifen

Prüfen und vermeiden:
- wiederholte „Bist du sicher?“-Fragen ohne neuen Anlass,
- wiederholte Aktivierungsfragen innerhalb derselben freigegebenen Sitzung,
- unnötige Rückkehr in den normalen Chatmodus,
- wiederholte Einleitungen, die den Szenariofluss unterbrechen,
- überlange Erklärungen der Regeln mitten im Rollenspiel.

Die Zustimmung muss trotzdem an den richtigen Stellen eingeholt werden. Wenn sich die Art oder Intensität des Szenarios wesentlich ändert, muss die Anwendung eine passende neue Zustimmung ermöglichen.

### 3.4 Figureninitiative

Die Figur darf bei freigegebenem Erwachsenenmodus Initiative zeigen:
- selbst einen passenden nächsten Schritt im fiktionalen Szenario vorschlagen,
- eine klare Einladung oder Frage formulieren,
- ihre eigene Stimmung und Wünsche innerhalb des Rollenprofils ausdrücken,
- bei passender Vorgeschichte auf einen bereits offenen Szenariofaden zurückkommen.

Die Figur darf nicht:
- Zustimmung des Nutzers fingieren,
- eine Ablehnung als heimliches Einverständnis interpretieren,
- Druck, Schuldgefühle oder Abhängigkeit erzeugen,
- nach einem Stop eigenständig wieder beginnen,
- die vom Nutzer gesetzten Grenzen als Herausforderung behandeln.

## 4. Zustimmungs- und Sicherheitsmodell

### 4.1 Zustimmungsstatus explizit modellieren

Claude soll prüfen, ob der bestehende Consent-State ausreichend ist. Falls nicht, zunächst ein Konzept vorlegen, beispielsweise mit Zuständen:
- `NOT_ACTIVE`
- `ADULT_MODE_ENABLED`
- `SCENARIO_PROPOSED`
- `SCENARIO_ACCEPTED`
- `IN_PROGRESS`
- `PAUSED`
- `STOPPED`
- `ENDED`

Die konkrete Umsetzung muss an die vorhandene `ConsentMachine` angepasst werden. Kein zweites paralleles Consent-System ohne technische Begründung.

### 4.2 Unverhandelbare Regeln

- Erwachsenenmodus bleibt standardmäßig deaktiviert und muss bewusst aktiviert werden.
- Nur eindeutig erwachsene, geeignete, nicht-familiäre fiktionale Figuren dürfen teilnehmen.
- Familien- und Stieffamilienrollen sind ausgeschlossen.
- Mitsy bleibt strikt Freundschaft; keine romantische oder intime Freigabe.
- Yui behält ihre vorhandenen Sperren und erhält keine Erwachsenenfreigabe.
- Importierte Profile dürfen Alters-, Rollen-, Consent- oder Erwachsenenfreigaben nicht erhöhen oder Sperren entfernen.
- Ein Nein, Stop oder Widerruf wirkt sofort.
- Pause und Stop dürfen nicht durch Prompt-Text, Szenariofortsetzung oder gespeicherte Initiative überstimmt werden.
- Nach Stop darf die Figur nicht versuchen, den Nutzer zum Fortsetzen zu bewegen.
- Keine Cloud-/API-Ausweichroute. Alles bleibt lokal und offline.

### 4.3 Zögern und Mehrdeutigkeit

Zögern ist keine Zustimmung. Bei unklaren Signalen soll VERA kurz nachfragen oder auf neutralere Interaktion zurückschalten. Keine aggressive Interpretation von Emojis, Ironie, Schweigen oder früherer Zustimmung.

## 5. Szenariofluss und Kontinuität

Der bestehende Szenariozustand soll unnötige Wiederholungen verhindern.

Zu prüfen:
- Welcher Modus ist aktiv?
- Welche Stufe des Szenarios wurde bereits erreicht?
- Welche Grenzen und Präferenzen gelten aktuell?
- Wurde eine Zustimmung für genau diesen Kontext erteilt?
- Wurde pausiert oder gestoppt?
- Gibt es einen offenen Gesprächs- oder Szenariofaden?

Bei Fortsetzung nach App-Neustart muss der Nutzer erkennen können, in welchem fiktionalen Szenariozustand er sich befindet. Eine frühere Zustimmung darf nicht pauschal als zeitlich unbegrenzte Zustimmung für neue oder wesentlich veränderte Szenarien gelten.

Fiktionale Szenarioereignisse müssen klar von realen Ereignissen und bestätigten Nutzerfakten getrennt bleiben.

## 6. Prompt- und Modellstrategie

Claude soll untersuchen, wie das lokale Modell die folgenden Informationen erhält:
- aktuelle Tempo-Präferenz,
- aktuelle Szenarioart und Szenariostufe,
- Figurenpersönlichkeit und Initiative,
- bestätigte Grenzen und aktuelle Zustimmung,
- letzte relevante Szenarioereignisse,
- Stop-/Pause-Status.

Die Prompt-Anweisungen sollen kurz, priorisiert und konfliktfrei sein. Sicherheits- und Zustimmungsregeln haben Vorrang vor Tempo- und Stilpräferenzen.

Keine bloße Vergrößerung des Prompts ohne Messung. Kontextbudget und Antwortreserve müssen erhalten bleiben. Das lokale Modell muss auf dem Zielgerät getestet werden; keine Cloud-Fallbacks.

## 7. UI und Nutzersteuerung

Konzept für eine einfache Steuerung:
- Tempo: Langsam / Ausgewogen / Direkt
- Erwachsenenmodus: klarer Aktivierungsstatus
- Szenario: aktueller Status und Fortsetzen/Pausieren/Beenden
- Grenzen: jederzeit erreichbar und änderbar
- Stop: jederzeit unmittelbar erreichbar

Keine überladene Einstellungsseite. Bereits vorhandene Funktionen wiederverwenden. Der Nutzer muss nicht jedes Mal den gesamten Modus neu konfigurieren.

## 8. Testplan

Nur nicht-explizite, neutrale Testdaten verwenden. Keine intimen Dialoge in Tests, Logs oder Berichten.

Pflichttests:
1. Tempo „Direkt“ reduziert unnötige Wiederholungsfragen bei klarer, zulässiger Intention.
2. Tempo „Direkt“ erzeugt niemals automatisch Zustimmung.
3. Unklare Signale führen zu einer kurzen Klärung oder neutralem Verhalten.
4. Eine eindeutige Ablehnung stoppt die entsprechende Fortsetzung.
5. Stop wirkt sofort und bleibt nach App-Neustart wirksam, soweit der Sitzungszustand dies verlangt.
6. Pause und Fortsetzen funktionieren ohne ungewollte Eskalation.
7. Eine wesentliche Szenarioänderung erfordert eine neue passende Zustimmung.
8. Eine Tempo-Präferenz einer Figur beeinflusst keine andere Figur.
9. Mitsy bleibt Freundschaft; Yui bleibt gesperrt.
10. Import kann keine Freigaben erhöhen oder Sperren entfernen.
11. Familien-/Stieffamilienrollen werden abgewiesen.
12. Keine Cloud-/Netzwerkverbindung wird verwendet.
13. Prompt bleibt innerhalb des vorhandenen Kontextbudgets.
14. Modell hält den gewählten Stil in 10-, 25- und 50-Nachrichten-Tests konsistent.
15. Keine Wiederaufnahme nach Stop durch `InitiativePlanner`, offene Threads oder automatische Szenariokontinuität.

## 9. Umsetzung in Paketen

### Paket 0 – Audit (verpflichtend)
- Aktuellen Code und PRs prüfen.
- Bestehenden Consent- und Adult-Flow dokumentieren.
- Reibungspunkte und Wiederholungsfragen mit konkreten Codepfaden belegen.
- Keine Codeänderungen.

### Paket 1 – Konzept und Testspezifikation
- Tempo-Profile definieren.
- Zustandsübergänge und Zustimmungspunkte festlegen.
- Prompt- und UI-Konzept vorlegen.
- Tests und Risiken definieren.
- Freigabe abwarten.

### Paket 2 – Kleine technische Umsetzung
- Vorhandene Zustandsmaschine erweitern, falls erforderlich.
- Tempo-Präferenz sauber integrieren.
- Redundante Rückfragen und doppelte Aktivierung beseitigen.
- Bestehende Sperren unverändert erhalten.

### Paket 3 – Kontinuität und Figureninitiative
- Szenariozustand zuverlässig fortsetzen.
- Initiative nur innerhalb bestätigter Grenzen erlauben.
- Stop/Pause gegen automatische Fortsetzung absichern.

### Paket 4 – Geräte- und Modelltests
- Auf dem OPPO-Zielgerät offline testen.
- Antwortqualität, Latenz, Kontextverbrauch und Zustimmungsverhalten prüfen.
- Ergebnisse mit neutralen Testfällen dokumentieren.

Nach jedem Paket Bericht und Freigabe einholen. Keine ungefragte Komplettumstellung.

## 10. Abnahmekriterien

Die Umsetzung ist erst abgenommen, wenn:
- der direkte Einstieg bei klarer Nutzerintention spürbar flüssiger ist,
- keine unnötigen Wiederholungsschleifen auftreten,
- das Modell nicht eigenmächtig Zustimmung annimmt,
- Stop, Pause und Grenzen zuverlässig funktionieren,
- Figurenfreigaben und Sperren unverändert eingehalten werden,
- Szenarien nachvollziehbar fortgesetzt werden,
- die App vollständig offline bleibt,
- alle JVM- und CI-Tests grün sind,
- die Tests auf dem realen Zielgerät bestanden sind.

## 11. Erwartetes erstes Ergebnis von Claude

Zunächst ausschließlich einen Auditbericht liefern:
1. aktueller Ablauf vom normalen Chat bis zum Erwachsenenmodus,
2. vorhandene Zustands- und Consent-Logik,
3. Stellen, an denen unnötige Verzögerungen oder Wiederholungsfragen entstehen,
4. vorhandene Tempo-/Initiative-Einstellungen,
5. kleinste sinnvolle technische Änderung,
6. Testplan und Risiken,
7. klare Aussage, was bereits funktioniert und was tatsächlich fehlt.

**Erst nach Prüfung und Freigabe mit der Implementierung beginnen.**
