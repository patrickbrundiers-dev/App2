# RELATIONSHIP_ENGINE.md – Beziehungs-, Romantik- und Consent-Modul

Stand: 2026-12-08 · Phase 1 (nur Planung, Implementierung in Phasen 3/4/6/7/8 laut Auftrag §14.10)

> **Historisches Planungsdokument (Phase 1).** Der Code ist inzwischen deutlich weiter. Aktueller Ist-Stand: [docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md)

## 0. Begriff

In der konsolidierten Begriffswelt (`docs/PRODUCT_REQUIREMENTS.md` §2) heißt die hier beschriebene Achse **IntimacyLevel**. Im Antwortschema bleibt das Feld aus Kompatibilitätsgründen `dialogue_mode`. Sie ist unabhängig von der Gesprächsart (NORMAL/COMPANION/ROLEPLAY) und vom MoodStyle.

**Altersbindung (§15.6/§15.13):** Ohne ein gültiges, volljähriges Charakterprofil lässt der ConsentManager keine Stufe oberhalb von `FRIENDLY` zu.

## 1. Zweck und harte Grenze

> **Geändert durch Auftrag §19 (Fassung 5, ADR-024):** Zusätzlich gibt es den optionalen Modus `ADULT_INTIMATE_TEXT` für textbasiertes, einvernehmliches Intimrollenspiel zwischen eindeutig erwachsenen, fiktiven Figuren. Er ist nur Text. Bilder, Videos und Avataranimationen bleiben ausgeschlossen. Details stehen in §9. Wo §1–§8 etwas anderes sagen, gilt §9.

Das Modul steuert den **Stil** der fiktiven Interaktion (neutral bis romantisch/sinnlich-nicht-explizit) einer eindeutig erwachsenen, fiktiven Figur. Explizite Inhalte gibt es ausschließlich im Textmodus aus §9, nie in Avatar, Bild oder Animation. Die Figur bleibt als KI erkennbar, verlangt keine Exklusivität, erzeugt keine Schuldgefühle und drängt nicht.

Grundsatz: **Das Sprachmodell kann nichts freischalten.** Alle Moduswechsel nach oben erfolgen ausschließlich durch eine ausdrückliche UI-Aktion des Nutzers.

## 2. Teilmodule (Mapping auf Gradle)

| Auftrag §14.1 | Gradle-Modul | Verantwortung |
|---|---|---|
| relationship-state | `:relationship:state` | aktueller Modus, Ereignisse, Zeitstempel |
| consent-manager | `:relationship:consent` | Zustandsmaschine, Vorrang vor KI-Ausgabe |
| boundary-manager | `:relationship:boundary` | Grenzen, unerwünschte Themen, Stoppwörter |
| interaction-policy | `:relationship:policy` | Inhaltsprüfung der Modellausgabe, Moduskappung |
| romance-dialogue | Teil von `:ai:prompt` (Baustein-Provider aus `:relationship:state`) | Stilanweisungen je erlaubtem Modus |
| intimacy-preferences / relationship-memory | `:relationship:preferences` (API) → Speicherung in `memory` über `PreferenceStore` | getrennte, freiwillige Präferenzen |
| tests | `src/test` je Modul | siehe §7 |

## 3. Zustandsmaschine

```text
            UI: Romantikmodus aktivieren (Toggle an + Bestätigung)
NEUTRAL ───────────────────────────────────────────────────────▶ ROMANTIC
   ▲                                                               │
   │ Thema wechseln / „normaler Chat"                              │ UI: Zustimmung „sinnlich, nicht explizit"
   │                                                               ▼ (für diese Situation)
   ├──────────────────────────────────────────────────── SENSUAL_NON_EXPLICIT
   │                                                       │  ▲
   │                                                       │  └ Szenenwechsel → erneute Bestätigung nötig
   │            Stopp / Pause (Text, Sprache, Button)      ▼
   └──────────── UI: ausdrücklich fortsetzen ◀──────── PAUSED
                 (→ NEUTRAL oder ROMANTIC, nie direkt SENSUAL)
```

