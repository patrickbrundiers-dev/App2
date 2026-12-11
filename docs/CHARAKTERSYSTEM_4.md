# Charakter-System 4.0: Audit und Umsetzung

Auftrag: `docs/briefs/VERA_Charakter_System_4_0_Auftrag.md`.

## Arbeitsstand

- Das Audit lief gegen `main`. Der Auftrag nennt den alten Branch `claude/project-thread-rjbyqo` mit v7/v9, das ist veraltet.
- `main` stand bei 6d8a138 (build-247), dazu kam PR #24 („Über dich“). Schema v11, Build über GitHub Actions (`build.yml`).
- In der Cloud laufen nur die JVM-Module. Die App und das Lint laufen nur in der CI.

## Grenzen dieses Auftrags

Die festen Regeln gehen vor:

- **Mitsy** bleibt „nur Freundschaft“. Romantik und 18+ sind im Code gesperrt.
- **Yui** bleibt ohne Erwachsenenbereich.
- **Kein Testfall** zeigt Mitsy mit Flirt oder 18+. Für den Fall „falsche Nummer“ nutze ich Livia und eine neutrale Testfigur.
- **Ein Import hebt nie etwas an:** keine Zustimmung, kein 18+, keine Rolle. Eine Sperre aus der Datei wird übernommen. Eine Aktualisierung entfernt nie eine Sperre.
- **Keine intimen Texte** in Testdaten oder Berichten.

## Phase A: Audit

Legende: ✓ = im Code vorhanden und durch einen Test belegt. ◐ = teilweise. ✗ = fehlte.

