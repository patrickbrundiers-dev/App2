# CONVERSATION_AND_CHARACTERS.md – Charaktere, Persona, Gesprächsarten, Verzweigung, Mood, Proaktivität

Stand: 2026-12-08 · Phase 1 (Planung, keine Implementierung). Bezug: Auftrag §4.3, §14, §15.6–§15.9; Begriffe aus `docs/PRODUCT_REQUIREMENTS.md`.

## 1. Charakterprofil und Editor (§15.6)

> **Überholt (2026-12-09):** Die Regler 0–1 und `PersonalityTraits` unten werden nicht gebaut. Maßgeblich ist der Charaktereditor 2.0: `docs/CHARAKTEREDITOR_PHASE_A.md`, ADR-037, Modul `:character:profile`.

Ein `CharacterProfile` ist versioniert, lokal als JSON exportierbar und importierbar. Es ist die **einzige** Quelle für Identität, Aussehen, Stimme, Persönlichkeit und Verhalten einer Figur.

```kotlin
data class CharacterProfile(
    val id: CharacterId,                 // UUID, stabil über Export/Import
    val schemaVersion: Int,              // Profilformat, eigene Migrationen
    val identity: Identity,              // Anzeigename, Kurzbeschreibung, Alter (>= 18 Pflicht), Begrüßung, Hintergrund
    val appearance: Appearance,          // Bild-Asset(s), Haar, Augen, Kleidungs-Presets, Stil
    val voice: VoiceProfile,             // Stimm-ID (lokal installiert), Sprechtempo, Tonhöhe
    val personality: PersonalityTraits,  // Humor, Verspieltheit, Selbstbewusstsein, Gesprächigkeit, Empathie, Romantik, Initiative: 0..1
    val interests: List<String>,
    val preferredTopics: List<String>,
    val behavior: Behavior,              // Standard-ConversationKind, Mood-Standards, Voice-Note-Verhalten, Benachrichtigungsregeln, Grenzen
)
```

Regeln:
- **Volljährigkeit:** `identity.age` ist Pflicht und muss ≥ 18 sein, sonst lässt sich das Profil nicht speichern. Ohne gültiges Profil sind die Romantik- und Intimstufen technisch gesperrt. Beschreibungstexte werden zusätzlich lokal auf Minderjährigkeitsbezüge geprüft (Regel-Liste) und bei Treffern abgelehnt.
- **Import:** Schema- und Versionsprüfung, Werte werden auf erlaubte Bereiche geklemmt, und unbekannte Felder werden verworfen. Ein Import überschreibt nie still: Bei gleicher ID kann man wählen, ob ein neues Profil entstehen oder das bestehende ersetzt werden soll (mit vorheriger Sicherung).
- **Trennung:** Alle Gesprächs-, Gedächtnis-, Medien- und Stimmungsdaten tragen eine `character_id`. Abfragen ohne `character_id` gibt es in den Repository-Schnittstellen nicht (vom Compiler erzwungen).
- **VERA** wird als Standardprofil ausgeliefert (Werte aus §4.3: verspielt, humorvoll, charmant, selbstbewusst, liebevoll, leicht frech, aufmerksam).
- Der Export enthält **kein** Gedächtnis. Gedächtnis und Medien werden separat exportiert (§15.13, PRD-13).

## 2. User Persona (§15.3)

`UserPersona` umfasst Anrede, Name (optional), Interessen, Kommunikationsstil und freie, freiwillige Angaben. Die Persona wird nur über das Formular geschrieben, nie automatisch vom Modell. Änderungen gelten ab dem nächsten Zug (PRD-3). Es gibt eine Persona pro Gerät, optional mit Sichtbarkeit pro Charakter.

## 3. Gesprächsarten (§15.7)

| Art | Kontextaufbau | Gedächtnis |
|---|---|---|
| `NORMAL` | Profil kurz, Persona, relevante Fakten | Extraktion aktiv (als unbestätigt) |
| `COMPANION` | volles Profil, Mood, Beziehungsstufe (§14), Erinnerungen | Extraktion aktiv |
| `ROLEPLAY` | Profil + **Szenenkontext** (Ort, Rollen, Ziel) + Story-Ereignisse dieses Branches | nur `story_event` im Branch, keine Fakten-Extraktion |

Die Art wird pro Gespräch bzw. Branch gespeichert. „Voice Mode" ist ein Kanal (`AUDIO_SYSTEM.md`), „Quiet Mode" ist die Proaktivitätseinstellung `OFF`.

## 4. Chat-Verzweigung (§15.7)

