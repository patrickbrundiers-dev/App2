# Intimes Erleben im Erwachsenenmodus 2.0: Phase A (Audit)

Stand: `main` e349f9a vom 2026-12-10. Dieser Bericht enthält keine intimen Texte, und am Code wurde nichts geändert. Grundlage ist der Plan „VERA_Entwicklungsplan_Intimes_Erleben_und_Erwachsenenmodus_2.0.md“, ein Upload von Patrick am 2026-12-10.

Offen und nicht berücksichtigt ist PR 47 „Ausblenden“ (`UserAction.FadeOut`). Er ist fertig und wartet nur noch auf den Merge.

## 1. Kurzfassung

Der Plan beschreibt zum größten Teil, was VERA schon kann. Dazu gehören:
- die Zustimmung je Szene, die nie gespeichert wird
- Stopp vor dem Modell
- Pause, Beenden und Ausblenden
- die Prüfung von Alter und Rolle
- Grenzen und Vorlieben je Figur
- das Ausdrucksprofil je Figur
- Fortsetzen nach einem Neustart nur per Tipp
- ein getrenntes Gedächtnis für Szenen, das nur auf Wunsch gefüllt wird

Wirklich neu sind vier Dinge:
1. Der Nachklang klingt bei jeder Figur gleich.
2. Dem Profil fehlen drei Achsen: Rückversicherung, Komfort mit Nähe und emotionale Offenheit.
3. Unsichere oder widersprüchliche Signale werden in einer laufenden Szene nicht im Code erkannt, sondern nur über den Prompt.
4. Es gibt keine Stelle, die den Szenenzustand als Ganzes benennt. Deshalb ist „korrekte Szenenzustände 100 %“ heute nicht messbar.

Einen neuen Zustandsautomaten oder neue Tabellen braucht es dafür nicht.

## 2. Datenfluss heute

```mermaid
flowchart TD
  U[Nutzernachricht] --> G1[TurnGate: Stopp, Nein, langsamer, AgeGuard, FamilyGuard]
  G1 -->|Stopp/Alter| S[ConsentMachine: STOPPED, Szene zu, AFTER_STOP]
  G1 --> CM[ConsentMachine: Modus + SceneEnvelope, nur im Speicher]
  P[(Profil character_traits)] --> EX[AdultExpressionCompiler: Achsen]
  A[(character_adult_settings, prefs, items)] --> AS[AdultSession.plan]
  R[(Beziehung: Phase, Art, Dimensionen)] --> NP[NearnessPolicy.maxOffer]
  RG[RoleGate] --> NP
  NP --> AS
  CM --> AS
  EX --> AS
  AS -->|geschützter Block| PB[PromptBuilder]
  M[(Gedächtnis, Szenen-Erinnerungen nur auf Wunsch)] --> PB
  FL[FeelingLine: Stimmung + Gefühle] --> PB
  PB --> LLM[lokales Modell]
  LLM --> PC[Nachprüfung: Marke stufe, AgeGuard, Grenzen, streamBlocked]
  PC --> CM
  PC --> UI[Chat]
  UI -->|Beenden/Ausblenden| AC[Aftercare.lines, merken?]
```

## 3. Bestand je Komponente

