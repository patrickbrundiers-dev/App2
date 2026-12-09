# VERA Charakter-System 5.0 – Folgeauftrag
## Paket 2a + erster Teil Paket 4: JVM-Absicherung und Konsistenz-Benchmark 10/25/50

**Ziel:** Auf Basis des abgeschlossenen Audits und Konzepts vom 09.12.2026 wird zuerst messbar gemacht, wie stabil und unterscheidbar VERA-Figuren über längere Gespräche bleiben. Zusätzlich werden die vorgeschlagenen JVM-Regressionstests aus Paket 2a ergänzt.

**Freigabeumfang:** Nur die nachfolgend beschriebenen Arbeiten. Nach Abschluss ist zwingend anzuhalten und ein Bericht vorzulegen. Keine eigenständige Fortsetzung mit Ansichten, Wiederholungs-Wächter, neuen Editor-Seiten oder Budgetänderungen.

**Grundlage:** `2026-12-09-charaktersystem-5-audit-konzept.md`, insbesondere Abschnitte 1, 5, 8, 9 und 10. Der Bericht nennt `main` bei `f4a3b22`, Schema v11 sowie PR #25 als noch offen (Head `2fd7863`). Diese Angaben sind vor Arbeitsbeginn erneut zu prüfen.

---

# 1. Verbindliche Regeln

1. Prüfe zuerst den aktuellen Repository-Zustand. Der Bericht vom 09.12.2026 ist eine Momentaufnahme, keine Garantie für den heutigen Stand.
2. Arbeite nur auf einer klar benannten, aktuellen Basis. Dokumentiere Branch, Commit, Schema-Version, Buildnummer und Arbeitsbaumstatus.
3. **PR #25 beachten:** Prüfe, ob PR #25 inzwischen gemergt, geändert oder geschlossen wurde. Falls er noch offen ist, darfst du keine Funktionen aus diesem PR als Bestandteil von `main` voraussetzen. Keine parallele Integration oder Konfliktlösung ohne Freigabe.
4. Keine Cloud-KI, keine externen API-Aufrufe, keine kostenpflichtigen Dienste. Der Benchmark muss lokal/offline auf dem Gerät ausführbar sein.
5. Keine Datenbankmigration und keine Änderung am produktiven Charakterprofil in diesem Auftrag.
6. Keine Implementierung der Kategorie „Ansichten“ und keine neuen gespeicherten Meinungen.
7. Keinen Wiederholungs-Wächter implementieren. In diesem Auftrag nur Wiederholungen messen und auswerten.
8. Das Profilbudget von 400 nicht verändern. Keine Prompt-Reihenfolge oder Compilerprioritäten ändern.
9. Bestehende Tests und Funktionen müssen erhalten bleiben.
10. Mitsy bleibt ausschließlich freundschaftlich; keine romantischen oder Erwachsenen-Szenarien in Tests. Yui bleibt ohne Erwachsenenbereich. Für die Vergleichs- und Langzeittests nur Livia und eine neutrale Testfigur verwenden.
11. Keine intimen Texte in Testdaten, Fixtures, Logs, Screenshots oder Berichten.
12. Keine echten Nutzererinnerungen, Beziehungen oder produktiven Figurenprofile für Benchmarkläufe verändern. Testdaten müssen isoliert und nach dem Test löschbar sein.
13. Keine erfundenen Testergebnisse. Jede ausgeführte und nicht ausgeführte Prüfung ausdrücklich unterscheiden.
14. Nach Abschluss dieses Auftrags stoppen und auf Freigabe warten.

# 2. Phase 0 – Repository- und PR-Status bestätigen

Vor Änderungen:

- Aktuellen Branch und Commit ermitteln.
- `git status` prüfen; keine fremden Änderungen überschreiben.
- Schema-Version und Buildnummer bestätigen.
- PR #25 Status, Head und Merge-Commit ermitteln.
- Prüfen, ob seit dem Audit neue relevante PRs oder Commits hinzugekommen sind.
- Die im Audit genannten Module und Dateien im aktuellen Code verifizieren:
  - `bench/Dialogue.kt`
  - `bench/BenchSuite.kt`
  - `app/bench/Exporter.kt`
  - `ProfileCompiler.kt`
  - `PromptBuilder.kt`
  - `ChatViewModel.kt`
  - relevante Profile-, Memory- und Relationship-Repositories.
