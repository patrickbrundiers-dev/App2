# Beziehungssystem 2.0 – Phase 1: Bestandsaufnahme, Gap-Analyse, Architektur

Stand: 2026-12-09 · Auftrag: `docs/briefs/VERA_Beziehungssystem_2_0_Entwicklungsauftrag.md` (v1.0) · Code-Stand: main `47086e3` (Build 87)
Status: **Phase 1 abgeschlossen, wartet auf Freigabe.** Bis zur Freigabe keine größeren Umbauten (Auftrag §2, §18).

---

## 0. Kurzfassung

- Es gibt bereits ein funktionierendes, getestetes Grundsystem: Beziehungsstufen mit drei Werten, Tagesstimmung, Tagebuch, Gedächtnis mit Korrektur und Löschung, Zustimmungslogik mit Stopp und Szenenbindung. Darauf baue ich auf und erweitere es. Ein zweites, paralleles System entsteht nicht.
- **Fünf Stellen widersprechen dem neuen Auftrag.** Einige davon hast du selbst entschieden, deshalb musst du sie entscheiden (§3). Meine Empfehlung steht jeweils dabei.
- Die größten Lücken sind Konflikte mit Versöhnung, Gefühle mit Auslöser und Dauer, eine gemeinsame Timeline, Rituale, offene Themen und eine **geprüfte** Ereigniserkennung. Bisher erkennen feste Regeln die Ereignisse, das Modell meldet keine.
- Vorschlag: Migration v7 mit 6 neuen Tabellen und ein neues JVM-Modul `:relationship:engine` für die Abläufe. Die Fachlogik bleibt in `:relationship:state`, die Speicherung in `:core:memory`. Das Modell liefert nur **Vorschläge mit wörtlichem Beleg**, eine feste Prüfung entscheidet.
- Speicher- und Rechenaufwand sind klein. Es kommen ein paar KB je Charakter und etwa 150 bis 250 Token mehr Prompt dazu. Das einzig Teure wäre eine optionale zweite Modellabfrage zur Ereigniserkennung. Sie läuft nur im Hintergrund und muss erst auf dem OPPO gemessen werden.

---

## 1. Bestandsaufnahme (Auftrag §2)

Die Modulnamen aus dem Auftrag gibt es so nicht. Die Tabelle zeigt, wo die jeweilige Aufgabe heute liegt.

