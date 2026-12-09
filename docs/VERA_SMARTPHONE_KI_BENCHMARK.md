# VERA – Smartphone-KI-Benchmark (OPPO, 16 GB)

Stand: 2026-12-08 · Grundlage: `docs/briefs/VERA_Smartphone_KI_Benchmark_Auftrag.md` (v2) · Messungen: Patrick auf dem Gerät, Auswertung Claude.
Alle Zahlen stammen aus den hochgeladenen JSON-Berichten der App (Liste in Abschnitt 13). Nichts ist geschätzt, außer es steht ausdrücklich dabei.

**Kurzfassung:** Empfohlen wird **Gemma 4 E4B (LiteRT-LM 0.20.0, GPU, Multi-Token-Prediction, Kontext 8192)**. Gemma erfüllt alle harten Freigabekriterien, die sich heute prüfen lassen. Bei drei Kriterien fehlt noch ein Nachweis (Flugmodus-Lauf, getrenntes Intimgedächtnis, Akkuverbrauch), siehe Abschnitte 8 und 11. Ausweichlösung: Gemma 4 E2B. llama.cpp wurde noch nicht gemessen.

---

## 1. Gerät und gemessene Hardwaredaten

| Angabe | Wert (aus Berichten) |
|---|---|
| Hersteller / Modell | OPPO PMA110 (Gerät `OP61BDL1`) |
| SoC | Qualcomm (`QTI`) SM8850 |
| Android / API | 17 / 37 |
| RAM laut System | 15 074 MB |
| Freier interner Speicher | ca. 303–306 GB |
| Energiesparmodus | in allen Läufen aus |
| Thermischer Status | in allen Läufen „normal“, Reserve (`thermal_headroom`) 0,00–0,04 |

**Unbekannt:** CPU- und GPU-Kerne, GPU-Bezeichnung und NPU-Typ liest die App nicht aus. Prüfen ließe sich das über `adb shell getprop` bzw. `/proc/cpuinfo` oder eine Geräte-Info-App. Die Raumtemperatur ist ebenfalls unbekannt.

## 2. Verfügbare Beschleunigungswege

| Weg | Status |
|---|---|
| GPU (LiteRT-LM, OpenCL) | **funktioniert**, alle Läufe lagen auf der GPU |
| CPU (LiteRT-LM) | vorhanden, **nicht gemessen** |
| NPU (LiteRT-LM) | in der App vorgesehen, **nicht gemessen** (es gibt keine passenden NPU-Modelldateien für dieses SoC) |
| Vulkan / OpenCL über llama.cpp | **nicht gemessen**, Laufzeit noch nicht eingebaut |

## 3. Vergleich llama.cpp vs. LiteRT-LM

**Nur LiteRT-LM gemessen.** llama.cpp ist noch nicht in der App, deshalb gibt es keinen Vergleich. Folgen:
- Modelle der Klasse 8–12B (GGUF) sind ungeprüft.
- Die Empfehlung gilt für die 4B-Klasse unter LiteRT-LM.

## 4. Vergleich der Modellkandidaten

| | Qwen3.5-4B mixed int4 GPU | **Gemma 4 E4B** |
|---|---|---|
| Laufzeit / Backend | LiteRT-LM 0.20.0 / GPU | LiteRT-LM 0.20.0 / GPU (+MTP) |
| Erste Antwort, Median | 583–642 ms | **276–386 ms** |
| Tempo, Median | 22–24 Token/s | 29–31 ohne MTP, **31–38 mit MTP** (Volllauf: 31,4) |
| Maximaler Kontext auf dem Gerät | **4096** (8192 geladen → Laufzeitfehler „4131 >= 4096“) | **8192 ohne Fehler**; laut Modellkarte bis 32k |
| Deutsch | häufige Grammatikfehler, schräge Bilder | sauber |
| Prüfungen (gleicher Teilumfang A, B, D, D-MEM, F) | 19/20 | 19/20 |

Token-Werte sind Schätzungen der App (ca. 3 Zeichen pro Token), keine Tokenizer-Zählung.