| Plan | Vorhanden | Wo | Befund |
|---|---|---|---|
| Erwachsenenmodus, Freischaltung | Global aus, je Figur aus, Fingerabdruck, Rolle und Alter geprüft | `IntimacySettings`, `AdultCharacterSettings`, `AdultLock`, `RoleGate`, `AgeGuard` | erfüllt |
| Charakterprofil | 24 Bereiche, dazu „Gefühle für dich“, Tempo und Flirt | `character/profile` `Catalog`, `ProfileCompiler` | erfüllt |
| Ausdrucksprofil (§2) | 7 Achsen: Zurückhaltung, Verspieltheit, Zärtlichkeit, Direktheit, Spontaneität, Ruhe, Eigenständigkeit. Sie werden aus dem Profil abgeleitet und lassen sich je Figur überschreiben. | `AdultExpressionCompiler`, Spalte `expression_keys` | Es fehlen Rückversicherung, Komfort mit Nähe und emotionale Offenheit (L2). |
| Emotion Engine | Tagesstimmung und Gefühle als eine Zeile (PR 48), Anziehung (PR 39) | `MoodRules`, `FeelingLine`, `EmotionRules` | Ob die Gefühlszeile auch während einer Szene im Prompt steht, ist beim Bau zu prüfen (L5). |
| Relationship Engine | Szenen verändern die Beziehung nicht. In Szenen gelten nur Grenz- und Konfliktereignisse, ohne Inhalt. | `EventValidator` (`intimateScene`), `RelationshipEngine` | erfüllt §6 („keine künstliche Bindungssteigerung“) |
| Scene Engine | Stufen NORMAL → ROMANTIC → SENSUAL → EROTIC_ADULT → ADULT_INTIMATE_TEXT, dazu PAUSED und STOPPED. Szenenrahmen mit Grenze, je Antwort höchstens +1, Szenenstand-Zusammenfassung. | `ConsentMachine`, `SceneEnvelope`, `ChatViewModel` (sceneStateText) | Der Zustand ist auf Modus und UI-Flags verteilt (L3). |
| Zustimmung, Pause, Stopp | Start nur per Tipp oder klarem Ja. „Ja, aber …“ zählt nicht. Stopp, Nein und „langsamer“ greifen vor dem Modell. Die Zustimmung wird nie gespeichert. | `ConsentPhrases`, `TurnGate`, `ConsentMachine` | erfüllt. Unsichere Signale mitten in der Szene: nur Prompt (L4). |
| Grenzen | Harte Grenzen, „nur nach Rückfrage“, Vorlieben. Lernen nur als Vorschlag, Grenzen nie. | `AdultCatalog`, `BoundaryChecker`, `PreferenceLearner` | Es fehlt eine Grenze nur für diese Szene (L7). |
| Kontext und Gedächtnis | Intime Nachrichten stehen nur in der laufenden Szene im Prompt. Die Szenen-Erinnerung ist eine kurze Zusammenfassung, nur auf Wunsch. | `AdultSession`, `AdultStore.sceneMemories` | erfüllt §7 |
| Neustart | Offene Szenen werden beim Laden geschlossen. Fortsetzen nur per Tipp, innerhalb von 24 h, Start auf „romantisch“, Grenze höchstens wie vorher. | `ResumableScene`, `AdultStore.reopenScene` | erfüllt |
| Charakterwechsel | `startSession()` beim Laden jeder Figur, eine ConsentMachine je Chat | `ChatViewModel` | erfüllt. Ein eigener Test fehlt (T-Liste). |
| Datenbank, Datenschutz | SQLCipher, eigene Tabellen v9 bis v11, Backup ohne 18+-Daten nur mit Passwort, keine INTERNET-Berechtigung, keine Logs mit Inhalt | `Schema`, `AdultStore` | erfüllt |
| Sprache (§8) | Wiederholungsschutz in Szenen. Länge und Fragen steuert `StyleController` nur außerhalb von Szenen. Länge in Szenen nur fest über `sceneStyle.length`. | `RepeatGuard`, `StyleController` | L6 |
| Tests | 560 JVM-Tests, Opt-in-Modelltests BM-I/J/K/L ohne Antworttexte | `:relationship:consent`, `:bench` | Für Szenenzustände, Charakterwechsel und den Vergleich mehrerer Profile fehlen gezielte Tests (L3, L8). |

## 4. Zustände des Plans und Entsprechung heute

| Plan | Heute |
|---|---|
| NORMAL_CONVERSATION | Modus NORMAL ohne Szene |
| ROMANTIC_CONTEXT | NORMAL oder ROMANTIC mit Flirtzeilen (`IN_LOVE_*`) |
| CLOSENESS_BUILDUP | Szene läuft auf ROMANTIC oder SENSUAL |
| INTIMATE_SCENE_PROPOSED | `sceneSuggested` (Figur hat gefragt, Chips sichtbar) |
| CONSENT_PENDING | gleich wie oben, oder `askFirst` (Rückfrage zu einem Thema) |
| CONSENT_CONFIRMED | `StartScene` nach Tipp oder klarem Ja |
| SCENE_ACTIVE | `envelope != null` |
| PAUSED | PAUSED |
| FADE_OUT | `FadeOut` plus einmalige Übergangszeile (PR 47) |
| SCENE_COMPLETED | `sceneEnded` (Frage „merken?“) mit Nachklang |
| STOPPED | STOPPED, danach `AFTER_STOP` |

Ein höherer Zustand entsteht nie durch Modelltext allein. Das Modell kann höchstens innerhalb einer schon gestarteten Szene um eine Stufe anheben, nie über die Grenze hinaus. Die Tests dazu gibt es schon.

## 5. Lücken nach Priorität

