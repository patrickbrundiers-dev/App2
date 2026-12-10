# VERA – Intuitive Chatsteuerung: Phase 3 (Lernen, Messen)

Stand: 2026-12-10. Freigabe Patrick 19:43 UTC (Karte „Phase 3 jetzt bauen“). Baut auf Phase 2 (PR #59) auf.

## Lernen aus Korrekturen (§10)

`conversation/.../IntentLearning.kt`, gespeichert je Figur in den Prefs `vera_intent`. Es werden nur Zähler und die ID des letzten direkt gestarteten Treffens gespeichert, nie Text.

| Signal | Gezählt, wenn | Wirkung ab |
|---|---|---|
| Schnelles Beenden | Du verlässt ein direkt gestartetes Treffen nach höchstens 2 eigenen Nachrichten (Knopf oder Satz) | 3 Fälle und mindestens die Hälfte der Direktstarts → **lieber fragen**: Auch ein klarer Wunsch wird erst kurz bestätigt. Ein Ja startet dann. |
| Ja / Nein auf Vorschläge | Ja oder Nein direkt nach einem Vorschlag oder einer Rückfrage der Figur | 3 Ja und mindestens 75 % Ja → **lieber direkt**: „Ich hätte Lust auf …“ startet sofort. |

- Ein einzelner Fall ändert nie etwas. Die Zähler sind auf 20 gedeckelt, damit neue Reaktionen alte überstimmen können.
- „Nur reden“ und die Pause nach einem Nein gelten auch mit gelernter Vorliebe.
- In Nähe wird nichts gelernt und nichts angewendet.
- Sichtbar und löschbar: Unter „Gemeinsame Erlebnisse“ steht, was gelernt wurde, mit dem Knopf „Gelerntes vergessen“.
- Die Schwellen (3 Fälle, 50 %, 75 %, 2 Nachrichten) sind Startwerte. Sie werden mit den Gerätedaten überprüft.

## Mess-Lauf und Latenz (§11, Phase 3.1–3.3)

- `conversation/.../IntentBench.kt`: 63 nicht explizite Sätze mit erwarteter Entscheidung, darunter Einladungen, Ja auf Vorschläge, Lust, Erzählungen, Verneinungen, Steuersätze und Sätze im Treffen.
- Messen-Tab → Karte „Chatsteuerung: Erkennung“: „Erkennung messen“ zeigt die richtigen Antworten, Fehlstarts, verpasste Wünsche, Rückfragen und die Zeit je Entscheidung (Durchschnitt und höchster Wert in µs). „Satz prüfen“ zeigt für einen eigenen Satz, was im Chat und im Treffen passieren würde.
- JVM: Fehlstarts 0, verpasst 0, alle Fälle richtig (`IntentLearningTest.benchCorpusHasNoFalseStartsAndNoMisses`).
- Die Latenz auf dem OPPO misst die Karte direkt. Die Erkennung braucht keinen Modellaufruf, deshalb bleibt die Antwortzeit wie bisher.

## Tests

`IntentLearningTest` (10 Tests), `ChatIntentTest` (16). Alle JVM-Tests sind grün.

## Gerätetest

1. Messen → „Erkennung messen“: Werte notieren, vor allem die Zeit je Entscheidung.
2. „Satz prüfen“ mit eigenen Formulierungen. Bitte melde, wo etwas falsch erkannt wird. Daraus werden neue Korpus-Sätze.
3. Dreimal „Lass uns ins Café gehen“ und das Treffen sofort beenden. Danach fragt die Figur erst nach, und unter „Gemeinsame Erlebnisse“ steht „Gelernt …“. Mit „Gelerntes vergessen“ ist es wieder wie vorher.