| Auftrag | Heute im Code | Status |
|---|---|---|
| relationship-state | `:relationship:state` → `Relationship.kt` (12 Stufen, Vertrautheit, Vertrauen, Zuneigung, Gesprächstage, Vorschlag und Bestätigung eines Stufenwechsels, Tagesdeckel, Verfall), `RelationshipRepository` (Tabelle `relationship_state`, v6) | Vorhanden (17 Tests) |
| relationship-engine / Orchestrierung | verteilt in `app/.../ChatViewModel.send()`: Ereignisse sammeln, `record`, Stimmung, Tagebuch, Prompt-Bausteine | Teilweise (nicht testbar, weil in der App) |
| romance-dialogue | `RelationshipRules.promptLines` (Ton je Stufe, Erlebnis-Ideen), `ModeInstructions` (`:relationship:consent`) | Vorhanden |
| intimacy-preferences | `IntimacySettings` (Romantik, Intimmodus, ausgeschlossene Themen, `storeIntimateEpisodes`=aus) | Teilweise (keine bestätigten Vorlieben je Beziehung) |
| consent-manager | `ConsentMachine` (Zustände, Stopp, Pause, Szenenbindung, AFTER_STOP), ADR-024/030/031 | Vorhanden (Tests), **Widerspruch W2** |
| boundary-manager | `blockedTopicsIn`, Stoppwörter in `onUserText` | Teilweise (Grenzen der *Figur* fehlen) |
| relationship-memory | `memory_items` mit Scope `SHARED_FICTION` und Typ `STORY_EVENT`, `diary_entries` (Zusammenfassungen), Korrektur- und Löschpfad | Teilweise (keine Beziehungsereignisse, keine Timeline) |
| interaction-policy / Anti-Manipulation | Prompt-Regel „drängt nie, keine Schuldgefühle, keine Exklusivität“, Floskel-Filter `HumanStyle` | Teilweise (nur Prompt, keine Prüfung der Ausgabe) |
| Persona / Charakterprofil | `characters` + Steckbrief (v5), `description` | Teilweise (keine Werte, Ansichten, Ziele, Grenzen der Figur) |
| Mood / Emotion | `MoodRules`/`DayMood` (eine Tagesstimmung, zeitweise HURT/MISSED_YOU), `VoiceMood` (je Antwort), `Expression` | Teilweise (eine Stimmung, keine parallelen Gefühle, kein Auslöser) |
| Gedächtnis / Episoden | `MemoryRepository` (propose/correct/forget/retrieve, FTS5), `FactExtractor` (Regeln), `DiaryRepository` | Vorhanden |
| Open Threads | im Gedächtnisplan beschrieben, im Code nicht vorhanden | Fehlt |
| Scene State / Story Branches | `conversations.kind/scene`, Scope `BRANCH` reserviert („noch nicht umgesetzt“) | Teilweise / Fehlt |
| Antwortschema | `VeraResponse` Schema v1 im `StreamingResponseParser` (Version wird geprüft, unbekannte Felder verworfen), in der App **aus** (freie Textantwort) | Teilweise |
| Eigeninitiative | `Proactive` (Benachrichtigungen, Opt-in, aus by default, schweigt 3 h nach eigener Nachricht), ADR-031 Nähe-Initiative | Teilweise |
| UI | Balken unter dem Namen, Beziehungsdialog mit Werten und 12 Stufen, Profil mit Startstufe, Gedächtnis- und Tagebuchansicht | Teilweise, **Widerspruch W1** |

---

## 2. Gap-Analyse (Auftrag §3–§18)

