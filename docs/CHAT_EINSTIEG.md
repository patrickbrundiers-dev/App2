# Chat-Einstieg je Figur (Opening Message System 1.0)

Stand: 2026-12-09 · Auftrag: `docs/briefs/VERA_Character_Opening_Message_System_1_0_Auftrag.md` · ADR-038 (Charakter-Zentrale).
Patrick hat am 2026-12-09 eine Dauerfreigabe für alle Empfehlungen gegeben. Deshalb sind Bericht (Phase A/B) und Umsetzung (Phase C) in einem Schritt entstanden.

## 1. Bestandsaufnahme

| Teil | Heute | Wiederverwendet |
|---|---|---|
| Figurendaten | `characters` + Katalogwerte in `character_traits` (JSON je Schlüssel, Versionen, Export) | Einstieg als neue Katalogschlüssel `einstieg.*`, ohne Migration |
| Profilseite | `CharacterDetailScreen` (Navigation 3.0), liest `Directory.data.settings` | zeigt das Intro als eigene Karte |
| Chat-Erstellung | eine Unterhaltung je Figur: `ChatRepository.currentConversation` legt sie beim ersten Öffnen an. „Neues Gespräch …“ ruft `clearConversation` auf (leert den Verlauf, gleiche ID) | Startlogik hängt an „Gespräch ist leer“ |
| Nachrichten | `messages.message_id` ist UNIQUE, Rollen USER/ASSISTANT, `intimacy` | Einstieg = normale ASSISTANT-Nachrichten mit ID-Präfix `opening-` |
| Format | `*Handlung*` / `((Gedanken))` / Rede (ADR-023), `RoleplaySegmenter` | Startszene als `*…*` je Absatz, eigene Darstellung ohne Blase |
| Platzhalter | gibt es nicht (geprüft: kein `{{…}}` im Code) | neu, klein: `{{user}}`, `{{character}}` |
| LLM-Kette | `PromptBuilder` → `LlmEngine.generate`, Vorschau `previewGenerate` | KI-Einstieg nutzt beides |
| Gedächtnis | `FactExtractor` liest nur Nutzernachrichten; das Tagebuch fasst Nachrichten zusammen | Einstieg wird aus dem Tagebuch herausgefiltert |

## 2. Drei getrennte Inhalte

- **Intro** (`einstieg.intro_titel`, `einstieg.intro`, höchstens 600 Zeichen, mit Absätzen): erscheint nur auf der Profilseite, nie im Chat. Die Kurzbeschreibung für die Übersicht bleibt `identitaet.kurz`, die Tags kommen wie bisher aus der Persönlichkeit.
- **Startszene** (`einstieg.szene_an`, `einstieg.szene` mit höchstens 1200 Zeichen, `einstieg.szene_position` vor/nach): wird als Erzähltext eingefügt, kursiv und ohne Blase.
- **Erste Nachricht** (`einstieg.nachricht_an`, `einstieg.nachricht` mit höchstens 600 Zeichen, `einstieg.modus` fest/KI, `einstieg.stil` mit 7 Stilen): erscheint als normale Chatblase.
- **Wiederholen** (`einstieg.wiederholen`): „bei jedem neuen Gespräch“ (Standard) oder „nur beim allerersten Gespräch“.
- Mehrzeilige Felder behalten ihre Absätze (`Kind.Text.multiline`; höchstens eine Leerzeile, nichts wird als HTML ausgewertet).
- Keiner dieser Schlüssel geht in den Profil-Prompt (getestet). Sie reisen im Export „.vera-figur“ mit.

## 3. Startlogik je Unterhaltung

Es gibt keine eigene Statusspalte. Der Zustand steht in den Nachrichten selbst:

| Zustand im Auftrag | In VERA |
|---|---|
| NOT_STARTED | Gespräch leer |
| OPENING_INSERTED | Nachricht mit `opening-scene-…` und/oder `opening-msg-…` |
| OPENING_PENDING (KI) | nur `opening-scene-…`, keine erste Nachricht und noch nichts vom Nutzer |
| OPENING_COMPLETED | `opening-msg-…` vorhanden oder Nutzer hat geschrieben |
| OPENING_FAILED | KI-Fehler: fester Text als Ersatz, sonst bleibt es bei der Szene |

- `ChatRepository.insertOpening` fügt nur in ein **leeres** Gespräch ein, in einer Transaktion. Doppeltippen, Neustart oder zwei Aufrufe ergeben nie zwei Einstiege (getestet).
- `appendOpeningMessage` reicht die KI-Nachricht nur nach, solange noch keine erste Nachricht und nichts vom Nutzer da ist.
- Bestehenden Chat wieder öffnen: Er ist nicht leer, also kommt nichts. „Neues Gespräch“ leert den Verlauf, dann kommt der Einstieg wieder (ausdrücklich neuer Verlauf).
- App-Neustart während der KI-Formulierung: Die Szene steht schon, die erste Nachricht wird beim nächsten Öffnen neu formuliert, oder es kommt der feste Text.
- Schreibt der Nutzer, während sie formuliert, wird die Formulierung abgebrochen und verworfen.
- Bei „nur beim allerersten Gespräch“ merkt sich die App das je Figur in den SharedPreferences `vera_einstieg`.

