# VERA Szenario- und Interaktionssystem 1.0: Bericht Paket 4 (Gemeinsame Erlebnisse in der App)

Freigabe: Patrick 2026-12-10 04:20 UTC (Karte „Ja, Paket 4 bauen“). Grundlage: Konzept §4, §5, §7, §9.

## Was gebaut ist
| Teil | Ort |
|---|---|
| Vorlagen (Café, Restaurant, Spaziergang, Stadtbummel, Ausflug, Film-/Spieleabend, ruhiger Abend, frei) mit Titel, Ausgangslage und 2–3 kleinen Umgebungsdetails, im Code, keine fremden Assets | `relationship/state/.../scenario/ScenarioPrompt.kt` |
| Treffenblock im Systemprompt (nur ROLEPLAY, ersetzt „Szene:“): „erfundenes gemeinsames Erlebnis, keine reale Begegnung“, Ausgangslage, Ort, Situation, Stimmung, Offen, Phase als Hinweis; ≤ 480 Zeichen (≈ 160 Token). Bei Alters-/Familientreffer nur Titel und Phase. | `ScenarioPrompt.systemLines`, `PromptInput.scenarioLines` |
| Ereignisse im Zugkontext, höchstens 3, `[FIKTION]`, Modellvorschläge `[UNBESTÄTIGT]`, ≤ 240 Zeichen | `ScenarioPrompt.eventLines` |
| Chatmenü: „Gemeinsames Erlebnis starten …“ (Startdialog mit Vorlage, Titel, Ausgangslage, Stimmung, Fiktionshinweis) und „Gemeinsame Erlebnisse“ (Übersicht). Im Treffen keine Gesprächsart und kein „Neues Gespräch“. | `ChatTopBar`, `MeetupUi.kt` |
| Treffen = eigenes Gespräch. Szenenleiste (Titel · Vorlage · Ort/Phase · „erfunden“, Pause, Beenden) ersetzt dort das Szenenfeld. Statuszeile „Erfundenes Treffen“. | `ChatViewModel.startMeetup/pauseMeetup/endMeetup`, `MeetupBar` |
| Wer ein laufendes Treffen verlässt (Figurwechsel), pausiert es. Nach App-Start ist alles pausiert (Paket 2). | `ChatViewModel.load` |
| Karte im Hauptchat für ein pausiertes Treffen: Fortsetzen, Beenden, Später | `PausedMeetupCard` |
| Stand alle 8 Treffen-Nachrichten und beim Pausieren/Beenden im Hintergrund (bricht beim Schreiben ab), Phasen der Vorlage; nur Nachrichten ohne Nähe-Stufe. Ereignisse als Vorschlag. Beim Beenden zusätzlich ein Rückblick in zwei Sätzen. | `queueMeetupSnapshot`, `ScenarioPrompt.snapshotInstruction` |
| Beenden ab 6 Nachrichten: Eintrag „Erfundenes Treffen: Titel“ als gemeinsame Geschichte (Fiktion, nie „wirklich gemeinsam“), mit `scene_id` = Szenario | `applyStatus` |
| Übersicht: Status, Stand, Rückblick, Ereignisse bestätigen („Stimmt“) oder löschen, Fortsetzen, Beenden, Wieder öffnen, Archivieren, Löschen (mit Rückfrage) | `MeetupListDialog` |
| Alle Statuswechsel laufen durch `ScenarioTransitions` (im Code abgelehnt, nie per Prompt). Start/Fortsetzen schließt einen Nähe-Rahmen per `stopScene()`. | `scenarioCheck` |
| Im Treffen startet keine Nähe-Szene, wenn Titel, Ausgangslage oder Stand auf Alter oder Familie hinweisen (`ScenarioGuards.blocksNearness`); alle bisherigen Prüfungen bleiben. | `startScene` |
| Kein Tagebuch, kein Fakten-Lernen, keine Eigeninitiative, keine Benachrichtigung und kein Chat-Einstieg im Treffen. | wie Rollenspiel, `takeProactive`, `load` |

## Abweichungen vom Konzept
- Die Übersicht „Gemeinsame Erlebnisse“ sitzt im Chatmenü statt als Abschnitt auf der Profilseite. Grund: Alle Aktionen brauchen das Gespräch (Fortsetzen öffnet es); die Profilseite liegt in einem anderen Bildschirm. Kann später zusätzlich ins Profil.
- „Einstieg generieren“ beim Start fehlt: Das Treffen beginnt mit deiner ersten Nachricht. Kommt bei Bedarf mit Paket 6.
- „Café-Szene ausprobieren“ in der Vorschau und die Initiative-Zusammenfassung in der Charakter-Zentrale sind nicht gebaut (Paket 6, Stabilisierung).
- Kürzungsdiagnose je Prompt-Teil (`droppedParts`) folgt mit Paket 6; der Treffenblock ist bis dahin fest gedeckelt.

## Tests
`./gradlew test` (JVM): **474 Tests, 0 Fehler**, neu `ScenarioPromptTest` (5), `ScenarioBlockPromptTest` (2), `ScenarioStoreTest.meetupConversationCanBeOpenedButIsNeverTheMainChat`. Alle Testtexte neutral. Die Android-Oberfläche prüft nur der CI-Build; ein Gerätetest steht aus.

## Gerätetest (Vorschlag)
1. Chatmenü → „Gemeinsames Erlebnis starten …“ → Café → Starten. Oben steht die Szenenleiste, in der Statuszeile „Erfundenes Treffen“.
2. 8–10 Nachrichten schreiben, dann „Pause“. Im Hauptchat erscheint die Karte; „Fortsetzen“ öffnet das Treffen mit dem Verlauf.
3. Nach einigen weiteren Nachrichten „Beenden“. Unter „Gemeinsame Erlebnisse“ stehen nach kurzer Zeit Stand, Rückblick und Ereignisvorschläge.
4. Im Hauptchat fragen, was ihr zusammen gemacht habt: Die Figur nennt das Treffen als erfundene Geschichte, nicht als echtes Treffen.
