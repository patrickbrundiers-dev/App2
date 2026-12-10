# VERA – Intuitive Chatsteuerung und automatische Erlebnisse: Phase 1 (Bestandsaufnahme)

Stand: `main` c9afd95 vom 2026-12-10. Grundlage: `docs/briefs/VERA_Intuitive_Chatsteuerung_Automatische_Erlebnisse_Auftrag.md`.
Nur Doku, am Code ist nichts geändert. Keine intimen Texte in diesem Bericht.

## 1. Kurzfassung

VERA hat schon viele kleine Erkenner, aber jeder sieht nur seinen Ausschnitt, und sie hängen an verschiedenen Stellen von `ChatViewModel.send`. Es gibt keine Stelle, die pro Nachricht einmal entscheidet: „Das ist eine Erzählung, ein Wunsch, ein Steuersatz oder ein Stopp.“ Die drei größten Lücken für den Auftrag:

1. **Erlebnisse starten nur über das Menü.** Weder ein eigener Wunsch („Lass uns ins Café gehen“) noch ein Ja auf einen Vorschlag der Figur startet etwas. Die Figur schlägt Treffen zwar selbst vor (Eigeninitiative), aber ein Ja darauf bleibt folgenlos.
2. **Steuersätze wirken fast nur in Nähe-Szenen.** „Stopp“, „Pause“, „anderes Thema“, „langsamer“ prüft `ConsentMachine.onUserText` nur bei gesteigertem Modus oder laufender Nähe-Szene. In einem Treffen beendet „Beenden wir das“ nichts, dafür braucht es heute den Knopf. „Heute lieber nur reden“ und „Erzähl du mal“ kennt der Code gar nicht.
3. **Erzählung und Wunsch werden nirgends getrennt.** `EventDetector` notiert Vorhaben („Morgen gehen wir ins Café“) als echte Pläne. Würde daraus künftig ein Treffen, stünde Fiktion als echter Plan im Gedächtnis.

Mein Vorschlag: eine kleine, regelbasierte Komponente `ChatIntent` im Modul `:conversation`, die pro Nachricht **einmal** und **vor dem Modell** entscheidet. Sie ist kein zweites Modell. Sie bündelt die vorhandenen Erkenner in einer festen Reihenfolge (Stopp zuerst), ergänzt die fehlenden Steuersätze und die Erlebnis-Erkennung und gibt der App eine von drei Antworten: direkt einsteigen, natürlich nachfragen oder normal weiterreden. Nähe und Intimes bleiben vollständig beim Erwachsenenbereich (Zustimmung je Szene, alle Sperren). `ChatIntent` kann dort nichts starten.

## 2. Chat-Pipeline heute (eine Nutzernachricht)

| Schritt | Wo | Was erkannt wird |
|---|---|---|
| 1 | `ChatViewModel.send` Anfang | Ja auf Nähe-Vorschlag (`ConsentPhrases.isClearYes`, nur wenn `sceneSuggested`), eigener Nähe-Wunsch (`ConsentPhrases.wantsToStart`, nur bei freigeschaltetem 18+ und Tempo) |
| 2 | `:conversation` `TurnGate.check` | Stopp/Pause/Nein/langsamer/Themenwechsel (`ConsentMachine.onUserText`, **nur** bei gesteigertem Modus oder Nähe-Szene), ausgeschlossene Themen, `AdultSession.beforeModel` (AgeGuard, FamilyGuard, Grenzen), „mehr“ (`ConsentPhrases.wantsMore`) |
| 3 | `TurnMemory.learn` | Fakten, Tagebuch (nicht im Rollenspiel) |
| 4 | `RelationshipEngine.onUserMessage` → `RuleDetector` | Entschuldigung, Erklärung, Versprechen … (Beziehungsereignisse) |
| 5 | `SeriousTurn.detect` | ernster Moment |
| 6 | `BalancedInitiative.plan` + `onUserMessage` | Nein auf Treffen-Vorschlag (`DECLINE`), Sperren für Initiative |
| 7 | `ChatFlow.before` (nur Handy-Chat, nicht in Treffen/Rollenspiel/Nähe) | `DialogueStateTracker.intent` (Gruß, Abschied, Frage, Weiter, Korrektur, Rückbezug, **Themenwechsel**), `EventDetector` (Termine, Vorhaben, Neuigkeiten, Updates), `TimeLens` |
| 8 | `TurnPrompt.assemble` → `PromptBuilder` | Prompt aus Profil, Beziehung, Treffenblock (`ScenarioPrompt`), geschütztem Block, Zugzeilen |
| 9 | Modell (eine Antwort), Nachprüfung | Marke `[[stufe:…]]`, AgeGuard, Grenzen |
| 10 | Nach der Antwort | `EventDetector.fromCharacter`, Treffen-Snapshot (`queueMeetupSnapshot`), Beziehung, Initiative vermerken |