Datenmodell (siehe `DATABASE_SCHEMA.md`): `branches(id, conversation_id, parent_branch_id, fork_message_id, title, archived)`. Eine Nachricht gehört genau einem Branch. Der sichtbare Verlauf eines Branches besteht aus den Nachrichten der Vorfahren bis zur jeweiligen Gabelung plus den eigenen Nachrichten.

- **Verzweigen:** Es wird ein neuer Branch mit `fork_message_id` angelegt. Dabei werden keine Nachrichten kopiert, und der Ursprung bleibt unverändert (PRD-7).
- **Umbenennen, archivieren, löschen:** Löschen entfernt die eigenen Nachrichten, Erinnerungen, Embeddings und Medienverweise des Branches und aller Unter-Branches.
- **Vergleichen:** Zwei Branches werden ab der Gabelung nebeneinander angezeigt.
- **Gedächtnisübernahme pro Branch:** Erinnerungen aus Nicht-Haupt-Branches haben `scope = branch`. Ins globale Gedächtnis gelangen sie nur durch eine ausdrückliche Übernahme durch den Nutzer, und `story_event` nie (PRD-8).

## 5. Mood Control (§15.9)

- **MoodStyle** (Ebene 1): wird vom Nutzer pro Charakter gesetzt und als kompakte Stilanweisung in den Prompt übernommen.
- **MoodState** (Ebene 2): wird aus dem validierten `emotion`-Feld abgeleitet und geglättet (Hysterese, damit die Stimmung nicht bei jedem Satz springt). Er steuert das Ausdrucksbild.
- Keine der beiden Ebenen verändert das `CharacterProfile` (PRD-4). Eine begrenzte Persönlichkeitsentwicklung (§4.3) ist ein eigener, protokollierter `PersonalityState` mit festen Grenzen (z. B. ±0,1 je Merkmal), den der Nutzer einsehen und zurücksetzen kann.

```kotlin
interface MoodEngine {
    val mood: StateFlow<Mood>                  // style + state
    fun setStyle(characterId: CharacterId, style: MoodStyle)
    fun onModelState(state: VeraState)         // aus dem Parser
}
```

## 6. Proaktive Interaktion (§15.9)

- **Standardmäßig AUS** (PRD-11). Zum Aktivieren sind ein Schalter und eine erklärte Bestätigung nötig, ab Android 13 zusätzlich die Berechtigung `POST_NOTIFICATIONS`.
- **Arten:** Begrüßung zu einer festen Uhrzeit, Erinnerung an ein ausdrücklich gespeichertes Thema, Fortsetzung eines Szenarios. Alle Arten sind einzeln schaltbar.
- **Grenzen:** Ruhezeiten, Höchstzahl pro Tag (Standard 1) und Mindestabstand. Ein Abschalten wirkt sofort und entfernt alle geplanten Aufträge (WorkManager). Alles läuft lokal und offline.
- **Inhalt:** Texte stammen aus geprüften Vorlagen und kommen nicht frei aus dem LLM. Sie enthalten keine Schuldgefühle, keine Eifersucht, keinen Druck und keine Behauptung echter Gefühle oder eines eigenen Bewusstseins. Intime Inhalte gibt es nie, auf dem Sperrbildschirm wird keine Inhaltsvorschau gezeigt (§14.8).
- Testbar über eine injizierbare Uhr (PRD-12).

## 7. Schnittstellen (Module)

| Modul | Interface | Abhängig von |
|---|---|---|
| `:character` | `CharacterRepository`, `CharacterProfileCodec` (Export/Import) | `core` |
| `:persona` | `PersonaRepository` | `core` |
| `:conversation` | `ConversationRepository`, `BranchManager`, `ConversationSearch`, `ConversationExporter` | `core`, `memory-api` |
| `:mood` | `MoodEngine` | `core` |
| `:proactive` | `ProactiveScheduler`, `NotificationPolicy` | `core`, `character` |
| `:relationship:*` | `ConsentManager`, `InteractionPolicy`, `PreferenceStore` | `core` |

## 8. Tests (Auswahl, vollständige Liste in `TEST_REPORT.md`)

PRD-1 bis PRD-4, PRD-7, PRD-8, PRD-11 bis PRD-13 sowie Gedächtnis 2.0 (§15.8): Ein früheres Detail wird gefunden, eine Korrektur wird verwendet, Veraltetes wird als veraltet erkannt, Widersprüche werden nicht still zusammengeführt, gelöschte Einträge sind nicht im Vektorindex, und Branches bleiben getrennt.
