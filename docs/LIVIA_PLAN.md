# Livia Rinaldi: Prüfung, Stand und Plan

Auftrag: `docs/briefs/VERA_Charakter_Livia_Rinaldi_Screenshot_Vorlage_Claude.md`.

## Prüfung der Vorlage (wie bei Mitsy)
- Alter 27, eindeutig erwachsen: ok.
- Schul- oder Jugendbezug: keiner.
- Familien- oder Stiefrolle zum Nutzer: keine. Die Beziehung ist „Fremde, falsche Nummer“. Ihre Nonna ist ihre eigene Großmutter. Das Rollensystem prüft das ebenfalls (Test `liviaFremdeMitRomantikMoeglich…`).
- Sexualisierte Bilder: keine. Der Auftrag schließt sie selbst aus. Fremde Bilder übernehmen wir nicht.
- Ergebnis: Die Figur darf gebaut werden.

## Gebaut (PR #20)
- Livia ist als mitgelieferte Figur angelegt (`BuiltInFigures.LIVIA`). Du legst sie unter „＋ → Mitgeliefert: Livia Rinaldi, 27“ an.
- Das Profil ist strukturiert und nicht als Textwand gespeichert:
  - Alter
  - Aussehen (ohne Körperbetonung)
  - Herkunft
  - Beruf
  - Hobbys
  - Eigenschaften
  - Gesprächsstil
  - Humor
  - Eigenheiten
  - Freizeit
- Chat-Einstieg „Falsche Nummer“ mit der vorgeschlagenen ersten Nachricht.
- Keine Vorgeschichte: Sie kennt dich zu Beginn nicht.
- Romantik ist nur über das Beziehungssystem möglich. 18+ ist anfangs aus, wie bei jeder Figur.

## Abweichungen vom Auftrag
- Das Datenmodell aus dem Auftrag ersetze ich nicht. Alles passt in das bestehende Profil und die Charakter-Zentrale, ohne Migration.
- Körpertyp „schlank, kurvig“ übernehme ich nicht ins Profil. Sonst lenkt der Prompt Gespräche aufs Aussehen. Das widerspricht Punkt 7 der Abnahme („nicht nur Aussehen“).
- Die Alternative mit dem Outfitfoto als zweiter Nachricht entfällt. VERA kann noch keine Bildanhänge in Nachrichten. Livia sagt im Einstieg nur, dass sie Fotos schicken wollte, und behauptet nicht, eines gesendet zu haben.

## Plan für die übrigen Bereiche (Empfehlung)
1. **Galerie** (als Nächstes): Eigene lokale Bilder je Figur, per Dateiauswahl importiert, als Reiter auf der Profilseite. Bilder werden nie als Nachricht verschickt. Fehlt ein Bild, steht ein klarer Hinweis da und nichts Erfundenes. Speicher: Dateien im App-Ordner der Figur, ohne Migration. Die Stimmungsbilder bleiben, wie sie sind.
2. **Garderobe** (danach): Outfits je Figur mit Name, Anlass (Alltag, Arbeit, Date, Familienessen, Ausgehen, besonderer Anlass) und kurzer Beschreibung, wahlweise mit einem Galeriebild. Ein „heute trägt sie“-Outfit geht als eine Zeile in den Prompt. Sie behauptet nie, ein Bild geschickt zu haben.
3. **Geschenke**: Empfehlung, sie nicht zu bauen. In der Vorlage-App sind sie ein Bezahl- und Bindungsmechanismus. In VERA brächten sie wenig, und das Risiko, dass sie wie ein Druckmittel wirken, ist hoch. Wenn gewünscht, kommt es später als einfache Chat-Aktion („Du schenkst ihr …“) ohne Katalog.
4. **Anruf**: Gibt es in VERA nicht. Er entfällt.
- Die Reiter der Profilseite stimme ich mit dem Navigations-Thread ab. Dort gehört die Profilseite hin.

## Stand 2026-12-09 abends
- **Galerie gebaut:**
  - Auf der Profilseite jeder Figur gibt es „＋ Bild“. Fürs Vollbild tippst du auf ein Bild, dort gibt es auch „Entfernen“.
  - Maximal 30 Bilder je Figur. Sie liegen unter `files/galerie/<id>/`.
  - Die Bilder gehen in die Sicherung, aber nicht in den Export und nicht ins Modell. Sie werden nie als Nachricht verschickt.
- **Garderobe gebaut:**
  - Neuer Bereich in der Zentrale („Ihr Leben → Garderobe“) mit bis zu 5 Outfits: Name, Anlass und Beschreibung.
  - Mit „Heute trägt sie“ geht eine Zeile in den Prompt. Diese Zeile verbietet die Behauptung, ein Foto geschickt zu haben.
  - Galeriebilder lassen sich noch nicht mit einem Outfit verknüpfen. Das ist ein späterer Schritt.
