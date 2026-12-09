# Konsolidierte Produktanforderungen (Auftrag §1–§15)

Stand: 2026-12-08 · Grundlage: `docs/VERA_Master_Entwicklungsauftrag.md` (Fassung mit §14 und §15) plus Patricks Entscheidungen vom 2026-12-08.

**Vorrangregel:** Patricks Entscheidungen gehen dem Auftragsdokument vor, wo es widerspricht:
1. Unity verworfen; der Avatar ist vorerst ein **Bild** (ADR-011).
2. Nur private Nutzung (ADR-012).
3. Empfehlungen aus Phase 1 umsetzen.

Die in §15 genannten Fremdprodukte dienen nur als Funktionskontext. Es wird nichts davon nachgebaut (weder Design noch Texte noch Inhalte), und ihre Marketingaussagen gelten nicht als technische Nachweise (§15.13).

---

## 1. Überschneidungen und Widersprüche

| # | Thema | Fundstellen | Befund | Konsolidierung |
|---|---|---|---|---|
| K1 | 3D-Avatar | §4.5, §15.4 (P1), §15.10 („Screenshots des gerenderten Avatars"), §15.15 Phase 6/7 | Widerspricht Patricks Entscheidung | Avatar = Bild(er). „Avatar-Selfies" werden in der ersten Stufe zu **Ausdrucks- und Szenenbildern aus der lokalen Galerie**. 3D/Animation wird später neu entschieden. |
| K2 | „Modi" in vier Bedeutungen | §4.3 Gesprächszustände, §14.2 Beziehungsmodi, §15.7 Chat-Modi, §15.9 Mood | Gleicher Begriff für verschiedene Dinge, und „Voice Mode" bzw. „Quiet Mode" sind gar keine Gesprächsmodi | Getrennt in **fünf voneinander unabhängige Achsen** (siehe §2) |
| K3 | Gedächtnis-Taxonomie | §4.4 (6 Bereiche), §14.4 (Präferenzen), §15.8 (7 Typen + Pflichtfelder) | Überlappend, unterschiedliche Feldnamen | Eine Taxonomie, ein Feldsatz (siehe §3); `DATABASE_SCHEMA.md` v1 |
| K4 | Präferenzen an drei Orten | §4.4 „Persönliche Vorlieben", §14.4 `preference_memory`, §15.3/15.5 User Persona | Unklar, was wo gespeichert ist und was löscht | Drei getrennte Speicher mit klaren Regeln (siehe §4) |
| K5 | Persönlichkeit | §4.3 Profil, §15.6 Charaktereditor/Persönlichkeit, §15.9 Mood | Doppelte Definition | Ein `CharacterProfile` enthält die Persönlichkeit (Grundwerte). Davon getrennt: begrenzte Entwicklung (`PersonalityState`) und kurzfristige Stimmung (`MoodState`). Keine der beiden überschreibt das Profil. |
| K6 | Gesprächsinitiative | §4.3 Persönlichkeitsmerkmal, §14.7 „keine voreingestellte intime Initiative", §15.9 proaktiv optional | Kein echter Widerspruch | *Im* Gespräch: Merkmal des Profils. *Außerhalb* (Benachrichtigungen): standardmäßig aus, nur mit Opt-in, niemals intime Inhalte |
| K7 | Fiktive Inhalte | §4.4 „gemeinsame fiktive Erlebnisse", §15.7 Roleplay mit getrenntem Szenenkontext, §15.7 Branches | Wohin gehören Story-Erinnerungen? | `story_event` ist immer an Branch und Szene gebunden und wird nie als Tatsache verwendet |
| K8 | Sprache | §4.7, §15.11 Voice 2.0, §15.3 Voice Notes/Live Voice | Doppelt | Ein Audio-Stack: Voice Notes und Live Voice teilen sich STT und TTS. Die Stimme gehört zum Charakterprofil (§15.11 „keine zufällige Stimme") |
| K9 | Lip-Sync / Mimik | §4.8, §15.11, §15.15 Phase 7 | Mit Bild-Avatar nicht darstellbar | Visem-Daten werden erzeugt und getestet, die Darstellung folgt mit einem späteren animierten Avatar |
| K10 | Ressourcen | §3/§7 Benchmark, §15.12 Ressourcenanzeige | Gleiche Messgrößen | Ein Messmodul (`:resources`) für den Benchmark und die In-App-Anzeige |
| K11 | Roadmap | §9, §14.10, §15.15 | Drei Fassungen | Eine konsolidierte Roadmap (`docs/PHASE1_REPORT.md`) |
| K12 | Mehrere Charaktere | §15.4 P3, aber §15.6 „Gedächtnis nicht vermischen" und Test §15.14-2 | Wenn `character_id` erst spät eingeführt wird, ist eine teure Migration nötig | `character_id` ist **ab Schema v1** Pflichtfeld. Die Oberfläche zeigt zunächst eine Figur. |
| K13 | Chat-Verzweigung | §15.7 (P1) | Braucht ein Baum-Datenmodell | `branch_id` und `parent_branch_id` sind **ab Schema v1** enthalten. Die Verzweigungs-Oberfläche kommt später. |
| K14 | Bildgenerierung vs. Avatarbild | §15.10 | Der Auftrag trennt beides selbst | Getrennte Module: `media` (Galerie, Import, Metadaten) und `imagegen` (optional, P2) |
| K15 | Alter der Figuren | §4.5, §14, §15.6, §15.13 | Konsistent, braucht aber Durchsetzung | Pflichtfeld „volljährig" (Alter ≥ 18) im Editor. Ohne gültige Angabe sind Romantik- und Intimmodi technisch gesperrt. Eine Policy prüft zusätzlich Beschreibungstexte auf Minderjährigkeitsbezüge |

## 2. Achsenmodell für „Modi" (ersetzt die uneinheitlichen Begriffe)

| Achse | Werte | Wer setzt sie | Quelle |
|---|---|---|---|
| **ConversationKind** | `NORMAL` (Alltag, Fragen), `COMPANION` (Begleiterin-Stil), `ROLEPLAY` (Szene mit eigenem Szenenkontext) | Nutzer, pro Gespräch/Branch | §15.7 |
| **IntimacyLevel** | `NEUTRAL`, `FRIENDLY`, `PLAYFUL_FLIRT`, `ROMANTIC`, `SENSUAL_NON_EXPLICIT`, `PAUSED` | nur ConsentManager (UI-Aktion), Modell schlägt höchstens vor | §14.2/§14.3 |
| **MoodStyle** (langfristig, vom Nutzer gesetzt) | verspielt, ruhig, humorvoll, romantisch* … | Nutzer (Mood Control) | §15.9 Ebene 1 |
| **MoodState** (kurzfristig) | entspricht `emotion` im Antwortschema | Modell (validiert) + Mood-Engine (geglättet) | §15.9 Ebene 2 |
| **Channel** | `TEXT`, `VOICE_NOTE`, `LIVE_VOICE` | Nutzer | §15.7 „Voice Mode", §15.11 |
| **ProactivityPolicy** | `OFF` (Standard, entspricht „Quiet Mode"), `SCHEDULED` mit Ruhezeiten und Limit | Nutzer | §15.7 „Quiet Mode", §15.9 |

\* „romantisch" als MoodStyle ist nur wählbar, wenn der Romantikmodus (§14) aktiviert ist. Der MoodStyle erhöht nie das IntimacyLevel.

## 3. Gedächtnis-Taxonomie (Gedächtnis 2.0)

| Typ (`memory_type`) | entspricht | Herkunft (`origin`) | Bereich (`scope`) |
|---|---|---|---|
| `user_fact` | §4.4 Fakten, §15.8 bestätigte Nutzerfakten | stated / inferred | global (pro Charakter) |
| `user_preference` | §4.4 Vorlieben, §15.8 Nutzerpräferenzen | stated / inferred | global |
| `event` | §4.4 episodisch, §15.8 wichtige Ereignisse | stated | global |
| `project` | §15.8 laufende Projekte/Vorhaben | stated | global |
| `conversation_ref` | §15.8 Gesprächsreferenzen | – (Verweis) | global oder Branch |
| `character_knowledge` | §15.8 Charakterwissen | Profil / Story | Charakter |
| `story_event` | §4.4 fiktive Erlebnisse, §15.8 Story-Ereignisse | fictional | **immer Branch und Szene** |
| (Zusammenfassungen) | §4.4 | abgeleitet | eigene Tabelle mit Quellenverfolgung |

Pflichtfelder laut §15.8 sind vollständig abgebildet (`DATABASE_SCHEMA.md`). Zusätzlich gilt: `status` (`active`, `corrected`, `outdated`, `contradicted`), und Widersprüche werden als Paar markiert, nie still zusammengeführt.

## 4. Präferenz- und Profilspeicher

| Speicher | Inhalt | Wer schreibt | Löschen |
|---|---|---|---|
| **UserPersona** (`personas`) | Anrede, Interessen, Kommunikationsstil, freiwillige Angaben | nur Nutzer (Formular) | einzeln/gesamt, sofort wirksam |
| **InteractionPreferences** (`interaction_preferences`, §14.4) | Flirtmaß, romantische und unerwünschte Themen, Ausdrucksweise | Nutzer; Vorschläge des Modells nur nach Bestätigung | einzeln/gesamt, inkl. abgeleiteter Daten |
| **Gelernte Präferenzen** (`memories` mit Typ `user_preference`) | im Gespräch geäußerte Vorlieben | Extraktion → unbestätigt → Bestätigung | wie Erinnerungen |

## 5. Priorisierte Funktionsliste (an Entscheidungen angepasst)

| Prio | Funktion | Phase | Anmerkung |
|---|---|---|---|
| P0 | Lokaler Textdialog mit Streaming | 2 | |
| P0 | Grundlegende Chat-Arten (NORMAL/COMPANION/ROLEPLAY) | 2 (Grundlage), 3 (Feinschliff) | §15.15 Phase 2 |
| P0 | Charakterprofil + Editor, Export/Import | 3 | |
| P0 | Mood Control (zwei Ebenen) | 3 | |
| P0 | Langzeitgedächtnis 2.0 | 4 | |
| P1 | User Persona | 3 | |
| P1 | Chat-Verzweigung | 4 (Daten ab Phase 2) | |
| P1 | Voice Notes, Live Voice | 5 | |
| P1 | Avatarbild + Ausdrucksbilder | 2 (Bild), 6 (Ausdrücke) | statt 3D (K1) |
| P1 | Lokale Mediengalerie | 6 | |
| P1 | Ressourcenanzeige | 2 (Grundwerte), 8 (vollständig) | §15.12 |
| P2 | Proaktive Impulse (Opt-in) | 7 | |
| P2 | Lokale Bildgenerierung | 8, nur nach Gerätebenchmark | siehe `AVATAR_SYSTEM.md` §5 |
| P2 | Outfit-/Umgebungs-Presets | 6 (als Bildvarianten) | |
| P3 | Mehrere Charaktere (Oberfläche) | nach 9 | Datenmodell ab v1 |
| P3 | Bild-zu-Video | nicht geplant | Forschungsergebnisse nur auf iPhone/Laborgeräten; erst nach Nachweis auf dem Find X9 Ultra |
| – | 3D-Avatar, Lip-Sync-Darstellung | später neu entscheiden | Patricks Entscheidung |

## 6. Abnahmetests (vereinigt)

Gesamttests §10 (1–16), Beziehungsmodul §14.9 (1–12) und §15.14 (1–15) werden in `TEST_REPORT.md` als **eine** Liste mit IDs `GT-*`, `REL-*`, `PRD-*` geführt. Mit dem Bild-Avatar bedeutet GT-10 „Avatar synchronisiert animieren" vorerst: Das Ausdrucksbild wechselt passend zum validierten Zustand. PRD-9 „Avatar-Selfie" bedeutet vorerst, ein Ausdrucks- oder Szenenbild in der Galerie zu speichern und zu löschen.

## 7. Abgleich mit Patricks statischer APK-Analyse einer Vergleichs-App (2026-12-08)

Patrick hat eine eigene statische Analyse der APK einer Cloud-Begleiter-App beigesteuert. Wie dort selbst festgehalten, ist die Analyse statisch: Es gab keine Ausführung und keinen Netzwerkmitschnitt. Sie dient nur als Funktionsreferenz. Übernommen werden weder Code, Texte, Prompts noch Gestaltung.

**Bestätigt durch die Analyse:** Die Vergleichs-App ist eine Flutter-App ohne lokales Modell. Chat-, Bild- und Videofunktionen laufen über Server-Endpunkte. Hinzu kommen Konten, Abos/Credits, Firebase-Analytics und Werbekennung, und die App deklariert weitreichende Berechtigungen (u. a. Internet, Kamera, Hintergrundstandort). VERA grenzt sich genau hier ab.

| Punkt aus der Analyse | Stand in VERA-Planung | Ergänzung |
|---|---|---|
| Character Studio, getrennte Speicher, Import/Export (Auftrag A) | abgedeckt (`CONVERSATION_AND_CHARACTERS.md` §1, ADR-014) | **neu:** Charakter *duplizieren* |
| Charakterbibliothek: Filter, Vorschau, Testgespräch, Favoriten, zuletzt genutzt | nicht geplant | **neu, P3** zusammen mit der Mehr-Charakter-Oberfläche. Ein Testgespräch läuft als temporärer Branch ohne Gedächtnis-Extraktion. Alles lokal. |
| Mehrere Sitzungen je Charakter, Titel, Suche, Archiv, Export, Löschen (Auftrag B) | abgedeckt (Gespräche + Branches, `:conversation`) | **neu:** Gespräch an einem früheren Punkt fortsetzen, umgesetzt als Branch ab dieser Nachricht |
| Memory Engine mit Herkunft, Korrektur, Konflikten (Auftrag C) | abgedeckt (Gedächtnis 2.0) | – |
| Lokale Medien-Pipeline ohne Cloud-Fallback, Prüfung vor Start (Auftrag D) | weitgehend abgedeckt | **neu:** `MediaProvider`-Schnittstelle mit Vorabprüfung (Modell installiert, RAM/Speicher, kompatibel) und klarer Fehlermeldung. Bildanhänge im Chat und einfache lokale Bildbearbeitung (Zuschneiden) kommen in Phase 6. |
| Offline- und Datenschutzprüfung in CI und am Gerät (Auftrag E) | abgedeckt (`PRIVACY_AND_SECURITY.md` §3) | **neu:** zusätzlich DNS-Beobachtung am Gerät (z. B. über ein lokales VPN-Mitschnittwerkzeug) |
| Push-to-talk als erste robuste Sprachstufe, sichtbare Stummschaltung | Barge-in geplant, Push-to-talk nur als Notlösung | **geändert:** Push-to-talk ist die *erste* Ausbaustufe in Phase 5, der kontinuierliche Modus folgt. Mikrofonanzeige und Stummschalter sind immer sichtbar. |
| Ressourcenanzeige statt Credits | abgedeckt (§15.12, `:resources`) | Keine Nachrichten- oder Tageslimits, das bleibt ausdrücklich so |

**Berechtigungs-Positivliste VERA** (Ziel; jede Erweiterung braucht ein ADR):
`RECORD_AUDIO` (erst beim Aktivieren des Sprachmodus), `POST_NOTIFICATIONS` (erst beim Aktivieren der Proaktivität), `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE` (nur während Live Voice). **Nicht** enthalten: `INTERNET`, `ACCESS_NETWORK_STATE`, Kamera, Standort, Speicher (Dateizugriff ausschließlich über SAF), Werbe-ID, Billing.

## 8. Abgleich §16 (Charakterdenken) mit dem bisherigen Plan

| §16-Anforderung | Bereits abgedeckt durch | Neu / geändert |
|---|---|---|
| Fakten vs. Vermutungen (16.3.1) | Gedächtnis 2.0 (`origin`, `is_user_confirmed`) | `origin` auf fünf Werte vereinheitlicht (ADR-020), gilt jetzt auch für Überzeugungen und Fäden |
| Überzeugungen mit Historie (16.3.2) | – (nur Persönlichkeits-Drift) | **neu:** `beliefs`, `belief_revisions`, `belief_evidence` |
| Innere Konflikte (16.3.3) | – | **neu:** `concerns` |
| Perspektivwechsel (16.3.4) | – | Update-Regeln mit Evidenz und Schrittgrenzen (ADR-019) |
| Reflexionszyklus (16.4) | Orchestrator-Ablauf | auf deterministische Schritte + ein LLM-Aufruf + asynchrone Nachbereitung verteilt (ADR-018) |
| Eigeninitiative im Chat (16.5) | Proaktivität (nur außerhalb der App) | **neu:** Initiative-Planer im Gespräch; Benachrichtigungen bleiben Opt-in |
| Handlungsfäden (16.6) | Projekte im Gedächtnis (teilweise) | **neu:** `open_threads` mit Rollenspiel- und Systemzeit getrennt |
| Schreibstil (16.7) | – | **neu:** StyleGuard + Vermeiden-Liste |
| Begriffe (16.10) | Mood, Persona, Charakter, Gedächtnis | Abgrenzung in `CHARACTER_REASONING.md` §2: Episodisch und semantisch bleiben eine Tabelle mit Typ, Überzeugungen und Fäden bekommen eigene Tabellen, Stimmung bleibt flüchtig |
| Dialogtests (16.8/16.9) | – | **neu:** `tests/dialogue/` (Szenarien A–H, Protokollformat) |

**Widerspruch K16:** Die Roadmap in §16.10 nummeriert die Phasen anders als §9 und §15.15. Gelöst wird das durch eine konsolidierte Roadmap mit hoher Priorität für das Charakterdenken vor Sprache und Medien (`docs/PHASE1_REPORT.md`).
**Widerspruch K17:** In §16.5 soll Eigeninitiative „ohne ständige Rückfragen" erfolgen, §14.3 verlangt dagegen Rückfragen bei Unsicherheit. Beides gilt in seinem Bereich: Eigeninitiative betrifft Themen, Rückfragen betreffen ausschließlich Intimitätsstufen.

## 9. Abgleich §18 (Fassung 4: technische APK-Befunde) mit dem bisherigen Plan

§18 bestätigt die Linie aus Abschnitt 7 (servergestützte Vergleichs-App, VERA bleibt vollständig lokal). Nachgebaut wird nichts davon, weder API noch Prompts. Die meisten Ableitungen sind bereits geplant.

| §18-Anforderung | Bereits abgedeckt durch | Neu / geändert |
|---|---|---|
| Lokale Chat-Pipeline in 9 Schritten (18.6, Auftrag A) | Orchestrator-Ablauf (`ARCHITECTURE.md` §3, ADR-018) | Schritt 8 „Antwort prüfen" umfasst jetzt ausdrücklich Format, Kontinuität und unbelegte Behauptungen. Typisierte Modelle für Conversation, Message, Character, SceneState und Memory kommen mit Room in Phase 3. |
| Charakter-Entdecker, Suche, Filter, Duplizieren, Import/Export (18.7, Auftrag B) | Abschnitt 7, ADR-014 | Filter zusätzlich nach Erzählstil und Interaktionsart. Matching speichert keine Vorlieben des Nutzers ohne Bestätigung. |
| Gedächtnis mit Herkunft, Unsicherheit, Trennung Story/Real (18.8, Auftrag D) | Gedächtnis 2.0, `origin` (ADR-020) | – |
| Handlung, Mimik, innerer Monolog, Rede (18.9) | teilweise (Handlung in Sternchen) | **neu:** ADR-023 mit `((Gedanken))` und `RoleplaySegmenter`, der in Phase 2 schon umgesetzt und getestet ist. Sprachausgabe liest nur Rede. |
| Szenenzustand: Ort, Zeit, Figuren, Gegenstände, Fäden (Auftrag C) | `scene_json`, `open_threads` | **neu:** `scene_json` bekommt ein festes Schema (Ort, Zeit, anwesende Figuren, Gegenstände) mit Aktualisierung in der Nachbereitung. Erzählstil und Antwortlänge sind pro Gespräch einstellbar. |
| Keine Nutzerhandlungen erfinden (Auftrag C) | – | **neu:** Prompt-Regel (umgesetzt) und Nachprüfung (Phase 3), Dialogtest dazu in `tests/dialogue/` |
| Medienaufträge als lokale Job-Warteschlange (18.4, Auftrag E) | `MediaProvider` (Abschnitt 7) | **neu:** Warteschlange mit Status, Abbruch und Wiederaufnahme nach Neustart (Phase 6) |
| Berechtigungen, keine Telemetrie, Netzwerk-Nachweis (18.10, 18.12) | Positivliste (Abschnitt 7), `PRIVACY_AND_SECURITY.md` §3 | – |
| Abnahme: Fortsetzen nach Neustart, zwei Charaktere ohne Leaks (18.12) | GT-Tests, MEM-Tests | als eigene Abnahmetests in `TEST_REPORT.md` geführt |

**Priorisierung 18.13** passt zur Roadmap v3: Orchestrator und Gesprächsfortsetzung (Phase 2/3), Charaktere und Trennung (Phase 3), Gedächtnis (Phase 3/4), Szenenengine (Phase 4), Medien (Phase 6), Avatar und Audio (Phase 5/7). Keine Umstellung nötig.

## 10. Abgleich §19 (Fassung 5) und Benchmark-Auftrag

| Anforderung | Umsetzung |
|---|---|
| §19 Intimmodus als Text, mit Opt-in, Alter, Zustimmung, Stopp, Neustart | ADR-024, `RELATIONSHIP_ENGINE.md` §9, `ConsentMachine` mit Tests zu §19.7 Nr. 1–8 (umgesetzt) |
| §19.7 Nr. 9–12 (Grenzen, getrennte Erinnerungen, Löschen) | Logik vorbereitet (`blockedTopicsIn`, `mayPersistIntimateEpisode`), Datenbank in Phase 3 |
| §19.7 Nr. 13–15 (offline, Logs, Messung am Gerät) | Manifest-Prüfung, Log-Redaktor, Benchmark-Fall BM-I |
| Benchmark-Auftrag Tests A–H, Messungen, Notabbruch, Bericht | ADR-025, `BenchSuite`, App-Bildschirm „Messen“ |
| Master §20 und Benchmark §6.1/§6.2: Intimmodus als Freigabekriterium, Tests I–L, harte Kriterien | Opt-in-Fälle BM-I, BM-J0, BM-J mit echter Zustimmungslogik und entfernten Antworttexten; `AppChecks` (J/K/L-Teil) im Bericht; BM-L in Phase 3 |
| Freigabepunkte beider Aufträge | Nach dem Benchmark-Bericht wird gestoppt. Endgültige Modellwahl, Intim-Oberfläche und größere Umbauten erst nach Freigabe. |