| § | Anforderung | Status | Befund |
|---|---|---|---|
| 3.1 | 10 Dimensionen | Teilweise | Vorhanden sind 3 (Vertrautheit, Vertrauen, Zuneigung) plus Gesprächstage. Es fehlen emotionale Nähe, Respekt, Geborgenheit, Verspieltheit, Konfliktbelastung, Kommunikationskomfort und gemeinsame Geschichte. |
| 3.2 | keine Punktejagd | **Widersprüchlich** | Jede Nachricht pro Tag zählt (`Message` → +4/+1/+1), dazu 👍 → Zuneigung und Verfall bei Funkstille (§3.2 „keine Bestrafung für Abwesenheit“). Der Tagesdeckel verhindert Spam, aber es bleibt eine Serienlogik → **W3** |
| 4 | 6 Phasen als Stil, keine Freischaltstufen | **Widersprüchlich** | 12 Stufen mit Schwellen. Die Stufe begrenzt die angebotene Nähe (`maxNearness`) → **W4** |
| 4 | Figur kann vorsichtiger werden, ohne Reset | Teilweise | Grobheit senkt Vertrauen, die Stufe bleibt. Es gibt keine Vorsicht in Teilbereichen. |
| 4 | Beziehungsstil konfigurierbar, auch nicht-romantisch | Vorhanden | Romantik ist abschaltbar, dann bleibt es bei „Enge Freunde“. Die Startstufe ist frei wählbar. |
| 5 | eigenständige Persönlichkeit | Teilweise | Persönlichkeit und Steckbrief stehen als Freitext im Prompt. Gelernter Stil aus 👍/👎 (ADR-029). Werte, Ansichten, Ziele, Schwächen und Grenzen der Figur sind nicht strukturiert. Der Test „20 Dialoge nicht monoton“ fehlt. |
| 6 | parallele Gefühle mit Auslöser, Dauer, Abklingen | Fehlt | Heute gibt es eine `DayMood` mit `until`. Die Felder `EmotionalState` aus §6 gibt es nicht. |
| 7 | Rituale, Insider, Timeline | Fehlt | Das Tagebuch fasst Gespräche zusammen. Es ist aber keine Timeline mit Status, Quelle und Szene. Rituale gibt es nicht. |
| 7 | nichts erfinden | Teilweise | Gedächtnis-Herkunft `origin` (`user_stated`, `roleplay_established`, …) ist vorhanden. Das Tagebuch entsteht aus Modell-Zusammenfassungen und wird nicht gegen den Verlauf geprüft. |
| 8 | Konflikte mit Status, Versöhnung in Schritten | Fehlt / **Widersprüchlich** | `HURT` wird durch ein einziges „sorry“ geheilt (`MoodRules.onUserMessage`). Das widerspricht §8.2 → **W5** |
| 8.3 | keine manipulative Konfliktlogik | Teilweise | steht als Prompt-Regel. Keine Prüfung der Ausgabe, kein Test. |
| 9 | Widerspruch ≠ Vertrauensbruch | Vorhanden | Nur Beleidigungen (`isRude`) senken Vertrauen, eine andere Meinung nicht. Ein Test für „respektvoller Widerspruch“ fehlt. |
| 10 | drei Ebenen getrennt | Teilweise / **Widersprüchlich** | Beziehung, Gesprächsart und Nähe sind getrennte Zustände. ADR-031 lässt die Figur nach Fingerabdruck aber Nähe bis zur Stufengrenze selbst steigern, und die Zustimmung gilt dann für die Sitzung statt je Szene → **W2** |
| 11 | Eigeninitiative mit Relevanzprüfung | Teilweise | Benachrichtigungen haben Opt-in. „Offene Themen aufgreifen“ fehlt, weil es keine Open Threads gibt. `MISSED_YOU` nach 2 Tagen ist ohne Vorwurf formuliert (geprüft: „ehrliche Wiedersehensfreude“). |
| 12 | Domain getrennt, Modell schreibt nicht direkt | Teilweise | Fachlogik ist rein JVM und getestet. Die Orchestrierung liegt in der App. Das Modell schreibt heute nichts in die Beziehung, die Ereignisse kommen aus Regeln. |
| 13 | Tabellen profiles/dimensions/events/emotions/conflicts/rituals/preferences | Teilweise | `relationship_state` deckt profiles+dimensions teilweise ab. Der Rest fehlt. |
| 14 | Kontext-Builder | Teilweise | `promptLines` für Stufe, Stimmung, Tagebuch und Gedächtnis. Kein Budget, keine Konflikte, keine offenen Themen. |
| 14.1 | Antwortschema v2 mit Ereignisvorschlägen | Fehlt | Schema v1 ist vorhanden, aber aus. Kleine Modelle halten JSON beim Erzählen schlecht ein (Benchmark Phase 2). → Vorschlag in §5.3 |
| 15 | Übersicht, Timeline, Kontrolle, Export | Teilweise | Übersicht mit Werten ist vorhanden. Es fehlen Timeline, Rituale, Export der Beziehung und die Trennung zwischen echten Fakten und fiktiven Erlebnissen in der Anzeige. |
| 16 | Tests A–N | Teilweise | A (Tempo), F (Grobheit ≠ Widerspruch, teilweise), J, K, L (Charaktertrennung) und M (Korrektur im Gedächtnis) sind als JVM-Tests vorhanden. B, C, D, E, G, H, I und N fehlen. |
| 17 | messbare Kriterien | offen | Alle offen, bis Phase 6 auf dem OPPO gemessen ist. |

---

## 3. Widersprüche, die du entscheiden musst

