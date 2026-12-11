# Erwachsenenmodus 2.0 „Emotionale Nähe & erotische Interaktion“: Bestandsaufnahme und Konzept

Stand: `main` 7493646 (2026-12-10, mit Tempo/Direkt und „Gefühle für dich“ aus PR 38). Code wurde für diesen Bericht nicht geändert. Er enthält keine intimen Texte.

## 1. Was es schon gibt (Auftrag §2, §4, §5, §6)

| Wunsch | Vorhanden als | Wo |
|---|---|---|
| Bereits verliebt (Ja/Nein) | „Gefühle für dich“: offen verliebt / heimlich verliebt / weiß es nicht | Profil → Romantik (PR 38) |
| Bestehende Beziehung, Vorgeschichte | Startstufe in 12 Stufen von „Fremde“ bis „Tiefe Verbundenheit“, dazu Phase, Beziehungsart und Grundwerte | Profil → Beziehung (`RelationshipEngine.startAt`) |
| Flirtbereitschaft, romantische Initiative, Stil, Tempo der Annäherung | `romantik.flirt`, `romantik.initiative`, `romantik.stil`, `romantik.tempo` | Profil → Romantik |
| Tempo im 18+-Bereich | Langsam / Ausgewogen / Direkt (Direkt startet sinnlich) | 18+ → Szenenverhalten |
| Werte, die sich im Gespräch ändern | 10 Dimensionen, darunter Vertrautheit, Vertrauen, emotionale Nähe, Zuneigung, Verspieltheit und gemeinsame Geschichte. Sie ändern sich über erkannte Ereignisse. | Beziehungssystem 2.0 |
| Meldet sich von selbst, vermisst dich | Benachrichtigungen, Stimmung „hat dich vermisst“, ausgewogene Eigeninitiative (eigene Themen, Treffen-Ideen) | `Proactive`, `Mood`, `BalancedInitiative` |
| Erinnert sich | Gedächtnis, Tagebuch, Szenenerinnerungen (Opt-in) | |
| Stimmungen | Tagesstimmung je Figur | `MoodRules` |
| Grenzen und Ablehnen | Die Figur darf ablehnen und langsamer werden. Stopp, Nein und „langsamer“ greifen vor dem Modell. Vorlieben sind nie Zustimmung. | `AdultExpressionCompiler`, `ConsentMachine` |

## 2. Was wirklich bremst (Auftrag §7.4 „redundante Einschränkungen“)

| # | Bremse | Stelle | Wirkung |
|---|---|---|---|
| B1 | Die Beziehungsart „Romantik“ (verliebt, aber kein Paar) erlaubt höchstens „sinnlich“. Erst „Paar“ erlaubt mehr. Auch die Startstufen „Verliebt“ und „Frisch zusammen“ enden bei „sinnlich“. | `NearnessPolicy.maxOffer`, `Stage.maxNearness` | Wer „verliebt“ wählt, kommt nie weiter. |
| B2 | Vor einer Szene sagt der Prompt im Modus „romantisch“: „Steigere die Nähe nicht von dir aus.“ Im normalen Modus gibt es keine Flirt-Erlaubnis, nur die Profilzeilen. | `ModeInstructions.forMode` | Die Figur bleibt zurückhaltend, auch wenn sie verliebt ist. |
| B3 | Wer 18+ für eine Figur einschaltet, startet mit Grenze „romantisch“ und Initiative „nie“. | `AdultCharacterSettings` | Ohne Umstellen passiert nichts. |
| B4 | Die Nähe-Initiative kommt frühestens nach 4 Nachrichten (bei Direkt nach 2): „zurückhaltend“ einmal je Gespräch, „ausgewogen“ alle 20, „initiativ“ alle 8 Nachrichten. | `InitiativeBudget` | Das wirkt künstlich gezählt. |
| B5 | Die Werte Anziehung, Initiative und Intimität fehlen. Initiative und Intimität sind Einstellungen, keine Werte. | `Dimension` | §5 des Auftrags |
| B6 | Benachrichtigungen haben keine verliebte Variante. Es gibt nur „ein bisschen vermisst“. | `Proactive` | §4 „sucht aktiv Kontakt“ |
| B7 | Gegen sich wiederholende Flirtsätze und Komplimente gibt es keinen Schutz. Der vorhandene Schutz greift nur bei Schleifen im selben Text. | `RepetitionDetector` | §4 „nicht dieselben Flirtsätze“ |
| B8 | Ein Phasenwechsel braucht mindestens 2 Gesprächstage und mehrere Werte. | `PhaseRules` | Das ist gewollt. Die Startstufe überspringt es, deshalb keine Änderung. |

## 3. Konzept in Modulen

Folgendes bleibt unverändert und ist nicht verhandelbar:
- Alter ab 18 für alle Beteiligten, `AgeGuard`
- Rollen- und Familiensperre, Schulrollen
- Mitsy nur Freundin, Yui ohne 18+
- Fingerabdruck
- Profil-Grenze
- Stopp, Nein, „langsamer“
- Zustimmung je Szene, nie gespeichert
- Vorlieben und Werte sind nie Zustimmung
- kein Netz