| Bereich | Datei/Modul | Doku sagt | Code tatsächlich | Tests | Befund |
|---|---|---|---|---|---|
| Kategorien/Bereiche | `character/profile/Catalog.kt` | 15 Kategorien, 7 Seiten | 17 Kategorien, 24 Bereiche in 8 Gruppen (Zentrale 3.0, Chat-Einstieg, Rolle) | `everyCategoryHasExactlyOneArea…` | ✓, die Doku war veraltet |
| Vorlagen | `Presets.kt` | 11 | 11 | `elevenPresetsAllValid…` | ✓ |
| Persistenz | `core/memory/CharacterSettingsRepository.kt` | v7 | `character_traits`, Regeln und Versionen in v7, unverändert bis v11; Sperren als reservierte Schlüssel | `CharacterSettingsTest`, `BuiltInFiguresTest` | ✓ |
| Export/Import | `ProfileCodec.kt`, `Characters.kt` | vera-figur v1 | Import speicherte **ohne Vorschau**. Dateien über 256 KB wurden **still abgeschnitten**, dann kam „keine VERA-Figur“. Kein Aktualisieren. `settings.schema` und falsche Typen wurden nicht geprüft. | 3 Codec-Tests | ✗ → behoben in Paket 1 |
| JSON-Schema | `schemas/` | – | Nur `vera_response.v1`. Für vera-figur gab es keins. | – | ✗ → `schemas/vera_figur.v1.schema.json` |
| Compiler | `ProfileCompiler.kt` | Widerspruchsprüfung, Budget | Budget 400, Konflikte, Grenzen zuerst, Stabilitätszeile zuletzt | 12 Tests | ✓ |
| Wirkung im Prompt | `ChatViewModel` → `PromptBuilder` | – | Weg vorhanden. Kein Test prüfte, dass **jede** Einstellung im Systemprompt ankommt. | nur Emojis | ◐ → Paket 2 |
| Prompt-Reihenfolge | `PromptBuilder.systemPrompt` | §5.2 | Identität → Profil-Zeilen → feste Stil- und Ehrlichkeitsregeln → Anrede/Geschlecht → Gesprächsart/Szene → Modus → geschützter 18+-Block. Grenzen und Zustimmung entscheidet der App-Code (ConsentMachine, AdultPolicy, RoleGate), nicht der Prompt. | `PromptBuilderTest` | ✓. Sicherheit steht nicht als „Priorität 1“ im Text, sondern im Code. Das ist strenger als der Auftrag. |
| Trennung je Figur | Repos mit `character_id`, ON DELETE CASCADE | getrennt | ja; intime Erinnerungen in eigener Tabelle | `charactersAreStrictlySeparated…`, `AdultStoreTest` (allgemeiner Abruf ohne Intimes) | ✓ |
| Duplizieren | `duplicate()` | ohne Gedächtnis | ohne Gedächtnis, Verlauf, Beziehung, 18+; mit Sperren | `duplicateCopies…`, `BuiltInFiguresTest` | ✓ |
| Versionen | `versions()/restore()` | letzte 10 | ja | `versionsAreKeptAndRestorable` | ✓ |
| 18+ je Figur | `AdultStore`, `AdultSession`, `RoleStore.gate` | v9 | v11, getrennt, nie im Export | `AdultStoreTest`, `RoleStoreTest` | ✓ |
| Chat-Einstieg | `Opening.kt`, `ChatRepository.insertOpening` | – | vollständig (PR #20): einmal je neuem Gespräch, Varianten, KI-Modus mit festem Ersatz | `OpeningTest`, `OpeningStoreTest` | ✓ |
| Nutzer-Persona | – | – | Es fehlte eine globale Angabe zum Nutzer. Die Figur riet sein Geschlecht (Gerätebefund build-247). | – | ✗ → PR #24 „Über dich“ |
| Export-Hinweis | `CharacterEditScreen` | „Nutzer sieht, was enthalten ist“ | Text: „ohne Gedächtnis, Verlauf und Bilder“ | – | ✓ |
| Doku | README/CHANGELOG | – | Im CHANGELOG fehlten Chat-Einstieg und mitgelieferte Figuren | – | → nachgetragen |

## Umgesetzt

### Paket 1: Import (Datenintegrität)

- `ProfileCodec.decode` prüft jetzt:
  - leere Datei
  - zu groß (> 256 KB): wird abgewiesen statt abgeschnitten
  - beschädigt oder abgeschnitten, getrennt von „kein VERA-Format“
  - Version < 1 oder > 1
  - `settings.schema` neuer als die App
  - Name ist kein Text
  - falscher Typ in optionalen Feldern: Hinweis statt Abbruch
  - unlesbare `values`/`rules`
  - doppelte Schlüssel: der letzte Wert gilt, mit Hinweis
- Unbekannte Schlüssel werden weiterhin ignoriert und gemeldet. Werte werden auf erlaubte Optionen geklemmt. Ein Alter unter 18 wird abgelehnt.
- **Vorschau vor dem Speichern** (`ImportPreview`). Sie zeigt:
  - Name, Alter, Kurzbeschreibung, Steckbrief
  - Zahl der Eigenschaften und Regeln, Chat-Einstieg
  - Status „Romantik und 18+“
  - Hinweise und die Widersprüche, die der Compiler auflöst
- **Konfliktfall gleicher Name:** Du wählst „Als neue Figur“ oder „Ersetzen“. Stilles Überschreiben gibt es nie.
- **Ersetzen** (`CharacterSettingsRepository.replaceFrom`) läuft in einer Transaktion:
  - Der alte Stand wird vorher als Version „Vor Import“ abgelegt.
  - Bild, Verlauf, Gedächtnis, Beziehung, Rolle und 18+-Bereich bleiben unberührt.
  - Sperren bleiben, auch wenn die Datei keine hat.
- Ein Fehler ändert nichts: Gespeichert wird erst nach der Bestätigung, und dann in einer Transaktion.
- `schemas/vera_figur.v1.schema.json` und Testdateien in `tests/fixtures/figuren/`:
  - Livia „falsche Nummer“
  - neutrale Testfigur mit Umlauten, Emoji, doppeltem und unbekanntem Schlüssel

### Paket 2: Wirkung im Prompt

- `ai/prompt/…/ProfileEffectTest` geht für **jede testbare Einstellung aller Bereiche** den Weg der App: Compiler → `characterLines`/`characterStyle` → `PromptBuilder.systemPrompt`.
- Ergebnis: Jede Variante, also „ohne“ und jede Option oder Stufe, ergibt einen anderen Systemprompt.
- Einzige Ausnahme ist „Kreativität“. Sie wirkt über die Temperatur und wird dort geprüft.
- Zusätzlich wird geprüft, dass die kompilierten Zeilen wörtlich im Prompt stehen.

### Paket 3: Roundtrip und Trennung

- `core/memory/…/ImportRoundTripTest` prüft den Weg Figur → Export → Import → neue Figur:
  - Profilfelder, Einstellungen, Regeln und Compiler-Ausgabe sind gleich.
  - Verlauf und Gedächtnis werden nicht kopiert.
- Ein Import mit fremden Feldern wie `adult` oder `consent` setzt weder 18+ noch eine Zustimmung, und ohne Rolle bleibt 18+ gesperrt.
- Ein fehlgeschlagenes Aktualisieren legt nichts an.

## Testergebnis (Cloud, JVM)

- `:character:profile`, `:core:memory` (mit `ImportRoundTripTest` und `BuiltInFiguresTest`), `:ai:prompt` (mit `ProfileEffectTest`) und `:relationship:consent` sind alle grün.
- Der Android-Build und das Lint laufen in der CI des PR.

## Offen, nur am Gerät (OPPO) prüfbar

1. Import-Dialog:
   - Vorschau lesbar?
   - Wirken „Ersetzen“ und „Als neue Figur“ richtig?
   - Erscheint eine zu große oder kaputte Datei als verständlicher Fehler?
2. Neustart nach dem Import: Ist die Figur vollständig da, und kommt der Chat-Einstieg einmal?
3. Laufzeit des Compilers und Promptgröße auf dem Gerät. In der Cloud ist der Test mit vielen Figuren schnell (`manyCharactersStayFast`). Gerätewerte erfinde ich nicht.
4. Screenshots der Profilseite und der Import-Vorschau. Die kann ich in der Cloud ohne Android-SDK nicht erzeugen.

## Nicht umgesetzt (bewusst)

- Eine Charakter-ID im Export. IDs bleiben gerätelokal, also gibt es den Konflikt „gleiche ID“ nicht. Nur der gleiche Name zählt.
- Mitsy als Flirt-Fixture: Das widerspricht der festen Sperre.