| # | Prio | Lücke | Vorschlag | Datenmodell |
|---|---|---|---|---|
| L4 | P1 | Zögern mitten in der Szene („hm, weiß nicht“, „ja … nein“) wird nur über den Prompt behandelt. | `ConsentPhrases.unsure()` im TurnGate. Die Szene wird in dieser Runde nicht angehoben, eine feste Rückfragezeile kommt dazu, und beim zweiten Mal hintereinander pausiert die Szene. | keins |
| L3 | P1 | Der Szenenzustand ist nirgends als Ganzes benannt und deshalb nicht prüfbar. | `SceneState.of(…)` als reine Ableitung aus dem vorhandenen Zustand, mit einem Tabellentest aller Übergänge. Kein zweiter Automat. | keins |
| L1 | P2 | Der Nachklang ist bei jeder Figur gleich und unabhängig vom Verlauf. | `Aftercare.lines` liest die Ausdrucksachsen (zärtlich, verspielt, ruhig, zurückhaltend) und den Abschluss (beendet, ausgeblendet). Dazu Varianten (Nähe, Humor, Nachdenklichkeit, Alltag) ohne Wiederholung. Keine Liebeserklärung. | keins |
| L2 | P2 | Dem Profil fehlen Rückversicherung, Komfort mit Nähe und emotionale Offenheit. | 3 neue Achsen mit je 2 Optionen in `AdultExpressionCompiler`. Schlüssel werden nur angehängt, abgeleitet aus vorhandenen Profilwerten, wo es geht. Der Komfort ist Ausdruck und keine Grenze. | keins (`expression_keys` ist CSV) |
| L7 | P2 | Es gibt keine Grenze, die nur für diese Szene gilt („heute nicht …“). | `SceneEnvelope.sceneLimits`, nur im Speicher und am Szenenende gelöscht. Wird nie zu einer dauerhaften Grenze, außer der Nutzer tippt „merken“. | keins |
| L5 | P3 | Stimmung während der Szene: zu prüfen, ob `FeelingLine` im geschützten Szenenpfad ankommt. | Bei Bedarf eine einzelne Stimmungszeile in den geschützten Block. | keins |
| L6 | P3 | Länge und Rhythmus in Szenen sind fest. | `StyleController` mit der Länge aus `sceneStyle` auch in Szenen, nur Längenmischung, keine Fragenquote. | keins |
| L8 | P3 | Die Zielwerte (Konsistenz ≥ 95 %, Natürlichkeit ≥ 4,5) lassen sich nur auf dem Gerät messen. | Opt-in-Bench BM-M: dieselbe harmlose Szene mit 3 Profilen und Ja/Nein-Proben je Achse, ohne Antworttexte. Natürlichkeit bewertet Patrick im Blindtest. | keins |

## 6. Architekturvorschlag (Plan §9)

| Vorgeschlagen | Entscheidung |
|---|---|
| IntimacyStateController | gibt es als `ConsentMachine`, neu nur `SceneState.of` als Ableitung (L3) |
| ConsentManager | gibt es als `ConsentMachine`, `ConsentPhrases`, `TurnGate` |
| CharacterExpressionProfile | gibt es als `AdultExpressionCompiler`, erweitern (L2) |
| EmotionalContinuityEngine | `Aftercare` erweitern (L1), dazu `FeelingLine`. Kein neues System. |
| SceneContinuityManager | gibt es als `ResumableScene`, `AdultStore`, sceneStateText |
| PreferenceRepository | gibt es als `AdultStore` (Vorlieben, Grenzen, Lernvorschläge) |
| SafetyGate | gibt es als `TurnGate`, `AdultPolicy`, `AgeGuard`, `FamilyGuard`, `streamBlocked` |

Es braucht kein neues Schema und keine Migration.

## 7. Risiken und offene Entscheidung

- **Widerspruch zum Bestand:** Plan §3 verlangt eine „nicht-explizite“ Darstellung. Patrick hat am 2026-12-09 die oberste Stufe „explizit“ (ADULT_INTIMATE_TEXT) freigegeben. Vorschlag: Die neuen Zeilen für Ausdruck und Nachklang beschreiben selbst nur Stimmung, Nähe und Körpersprache. Welche Stufen erlaubt sind, ändert sich nicht. Das entscheidet Patrick.
- Mehr Zeilen im geschützten Block: Das Budget von 2000 Zeichen bleibt, mit Test.
- Keine Behauptung echter Empfindungen: Die Zeilen sprechen von der Figur in der Geschichte, nie von der KI.

## 8. Reihenfolge nach Freigabe

1. C: L3 und L4 (Szenenzustand und Zögern)
2. B: L2 (Profil-Achsen)
3. E: L1 und L5 (Nachklang und Stimmung)
4. D und F: L7 (Grenze nur für diese Szene)
5. G: L6 und L8 (Sprache und Bench), dazu eine Gerätetestliste

Jede Phase bekommt einen eigenen PR mit Tests.

Tests, die in jedem Fall dazukommen: Charakterwechsel übernimmt keine Freigabe, Neustart mitten in der Szene, Grenze während der Szene ändern, fehlendes Alter, Erwachsenenmodus aus.