Es gibt pro Nachricht genau **einen** Modellaufruf für die Antwort (dazu im Hintergrund Snapshot/Tagebuch). Das ist für die Leistung wichtig: Eine zusätzliche Klassifikation per Modell würde jede Antwort spürbar verzögern.

## 3. Vorhandene Erkennung, doppelte Logik

| Erkennung | Vorhanden in | Doppelt/ähnlich in |
|---|---|---|
| Ja | `ConsentPhrases.isClearYes` (YES_START/NO_WORDS) | – |
| Nein/Ablehnung | `ConsentMachine` STOP_AT_START, STOP_PHRASES („möchte ich nicht“) | `BalancedInitiative.DECLINE` („keine Lust“, „ein andermal“) |
| Themenwechsel | `ConsentMachine.STOP_PHRASES` („anderes Thema“) | `DialogueStateTracker` Intent TOPIC_SWITCH („was anderes“, „übrigens“) |
| Weitermachen | `ConsentPhrases.MORE_PHRASES` („mach weiter“) | `DialogueStateTracker` Intent CONTINUE („mach weiter“, „erzähl weiter“) |
| Vergangenheit/Erzählung | `EventDetector` (NEWS, DONE), `DialogueStateTracker` REFERENCE_PAST | – |
| Konjunktiv/Hypothese | `EventDetector.HYPOTHETICAL` | – |
| Ernst/Traurigkeit | `SeriousTurn`, `MoodRules` | – |

Befund: Die Listen sind sinnvoll getrennt (Nähe hat strengere, eigene Regeln), aber dieselben Wörter bedeuten je nach Stelle etwas anderes. „Mach weiter“ hebt in einer Nähe-Szene die Stufe an (nur mit Tempo-Freigabe), im Handy-Chat heißt es „erzähl weiter“. Das soll so bleiben. Die neue Komponente darf die Nähe-Listen **lesen**, aber nie selbst eine Nähe-Wirkung auslösen.

## 4. Betroffene Dateien, Klassen, Datenmodelle

- `app/.../chat/ChatViewModel.kt`: `send()`, `startMeetup`, `pauseMeetup`/`endMeetup`, `planInitiative`, `generateMeetupOpening`, `ChatUiState`
- `conversation/.../TurnGate.kt`, `ChatFlow.kt`, `DialogueStateTracker.kt`, `EventDetector.kt`, `TurnPrompt.kt`
- `relationship/consent/.../ConsentMachine.kt`, `ConsentPhrases.kt` (nur lesen, Absprache Erwachsenen-Thread)
- `relationship/state/.../domain/BalancedInitiative.kt` (Memory: `lastKind`, `templateAt`, `declinedAt`)
- `relationship/state/.../scenario/Scenario.kt` (`ScenarioType`), `ScenarioTransitions.kt` (`ScenarioAction`, `ScenarioGuards`), `ScenarioPrompt.kt` (`TEMPLATES`)
- Daten: Tabelle `scenarios` (v12), `conversation_state` (v13), `chat_events` (v13), Prefs `vera_initiative`
- Bench: `bench/.../ConsistencyScripts.kt` (SC10/SCR/SCM), `Consistency.kt`