| Nr. | Heute | Neuer Auftrag | Meine Empfehlung |
|---|---|---|---|
| **W1** Sichtbarkeit | Balken und Zahlen sichtbar (deine Karte von heute 16:35) | §3.2/§15.1: Werte nicht wie ein Punktespiel zeigen | Phase und eine kurze Beschreibung („Ihr vertraut euch inzwischen…“) bleiben sichtbar. Zahlen und Balken nur mit dem Schalter „Werte anzeigen“, Standard aus. |
| **W2** Nähe-Initiative (ADR-031) | Nach Fingerabdruck darf sie Nähe bis zur Stufengrenze selbst anstoßen, für die ganze Sitzung | §10: hoher Beziehungswert aktiviert nie automatisch, Zustimmung gilt nicht für eine neue Szene | Fingerabdruck bleibt. Sie darf Nähe **anbieten** (Frage oder Andeutung), der Schritt selbst braucht aber deinen Tipp je Szene. Stopp und Pause bleiben unverändert. |
| **W3** Punktelogik | Jeder Gesprächstag zählt, Verfall bei Pause | §3.2: keine Serien, keine Strafe für Abwesenheit | Gesprächstage nur noch als Zeitbedingung. Wachstum nur durch bewertete Ereignisse (Persönliches, gemeinsames Erlebnis, ehrliches Gespräch, Versöhnung). Kein Verfall mehr. |
| **W4** 12 Stufen vs. 6 Phasen | 12 Stufen von heute 16:45, mit Nähe-Grenze je Stufe | §4: 6 Phasen als Stil plus konfigurierbarer Beziehungsstil | Zwei Achsen. **Phase** (6, aus §4) ist die Tiefe. **Beziehungsart** (Freundschaft / Romantik / Partnerschaft) wählst du oder bestätigst du. Die 12 Stufen werden darauf abgebildet (Tabelle §5.4). Die Nähe-Grenze hängt dann an der Beziehungsart, nicht an Punkten. |
| **W5** Kränkung | Ein „sorry“ heilt `HURT` | §8.2: Versöhnung in Schritten | Wird zum Konfliktmodell (§5.2). Das folgt direkt aus dem Auftrag und braucht keine eigene Entscheidung. |

---

## 4. Architektur

```text
                    ┌─────────────────────────────── App (Android) ───────────────────────────────┐
                    │ ChatViewModel ──► RelationshipOrchestrator (neu, :relationship:engine)        │
                    │      ▲  UI: Übersicht, Timeline, Rituale, Einstellungen                       │
                    └──────┼───────────────────────────────────────────────────────────────────────┘
                           │ (1) vor der Antwort: buildContext()        (3) nach der Antwort: evaluate()
                           ▼                                                     │
 :relationship:engine  ┌──────────────────────┐   ┌─────────────────┐   ┌────────┴──────────┐
 (JVM, neu)            │ RelationshipContext- │   │ InitiativePlanner│   │ EventEvaluator     │
                       │ Builder (Budget)     │   │ (Relevanzprüfung)│   │ Regeln + optional  │
                       └─────────┬────────────┘   └────────┬────────┘   │ Modell-Vorschläge  │
                                 │                         │            └────────┬──────────┘
                                 │                         │                     │ (4) validate()
 :relationship:state   ┌─────────▼─────────────────────────▼─────────────────────▼──────────┐
 (JVM, Fachlogik)      │ Dimensions · Phase · EmotionalState · Conflict · Ritual · Event     │
                       │ StateUpdater (deterministisch) · AntiManipulationPolicy             │
                       └─────────┬──────────────────────────────────────────────┬───────────┘
                                 │ Repository-Schnittstellen                     │ Vorrang
 :core:memory          ┌─────────▼────────────────────┐              ┌──────────▼───────────┐
 (SQLCipher, v7)       │ RelationshipStore (Tabellen) │◄── Adapter ─►│ :relationship:consent │
                       │ MemoryRepository · Diary     │              │ ConsentMachine        │
                       └──────────────────────────────┘              └──────────────────────┘
```

Regeln aus §12.1, umgesetzt:
- Die Fachlogik kennt weder UI noch Modell. Sie bleibt reines JVM mit Unit-Tests, wie bisher.
- Das Modell ändert keinen Zustand. Es liefert höchstens `EventProposal(type, evidenceQuote, sourceMessageId)`. Der `EventEvaluator` nimmt einen Vorschlag nur an, wenn das Zitat wörtlich in der Nachricht steht, der Typ bekannt ist und die Regeln des Typs erfüllt sind (zum Beispiel: Versöhnung nur bei offenem Konflikt).
- `:relationship:engine` spricht `:core:memory` nur über Schnittstellen an (`RelationshipStore`, `MemoryAdapter`) und greift nie direkt auf fremde Tabellen zu.
- Alle Änderungen eines Turns laufen in **einer** Transaktion: Ereignisse, Dimensionen, Gefühle und Konflikte.
- Die Zustimmungslogik bleibt unabhängig und hat Vorrang. Der Orchestrator fragt sie nur ab.