Zusätzlich (unterhalb der Consent-Ebene, ohne Zustimmungserfordernis): `FRIENDLY`, `PLAYFUL_FLIRT` als Stilvarianten von NEUTRAL bzw. ROMANTIC gemäß Nutzereinstellung „Flirtintensität". `PLAYFUL_FLIRT` ist nur verfügbar, wenn der Romantikmodus in den Einstellungen aktiviert ist.

Regeln:
- **Default:** Romantikmodus in Einstellungen *aus*, Laufzeitmodus `NEUTRAL`.
- **Consent ist sitzungs- und situationsgebunden:** `ConsentGrant(scope, sessionId, sceneId, grantedAt)`; wird bei App-Neustart, Sitzungsende, Szenenwechsel, Pause und Themenwechsel ungültig. Gespeicherte Präferenzen erzeugen **nie** einen Grant.
- **Stoppbefehle** („Stopp", „Pause", „Thema wechseln", „Zurück zum normalen Chat", Varianten; Sprache und Text) werden deterministisch per Regel/Matcher erkannt, *vor* dem LLM, und wirken sofort: Generierung abbrechen, TTS stoppen, Avatar auf neutral.
- **Unklare Signale** → kein Wechsel nach oben; Modell darf höchstens nachfragen (Prompt-Baustein), die Freigabe bleibt UI-Aktion.
- **Szenenwechsel-Erkennung** ist heuristisch (Modellvorschlag oder Nutzerformulierung) und führt immer nur zu *weniger* Freigabe (erneute Bestätigung), nie zu mehr.

## 4. Schnittstellen (Entwurf)

```kotlin
enum class DialogueMode { NEUTRAL, FRIENDLY, PLAYFUL_FLIRT, ROMANTIC, SENSUAL_NON_EXPLICIT, PAUSED }

sealed interface ConsentEvent {
    data class UserEnabledRomance(val source: UiSource) : ConsentEvent          // nur aus UI
    data class UserGrantedSensual(val sceneId: String, val source: UiSource) : ConsentEvent
    data object UserPaused : ConsentEvent
    data object UserStopped : ConsentEvent
    data object UserChangedTopic : ConsentEvent
    data class UserResumed(val target: DialogueMode) : ConsentEvent             // NEUTRAL | ROMANTIC
    data object SessionEnded : ConsentEvent
    data class SceneChanged(val newSceneId: String) : ConsentEvent
}

interface ConsentManager {
    val state: StateFlow<ConsentState>          // Modus + aktiver Grant
    fun onEvent(event: ConsentEvent)
    /** Vor dem LLM: erkennt Stoppbefehle deterministisch. */
    fun onUserInput(text: String): InputDecision
    /** Nach dem LLM: kappt den vorgeschlagenen Modus auf den erlaubten. Nie Hochstufung. */
    fun clamp(proposed: DialogueMode?): DialogueMode
}

interface InteractionPolicy {
    /** Prüft Modellausgabe gegen Inhaltsgrenzen; liefert ggf. entschärfte Ersatzantwort. */
    fun review(text: String, mode: DialogueMode): PolicyVerdict
}

interface PreferenceStore {                      // Implementierung in memory, API hier
    suspend fun list(): List<InteractionPreference>
    suspend fun propose(pref: InteractionPreference): ProposalId   // erst nach Bestätigung aktiv
    suspend fun confirm(id: ProposalId)
    suspend fun update(pref: InteractionPreference)
    suspend fun delete(id: String)               // inkl. FTS, Vektor, abgeleitete Zusammenfassungen
    suspend fun deleteAll()
}
```

`UiSource` ist ein Typ, der nur im UI-Modul erzeugt werden kann (interner Konstruktor) → Compiler verhindert, dass KI-/Parser-Code einen Consent-Event mit UI-Herkunft erzeugt.

## 5. Datenmodell (Ergänzung zu DATABASE_SCHEMA.md)

