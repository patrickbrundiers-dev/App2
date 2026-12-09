# Szenario- und Interaktionssystem 1.0: Bericht Paket 2 (Kern und Speicherung)

Freigabe: Patrick 2026-12-09 21:22 UTC („Freigeben wie empfohlen“, E1–E5). Grundlage: Konzept `docs/briefs/VERA_SCENARIO_SYSTEM_1_KONZEPT.md` §2–§4, §8, §11.

## Umgesetzt
| Teil | Ort |
|---|---|
| Schema v12 `scenarios` (nur CREATE, ein ACTIVE je Figur per Teilindex) | `core/memory/Schema.kt` |
| Modelle `Scenario`, `ScenarioType` (8 Vorlagen), `ScenarioPhase` (Café-Phasen + Anfang/Mittendrin/Abschluss), `ScenarioStatus`, abgeleiteter `InteractionMode` | `relationship/state/.../scenario/Scenario.kt` |
| Zustandsmaschine `ScenarioTransitions` + `ScenarioGuards` (Texte können nur sperren, nie freigeben) | `.../scenario/ScenarioTransitions.kt` |
| `SnapshotParser` (Ort, Situation, Phase, Offen, ≤ 2 Ereignisse; Gedanken und Marken entfernt; Guard-Treffer verwirft alles) | `.../scenario/SnapshotParser.kt` |
| `ScenarioStore`: anlegen (eigenes Gespräch), lesen, Status, `pauseAllActive`, Snapshot, Rückblick, Korrektur, Ereignisse (Fiktion), Löschen ohne Reste | `core/memory/ScenarioStore.kt` |
| Neustart: `VeraDatabase.open()` pausiert laufende Treffen; `currentConversation`/`chatSummaries` ignorieren Treffen-Gespräche | `VeraDatabase.kt`, `ChatRepository.kt` |
| Szenarioereignisse nie im allgemeinen Gedächtnisabruf | `MemoryRepository.retrieve` |
| **Fix R1:** `EventType.FICTIONAL_SCENE`; „Neues Gespräch“ nach Rollenspiel speichert Fiktion; alte Einträge „Gemeinsames Rollenspiel“ gelten als Fiktion; eigene Promptzeile „erfunden, nicht wirklich passiert“ | `Events.kt`, `RelationshipContext.kt`, `RelationshipEngine.sharedExperience`, `ChatViewModel.clear` |
| **Fix R3:** `setKind` ruft `stopScene()` bei laufendem Nähe-Rahmen | `ChatViewModel.setKind` |

Nicht in Paket 2 (wie geplant): Bedienung im Chat, Snapshot-Erzeugung durch das Modell, Prompt-Block, Initiative (Pakete 3–5).

## Tests
`./gradlew test` (JVM): **435 Tests, 0 Fehler** (davon neu: `ScenarioTransitionsTest` 12, `SnapshotParserTest` 6, `FictionContextTest` 2, `ScenarioStoreTest` 9). Alle Texte neutral. Android-Build in CI.

## Befund für den Erwachsenen-Thread
`AgeGuard.checkText` erkennt „12 Jahre alt“, aber nicht „ein 12 Jahre alter Gast“ (Muster verlangt Wortende nach „alt“). Gemeldet, nicht hier geändert.

## Paket 2b (Szenario 1.1: Emojis und Gedanken), Freigabe Patrick 21:28 UTC
| Teil | Ort |
|---|---|
| `sprache.emojis` + Option `lebhaft`; `rollenspiel.gedanken` gilt in allen Arten (aus / gelegentlich / häufiger) | `Catalog.kt`, `ProfileCompiler.Style.thoughts/thoughtsOff` |
| Standard ohne Wert: `DEFAULT_EMOJIS` (ausgewogen), `DEFAULT_THOUGHTS` (gelegentlich) + `THOUGHT_RULES`; Rollenspiel-Sonderzeile entfernt | `PromptBuilder.kt` |
| Ernster Moment: `SeriousTurn.detect` → `PromptInput.serious` (nur Zugkontext, Systemprompt bleibt stabil) | `SeriousTurn.kt`, `ChatViewModel.send` |
| `ThoughtGuard.clean` (≤ 200 Zeichen, ≤ 2, keine Meta-Gedanken, keine im ernsten Moment, nie einzige Antwort) | `ai/response-parser` |
| Emoji-Ketten > 3 → 3 | `HumanStyle.limitEmojiRuns` |
| Darstellung: 💭 auf eigener Zeile, kursiv, blasser | `ChatScreen.styled` |
| Bench: `emojiLimit` lebhaft 4, ohne Wert 3, `REPORT_VERSION = 2`; Livia/Mara unverändert | `bench/Consistency.kt` |

Keine Migration, kein Export-Wechsel. Gedanken bleiben im Nachrichtentext (vorhandenes Segmentmodell), Vorlesen/Tagebuch/Benachrichtigung nehmen weiter nur Rede, der Snapshot-Parser entfernt sie. Zustimmung kommt weiter nur aus Nutzertext und Bedienhandlungen.

Tests danach: **446 JVM-Tests, 0 Fehler** (neu: `ThoughtGuardTest` 6, `EmojiThoughtPromptTest` 3, `SeriousTurnTest` 2; angepasst: `PromptBuilderTest`, `ProfileEffectTest`, `CharacterProfileTest`).