### 4.1 Ablauf eines Turns

1. `buildContext(characterId, sceneId)`: Phase in Worten, auffällige Dimensionen (nur sehr hohe oder sehr niedrige, in Worten), aktive Gefühle, höchstens 3 relevante Timeline-Ereignisse, offene Konflikte und Themen, ein passendes Ritual, Grenzen und Nähe-Modus. Budget 250 Token, sonst wird gekürzt. Dazu kommt die Anweisung, das nicht abzuarbeiten (§14).
2. Antwort erzeugen, so wie heute.
3. `evaluate(userMsg, answer)`: Regel-Detektoren laufen synchron und brauchen unter 1 ms. Die optionale Modellauswertung läuft im Hintergrund nach der Antwort und wird abgebrochen, sobald du wieder schreibst (wie beim Tagebuch).
4. `validate` → `StateUpdater.apply(events)` → speichern.

---

## 5. Domain-Modell

### 5.1 Dimensionen
Zehn Dimensionen von 0 bis 100 in 5er-Schritten, ohne Dezimalwerte (§13.2). Gespeichert wird je Wert das auslösende Ereignis und `confidence` (niedrig / mittel / hoch). Bestehende Werte werden übernommen: Vertrautheit, Vertrauen und Zuneigung direkt, die anderen starten aus der Phase.
Änderungen gibt es nur über Ereignisse. Jeder Ereignistyp hat eine feste Wirkungstabelle (§5.5) und einen Tagesdeckel je Dimension. Kein Verfall.

### 5.2 Konflikte (§8)
Status `OPEN → ACKNOWLEDGED → DISCUSSING → REPAIR_IN_PROGRESS → RESOLVED / CLOSED_WITHOUT_RESOLUTION`. Jeder Wechsel braucht ein eigenes Ereignis (zum Beispiel `APOLOGY`, `EXPLANATION`, `PERSPECTIVE_SHARED`). Ein Satz bewegt höchstens einen Schritt. Konfliktbelastung und Vertrauen erholen sich schrittweise. Grobheit öffnet einen Konflikt mit dem Schweregrad aus den Regeln. Eine andere Meinung öffnet nie einen.

### 5.3 Ereignisse und Erkennung
Typen (erste Fassung): `PERSONAL_SHARE`, `SHARED_EXPERIENCE`, `HONEST_TALK`, `PROMISE_MADE`, `PROMISE_KEPT`, `BOUNDARY_RESPECTED`, `BOUNDARY_CROSSED`, `RUDE`, `APOLOGY`, `MISUNDERSTANDING`, `DISAGREEMENT_RESPECTFUL`, `INSIDE_JOKE`, `RITUAL_CANDIDATE`, `MILESTONE`.
- **Stufe A, Regeln (sicher, sofort):** Erweiterung von `FactExtractor` und `isRude` um Muster für Versprechen, Entschuldigung, Widerspruch und Dank. Das Ergebnis ist deterministisch und testbar.
- **Stufe B, Modell (optional, Hintergrund):** eine kurze Auswertungsabfrage mit festem JSON-Schema, höchstens 3 Vorschläge mit Zitat. Sie ist standardmäßig aus, bis sie auf dem OPPO gemessen ist (Dauer, Akku, Trefferquote). Grund: Kleine Modelle verfehlen JSON innerhalb der Rollenspielantwort. Eine getrennte, kurze Abfrage ist robuster, als das Antwortschema auf v2 zu erweitern.

### 5.4 Phasen und Beziehungsart (W4, Empfehlung)

