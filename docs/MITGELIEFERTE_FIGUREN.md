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

## Livia Rinaldi
- Siehe `docs/LIVIA_PLAN.md`.

## Yui (23, WG-Mitbewohnerin)
- Auftrag: `docs/briefs/VERA_Charakter_Yui_Extroverted_Roommate_Claude.md`.
- **Prüfung:**
  - Die Vorlage nennt kein Alter. Der Auftrag legt 23 fest, Studentin an einer Hochschule.
  - Kein Schul-, Minderjährigen- oder Familienbezug.
  - Keine fremden Bilder, nur der Platzhalter.
  - Ergebnis: Sie darf gebaut werden, mit fester Sperre.
- **Fest ohne Erwachsenenbereich** (`CharacterSettings.adultLocked`, Schlüssel `_schutz.kein_erwachsenenbereich`):
  - Die Regeln sind dieselben wie bei Mitsy: nie entfernbar, und die Sperre bleibt beim Duplizieren, Wiederherstellen und Export erhalten.
  - `RoleStore.gate` liefert `adultAllowed = false` mit dem Grund `ADULT_LOCKED`.
  - Im Chat schaltet `ChatViewModel.intimacy()` `adultIntimateEnabled` für sie ab.
  - Romantik bleibt über das Beziehungssystem möglich, weil die Rolle „Mitbewohnerin“ das erlaubt.
- **Naivität erwachsen geschrieben:** Sie versteht Ironie manchmal erst spät. Sie entscheidet aber selbst, setzt Grenzen und braucht auch mal Abstand.
- **Bewusst weggelassen:**
  - „unschuldig“
  - Plüschtiere in der Startszene (im Profil bleibt nur „ein paar Plüschtiere im Regal“)
  - Sterne und Flammen als erfundene Bewertungen
- **Rolle beim Anlegen:** „WG-Mitbewohnerin seit einem Monat“ (`role.mitbewohner`). Die Vorgeschichte „seit einem Monat WG“ steht im Profil.
- Der Wortfilter des Rollensystems schlägt auch bei verneinten Wörtern an. Ein Satz wie „nicht kindlich“ würde die Figur sperren. Der Test prüft deshalb alle Texte der mitgelieferten Figuren.

## Lena (29), Mara (34) und Daniel (36)
- Auftrag: `docs/briefs/VERA_Drei_Charaktere_Lena_Mara_Daniel_Auftrag.md`, Texte nach `docs/reports/VERA_DREI_FIGUREN_PAKET1_KONZEPT.md`.
- **Lena**:
  - Rolle „langjährige Bekannte“ (`role.bekannte`).
  - Romantik langsam, sie wartet ab. Gefühle entstehen nur über das Beziehungssystem (Vorschlag einer Beziehungsart). Ein Nein bringt 7 Tage Ruhe.
- **Mara**:
  - Rolle „Nachbarin von nebenan“ (`role.nachbar_nebenan`), drei Einstiege zufällig (Paket, Treppenhaus, Gefallen).
  - Lebt mit Daniel zusammen. Wie es ausgeht, ist offen.
- **Daniel**:
  - Rolle „Nachbar von nebenan“, `identitaet.geschlecht = maennlich`.
  - Keine erste Nachricht (`einstieg.nachricht_an = aus`), nur eine Startszene.
  - `melden.aktiv = aus`, `romantik.figur = aus` (änderbar, kein fester Schutz). Kein Vorlesen (`FigureSwitches.voice`).
- **Paar:**
  - `BuiltInSetup.installPair` legt beide an und setzt die Kanten Mara → Daniel und Daniel → Mara (`role.partnerin`, AKTIV, „seit sechs Jahren“).
  - Die Kante steht nur im Prompt, wenn der Name im Gespräch fällt (`RoleStore.promptLines`).
  - Export und Import enthalten keine Kante.
- **Wissen (Paket 3):**
  - `KnowledgeStore`: Weitergabe nur per Tipp, nur bestätigte Ereignisse, nur an verbundene Figuren.
  - Es entsteht eine Kopie (`wissen.<quelle>`, SHARED_FICTION, BASED_ON). Löschen der Quelle löscht sie mit.
  - Im eigenen Chat stehen höchstens 3 Punkte im Zugkontext.
  - In Treffen einer Figur mit Verbindung gibt es einen Nebenfigur-Block (`ScenarioPrompt.sideCharacterLines`, ≤ 480 Zeichen).
- **Tagesablauf:** `DayRhythm.line` mit Wochentag und Stunde, nur wenn `gewohnheit.routine` gesetzt ist.
- **Tests:** `DreiFigurenTest` (Anlegen, Paar, Trennung von Erinnerungen und Szenarien, Neustart, Export/Import, Figurenwechsel), `FigureGenderPromptTest`. `BuiltInFiguresTest` prüft alle Texte auf Alters-, Schul- und Familienwörter.

