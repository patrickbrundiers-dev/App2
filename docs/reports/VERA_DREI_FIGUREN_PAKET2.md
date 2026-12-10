# VERA – Drei neue Figuren: Paket 2 Bericht (Figuren anlegen)

Stand: 2026-12-10. Freigabe: Patrick 2026-12-10 („Ja, Paket 2 bauen“). PR #33. Es gibt keine Datenbankmigration (Schema bleibt v12).

## Was gebaut ist
- **Drei Figuren** in `BuiltInFigures` (LENA, MARA, DANIEL). Die Texte stehen Wort für Wort wie im Konzept aus Paket 1.
- **Anlegen:** Unter Charaktere → „＋“ stehen „Mitgeliefert: Lena, 29“, „Mara, 34“, „Daniel, 36“ und „Mara und Daniel (Paar)“.
  - Das Paar legt beide Figuren an und verbindet sie im Rollennetz als Partner, in beide Richtungen.
  - Die Logik liegt jetzt in `core/memory/.../BuiltInSetup.kt` und ist JVM-getestet. Die App ruft sie nur auf.
- **Geschlecht der Figur:** neuer Katalogschlüssel `identitaet.geschlecht` (weiblich/männlich/divers, ohne Wert weiblich).
  - `CharacterBrief.male` steuert drei Zeilen im Prompt: „Begleiter“, „wie ein echter Freund“, „Gesprächsart: Begleiter“. Dazu kommt „Du bist ein Mann.“
  - Für alle bisherigen Figuren ist der Prompt wortgleich. Ein Test vergleicht das.
- **Daniel:**
  - liest nicht vor, weil es nur Frauenstimmen gibt (`FigureSwitches.voice`). Das 🔊 ist bei ihm ausgeblendet.
  - hat keine erste Nachricht, nur die Startszene im Treppenhaus.
  - meldet sich nicht von selbst (`melden.aktiv` aus).
  - Romantik ist aus, im Editor aber änderbar. 18+ ist wie bei jeder Figur anfangs aus.

## Abweichung vom Konzept
- Es gibt keine Rückfrage „Daniel auch anlegen?“, wenn du Mara einzeln anlegst. Stattdessen steht im Menü ein eigener Eintrag „Mara und Daniel (Paar)“. Das ist einfacher und braucht keinen neuen Dialog.
- Im Rollen-Auswahlmenü stehen die Rollennamen weiter in der weiblichen Form, z. B. „Nachbarin von nebenan“ auch bei Daniel. Daniels gespeicherte Rolle heißt trotzdem richtig „Nachbar von nebenan“, und im Prompt steht dieser Name. Die Auswahlliste stelle ich in Paket 4 um.

## Tests (alle JVM-Tests grün: 481 lokal)
| Nr. | Test |
|---|---|
| 1 | `DreiFigurenTest.dreiFigurenGetrenntAngelegtUndGeladen` |
| 2 | `erinnerungenUndSzenarienBleibenJeFigur` |
| 3 | `maraUndDanielAlsPaarUndEigeneRolleZumNutzer` |
| 5 | Maras Szenario-Ereignis ist für Lena und Daniel unsichtbar (im selben Test) |
| 6 | `szenarioUeberstehtNeustart` (echte Datei, zweimal geöffnet) |
| 7 | `exportImportAendertKeineFreigaben` |
| 8 | `figurenwechselVermischtNichts` |
| 9 | `BuiltInFiguresTest` unverändert grün (Mitsy, Yui), prüft jetzt auch die neuen Texte |
| – | `FigureGenderPromptTest`: weiblich wortgleich, männlich nur in vier Stellen anders |

Test 4 (Daniel erfährt etwas nur über eine nachvollziehbare Quelle) gehört zu Paket 3. Heute weiß Daniel nichts aus Maras Chat, das prüft Test 2.

## Für deinen Gerätetest (nach dem Merge)
1. Unter Charaktere „＋ → Mara und Daniel (Paar)“ und „＋ → Lena, 29“ antippen.
2. Prüfen, ob die Karten Name · Alter und die Kurzbeschreibung zeigen.
3. Lena öffnen: Prüfen, ob die erste Nachricht das Rezept ist.
4. Mara öffnen: Prüfen, ob einer der drei Einstiege kommt.
5. Daniel öffnen: Prüfen, ob nur die Startszene da ist, keine Nachricht und kein 🔊.
6. Daniel schreiben: Prüfen, ob er als Mann antwortet und ruhig und knapp klingt.

## Nächster Schritt
Paket 3: Daniel als Nebenfigur in Maras Treffen, die Tipps „Daniel erfährt davon“ und „war dabei“, der Status Mara–Daniel im Profil und der Tagesrhythmus nach Uhrzeit (`gewohnheit.routine`). Ich warte auf deine Freigabe.