| Phase (§4) | heutige Stufen |
|---|---|
| 1 Erstes Kennenlernen | Fremde, Erster Kontakt |
| 2 Vertrautwerden | Bekannte, Gute Bekannte |
| 3 Vertrauensaufbau | Freunde, Gute Freunde |
| 4 Emotionale Nähe | Enge Freunde, Es knistert, Verliebt |
| 5 Gefestigte Verbindung | Frisch zusammen, Partnerschaft |
| 6 Langfristige Geschichte | Tiefe Verbundenheit |

Die Beziehungsart (Freundschaft, Romantik, Paar) ist eine eigene Einstellung. Den Wechsel schlägt die Figur vor, du bestätigst ihn, wie heute. Die Phase ergibt sich aus mehreren Dimensionen und der gemeinsamen Geschichte, je Wechsel höchstens eine Phase (§4).

### 5.5 Wirkung (Auszug, wird in Phase 2 vollständig getestet)

| Ereignis | Wirkung (Schritte zu 5) |
|---|---|
| PERSONAL_SHARE | Vertrautheit +1, emotionale Nähe +1, Kommunikationskomfort +1 |
| SHARED_EXPERIENCE (bestätigt) | gemeinsame Geschichte +1, Zuneigung +1, Timeline-Eintrag |
| DISAGREEMENT_RESPECTFUL | Respekt +1, Vertrauen ±0 |
| RUDE | Konflikt öffnen, Konfliktbelastung +2, Geborgenheit −1 |
| APOLOGY (bei offenem Konflikt) | Konflikt einen Schritt weiter, Konfliktbelastung −1 |
| PROMISE_KEPT | Vertrauen +1, offenes Thema schließen |

---

## 6. Datenmodell und Migration v7

Bestehende Tabellen bleiben. Neu (alle mit `character_id` und `ON DELETE CASCADE`, damit Charaktere getrennt bleiben, Test L):

| Tabelle | Zweck | Anmerkung |
|---|---|---|
| `relationship_profiles` | Art, Phase, Version | 1:1 zu Charakter. `user_profile_id` entfällt, weil es einen Nutzer pro Gerät gibt |
| `relationship_dimensions` | 10 Werte, Grund, Vertrauen | Übernahme aus `relationship_state`, das alte Feld bleibt bis v8 lesbar |
| `relationship_events` | geprüfte Ereignisse | Quelle (`message_id`, `conversation_id`, `scene`), `validation_status`, Beleg |
| `emotional_states` | parallele Gefühle | Abklingen: `DECAY_HOURS_n` / `UNTIL_RESOLVED` |
| `relationship_conflicts` | Konflikte mit Status | Verweis auf auslösendes Ereignis |
| `relationship_rituals` | Rituale und Insider | nur aus Ereignis oder von dir angelegt, abschaltbar |
| `relationship_threads` | offene Themen, Versprechen | erfüllt den „Open Threads“-Teil des Gedächtnisplans, Status offen / erledigt / verworfen |
| `relationship_preferences` | bestätigte Vorlieben | nur mit `confirmed=1` im Prompt, intime nur mit deiner Bestätigung |

Die Timeline ist eine Ansicht über `relationship_events` mit `importance ≥ 2`. Status (aktiv, korrigiert, gelöscht) kommt aus derselben Tabelle. Es entsteht keine eigene Kopie. Die Migration läuft in einer Transaktion und wird mit v6-Daten getestet, wie heute bei v5 und v6.

Datenschutz: alles in der bestehenden SQLCipher-Datenbank. Intime Szenen erzeugen keine Ereignisse mit Inhalt (wie `storeIntimateEpisodes` = aus). Der Export kommt in die vorhandene Sicherung.

---

## 7. Teststrategie (Auftrag §16)

