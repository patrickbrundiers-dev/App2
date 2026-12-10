# VERA Szenario- und Interaktionssystem 1.0: Bericht Paket 5 (Treffen und Erwachsenenmodus)

Freigabe: Patrick 2026-12-10 04:44 UTC (Karte „Ja, Paket 5 bauen“). Grundlage: Konzept §3.3, §11 („`stopScene()` an allen Wechseln, Tests MEETUP↔ADULT, keine neue Logik“).

## Prüfung aller Wechsel im Code
| Wechsel | Verhalten | Stelle |
|---|---|---|
| Treffen starten aus laufender Nähe-Szene | Übergang verlangt `stopAdultSceneFirst`; `stopScene()` vor dem Öffnen, dann `load` (schließt jeden Rahmen, `startSession`) | `ChatViewModel.startMeetup` |
| Treffen pausieren oder beenden mit laufender Nähe-Szene | `stopScene()` sofort, ohne Merken-Frage und ohne Nachklang (Absprache Erwachsenen-Thread) | `leaveMeetup` |
| Treffen fortsetzen | Startet immer ohne Nähe: kein Rahmen, Stufe NORMAL. Eine frühere Szene des Treffens kann nur per Tipp mit neuer Prüfung weiterlaufen | `resumeMeetup`, `startScene` |
| „Stopp“ im Treffen | wirkt sofort (ConsentMachine), das Treffen selbst läuft weiter | unverändert |
| Figurwechsel oder App-Neustart | laufendes Treffen → pausiert, Rahmen geschlossen, Stufe NORMAL | `load`, `pauseAllActive` |
| Nähe im Treffen mit Alters-/Familienhinweis in Titel, Ausgangslage oder Stand | Nähe-Szene startet nicht; Treffenblock zeigt dann keine Details | `startScene`, `ScenarioPrompt.systemLines` |
| Stand und Rückblick | lesen nur Nachrichten ohne Nähe-Stufe **und** ohne Szenenzuordnung (neu `ScenarioStore.snapshotMessages`), also nie Inhalte einer 18+-Szene im Treffen | `queueMeetupSnapshot`, `applyStatus` |
| Treffen löschen | löscht auch Nähe-Szenen dieses Gesprächs (Paket 2) | `ScenarioStore.delete` |

Einzige Codeänderung: `snapshotMessages` filtert zusätzlich nach `adult_scene_id` (vorher nur nach Stufe; eine Nachricht der Stufe NORMAL innerhalb einer Szene wäre sonst in den Stand gelangt). Nicht angefasst: `AdultSession.roleGate`, `AdultPolicy.Input.roleGate/familyGuardHit`, `ConsentPhrases`, `ConsentMachine`.

## Tests
`./gradlew test` (JVM): **481 Tests, 0 Fehler**, neu `MeetupAdultTest` (6: Pause stoppt Szene und Fortsetzen startet ohne Nähe; Start/Ende in laufender Szene stoppen zuerst; „Stopp“ im Treffen; Neustart; kein Übergang trägt Zustimmung, über alle Status × Aktionen; Familien-/Altershinweis sperrt und blendet Details aus) und `ScenarioStoreTest.snapshotInputNeverContainsNearnessMessages`. Keine intimen Texte in Tests.

## Gerätetest (Vorschlag)
1. Treffen starten, im Treffen „Mehr Nähe ♥“, dann „Pause“: Hauptchat ohne Nähe-Stufe.
2. Treffen fortsetzen: Leiste zeigt das Treffen, Nähe ist aus, bis du sie wieder startest.
3. Treffen mit Ausgangslage „bei Mama in der Küche“: „Mehr Nähe ♥“ wird abgelehnt.
