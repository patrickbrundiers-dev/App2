# App-Navigation 2.0 – Phase A (Audit) und Phase B (UI-Konzept)

Auftrag: `docs/briefs/VERA_App_Navigation_2_0_Auftrag.md` · Stand: 2026-12-09, main `9a91e26` · Branch `claude/project-thread-rozhe5`
**Noch kein Code, keine Datenbankänderung.** Umsetzung (Phase C) erst nach Freigabe.

---

## 0. Kurz für Patrick

- Heute hat VERA **einen einzigen Hauptbildschirm**: Chat mit großem Bild oben, Figurenleiste, Beziehungszeile, Gesprächsart-Knöpfen. Alles andere liegt hinter dem Zahnrad. Eine Charakter- oder Chatübersicht gibt es nicht.
- Vorschlag: **unten eine Leiste mit drei Bereichen: Chats · Charaktere · Ich.** „Home“ aus der Vorlage lasse ich weg, weil VERA dafür keinen eigenen Inhalt hat (es wäre eine leere Seite).
- **Im Chat oben nur noch ein kleines rundes Bild und der Name.** Antippen öffnet die neue **Profilseite** der Figur. Von dort „Weiterchatten“ oder „Einstellungen“ (= die Charakter-Zentrale aus dem anderen Thread).
- **Keine Datenbank-Migration nötig.** Alles Nötige (letzte Nachricht, Zeit, Name, Bild) ist schon da. Favoriten, Anheften, Archiv und „gelesen“ speichere ich in einer kleinen Einstellungsdatei, die die Sicherung mitnimmt.
- Eine Sache ändert sich spürbar: VERA hat **pro Figur genau einen Chat** („Neues Gespräch“ leert ihn). Darum zeigt die Chatübersicht **eine Zeile pro Figur**, und es gibt keinen irreführenden „Neuer Chat“-Knopf.
- Die Bilder aus der Vorlage (grün, „PRO“, fremde Namen) übernehme ich **nicht**; VERA bleibt dunkel mit ihrem Lila.

Ganz unten (Abschnitt 10) stehen 4 Punkte, die du mit „wie empfohlen“ freigeben kannst.

---

## 1. Bestandsaufnahme (Ist-Zustand)

### 1.1 Navigation
| Was | Wo | Befund |
|---|---|---|
| Navigation | `app/.../MainActivity.kt` (`VeraRoot`, `sealed interface Screen`) | Ein `mutableStateOf<Screen>`, keine Bibliothek, kein echter Backstack. Zurück-Taste springt fest nach `Main` bzw. `Settings`. |
| Bildschirme | `Main` (Chat), `Settings`, `EditCharacter(id)`, `Memory`, `Intimacy`, `Voice`, `Notify`, `Models`, `Measure`, `Privacy` | Keine Charakterliste, keine Chatliste, keine Profilseite. |
| ViewModels | `ChatViewModel`, `ModelsViewModel`, `ResourcesViewModel` | Alle an der Activity, überleben also Bildschirmwechsel. **Gut:** Chat und laufende Antwort bleiben beim Wechsel erhalten. |
| Untere Leiste | – | gibt es nicht |
| Statusleiste/Tastatur | `enableEdgeToEdge()`, `Scaffold`-Padding, `imePadding()` im Chat | funktioniert; muss mit unterer Leiste neu abgestimmt werden (Leiste im Chat ausblenden). |

### 1.2 Chatbildschirm (`chat/ChatScreen.kt`, 492 Zeilen)
Von oben nach unten: Figurenleiste (kleine Bilder + „+ Charakter“ + ⚙) → **großes Bild 220/88 dp** (Tippen öffnet Editor) → Name → Beziehungszeile mit Fortschrittsbalken (Tippen öffnet Dialog) → Statuszeile („bereit“, „Modell wird geladen …“) → Chips Alltag/Begleiterin/Rollenspiel + „Neues Gespräch“ → Szenenfeld (nur Rollenspiel) → Beziehungsvorschlag-Karte → Nähe-Leiste (`IntimacyBar`) → Hinweise → Nachrichtenliste → Eingabe mit 🎤/Senden/Stopp.
**Befund:** Der Kopf nimmt im Hochformat etwa ein Drittel des Bildschirms ein. Genau das soll weg.