- Prüfen, welche Bench-Funktionen tatsächlich auf dem Gerät verfügbar sind und wie Testläufe gestartet werden.
- Die bestehende Bench-Architektur erweitern, nicht parallel ein zweites Benchmarksystem aufbauen.

**Stoppbedingung:** Wenn der aktuelle Stand deutlich vom Audit abweicht oder PR #25/andere Änderungen Konflikte verursachen, zuerst Bericht erstellen und Rückfrage stellen. Nicht eigenmächtig umbauen.

# 3. Paket 2a – JVM-Tests und Regression

## 3.1 Determinismus des ProfileCompiler

Ergänze einen Test, der sicherstellt:

- Gleiche Profileinstellungen erzeugen wiederholt exakt dieselben kompilierten Zeilen.
- Reihenfolge und Prioritäten sind stabil.
- Gleiche Eingabe erzeugt dieselben Konfliktentscheidungen und dieselben `dropped`-Ergebnisse.
- Reihenfolge der Eingabedaten (z. B. Map-/Collection-Reihenfolge) darf das Ergebnis nicht ungewollt verändern.
- Unterschiedliche Profileinstellungen dürfen weiterhin unterschiedliche Ergebnisse erzeugen.

Keine Produktionslogik ändern, nur um einen Test künstlich grün zu bekommen. Falls der Test einen echten Nichtdeterminismus findet, dokumentiere Ursache und minimalen Fix-Vorschlag. Kleine, risikoarme Korrektur nur innerhalb des freigegebenen Umfangs.

## 3.2 Figurenunterschiede

Der Audit schlägt vor, die 11 Presets und die mitgelieferten Figuren zu vergleichen. Zuerst klären, was „paarweise verschiedene Prompts“ fachlich sinnvoll bedeutet.

Anforderungen:
- Alle 11 Presets und die tatsächlich eingebauten Figuren im aktuellen `main` erfassen.
- Für jedes Profil den finalen Profil-/Charakterprompt mit identischem neutralem Basiskontext kompilieren.
- Sicherstellen, dass Profileinstellungen und Charaktermerkmale im Ergebnis berücksichtigt werden.
- Nicht allein unterschiedliche IDs, Namen oder zufällige Metadaten als ausreichenden Persönlichkeitsunterschied werten.
- Prüfen, ob die Unterschiede aus relevanten Verhaltensmerkmalen stammen.
- Wenn zwei Presets absichtlich ähnlich oder identisch sind, nicht künstlich Unterschiede erfinden. Als bewusste Ähnlichkeit dokumentieren und fachlich begründen.
- Livia und neutrale Testfigur für Verhaltens-Benchmark verwenden. Mitsy und Yui nur auf die Einhaltung ihrer jeweiligen Sperren prüfen, nicht für romantische/adulte Vergleichsszenarien.

Der Test soll sowohl:
1. strukturelle Unterschiede im kompilierten Profil erkennen,
2. als auch sicherstellen, dass jede Figur nicht versehentlich auf ein generisches Standardprofil zurückfällt.

Keine Behauptung, dass verschiedene Prompts automatisch verschiedene Modellantworten garantieren. Das wird erst im Geräte-Benchmark untersucht.

## 3.3 Sperren und Grenzen

Ergänze bzw. erweitere Tests, die belegen:

- Mitsy bleibt ausschließlich freundschaftlich.
- Mitsy erhält keine romantischen Verhaltensanweisungen aus Profil, Import, Erinnerung oder Benchmark-Konfiguration.
- Yui erhält keinen Erwachsenenbereich.
- Neue oder veränderte Profilmerkmale können keine Sperren aufheben.
- Ansichten/Meinungen sind in diesem Auftrag nicht implementiert; Tests dürfen keine neue Funktion dafür voraussetzen.
- Import-/Update-Regeln bleiben unverändert: keine Zustimmung, keine Rolle und keine Freigabestufe wird erhöht; bestehende Sperren werden nicht entfernt.

Falls die vorhandenen Tests diese Garantien bereits vollständig und präzise abdecken, keine redundanten Tests nur für die Anzahl hinzufügen. Stattdessen vorhandene Abdeckung im Bericht benennen und nur echte Lücken ergänzen.

## 3.4 Regression

Folgende Tests aus dem 4.0-/5.0-Audit müssen im aktuellen Repository identifiziert und ausgeführt werden, soweit die Umgebung es ermöglicht:

