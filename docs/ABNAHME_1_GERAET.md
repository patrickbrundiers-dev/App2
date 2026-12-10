# Abnahme 1 am Handy (etwa 30 Minuten)

Stand: 2026-12-10 · ab Release **build-339** oder neuer · gehört zum Audit (`docs/audit/`, Befund A02)

Diese Tests schließen die ältesten offenen Nachweise: Datenbank nach dem Fix vom 9.12., echter Offline-Betrieb, Gedächtnis über einen Neustart und Akku ohne Ladegerät. Es werden **keine Chat-Inhalte** in die Berichte geschrieben.

## Vorher
- Neuestes Release von GitHub installieren (über die alte App, nicht deinstallieren).
- Akku über 50 %, **Ladekabel ab**, Energiesparmodus aus.
- Andere Apps schließen.

## 1. Datenbank-Test (2 Minuten)
⚙ → **Messen** → **Datenbank-Test (Gedächtnis, ohne Modell)** → danach **Letzten Bericht teilen (JSON)** und die JSON-Datei hier hochladen.
Erwartet: alle Schritte grün, auch `restart_persist` (war am 9.12. rot) und `intimate_isolated`.

## 2. Gedächtnis über einen echten Neustart (3 Minuten)
1. Im Chat mit einer Figur schreiben: „Ich wohne in Musterstadt.“ (Unter der Nachricht steht „Gemerkt: …“.)
2. Android-Einstellungen → Apps → VERA → **Stopp erzwingen**.
3. VERA öffnen, Modell laden, fragen: „Weißt du noch, wo ich wohne?“
4. Bei einer **zweiten** Figur dieselbe Frage stellen. Sie darf es **nicht** wissen.

Notiere nur: Figur 1 weiß es ja/nein, Figur 2 weiß es ja/nein.

## 3. Offline-Test H im Flugmodus (10 Minuten)
1. **Flugmodus an** (WLAN und mobile Daten aus).
2. VERA mit **Stopp erzwingen** beenden, neu starten, Modell laden.
3. ⚙ → Messen → nur **H** auswählen → starten → **Letzten Bericht teilen (JSON)** → JSON hochladen (geht nach dem Test auch wieder mit Netz).
Erwartet: Im Bericht steht `airplane_mode: true`, der Test läuft durch.

## 4. Akku ohne Ladegerät (10 Minuten)
1. Ladekabel ab, Akkustand notieren (⚙ → Messen zeigt ihn oben).
2. ⚙ → Messen → **Tempo-Test (40 Prompts)** starten.
3. Danach Akkustand und Temperatur notieren, **Letzten Bericht teilen (JSON)**, JSON hochladen.

## Was du mir schickst
- Drei JSON-Dateien (Datenbank-Test, Test H, Tempo-Test).
- Zwei Zeilen zu Punkt 2 und die Akkustände vorher/nachher.

Ich werte alles aus und trage die Ergebnisse in `TEST_REPORT.md` ein. Was nicht gemessen wurde, bleibt dort „nicht gemessen“.
