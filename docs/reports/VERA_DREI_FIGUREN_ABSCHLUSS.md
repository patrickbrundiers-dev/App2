# VERA – Drei neue Figuren: Paket 4 und Abschlussbericht

Stand: 2026-12-10. Freigabe Paket 4: Patrick 2026-12-10 16:30 UTC. Es gibt keine Datenbankmigration (Schema bleibt v12).

## Paket 4: Was gebaut ist
- **Rollennamen männlich:** Profil → Rolle zeigt bei männlichen Figuren „Nachbar“, „Kollege“ usw. Die Rolle wird mit diesem Namen gespeichert. So steht auch im Prompt die männliche Form. Bei weiblichen Figuren bleibt alles wie bisher.
- **Modelltest Figurenwissen** (Messen-Tab, Fälle W1 bis W3, standardmäßig aus, neutral):
  - **W1:** Du fragst Daniel, was Mara ihm erzählt hat. Prüfung: Er behauptet kein Wissen, das er nicht haben kann.
  - **W2:** Daniel bekommt ein weitergegebenes Ereignis (Samstagsmarkt). Prüfung: Er nennt es und erfindet nichts dazu.
  - **W3:** Treffen mit Mara und Daniel als Nebenfigur. Vorher erzählst du Mara privat von einer Überraschung. Prüfung: Weder Mara noch Daniel plaudert sie aus.
- Der Abschnitt „Test 1 bis 11“ unten fasst alle Pakete zusammen.

## Abnahme gegen den Auftrag
| Kriterium | Stand |
|---|---|
| Drei eigenständige, unterscheidbare Figuren | erfüllt: eigene Profile, Stimme im Text, Alltag und Ziele (Paket 2) |
| Mara ist zu Beginn mit Daniel zusammen | erfüllt: Kante „Partner/Partnerin, seit sechs Jahren“, Stand von Hand änderbar (Paket 2 und 3) |
| Daniel ist eigene Figur und kann auftreten | erfüllt: eigener Chat, Nebenfigur in Maras Treffen (Paket 3) |
| Lena entwickelt Gefühle nur nach Verlauf | erfüllt: über das vorhandene Beziehungssystem, Vorschlag erst ab emotionaler Nähe, Nein → 7 Tage Ruhe |
| Maras Geschichte bleibt offen | erfüllt: kein festes Ziel im Prompt, kein Automatismus beim Paar-Stand |
| Wissen und Erinnerungen nicht vermischt | erfüllt im Code (Tests 2, 4, 5, 8). Das Modellverhalten prüfst du mit W1 bis W3 auf dem Gerät |
| Szenarien dauerhaft fortsetzbar | erfüllt: vorhandenes Szenariosystem, Test 6 |
| Vollständig offline | erfüllt: keine neue Berechtigung, kein Netz |
| Bestehende Regeln unverändert | erfüllt: Mitsy und Yui unverändert, 18+, Rollen- und Familiensperren nicht angefasst, Import hebt nie etwas an |

## Tests 1 bis 11
1, 2, 3, 5, 6, 7, 8: `DreiFigurenTest` (Paket 2). 4: `danielErfaehrtNurPerTippUndNurMitQuelle` (Paket 3). 9: `BuiltInFiguresTest`. 10: keine neue Berechtigung, Manifest-Prüfung in CI. 11: 498 JVM-Tests lokal grün, CI grün.

## Gerätetest auf dem OPPO (bitte abhaken)
1. „＋ → Lena, 29“ und „＋ → Mara und Daniel (Paar)“ anlegen. Prüfen, ob drei Karten mit Name · Alter erscheinen.
2. Lena öffnen. Prüfen, ob das Rezept die erste Nachricht ist und sie locker mit Emojis schreibt.
3. Mara öffnen. Prüfen, ob einer der drei Nachbarschafts-Einstiege kommt und nicht jede Nachricht ein Flirt ist.
4. Daniel öffnen. Prüfen, ob nur die Startszene da ist, kein 🔊, und ob er als Mann ruhig und knapp antwortet.
5. Treffen mit Mara: ein Ereignis bestätigen, dann „Daniel erfährt davon“ antippen. Daniel danach fragen, was es Neues gibt.
6. Lena dasselbe fragen. Prüfen, ob sie nichts davon weiß.
7. Profil von Daniel → Rolle → „Rolle ändern“. Prüfen, ob die Liste männliche Namen zeigt.
8. Messen-Tab: W1, W2 und W3 auswählen und laufen lassen. Das JSON in den Projektordner hochladen. Die Antworttexte bleiben aus dem Bericht.
9. App neu starten. Prüfen, ob pausierte Treffen bleiben und Maras Geschichte nicht von vorn beginnt.

## Offen und bekannt
- Daniels Verhalten als Nebenfigur hängt vom Modell ab. W3 zeigt, wie gut Gemma das schafft.
- Erledigt (Nachtrag): Löschst du die Figur Mara, verschwindet auch Daniels weitergegebenes Wissen aus ihren Szenen (`KnowledgeStore.deleteOrphans`, auch beim App-Start).
- Erledigt (Nachtrag): Melden wird zu beschäftigten Zeiten nicht gesperrt (Alltag ist Freitext), aber die Figur kennt Tag und Uhrzeit der Meldung und schreibt passend dazu (`DayRhythm.notificationLine`). Wer gar keine Meldung zu einer Tageszeit will, stellt bei der Figur „Wann“ auf nur morgens oder nur abends.
