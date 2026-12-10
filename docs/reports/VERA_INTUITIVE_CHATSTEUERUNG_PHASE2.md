# VERA – Intuitive Chatsteuerung: Phase 2 (Umsetzung)

Stand: 2026-12-10. Freigabe Patrick 19:20 UTC (Karte „Ja, wie empfohlen“: E1–E4 wie in Phase 1 empfohlen).

## Was gebaut ist

| Teil | Datei | Wirkung |
|---|---|---|
| Erkenner | `conversation/.../ChatIntent.kt` | Eine Entscheidung je Nachricht, nach `TurnGate`, ohne Modellaufruf. Kategorien NORMAL_CHAT, STORY_SHARING, SHARED_ACTIVITY, SCENE_CONTINUATION, SCENE_TRANSITION, SCENE_END, CONTROL, UNCLEAR_INTENT. Fehler → normales Gespräch. |
| Wunsch, Lust, Ja | `relationship/state/.../scenario/MeetupWish.kt` | Gemeinsamer Vorschlag mit Ort („Lass uns ins Café gehen“) = hoch. Ja direkt nach einem Treffen-Vorschlag oder einer Rückfrage der Figur = hoch. Eigene Lust mit Ort („Ich hätte Lust auf einen Kaffee“) = mittel. Verneinung, Vergangenes, „wenn“ = nie. |
| Direkter Einstieg | `ChatViewModel.startMeetupFromChat` | Bei hoher Sicherheit startet das Treffen sofort, ohne Menü. Deine Nachricht bleibt im Hauptchat. Die Figur eröffnet die Szene und greift deine Worte auf, ohne noch einmal zu fragen. |
| Natürliche Rückfrage | Zugzeile `MeetupWish.askLine` | Bei mittlerer Sicherheit fragt die Figur in ihrer normalen Antwort, ob ihr das jetzt zusammen macht. Das zählt wie ein Vorschlag: Ein Ja startet, ein Nein löst die 3-Tage-Pause aus. |
| Steuersätze im Treffen | `ChatIntent` → `leaveMeetupFromChat` | „Beenden wir das“, „Lass uns aufhören“, „Stopp“, „Zurück zum Chat“ beenden das Treffen (mit Rückblick). „Lass uns Pause machen“, „Machen wir morgen weiter“ pausieren. „Lass uns was anderes machen“ → die Figur fragt, ob ihr beendet oder anders weitermacht. |
| Steuersätze im Chat | `ChatIntent` | „Heute lieber nur reden“ schaltet Erlebnis-Vorschläge und Rückfragen dieser Figur bis Mitternacht ab (Prefs `vera_initiative`, nur ein Datum). „Erzähl du mal“, „Bleib bei dem Thema“, „Mach langsamer“ werden als Anweisung an die Figur weitergegeben. |
| Fiktion ≠ Plan | `ChatFlow.before` | Ein Treffen-Wunsch („Morgen gehen wir ins Café“) wird nicht als echtes Vorhaben notiert (abgestimmt mit dem Ereignis-Thread). |

## Schutzregeln (unverändert, geprüft)

- Stopp und Grenzen zuerst: `TurnGate` läuft vor dem Erkenner. Nach Stopp oder Alters-/Familien-Treffer wird nichts erkannt.
- In gesteigertem Modus oder Nähe-Szene erkennt `ChatIntent` nichts. Nähe startet nur über die Regeln des Erwachsenenbereichs. `ChatIntent` setzt nie `sceneSuggested` und ruft nie `startNearness` auf.
- Ein Treffen beendet eine laufende Nähe-Szene wie bisher und beginnt immer ohne Nähe.
- Dein eigener ausdrücklicher Wunsch startet auch während „nur reden“ oder der Pause nach einem Nein, weil es deine Worte sind. Die Figur fragt in dieser Zeit aber nie von sich aus.
- Treffen bleiben erfundene, gekennzeichnete Szenen, keine echte Verabredung.

## Tests

`ChatIntentTest` (16 Tests) mit Korpus: 14 klare Einladungen starten mit der richtigen Vorlage. 18 Erzählungen, Verneinungen, Bedingungen und Alltagssätze starten nie. Dazu kommen Ja/Nein auf Vorschläge, Rückfrage, „nur reden“, Steuersätze, Treffen beenden/pausieren/wechseln, Nähe und Rollenspiel. Alle JVM-Tests sind grün.

## Bewusst offen (Phase 3)

- Lernen aus Korrekturen (§10): Zähler je Figur für „direkt“ oder „lieber fragen“.
- Der Korpus wird mit realen, nicht expliziten Beispieldialogen aus dem Gerätetest erweitert. Fehlstarts werden gemessen.
- Ein Bench-Lauf im Messen-Tab und Latenzmessung auf dem OPPO.
- Ein Ja auf eine Erinnerung an ein pausiertes Treffen setzt es noch nicht fort. Dafür gibt es weiter die Karte „Fortsetzen“.

## Gerätetest (kurz)

1. Im Handy-Chat „Lass uns ins Café gehen“ schreiben: Das Treffen startet direkt, und die Figur steigt passend ein.
2. „Ich hätte Lust auf einen Kaffee“: Die Figur fragt nach. „Ja gerne“ startet das Treffen, „Nein“ heißt 3 Tage keine Vorschläge.
3. „Gestern war ich im Café“: Es startet nichts.
4. Im Treffen „Beenden wir das“: Das Treffen endet mit Rückblick, und du bist zurück im Chat.
5. „Heute lieber nur reden“: Für den Rest des Tages kommen keine Erlebnis-Vorschläge.
6. In einer Nähe-Szene „Lass uns ins Café gehen“: kein Treffenstart, die Szene läuft nach ihren Regeln.