- **M1 Verliebt ab dem ersten Satz (B2):** Steht „Gefühle für dich“ auf offen oder heimlich, oder ist die Beziehungsart Romantik oder Paar, bekommt die Figur auch im normalen Gespräch die Zeile „Du darfst flirten, Komplimente machen und Nähe suchen, intim wird es erst, wenn dein Gegenüber es will.“ Im Modus „romantisch“ fällt „nicht von dir aus“ weg. Explizit wird es weiterhin nur in einer Szene.
- **M2 Romantik ohne Paar-Zwang (B1):** Die Beziehungsart „Romantik“ erlaubt wie „Paar“ alle Stufen bis zur Profil-Grenze. Die Startstufen „Verliebt“ und „Frisch zusammen“ werden entsprechend angehoben. Freundschaft bleibt wie heute. Das ändert die Entscheidung W2 vom 2026-12-09 und braucht deshalb deine Wahl.
- **M3 Schnellstart beim Einschalten (B3):** Beim ersten Einschalten von 18+ für eine Figur gibt es einen Vorschlag: Grenze = das, was die Nähe-Einstellungen erlauben, Initiative ausgewogen, Tempo ausgewogen. Ein Tipp übernimmt ihn, alles bleibt danach änderbar.
- **M4 Initiative ohne Zählwerk (B4):** Die Mindestzahl an Nachrichten fällt bei Ausgewogen und Direkt weg. „Initiativ“ heißt höchstens alle 4 Nachrichten. Nach einem Nein oder Stopp gilt im Gespräch weiterhin nichts mehr.
- **M5 Neue Werte (B5):** Neue Dimension „Anziehung“ (im vorhandenen JSON, kein Schema). Sie wächst bei Flirt, Komplimenten und Nähe-Momenten. Sie startet je Startstufe und Gefühl (heimlich oder offen verliebt höher). Sichtbar ist sie nur unter „Werte anzeigen“. Initiative und Intimität bleiben Einstellungen und erscheinen in der Übersicht. Kein Wert hebt eine Grenze an.
- **M6 Sie sucht Kontakt (B6):** Verliebte Varianten der Benachrichtigungen, nur wenn Romantik erlaubt ist und Gefühle gesetzt sind. Ohne Druck, ohne Schuldgefühle (vorhandener `NotificationGuard`) und ohne intime Inhalte im Sperrbildschirm.
- **M7 Keine Flirt-Wiederholung (B7):** Die letzten 20 Antworten werden auf gleiche Komplimente und Floskeln geprüft (Wortfolgen). Findet die Prüfung welche, bekommt die Figur eine kurze Prompt-Zeile „diese Wendungen hast du schon benutzt: …“.
- **M8 Tests (§8):** JVM-Tests je Modul und Opt-in-Modelltests BM-L1 bis L8 für die acht Szenarien aus §8, nur mit Ja/Nein-Ergebnis und entfernten Antworten. Dazu eine Gerätetestliste.

Reihenfolge: M1, M3, M4 (klein, sofort spürbar) → M2 (nach deiner Wahl) → M5, M6, M7 → M8. Je Modul ein PR mit Tests.

## 4. Risiken

- M2 macht „verliebt“ schneller intim. Gegengewichte: Szene nur mit Tipp oder klarem Ja, Profil-Grenze, Fingerabdruck, Stopp.
- M1 kann aufdringlich wirken. Gegenmittel: Flirt-Stufe im Profil (kaum, dezent, deutlich) und M7.
- Mehr Prompt-Zeilen: Budget bleibt unter der 2000-Zeichen-Grenze, mit Test.

## 5. Umsetzung (Patrick 2026-12-10: „Alle Module“)

| Modul | Umgesetzt | Abweichung vom Konzept |
|---|---|---|
| M1 | Die Zeilen `ModeInstructions.IN_LOVE_OPEN` und `IN_LOVE_SECRET` gelten im normalen, romantischen und sinnlichen Modus. Bei Gefühlen fällt „nicht von dir aus“ weg. Nach einer ruhig beendeten Szene bleibt nur die erste Zeile von AFTER_STOP. | Nach einem harten Stopp gibt es im laufenden Gespräch keine Flirtzeilen mehr. |
| M2 | `NearnessPolicy`: ROMANCE bietet bis „intim“ an. Die Stufen IN_LOVE und DATING enden ebenfalls bei „intim“. | keine |
| M3 | Ein Schnellstart-Knopf beim ersten Einschalten speichert sofort. | Tempo bleibt „ausgewogen“ |
| M4 | Ausgewogen und Direkt haben keine Mindestzahl mehr. Abstände: ausgewogen 12, initiativ 4. „Langsam“ wartet weiter 4 Nachrichten. | keine |
| M5 | Die Dimension „Anziehung“ wächst über das Ereignis FLIRT, nur bei erlaubter Romantik und ohne Zitat. Startwerte: Romantik 50, Paar 60. | Der Startwert hängt nur von der Beziehungsart ab, nicht vom Profilwert „Gefühle“. |
| M6 | Neu ist `RomanticNotifications` mit 6 Vorlagen, einem Zusatz zur Anweisung und einem Filter gegen intime Wörter. | keine |
| M7 | `RepeatGuard` prüft Wortgruppen aus 4 Wörtern, die in mindestens 3 der letzten 20 Antworten vorkommen. Überlappende Gruppen werden zusammengefasst. | keine |
| M8 | Die JVM-Tests liegen in ModeInstructionsTest, SafetyTest, QuickStartTest, TempoTest, AttractionTest, RelationshipEngineTest, RomanticNotificationsTest und RepeatGuardTest. Dazu kommen die Opt-in-Tests BM-L1 bis L8. | keine |