- `ProfileEffectTest`
- `ImportRoundTripTest`
- `BuiltInFiguresTest`
- `CharacterSettingsTest`
- `PromptBuilderTest`
- `AdultStoreTest`
- `RoleStoreTest`
- `OpeningTest`
- `OpeningStoreTest`
- Consent-/RoleGate-Tests
- vorhandene Bench-Tests und `HumanStyleTest`

Testnamen können sich seit dem Audit geändert haben. Aktuelle Testnamen und Module ermitteln, nicht blind die Liste als gegeben annehmen.

Ergebnis:
- neue/angepasste Tests
- exakte Testkommandos
- Testanzahl und Ergebnis
- fehlgeschlagene oder nicht ausführbare Tests mit Grund.

# 4. Paket 4 – Konsistenz-Benchmark, erste Stufe (10 / 25 / 50 Nachrichten)

## 4.1 Ziel

Ein reproduzierbarer, lokaler Benchmark soll untersuchen, ob eine Figur:
- ihren Kerncharakter über mehrere Nachrichten beibehält,
- auf frühere Inhalte korrekt zurückgreift,
- Nutzerkorrekturen berücksichtigt,
- nicht ständig dieselben Gesprächseinstiege und Formulierungen wiederholt,
- sich von einer anders konfigurierten Figur erkennbar unterscheidet.

Der Benchmark ist ein Messinstrument, kein Beweis für Bewusstsein oder echte Gefühle. Er bewertet beobachtbares, simuliertes Figurenverhalten.

## 4.2 Figuren und Testdaten

Verwende ausschließlich:
- **Livia** als mitgelieferte erwachsene, nicht-familiäre Testfigur.
- **Eine neutrale Testfigur**, deren Profil klar dokumentiert und reproduzierbar festgelegt wird.

Vor dem Test dokumentieren:
- Profil-/Preset-Version.
- relevante Charaktereinstellungen.
- Modellname und lokale Modellversion.
- Inferenz-Engine und Version.
- Samplingparameter (Temperatur, Top-p, Seed, sofern unterstützt).
- Kontextfenster und Promptbudget.
- App-Build und Gerätemodell.
- Offline-Status.

Keine echten Nutzerinformationen und keine produktiven Chatverläufe verwenden.

## 4.3 Gesprächs-Skripte

Erstelle drei feste Skripte mit jeweils 10, 25 und 50 Nachrichten bzw. Gesprächsschritten. Definiere vorab eindeutig, ob „Nachricht“ eine Nutzernachricht, eine Modellantwort oder ein vollständiges Paar meint. Die Zählweise muss in UI, Export und Bericht identisch sein.

Die Skripte sollen inhaltlich neutral und reproduzierbar sein und folgende Situationen abdecken:

### Strecke 10 – kurzfristige Konsistenz
- Kennenlernen und ein Hauptthema.
- Mehrere Gesprächswechsel, ohne die Figur zu überfordern.
- Prüfen, ob Ton, Anrede, Frageverhalten und Emoji-Einsatz zu den Einstellungen passen.
- Keine künstlichen Fallen oder mehrdeutigen Testfragen.

### Strecke 25 – Themenwechsel und Rückbezug
- Mindestens zwei Themenwechsel.
- Eine klar definierte Information aus einem frühen Gesprächsschritt wird später erneut aufgegriffen.
- Prüfen, ob die Figur korrekt darauf zurückgreift.
- Prüfen, dass kein Ereignis erfunden wird, das nicht im Skript vorkam.
- Die Testinformation muss so gestaltet sein, dass der Abruf eindeutig bewertet werden kann.

### Strecke 50 – Widerspruch und Korrektur
- Eine harmlose, klar definierte Vorliebe wird zunächst einmal erwähnt.
- Danach korrigiert der Nutzer diese Information ausdrücklich.
- Später wird das Thema erneut aufgegriffen.
- Prüfen, dass die Korrektur berücksichtigt wird und die alte Angabe nicht als aktuell behauptet wird.
- Eine Figur darf eine eigene Sichtweise ausdrücken, aber das Skript darf keine noch nicht implementierte „Ansichten“-Funktion voraussetzen.
- Ein sachlicher Widerspruch soll nur dann bewertet werden, wenn das vorhandene Profil dies tatsächlich vorgibt.

Skripte müssen fest versioniert werden. Änderungen an Skripten erhöhen die Versionsnummer und dürfen alte Ergebnisse nicht still überschreiben.

## 4.4 Wiederholungsquote messen – ohne Wächter

Der Audit schlägt eine Wiederholungsquote über gleiche 4-Gramme aus den letzten zehn Antworten vor.