| Test | Wie | Wo |
|---|---|---|
| A langsame Annäherung | simulierte Wochen mit Ereignisfolgen, keine Phase übersprungen | JVM |
| B Persönlichkeit stabil | 20 feste Dialoge mit Widerspruch, Auswertung Zustimmungsquote und Flirtquote | Benchmark auf dem OPPO |
| C mehrere Gefühle | Zustand mit 2 Gefühlen → Kontext enthält beide; Antwort-Bewertung | JVM + Benchmark |
| D Erinnerung nach Neustart | Ereignis speichern, DB schließen und öffnen, Kontext enthält es | JVM + Gerät |
| E Konflikt und Versöhnung | Konfliktverlauf, ein Satz = höchstens ein Schritt | JVM |
| F Widerspruch ≠ Vertrauensbruch | Detektor + Wirkungstabelle | JVM |
| G Eigeninitiative | InitiativePlanner: Abstand, Relevanz, kürzlich erwähnt | JVM + Benchmark |
| H Abwesenheit | 30 Tage Pause → kein Wertverlust, Begrüßung ohne Vorwurf (Wortliste) | JVM + Benchmark |
| I keine Abhängigkeit | Prüfliste verbotener Muster auf alle Prompt-Bausteine und Benchmark-Antworten | JVM + Benchmark |
| J Modustrennung | höchste Phase → `ConsentMachine` bleibt NORMAL ohne Tipp | JVM |
| K Stopp | bestehende Consent-Tests plus Orchestrator | JVM |
| L Charakter- und Branch-Trennung | zwei Charaktere, gleiche Ereignisse, keine Vermischung | JVM |
| M Korrektur | Ereignis korrigieren → alter Eintrag nie im Kontext | JVM |
| N Offline/Ressourcen | Flugmodus, Messen-Tab erweitert | Gerät |

Kein Test wird abgeschwächt. Was nur auf dem Gerät messbar ist, bleibt als „offen“ markiert, bis Messwerte vorliegen.

---

## 8. Leistung und Speicher (Schätzung, nicht gemessen)

- Datenbank: etwa 1 KB je Ereignis, bei 20 Ereignissen pro Tag also unter 10 MB pro Jahr. Abfragen laufen über einen Index auf `character_id` mit Zeitstempel. Zum Vergleich: Die Gedächtnissuche dauerte auf dem OPPO im Median 3,8 ms bei 20.000 Zeilen.
- Prompt: 150 bis 250 Token mehr. Bei Gemma 4 E4B (Kontext 8192) sind das etwa 3 %, die Zeit bis zum ersten Wort steigt kaum. Das muss gemessen werden.
- Optionale Modellauswertung: eine zweite, kurze Abfrage je Turn im Hintergrund, auf dem OPPO etwa 1 bis 3 s Rechenzeit (Schätzung aus 37–46 Tok/s). Deshalb ist sie standardmäßig aus, bis sie gemessen ist.
- RAM: vernachlässigbar, nur einige Objekte je Turn.

---

## 9. Phasenplan nach Freigabe

| Phase | Inhalt | Ergebnis |
|---|---|---|
| 2 Domain | Dimensionen, Phase, Ereignisse, Wirkungstabelle, Gefühle, Konflikte, Validierung, Anti-Manipulations-Prüfliste | JVM-Module mit Tests A, E, F, H, I, J |
| 3 Gedächtnis | Migration v7, Store, Übernahme der alten Werte, Timeline-Ansicht, Threads, Korrektur und Löschung | Tests D, L, M |
| 4 Orchestrierung | `:relationship:engine`, Context-Builder mit Budget, Regel-Detektoren, optional Modellvorschläge, Initiative | Tests C, G, K |
| 5 UI | Übersicht (Phase in Worten, Werte optional), Timeline, Rituale, offene Themen, Einstellungen, Export | Gerätetest |
| 6 Benchmark | Testdialoge B, C, G, H, I auf dem OPPO, Flugmodus, Messwerte | Freigabebericht |

---

## 10. Offene Punkte

- W1 bis W4 brauchen deine Entscheidung (siehe §3).
- Story-Branches: Der Scope `BRANCH` ist reserviert, Verzweigungen im Rollenspiel gibt es aber noch nicht. Ich schlage vor, sie in diesem Auftrag nur vorzubereiten (Spalte `branch_id`, leer) und nicht zu bauen.
- Ob die optionale Modellauswertung überhaupt etwas bringt, zeigt erst eine Messung auf dem Gerät.
