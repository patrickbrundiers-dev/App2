# Charakter-Zentrale 3.0 – Phase A: Audit, UI-Entwurf, Datenmodell, Plan

Stand: 2026-12-09 · Auftrag: `docs/briefs/VERA_Charakter_Zentrale_3_0_Auftrag.md` · Grundlage: `docs/CHARAKTEREDITOR_PHASE_A.md` (Charaktereditor 2.0), ADR-038.
Geprüft: `main` plus Branch `claude/project-thread-wpuftj` (PR #4) und die Absprachen mit den Threads Beziehungssystem 2.0 (PR #5) und Erwachsenenbereich (PR #6).

**Status (aktualisiert 2026-12-09 abends): freigegeben und gebaut.** Übersicht mit 8 Gruppen (PR #4), Schritte 3 bis 8 (PR #9), Steckbrief und Zeitsprünge (PR danach). Auf dem OPPO bestätigt: Vorlagen ändern die Antworten (build-131). Offen: Erwachsenen-Karte (wartet auf PR #6), Rollenspiel an/aus je Figur (Navigation 2.0), Outfit-Bilder, Gerätetests von Stimme je Figur, Schaltern und Vorschau. Einzelheiten in ADR-038. Der Text unten ist der ursprüngliche Bericht.

---

## 1. Kurzfassung

- Der Auftrag 3.0 baut auf 2.0 auf. 2.0 deckt die **Verhaltens-Kategorien** ab (Persönlichkeit, Kommunikation, Gefühle, Humor, Konflikte, Werte, Regeln …). 3.0 ergänzt **technische und organisatorische Bereiche** je Figur: Aussehen, Stimme, Gedächtnis, KI-Verhalten, Benachrichtigungen, Vorschau, Datenverwaltung.
- **Was schon steht (PR #4, noch nicht gemergt):** Datenmodell v7 (Eigenschaften, Regeln, Versionen je Figur), 11 Vorlagen, Export/Import, Duplizieren, Versionen, Profil-Compiler mit Konfliktprüfung, Editor mit 7 Seiten, Wirkung im Chat. Der Editor entstand vor dem neuen Auftrag. **Er ist kein Umweg:** Alle Bausteine (Kategorie-Bereich, Bedienelemente, Hinweise, Regeleditor, Vorlagenwahl) werden in der Zentrale weiterverwendet; nur die Navigation ändert sich.
- Von 23 Fachbereichen (ohne „Übersicht“) sind **3 weitgehend vorhanden**, **14 teilweise**, **6 fehlen** (Tabelle Abschnitt 3).
- Wichtigster Umbau: Heute sind **Stimme, Benachrichtigungen und Modellwahl global** für alle Figuren. Der Auftrag will sie je Figur. Vorschlag: global bleibt Standard und Obergrenze, die Figur kann abweichen (Abschnitt 5).
- **Kein neues Tabellengeflecht nötig:** Die Tabelle `character_traits` aus v7 nimmt neue Bereiche als neue Schlüssel auf, ohne Migration. Neu wäre nur eine Tabelle für **eigene Vorlagen** (Abschnitt 6).
- UI-Vorschlag: Kopfzeile + Suche + **8 Gruppen** mit insgesamt 23 Kategorie-Karten, jede Kategorie eine eigene Unterseite (Abschnitt 4).

---

## 2. Was es heute gibt (Ergänzung zum 2.0-Audit)

| Baustein | Ort | Je Figur? | Bemerkung |
|---|---|---|---|
| Profil: Name, Alter ≥ 18, Bild, 6 Ausdrucksbilder, Freitext, Anrede, Steckbrief (5 Felder) | `CharacterEditScreen`, Tabelle `characters` | ja | Ausdrucksbilder wechseln nach Stimmung |
| Editor 2.0: 15 Kategorien, Regeln, Vorlagen, Versionen, Export/Import | PR #4: `:character:profile`, `CharacterEditorParts`, Schema v7 | ja | noch nicht auf dem Gerät getestet |
| Avatar | nur Bilder; Unity/3D verworfen (Patrick 2026-12-08) | ja | keine Posen, Gesten, Animationen |
| Stimme (Supertonic 3, 5 Frauenstimmen; Piper) | `VoiceManager`, SharedPreferences `vera_stimme` | **nein, global** | Tempo je Stimmung fest im Code (`VoiceMood`); keine Tonhöhe mehr (ADR-035) |
| Spracheingabe (Whisper) | `SpeechInput` | global | gehört nicht zur Figur |
| Gedächtnis: Fakten, Tagebuch, gelernter Stil, intime Erinnerungen getrennt | `MemoryScreen`, `MemoryRepository`, `DiaryRepository`, `StyleRepository` | ja | Einsehen, korrigieren, löschen vorhanden; keine Schalter (an/aus, Lernmodus) |
| Tagesstimmung | `MoodRules`, Tabelle `character_mood` | ja | Gewichte für alle Figuren gleich |
| Beziehung (12 Stufen) | `Relationship.kt`, Tabelle `relationship_state`; Umbau in PR #5 | ja | Startstufe wählbar; Entwicklung nicht abschaltbar |
| Romantik / Intimmodus / ausgeschlossene Themen | `IntimacyPrefs` | **global** | 18+-Bereich je Figur plant PR #6 |
| Benachrichtigungen (morgens/abends) | `Proactive`, `vera_melden` | **global** | schreibt im Namen der aktiven Figur |
| Modell, Kontext, Rechenweg | `ModelsScreen` | global | soll global bleiben |
| Sicherung (.vera) | `BackupManager` | global, enthält alle Figuren | – |
| Zugang zum Profil | Antippen des großen Bildes im Chat; ⚙ → „Profil von …“ | – | kein Zahnrad je Figur in der Figurenleiste |

---

## 3. Audit je Bereich

Legende: ✅ vorhanden · 🟡 teilweise · ❌ fehlt · ⚠️ fehlerhaft oder doppelt. „PR #4“ = gebaut, aber noch nicht gemergt.

| # | Bereich | Stand | Vorhanden (wo) | Fehlt / Problem | Abhängigkeit | Umsetzung (Vorschlag) | Reihe |
|---|---|---|---|---|---|---|---|
| 1 | Identität und Grundprofil | 🟡 | Name, Alter, Freitext, Herkunft/Wohnort, Beruf, „Wie ihr euch kennt“ | Spitznamen, Geburtstag, Pronomen der Figur, Ausbildung, Sprachen, Lebenssituation, Bezugspersonen, Ziele/Wünsche, **öffentliche vs. interne Beschreibung**, Tags | – | neue Text-Schlüssel `identitaet.*` in `Catalog`; Kurzbeschreibung als eigenes Feld (sichtbar), Freitext bleibt intern | 2 |
| 2 | Erscheinungsbild und Avatar | 🟡 | Hauptbild, 6 Ausdrucksbilder, Steckbrief-Text „Aussehen“ | 3D, Posen, Idle, Blick, Gesten, Animation: **nicht unterstützt** (Bild-Avatar) → als „nicht verfügbar“ zeigen. Outfits als zusätzliche Bilder möglich | Avatar-Entscheidung (nur Bild) | Seite bündelt Bild + Ausdrucksbilder + Aussehen-Text; optional „Outfit-Bilder“ später | 3 |
| 3 | Stimme und Sprache | 🟡 ⚠️ | Stimmenimport, 5 Frauenstimmen, Vorlesen, Probe-Sätze | **global statt je Figur**; Tempo nur je Stimmung; Lautstärke, Pausen nicht einstellbar; Tonhöhe bewusst entfernt (klang blechern); Lachen/Seufzen nur als Regieanweisung | `VoiceManager` | Schlüssel `stimme.id`, `stimme.tempo` (-2..2) je Figur, Rückfall globale Stimme; Probe-Satz in der Figur | 3 |
| 4 | Persönlichkeit | ✅ (PR #4) | Grundtyp, soziale Achsen, 16 Eigenschaften, Denkstil | 6 Eigenschaften aus 3.0 fehlen (optimistisch, tolerant, zuverlässig, kreativ, selbstkritisch, selbstbewusst) | – | im Katalog anhängen | 4 |
| 5 | Verhalten und Reaktionsmuster | 🟡 (PR #4) | Wenn-Dann-Regeln, Kritik, Konfliktmuster | feste Situationen (Lob, Unsicherheit, Geheimnisse, Überraschungen, Pausen …) als **Auswahl** statt nur Freitextregeln | Compiler | neue Kategorie `REACTIONS` mit je 2–4 Optionen pro Situation; Regeleditor bleibt | 4 |
| 6 | Kommunikation und Schreibstil | ✅ (PR #4) | 7 Achsen, Länge, Emojis, Rückfragen, Sprache, Formulierungen, Anrede | Spitznamen ja/nein, Absätze, Umgangs-/Standardsprache, Erklärniveau, Lieblingsredewendungen, **verbotene Wörter** | Antwort-Filter `HumanStyle` | Schlüssel ergänzen; verbotene Wörter zusätzlich im Nachfilter prüfen | 4 |
| 7 | Emotionen und Stimmung | 🟡 | Intensität, Umgang (PR #4); Tagesstimmung getrennt | Abklingdauer, Stimmungs-Gewichte je Figur (heute für alle gleich, Phase-A-2.0 §4 Punkt 4) | `MoodRules` | Gewichte aus Grundtyp/Intensität ableiten; Schalter „eigene Tagesstimmung“ an/aus | 5 |
| 8 | Interessen und Vorlieben | ✅ (PR #4) | 18 Interessen, 9 Lieblingsdinge, Abneigungen | – | – | – | – |
| 9 | Alltag und Gewohnheiten | ✅ (PR #4) | Rhythmus, Ordnung, Getränk, Routine, Eigenheiten | Rituale in der Beziehung | Beziehung 2.0 | Rituale gehören zu PR #5 | – |
| 10 | Werte | ✅ (PR #4) | 13 Werte, 2 Stufen | persönliche Ziele (→ Identität), Umgang mit Meinungen (→ Eigenständigkeit) | – | – | – |
| 11 | Beziehung, Nähe, Vertrauen | 🟡 | Nähe-Stil (PR #4), Stufe + Fortschritt, Startstufe | **Beziehungsentwicklung an/aus**, Grenzen der Entwicklung | PR #5 (Beziehung 2.0) | Schalter bei Beziehung 2.0 abstimmen; Seite zeigt beides, speichert getrennt | 6 |
| 12 | Romantik und Flirten | 🟡 ⚠️ | Stil, Flirt, Tempo, Initiative (PR #4); global an/aus | **Romantik nur global schaltbar**; romantische Themen / unerwünschte Themen je Figur | `IntimacyPrefs`, PR #6 | je Figur „Romantik für diese Figur“ (nur wenn global erlaubt) | 6 |
| 13 | Humor | ✅ (PR #4) | Art, Häufigkeit, Selbstironie, Necken, Tabus | Reaktion auf Witze des Nutzers | – | ein Schlüssel ergänzen | 4 |
| 14 | Konfliktverhalten | ✅ (PR #4) | Muster, Ansprache, Versöhnung, Kritik | Missverständnisse | – | ein Schlüssel ergänzen | 4 |
| 15 | Eigenständigkeit und Initiative | 🟡 | Meinung, Vorschläge, Themen, Widerspruch, Ziele (PR #4) | Häufigkeit eigener Impulse **je Figur** für Benachrichtigungen (→ 21) | `Proactive` | – | 7 |
| 16 | Rollenspiel und Szenen | 🟡 | Perspektive, Stil, Länge, Gedanken, Tempo, Ton (PR #4); Format fest (ADR-023) | Rollenspiel an/aus je Figur, Zeitsprünge, Szenen-Zusammenfassungen | Szenen-Engine fehlt | Schalter + 2 Schlüssel; Zusammenfassungen später mit Gedächtnis | 7 |
| 17 | Gedächtnis und Entwicklung | 🟡 | Einsicht, Korrektur, Löschung, Tagebuch, Stil zurücksetzen (`MemoryScreen`) | **Schalter** (Gedächtnis an/aus, Tagebuch an/aus, Lernen aus 👍/👎 an/aus), automatische Charakterentwicklung (gibt es bewusst nicht) | `MemoryRepository`, `StyleRepository` | Seite verlinkt bestehenden Gedächtnis-Bildschirm + 3 Schalter je Figur | 7 |
| 18 | Grenzen und sensible Themen | 🟡 ⚠️ | 3 Felder je Figur (PR #4), global ausgeschlossene Themen | Nutzergrenzen (global) und Figurengrenzen nicht nebeneinander sichtbar | `IntimacyPrefs` | Seite zeigt globale Grenzen schreibgeschützt + Link, darunter die der Figur | 5 |
| 19 | Erwachsenenbereich | ❌ (geplant) | globale Freigabe, Fingerabdruck, Consent (ADR-030/031) | Bereich je Figur | **PR #6** (eigener Thread, Schema ab v9) | Zentrale zeigt nur die Karte „Geschützt“ und öffnet dessen Seite | 8 |
| 20 | KI-Verhalten und Antwortsteuerung | ❌ | Antwortlänge (PR #4); Modell/Kontext global | Kreativität, Wiederholungen, **Diagnose „was kommt im Prompt an“** | Compiler | Seite „So versteht die KI sie“: Compiler-Ausgabe, Tokenzahl, weggelassene Teile; Kreativität = Temperatur je Figur (klein: 3 Stufen) | 5 |
| 21 | Benachrichtigungen | 🟡 ⚠️ | morgens/abends, global | **je Figur** an/aus, welche Figur sich meldet | `Proactive` | global = Obergrenze + Ruhezeiten; je Figur an/aus | 7 |
| 22 | Vorschau und Charaktertest | ❌ | – | ganz neu (Phase E von 2.0) | geladenes Modell | Testchat ohne Speichern, 10 Situationen, Profilwerte daneben | 9 |
| 23 | Profilverwaltung und Daten | 🟡 (PR #4) | Speichern, Verwerfen-Rückfrage, Zurücksetzen je Bereich, Duplizieren, Export/Import, Versionen, Löschen | **ganzes Profil zurücksetzen**, eigene Vorlagen, Speicherübersicht, Änderungsprotokoll, Löschfolgen detaillierter | v7 | Tabelle `character_templates` (neu); Protokoll aus `character_versions` | 9 |

**Fehlerhaft oder doppelt:**
- Stimme, Benachrichtigungen, Romantik und ausgeschlossene Themen sind nur global (Abschnitt 5).
- Steckbrief-„Hobbys“ (Freitext) und Interessen (Auswahl) existieren beide; bleibt so, Hobbys werden in der Zentrale unter „Interessen“ angezeigt.
- Beziehungsstufen-Texte legen Gefühle fest; wird in PR #5 umgestellt (abgesprochen).
- Kein Absturz- oder Datenfehler gefunden. Der Editor aus PR #4 ist noch nicht auf dem Gerät gelaufen.

---

## 4. Mobiler UI-Entwurf der Charakter-Zentrale

### 4.1 Einstieg
- **Figurenleiste im Chat:** langes Drücken auf eine Figur oder ein kleines ⚙ neben der aktiven Figur öffnet deren Zentrale. Antippen des großen Bildes bleibt.
- **⚙ Einstellungen → „Charaktere“:** Liste aller Figuren als Karten (Bild, Name, Kurzbeschreibung, „Einstellungen“).

### 4.2 Kopfzeile (bleibt beim Scrollen sichtbar, kompakt)
```
[Bild] Lina · 27                      [⋮]
       „Ruhige Fotografin aus Köln“
       Vorlage: Die ruhige Beobachterin · 14 Bereiche eingestellt
[ Chat öffnen ]  [ Vorschau ]
```
Menü ⋮: Duplizieren · Exportieren · Als eigene Vorlage speichern · Frühere Version · Profil zurücksetzen · Charakter löschen.

### 4.3 Übersicht (Dashboard)
```
🔍 Einstellung suchen …

⚠ 1 Hinweis: „Eher ernst“ und „oft Witze“ widersprechen sich  → öffnen

WER SIE IST
  ▸ Identität            eingerichtet · 6 Angaben
  ▸ Persönlichkeit       teilweise · 4
  ▸ Werte                Standard
AUSSEHEN UND STIMME
  ▸ Aussehen und Bilder  eingerichtet
  ▸ Stimme               Standard (globale Stimme)
WIE SIE SPRICHT UND FÜHLT
  ▸ Kommunikation · ▸ Gefühle und Stimmung · ▸ Humor · ▸ Eigenständigkeit
WIE SIE REAGIERT
  ▸ Reaktionen und eigene Regeln · ▸ Konflikte
IHR LEBEN
  ▸ Interessen und Vorlieben · ▸ Alltag und Gewohnheiten
IHR UND SIE
  ▸ Beziehung und Nähe · ▸ Romantik (aus: global ausgeschaltet) · ▸ Rollenspiel
GEDÄCHTNIS UND GRENZEN
  ▸ Gedächtnis · ▸ Grenzen · ▸ 🔒 Erwachsenenbereich (gesperrt)
TECHNIK UND DATEN
  ▸ So versteht die KI sie · ▸ Benachrichtigungen · ▸ Profil und Daten
```
Jede Zeile: Titel, ein Satz Erklärung (einklappbar), Status (Standard / teilweise / eingerichtet), Zahl geänderter Angaben, ● wenn ungespeichert.

### 4.4 Kategorie-Unterseite (Beispiel „Humor“)
```
← Übersicht            Humor              [Speichern]
Welche Art Humor und wie oft. In ernsten Momenten … ⓘ

Humorart (höchstens 3)
 (trocken) (subtil) (ironisch) (sarkastisch) (albern) …
Wie oft
 (selten) (manchmal) (oft)
Necken      (nie) (gelegentlich) (gern)
Hier keine Witze  [ z. B. Krankheit, Familie        ]

So wirkt es:  „Dein Humor ist trocken, Witze machst du selten …“
[Auf Vorlage zurücksetzen]   [Leeren]
```
- Bedienelemente wie in PR #4: Auswahlchips, Schieberegler nur für Gegensatzpaare, kurze Textfelder.
- **Neu:** Zeile „So wirkt es“ zeigt den Satz, den der Compiler aus dieser Kategorie macht (Nachvollziehbarkeit, Auftrag §2 Punkt 7).
- Speichern oben rechts und unten; beim Verlassen mit Änderungen: Speichern / Verwerfen.
- Nicht unterstützte Optionen (z. B. Posen, Animationen bei „Aussehen“) stehen ausgegraut mit „nicht verfügbar: VERA nutzt Bilder statt 3D“.

### 4.5 Besondere Unterseiten
- **Stimme:** Liste der installierten Stimmen (Radio), „wie global“ als erste Option, Tempo-Regler, Probe-Satz mit Name der Figur. Hinweis, was die Engine nicht kann (Tonhöhe, Lachen).
- **Gedächtnis:** Schalter (Fakten merken, Tagebuch, aus 👍/👎 lernen), Zahlen, Knopf „Gedächtnis ansehen“ → bestehender Bildschirm.
- **So versteht die KI sie:** kompilierter Text, Tokenzahl von Budget, weggelassene Teile, Hinweise. Nur lesen.
- **Benachrichtigungen:** „Diese Figur darf sich melden“ (nur wenn global an), Morgen/Abend; Ruhezeiten global.
- **Profil und Daten:** Speichern, Zurücksetzen (ganz / je Bereich), Versionen mit Datum, Export, Import, eigene Vorlage, Speicherbedarf (Nachrichten, Erinnerungen, Bilder), Löschen mit Aufzählung der Folgen.
- **Vorschau:** Situation wählen (10 aus dem Auftrag), Antwort ansehen, „neu würfeln“, daneben die aktiven Werte; Banner „Test – wird nicht gespeichert“.

---

## 5. Global oder je Figur

| Einstellung | Heute | Vorschlag |
|---|---|---|
| Sicherheitsregeln, Ehrlichkeit „KI, kein Mensch“, Stopp | global, fest | bleibt global, nicht einstellbar |
| Romantik erlaubt, 18+ freigegeben, Fingerabdruck, ausgeschlossene Themen | global | global = Obergrenze; je Figur nur strenger (aus / weitere Themen) |
| Stimme | global | je Figur, Rückfall auf globale Wahl |
| Vorlesen automatisch | global | bleibt global |
| Benachrichtigungen | global | global an/aus + Ruhezeiten; je Figur „darf sich melden“ |
| Modell, Kontext, Rechenweg | global | bleibt global (ein Modell im Speicher) |
| Kreativität (Temperatur) | global fest | je Figur in 3 Stufen, innerhalb sicherer Grenzen |
| Gedächtnis, Tagebuch, Stil-Lernen | je Figur (immer an) | je Figur mit Schaltern |
| Beziehung | je Figur | je Figur (PR #5) |

---

## 6. Datenmodell und Migration

- **Keine Migration für die meisten Bereiche:** neue Schlüssel in `Catalog` (z. B. `identitaet.spitznamen`, `stimme.id`, `stimme.tempo`, `gedaechtnis.tagebuch`, `ki.kreativitaet`, `melden.aktiv`, `romantik.figur`) landen in `character_traits` (v7). Unbekannte Schlüssel werden schon heute sicher ignoriert, d. h. auch ältere App-Stände kommen mit neuen Daten zurecht.
- **Neue Tabelle (eine Migration):** `character_templates(template_id, name, about, created_at, data JSON)` für eigene Vorlagen. Nummer nach Absprache: v7 Charaktereditor, v8 Beziehung, v9 ff. Erwachsenenbereich → eigene Vorlagen bekommen die nächste freie Nummer zum Zeitpunkt des Baus.
- **Kurzbeschreibung (öffentlich)** als Spalte `characters.tagline` in derselben Migration, damit Listen sie ohne JSON lesen.
- **Getrennt bleiben:** Gedächtnis (`memory_items`, intime Tabelle), Beziehung (`relationship_state`), Stimmung (`character_mood`), 18+ (PR #6). Die Zentrale **zeigt** diese Daten, speichert sie aber nicht doppelt.
- **Globale Einstellungen** bleiben in SharedPreferences; Werte je Figur nie dort.

## 7. Compiler und Schnittstellen

Der `ProfileCompiler` aus PR #4 erfüllt §7.3 Punkte 1–3, 8–10 schon. Ergänzungen:
- Reaktionsmuster (Bereich 5) und neue Kommunikationsschlüssel einbauen; verbotene Wörter zusätzlich im Antwort-Nachfilter.
- Je Kategorie den erzeugten Satz abrufbar machen (für „So wirkt es“ und „So versteht die KI sie“).
- Schnittstellen: Stimme → `VoiceManager.speak(characterId, …)`; Benachrichtigung → `Proactive` fragt je Figur; Gedächtnis-Schalter → `ChatViewModel` vor Extraktion/Tagebuch; 18+ → `PromptInput.protectedLines` (PR #6); Beziehung → PR #5.

## 8. Risiken und Aufwand

| Risiko | Einschätzung |
|---|---|
| Zu viele Einstellungen überfordern | Gruppen, Status, Suche, alles freiwillig; Vorlagen als Start |
| Prompt wird zu lang, 4B-Modell befolgt lange Listen schlecht | Budget 400 Token, Verdichtung; Wirkung erst auf dem Gerät messbar (Phase F/D) |
| Drei Threads ändern `PromptBuilder`, `ChatViewModel`, Schema | Absprachen stehen (Nummern, Felder); Reihenfolge der Merges über den Release-Thread |
| Stimme je Figur: zweites Stimmmodell im Speicher | nur eine Stimme gleichzeitig laden, Wechsel kostet einige Sekunden (nicht gemessen) |
| Editor aus PR #4 ungetestet | erst auf dem Gerät prüfen, dann Navigation umbauen |

Aufwand grob (Claude-Arbeit, ohne Gerätetests): Navigation/Dashboard 1 Schritt, Identität + Aussehen + Stimme 1–2, Reaktionen/Kommunikation-Ergänzungen 1, Gedächtnis/Grenzen/KI/Benachrichtigungen 2, Daten + eigene Vorlagen 1, Vorschau 1–2.

## 9. Vorgeschlagene Reihenfolge

1. **PR #4 mergen** (Editor 2.0 als Grundlage) und auf dem OPPO kurz prüfen: Vorlage wählen, speichern, App neu starten, Chat antwortet anders.
2. Navigation umbauen: Kopfzeile, Dashboard mit 8 Gruppen, Kategorie-Unterseiten, „So wirkt es“.
3. Identität (öffentlich/intern), Aussehen-Seite, Stimme je Figur.
4. Reaktionsmuster, fehlende Eigenschaften und Kommunikations-Schlüssel.
5. Gedächtnis-Schalter, Grenzen-Seite (global + Figur), „So versteht die KI sie“, Kreativität.
6. Benachrichtigungen je Figur, Romantik je Figur.
7. Profil und Daten: ganz zurücksetzen, eigene Vorlagen (Migration), Speicherübersicht, Löschfolgen.
8. Vorschau.
9. Erwachsenenbereich-Karte anbinden, sobald PR #6 so weit ist.
10. Gerätetests (Offline, Isolation, Leistung), Abschlussbericht.