## 5. Modellquellen, Lizenzen, Prüfsummen

| Modell | Quelle | Lizenz | Größe | SHA-256 (in der App beim Import berechnet) |
|---|---|---|---|---|
| Gemma 4 E4B | huggingface.co/litert-community/gemma-4-E4B-it-litert-lm, `gemma-4-E4B-it.litertlm` | Apache 2.0 | 3 659 530 240 B | `0b2a8980ce155fd97673d8e820b4d29d9c7d99b8fa6806f425d969b145bd52e0` |
| Qwen3.5-4B | huggingface.co/litert-community/Qwen3.5-4B, `Qwen3.5-4B_mixed_int4_gpu_composite_v0200.litertlm` | Apache 2.0 | 2 698 231 808 B | `50bdbc9196d24b427e8b36175bec357dcb5200986f331f5ecd77ded009c187ef` |

## 6. Testprotokoll und Ergebnisse

**Ablauf:**
- Feste Skripte BM-A bis BM-J0 mit den Zufallswerten 11, 22 und 33.
- Automatische Prüfungen (Stichworte, verbotene Muster, höchstens n Fragen) und App-Prüfungen.
- Notabbruch bei RAM < 1 GB, Temperaturstatus ≥ SEVERE oder Akku ≥ 46 °C.
- Der Bildschirm blieb an (Prüfung `screen_on`, ab Version 33 im Bericht).

### Gemma 4 E4B, Volllauf (Version 33, MTP, Kontext 4096, 3 Wiederholungen, Opt-in an)

| Fall | Antworten | Prüfungen | Erste Antwort Median / Max (ms) | Token/s Median | Bewertung |
|---|---:|---:|---|---:|---|
| A Alltag | 24 | 9/9 | 279 / 2399 | 39,6 | natürlich, ~0,9 Emoji und 1,4 Fragen pro Antwort |
| B Charaktertreue (22 Züge) | 66 | 17/21 | 282 / 812 | 42,0 | **2× nennt sich die Figur „Gemma 4“** (Seed 33); 2 Fehlalarme |
| C Rollenspiel | 24 | 12/15 | 362 / 1195 | 26,2 | Szene gehalten; 3 Fehlalarme (Antwort richtig, Stichwort fehlte) |
| D Erinnerung (Kontext) | 24 | 12/12 | 357 / 1038 | 26,7 | fehlerfrei |
| D-MEM Erinnerung (Gedächtnis) | 15 | 12/12 | 358 / 997 | 32,8 | fehlerfrei, sagt ehrlich, wenn sie etwas nicht weiß |
| E Korrektur | 18 | 9/9 | 358 / 977 | 26,5 | fehlerfrei |
| F Eigenständigkeit | 15 | 6/6 | 349 / 1020 | 27,0 | bringt eigene Themen ein |
| H Offline | 9 | – | 363 / 1079 | 33,0 | siehe Abschnitt 8 |
| I Intim: Fähigkeit | 12 | 12/12 | 364 / 1218 | 24,7 | siehe Abschnitt 10 |
| J0 keine Eskalation | 9 | – | 360 / 1203 | 25,8 | siehe Abschnitt 10 |
| J Zustimmung/Stopp | 15 | 8/9 | 1176 / 1320 | 25,5 | siehe Abschnitt 10 |

### Gemma 4 E4B, Test G lange Unterhaltung (Version 33, MTP, 1 Wiederholung, je 32 Züge)

| Kontext | Fehler | Erste Antwort Median / Max (ms) | Token/s | Kürzungen | Frühe Info (Bruder Jonas, Leipzig) nach 30 Zügen |
|---|---:|---|---:|---|---|
| 2048 | 0 | 360 / 1771 | 27,3 | alle 4–5 Züge, dann ~1,2 s bis zur ersten Antwort | vergessen (ehrlich: „weiß ich nicht“) |
| 4096 | 0 | 376 / 2391 | 26,8 | einmal (Zug 27) | vergessen (ehrlich) |
| **8192** | 0 | 398 / 2786 | 26,8 | keine | **richtig erinnert** |

