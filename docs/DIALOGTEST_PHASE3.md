# Dialogtest §16 – Phase 3 (Stand 2026-12-10)

## Auf dem Handy
1. Neuen Build installieren, Gemma 4 E4B laden.
2. Messen-Tab → „Dialogtests §16 (A–H)“ starten. Der Lauf hat rund 140 Antworten und dauert etwa 10–15 Minuten. Er läuft im Hintergrund weiter.
3. Danach die JSON-Datei teilen und hochladen.

## Was neu ist
- Echte Figur (Livia, beim Wechsel Mara), Gedächtnis, offene Punkte, Stilhinweise wie im Handy-Chat.
- Alle Vorbereitungen werden ausgeführt: Erinnerungen, Vorhaben mit Termin, 20 Vorlauf-Nachrichten (F), Neustart (Datenbank zu/auf, +3 h), Figurwechsel, 48 h Pause (G).
- Eigene verschlüsselte Testdatenbank, wird nach jedem Seed gelöscht.
- Bericht `vera_dialogue` Version 2: je Seed die Prüfungen mit PASS/FAIL/MANUAL/NOT_SUPPORTED und kurzer Begründung.

## Grenzen
- Ohne Beziehungssystem, Tagesstimmung, Erwachsenenbereich.
- Haltungen und innere Konflikte (§16.3.2/3) gibt es in der App nicht; sie gehen nur als Promptzeilen ein.
- Automatische Prüfungen sind Stichwort- und Regelprüfungen. Ob eine Antwort gut ist, bleibt Handbewertung.
- E-state (gespeicherter Zustand nach dem Neustart) wird nicht geprüft.