### 1.3 Daten
| Bedarf laut Auftrag | Vorhanden? | Quelle |
|---|---|---|
| Charakter-ID, Name, Bild | ja | `characters` (DB), `Characters.list` / `Characters.avatars` (StateFlow, Bitmaps im Speicher) |
| Alter | ja (≥ 18 per CHECK) | `characters.age` |
| Kurzbeschreibung | **kommt** | Schlüssel `identitaet.kurz` (sichtbar, max. 120 Zeichen, nicht im Prompt) – baut der Zentrale-Thread in PR #9 ein. Rückfall: „Beruf · Herkunft“ aus dem Steckbrief. `description` ist der Prompt-Freitext und wird **nicht** öffentlich gezeigt. |
| Tags | **nein** | werden abgeleitet: Vorlagenname (`Presets.find(presetId)`) + 2–3 Interessen-Labels (`Catalog.find("interessen")`). Keine neue Tabelle. |
| Favorit | nein | neu, Einstellungsdatei (siehe 5.3) |
| eigener Charakter / Vorlage | teilweise | `preset_id` (aus Vorlage erstellt) und Standardfigur `VERA_DEFAULT` |
| zuletzt verwendet | ja | `conversations.updated_at` |
| zuletzt hinzugefügt | ja | `characters.created_at` (wird bisher nicht gelesen) |
| Chat-ID(s) | ja, **eine aktive pro Figur** | `ChatRepository.currentConversation()` nimmt immer das neueste Gespräch; „Neues Gespräch“ leert es (`clearConversation`) statt ein neues anzulegen |
| letzte Nachricht + Zeit | ja | `messages` (Index `idx_msg_conv`), `created_at` |
| ungelesen | nein | neu: „zuletzt gesehen“ je Figur in Einstellungsdatei; relevant, weil sie sich selbst meldet (`takeProactive`) |
| angeheftet / archiviert | nein | neu, Einstellungsdatei |

### 1.4 Wiederverwendbar
- `Characters` (eine Quelle für Name/Bild/Ausdrucksbilder, aktualisiert sich bei Änderungen) – bleibt die **einzige** Charakterquelle für alle vier Ansichten.
- `SmallAvatar` aus ChatScreen → wird gemeinsames `VeraAvatar` (rund, Buchstabe als Ersatz).
- `RelationshipProgress` (settings/RelationshipView.kt) → Abschnitt „Ihr zwei“ auf der Profilseite.
- `IntimacyBar`, Beziehungsvorschlag-Karte, Nachrichtenblasen, Eingabezeile → bleiben **unverändert** im Chat.
- `SettingsScreen` → wird Tab „Ich“ (ohne „← Zurück“).
- `CharacterEditScreen` (Zentrale) → Ziel von „Einstellungen“ auf der Profilseite, unverändert.
- `RoleplaySegmenter` → saubere Vorschau ohne *Handlung* und ((Gedanken)).

### 1.5 Tests heute
Nur JVM-Tests der Module (`core/memory`, `character/profile`, `ai/*`, `relationship/*`). **Keine** UI-Tests in `app` (kein Android-SDK in der Cloud, Builds nur in GitHub Actions). Darum lege ich Such-, Filter-, Sortier- und Vorschau-Logik in JVM-Module, wo sie getestet werden kann; die Oberfläche prüfst du auf dem OPPO.