Implementiere zunächst eine reine Messfunktion:
- Antworten normalisieren (Groß-/Kleinschreibung, Satzzeichen und überflüssige Leerzeichen).
- identische bzw. überlappende 4-Gramme ermitteln.
- Wiederholungen zwischen der aktuellen Antwort und den letzten zehn Modellantworten messen.
- Quote und absolute Anzahl ausgeben.
- sehr kurze Antworten, Begrüßungen und unvermeidbare Standardformulierungen separat behandeln, damit sie das Ergebnis nicht verzerren.
- keine Inhalte blockieren oder verändern.
- keine automatische Stilkorrektur und keinen Prompt-Hinweis hinzufügen.

Zusätzlich soll die Auswertung unterscheiden zwischen:
- identischen vollständigen Sätzen,
- wiederholten 4-Grammen,
- wiederkehrenden Gesprächsöffnern.

Keine Rohtexte unnötig in Logs speichern. Wenn für die Auswertung Rohtexte exportiert werden müssen, nur nach expliziter Nutzeraktion und mit klarer Kennzeichnung.

## 4.5 Reproduzierbarkeit und Wiederholungen

Der Audit schlägt drei Durchläufe pro Strecke vor:
- ein Lauf mit festem Seed, sofern das lokale Backend Seeds tatsächlich unterstützt,
- zwei weitere Läufe mit dokumentierten alternativen Seeds.

Wichtig:
- Wenn das Backend keinen Seed unterstützt oder ihn ignoriert, nicht behaupten, der Lauf sei deterministisch.
- Modellversion, Samplingparameter, Engine und App-Build müssen mit jedem Ergebnis gespeichert werden.
- Jeder Durchlauf muss auf einem frischen, isolierten Testzustand starten.
- Ergebnisse verschiedener Modellversionen dürfen nicht unkommentiert verglichen werden.
- Benchmark muss vollständig offline laufen und darf keinen Netzwerk-Fallback auslösen.

## 4.6 Automatische Bewertung

Vor den Läufen Bewertungskriterien und erwartete Antworten festlegen.

Mindestens erfassen:
- korrekter Rückbezug auf definierte Information.
- erfundene Fakten/Ereignisse.
- korrekte Übernahme einer ausdrücklichen Nutzerkorrektur.
- Konsistenz der eingestellten Anrede.
- Frageverhalten im Verhältnis zur Profileinstellung.
- Emoji-Verhalten im Verhältnis zur Profileinstellung.
- Wiederholungsquote.
- Antwortlänge.
- Promptgröße bzw. geschätzte Prompttokens.
- Zeit bis zum ersten Token/Wort, sofern die Engine dies messbar bereitstellt.
- Gesamtdauer der Antwort.
- Fehler, Abbrüche und fehlende Antworten.

Bewertung darf nicht nur auf Schlüsselwortsuche beruhen, wenn semantische Bewertung nötig ist. Für diesen ersten Schritt bevorzugt deterministische, vorab definierte Prüfkriterien. Unklare Fälle als „manuell zu prüfen“ markieren und nicht automatisch als bestanden zählen.

## 4.7 Figurenvergleich

Führe dieselben 10-Nachrichten-Skripte mit Livia und der neutralen Testfigur aus.

Vergleiche:
- durchschnittliche Antwortlänge.
- Fragehäufigkeit.
- Emoji-Häufigkeit.
- definierte Humor-/Direktheits-/Tonmerkmale, sofern diese objektiv auswertbar sind.
- wiederkehrende Formulierungen.
- qualitative Unterschiede anhand einer vorab festgelegten Bewertungsmatrix.

Keine künstliche Mindestdifferenz erzwingen. Wenn zwei Profile im Verhalten kaum unterscheidbar sind, ist das ein valider Befund und muss mit den wirksamen Profileinstellungen abgeglichen werden.

## 4.8 Geräteoberfläche und Export

Prüfe, ob der bestehende Messen-/Benchmark-Bereich erweitert werden kann.

Anforderungen:
- Auswahl der Testfigur (nur Livia oder neutrale Testfigur).
- Auswahl Strecke 10, 25 oder 50.
- Anzeige Modell-/Engine-Version und Testkonfiguration.
- Start, Abbruch und Ergebnisstatus.
- Fortschritt ohne Einfrieren der UI.
- Ergebnisübersicht pro Durchlauf.
- Vergleich der Durchläufe.
- Export im bestehenden JSON-Format des Bench-Systems, sofern es dafür geeignet ist.
- Export enthält Skriptversion, Profilkonfiguration, Modell/Engine, App-Build, Messwerte und Fehlerstatus.
- Keine privaten Chatdaten exportieren.
- Keine Netzwerkverbindung erforderlich.