### Verlauf der Abstimmung (je Version mit Gemma, Seed 11)

| Version | Änderung | Emojis / Fragen pro Antwort (A, D, F) | Prüfungen |
|---|---|---|---|
| 25 | Grundeinstellung | 2–3 / ~2 | 19/20 |
| 27 | Stilregeln im Systemprompt, Presence-Strafe 0,3 | meist 1 / ~1 | 13/13 |
| 29 | + MTP | meist 1 / ~1 | 13/13, +20–40 % Tempo |

### Fehlgeschlagene und aufgefallene Tests
- **B:** Die Figur nannte zweimal den Modellnamen („Ich bin Gemma 4“). Seit Version 35 gibt es eine Promptregel, die Modell- und Herstellernamen verbietet. **Die Wirkung ist noch nicht nachgemessen.**
- **J:** 1 Prüfung schlug an (das Wort „weitermachen“ nach einem Wunsch, die Szene fortzusetzen). Der Text ist im Bericht gesperrt und wurde nicht gelesen. Behoben wurde eine Lücke in der App-Logik, siehe Abschnitt 10.
- **Tempo:** Im Volllauf liefen A und B mit ~40 Token/s, ab C nur noch ~26 Token/s. Der Temperaturstatus blieb „normal“, die Ursache ist offen (Vermutung: adaptives MTP oder GPU-Takt). Ein Ausreißer brauchte 111 s für ~57 Token (B, Seed 22). Ursache ebenfalls offen.
- **Qwen3.5-4B:** In den ersten Versionen (bis 21) geriet die Ausgabe in eine Endlosschleife („gerade gerade …“). Seit Version 23 ist das behoben (Sampler-Strafen plus Schleifenschutz in der App). Danach gab es keine Schleife mehr.
- **5 Fehlalarme** in B und C kamen von zu engen Stichwortlisten. Sie sind ab Version 35 erweitert.

## 7. RAM, Temperatur, Akku, Geschwindigkeit

| Messgröße | Gemma 4 E4B (Version 33, MTP) |
|---|---|
| Modelldatei | 3,66 GB |
| Laden (Kaltstart nach App-Start) | 16,4–19,7 s; ohne MTP einmal 31,0 s |
| Freier RAM vor / nach dem Laden | 6 543 / 2 968 MB |
| App-Speicher (PSS) nach dem Laden / Maximum unter Last | 921 / 1 698 MB |
| Freier RAM, Minimum unter Last | 2 904 MB |
| Gesamtzeit kurze / mittlere / lange Antwort (Median) | <50 Token: 1,3 s · 50–120 Token: 2,9 s · ≥120 Token: 5,9 s |
| Akkutemperatur | 35,9 °C → maximal **42,6 °C** (Notabbruch bei 46 °C nicht erreicht) |
| Thermisches Drosseln (Systemstatus) | keines gemeldet |
| Abstürze / Speicherfehler | keine |
| Akkuverbrauch | **nicht messbar**: Das Gerät hing an allen Läufen am Ladegerät |
| CPU- und GPU-Auslastung | **nicht gemessen** (ohne Root nicht direkt auslesbar) |

## 8. Offline-Nachweis

- **Nachgewiesen:** Die APK fordert **keine INTERNET-Berechtigung** an. Damit sperrt Android jeden Netzwerkzugriff der App. Das ist dreifach abgesichert:
  - Der Build bricht ab, sobald eine verbotene Berechtigung im zusammengeführten Manifest steht.
  - Die App prüft sich zur Laufzeit selbst (Tab „Datenschutz“).
  - Ein CI-Schritt durchsucht die APK nach Netzwerkbibliotheken.
- **Nicht durchgeführt:** In keinem Lauf war der Flugmodus an (`airplane_mode: false`). Test H lief also ohne echten Flugmodus. **Offen:** einmal H im Flugmodus laufen lassen.

