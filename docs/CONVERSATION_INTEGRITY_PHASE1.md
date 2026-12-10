# Conversation Integrity – Phase 1 (Audit, keine Codeänderung)

Auftrag: `docs/briefs/VERA_Entwicklungsauftrag_Conversation_Integrity_Context_Consistency.md`
Stand: main nach PR #65 (Commit dd8297a), 10.12.2026. Geprüft am Quellcode und mit synthetischen JVM-Tests
(`conversation/src/test/.../ConversationIntegrityAuditTest.kt`, 8 von 8 grün). Keine echten Chattexte verwendet.
Die beiden Screenshots lagen beim Audit nicht vor. Was sie entscheiden würden, steht in Abschnitt 6.

## 1. Kurzfassung in einfachen Worten

- **Die App kopiert keine gespeicherte Antwort an eine zweite Stelle.** Jede Sprechblase der Figur bekommt ihren Text nur
  aus genau der Modellanfrage, die für sie gestartet wurde. Einen Antwort-Zwischenspeicher, der fertige Antworten wieder
  ausgibt, gibt es nicht. Doppelte Datenbankeinträge sind technisch ausgeschlossen (eindeutige Nachrichten-ID).
- **Aber: Die App legt alte Antworten wörtlich in neue Anfragen.** Tippst du bei einer Antwort auf 👍, steht diese Antwort ab
  dann in *jeder* weiteren Anfrage an diese Figur als „So eine Antwort mochte dein Gegenüber (… nicht wiederholen): »…«“,
  egal worum es gerade geht, auch nach „Neues Gespräch“ und auch nachdem die Antwort gelöscht wurde. Ein kleines Modell
  (Gemma 4 E4B) schreibt so ein Beispiel leicht 1:1 ab, sobald die Lage ähnlich ist (du bist nett, sie bedankt sich).
  Das ist der wahrscheinlichste Weg zum Lena-Fall (**Befund K1**).
- **Verstärker:** Der Chat nutzt immer denselben Zufalls-Startwert (seed 0). Gleiche oder sehr ähnliche Eingabe ergibt dann
  dieselbe Antwort, Wort für Wort (**K2**). Eine Prüfung „diese Antwort gab es schon“ fehlt im normalen Chat (**K3**).
- **Zweiter möglicher Weg:** Die vorbereitete Morgen-/Abendnachricht wird bei jedem Öffnen der App ans Chat-Ende gesetzt,
  nicht nur beim Tippen auf die Benachrichtigung. Sie wurde Stunden vorher aus dem damaligen Verlauf geschrieben und kann
  die letzte Antwort nachahmen (**K4**).
- **Einordnung nach Auftrag §6:** Kein Fall 2 (App zeigt falschen Text). Es ist eine Mischung aus Fall 3 und Fall 1:
  Der übergebene Kontext gehört zwar zum richtigen Gespräch, enthält aber eine alte Antwort im Wortlaut, und das Modell
  wiederholt sie. Ob es bei dir genau so war, zeigen die Screenshots (Abschnitt 6).

## 2. Weg einer Nachricht (Auftrag §4, Schritte 1–9)