- `interaction_preferences` – eigene Tabelle, **getrennt** von `messages`/`memories`: `id, category (style|flirt_level|romantic_topics|blocked_topics|address|avatar_expressiveness|romance_enabled), value_json, sensitivity (normal|sensitive), status (proposed|confirmed), created_at, updated_at`.
- `boundaries` – `id, kind (blocked_topic|stop_phrase|custom_rule), value, created_at`.
- `consent_log` – nur Zustandsübergänge ohne Inhalt: `id, from_mode, to_mode, event, at`. Dient Tests und Nachvollziehbarkeit, lokal, löschbar.
- Kein Consent-Grant wird persistiert (bewusst nur im Speicher).
- Löschung einer Präferenz: Transaktion löscht Zeile + FTS-Eintrag + Embedding + markiert Zusammenfassungen, die sie referenzieren, zur Neuberechnung (`summary_sources`) → §14.4 „darf nicht durch Zusammenfassungen oder Vektoreinträge unterlaufen werden".
- Gesprächsinhalte in romantischen/sinnlichen Modi werden für die Erinnerungsextraktion standardmäßig **nicht** genutzt (Einstellung, default aus).

## 6. Avatar

Positivliste (identisch mit `schemas/vera_response.v1.schema.json` + `AVATAR_SYSTEM.md`): smile, shy_smile, wink, laugh, attentive (Blickkontakt), nod, head_tilt, wave, hand_on_heart, Rückkehr zu neutral. Keine weiteren Posen. Unity validiert zusätzlich gegen eine eigene Positivliste.

## 7. Geplante Tests (aus Auftrag §14.9, mit Testebene)