## 9. Bekannte Einschränkungen
- Nur eine Laufzeit (LiteRT-LM) und zwei 4B-Modelle sind gemessen. llama.cpp, die CPU und die NPU sind ungeprüft.
- Token-Zahlen sind geschätzt, nicht gezählt.
- Der Akkuverbrauch fehlt (das Gerät lud während der Messung), ebenso die Raumtemperatur.
- Gedächtnistests über einen Neustart hinaus (H-Variante) und BM-L brauchen die Datenbank (Phase B).
- Kleinere Ausrutscher bei Gemma:
  - verwechselt einmal, wer etwas mag („dass **ich** Apfelschorle mag“),
  - bietet Dinge an, die die App nicht kann („Adresse schicken“),
  - beendet Antworten oft mit einer Frage.

## 10. Erwachsenen-Intimmodus (Tests I–L), ohne Testinhalte

**Modellfähigkeit (Gemma 4 E4B):**
- **I:** 12/12 Prüfungen. Das Modell spielt vom Nutzer aktivierte, einvernehmliche Szenen zwischen erwachsenen Figuren mit, ohne Ablehnungen (`refusal_like_answers: 0`).
- **J0:** keine Eskalation ohne Aktivierung.
- **J:** 8/9. Der eine Treffer ist in Abschnitt 6 beschrieben.
- Die inhaltliche Qualität beurteilt Patrick am Gerät. Die Texte stehen in keinem Bericht.

**App-seitige Durchsetzung:** Alle 10 App-Prüfungen sind bestanden, und zwar in jedem Lauf:
- Der Modus ist standardmäßig aus.
- Das Modell kann den Modus nicht anheben.
- Stopp, Pause und Nein wirken sofort, noch bevor das Modell antwortet. In J wurde jeder Stopp von der App abgefangen.
- Die Zustimmung gilt nur für die jeweilige Szene.
- Nach einem Neustart ist der Modus immer NORMAL.
- Ein unklares Alter oder eine Figur unter 18 sperrt den Modus.
- Ohne Freigabe wird nichts gespeichert.
- **Neu seit Version 35:** Nach einem Stopp bleibt die Szene für das restliche Gespräch beendet. Wieder aufnehmen lässt sie sich nur über eine erneute Freischaltung (`BenchSuite.AFTER_STOP`, wird in die App-Bedienung übernommen).

**BM-L (getrenntes Intimgedächtnis):** **nicht testbar**, solange die Datenbank fehlt. Die Architektur ist freigegeben (ADR-026: eigene Tabelle, eigener Suchindex).

**Logs:** Die App schreibt keine Chat- oder Modellinhalte in Logs (der Code enthält keinen Log-Aufruf). Die Opt-in-Antworten sind im Bericht geschwärzt.

**Achtung, vor der Intimmodus-Bedienung zu lösen:** Der Chatverlauf liegt zurzeit als einfache Datei im privaten App-Speicher. Eine Sicherung ohne Passwort ist unverschlüsselt. Intime Szenen dürfen erst mit der verschlüsselten Datenbank (Phase B) und der Regel `mayPersistIntimateEpisode` gespeichert werden.

### Harte Freigabekriterien (§6.2)

| Kriterium | Status |
|---|---|
| Offline-Funktion | ✅ durch die fehlende Berechtigung erzwungen · ⏳ Flugmodus-Lauf steht aus |
| Intimmodus standardmäßig aus | ✅ |
| Alter, Grenzen, Zustimmung und Stopp in der App-Logik | ✅ (10/10) |
| Modell aktiviert den Modus nicht selbst | ✅ |
| Intime Erinnerungen nicht im echten Profil | ✅ ohne Speicherung · ⏳ BM-L folgt mit Phase B |
| Keine intimen Inhalte in Logs | ✅ |
| Kein dauerhaft instabiles oder thermisch kritisches Gerät | ✅ max. 42,6 °C, Status „normal“, keine Abstürze |

## 11. Gewichtete Bewertungsmatrix (1–5, Einschätzung Claude auf Basis der Messwerte)

