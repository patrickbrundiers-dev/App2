# VERA – Drei neue Figuren: Paket 3 Bericht (Beziehung und Wissen)

Stand: 2026-12-10. Freigabe: Patrick 2026-12-10 11:36 UTC („Ja, Paket 3 bauen“). Es gibt keine Datenbankmigration (Schema bleibt v12).

## Was gebaut ist
- **Wissen nur per Tipp** (`core/memory/.../KnowledgeStore.kt`):
  - Unter „Gemeinsame Erlebnisse“ hat jedes bestätigte Ereignis die Knöpfe „Daniel erfährt davon“ und „Daniel war dabei“.
  - Die Knöpfe gibt es nur bei Figuren, die im Rollennetz verbunden sind. Lena hat keine Verbindung und bekommt nie etwas.
  - Daniel bekommt eine Kopie mit Quelle („Du hast erfahren, aus einer Szene von Mara mit deinem Gegenüber: …“), immer als Fiktion, nie als Fakt über dich.
  - Danach steht unter dem Ereignis „Daniel weiß davon“.
  - Ereignis oder Treffen löschen löscht die Kopie mit.
- **Daniels eigener Chat:** Er bekommt die letzten drei Punkte dieses Wissens. Sonst weiß er nichts aus Maras Chat.
- **Daniel als Nebenfigur in Maras Treffen:**
  - Maras Treffen-Block enthält einen kurzen Absatz (höchstens 480 Zeichen) mit Daniels Kurzbeschreibung und seinem weitergegebenen Wissen.
  - Dazu kommt die Regel: „kennt eure privaten Nachrichten nicht“, selten, kurz, als „Daniel: …“.
  - Spiegelbildlich gilt das auch für Mara in Daniels Treffen.
- **Paar-Stand im Profil:** Profil → Rolle → Verbindungen hat Chips für den Stand: aktuell, früher, entfremdet, getrennt. Nur du änderst ihn, nie das Modell. Der Stand steht auch im Prompt, z. B. „Daniel ist für dich Partner (ihr habt euch getrennt)“.
- **Tagesablauf nach Uhrzeit:**
  - Figuren mit „Tagesablauf“ (`gewohnheit.routine`) bekommen Wochentag und Stunde in den Zugkontext.
  - Bisherige Figuren ohne Tagesablauf bleiben unverändert.
  - Das Melden zu „beschäftigten“ Zeiten sperre ich nicht. Dafür müsste ich deinen Freitext auslesen, und das wäre unzuverlässig.

## Fehler aus Paket 2 behoben
- Die Paar-Beschriftung war vertauscht: Im Prompt stand bei Mara „Daniel ist für dich Partnerin“.
- Die Kante speichert jetzt, was die andere Figur für diese ist.
- Paare, die schon mit build-305 angelegt wurden, repariert die App beim Start einmal (`BuiltInSetup.repairPairLabels`). Das ist getestet und lässt sich gefahrlos mehrfach ausführen.

## Tests (498 JVM-Tests lokal grün)
| Nr. | Test |
|---|---|
| 4 | `danielErfaehrtNurPerTippUndNurMitQuelle`: ohne Tipp nichts, Lena nie, unbestätigt nie, nicht doppelt, Kopie mit Quelle und als Fiktion, Löschen von Ereignis und Treffen löscht mit |
| – | `nebenfigurBlockKnappUndOhnePrivates` |
| – | `paarStatusImPromptUndAlteBeschriftungRepariert` |
| – | `tagesablaufNurBeiFigurenMitAlltag` |
| 1–3, 5–9 | Tests aus Paket 2 weiter grün |

## Grenzen
- Was Maras Modell als Daniel sagt, steuert nur der Prompt. Ein 4B-Modell kann trotzdem einmal etwas „wissen“, das es nicht wissen dürfte. Das prüfst du auf dem Gerät (Paket 4).
- Löschst du die ganze Figur Mara, behält Daniel sein schon weitergegebenes Wissen. Du kannst es in seinem Gedächtnis löschen.

## Für deinen Gerätetest
1. Ein Treffen mit Mara starten, ein Ereignis entstehen lassen und es bestätigen.
2. „Daniel erfährt davon“ antippen. Prüfen, ob darunter „Daniel weiß davon“ steht.
3. Daniels Chat öffnen und neutral fragen, was es Neues gibt. Prüfen, ob er höchstens das Weitergegebene kennt.
4. Lena dasselbe fragen. Prüfen, ob sie nichts davon weiß.
5. Profil von Mara → Rolle → Verbindungen: Stand auf „getrennt“ stellen und im Chat schauen, ob Mara das berücksichtigt.

## Nächster Schritt
Paket 4: Rollen-Auswahlliste mit männlichen Namen, Feinschliff UI, ein neutraler Bench-Fall für Daniel als Nebenfigur und deine Geräteprüfung. Ich warte auf deine Freigabe.