## 5. Abgleich mit dem Auftrag

| Auftrag | Heute | Lücke |
|---|---|---|
| §3 Kategorien NORMAL_CHAT, STORY_SHARING, SHARED_ACTIVITY, EMOTIONAL_MOMENT | Teile: SeriousTurn, EventDetector, DialogueStateTracker | Kein gemeinsames Ergebnis, keine Unterscheidung Erzählung ↔ Wunsch |
| ROMANTIC_CONTEXT, INTIMATE_CONTEXT | Erwachsenenbereich (Zustimmung je Szene, „Mehr Nähe“, Ja auf Frage, Tempo) | Bleibt dort. Neu nur: der Erkenner meldet „romantisch“ als Signal, startet nichts |
| SCENE_CONTINUATION/TRANSITION/END | Treffen: nur Knöpfe; Nähe: ConsentMachine | Steuersätze im Treffen fehlen |
| §4 Abgestufte Sicherheit | – | neu |
| §5 Nahtloser Szenenstart | Treffen ist ein eigenes Gespräch (Entscheidung E1 vom 2026-12-09); Einstieg schreibt die Figur (Paket 6), aber ohne Bezug auf deinen Wunsch | Einstieg muss deine letzte Nachricht und den Chat davor aufgreifen |
| §6 Zustandsmodell | `ScenarioStatus` ACTIVE/PAUSED/ENDED/ARCHIVED + `ScenarioTransitions` (geprüft, protokolliert als Status) | IDLE/CONTEXT_DETECTED/TRANSITION_PENDING lassen sich als Zustand des Erkenners abbilden, ohne neue Tabelle |
| §7 Steuersätze | „Stopp“, „langsamer“, „anderes Thema“ nur in Nähe | „Heute lieber nur reden“, „Erzähl du mal“, „Bleib bei dem Thema“, „Beenden wir das“ (Treffen) fehlen |
| §8 Grenzen | AgeGuard, FamilyGuard, RoleGate, Mitsy nur Freundschaft, Yui ohne 18+, Zustimmung nie gespeichert | erfüllt, muss Vorrang behalten |
| §9 Offline, ein Modellaufruf | erfüllt | Erkennung ohne zusätzlichen Modellaufruf halten |
| §10 Lernen aus Korrekturen | – | neu, mit Zählern statt Texten |
| §11 Tests | Bench vorhanden | Testkorpus für Erkennung neu |

## 6. Risiken und Seiteneffekte

- **Falscher Szenenstart bei Erzählung.** Größtes Produktrisiko. Gegenmittel: Vergangenheit, Verneinung, „wenn“ und dritte Person schließen aus; im Zweifel nachfragen statt starten.
- **Fiktion als echter Plan.** `EventDetector` würde „Morgen gehen wir ins Café“ als Vorhaben notieren. Der Ereignis-Thread hat zugestimmt, Treffen-Wünsche dort auszuschließen (über eine öffentliche Prüfung `MeetupWish.matches`).
- **Eskalation in Nähe.** Ein Treffen darf nie eine Nähe-Szene öffnen (heute schon so: `ScenarioGuards`, Start beendet Nähe per `stopScene()`). Romantische Stimmung ist nie Zustimmung. `ChatIntent` ruft nie `startNearness` auf und setzt nie `sceneSuggested`.
- **Konflikt mit Initiative.** Nach einem Nein gelten die Ruhezeiten (`DECLINE_PAUSE_DAYS`). „Heute lieber nur reden“ muss die Initiative für den Tag stummschalten.
- **Mehrere Threads in `send()`.** Erwachsenen-Thread (PR 54–58, Zögern-Erkennung) und Ereignis-Thread arbeiten an benachbarten Stellen. Gegenmittel: Logik in `:conversation`, in `send()` nur ein Aufruf; Absprache vor jeder Änderung.
- **Endlosschleife Erkennung ↔ Start.** Nach einem Start oder einer Rückfrage wird für dieselbe Nachricht und die nächste Antwort nichts neu erkannt; eine Rückfrage höchstens einmal je Erlebnisart und Tag.

