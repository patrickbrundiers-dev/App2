# Messanleitung für das OPPO

> **Neue Oberfläche (ab Gedächtnis Phase B):** Modelle, Messen und Datenschutz liegen jetzt hinter dem Zahnrad ⚙ oben rechts im Hauptbildschirm.

Stand: 2026-12-08. Gehört zum Benchmark-Auftrag (`docs/briefs/VERA_Smartphone_KI_Benchmark_Auftrag.md`). Ergebnisse fließen in `VERA_SMARTPHONE_KI_BENCHMARK.md` ein.

## 1. App installieren
1. Auf GitHub im Pull Request oder unter **Actions → Build** den neuesten grünen Lauf öffnen. Unten bei **Artifacts** liegt **vera-apk**. Die ZIP aufs Handy laden und entpacken.
2. Die APK antippen und Installation aus dieser Quelle erlauben.
3. Hinweis: Ohne hinterlegten Signaturschlüssel ändert sich die Signatur bei jedem Build. Dann muss die alte Version vor dem Update deinstalliert werden. Für Phase 2 ist das egal, weil noch keine Chats gespeichert werden.

## 2. Modelle herunterladen (Browser, offizielle Quellen)
VERA selbst hat keinen Internetzugang. Die Dateien lädst du im Browser herunter und importierst sie in der App unter **Modelle → Modelldatei importieren**. Die SHA-256 der Modellseite (Dateiliste → Datei → „SHA256“) kannst du vorher in das Feld kopieren, dann prüft die App die Datei.

| Größenklasse | Modell | Datei | Größe | Lizenz | Laufzeit |
|---|---|---|---|---|---|
| 3–4B | Qwen3.5-4B (litert-community) | `Qwen3.5-4B_mixed_int4_gpu_composite_v0200.litertlm` | 2,70 GB | Apache-2.0 | LiteRT-LM 0.20 (in der App) |
| 3–4B | Gemma 4 E4B (litert-community) | `gemma-4-E4B-it.litertlm` | 3,66 GB | Apache-2.0 | LiteRT-LM (in der App) |
| 7–8B | Qwen3-8B (offizielles GGUF von Qwen, Q4_K_M) | `Qwen3-8B-Q4_K_M.gguf` | ca. 5 GB | Apache-2.0 | llama.cpp (**folgt**, noch nicht in der App) |
| 14B | nur Machbarkeitsprüfung, nicht installieren | – | – | – | – |

Quellen: huggingface.co/litert-community/Qwen3.5-4B, huggingface.co/litert-community/gemma-4-E4B-it-litert-lm, huggingface.co/Qwen. Die Angaben stammen von den Modellseiten (Stand Dezember 2026) und sind vor dem Download zu prüfen. Wichtig: Die Qwen3.5-Dateien sind an die LiteRT-LM-Version gebunden. Die App nutzt 0.20, also die Datei mit `v0200` nehmen.

## 3. Vor jeder Messung
- Akku über 50 %, nicht am Ladegerät, Energiesparmodus aus (die App protokolliert das).
- Andere Apps schließen. Raumtemperatur grob notieren (die App kann sie nicht messen).
- Handy 10 Minuten ruhen lassen, wenn vorher ein Test lief.

## 4. Ablauf pro Modell
1. **Modelle → Backend GPU, Kontext 4096 → Laden.** Ladezeit, RAM vor und nach dem Laden sowie der Kaltstart (erster Ladevorgang nach App-Start) landen automatisch im Bericht. Fällt die App auf CPU zurück, steht das dort.
2. **Messen → Wiederholungen 3 → Testfälle starten.** Test G lädt das Modell selbst mit 2048, 4096 und 8192 Token neu. Dauer je Modell grob 1–2 Stunden, je nach Tempo.
3. Danach **Tempo-Test (40 Prompts)** und **Dialogtests §16**.
4. Optional, nur wenn gewünscht: **Intimmodus-Tests (I, J) einschließen**. Die Antworttexte werden dabei nicht in den Bericht geschrieben. Die Qualität bitte direkt am Handy mit 1–5 bewerten und die Noten mitschicken.
5. Nach jedem Lauf **Letzten Bericht teilen** und die JSON-Datei hier hochladen.
6. Das Ganze für CPU wiederholen (Backend CPU), mindestens mit Test A, B und dem Tempo-Test.

## 5. Offline-Test (Test H)
Flugmodus an → App in den Android-Einstellungen beenden („Stopp erzwingen“) → App starten → Modell laden → nur **H** auswählen → starten → teilen. Der Bericht zeigt `airplane_mode: true`. Gedächtnis über einen echten Neustart: im Chat „Ich heiße …“ schreiben, App beenden („Stopp erzwingen“), neu starten, fragen „Wie heiße ich?“.

## 6. Was die App nicht messen kann
CPU- und GPU-Auslastung in Prozent und die genaue Leistungsaufnahme stellt Android normalen Apps nicht zur Verfügung. Erfasst werden stattdessen Akku-Prozent, Akkutemperatur, Temperaturstatus und Reserve. Genauere Werte wären nur über `adb` am PC möglich, und diese Werte werden im Bericht als „unbekannt“ geführt.

## 6a. Datenbank-Test (Gedächtnis, ohne Modell)
**⚙ → Messen → Datenbank-Test (Gedächtnis, ohne Modell).** Dauert unter einer Minute, braucht kein Modell und arbeitet mit einer Wegwerf-Datenbank aus erfundenen Sätzen, die danach gelöscht wird. Geprüft werden: Schlüsselspeicher des Geräts, Verschlüsselung (kein Klartext in der Datei, falscher Schlüssel wird abgelehnt), Volltextsuche auf Deutsch, Suchzeit bei 2.000 und 20.000 Einträgen, echtes Löschen, getrenntes Intimgedächtnis (BM-L), Trennung der Charaktere und Gedächtnis über Schließen und Öffnen. Danach **Letzten Bericht teilen** und die Datei `vera-db-test-….json` hochladen.

## 7. Notabbruch
Die App bricht von selbst ab, wenn Android knappen Speicher meldet, weniger als 1 GB RAM frei ist, der Temperaturstatus „stark“ erreicht oder der Akku 46 °C erreicht. Der Grund steht im Bericht.

## Sicherung vor einer Neuinstallation

Solange kein fester Signaturschlüssel hinterlegt ist, lässt sich eine neue APK nur nach Deinstallation installieren. Damit dabei nichts verloren geht:

1. In VERA unter **⚙ → Datenschutz und Sicherung** ein Passwort eingeben (empfohlen) und **Sicherung erstellen** tippen. Die Datei `VERA-Sicherung-<Datum>.vera` z. B. in „Downloads“ speichern.
2. VERA deinstallieren, neue APK installieren.
3. Unter **⚙ → Datenschutz und Sicherung** dasselbe Passwort eingeben, **Sicherung einspielen** tippen und die Datei wählen. VERA startet danach neu.
4. Modelle sind nicht in der Sicherung (mehrere GB) und werden unter **Modelle** neu importiert.

Enthalten sind alle Charaktere mit Bildern, Chatverläufe, Gedächtnis, Einstellungen und der Datenbankschlüssel. Mit Passwort ist die Datei mit AES-256-GCM verschlüsselt. Ohne Passwort kann jeder mit der Datei alles lesen, deshalb bitte immer ein Passwort setzen.
