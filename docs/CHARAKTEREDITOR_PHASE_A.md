# Charakter-Voreinstellungen 2.0 – Phase A: Bestandsaufnahme, Gap-Analyse, Navigation

Stand: 2026-12-09 · Auftrag: `docs/briefs/VERA_Charakter_Voreinstellungen_Entwicklungsauftrag.md` · Geprüft: `main` (Schema v4) und PR #3 (Schema v6, noch nicht gemergt).

**Status:** Phase A abgeschlossen; Vorschläge von Patrick am 2026-12-09 freigegeben („Ja, wie vorgeschlagen“). Phase B umgesetzt, siehe ADR-037. Abweichung: Kontextbudget 400 statt 300 Token, weil schon die Vorlagen allein knapp 300 brauchen.

---

## 1. Kurzfassung

- Der heutige Editor ist **eine** lange Seite mit Bild, Name, Alter, einem Freitext „Persönlichkeit und Art“, Anrede, dem Steckbrief (5 Felder, aus PR #3) und der Beziehungsstufe. Das ist eine gute Grundlage, aber fast alles Verhalten steckt im **einen Freitextfeld**.
- Von den 15 Kategorien des Auftrags sind **2 teilweise da** (Steckbrief/Interessen, Rollenspielformat), **3 als globale Einstellung da, aber nicht pro Figur** (Romantik, Grenzen, Initiative), der Rest **fehlt**.
- Es gibt **echte Widersprüche** zwischen dem Auftrag und dem, was heute fest im Programm steht: Die App schreibt **jeder** Figur vor, warm, locker und humorvoll zu sein, höchstens ein Emoji und höchstens eine Frage zu verwenden. Auch die Texte der 12 Beziehungsstufen legen Gefühle fest („manchmal verlegen“, „aufgeregt“). Eine schüchterne oder eine sachliche Figur ließe sich so nicht sauber einstellen. Das muss der neue **CharacterProfileCompiler** ordnen.
- Gut getrennt ist schon die **Tagesstimmung** (eigene Tabelle `character_mood`): Sie überschreibt die Persönlichkeit nicht. Die Abnahmeregel „Stimmung ändert keine Persönlichkeit“ ist damit strukturell bereits erfüllt.
- Vorschlag für die Bedienung: statt 17 Menüpunkten **7 Seiten** mit aufklappbaren Bereichen (Abschnitt 5).

---

## 2. Was es heute gibt (Bestandsaufnahme)

### 2.1 Charaktereditor (`app/.../settings/CharacterEditScreen.kt`)

| Feld | Speicherort | Geht in den Prompt? |
|---|---|---|
| Bild (Hauptbild) | Datei + `characters.avatar_file` | nein |
| 6 Ausdrucksbilder (Lächeln, Verliebt, Verspielt, Nachdenklich, Traurig, Begeistert) | Dateien je Figur | nein (Bild wechselt nach Stimmung) |
| Name | `characters.name` | ja |
| Alter (≥ 18, in Oberfläche **und** Datenbank erzwungen) | `characters.age` | ja |
| „Persönlichkeit und Art“ (Freitext) | `characters.description` | ja, wörtlich |
| Anrede des Nutzers | `characters.user_address` | ja |
| Steckbrief: Aussehen, Herkunft/Wohnort, Beruf, Hobbys, „Wie ihr euch kennt“ (je max. 300 Zeichen) | `characters` Spalten (Schema v5, PR #3) | ja, als kurzer Block |
| Beziehung: Fortschritt ansehen, Stufe direkt wählen | `relationship_state` | ja (Stufentext) |
| Löschen (mit Gedächtnis) | – | – |

Es gibt **keine** Vorlagen, keine Kategorien, keine Suche, kein Duplizieren, keinen Export/Import einzelner Figuren, keine Versionen, keine Vorschau. „Speichern“ ist ein klarer Knopf; ungespeicherte Änderungen gehen beim „Zurück“ ohne Rückfrage verloren.

### 2.2 Weitere Bausteine, die den Charakter beeinflussen

| Baustein | Ort | Pro Figur? | Wirkung |
|---|---|---|---|
| Feste Stilregeln (menschlich, warm, locker, Humor, max. 1 Emoji, max. 1 Frage, kurze Antworten bei kurzen Nachrichten, keine Listen) | `PromptBuilder.systemPrompt` | **nein, für alle gleich** | sehr stark |
| Ehrlichkeit „fiktive KI-Begleiterin, gibt sich nicht als Mensch aus“, Name nie ändern | `PromptBuilder` | nein (soll so bleiben) | Sicherheitsregel |
| Rollenspielformat `*Handlung*`, `((Gedanken))`, Nutzer nicht steuern (ADR-023) | `PromptBuilder` | nein | fest |
| Gesprächsart Alltag / Begleiterin / Rollenspiel + Szene | Gespräch | je Gespräch | mittel |
| Tagesstimmung (8 Stimmungen, zufällig je Tag, gekränkt/vermisst vorübergehend) | `relationship/state/Mood.kt`, Tabelle `character_mood` | ja | Ton des Tages |
| Beziehung, 12 Stufen mit Tontext und Erlebnisideen | `Relationship.kt` (PR #3) | ja | stark, legt auch Gefühle fest |
| Gelernter Stil aus 👍/👎 | `StyleRepository`, Tabelle `style_feedback` | ja | Hinweise im Prompt |
| Gedächtnis (Fakten über den Nutzer, Fiktion getrennt markiert) | `MemoryRepository` | ja | Fakten |
| Tagebuch | `DiaryRepository` | ja | Rückblicke |
| Romantik erlaubt, Intimmodus erlaubt, ausgeschlossene Themen | `IntimacyPrefs` (SharedPreferences) | **nein, global** | Freigaben |
| 18+-Sperre per Fingerabdruck, Charakter darf beginnen (ADR-031) | `AdultLock`, `ModeInstructions` | nein | Freigabe |
| Meldet sich selbst (morgens/abends) | `Proactive` | **nein, global** | Benachrichtigung |
| Stimme (Supertonic, 5 Frauenstimmen) | `VoiceManager` | **nein, global** | Klang |

### 2.3 Was in den Planungsdokumenten steht, aber nie gebaut wurde

`CONVERSATION_AND_CHARACTERS.md` §1 und §5 (Phase 1) planen ein versioniertes, als JSON exportierbares `CharacterProfile` mit Persönlichkeitsreglern 0–1 (Humor, Verspieltheit, Selbstbewusstsein, Gesprächigkeit, Empathie, Romantik, Initiative), Interessen, Lieblingsthemen, Begrüßung, Stimme pro Figur, einem `MoodStyle` pro Figur und einem begrenzten, protokollierten `PersonalityState` (±0,1 je Merkmal). `PromptBuilder.CharacterBrief` ist ausdrücklich als „Phase-2-Minimalversion, später durch das volle Profil ersetzt“ markiert. **Der neue Auftrag ersetzt diese Planung und geht weiter** (Regler nur wo sinnvoll, sonst Verhaltensprofile). Die alten Regler-Pläne sollten in Phase B als überholt markiert werden, damit es nicht zwei Konzepte gibt.

---

## 3. Gap-Analyse je Kategorie

Legende: ✅ vorhanden · 🟡 teilweise · ❌ fehlt · ⚠️ widersprüchlich mit heutigem Code

| # | Kategorie | Stand | Was es heute gibt | Was fehlt / was stört |
|---|---|---|---|---|
| 1 | Grundtyp / Vorlagen | ❌ | nur Freitext; VERA-Standardtext im Code | Vorlagenauswahl, Kombinierbarkeit, Startwerte |
| 2 | Persönlichkeitseigenschaften | 🟡 ⚠️ | alles im Freitext | Gruppen (sozial, Charakter, Denkstil); **feste Regel „warm, locker, mit Humor“ gilt für jede Figur** |
| 3 | Kommunikationsstil | ⚠️ | fest: max. 1 Emoji, max. 1 Frage, Länge passt sich an | pro Figur einstellbar machen; heute Programmregel für alle |
| 4 | Gefühlsausdruck | 🟡 | Tagesstimmung + Ausdrucksbilder | Intensität, Umgang mit Gefühlen; Stufentexte legen Gefühle fest (⚠️) |
| 5 | Nähe und Vertrauen | 🟡 | Beziehungsstufen mit Tempo-Logik (für alle gleich) | Tempo des Vertrauensaufbaus, Freiraum, Art der Zuneigung **pro Figur** |
| 6 | Romantik | 🟡 | global an/aus; Stufen ab „Es knistert“ | **Stil** (schüchtern, verspielt, poetisch …), Flirtintensität, Tempo pro Figur |
| 7 | Humor | ⚠️ | fest „mit Humor“ für alle | Humorart, Häufigkeit, Tabuthemen für Humor |
| 8 | Konfliktverhalten | 🟡 | „gekränkt“ bei Beleidigung, heilt bei Entschuldigung; Stufe 6: „ehrlich, auch wenn es unbequem ist“ | Konfliktstil pro Figur, Versöhnungstempo, Umgang mit Kritik |
| 9 | Eigenständigkeit | 🟡 ⚠️ | fest „eigene Meinung, erzähl von dir“; ADR-031 Initiative nur für Nähe | Meinungsstärke, Vorschläge, Widerspruch, eigene Ziele pro Figur |
| 10 | Interessen, Vorlieben, Abneigungen | 🟡 | Steckbrief-Freitext „Hobbys“ | Mehrfachauswahl, Lieblingsdinge, Abneigungen |
| 11 | Gewohnheiten | ❌ | – | Morgenmensch, Tee/Kaffee, Eigenheiten; sparsam einsetzen |
| 12 | Werte | ❌ | – | Werte mit Priorität |
| 13 | Grenzen | 🟡 | global: ausgeschlossene Themen, Stopp, Pause, Zurück zu normal | pro Figur, „nur vorsichtig“-Themen, unerwünschte Verhaltensweisen |
| 14 | 18+-Präferenzen (geschützt) | ❌ (gewollt) | Freigabe, Fingerabdruck, Consent-Logik vorhanden | eigener geschützter Bereich (siehe Empfehlung 6.4) |
| 15 | Rollenspielstil | 🟡 | Format fest (ADR-023), Szene je Gespräch, Nutzer nicht steuern | Ich/dritte Person, Dialog vs. Beschreibung, Länge, Tempo, Ton |
| – | Wenn-Dann-Regeln (Auftrag §5) | ❌ | – | ganz neu |
| – | Vorschau (§6.1) | ❌ | – | ganz neu; darf nichts speichern |
| – | Duplizieren, Export/Import, Versionen (§6) | ❌ | nur Gesamtsicherung `.vera` | pro Figur |
| – | Konfliktmeldungen im Editor (§8.1) | ❌ | – | ganz neu |
| – | Mood ändert keine Persönlichkeit (§2.1 C) | ✅ | eigene Tabelle, eigener Prompt-Baustein | – |
| – | Figuren strikt getrennt (§10 F10) | ✅ | jede Tabelle hat `character_id`, Löschen kaskadiert | – |
| – | Mindestalter 18 | ✅ | Oberfläche + Datenbank-CHECK | Alter ist noch freiwillig; ohne Alter bleibt 18+ gesperrt (passt) |
| – | Kein Netzwerk | ✅ | App ohne INTERNET-Berechtigung | – |

### 3.1 Bestehende Felder → neue Kategorien

| Heutiges Feld | Kommt in |
|---|---|
| Name, Alter, Bild | Übersicht |
| Ausdrucksbilder | Übersicht → „Bilder“ |
| „Persönlichkeit und Art“ (Freitext) | bleibt als **„Eigene Worte“** in „Wer sie ist“; Vorlagen und Auswahlen ergänzen ihn, ersetzen ihn nicht |
| Anrede | „Wie sie spricht“ |
| Aussehen, Herkunft, Beruf | „Ihr Leben“ → Steckbrief |
| Hobbys | „Ihr Leben“ → Interessen (Freitext bleibt, Mehrfachauswahl kommt dazu) |
| Wie ihr euch kennt | „Ihr und sie“ |
| Beziehungsstufe | „Ihr und sie“ |
| Romantik erlaubt / Intimmodus erlaubt / ausgeschlossene Themen | bleiben **global als Obergrenze** unter „Nähe und Intimmodus“; pro Figur kann nur strenger, nie lockerer eingestellt werden |

---

## 4. Widersprüche und Doppelungen, die Phase B/D lösen muss

1. **Feste Stilregeln gegen Figurenstil.** `PromptBuilder` schreibt jeder Figur „warm, locker, Humor, eigene Meinung“, „max. 1 Emoji“, „max. 1 Frage“ vor. Vorschlag: aufteilen in
   - **feste Regeln** (bleiben immer): menschlich statt Maschine, keine Assistenten-Floskeln, keine Listen, Ehrlichkeit über KI, nie Modellname, Deutsch, nichts Falsches behaupten, Nutzer im Rollenspiel nicht steuern;
   - **Standardwerte**, die eine Figur überschreiben darf: Wärme, Humor, Emoji-Zahl, Fragen pro Antwort, Antwortlänge, Meinungsstärke.
   Ohne Einstellung verhält sich jede Figur genau wie heute (keine Verschlechterung für vorhandene Figuren).
2. **Beziehungsstufen legen Gefühle fest.** Texte wie „manchmal etwas verlegen“ (Es knistert), „aufgeregt“ (Verliebt), „manchmal noch unsicher“ (Frisch zusammen) passen nicht zu einer selbstbewussten Figur. Der Compiler sollte die Stufe als **Nähe** übergeben und den **Ausdruck** aus Persönlichkeit + Romantikstil ableiten. Das berührt `Relationship.kt` aus PR #3; deshalb erst nach dessen Merge, abgestimmt mit dem Beziehungs-Thread (Auftrag Beziehungssystem 2.0 §5 verlangt dasselbe: „Beziehung darf Persönlichkeit nicht überschreiben“).
3. **Stufentexte reden vom Nutzer als „ihn“.** Kein Fehler für Patrick, aber die Anrede sollte aus den Profildaten kommen statt fest im Text stehen. Kleiner Punkt, wird beim Umbau mit erledigt.
4. **Tagesstimmung ist für alle Figuren gleich verteilt.** Eine ruhige, ernste Figur hat genauso oft „verspielte“ Tage wie eine lebhafte. Vorschlag: Die Gewichte leiten sich aus Grundtyp/Gefühlsausdruck ab. Die Stimmung bleibt getrennt gespeichert.
5. **Gelernter Stil (👍/👎) kann zur schleichenden Persönlichkeitsänderung werden.** Nach Auftrag §5 steht er unter den ausdrücklichen Einstellungen. Vorschlag: Er darf nur Form betreffen (Länge, Fragen, Wärme), nie Werte oder Grenzen, und eine ausdrückliche Einstellung gewinnt immer.
6. **„Hobbys“ doppelt.** Steckbrief-Hobbys und neue Kategorie Interessen: zusammenlegen; der Freitext bleibt erhalten.
7. **Initiative an zwei Stellen.** „Meldet sich selbst“ ist global, ADR-031 regelt nur Nähe-Initiative, der neue Auftrag will Gesprächsinitiative pro Figur. Vorschlag: Häufigkeit (Benachrichtigungen) bleibt global, **Art der Initiative im Gespräch** wird pro Figur.
8. **Alte Planung (Regler 0–1) und neuer Auftrag** beschreiben dasselbe unterschiedlich. Nur ein Modell bauen (das neue), alte Planung als überholt markieren.

---

## 5. Vorschlag: Kategorienavigation

Der Auftrag nennt 17 Menüpunkte. Auf dem Handy ist das eine lange Liste, in der man sich verliert. Vorschlag: **7 Seiten**, jede mit aufklappbaren Bereichen. Alles bleibt freiwillig; Pflicht ist nur der Name.

```
Profil von <Name>
├─ 1 Übersicht
│    Bild + Ausdrucksbilder · Name · Alter
│    Vorlage wählen / „auf Vorlage zurücksetzen“
│    Fortschrittsanzeige (z. B. „5 von 7 Bereichen eingestellt“, ohne Pflicht)
│    Hinweise auf Widersprüche („Ehrlich“ ↔ Regel „stimmt immer zu“)
│    Knöpfe: Vorschau testen · Duplizieren · Exportieren · Frühere Version
├─ 2 Wer sie ist
│    Grundtyp (bis zu 2 kombinierbar) · Soziale Art · Eigenschaften
│    Denk- und Entscheidungsstil · Werte · „Eigene Worte“ (heutiger Freitext)
├─ 3 Wie sie spricht
│    Gesprächsverhalten · Sprachstil (Länge, Emojis, Bildhaftigkeit)
│    Humor · Gefühlsausdruck · Eigenständigkeit und Initiative · Anrede
├─ 4 Ihr Leben
│    Steckbrief (Aussehen, Herkunft, Beruf) · Interessen
│    Lieblingsdinge · Abneigungen · Gewohnheiten und Alltag
├─ 5 Ihr und sie
│    Wie ihr euch kennt · Beziehungsstufe (heutiger Bereich)
│    Nähe und Vertrauen · Konflikte und Versöhnung
│    Romantik (nur sichtbar, wenn Romantik global erlaubt ist)
├─ 6 Regeln und Grenzen
│    Eigene Wenn-Dann-Regeln · Grenzen und vorsichtige Themen
│    Rollenspielstil (Perspektive, Länge, Tempo, Ton)
└─ 7 Geschützt (18+)
     nur sichtbar, wenn Intimmodus erlaubt + per Fingerabdruck entsperrt
```

Bedienelemente nach Auftrag §2: Auswahlchips für Typen und Interessen, drei- bis fünfstufige Auswahl statt Zahlenregler („selten / gelegentlich / häufig“), Regler nur für echte Gegensatzpaare (z. B. „hört zu ↔ erzählt“), kurzer Erklärtext unter jedem Bereich, Suche oben auf der Profilseite. Speichern bleibt ein klarer Knopf; beim Verlassen mit ungespeicherten Änderungen fragt die App „Speichern / Verwerfen“.

---

## 6. Ausblick auf Phase B bis D (nur Vorschlag, noch nichts gebaut)

### 6.1 Datenmodell – schlanker als im Auftrag

Der Auftrag schlägt 6 neue Tabellen vor. Vorschlag: **3 Tabellen**, Vorlagen als Datei in der App statt in der Datenbank:

| Tabelle | Inhalt |
|---|---|
| `character_traits` | `character_id, category, key, value, intensity, source (PRESET/USER), enabled, updated_at` – deckt Eigenschaften, Kommunikation, Humor, Vorlieben, Gewohnheiten, Werte und figurenbezogene Grenzen ab (Auftrag: `trait_values`, `preferences`, `boundaries`) |
| `character_rules` | Wenn-Dann-Regeln: `rule_id, character_id, trigger, behavior, frequency, priority, exceptions, source, enabled` |
| `character_versions` | gespeicherte Stände als JSON (letzte 10) für „Frühere Version wiederherstellen“ |

Die Tabelle `characters` bleibt (Name, Alter, Bild, Steckbrief). 18+-Präferenzen kommen – wenn überhaupt – in eine **eigene** Tabelle, die nicht im normalen Export landet. Migration wird Schema **v7** und baut auf v6 aus PR #3 auf; Phase B startet deshalb **erst nach dem Merge von PR #3**.

Export/Import: eine `.vera-figur`-Datei (JSON) pro Figur, ohne Gedächtnis und ohne 18+-Bereich (wie im Phase-1-Plan), beim Import klemmen/prüfen, nie still überschreiben.

### 6.2 CharacterProfileCompiler und Kontextbudget

Heute sind allein die festen Regeln im Systemprompt etwa 2.300 Zeichen ≈ 800 Token (Schätzer der App, nicht am Gerät gemessen), dazu kommen Beziehung, Stimmung und Gedächtnis, bei Kontext 4096 bzw. 8192. Vorschlag: Der kompilierte Charakterblock bekommt ein festes Budget von **höchstens ca. 300 Token**; Interessen, Vorlieben und Gewohnheiten kommen nur hinein, wenn das Gespräch sie berührt (wie heute beim Gedächtnis). Prioritätenfolge genau wie im Auftrag §5 (Sicherheit/Consent > Grenzen > Nutzereinstellungen > Persönlichkeit > Stimmung > Modellideen). Der Compiler ist reine Kotlin-Logik ohne Android und lässt sich mit Unit-Tests in der Cloud prüfen.

### 6.3 Vorschau

Nutzt das geladene Modell mit dem kompilierten Profil, aber ohne Gedächtnis-Speicherung, ohne Beziehungs- und Stimmungsänderung, deutlich als „Testvorschau“ markiert. Eine Antwort dauert auf dem OPPO etwa so lange wie im Chat (gemessen 0,3 s bis zum ersten Wort, 37–46 Token/s mit MTP).

### 6.4 Empfehlungen zu offenen Punkten

1. **Navigation:** 7 Seiten wie in Abschnitt 5 (statt 17 Punkte).
2. **Feste Stilregeln** aufteilen in „immer“ und „Standard, pro Figur änderbar“ (Abschnitt 4 Punkt 1). Vorhandene Figuren verhalten sich ohne neue Einstellung wie bisher.
3. **Romantik und Grenzen:** global bleibt die Obergrenze, pro Figur nur strenger.
4. **18+-Bereich (Kategorie 14):** in Phase B nur die Architektur vorsehen (eigene Tabelle, eigene Löschung, nicht im Export), die Oberfläche zuletzt bauen.
5. **Vorlagen:** die 10 Vorlagen aus dem Auftrag, plus „VERA“ als heutiger Standard. Alle Frauenfiguren, passend zu den Stimmen.
6. **Reihenfolge:** B (Datenmodell, Vorlagen, Export) → D (Compiler, Regeln) → C (Oberfläche) → E (Vorschau). Compiler vor Oberfläche, weil er die Widersprüche aus Abschnitt 4 sofort löst und in der Cloud testbar ist.

---

## 7. Machbarkeit auf dem OPPO (16 GB)

- Speicher und Rechenzeit: Der Editor selbst kostet praktisch nichts. Kritisch ist nur die Prompt-Länge; mit dem Budget aus 6.2 bleibt die Zeit bis zum ersten Wort im heutigen Bereich. Messung auf dem Gerät erst in Phase F.
- Gemma 4 E4B hält sich laut Benchmark an kurze, klare Stilregeln (13/13). Lange Eigenschaftslisten befolgt ein 4B-Modell erfahrungsgemäß schlechter; deshalb Verdichtung im Compiler statt Rohtext. Ob das reicht, zeigen die 30 Testdialoge in Phase F.
- Alles bleibt offline; keine neuen Bibliotheken nötig.
