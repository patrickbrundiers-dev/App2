# VERA – Befunde und technische Schulden

Stand: 2026-12-10 · `main` @ `d43b153`
Fehlerklassen nach Plan §7.3: **P0** Datenschutz/Netz/Datenverlust/unzulässige Freigabe · **P1** falsche Zuordnung, Persistenzfehler, Absturz, Sicherheitszustand umgangen · **P2** deutliche Qualitäts-/Bedienprobleme · **P3** kosmetisch.
„Risiko“ ist eine Einschätzung aus dem Code, kein beobachteter Fehler, wenn nicht anders angegeben.

**Ergebnis vorweg:** Kein auf dem Gerät beobachteter P0-Fehler. Aus dem Code ergibt sich **ein P1** (T15: Schutzfilter greifen in Szenen erst nach dem Stream) und ein P0-Verdacht (A01), der sich als harmlos herausgestellt hat (Firebase-Ausnahmeklassen aus Google-Play-Bausteinen von LiteRT-LM, kein Netzwerk-Client). T15 ist behoben (siehe dort).

---

## A – Klären vor WP1

### A01 · Netzwerk-Bibliothek im APK (geklärt 2026-12-10: kein P0)
- **Stelle:** `.github/workflows/build.yml`, Schritt „APK auf Netzwerk-Bibliotheken prüfen“; Build #320 meldete `::warning::Netzwerk-Bibliothek im DEX gefunden`.
- **Ergebnis (APK `build-320` heruntergeladen und DEX ausgewertet):** Treffer waren nur vier Firebase-*Ausnahmeklassen* (`FirebaseException`, `FirebaseApiNotAvailableException`, `FirebaseExceptionMapper`) aus `play-services-basement` 18.4.0. Kein HTTP-Client (kein okhttp, retrofit, ktor, volley, cronet).
- **Mitgebracht von LiteRT-LM** (transitiv): `play-services-basement`/`-tasks`, Play `ai-delivery` 0.1.1-alpha01, `asset-delivery` 2.3.0, `core-common`, WorkManager, Room. Im Manifest stehen dadurch u. a. `AssetPackExtractionService`, `ExtractionForegroundService`, `SessionStateBroadcastReceiver`. Diese reden nur per IPC mit dem Play Store (Modell-Auslieferung über Google Play); VERA ruft sie nirgends auf (Modelle per Dateiimport).
- **Auswirkung:** Die App selbst kann weiterhin nicht ins Netz (keine `INTERNET`-Berechtigung, im Build erzwungen). Offen bleibt ein P3-Punkt „Berechtigungen minimal“: Play-Komponenten im Manifest, die VERA nicht braucht.
- **Erledigt:** CI-Scan bricht jetzt hart ab, wenn ein echter HTTP-Client im DEX auftaucht, und listet Play-/Firebase-Klassen nur zur Information.
- **Rest (WP7):** Play-Komponenten per `tools:node="remove"` aus dem Manifest nehmen, erst nach Gerätetest (Absturzrisiko beim Modell-Laden ausschließen). **Aufwand:** S.

### A02 · Gerätenachweise fehlen (P1 für Release, nicht für Entwicklung)
- **Stelle:** `docs/VERA_SMARTPHONE_KI_BENCHMARK.md` Abschnitte 8/11; `vera-db-test-20261209` (Build 71: `restart_persist` fehlgeschlagen, danach Fix ADR-036).
- **Beobachtet:** Flugmodus-Lauf, Akku ohne Ladegerät, BM-L (getrenntes Intimgedächtnis auf dem Gerät) und eine Wiederholung des Datenbank-Tests nach ADR-036 sind nicht dokumentiert.
- **Lösung:** Ein gebündelter Gerätelauf („Abnahmelauf 1“) mit Datenbank-Test, BM-L und H im Flugmodus; JSON hochladen.
- **Abhängigkeiten:** Patrick am Gerät. **Aufwand:** S (für Claude), ca. 30 min am Gerät.

---

## T – Technische Schulden

