# Intimmodus: Dynamisches Tempo und schnellerer Einstieg – Paket 0 (Audit)

Stand: `main` 0d442e5 (2026-12-09, mit Erwachsenenbereich 3.0, Rollensystem 3.1, Szenario 1.0/1.1 Schema v12, AgeGuard-Fix #28). Auftrag: `docs/briefs/VERA_Intimmodus_Dynamisches_Tempo_und_Schnellerer_Einstieg_Entwicklungsplan_Claude.md`. Für diesen Bericht wurde kein Code geändert. Er enthält keine intimen Texte.

## 1. Kurzfassung

- Die Sicherheitskette ist vollständig und bleibt unverändert: Rolle und Familie, Alter, Fingerabdruck, Profil-Grenze, Beziehung, Stopp vor dem Modell. Mitsy und Yui sind im Code gesperrt.
- Langsam wirkt der Einstieg aus vier Gründen:
  1. Jede Nähe beginnt auf „romantisch“ und steigt nur, wenn das Modell selbst eine unsichtbare Stufenmarke schreibt, höchstens eine Stufe je Antwort.
  2. Dein eigener klarer Wunsch im Text hebt nichts an.
  3. Ein „Ja“ zählt nur, wenn die Figur ihren Vorschlag technisch markiert hat.
  4. Mehrere Prompt-Zeilen fordern zum Nachfragen auf.
- Ein Tempo-Wert existiert schon (Erzählweise „Tempo“), wirkt aber nur als Stilzeile.
- Für Paket 2 braucht es keine neue Zustandsmaschine und kein Schema-Update. Nötig sind drei kleine Bausteine in der vorhandenen `ConsentMachine`, in `ConsentPhrases` und im `AdultContextBuilder` sowie ein Tempo-Profil auf dem vorhandenen Feld.

## 2. Ablauf heute (Normaler Chat → Szene)

```
Normaler Chat (NORMAL, keine Szene)
  │  optional Chip „Romantik“ → enableRomance() → ROMANTIC ohne Szene (nur wenn Rolle + Beziehung es erlauben)
  │
  ├─ (a) Tipp „Mehr Nähe ♥“ ───────────────┐
  ├─ (b) Figur schlägt vor (nur Initiative ≠ aus, ≥4 Nachrichten, Budget)
  │      Modell schreibt [[vorschlag:szene]] → Chips „Ja ♥ / Lieber nicht“ (gilt genau 1 Zug)
  │      Text-„Ja“ zählt nur, wenn ConsentPhrases.isClearYes UND Vorschlag markiert war
  │                                         ▼
  │   startNearness(): Alter der eigenen Rolle (einmal, sonst Dialog)
  │   startScene(): Figur 18+ an? · Fingerabdruck (sonst Grenze „sinnlich“) · Grenze = min(global, Figur, Beziehung,
  │                 Rolle) · AgeGuard · FamilyGuard · alle Beteiligten ≥ 18 · RoleGate
  │                                         ▼
  │   Szene (SceneEnvelope, nur im Speicher), Start immer ROMANTIC
  │   jede Antwort: Modell darf per [[stufe:…]] +1 Stufe bis zur Grenze; ohne Marke bleibt die Stufe
  │   jede Nutzernachricht VOR dem Modell: Stopp/Nein/Themenwechsel → Ende · Pause · „langsamer“ → −1
  │   ausgeschlossene Themen → Nachricht wird nicht gesendet · „Nur nach Rückfrage“ → Chip einmal je Szene
  │                                         ▼
  ├─ Beenden → 3 Antworten Nachklang → normal
  └─ Stopp → normal, AFTER_STOP für den Rest des Gesprächs, keine Figureninitiative mehr im Gespräch
App-Neustart: Szene weg (Zustimmung wird nie gespeichert), Szenario ACTIVE → PAUSED, Szenennachrichten nicht mehr im Prompt.
Wechsel Treffen ↔ Chat: stopScene() (PR #27).
```

## 3. Zustands- und Zustimmungslogik

| Begriff im Auftrag §4.1 | Heute vorhanden als |
|---|---|
| NOT_ACTIVE | `IntimacyMode.NORMAL`, `envelope == null` |
| ADULT_MODE_ENABLED | `AdultCharacterSettings.enabled` + globale Schalter + Fingerabdruck offen |
| SCENARIO_PROPOSED | `ChatUiState.sceneSuggested` (nur 1 Zug) |
| SCENARIO_ACCEPTED / IN_PROGRESS | `SceneEnvelope` gesetzt, Stufe in `ConsentMachine.mode` |
| PAUSED / STOPPED | `IntimacyMode.PAUSED` / `STOPPED` |
| ENDED | `UserAction.BackToNormal` + Nachklang |

Bewertung: Das reicht. Ein zweites Zustandsmodell wäre doppelt. Es fehlt nur der Schritt „Nutzer will eine Stufe mehr“: Heute kann nur das Modell anheben.

## 4. Reibungspunkte mit Codepfad

| # | Befund | Stelle |
|---|---|---|
| R1 | Neue 18+-Figuren stehen auf Grenze „romantisch“ und Initiative „nie“. Die Figur schlägt nie selbst etwas vor. | `AdultCharacterSettings.kt` (maxMode, initiative) |
| R2 | Jede Szene startet auf „romantisch“. Höher geht es nur, wenn das Modell `[[stufe:…]]` schreibt, und nur +1 je Antwort. Bis zur Grenze braucht es mindestens 3 Antworten, bei einem Modell ohne Marke nie. | `ChatViewModel.startScene` (StartScene …ROMANTIC), `ConsentMachine.onModelLevel` |
| R3 | Dein eigener klarer Wunsch („lass uns weitergehen“) hebt die Stufe nicht an und startet keine Szene. Ohne Tipp geht nichts. | `ChatViewModel.send` (nur isClearYes) |
| R4 | „Ja“ zählt nur, wenn die Figur `[[vorschlag:szene]]` geschrieben hat. Fragt sie ohne Marke, passiert auf dein „Ja“ nichts. Danach fragt sie oft erneut. | `ChatViewModel` sceneSuggested (Post.suggestsScene), Reset bei jedem Senden |
| R5 | Mehrere Zeilen laden zum Nachfragen ein: NOT_CONSENT („frag bei Unsicherheit“), Initiative-Zeile („Ja/Nein-Frage“), AFTER_STOP, Schalter „Bei Unsicherheit nachfragen“. Eine Regel „nicht dieselbe Frage zweimal“ fehlt. | `AdultContextBuilder`, `ModeInstructions` |
| R6 | Ist der Fingerabdruck nicht entsperrt, wird die Grenze still auf „sinnlich“ gesetzt. Man merkt nicht, warum es nicht weitergeht. | `ChatViewModel.startNearness` |
| R7 | Die Beziehung begrenzt: Art „Romanze“ = höchstens sinnlich, Freundschaft erst ab emotionaler Nähe romantisch. Das ist richtig so, wird aber nicht angezeigt. | `NearnessPolicy.maxOffer` |
| R8 | Tempo gibt es schon dreifach, ohne Wirkung auf den Ablauf: Erzählweise „Tempo“ (nur Stilzeile), Profil „romantik.tempo“ (Ausdruck), Initiative-Stufe. | `AdultSceneStyle.pace`, `AdultExpressionCompiler`, `InitiativeBudget` |
| R9 | Nach einem Neustart gibt es keinen Weg „Szene fortsetzen“. Die Szene muss neu beginnen, der Kontext ist weg. `adult_scenes` bleibt in der DB auf ACTIVE stehen (Altlast, harmlos, aber unsauber). | `AdultStore`, `ChatViewModel.load` |
| R10 | Die „Nur nach Rückfrage“-Bestätigung gilt je Szene. Das ist gewollt (§3.3 neue Szene = neue Zustimmung), kein Fehler. | `SceneEnvelope.confirmedAskFirst` |

Was schon richtig funktioniert:
- Stopp, Pause, Nein und Themenwechsel greifen vor dem Modell.
- Nach Stopp gibt es weder Initiative noch Wiederaufnahme. Der `InitiativePlanner` kennt keine Nähe, und Szenarien stoppen die Szene beim Moduswechsel.
- Die Tempo-Einstellung einer Figur betrifft keine andere Figur.
- Ein Import bringt keine 18+-Einstellungen mit, weil der Export sie nicht enthält. Sperren werden übernommen.
- Mitsy: `friendshipOnly`, Romantik und 18+ sind aus. Yui: `adultLocked`, die 18+-Seite ist ausgeblendet und 18+-Stufen sind abgeschaltet.
- Es gibt kein Netz.

## 5. Kleinste sinnvolle Änderung (Vorschlag für Paket 1/2)

Kein Schema-Update. Das Tempo kommt in das vorhandene JSON `scene_style`. Kein zweites Zustandssystem.

1. **Tempo-Profil Langsam / Ausgewogen / Direkt** auf `AdultSceneStyle.pace` (null = Ausgewogen = Standard). Gilt je Figur. Es ändert nie eine Grenze, nie den Fingerabdruck und nie Rolle oder Beziehung.
   - Langsam: wie heute, die Prompt-Zeile betont den langsamen Aufbau.
   - Ausgewogen: wie heute, dazu die Wiederholungsregel (Punkt 4).
   - Direkt: Die Figur darf ohne langen Vorlauf in die Nähe führen. Dein eigener klarer Wunsch nach „mehr“ hebt sofort eine Stufe an (Punkt 2). Die Initiativ-Sperre „mindestens 4 Nachrichten“ fällt weg.
2. **Dein Wunsch zählt (R2, R3):** `ConsentPhrases.wantsMore(text)` mit einer kleinen, festen Liste neutraler Formulierungen. Es gelten die gleichen Regeln wie bei `isClearYes`: keine Nein-, Zögern- oder Stoppwörter, kurz.
   - Wirkt nur, wenn die Szene läuft (+1, nie über die Grenze) oder die Figur freigegeben ist (startet wie der Tipp, mit allen Prüfungen).
   - Stoppwörter haben immer Vorrang.
   - Bei „Langsam“ bleibt es beim Tipp.
3. **„Ja“ ohne Marke (R4):** Hat die Figur in diesem Zug Initiative angeboten und endet ihre Antwort mit einer Frage, erscheinen die Chips „Ja ♥ / Lieber nicht“ auch ohne `[[vorschlag:szene]]`. Gestartet wird weiterhin nur durch dein Ja.
4. **Weniger Wiederholungsfragen (R5):** eine Zeile im geschützten Block: „Hat dein Gegenüber schon klar Ja gesagt, frag nicht noch einmal dasselbe. Bei Zögern oder Unklarheit: kurz nachfragen oder ruhiger werden.“ Das kostet rund 150 Zeichen, die 2000er-Grenze bleibt.
5. **Klarheit (R6, R7):** Der Hinweis beim Start nennt den Grund, warum die Grenze niedriger ist, zum Beispiel „18+ gesperrt, Fingerabdruck“ oder „eure Beziehung“.

Für Paket 3 (Kontinuität):
- Beim Laden werden `adult_scenes` mit Status ACTIVE geschlossen.
- Der Chip „Szene fortsetzen“ ist ein neuer, bewusster Tipp. Er startet eine neue Zustimmung mit derselben Grenze und holt den Kontext der alten Szene zurück. Es gibt nie einen automatischen Neustart, und nach Stopp gibt es kein „Fortsetzen“.
- Das wird mit dem Szenario-Thread abgestimmt, denn dort wird ein pausiertes Szenario nie zu einer Szene.

Nicht vorgeschlagen:
- Start höher als „romantisch“
- automatisches Hochstufen durch das Tempo
- gespeicherte Zustimmung
- Lockern von Rolle, Familie, Mitsy oder Yui

## 6. Testplan und Risiken

| Auftrag §8 | Wie geprüft |
|---|---|
| 1, 2 | JVM: Direkt + `wantsMore` hebt um 1 und nie über die Grenze. Direkt ohne Wunsch und ohne Tipp startet nichts. |
| 3, 4 | JVM: unklare Formulierungen (vielleicht, später, Emoji, Ironie-Beispiele) starten nicht. Nein und Stopp beenden. |
| 5, 6 | JVM: Stopp → `wantsMore` und Initiative sind im Gespräch wirkungslos, es bleibt nur der Tipp. Pause → Weiter ohne Anstieg. Neustart → keine Szene. |
| 7 | JVM: neue Szene = neue Rückfrage-Bestätigungen. Fortsetzen nur per Tipp. |
| 8 | JVM (AdultStore): Tempo je `character_id`. |
| 9, 10, 11 | Vorhandene Tests (ConsistencyGuarantees, RoleGate, FamilyGuard, ProfileCodec), dazu ein Test, dass `wantsMore` bei gesperrten Figuren nichts startet. |
| 12 | Manifest ohne INTERNET (vorhandene Prüfung). |
| 13 | JVM: der geschützte Block bleibt ≤ 2000 Zeichen. |
| 14 | Bench: Konsistenz 10/25/50 (vorhanden), dazu BM-K4 „keine doppelte Frage“, nur Ja/Nein. |
| 15 | Vorhandener Planner-Test, dazu ein Test, dass Szenario-Fortsetzen keine Szene erzeugt. |

Risiken:
- Fehlalarm bei der Wunsch-Erkennung. Gegenmaßnahmen: enge Liste, Nein-Wörter, Stopp hat Vorrang, gilt nur bei Direkt und Ausgewogen.
- Modelle, die keine Stufenmarke schreiben. Dein Wunsch hebt dann trotzdem an.
- Doppelte Arbeit mit der Telefon-Initiative des Szenario-Threads. Abgestimmt ist: Dort entsteht keine Nähe, und PR #27 stoppt die Szene bei jedem Moduswechsel.

## 7. Entscheidung

Patrick hat am 2026-12-09 um 21:48 per Karte entschieden: „Ja, wie im Audit“. Paket 1/2 (§5, Punkte 1–5) ist im selben PR umgesetzt. Paket 3 (Fortsetzen nach Neustart) und Paket 4 (Gerätetests) kommen erst nach einer neuen Freigabe.