| Schritt | Wo im Code | Befund |
|---|---|---|
| 1 Nutzer sendet | `ChatScreen` → `ChatViewModel.send()` (app/.../chat/ChatViewModel.kt:971) | Sperre: kein zweites Senden, solange `generating` (Z. 976). Danach TurnGate, ChatIntent. |
| 2 ID | `send()`: `userMsgId`, `answerId`, `requestId` je `UUID.randomUUID()` (Z. 1076–1078) | Eindeutig. Antwort und Anfrage hängen im Speicher zusammen (gleiche Variable), aber **nicht in der Datenbank**: kein `reply_to`. |
| 3 Nutzernachricht speichern | `ChatRepository.appendMessage` (core/memory/.../ChatRepository.kt:103), im Job von `send()` | Genau einmal. `message_id UNIQUE` (Schema.kt:37) verhindert Doppel. Test grün. |
| 4 Kontext bauen | Verlauf aus dem Anzeigezustand (`s.messages`, Z. 1065) → `HistoryFilter` → `windowStart`; Zugkontext aus TurnMemory, Beziehung, ChatFlow, Stil; `TurnPrompt.assemble` → `PromptBuilder.build` | Richtige Figur und richtiges Gespräch (Zustand wird beim Figurwechsel in `load()` komplett ersetzt). **Aber K1:** `StyleRepository.hints` legt die zuletzt gelobte Antwort wörtlich in den Systemprompt (PromptBuilder.kt:222). |
| 5 Modellanfrage | `engine.generate(built.request)` (Z. 1328); LiteRT: `LiteRtLmEngine.prepareConversation` | Eindeutige requestId. **Fortsetzungs-Speicher** (der einzige „Cache“): Gespräch im Modell wird nur fortgesetzt, wenn Systemprompt, Sampler und Verlauf *exakt* gleich sind. Schlüssel ist eng genug, kein Weg zu fremden Antworten. Kleiner Mangel K5 (unten). |
| 6 Antwort zuordnen | Token → `updateMessage(answerId)` | Jede Anfrage schreibt nur in ihre eigene Blase. Wechselst du währenddessen die Figur, bricht `load()` die Anfrage ab, die Blase ist dann weg. |
| 7 Antwort speichern | `finally` in `send()` (Z. 1410–1416): `appendMessage(…, answerId, …)` | Genau einmal, nur wenn fertig und ohne Fehler, auch nach Stopp (Teiltext). Gespeichert wird der **angezeigte** Text, der rohe Modelltext nirgends (K6). |
| 8 Anzeige | `ChatScreen` `items(state.messages, key = { it.id })` (Z. 219) | Gleiche ID zweimal würde die App sofort abstürzen lassen; eine Blase kann also nicht doppelt stehen. |
| 9 Neu öffnen | `load()` → `ChatRepository.messages(conv)` `ORDER BY id` | Reihenfolge = Speicherreihenfolge, nicht Zeitstempel. Datenbank-Thread ist einspurig (`limitedParallelism(1)`), Nutzer- vor Antwortnachricht. |

## 3. Befunde

**K1 – Gelobte Antwort steht wörtlich in jeder späteren Anfrage (hoch, wahrscheinlichste Ursache).**
`StyleRepository.rate()` speichert bei 👍 bis zu 400 Zeichen der Antwort; `hints()` hängt die jüngste gelobte Antwort an
(„So eine Antwort mochte dein Gegenüber …“, bis 300 Zeichen) und `PromptBuilder.systemPrompt` schreibt sie in den
Systemprompt. Keine Prüfung, ob sie zur Lage passt. Das Beispiel bleibt nach „Neues Gespräch“ (`clearConversation`) und
nach Löschen der Antwort (`deleteMessage`) bestehen; nur „Gelernten Stil zurücksetzen“ im Gedächtnis-Bereich entfernt es.
Belegt durch `heute_gelobteAntwortStehtWoertlichInJederSpaeterenAnfrage`, `…UeberlebtNeuesGespraech`,
`…UeberlebtGeloeschteAntwort`. Trennung der Figuren hält (`stilbeispielBleibtBeiSeinerFigur`).
Seit ADR-029 (8.12.) so; das Lena-Beispiel ist ~230 Zeichen und passt ganz hinein.

**K2 – Fester Startwert im Chat (mittel, Verstärker).** `SamplingParams.CHAT_DEFAULT.seed = 0`; LiteRT setzt ihn bei jedem
neuen Modellgespräch. Gut für Messungen, im echten Chat aber: gleiche Lage → gleiche Antwort. Messläufe setzen ihre Seeds
selbst und wären von einer Änderung nicht betroffen.

**K3 – Keine Doppelt-Prüfung im normalen Chat (mittel).** `RepeatGuard` gibt es nur in Szenen und nur als Hinweis an das
Modell. Nach der Antwort prüft nichts, ob sie (fast) gleich einer früheren Antwort oder dem Stilbeispiel ist.

**K4 – Vorbereitete Meldung landet bei jedem App-Start im Chat (mittel).** `MainActivity` ruft bei jedem `ON_START`
`chatVm.takeProactive()` auf (MainActivity.kt:122), nicht nur beim Öffnen über die Benachrichtigung (das Extra
`EXTRA_FROM_NOTIFICATION` wird nicht ausgewertet). Der Text wurde beim letzten Wechsel in den Hintergrund aus den letzten
12 Nachrichten geschrieben (`prepareProactive`), steht dann aber an der aktuellen Stelle, ohne Zeitstempel (`at = 0`).
Er kann die letzte Antwort nachahmen. Passiert nur, wenn Morgen-/Abendnachrichten an sind und eine gefeuert hat.

