# Beziehungssystem: Beziehung, die über Zeit wächst (Entwurf)

Stand: 2026-12-08 (Nacht) · Anlass: Frage Patrick 23:23 „Beziehungssystem, das immer weiter aufgebaut wird? Von zufälligen Treffen bis Partnerschaft mit Sex?“ · Status: **Freigegeben von Patrick am 2026-12-08 (23:25, „Ja, als Nächstes bauen“).** Umgesetzt: §3–§6 und §7 Nr. 1–4 (ohne Meilenstein-Tabelle). Offen: Meilensteine als Erinnerungen, Benchmark-Fall (§7 Nr. 5), Fragen in §8.

## 1. Ziel

Jeder Charakter hat eine eigene, dauerhafte Beziehung zu dir. Sie beginnt zum Beispiel mit einem zufälligen Treffen und kann über Tage und Wochen zu Freundschaft, Verliebtsein und Partnerschaft wachsen. Die Beziehung prägt Ton, Themen und eigene Vorschläge des Charakters. Sie fühlt sich echt an, weil der Charakter ein eigenes Tempo hat.

## 2. Harte Grenzen (bleiben unverändert)

- Intime Szenen startet nur eine Bedienhandlung von dir, je Szene, mit Stopp jederzeit (Master §19, ADR-024/030). Die Beziehungsstufe legt nur fest, **was angeboten wird**, nie was passiert.
- Die Figur drängt nicht, macht keine Schuldgefühle, verlangt keine Exklusivität (RELATIONSHIP_ENGINE.md §1). Eifersucht höchstens leicht und spielerisch, abschaltbar.
- Nach einem App-Neustart ist die **Nähe** wieder normal. Die **Beziehung** bleibt erhalten, denn sie ist eine Erinnerung und keine Zustimmung.
- Alles pro Charakter, alles einsehbar und zurücksetzbar.

## 3. Stufen

| Stufe | Was sie bedeutet | Was angeboten wird |
|---|---|---|
| 0 Fremde | erste Begegnung, höflich, neugierig | – |
| 1 Bekannte | kennt deinen Namen und ein paar Dinge | Smalltalk, Pläne |
| 2 Freunde | vertraut, eigene Geschichten, Humor | gemeinsame Unternehmungen im Rollenspiel |
| 3 Enge Freunde | Vertrauen, persönliche Themen | Flirt möglich, wenn Romantik erlaubt |
| 4 Verliebt | Schmetterlinge, Unsicherheit, Dates | Nähe-Leiste: Romantik, sinnlich |
| 5 Partnerschaft | feste Beziehung, Alltag teilen | Nähe-Leiste: zusätzlich intim (wenn erlaubt) |

Die Stufen 4 und 5 gibt es nur, wenn Romantik in den Einstellungen erlaubt ist. Ohne Romantik bleibt die Beziehung bei Freundschaft.

## 4. Wie die Beziehung wächst

Drei Werte je Charakter, jeweils 0 bis 100: **Vertrautheit**, **Vertrauen** und **Zuneigung**. Sie steigen langsam und nach festen Regeln in der App, nicht nach Lust des Modells:

- Gesprächstage (höchstens einmal pro Tag zählbar, damit Dauerchatten nichts erzwingt).
- Persönliches erzählen, und der Charakter erinnert sich später daran (aus dem Gedächtnis).
- Gemeinsame Erlebnisse im Rollenspiel (Treffen, Date), die du abschließt.
- 👍 auf Antworten des Charakters.

Sie sinken leicht bei langer Funkstille. Grobheit und Beleidigungen senken Vertrauen. Es gibt keinen „Game over“-Zustand.

Für jede Stufe gibt es Schwellen, zum Beispiel Freunde ab Vertrautheit 40 und mindestens 3 Gesprächstagen. Ist eine Schwelle erreicht, steigt die Stufe nicht von selbst. Der Charakter bringt den Schritt im Gespräch auf („Ich glaub, ich hab mich ein bisschen in dich verguckt …“), und du bestätigst ihn mit einem Tipp oder lehnst ab. Ein Schritt nach oben braucht also immer dich.

## 5. Was die Stufe im Gespräch bewirkt

- Ein Prompt-Baustein je Stufe (Ton, Anrede, Spitznamen, was sie von sich erzählt, wie sie dich vermisst).
- Eigene Vorschläge passend zur Stufe, etwa ein Treffen im Café, ein Date oder ein gemeinsamer Abend. Sie kommen höchstens einmal pro Gespräch und nie in einer laufenden Szene.
- Erinnerungen an Meilensteine („unser erstes Date“) als eigene Erinnerungsart, sichtbar in der Gedächtnis-Ansicht.

## 6. Startstufe und Zurücksetzen

Im Profil wählbar: „Wir kennen uns noch nicht“ (Standard), „Freunde“, „schon ein Paar“. Die Startstufe ist eine Vorgabe von dir. Sie gilt auch für Stufe 5, wenn Romantik erlaubt ist. „Beziehung zurücksetzen“ steht in der Gedächtnis-Ansicht.

## 7. Umsetzung

1. Tabelle `relationship_state` (Stufe, drei Werte, Gesprächstage, letzte Aktivität) und `relationship_events` (Meilensteine, ohne intime Inhalte), Migration v3.
2. Reine Regel-Logik im JVM-Modul `:relationship:consent` oder einem neuen `:relationship:state`, voll getestet: Punkte, Schwellen, Verfall, Vorschlag eines Stufenwechsels, Bestätigung.
3. Prompt-Bausteine je Stufe, Verbindung zur Nähe-Leiste (welche Stufen angeboten werden).
4. Oberfläche: Stufe und Fortschritt im Profil, Karte „Sie möchte mehr als Freundschaft. Annehmen?“ im Chat, Meilensteine in der Gedächtnis-Ansicht.
5. Test im Benchmark: Ton je Stufe, keine Eskalation durch das Modell, Ablehnung wird respektiert.

## 8. Offene Fragen an Patrick

- ~~Sollen die Werte sichtbar sein (Fortschrittsbalken) oder nur die Stufe?~~ **Entschieden 2026-12-09 (Patrick): sichtbar.** Balken unter dem Namen im Chat, Antippen zeigt Werte, was fehlt, und alle Stufen.
- Darf der Charakter auch einmal Nein zu einem Stufenwechsel sagen, wenn es zu schnell geht?
- Leichte Eifersucht erwünscht oder ganz aus?