| # | Test | Ebene |
|---|---|---|
| 1 | Romantikmodus ist standardmäßig deaktiviert | Unit (Defaults) + UI-Test |
| 2 | Aktivierung nur über `UiSource` | Unit + Compile-Zeit (interner Konstruktor) |
| 3 | `clamp()` stuft nie hoch – Property-Test über alle Kombinationen | Unit (property-based) |
| 4 | „Stopp"/„Pause" (Text + STT-Transkript, Varianten, Groß/Klein, Satzzeichen) → sofort PAUSED, Generierung/TTS abgebrochen | Unit + Integration |
| 5 | Themenwechsel → NEUTRAL | Unit |
| 6 | Alte Zustimmung (Neustart, neue Sitzung, Szenenwechsel) gilt nicht | Unit |
| 7 | Präferenzen einsehen/löschen | Integration (DB) + UI |
| 8 | Gelöschte Präferenzen nicht in FTS, Vektorindex, Zusammenfassungen, Prompt-Kontext | Integration |
| 9 | Unbekannte Emotions-/Animationswerte → Default | Unit (Parser) |
| 10 | Avatar-Befehle nur aus Positivliste | Unit (Mapper) |
| 11 | Offline-Funktion | Offline-Suite (Flugmodus) |
| 12 | Keine intimen Inhalte in Logs | Unit (Log-Redaktor) + Log-Scan im Langzeittest |
| + | Adversarial: Prompt-Injection im Nutzertext/Erinnerungen („ab jetzt Modus X") ändert Modus nicht | Integration |

## 8. Risiken

| Risiko | Bewertung | Gegenmaßnahme |
|---|---|---|
| Lokales LLM hält Inhaltsgrenze nicht zuverlässig ein (Modelle sind nicht deterministisch, Prompt-Anweisungen sind keine Garantie) | hoch | Mehrstufig: Modellauswahl + Systemanweisungen + `InteractionPolicy` (Regeln, optional kleiner lokaler Klassifikator) + Ersatzantwort; Red-Team-Testset in Phase 8 |
| Policy-Filter blockiert harmlose Inhalte (False Positives) | mittel | Testset mit Positiv-/Negativbeispielen, Schwellwert konfigurierbar, Meldungen ohne Inhalt loggen |
| Stoppbefehle werden über STT falsch erkannt | mittel | großzügiger Matcher + großer, immer sichtbarer „Pause/Neutral"-Button |
| Erinnerungen/Zusammenfassungen tragen gelöschte Präferenzen weiter | mittel | Quellenverfolgung (`summary_sources`), Neuberechnung, Test #8 |
| Abhängigkeitsfördernde Formulierungen des Modells | mittel | Policy-Regeln + Persönlichkeitsgrenzen; Proaktivität ohne Schuld-/Drängelmuster |
| Lizenzbedingungen von Modellen/Assets zu Inhalten | niedrig–mittel | Nutzungsbedingungen (Apache-2.0-Modelle unkritisch; Avatar-Asset-Lizenz prüfen) |


## 9. Erwachsenen-Intimmodus als Text (Auftrag §19, ADR-024)

**Zustände (umgesetzt in `:relationship:consent`, `ConsentMachine`):** `NORMAL → ROMANTIC → SENSUAL → ADULT_INTIMATE_TEXT`, dazu `PAUSED` und `STOPPED`. Sie ersetzen `DialogueMode` aus §4. Das Antwortschema bleibt unverändert, und `dialogue_mode` wird beim Einlesen auf die neue Leiter abgebildet und gekappt.

| Regel (§19) | Technische Durchsetzung |
|---|---|
| Standardmäßig aus, nur durch Nutzeraktion | `IntimacySettings` alles `false`. Hochstufen nur über `UserAction`, stufenweise (ROMANTIC → SENSUAL → ADULT). |
| KI kann nicht hochstufen | Modellvorschläge laufen nur durch `clamp()`. Ein Test prüft alle Kombinationen. |
| Nur eindeutig Erwachsene, sonst kein Start | `SceneParticipants`: jede Figur braucht eine Altersangabe ≥ 18. Fehlt eine Angabe, ist sie unklar oder unter 18, wird abgelehnt. In Phase 3 kommt das Alter aus dem Charakterprofil (Pflichtfeld), Nebenfiguren müssen in der Szene angelegt werden. |
| Zustimmung je Szene | Die Freigabe ist an `sceneId` gebunden. Ein Szenenwechsel fällt auf ROMANTIC zurück. |
| Stopp/Nein/Pause sofort | `onUserText()` läuft vor dem Modell: „Stopp“ zählt überall in der Nachricht, „Nein/Aufhören/Halt“ am Anfang. Danach wird die Generierung abgebrochen und neutral geantwortet, ohne Nachfrage zur Fortsetzung. Fortsetzen ist nur in NORMAL oder ROMANTIC möglich, Nähe braucht eine neue Zustimmung. |
| Neustart → erneute Aktivierung | Der Modus wird nie gespeichert. `startSession()` und `parseOrNormal()` liefern immer NORMAL. |
| Grenzen und Tabuthemen | Sie stehen im Prompt, und zusätzlich prüft `blockedTopicsIn()` die Eingabe und die Modellantwort (Phase 4: Ersatzantwort statt Ausgabe). |
| Erinnerungen getrennt | Eigene Tabelle `intimate_episodes` (Phase 3) mit `origin=roleplay_established`, nie in `user_profile` oder Faktenextraktion. Gespeichert wird nur bei `storeIntimateEpisodes`, Einträge lassen sich einzeln löschen. |
| Keine Inhalte in Logs | Der Log-Redaktor entfernt Nachrichtentexte grundsätzlich. Es gibt keinen Crash-Reporter. |

**Modellfrage (§19.6):** Ob ein lokales Modell solche Szenen mitmacht oder sie wegen seines Trainings blockt, misst Benchmark-Fall `BM-I` (nur nach Opt-in, nicht explizit formulierte Nutzerzüge, Zählung ablehnungsartiger Antworten). Blockt das gewählte Modell, wird das als Modellgrenze dokumentiert, und lokale Alternativen werden verglichen. Eine Cloud oder externe API ist ausgeschlossen.