**K5 – Fortsetzungs-Speicher von LiteRT: Zuordnung nicht an das eigene Gespräch gebunden (niedrig, latent).** Im `finally`
von `LiteRtLmEngine.generate` wird `active?.transcript` gesetzt, ohne zu prüfen, ob `active` noch das Gespräch *dieser*
Anfrage ist. Laufen zwei Anfragen gleichzeitig (Messlauf im Hintergrund plus Chat, Tagebuch), kann der Verlauf am falschen
Gespräch landen. Weil die Fortsetzung zusätzlich gleichen Systemprompt verlangt, führt das heute zu einem Neuaufbau oder
Abbruch, nicht zu fremdem Text. Gleichzeitige Anfragen schließen sich außerdem gegenseitig das Modellgespräch.

**K6 – Diagnose fehlt (mittel für die Fehlersuche).** Gespeichert wird nur der geglättete Text. Rohantwort, Request-ID,
übergebene Nachrichten-IDs, Fortsetzung ja/nein und Seed werden nirgends festgehalten. Fall 1/2/3 lässt sich im
Nachhinein auf dem Gerät nicht unterscheiden. Das Messen-Tab zeigt nur Tokenzahlen (`lastPromptParts`) und Fortsetzungsquote.

**K7 – Keine Verknüpfung Antwort → Nutzernachricht in der Datenbank (niedrig).** Reihenfolge stimmt heute, weil `send()`
sperrt und der DB-Thread einspurig ist. Für Diagnose und spätere Wiederholungen („Antwort neu erzeugen“) fehlt `reply_to`.

**Geprüft und unauffällig:** Gesprächs- und Figurentrennung beim Laden (`currentConversation`, `messages(conv)`), Paging
(es gibt keins, der ganze Verlauf wird geladen), doppelte Listener (`activeId.collect` lädt neu und bricht laufende
Anfrage ab), Streaming-Platzhalter (wird in `finally` immer abgeschlossen, fehlerhafte Blasen gehen nicht in den Verlauf),
Chat-Einstieg (idempotent über Transaktion), Wiederholungen nach Fehler (es gibt kein automatisches Retry), llama.cpp
(baut den Prompt jedes Mal ganz neu, Präfix-Wiederverwendung nur bei gleichen Token).

## 4. Zusammenhang mit den heutigen Änderungen

- PR #43/#61 (Zugkontext vor der Nachricht, Fortsetzung): nicht ursächlich. Das Stilbeispiel stand schon vorher im
  Systemprompt. #61 hat nur die Fortsetzung zurückgebracht; deren Schlüssel ist sauber (K5 ist ein Randfall).
- PR #43 (Wochentag): erklärt „Wie läuft dein Donnerstag?“. Stand die zweite Antwort an einem anderen Tag, ist „Donnerstag“
  dort falsch – ein weiteres Zeichen für Abschreiben statt neuem Antworten.
- PR #64 („erzähl auch von dir“) und #65 (Länge und Ton): ändern den Inhalt der Antworten, nicht die Zuordnung.

## 5. Korrekturplan (Phase 2, nur nach Freigabe)

| Nr | Änderung | Wo | Risiko | Test |
|---|---|---|---|---|
| P1 | 👍 nicht mehr wörtlich: statt des Antworttexts nur Merkmale („eher kurz, ein Emoji, endet ohne Frage“). Beispiel verfällt mit der Antwort (Löschen, Neues Gespräch). | `StyleRepository.hints`, `ChatRepository.deleteMessage/clearConversation` | Stil-Lernen etwas schwächer | K1-Tests umdrehen |
| P2 | Doppelt-Prüfung nach der Antwort: ist sie zu ≥ 80 % gleich einer der letzten 20 Antworten (oder dem Stilbeispiel), einmal neu erzeugen mit anderem Seed und Hinweis „nicht wiederholen“. | neu `conversation/RepeatCheck`, Aufruf in `send()` | ~1–3 s länger in seltenen Fällen | Ähnlichkeit synthetisch, Gerätefall CI |
| P3 | Seed je Zug aus der Request-ID statt fest 0 im echten Chat. Messläufe behalten feste Seeds. | `send()` (Sampling-Kopie) | Keins für Messungen | Test: zwei Züge, zwei Seeds |
| P4 | Vorbereitete Meldung nur übernehmen, wenn über die Benachrichtigung geöffnet; mit Zeitstempel; verwerfen, wenn sie einer der letzten Antworten zu ähnlich ist. | `MainActivity`, `takeProactive`, `prepareProactive` | Keins | Gerät |
| P5 | LiteRT: Verlauf nur am eigenen Gespräch merken (`active?.conversation === conversation`). | `LiteRtLmEngine.generate` finally | Keins | Code-Review (Android-Modul) |
| P6 | Diagnose ohne Texte: je Zug requestId, userMsgId, answerId, Anzahl/IDs der Verlaufsnachrichten, Hash von Systemprompt und Zugkontext, Fortsetzung ja/nein, Seed, Ähnlichkeit zur ähnlichsten früheren Antwort, roh = angezeigt ja/nein. Ringpuffer der letzten 50 Züge, im Messen-Tab als JSON exportierbar. | neu `TurnDiagnostics` (:conversation), `send()` | Keins (keine Texte, kein Netz) | JVM |
| P7 (optional) | `reply_to` an Antworten speichern (Migration v14). | Schema, `appendMessage` | Migration | Migrationstest |

