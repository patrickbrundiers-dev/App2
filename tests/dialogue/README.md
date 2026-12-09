# Dialog-Testsuite (Auftrag §16.8 / §16.9)

Stand: 2026-12-08 · **Nur Spezifikation.** Der Runner wird in Phase 3 gebaut. Bisher wurde kein Test ausgeführt.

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
