# Mitgelieferte Figuren: Nika und Mitsy

Aufträge: `docs/briefs/VERA_Charakter_B_Nika_Eigenstaendige_Erwachsene_Figur_Claude.md` und `docs/briefs/VERA_Charakter_A_Mitsy_Nichtsexualisierte_Vorlage_Claude.md`.

## Was gebaut ist
- `BuiltInFigures` (:character:profile): Nika (26) und Mitsy (23) als fertige Datensätze. Das Alter steht als Feld und nicht nur im Text.
- Anlegen: Unter Charaktere tippst du auf „＋“ und dann auf „Mitgeliefert: …“. Jede Figur wird als **neue** Figur angelegt. Bestehende Figuren bleiben unverändert. Du kannst eine Figur auch mehrmals anlegen.
- Beide nutzen den Chat-Einstieg: Intro auf der Profilseite, Startszene und erste Nachricht.
- Ein Bild ist nicht hinterlegt. Es erscheint der normale Platzhalter, und du kannst ein eigenes Bild wählen.

## Nika
- Sie ist selbstbewusst, neugierig, hat trockenen Humor und erzählt auch von sich.
- Ihr Einstieg ist die Kaffee-Einladung.
- Romantik gibt es nicht automatisch, sie wird nur über das Beziehungssystem möglich.
- Der Erwachsenenbereich ist anfangs aus. Er braucht wie bei jeder Figur eine passende Rolle und die eigene Freigabe.

## Mitsy (entschärfte Fassung)
- Sie ist humorvoll, herzlich und unsicher, aber nicht hilflos.
- Ihre Eigenschaften sind „humorvoll“, „selbstkritisch“, „sensibel“ und „ehrlich“.
- Was bewusst fehlt:
  - kein Schulbezug
  - kein Tag „Korruption“
  - keine Bilder aus den Screenshots
- Ihr Startfoto ist nur ein gekennzeichneter Platzhalter in der Startszene („📷 Angehängt: ein normales Selfie (Platzhalter, kein Bild hinterlegt)“). Bildanhänge an Nachrichten gibt es in VERA noch nicht.
- **Fest „nur Freundschaft“** (`CharacterSettings.friendshipOnly`):
  - Der Schutz liegt als reservierter Schlüssel `_schutz.nur_freundschaft` in `character_traits`. Dafür braucht es keine Migration. Der Schlüssel steht nicht im Katalog und erscheint nicht im Editor.
  - `CharacterSettingsRepository.save` behält den Schutz immer, sobald er einmal gesetzt ist. Speichern im Editor, Vorlagen, Wiederherstellen alter Versionen und Duplizieren heben ihn nie auf.
  - `FigureSwitches.romance` gibt `false` zurück. Damit sind auch `intimacy()` im Chat, die Vorschau, der Compiler und die Einstiegs-Hinweise ohne Romantik.
  - `RoleStore.gate` gibt immer `romanceAllowed = false` und `adultAllowed = false` zurück, mit dem Grund `FRIENDSHIP_ONLY`. Das gilt auch, wenn die Rolle Romantik erlauben würde. Der Erwachsenenbereich zeigt dann nur einen Hinweis.
  - Der Export trägt `friendshipOnly`, der Import übernimmt es. Nur wer die Exportdatei von Hand bearbeitet, könnte den Schutz entfernen.
- Tests: `core/memory/src/test/.../BuiltInFiguresTest.kt` prüft Alter, Katalogwerte, das Fehlen von Schul- und Familienwörtern sowie den Schutz nach Speichern, Rolle, Duplikat, Wiederherstellen und Export.