Empfehlung: P1–P6 zusammen, P7 erst, wenn „Antwort neu erzeugen“ gebaut wird. Keine Neuentwicklung der Chat-Engine.

## 6. Was die Screenshots entscheiden (Gerätecheck für Patrick)

1. Steht unter der *ersten* der beiden Antworten „👍 gemerkt“? Dann ist K1 so gut wie sicher.
2. Gedächtnis-Bereich von Lena: Steht dort „Gelernten Stil zurücksetzen (N Rückmeldungen)“? Dann gibt es gelobte Beispiele.
3. Kam die zweite Antwort direkt nach einer eigenen Nachricht (Modell) oder stand sie beim Öffnen der App da (K4)?
4. Datum der beiden Stellen: anderer Tag und trotzdem „Donnerstag“ = abgeschrieben.

Synthetischer Gerätefall für Phase 3 (Messen-Tab, nach Freigabe): Lena, Zug 1 „Schickst du mir das Rezept?“-Lage,
Antwort mit 👍 markieren, dann fünf fremde Themen. Messgröße: Anteil Antworten mit ≥ 80 % Gleichheit zum Beispiel,
vorher/nachher, 3 Seeds.

## 7. Phase 2 – umgesetzt (Freigabe Patrick 10.12.2026, 21:10 UTC: „Freigeben wie empfohlen (P1–P6)“)

| Nr | Umsetzung |
|---|---|
| P1 | `StyleRepository.hints` schreibt nur noch Merkmale (`traits`: eher kurz/mittellang/ausführlich, Emojis, Frage am Ende). `ChatRepository.deleteMessage`, `clearConversation` und `ScenarioStore` (Treffen löschen) leeren den Beispieltext; die Bewertung bleibt. |
| P2 | `conversation/RepeatCheck`: Anteil gleicher Dreiwortfolgen ≥ 0,8 gegenüber den letzten 20 eigenen Antworten (normaler Chat) und den gelobten Texten, ab 8 Wörtern. In `ChatViewModel.send()` wird die Antwort dann einmal neu erzeugt (anderer Seed, Hinweis im Zugkontext). Nicht in Szenen, nicht nach Stopp. |
| P3 | `conversation/ChatSeed`: Seed je Gespräch und Tag. Innerhalb eines Tages bleibt der Sampler gleich, die LiteRT-Fortsetzung funktioniert weiter. |
| P4 | `MainActivity` übernimmt die Meldung nur nach Öffnen über die Benachrichtigung (`Proactive.fromNotification`), erst wenn der Chat geladen ist, mit Zeitstempel. Wer selbst schreibt, verwirft die alte Meldung. `prepareProactive` verwirft Texte, die eine der letzten Antworten wiederholen. |
| P5 | `LiteRtLmEngine.generate`: Verlauf nur am eigenen Gespräch merken, fremdes Gespräch nie schließen. |
| P6 | `conversation/TurnDiagnostics` (50 Züge, nur Arbeitsspeicher, keine Texte; Gesprächs-ID nur als Prüfsumme). Messen-Tab: „Diagnose teilen (JSON, ohne Chattexte)“. Felder: request_id, user_message_id, answer_id, previous_message_id, history_count, system_hash, turn_hash, seed, prompt_version, reused, attempts, similarity, raw_equals_shown, finish, ttft_ms, saved_answer_id, error. |

Tests: `ConversationIntegrityAuditTest` umgedreht (prüft jetzt die Korrektur, inkl. Screenshot-Fall als Regressionstest),
`TurnDiagnosticsTest`, `StyleTest` erweitert. Alle JVM-Tests grün (697). App-Teile (ViewModel, MainActivity, LiteRT) prüft
nur der CI-Build. Keine Datenbankmigration.

Offen für Phase 3 (Gerät): normaler Chat mit Lena, 👍 auf eine Antwort, danach fremde Themen; Diagnose teilen. Erwartung:
keine wortgleiche Wiederholung, `attempts` meist 1, Fortsetzung („reused“) weiter überwiegend true.
