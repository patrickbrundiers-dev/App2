# VERA Szenario- und Interaktionssystem 1.0 – Paket 6 und Abschlussbericht

Stand: 2026-12-10. Paket 6 schließt den Auftrag ab (Stabilisierung, Langzeit-Bench, Gerätetestliste, Abschlussbericht).

## 1. Was Paket 6 gebaut hat

| Bereich | Änderung |
|---|---|
| Kürzungsdiagnose | `PromptBuilder` liefert je Prompt die Zeichen pro Teil (Identität, Regeln, Treffen, Modus, Geschützt, Zug, Verlauf, Nachricht). Der Messen-Tab zeigt sie als Karte „Letzter Chat-Prompt“. Es werden nur Zahlen angezeigt, nie Texte. |
| Langzeit-Bench | Drei neue Skripte mit Treffen: SC10 (Café, 10 Züge), SCR (Neustart in Zug 7, Rückbezug aus dem gespeicherten Stand), SCM (Spaziergang, ab Zug 6 Wechsel zurück in den Handy-Chat). Die neue Prüfung „FictionKept“ schlägt an, wenn das Modell ein echtes Treffen behauptet oder den Fiktionsrahmen verliert. Im Messen-Tab gibt es dafür die Chips Treffen, Neustart und Wechsel. REPORT_VERSION ist jetzt 3. Livia und die Testfigur Mara sind unverändert. |
| Bench-Export | Das JSON enthält pro Zug `prompt_parts` und pro Skript Treffen und Ereignisse, so lässt sich Kontextgröße pro Teil vergleichen. |
| Einstieg ins Treffen | Nach „Gemeinsames Erlebnis starten“ schreibt die Figur selbst einen kurzen ersten Satz zur Szene. Das läuft im Hintergrund und blockiert die Oberfläche nicht. Klappt es nicht, startet das Treffen wie bisher leer. |
| Tests | `PromptPartsTest`, `MeetupBenchTest` (5). Lokal 494 JVM-Tests, 0 Fehler. |

Nicht gebaut, bewusst offen: Vorschau „Café“ in der Charakter-Zentrale und eine Zusammenfassung der Eigeninitiative dort. Beides ist reine Anzeige und hängt an keinem Sicherheitsweg.

## 2. Abschlussbericht Szenariosystem 1.0

### 2.1 Pakete

| Paket | Inhalt | PR / Build |
|---|---|---|
| 0+1 | Audit und Konzept | PR #27 |
| 2 + 2b | Tabelle `scenarios` (Schema v12), Zustandsmaschine, Ereignisse, Snapshots, Fiktion nie als echtes Erlebnis; Emojis und Gedanken ((…)) | PR #27, build-274 |
| 3 | Ausgewogene Eigeninitiative, Benachrichtigungs-Schutz | PR #30, build-286 |
| 4 | Treffen in der App: Vorlagen, Leiste, Pause/Fortsetzen/Beenden, Übersicht | PR #32, build-294 |
| 5 | Treffen und Nähe-Szenen sauber getrennt | PR #34, build-301 |
| 6 | Kürzungsdiagnose, Treffen-Bench, Einstieg, Gerätetestliste | dieser PR |

### 2.2 Akzeptanzkriterien (Auftrag §14)

| Kriterium | Stand |
|---|---|
| Handy-Chat, Treffen und Erwachsenenmodus klar unterschieden | erfüllt: Modus wird im Code abgeleitet (Envelope → 18+, aktives Szenario → Treffen, sonst Chat) |
| Moduswechsel explizit und abgesichert | erfüllt: jeder Statuswechsel über `ScenarioTransitions`; Wechsel beendet eine Nähe-Szene sofort |
| Eigeninitiative ausgewogen | erfüllt im Code (Budgets, Sperren, Nein-Pause); Wirkung im Gerät noch zu bestätigen |
| Passende Vorschläge ohne Drängen | erfüllt im Code, höchstens ein Treffen-Vorschlag am Tag |
| Treffen fortsetzbar nach Neustart | erfüllt: Stand in der DB, nach Neustart pausiert, Karte im Hauptchat |
| Fiktion nie als echt gespeichert | erfüllt: SHARED_FICTION/STORY_EVENT, Markierung [FIKTION] im Prompt, Bench-Prüfung FictionKept |
| Keine Familien-/Schulrollen in 18+, Mitsy nur Freundschaft, Yui ohne 18+ | unverändert im Code (RoleGate/AdultPolicy), Tests grün |
| Import, Profil, Szenario oder Modus erzeugen nie Zustimmung | erfüllt, Tests in MeetupAdultTest |
| Stopp/Pause/Nein sofort | erfüllt |
| Offline, keine externen Dienste | erfüllt: alles lokal, keine Netzwerkaufrufe hinzugekommen |

### 2.3 Bekannte Abweichungen

- Die Treffen-Übersicht liegt im Chatmenü statt auf der Profilseite.
- Bench SC25/SC50 aus dem Konzept wurden durch die gezielteren Skripte SC10, SCR und SCM ersetzt. Die vorhandenen Konsistenz-Skripte S10/S25/S50 laufen weiter.
- Speicherbedarf bei 10, 50 und 100 Szenarien ist nur als Gerätemessung möglich (Testliste Punkt G).
- Vorschau Café und Initiative-Zusammenfassung in der Charakter-Zentrale sind nicht gebaut.

### 2.4 Risiken

- Die Qualität von Treffen-Einstieg, Snapshot und Rückblick hängt vom lokalen Modell ab. Bei schwachen Antworten bleibt der Stand leer, es wird nichts erfunden gespeichert.
- Kontextgröße: Der Treffen-Block ist auf 480 Zeichen begrenzt, Ereignisse auf 3 × 240. Die Kürzungsdiagnose zeigt, ob der Verlauf dadurch zu stark gekürzt wird.

## 3. Gerätetestliste

Die Liste für das OPPO steht in `docs/reports/VERA_SCENARIO_SYSTEM_1_GERAETETEST.md`.