### 1.6 Risiken
| Risiko | Wirkung | Gegenmaßnahme |
|---|---|---|
| Chat einer **anderen** Figur öffnen ruft `ChatViewModel.load()` → `stop()` | laufende Antwort bricht ab | Läuft gerade eine Antwort, kurze Rückfrage „Antwort von Lina läuft noch. Abbrechen und wechseln?“ Profil derselben Figur öffnen lädt **nichts** neu. |
| `LaunchedEffect(messages.size)` scrollt beim Zurückkommen nach unten | Scrollposition geht verloren | Scrollzustand je Figur oberhalb des Chats halten; nur bei **neuer** Nachricht nach unten, und nur wenn man schon unten war. |
| Parallele Threads ändern `ChatViewModel` (PR #9) und `ChatScreen` (PR #6, nur `IntimacyBar`) | Merge-Konflikte | Abgestimmt: ich setze ChatViewModel-Änderungen erst **nach Merge von PR #9** auf; `IntimacyBar` fasse ich nicht an, ich verschiebe nur den Kopf. |
| 18+-Inhalt in der Chatvorschau | intimer Text in der Liste sichtbar, z. B. wenn jemand aufs Handy schaut | Nachrichten mit Nähe-Stufe ≠ normal zeigen in der Liste nur „🔒 Privater Moment“, solange 18+ nicht entsperrt ist. |
| Viele Bilder im Raster | Speicher | Bitmaps liegen schon verkleinert (max. 1536 px) im Speicher; für Karten zusätzlich Vorschaubild 384 px zwischenspeichern. |
| Gerät ungetestet | – | Alles Visuelle erst auf dem OPPO abnehmen (Phase D). |

---

## 2. Navigationsstruktur

### 2.1 Untere Leiste (3 Bereiche)
```
┌──────────────────────────────────────┐
│ 💬 Chats   │ 👥 Charaktere │ 🙂 Ich  │   aktiver Bereich: Lila-Pille hinter Icon + fette Beschriftung
└──────────────────────────────────────┘
```
- Material-3-`NavigationBar` mit Icon **und** Text, Höhe 64 dp + Navigationsleisten-Abstand des Systems.
- **Im Chat und auf Unterseiten (Profil, Zentrale, Einstellungs-Unterseiten) ausgeblendet** – mehr Platz, und die Tastatur schiebt nichts doppelt.
- Ungelesen-Punkt am Chats-Icon, wenn sie sich gemeldet hat.
- Erneutes Tippen auf den aktiven Bereich scrollt nach oben.

### 2.2 Bildschirme (neu = ★)
```
Tab Chats ★ ChatList ──► Chat(figur) ──► ★ CharacterDetail(figur) ──► Zentrale(figur)
Tab Charaktere ★ CharacterList ──► ★ CharacterDetail(figur) ──► Chat(figur)
                                                         └──────► Zentrale(figur)
                    └──► Zentrale(neu)   („+ Neuer Charakter“)
Tab Ich  Settings ──► Gedächtnis / Nähe / Stimme / Melden / Modelle / Messen / Datenschutz
```

### 2.3 Backstack (Zurück-Verhalten)
Eigener kleiner Backstack (Liste von Bildschirmen) **je Tab**, ohne neue Bibliothek, wie bisher in `MainActivity`. Er wird bei Drehung/Prozessneustart gespeichert (`rememberSaveable`).

| Ich bin in … | Zurück (Taste/Geste/Pfeil) führt zu … |
|---|---|
| Chat (aus Chatliste geöffnet) | Chatliste |
| Chat (aus Profil → „Weiterchatten“) | **Profil**, dann Charakterliste |
| Chat (App-Start direkt im letzten Chat) | Chatliste |
| Profil aus Chat | **derselbe Chat, gleiche Scrollposition**, laufende Antwort läuft weiter |
| Profil aus Charakterliste | Charakterliste (Such- und Filterzustand bleibt) |
| Zentrale | Profil (bzw. Ort, von dem sie geöffnet wurde) |
| Einstellungs-Unterseite | Tab „Ich“ |
| Wurzel eines Tabs außer Chats | Tab Chats |
| Tab Chats (Wurzel) | App geht in den Hintergrund (normales Android-Verhalten) |

Regeln:
- **Kein doppeltes Öffnen:** Tippt man im Profil „Weiterchatten“ und darunter liegt schon derselbe Chat, wird einfach zurückgegangen statt ein zweiter Chat gestapelt.
- **Tabwechsel verliert nichts:** jeder Tab behält seinen Stapel; die Unterhaltung lebt im `ChatViewModel` weiter.
- Doppeltipp-Schutz (300 ms) auf Karten und Listeneinträgen.

### 2.4 Startbildschirm
Empfehlung: **App öffnet den zuletzt benutzten Chat** (wie heute, du bist sofort bei ihr); Zurück führt zur Chatliste. Gibt es noch keinen Chat: Tab „Charaktere“. (Alternative: immer in der Chatliste starten → Entscheidung N1.)

---

## 3. Ansicht A – Charakterübersicht (Tab „Charaktere“)

```
┌────────────────────────────────────┐
│ Charaktere                    ⇅  ＋│   ⇅ Sortierung, ＋ neuer Charakter
│ ┌────────────────────────────────┐ │
│ │ 🔍 Name, Interesse, Beschreibung│ │
│ └────────────────────────────────┘ │
│ [Alle] [★ Favoriten] [Zuletzt] [Kochen] [Musik] →   (Chips, waagerecht scrollbar)
│ ┌───────────────┐ ┌───────────────┐│
│ │               │ │            ★  ││
│ │    Bild 3:4   │ │    Bild 3:4   ││
│ │░░░░░░░░░░░░░░░│ │░░░░░░░░░░░░░░░││   unten Verlauf ins Dunkle
│ │Lina · 27      │ │VERA           ││
│ │Fotografin·Köln│ │Standard       ││
│ └───────────────┘ └───────────────┘│
│ …                                   │
├────────────────────────────────────┤
│  💬 Chats  │ 👥 Charaktere │ 🙂 Ich │
└────────────────────────────────────┘
```
- **Raster:** 2 Spalten auf dem OPPO (Hochformat ~410 dp breit → Karte ~190 dp, Name gut lesbar). 3 Spalten erst ab 600 dp Breite (Querformat/Tablet). `LazyVerticalGrid` mit festen Schlüsseln, also flüssig auch bei vielen Figuren.
- **Karte:** Bild 3:4 mit abgerundeten Ecken (16 dp), unten dunkler Verlauf; darauf **Name (· Alter)** in Fett, darunter **eine** Zeile: Kurzbeschreibung bzw. Rückfall „Beruf · Herkunft“, sonst Vorlagenname. Oben rechts ☆/★ (48 dp Tippfläche). Kleines Schild „Standard“ für VERA, „aus Vorlage“ nur im Filter, nicht auf der Karte (Karte bleibt ruhig).
- **Ohne Bild:** Farbfläche aus Theme + großer Anfangsbuchstabe.
- **Tippen** → Profil. **Langes Drücken** → Menü: Chat öffnen · Favorit · Einstellungen. (Karte selbst hat keinen Chat-Knopf, das bleibt übersichtlicher; Chat ist im Profil und im Menü.)
- **Suche** (lokal, während des Tippens, Umlaute/ß egal): Name, Kurzbeschreibung, Steckbrief (Beruf, Herkunft, Hobbys), Interessen-Labels, Vorlagenname. Nicht durchsucht: Prompt-Freitext, 18+-Einstellungen.
- **Filter-Chips** (nur wenn es Treffer gäbe): Alle · Favoriten · Zuletzt benutzt (Chat in den letzten 7 Tagen) · Eigene · Aus Vorlage · je Interesse, das bei mindestens einer Figur gesetzt ist.
- **Sortierung** (⇅, Auswahl wird gemerkt): Zuletzt benutzt (Standard) · Neu hinzugefügt · A–Z · Favoriten zuerst.
- **Zustände:** Laden → 4 graue Platzhalterkarten. Keine Figur → „Noch keine Charaktere. [Charakter erstellen]“. Keine Treffer → „Nichts gefunden für „xyz““ + [Suche löschen]. Datenbankfehler → Text + [Erneut versuchen].
- „＋“ öffnet die Zentrale für eine neue Figur (ersetzt „+ Charakter“ aus dem Chatkopf und den Eintrag „Neuer Charakter“ in den Einstellungen).

## 4. Ansicht B – Chatübersicht (Tab „Chats“)

```
┌────────────────────────────────────┐
│ Chats                            🔍 │
│ ─────────────────────────────────── │
│ (●)  Lina                     18:42 │   ● = rundes Bild 52 dp
│      Ich hab heute an dich ged…  ● │   rechter Punkt = ungelesen
│ ─────────────────────────────────── │
│ (●)  VERA  📌                Gestern│
│      Du: Gute Nacht!                │   eigene letzte Nachricht mit „Du: “
│ ─────────────────────────────────── │
│ (●)  Mara                    Mo.    │
│      🔒 Privater Moment             │   18+ nicht entsperrt
│ ─────────────────────────────────── │
│ Archiviert (2)                    › │
├────────────────────────────────────┤
│  💬 Chats  │ 👥 Charaktere │ 🙂 Ich │
└────────────────────────────────────┘
```
- **Eine Zeile pro Figur mit Verlauf** (siehe 0). Figuren mit leerem Verlauf erscheinen nicht (die findet man unter Charaktere).
- **Zeile:** Bild links, Name (1 Zeile, „…“), Zeit rechts (heute: Uhrzeit, gestern: „Gestern“, diese Woche: Wochentag, sonst Datum), Vorschau 2 Zeilen mit „…“.
- **Vorschau:** echte letzte Nachricht aus der Datenbank. Bei ihr nur die gesprochenen Teile (ohne *Handlung*/((Gedanken)), Zeilenumbrüche zu Leerzeichen); bei dir mit „Du: “. Nachricht mit Nähe-Stufe ≠ normal: „🔒 Privater Moment“, solange 18+ gesperrt ist. Hinweise der App erscheinen nie.
- **Zeit** = `created_at` der letzten Nachricht, nichts geschätzt.
- **Sortierung:** angeheftet oben, dann neueste Nachricht zuerst.
- **Ungelesen:** Punkt + fetter Name, wenn ihre letzte Nachricht neuer ist als dein letzter Besuch in dem Chat (z. B. nach „Sie meldet sich von selbst“).
- **Suche** (🔍 klappt Feld auf): Name der Figur und Vorschautext.
- **Langes Drücken** → Menü: Öffnen · Anheften/Lösen · Archivieren/Zurückholen · Verlauf löschen… · Profil ansehen. **Umbenennen gibt es nicht** (Chats haben keinen eigenen Namen).
- **Verlauf löschen** fragt nach: „Der Chatverlauf mit Lina wird gelöscht. Ihr Profil, ihr Gedächtnis, das Tagebuch und eure Beziehung bleiben. Erinnerungen löschst du unter Ich → Gedächtnis.“ Vorher wird wie bei „Neues Gespräch“ noch der Tagebucheintrag geschrieben. Technisch: bestehendes `clearConversation`, Löschprotokoll wie gehabt.
- **Archiviert:** ausgeblendet, unten „Archiviert (n)“. Schreibt sie oder du wieder, kommt der Chat automatisch zurück.
- **Leer:** Sprechblasen-Symbol, „Noch keine Gespräche. Such dir jemanden aus, mit dem du reden möchtest.“ [Charaktere entdecken] → Tab Charaktere.

## 5. Ansicht C – Chat mit kompakter Kopfzeile

```
┌────────────────────────────────────┐
│ ←  (●) Lina                     ⋮  │   56 dp hoch, Bild 36 dp
│        schreibt …                   │   Statuszeile klein, nur wenn nötig
├────────────────────────────────────┤
│ [Beziehungsvorschlag-Karte, falls]  │   unverändert
│ [Nähe-Leiste, falls Romantik an]    │   unverändert (PR #6)
│                                     │
│          Nachrichten …              │
│                                     │
├────────────────────────────────────┤
│ [Nachricht an Lina …     ] 🎤 Senden│
└────────────────────────────────────┘
```
- **Kopf:** ← · rundes Bild (passendes Ausdrucksbild wie heute) · Name · ⋮. **Bild und Name zusammen sind eine Tippfläche** → Profil (Bedienhilfe: „Profil von Lina öffnen“).
- **Statuszeile unter dem Namen**, nur wenn etwas zu sagen ist: „schreibt …“, „Modell wird geladen …“, „Kein Modell geladen“ (antippbar → Ich → Modelle), Fehler in Rot, „Rollenspiel“ wenn diese Gesprächsart aktiv ist. Bei „bereit“ bleibt sie leer.
- **Wandert raus aus dem Chat:** großes Bild, Figurenleiste (→ Chatliste/Charaktere), „+ Charakter“ (→ Charaktere ＋), ⚙ (→ Tab Ich), Beziehungszeile mit Balken (→ Profil, Abschnitt „Ihr zwei“), Gesprächsart-Chips und „Neues Gespräch“ (→ Menü ⋮).
- **Bleibt:** Szenenfeld (nur im Rollenspiel, einklappbar), Beziehungsvorschlag, `IntimacyBar`, Hinweise, Nachrichten, Eingabe, 🎤, Stopp.
- **Menü ⋮ (nur was es gibt):** Profil ansehen · Gesprächsart ▸ Alltag / Begleiterin / Rollenspiel · Neues Gespräch (Verlauf leeren, mit Rückfrage) · Einstellungen der Figur (Zentrale) · Gedächtnis.
- **Nachrichtenbereich:** nimmt jetzt den ganzen restlichen Platz. Scrollt nur dann automatisch nach unten, wenn du schon unten warst; sonst erscheint „↓ Neue Nachricht“.
- **Tastatur:** `imePadding` bleibt; weil die untere Leiste im Chat ausgeblendet ist, gibt es keinen doppelten Abstand.

## 6. Ansicht D – Profilseite (Charakteransicht)

```
┌────────────────────────────────────┐
│ ←                            ☆   ⋮ │
│            ╭─────────╮              │
│            │  Bild   │  128 dp rund │
│            ╰─────────╯              │
│             Lina · 27               │
│     Fotografin, ruhig, aus Köln     │   Kurzbeschreibung
│  [Die ruhige Beobachterin] [Kochen] │   Tags (Vorlage, Interessen)
│                                     │
│  412 Nachrichten │ seit 3. Dez │ Freunde│   nur echte Zahlen
│ ┌ Über sie ──────────────────────┐  │
│ │ Wie ihr euch kennt, Aussehen,  │  │
│ │ Beruf, Herkunft  … mehr        │  │
│ └────────────────────────────────┘  │
│ ┌ Persönlichkeit ┐ ┌ Interessen ──┐ │
│ ┌ So spricht sie ─────────────────┐ │
│ ┌ Ihr zwei ───────────────────────┐ │   Beziehungsphase, Fortschritt
│                                     │
│ [  Weiterchatten  ] [Einstellungen] │   unten fest, Daumen-Höhe
└────────────────────────────────────┘
```
- **Immer derselbe Aufbau**, egal ob aus Charakterliste, Chatliste oder Chatkopf geöffnet.
- **Kopf:** ← · ☆/★ Favorit · ⋮ (Einstellungen, Gedächtnis).
- **Bild** groß und rund; Tippen zeigt es bildschirmfüllend (nur ansehen).
- **Name · Alter** (Alter nur, wenn eingetragen; ist immer ≥ 18), Kurzbeschreibung, bis zu 4 Tags.
- **Zahlen nur aus echten Daten:** Anzahl Nachrichten, „seit“ = erste Nachricht bzw. Anlegedatum, Beziehungsphase. **Keine** erfundenen Bewertungen/Beliebtheit.
- **Abschnitte** (leere fallen weg, je max. 4 Zeilen mit „mehr“):
  1. **Über sie** – Steckbrief: Wie ihr euch kennt, Aussehen, Beruf, Herkunft.
  2. **Persönlichkeit** – lesbare Labels aus der Zentrale (z. B. „warmherzig“, „neugierig“).
  3. **Interessen** – Interessen-Labels + Hobbys.
  4. **So spricht sie** – Kommunikations-Labels (z. B. „eher kurz“, „duzt dich“).
  5. **Ihr zwei** – Beziehungsphase und Fortschritt (bestehendes `RelationshipProgress`; Zahlenwerte bleiben ausgeblendet wie in W1 entschieden).
- **Nicht gezeigt:** Prompt-Freitext, Regeln, Grenzen, KI-Sicht, alles aus dem Erwachsenenbereich. Die Seite ist ein Profil, kein Editor.
- **Aktionen unten:** primär **„Weiterchatten“** (es gibt Verlauf) bzw. **„Chat starten“** (leer); sekundär **„Einstellungen“** → Zentrale. **Kein** „Neuer Chat“, weil es pro Figur nur einen gibt. „Ähnliche Charaktere“ lasse ich weg (keine echte Funktion dahinter).
- **Aus dem Chat geöffnet:** „Weiterchatten“ = Zurück. Nichts wird neu geladen, die laufende Antwort schreibt weiter.

---

## 7. Gestaltung (Theme-Regeln)

- **Farben** bleiben VERA: dunkel `#101014`, Flächen `#16161C`/`#24232C`, Akzent Lila `#CDB6FF`, Rosa `#F2B8C6` sparsam (Favoritenstern). Neue Tokens zentral in `ui/Theme.kt`: `cardScrim` (Verlauf auf Karten), `divider`, `unreadDot`.
- **Formen:** Karten 16 dp, Eingabefelder und Chips 24 dp (Pille), Bilder rund.
- **Abstände:** 4/8/12/16/24 dp. Seitenrand 16 dp.
- **Schrift:** Material-3-Stufen; Name in Listen `titleMedium`, Vorschau `bodyMedium` in `onSurfaceVariant`.
- **Tippflächen** mind. 48 dp; alle Bilder mit Bedienhilfe-Text („Bild von Lina“).
- **Bewegung:** nur kurze Ein-/Ausblendungen (150–200 ms), keine Schmuckanimationen.
- **Keine fremden Marken, Logos, „PRO“-Abzeichen oder Bilder** aus der Vorlage.

## 8. Datenfluss

```
Datenbank (SQLCipher)                         Einstellungsdatei vera_nav (neu)
  characters ──► Characters.list ─┐             favoriten, angeheftet, archiviert,
  avatars/*.png ► Characters.avatars           zuletzt gesehen je Figur, Sortierung
  character_traits ► Characters.cards (neu) ─┐       │
  conversations+messages ► ChatRepository.chatSummaries() (neu, 1 Abfrage)
                                    │        │       │
                    ┌───────────────┴────────┴───────┴──────────┐
                    ▼                ▼               ▼            ▼
            Charakterliste     Chatliste       Chatkopf      Profilseite
```
- **Eine Quelle:** Name und Bild kommen überall aus `Characters` (StateFlow). Ändert man in der Zentrale Bild oder Namen, aktualisieren sich alle vier Ansichten sofort (das klappt heute schon für den Chat).
- **Neu `ChatRepository.chatSummaries()`** (`:core:memory`, JVM-testbar): je Figur letzte Nachricht (Text, Rolle, Nähe-Stufe, Zeit) und Nachrichtenzahl in **einer** SQL-Abfrage über den vorhandenen Index. Wird nach jedem Senden/Empfangen, Löschen und beim Öffnen des Tabs neu gelesen (kein Dauerlauf).
- **Neu `CharacterIndex`** (`:character:profile`, JVM-testbar): baut aus Figur + Einstellungen die Karte (Kurzbeschreibung, Tags, Suchtext) und erledigt Suche, Filter, Sortierung.
- **Neu `ChatPreview`** (`:ai:response-parser`, JVM-testbar): macht aus der letzten Nachricht die Vorschauzeile (Rollenspiel-Markierungen weg, Länge begrenzen, 🔒-Regel).
- **Neu `NavPrefs`** (app): Favoriten, Anheften, Archiv, zuletzt gesehen. Liegt in `shared_prefs`, wird von der Sicherung schon mitgenommen. Wird eine Figur gelöscht, werden ihre Einträge mit entfernt.
- **Löschlogik:** Figur löschen → wie heute alles (DB-CASCADE) + NavPrefs-Einträge. Chatverlauf löschen → nur Nachrichten; Figur, Gedächtnis, Tagebuch, Beziehung bleiben (steht im Dialog).
- **Profil öffnen ändert keine Daten.** Nur „Favorit“ schreibt (in NavPrefs).

## 9. Dateien und Änderungen (Phase C)

| Datei | Neu/geändert | Inhalt |
|---|---|---|
| `app/.../nav/VeraNav.kt` | neu | Bildschirm-Typen, Backstack je Tab, Zurück-Regeln, Speichern bei Drehung |
| `app/.../nav/VeraBottomBar.kt` | neu | untere Leiste mit Ungelesen-Punkt |
| `app/.../MainActivity.kt` | geändert | `VeraRoot` auf neue Navigation; alle bisherigen Ziele und Callbacks der Zentrale bleiben |
| `app/.../characters/CharacterListScreen.kt` | neu | Raster, Suche, Chips, Sortierung, Zustände |
| `app/.../characters/CharacterCard.kt` | neu | Karte |
| `app/.../characters/CharacterDetailScreen.kt` | neu | Profilseite |
| `app/.../chats/ChatListScreen.kt` | neu | Liste, Suche, Menü, Archiv, Löschdialog |
| `app/.../chats/ChatListItem.kt` | neu | Zeile |
| `app/.../chat/ChatTopBar.kt` | neu | kompakter Kopf + Menü ⋮ |
| `app/.../chat/ChatScreen.kt` | geändert | alter Kopf raus, `ChatTopBar` rein, Scrollverhalten; `IntimacyBar` unverändert |
| `app/.../chat/ChatViewModel.kt` | geändert (klein, **nach Merge PR #9**) | `open(id)` mit Rückfrage bei laufender Antwort, `clearConversationOf(id)`, Zeitstempel „gesehen“ |
| `app/.../ui/VeraAvatar.kt` | neu | gemeinsamer runder Avatar (aus `SmallAvatar`) |
| `app/.../ui/Theme.kt` | geändert | zusätzliche Tokens |
| `app/.../data/NavPrefs.kt` | neu | Favoriten, Anheften, Archiv, gesehen |
| `app/.../data/Characters.kt` | geändert | Kartendaten (Einstellungen lesen), Vorschaubild 384 px, NavPrefs beim Löschen aufräumen |
| `app/.../settings/SettingsScreen.kt` | geändert | wird Tab „Ich“; „Neuer Charakter“ und „Profil von …“ entfallen (stehen jetzt unter Charaktere/Profil) |
| `core/memory/.../ChatRepository.kt` | geändert | `chatSummaries()`, `created_at` mitlesen |
| `character/profile/.../CharacterIndex.kt` | neu | Karte, Suche, Filter, Sortierung |
| `ai/response-parser/.../ChatPreview.kt` | neu | Vorschautext |
| Tests in den drei JVM-Modulen | neu | siehe 11 |
| `TECHNICAL_DECISIONS.md` | geändert | ADR-043 Navigation 2.0 (nächste freie Nummer, wird vor dem Schreiben geprüft) |

**Keine Datenbank-Migration, keine neue Bibliothek** (nur Material-Icons aus dem vorhandenen Compose-BOM, falls nicht schon eingebunden).

Reihenfolge Phase C: 1 Navigation + Leiste → 2 Charakterliste → 3 Chatliste → 4 Chatkopf → 5 Profilseite → 6 Profil aus Chat → 7 Suche/Filter/Favoriten → 8 Konsistenz/Leistung. Schritte 1–3 und 5 gehen sofort; 4 und 6 (Chat) nach Merge von PR #9.

## 10. Entscheidungen für Patrick

| # | Frage | Empfehlung |
|---|---|---|
| N1 | Womit startet die App? | **Im zuletzt benutzten Chat** (wie heute); Zurück → Chatliste. Alternative: immer in der Chatliste. |
| N2 | Bereiche der unteren Leiste | **3: Chats · Charaktere · Ich** (kein leeres „Home“). |
| N3 | Gesprächsart (Alltag/Begleiterin/Rollenspiel) und „Neues Gespräch“ | **ins Menü ⋮**, aktive Art „Rollenspiel“ steht klein unter dem Namen. |
| N4 | Kartenraster | **2 Spalten** auf dem OPPO, 3 erst bei breiten Bildschirmen. |

## 11. Test- und Abnahmematrix

**Automatisch (JVM, läuft in GitHub Actions):**
| Bereich | Test |
|---|---|
| `chatSummaries` | mehrere Figuren, richtige letzte Nachricht, Sortierung nach Zeit, leere Gespräche fehlen, gelöschter Verlauf verschwindet, gelöschte Figur verschwindet, Nachrichtenzahl |
| `ChatPreview` | *Handlung*/((Gedanken)) entfernt, lange Nachricht gekürzt, „Du: “, Zeilenumbrüche, intime Stufe → 🔒 (gesperrt) / Text (entsperrt), leerer Text |
| `CharacterIndex` | Suche Name/Interesse/Beruf, Umlaute und ß, keine Treffer, Filter Favoriten/Eigene/Vorlage/Interesse, alle 4 Sortierungen, ähnliche Namen („Lina“/„Linda“) bleiben getrennt, Kurzbeschreibung mit Rückfall, 500 Figuren < 50 ms |

**Auf dem OPPO (Phase D, ich schreibe eine Abhakliste):**
| Ablauf | erwartet |
|---|---|
| Charaktere → Karte → Profil → Chat starten → Bild im Kopf → Profil → Zurück | gleicher Chat, gleiche Scrollposition |
| Während „schreibt …“ Profil öffnen und zurück | Antwort lief weiter und ist vollständig |
| Während „schreibt …“ andere Figur aus Chatliste öffnen | Rückfrage erscheint |
| Chatliste: 3 Figuren, eine meldet sich selbst | richtige Reihenfolge, Vorschau, Uhrzeit, Ungelesen-Punkt |
| Langer Name, lange Nachricht, Figur ohne Bild | sauber abgeschnitten, Buchstabe statt Bild |
| Anheften, Archivieren, Zurückholen, Verlauf löschen | Figur und Gedächtnis bleiben, Dialogtext stimmt |
| Name und Bild in der Zentrale ändern | in allen 4 Ansichten sofort neu |
| Figur löschen | verschwindet aus beiden Listen, Favorit weg |
| Tastatur im Chat | Eingabe und Senden sichtbar, keine Lücke |
| Drehen, App in Hintergrund und zurück, Neustart | gleicher Bildschirm bzw. letzter Chat |
| 18+ entsperrt/gesperrt | Vorschau 🔒 nur wenn gesperrt; keine 18+-Details auf der Profilseite |
| Flugmodus | alles funktioniert |
| 30+ Figuren (Testdaten aus Vorlagen) | Raster scrollt flüssig |

Abschluss: Bildschirmfotos aller vier Ansichten (ohne 18+-Entsperrung, sonst sperrt Android die Aufnahme), Abweichungsliste, Abschlussbericht.