## 4. KI-Einstieg (Modus B)

- Er läuft nur über das lokale Modell, ohne Verlauf. Die Anweisung kommt aus `Opening.instruction`: in der Szene bleiben, keine erfundene gemeinsame Vergangenheit, nie intim, 1–3 Sätze mit einem Anlass zum Antworten. Persönlichkeit und Stil gehen wie immer über den Profil-Compiler ein.
- Nach 60 s, bei einem Fehler oder ohne geladenes Modell kommt der feste Text. Ist keiner eingetragen, bleibt es bei der Szene (der Editor weist darauf hin).
- Standard ist der feste Text (Modus A): ohne Wartezeit und reproduzierbar.

## 5. Sicherheit, Rollen, Gedächtnis

- Der Einstieg wird immer als `intimacy = NORMAL` gespeichert. Er öffnet keine Szene und keinen Erwachsenenmodus und ändert weder die Nähe-Stufe noch die Beziehung.
- Hinweise im Editor (`Opening.hints`):
  - intime Wörter (Warnung)
  - Romantik, obwohl sie für die Figur aus ist (Warnung)
  - eine behauptete gemeinsame Vergangenheit, obwohl unter Beziehung nichts steht (Info)
  - unbekannte Platzhalter (Info)
  - KI-Modus ohne Ersatztext (Info)
  
  Bestätigte Daten gehen immer vor.
- Rollen und Familienrollen (Rollensystem 3.1, PR #19): Sobald Rollen gespeichert sind, prüft `hints` zusätzlich, ob romantische Wörter bei Familienrollen vorkommen. Das ist mit dem Rollen-Thread abgestimmt.
- Gedächtnis: Fakten werden nur aus Nutzernachrichten gelernt, der Einstieg erzeugt also keine. Das Tagebuch lässt `opening-`-Nachrichten aus, damit eine fiktive Ausgangslage nicht als Erlebnis gilt.

## 6. Editor (Zentrale → „Ihr und sie“ → Chat-Einstieg)

- Felder mit Zeichenzähler.
- Hinweise.
- Vorschau: das Intro wie auf der Profilseite, der Einstieg wie im Chat (Szene kursiv, Nachricht als Blase).
- „Einstieg testen“ für den KI-Modus. Das läuft über `previewGenerate` und speichert nichts.
- Speichern, Verwerfen, Zurücksetzen, Versionen, Duplizieren und Export kommen wie überall aus der Zentrale.

## 7. Tests

- JVM:
  - `OpeningTest`: Plan, Platzhalter, Absätze, Schalter, nicht im Prompt, Hinweise, Export
  - `OpeningStoreTest`: nur leeres Gespräch, nie doppelt, neues Gespräch, KI-Nachricht nicht nach dem Nutzer
- Auf dem Gerät (offen):
  - neuer Chat zeigt den Einstieg; Wiederöffnen zeigt keinen zweiten
  - „Neues Gespräch“ zeigt ihn erneut
  - KI-Modus mit und ohne Modell
  - Tippen während der Formulierung
  - lange Texte, große Schrift, Dark Mode

## 8. Plan

1. Fertig: Intro, Startszene, feste und KI-formulierte erste Nachricht, Einmal-Logik, Editor, Vorschau, Profilseite.
2. Als Nächstes: mehrere Einstiegsvarianten (fest oder zufällig, nie zweimal hintereinander dieselbe).
3. Danach: Rollenprüfung, sobald Rollensystem 3.1 gemergt ist.

## Nachtrag: mehrere Einstiege

- Bis zu drei Einstiege je Figur: der Grundeinstieg plus „Einstieg 2“ und „Einstieg 3“ (Bereich „Weitere Einstiege“, je Name, Startszene, erste Nachricht, an/aus).
- „Welcher Einstieg“: *immer dieser* (Grundeinstieg) oder *abwechselnd zufällig*. Zufällig nimmt nie zweimal hintereinander denselben, solange es mehr als einen gibt. Der zuletzt gezeigte steht in `vera_einstieg` (`last_<id>`), nicht in der Datenbank.
- Position, Modus, Stil und „Wiederholen“ gelten für alle Einstiege gleich.
- Die Hinweise (Intimes, Romantik aus, unbekannte Platzhalter) prüfen alle Einstiege.
- Vorschau: Auswahl-Chips je Einstieg.

- Rollen-Prüfung (seit Rollensystem C2): Sperrt die Rolle Romantik (Familie, Schule/Kindheit; `roles.gate(id).romanceAllowed == false`), warnt der Editor bei romantischem Einstieg mit Rollennamen, und die KI-Anweisung sagt „nicht romantisch“. Die gewählte Rolle (`relationToUser`) geht als Rahmen in die KI-Anweisung; ohne gewählte Rolle kein Rahmen.