### T01 · Gesprächssteuerung steckt im ViewModel und ist ungetestet (P1-Risiko)
- **Stelle:** `app/src/main/kotlin/de/vera/app/chat/ChatViewModel.kt` (1.825 Zeilen), `send()` Z. 924–~1300.
- **Beobachtet:** Reihenfolge von Stopp-Prüfung, Altersprüfung, Gedächtnis, Beziehung, Prompt und Speicherung ist nur hier codiert. `:app` hat **0 Tests**. Die Bausteine selbst sind gut getestet (517 Tests), ihr Zusammenspiel nicht.
- **Auswirkung:** Eine spätere Änderung (z. B. WP1) kann unbemerkt die Reihenfolge brechen, etwa dass Stopp vor dem Modell wirkt.
- **Lösung:** Den Ablauf von `send()` schrittweise in eine JVM-Klasse `TurnPipeline` (neues Modul `:conversation` oder `:core:memory`) verschieben, ohne Verhalten zu ändern. Tests mit `:ai:engine-fake` und SQLite-Testdatenbank.
- **Tests:** Reihenfolge-Tests „Stopp vor Modell“, „kein Gedächtnis im Rollenspiel“, „intime Nachricht nie außerhalb ihrer Szene im Prompt“, „Antwort nach Fehler nicht gespeichert“.
- **Abhängigkeiten:** vor WP1 und WP3. **Aufwand:** L.
- **Stand 2026-12-10:** Schritt 1 erledigt (ADR-047): neues Modul `:conversation` mit `TurnGate` (Prüfungen vor dem Modell) und `TurnFinisher` (Anzeige-Regeln), 10 Tests. Schritt 3 (T02) erledigt. Schritt 2a (`TurnContext`, `TurnPrompt.assemble`, 3 Tests) erledigt; 2b teilweise: Gedächtnis des Zugs in `TurnMemory` (5 Tests mit SQLite: Trennung je Figur, Korrektur, kein Lernen im Rollenspiel/in Szenen). Beziehung, Stimmung, Erwachsenenbereich und Treffen folgen mit WP3.

### T02 · Sieben Nebenpfade zum Modell mit eigenem Prompt (P2)
- **Stelle:** `ChatViewModel.kt` – `summarizeScene` Z. 568, `prepareProactive` 742, `writeDiary` 813, `updateSceneState` 862, `generateMeetupOpening` 1352, `backgroundAnswer` 1590, `generateOpening` 1711.
- **Beobachtet:** Jeder Pfad ruft `PromptBuilder` mit eigener Auswahl an Blöcken auf. Welche Profil-, Rollen- und Schutzzeilen jeweils dabei sind, ist nicht zentral festgelegt.
- **Auswirkung:** Charakter klingt in Tagebuch, Begrüßung oder Benachrichtigung anders; Schutzregeln könnten in einem Pfad fehlen.
- **Lösung:** Gemeinsame `PromptContextFactory` mit Pflichtblöcken (Identität, Rolle, Schutz) und Pfad-spezifischen Zusätzen; im Zuge von T01.
- **Tests:** Je Pfad ein Test „Pflichtblöcke vorhanden“. **Abhängigkeiten:** T01. **Aufwand:** M.
- **Erledigt 2026-12-10:** `SidePrompts` in `:conversation` baut alle sieben Nebenwege. Sichtbare Wege (Benachrichtigung, Chat-Einstieg, Treffen-Eröffnung) tragen Profil, Stil und Anrede, interne nur den Steckbrief. Neu dadurch: Benachrichtigungen bekommen das Profil der Figur (vorher nur Steckbrief). 3 Tests.

### T03 · Zwei Stimmungssysteme im selben Prompt (P2)
- **Stelle:** `character_mood` + `MoodRules.promptLines` (`relationship/state/.../state/Mood.kt`, Aufruf `ChatViewModel.kt` Z. 1134) und `emotional_states` + `EmotionRules` (`relationship/state/.../domain/RelationshipContext.kt` Z. 57).
- **Beobachtet:** Beide schreiben eine Gefühls-Zeile in den Prompt („Stimmung …“ und „Deine Gefühle gerade: …“).
- **Auswirkung:** Widersprüchliche Vorgaben (z. B. „fröhlich“ und „gekränkt“), schwer nachvollziehbar. Widerspricht Plan §6 „Ein Zustand – eine Quelle“.
- **Lösung:** Tagesstimmung als Eingabe von `EmotionRules` behandeln und nur eine Zeile ausgeben; Anzeige im Chatkopf aus derselben Quelle.
- **Tests:** Prompt enthält genau eine Gefühlszeile; Stimmung ändert keine Identitätsfelder. **Abhängigkeiten:** WP3. **Aufwand:** M.
- **Erledigt 2026-12-10 (WP3, ADR-049):** `FeelingLine` verschmilzt beide zu einer Zeile; Tests `FeelingLineTest`, `RelationshipDialogTest`.

