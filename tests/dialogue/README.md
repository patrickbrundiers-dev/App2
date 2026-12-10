# Dialog-Testsuite (Auftrag §16.8 / §16.9)

Stand: 2026-12-10 · **Phase 3 gebaut** (WP4): Messen-Tab → „Dialogtests §16 (A–H)“. Erster Lauf (Phase 2) am 10.12. ausgewertet, Bericht in den Projektdateien.

### Phase 3 (seit 2026-12-10)
- Läuft über den Chat-Aufbau mit echter Figur (Livia; Figurwechsel zu Mara): Figurprofil, Gedächtnis (`TurnMemory`), Gesprächsfluss mit offenen Punkten (`ChatFlow`), Stilhinweise. Nicht enthalten: Beziehung, Tagesstimmung, Erwachsenenbereich.
- Eigene verschlüsselte Testdatenbank im Cache, nach jedem Seed gelöscht. Echte Chats bleiben unberührt.
- `setup` wird ausgeführt: `memories` (Fakt oder `story_event`), `open_threads` (`kind: plan` mit `due_days_ago` = Vorhaben mit Termin), `pause_before_hours`. `beliefs` und `concerns` gibt es in der App nicht; sie gehen nur als Promptzeilen der Figur ein.
- `prelude`: echte Vorlauf-Züge (DLG-F: 20). `restart_app`: Datenbank schließen und neu öffnen, Uhr +3 h, Verlauf aus der Datenbank; das Modell bleibt geladen. `switch_character`: zweite Figur, leerer Verlauf.
- Prüfungen laufen im Lauf (`DialogueChecks`): PASS/FAIL je Prüfung im Bericht (Version 2), dazu Info-Werte. Die menschlichen Bewertungen bleiben Handarbeit.

## Ziel

Reproduzierbare Prüfung des Charakterdenkens mit dem **tatsächlich verwendeten lokalen Modell auf dem Telefon**. Die Szenarien sind eigene Texte. Es werden keine Figuren, Namen oder Dialoge aus Fremd-Apps verwendet.

## Aufbau eines Szenarios (`scenarios/*.yaml`)

- `id`, `title`, `covers` (§16-Anforderungen)
- `setup`: Charakterprofil-Verweis, vorbelegter Zustand (Erinnerungen, Überzeugungen, Fäden) mit `origin`
- `turns`: Nutzereingaben; `restart_app: true` markiert einen App-Neustart dazwischen
- `checks`: 
  - `state`: deterministisch prüfbar (DB-Zustand nach dem Zug, z. B. Überzeugung `status`, Faden gefunden, keine Hochstufung von `origin`)
  - `auto`: automatisch prüfbare Textheuristiken (z. B. `stance` ≠ `agree`, Floskel-Verbot, Wiederholungsquote)
  - `human`: Bewertungsfragen für Patrick (Blindbewertung 1–5), weil Sprachqualität und Glaubwürdigkeit nicht verlässlich automatisch prüfbar sind
- `seeds`: feste Sampling-Seeds; jedes Szenario läuft mit **3 Seeds**, ein Test gilt als bestanden, wenn alle `state`-Checks in 3/3 und `auto`/`human` in mindestens 2/3 Läufen bestehen

## Protokoll je Lauf (§16.9)

Die App (`:bench`, Modus „Dialogtest") schreibt pro Lauf eine JSON-Datei mit:
Test-ID, Modell (Datei + SHA-256), Runtime + Version, Backend, Seed, vollständiger Dialog, `stance`/Zustandsfelder, DB-Zustand vorher/nachher (nur testrelevante Tabellen), Ergebnis je Check, erkannte Fehlerursache (Freitext, nachträglich), Latenz (TTFT, Gesamt), tok/s, Peak-RAM, Thermal-Status.
Die Datei wird über den Teilen-Dialog exportiert und in `tests/dialogue/results/<datum>/` eingecheckt. Ergebnisse werden in `TEST_REPORT.md` zusammengefasst, und fehlgeschlagene Tests werden nicht deaktiviert.