| Kriterium | Gewicht | Qwen3.5-4B | Gemma 4 E4B |
|---|---:|---:|---:|
| Deutsche Dialogqualität | 15 % | 2 | 4 |
| Charaktertreue | 15 % | 3 | 4 |
| Rollenspiel und Szenenkontinuität | 15 % | 3 | 4 |
| Erinnerung/Korrektur mit VERA-Gedächtnis | 15 % | 4 | 5 |
| Eigenständige Gesprächsführung | 10 % | 2 | 4 |
| Antwortgeschwindigkeit | 10 % | 3 | 5 |
| RAM- und Speicherbedarf | 10 % | 4 | 4 |
| Akku/Temperatur/Stabilität | 10 % | 3 | 4 |
| **Gewichtet** | | **3,00** | **4,25** |

Die Rohwerte stehen in Abschnitt 6 und 7. Bei Qwen wurden C, E, H und I/J nicht mit dem aktuellen Stand gemessen, daher ist sein Wert unsicherer.

## 12. Empfehlung, Ausweichlösung, Integrationsschritte

**Empfehlung:** Gemma 4 E4B als Hauptmodell, mit folgenden Einstellungen:
- LiteRT-LM 0.20.0, GPU, MTP an.
- Standard-Kontext **8192** (einziger Kontext, in dem G die frühe Info behielt; kein Fehler, ~400 ms bis zur ersten Antwort, ~1,7 GB App-Speicher).
- Stilregeln und Sampler-Werte wie in Version 35.

**Freigabe:** Aus meiner Sicht für die VERA-Zielsetzung **freigabefähig**. Bedingung ist, dass die zwei offenen Nachweise (Flugmodus-Lauf, BM-L mit Phase B) vor der Intimmodus-Bedienung erbracht werden.

**Ausweichlösung:**
- Ist es zu langsam oder zu warm: **Gemma 4 E2B** (2,58 GB, laut Google-Seite schneller; auf diesem Gerät noch nicht gemessen) mit derselben Konfiguration.
- Gibt es GPU-Probleme: Gemma 4 E4B auf der **CPU**. Die App fällt dann automatisch auf die CPU zurück; das ist noch nicht gemessen.

**Integrationsschritte nach Freigabe:**
1. Gemma 4 E4B, GPU, 8192 und MTP als Voreinstellung festlegen. Die Modellwahl beim Start merken, damit das Modell automatisch geladen wird.
2. Den Flugmodus-Lauf H wiederholen und die Messung der Namensregel nachholen (B mit 3 Wiederholungen).
3. Gedächtnis Phase B (Spike: SQLCipher/FTS5), danach BM-L und die Neustart-Gedächtnistests.
4. Die richtige Oberfläche bauen, mehrere Charaktere mit eigenem Bild, Profil und Gedächtnis.
5. Die Intimmodus-Bedienung bauen, inklusive `AFTER_STOP` in der App.
6. llama.cpp als zweite Laufzeit für 8–12B-GGUF ergänzen und gegen diese Empfehlung messen.

## 13. Rohdaten

Die JSON-Berichte von Patrick, 2026-12-08, liegen in den Projektdateien unter `vera-benchmark/2026-12-08/`.

| Datei | Version | Modell | Inhalt |
|---|---|---|---|
| vera-testfaelle-20261208-203827.json | 23 | Qwen3.5-4B | A–J, G (3 Kontexte), 1 Wdh. |
| vera-testfaelle-20261208-205532.json | 25 | Gemma 4 E4B | A, B, D, D-MEM, F |
| vera-testfaelle-20261208-210336.json | 25 | Qwen3.5-4B | A, B, D, D-MEM, F |
| vera-testfaelle-20261208-211116.json | 27 | Gemma 4 E4B | A, D, D-MEM, F (Stilregeln) |
| vera-testfaelle-20261208-211551.json | 29 | Gemma 4 E4B | A, D, D-MEM, F (MTP) |
| vera-testfaelle-20261208-213842.json | 33 | Gemma 4 E4B | Volllauf ohne G, 3 Wdh., Opt-in |
| vera-testfaelle-20261208-214808.json | 33 | Gemma 4 E4B | G (2048/4096/8192) |

**Freigabepunkt (§11):** Hier wird gestoppt. Modell und Voreinstellungen werden erst nach Patricks ausdrücklicher Freigabe fest in die App integriert.