## 7. Architekturvorschlag (minimalinvasiv)

### 7.1 Komponente `ChatIntent` (`:conversation`, reine Regeln, testbar)

```
Eingabe: deine Nachricht, letzte Antwort der Figur, Gesprächsart, laufendes Treffen, Nähe-Zustand,
         Initiative-Gedächtnis (letzter Vorschlag), Rollen-/Figurensperren, gelernte Vorlieben
Ausgabe: Decision(category, confidence, action)
  category  = NORMAL_CHAT | STORY_SHARING | SHARED_ACTIVITY | EMOTIONAL_MOMENT | ROMANTIC_CONTEXT
              | SCENE_CONTINUATION | SCENE_TRANSITION | SCENE_END | CONTROL | UNCLEAR_INTENT
  action    = None | StartMeetup(type) | AskBack(type) | PauseMeetup | EndMeetup | MuteInitiativeToday
              | LetFigureLead | StayOnTopic
```

Feste Reihenfolge, die erste Regel gewinnt:
1. **Stopp und Grenzen** (TurnGate wie heute, unverändert). Danach nichts Automatisches mehr.
2. **Steuersätze** (neu, auch außerhalb von Nähe): „Beenden wir das“ / „Lass uns aufhören“ im Treffen → Treffen beenden; „Pause“ → pausieren; „Heute lieber nur reden“ → keine Erlebnis-Vorschläge und keine Auto-Starts bis Mitternacht; „Erzähl du mal“ → Figur führt (eigenes Thema); „Bleib bei dem Thema“ → kein Themenwechsel der Figur; „Lass uns etwas anderes machen“ im Treffen → nachfragen: pausieren oder Wechsel.
3. **Erzählung** (Vergangenheit, dritte Person, „wenn“) → normales Gespräch.
4. **Erlebnis-Wunsch**: gemeinsamer Vorschlag mit Ort/Tätigkeit = hoch; Ja direkt auf einen Treffen-Vorschlag der Figur = hoch; Lust ohne gemeinsamen Rahmen („Ich hätte Lust auf Kaffee“) = mittel; sonst niedrig.
5. **Romantisch**: wird nur als Signal weitergegeben. Der Erwachsenenbereich entscheidet wie heute.

Fehler im Erkenner → `NORMAL_CHAT` (runCatching, wie bei der Initiative).

### 7.2 Abgestufte Entscheidung

- **Hoch** → Treffen startet sofort, ohne Menü. Die Figur eröffnet es und greift deine letzte Nachricht und die letzten Chatzeilen auf (Erweiterung von `generateMeetupOpening`, kein zweiter Modellaufruf).
- **Mittel** → keine Karte, keine technische Frage: Die Figur fragt in ihrer normalen Antwort natürlich nach („Magst du, dass wir uns jetzt gemütlich ins Café setzen?“). Dafür reicht eine Zugzeile. Ein Ja darauf ist dann „hoch“.
- **Niedrig** → normales Gespräch.

Schwellen: Statt Zahlen im Code legt ein Testkorpus (etwa 200 nicht explizite Sätze, beschriftet mit Erwartung) die Regeln fest. Messgrößen: Fehlstarts bei Erzählungen (Ziel 0), verpasste klare Wünsche, Rückfragen. Ausgegeben wie der Konsistenz-Bench als JSON.

### 7.3 Zustände (§6) ohne neue Tabelle

`IDLE` = kein Treffen; `CONTEXT_DETECTED` = mittlere Sicherheit, Rückfrage gestellt (nur im Speicher, eine Antwort lang); `TRANSITION_PENDING` = Wechselwunsch im Treffen, Rückfrage offen; `SCENE_ACTIVE`/`SCENE_PAUSED`/`SCENE_COMPLETED` = vorhandenes `ScenarioStatus`. Jeder Wechsel läuft weiter über `ScenarioTransitions` und wird mit Grund (Knopf, Satz, Neustart) protokolliert. Nach Neustart gilt die alte Regel: Treffen sind pausiert, nichts läuft von selbst weiter.

