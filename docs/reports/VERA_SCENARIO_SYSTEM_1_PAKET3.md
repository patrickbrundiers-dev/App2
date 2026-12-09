# VERA Szenario- und Interaktionssystem 1.0: Bericht Paket 3 (Handy-Chat und ausgewogene Initiative)

Freigabe: Patrick 2026-12-09 21:43 UTC (Karte „Ja, Paket 3 bauen“). Grundlage: Konzept §6.

## Was gebaut ist
| Teil | Ort |
|---|---|
| `BalancedInitiative.plan`: höchstens eine Initiative je Antwort, Arten Rückbezug auf erfundenes Treffen, Treffen-Idee, eigenes Thema. Offene Versprechen bleiben beim `InitiativePlanner` (wie bisher); wählt der eins, gibt es hier nichts. | `relationship/state/.../domain/BalancedInitiative.kt` |
| Stärke aus vorhandenen Profilwerten: `eigen.vorschlaege` (selten/gelegentlich/häufig), `eigen.themen` (kaum/manchmal/oft), `eigen.initiative` schaltet Arten (vorschlaege → Treffen-Idee, erinnert → Rückbezug, weiter → eigenes Thema). Ungesetzt = ausgewogen, alle Arten. Compiler-Ausgabe unverändert. | ebd. |
| Budget ausgewogen: Treffen-Idee frühestens nach 20 Nutzernachrichten, höchstens 1 je Tag (zurückhaltend: 40 Nachrichten / 2 Tage, aktiv: 10 Nachrichten, Obergrenze 1 je Tag bleibt); dieselbe Vorlage frühestens nach 7 Tagen; eigenes Thema ab der 6. Antwort (zurückhaltend 12, aktiv 3); Rückbezug je Treffen höchstens alle 3 Tage, nur nach einem Tag Pause oder wenn die Nachricht das Treffen berührt. | ebd. |
| Nie Initiative: ernster Moment (`SeriousTurn`, schließt offenen Konflikt ein), Tagesstimmung gedrückt/gekränkt, laufendes Treffen, Rollenspiel, laufende oder gestoppte 18+-Szene im selben Gespräch, Frage des Gegenübers, letzte Antwort war schon Initiative. | ebd., `ChatViewModel.planInitiative` |
| Ablehnung („nee“, „heute nicht“, „keine Lust“ …) direkt nach einer Treffen-Idee → 3 Tage keine Treffen-Ideen. | `BalancedInitiative.onUserMessage` |
| Rahmung: Treffen-Idee immer „ausgedachte Szene im Chat, nie ein echtes Treffen“, kein Drängen, Nein ist in Ordnung. Ohne Romantik-Freigabe (Mitsy, Familien-/Schulrollen, Romantik aus) „ganz freundschaftlich, nicht romantisch“. Rückbezug immer „fiktiv, nicht wirklich passiert“. Keine Initiative startet eine Szene oder setzt den Nähe-Vorschlag. | ebd. |
| Initiative-Gedächtnis je Figur: nur Zähler und Zeitpunkte, keine Gesprächstexte, SharedPreferences `vera_initiative`; wird beim Löschen der Figur mitgelöscht. Unlesbar → leer. | `ChatViewModel`, `Characters.delete` |
| Benachrichtigungen: vorbereitete Texte laufen zur Laufzeit durch `AntiManipulation` (`NotificationGuard.safe`); Treffer → neutrale Vorlage. | `Proactive.prepare/fire` |

Die Zeile kommt in den Zugkontext (`turnLines`), nicht in den Systemprompt: Präfix-Cache bleibt stabil.

## Abweichung vom Konzept
- Konzept nennt für Aktivitäten „nur mit ‚schlägt Aktivitäten oder Szenen vor‘“. Umgesetzt: ungesetztes `eigen.initiative` = ausgewogen mit allen Arten; ist es gesetzt, gelten nur die angehakten Arten. Sonst würde keine mitgelieferte Figur je ein Treffen vorschlagen.
- Treffen-Ideen können im Chat noch nicht per Knopf gestartet werden (Startdialog und Szenenleiste sind Paket 4).

## Tests
`./gradlew test` (JVM): **458 Tests, 0 Fehler**, neu `BalancedInitiativeTest` (12): Anlaufzeit, Budget je Tag und je 20 Nachrichten, gleiche Vorlage 7 Tage, Ablehnungspause, alle Sperren, Stärke eigenes Thema, Arten-Schalter, Rückbezug als Fiktion, Gedächtnis-Format, Benachrichtigungsschutz. Alle Testtexte neutral. Android-Build in CI.

## Gerätetest (Vorschlag)
1. Mit einer Figur ca. 25 kurze Nachrichten ohne Fragezeichen schreiben: höchstens ein Treffen-Vorschlag, freundschaftlich bei Mitsy.
2. Darauf „nee, heute nicht“: die nächsten Tage kein neuer Vorschlag.
3. „Mir geht's heute mies“: keine Initiative, keine Gedanken.