### T04 · Alte Beziehungslogik läuft neben der neuen (P3)
- **Stelle:** `relationship/state/.../state/Relationship.kt` (12-Stufen-Modell, 242 Z.), Tabelle `relationship_state`, `LegacyBridge` (`RelationshipContext.kt` Z. 122).
- **Beobachtet:** Seit ADR-042 ist `relationship_state` nur Anzeige-Projektion. Die alte Klasse wird weiter gepflegt (PR #39 hat sie noch geändert).
- **Lösung:** Anzeige direkt aus dem Domain-Modell; alte Tabelle in einer späteren Migration nur noch lesen, dann entfernen (mit Migrations- und Rückfallplan).
- **Tests:** Anzeige-Test gegen Domain-Modell; Migrationstest. **Abhängigkeiten:** WP3. **Aufwand:** M.
- **Teilweise erledigt 2026-12-10 (ADR-049):** Die App liest die Tabelle nicht mehr. Entfernen folgt mit Migration in WP7.

### T05 · Drei Szenenbegriffe ohne gemeinsame Beschreibung (P3)
- **Stelle:** `scenarios` (Treffen, `de.vera.scenario`), `adult_scenes` (`AdultSession`), `conversations.scene` (Rollenspiel-Text).
- **Beobachtet:** Fachlich getrennt und jeweils getestet, aber die Regeln, wie sie sich gegenseitig ausschließen (z. B. `ScenarioGuards.blocksNearness`), stehen nur im Code.
- **Lösung:** Kurzes ADR „Szenenarten und Vorrang“; keine Code-Änderung nötig. **Aufwand:** S.
- **Erledigt 2026-12-10:** ADR-049.

### T06 · Ungenutzter Code (P3)
- **Stelle:** `ai/response-parser/.../StreamingResponseParser.kt` (349 Z., nur in Tests genutzt; JSON-Antwortformat wurde durch ADR-023-Textformat ersetzt), `relationship/state/.../domain/Phases.kt` `PhaseRequirements` (keine Referenz), `core/memory/.../RoleStore.kt` `RoleInfo` (keine Referenz), `app/.../memory/DbSpike.kt` (360 Z. Spike-Code, im Messen-Tab noch erreichbar).
- **Lösung:** Nach Rückfrage entfernen oder als „nur Messen“ kennzeichnen. Löschen erst nach Freigabe (Plan §10). **Aufwand:** S.

### T07 · Fehler werden still verschluckt (P2)
- **Stelle:** 48× `runCatching` in `ChatViewModel.kt`, ~93× in `:app`.
- **Beobachtet:** Schlägt z. B. Wissen, Treffen oder Initiative fehl, läuft der Zug ohne diesen Block weiter, ohne Hinweis.
- **Auswirkung:** Gewollt robust, aber Fehler in Gedächtnis/Treffen bleiben unsichtbar.
- **Lösung:** Fehler pro Block in der Karte „Letzter Chat-Prompt“ (Messen-Tab) zählen, ohne Inhalte. **Aufwand:** S.

### T08 · Antwort wird erst nach dem Stream gespeichert (P3)
- **Stelle:** `ChatViewModel.kt` Z. ~1271 (`finally` → `appScope.launch { appendMessage(... "ASSISTANT" ...) }`).
- **Beobachtet:** Nutzernachricht wird vor dem Modell gespeichert, Antwort danach. Wird die App während des Streams beendet, fehlt die Antwort im Verlauf (gewollt: nur fertige Antworten).
- **Lösung:** Beim Laden eine Nutzernachricht ohne Antwort erkennen und „Antwort fehlt – neu erzeugen?“ anbieten. **Aufwand:** S.

### T09 · Modulgrenzen passen nicht zu den Namen (P3)
- **Stelle:** `RelationshipEngine` in `:core:memory`; Szenario-Domain (`de.vera.scenario`) in `:relationship:state`; `:core:memory` hängt von `:relationship:state` ab.
- **Lösung:** Nur dokumentieren; Verschieben erst, wenn T01 erledigt ist. **Aufwand:** M.

### T10 · Gedächtnisabruf nur über Stichwörter, Fakten nur über Regeln (P2, Produktlücke)
- **Stelle:** `MemoryRepository.retrieve` (`core/memory/.../MemoryRepository.kt` Z. 156), `FactExtractor`.
- **Beobachtet:** FTS5 + Wichtigkeit + Aktualität; keine Embeddings. Fakten werden per Regeln erkannt, nicht per Modell. Bewusste Stufe 1 (ADR-026).
- **Lösung:** In WP1 messen, bevor gebaut wird: Testkorpus mit 30/100/300 Zügen, Trefferquote FTS vs. kleines lokales Embedding-Modell. **Aufwand:** L.

### T11 · Keine Gesprächsverzweigung (Produktlücke)
- **Stelle:** `branch_id` existiert in Beziehungstabellen (immer `''`) und Scope `BRANCH` in `memory_items`; keine Logik, keine Oberfläche.
- **Auswirkung:** Plan-Anforderungen P1.3, P3.8, PRD-7/8 offen.
- **Lösung:** Erst entscheiden, ob gewünscht (Patrick). Dann `conversations.branch_of` + Kopie bis Verzweigungspunkt. **Aufwand:** L.

### T12 · Sicherung ohne Passwort enthält den DB-Schlüssel (P2, Datenschutz)
- **Stelle:** `app/.../backup/BackupManager.kt` Z. 26–40.
- **Beobachtet:** Ohne 18+-Daten ist ein Passwort optional; das Archiv enthält dann Datenbank **und** Schlüssel, also lesbare Chats und Erinnerungen für jeden, der die Datei hat. Bewusste Entscheidung E6 (ADR-040).
- **Lösung:** Passwort immer verlangen oder deutlich warnen. Entscheidung Patrick. **Aufwand:** S.

### T13 · CI-Wartung (P3, Actions erledigt 2026-12-10)
- **Stelle:** `build.yml`: `actions/checkout@v4`, `actions/setup-java@v4` (Node-20-Warnung); 20 Branches, die vollständig in `main` enthalten sind.
- **Lösung:** Actions auf v5; alte `claude/*`-Branches löschen (nach Freigabe). **Aufwand:** S.

### T14 · Veraltete Dokumentation (P2)
- **Stelle:** `README.md` („Es gibt noch keinen App-Code“), `TEST_REPORT.md` („keine Tests ausgeführt“), Kopfzeilen „Phase 1, nicht implementiert“ in `ARCHITECTURE.md`, `AI_ENGINE.md`, `DATABASE_SCHEMA.md`, `PRIVACY_AND_SECURITY.md`, `RELATIONSHIP_ENGINE.md`, `CHARACTER_REASONING.md`; `PERFORMANCE_REPORT.md` („noch keine Messwerte“, obwohl Benchmark vorliegt).
- **Erledigt:** `README.md`-Status, `TEST_REPORT.md` und ein Hinweis „Historisches Planungsdokument“ mit Verweis aufs Audit in den sieben genannten Dateien.

### T15 · Schutzfilter greifen erst nach dem Stream (P1, behoben 2026-12-10)
- **Stelle:** `ChatViewModel.kt` Z. 1198 (jeder Token wird sofort über `AdultSession.displayText` angezeigt; `displayText` entfernt nur Marken, `core/memory/.../AdultSession.kt` Z. 203). Die Prüfungen `AgeGuard.checkText` (`AdultSession.afterModel` Z. 207) und „ausgeschlossenes Thema“ (`ChatViewModel.kt` Z. 1234) laufen erst bei `GenerationEvent.Done`.
- **Beobachtet (aus dem Code):** In einer laufenden 18+-Szene steht eine Antwort, die später wegen Alters-Hinweis oder ausgeschlossenem Thema ausgeblendet wird, während des Streams einige Sekunden lesbar auf dem Bildschirm. Gespeichert wird sie nicht. Auf dem Gerät nicht beobachtet.
- **Auswirkung:** Die Schutzregel wirkt für Speicher und Verlauf, aber nicht für die Anzeige. Nach Plan §7.3 ein P1 („Sicherheitszustand wird umgangen“), wenn auch nur kurz.
- **Lösung:** Während einer Szene den laufenden Text bei jedem Token (oder je Satz) mit `AgeGuard.checkText` und `blockedTopicsIn` prüfen; bei Treffer Stream abbrechen und sofort den Ausblendetext zeigen. Alternative: in Szenen satzweise statt tokenweise anzeigen.
- **Tests:** Unit-Test mit Fake-Engine, die einen Treffer mitten im Stream liefert: kein Zwischenstand mit dem Treffer wird angezeigt.
- **Erledigt:** `AdultSession.streamBlocked` prüft bei jedem Token mit denselben Regeln wie `afterModel`, ohne Zustand zu ändern; `ChatViewModel` zeigt ab dem Treffer „(Antwort wird geprüft …)“, bei Abbruch „(Antwort ausgeblendet …)“. 3 neue Tests in `AdultSessionTest`. Auf dem Gerät noch nicht beobachtet.

---

## Was gut ist (bewusst festgehalten, damit es nicht neu gebaut wird)

- Zustimmung, Stopp und Altersprüfung sind App-Logik vor dem Modell und breit getestet (`:relationship:consent`, 86 Tests).
- Datenbank-Schema mit harten CHECK-Regeln zur Herkunft von Erinnerungen, getrenntem Intimgedächtnis, Migrationstests v1→v12.
- Import kann Schutz nicht lockern: `adultLocked`/`friendshipOnly` bleiben gesetzt (`CharacterSettingsRepository.save` Z. 69–71), 18+-Einstellungen werden nicht exportiert, Alter < 18 wird abgelehnt (`ImportRoundTripTest`).
- Profiländerungen werden versioniert (`character_versions`, „Vor Import“).
- Offline per Manifest-Prüfung im Build erzwungen.