### 7.4 Lernen (§10)

Nur Zähler je Figur in Prefs, keine Texte: wie oft eine Rückfrage mit Ja beantwortet wurde, wie oft ein Auto-Start sofort wieder beendet wurde. Erst ab mehreren gleichen Fällen wird „direkt einsteigen“ oder „lieber fragen“ zur Vorliebe; sichtbar und löschbar unter Charakter-Zentrale. Fiktive Ereignisse bleiben SHARED_FICTION.

### 7.5 Lokales Modell als Klassifikator?

Nicht empfohlen als ersten Schritt. Ein zweiter Aufruf je Nachricht kostet auf dem OPPO mehrere Sekunden und liefert schwankende Ergebnisse; ein Fehler darf nie zu einem Start führen. Regeln sind sofort, deterministisch und testbar. Wenn das Korpus zeigt, dass Regeln zu viele Wünsche verpassen, kann in Phase 3 eine Modellstufe nur für den Fall „mittel“ dazukommen.

## 8. Offene Entscheidungen für Patrick

- **E1 Szenenstart:** Bei eindeutigem Wunsch wechselt VERA direkt ins Treffen (eigenes Gespräch wie bisher, Figur steigt mit Bezug auf deine Nachricht ein, kleine Leiste „erfunden“ bleibt sichtbar). *Empfehlung.* Alternative: Szene im Hauptchat ohne eigenes Gespräch. Das widerspricht der Trennung Fiktion/Alltag aus E1 vom 09.12. und wäre ein großer Umbau.
- **E2 Klassifikation:** Regeln plus Testkorpus, kein zusätzlicher Modellaufruf. *Empfehlung.*
- **E3 Romantik/Intim:** bleibt vollständig beim Erwachsenenbereich (Zustimmung je Szene). Der Erkenner liefert nur ein Signal. *Empfehlung.*
- **E4 „Heute lieber nur reden“:** gilt bis Mitternacht für alle Erlebnis-Vorschläge und Auto-Starts dieser Figur. *Empfehlung.*

## 9. Vorschlag Phase 2 (nach Freigabe)

1. `ChatIntent` + Steuersätze + Erlebnis-Erkennung in `:conversation`, mit Testkorpus (JVM).
2. Anbindung in `send()` (ein Aufruf nach TurnGate), Auto-Start und Rückfrage-Zugzeile, Einstieg mit Bezug auf deine Nachricht.
3. Steuersätze im Treffen (beenden, pausieren, wechseln), „heute nur reden“, „erzähl du mal“.
4. Ausschluss von Treffen-Wünschen im `EventDetector` (abgestimmt mit dem Ereignis-Thread).
5. Danach Phase 3: Bench-Läufe, Gerätetestliste, Bericht.

Ein erster Prototyp für Punkt 4 und einen Treffen-Wunsch-Erkenner liegt als Patch vor (`/mnt/project-files/vera-entwurf/2026-12-10-treffen-aus-chat-prototyp.patch`). Er ist nicht gemergt und wird nur nach Freigabe weiterverwendet.

## 10. Abstimmung

- Ereignis-Thread: Treffen-Wünsche werden im `EventDetector` ausgeschlossen, über eine öffentliche Prüfung aus dem Szenario-Modul. Zugestimmt.
- Erwachsenen-Thread (Intimes Erleben, PR 54–58): Der Erkenner startet nie Nähe, ändert ConsentPhrases/ConsentMachine/AdultPolicy nicht und setzt nie `sceneSuggested`. Zögern-Erkennung bleibt dort.
- Chat-Ablauf (`:conversation`): Neue Logik dort, `send()` bekommt nur einen Aufruf.