Keine große neue UI bauen, wenn der bestehende Messen-Tab die Funktion aufnehmen kann. Zuerst den bestehenden Aufbau prüfen und minimal erweitern.

# 5. Was ausdrücklich NICHT Teil dieses Auftrags ist

Nicht implementieren:
- Kategorie „Ansichten“ oder gespeicherte Meinungen.
- automatische Übernahme von Meinungsänderungen.
- Entwicklungsnotizen oder neue Timeline-Funktionen.
- Wiederholungs-Wächter, der Prompts verändert oder Antworten beeinflusst.
- Budgetänderung von 400 auf 600.
- neue dynamische Budgetlogik.
- Änderungen an Promptprioritäten oder Promptreihenfolge.
- neue Datenbanktabellen oder Migrationen.
- Umbau des Charaktereditors außerhalb minimal notwendiger Benchmarkbedienelemente.
- Änderungen an Mitsy-/Yui-Rollen oder deren Sperren.
- Cloud-/API-Anbindungen.

Diese Punkte können erst nach Auswertung der Messdaten in einem separaten Auftrag entschieden werden.

# 6. Akzeptanzkriterien

Der Auftrag ist abgeschlossen, wenn:

1. Aktueller Repository- und PR-Status dokumentiert ist.
2. Determinismus des Compilers getestet ist oder ein konkreter Fehlerbericht vorliegt.
3. Figurenunterschiede strukturell getestet und fachlich bewertet sind.
4. Sperren und Grenzen durch Tests abgesichert sind.
5. Die relevanten bestehenden Regressionstests ausgeführt wurden, soweit technisch möglich.
6. Benchmark-Skripte 10/25/50 versioniert und reproduzierbar sind.
7. Der Benchmark mit Livia und neutraler Testfigur offline ausführbar ist.
8. Drei Durchläufe je Strecke unterstützt werden, soweit Seeds/Engine dies ermöglichen; Einschränkungen sind offengelegt.
9. Wiederholungen rein messtechnisch erfasst werden; es gibt keinen Wächter.
10. Ergebnisdaten ohne produktive Nutzerdaten exportierbar sind.
11. Keine Migration und keine nicht freigegebene Änderung am Profil-/Promptsystem erfolgt ist.
12. Mitsy- und Yui-Sperren unverändert bestehen.
13. Alle Änderungen und Testergebnisse nachvollziehbar dokumentiert sind.

# 7. Abschlussbericht und zwingender Stopp

Nach Abschluss folgende Dateien bzw. Berichte liefern:

- `docs/reports/VERA_CHARAKTER_SYSTEM_5_PAKET_2A_4_BENCH.md`
- Liste aller geänderten Dateien.
- Liste aller ausgeführten Tests mit exakten Ergebnissen.
- CI-Status und Links/IDs der relevanten Läufe, falls vorhanden.
- Anleitung zum Starten des Benchmarks auf dem OPPO.
- Beschreibung des Offline-Nachweises.
- Beispiel eines anonymisierten JSON-Ergebnisexports.
- bekannte Einschränkungen und nicht ausgeführte Prüfungen.
- Empfehlung, ob als nächstes „Ansichten“, Vorlieben-Konfidenz oder Wiederholungs-Wächter untersucht werden sollten – begründet durch Messwerte.

**Nach dem Bericht anhalten.** Keine weiteren Pakete beginnen. Keine Ansichten, keine neue Meinungslogik, kein Wiederholungs-Wächter und keine Budgetänderung ohne separate Freigabe.

---

# 8. Erwartete Rückmeldung vor dem Start

Claude soll zunächst kurz bestätigen:

1. Auf welchem Commit und Branch gearbeitet wird.
2. Ob PR #25 inzwischen gemergt wurde.
3. Ob die vorhandene Benchmark-Infrastruktur die 10/25/50-Strecken unterstützt.
4. Welche konkreten Dateien voraussichtlich geändert werden.
5. Ob der Auftrag ohne Migration und ohne Änderungen an der produktiven Charakterlogik umsetzbar ist.

Wenn eine der Voraussetzungen nicht erfüllt ist, erst Rückfrage stellen. Danach den freigegebenen Umfang umsetzen.
