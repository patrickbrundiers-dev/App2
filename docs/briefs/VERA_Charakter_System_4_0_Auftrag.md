# VERA – Nächster Entwicklungsauftrag für Claude
## Charakter-System 4.0: Import, Validierung, Profil-Compiler und Ende-zu-Ende-Integration

**Repository:** `patrickbrundiers-dev/App2`  
**Arbeitsstand:** Branch `claude/project-thread-rjbyqo`, zuletzt geprüft am 09.12.2026  
**Ziel:** Das bereits weit entwickelte Charakter-System zuverlässig vervollständigen und anhand realer Charakterdateien wie `Mitsy_18plus_VERA.json` und `Yui` prüfen. Keine parallele Neuentwicklung eines bereits vorhandenen Systems.

---

# 1. Ausgangslage – tatsächlich dokumentierter Repository-Stand

Die Prüfung des aktuellen Repositorys zeigt:

- Android-Projekt in Kotlin.
- Charaktereditor 2.0 laut CHANGELOG bereits umgesetzt.
- Modul `:character:profile` mit 15 Kategorien auf 7 Seiten.
- 11 Vorlagen.
- Export/Import einzelner Figuren im Format `vera-figur`.
- Profil-Compiler mit Widerspruchsprüfung und Kontextbudget.
- Datenbank v7 mit Eigenschaften, eigenen Wenn-Dann-Regeln und den letzten 10 Profilversionen je Figur.
- Duplizieren einer Figur ohne Gedächtnis und ohne Beziehung.
- PromptBuilder übernimmt Charaktereinstellungen in den Systemprompt.
- Profiloberfläche mit Übersicht, Wer sie ist, Wie sie spricht, Ihr Leben, Ihr und sie, Regeln und Grenzen.
- Erwachsenenbereich 2.0 pro Figur, Schema v9, mit eigener geschützter Konfiguration.
- Beziehungssystem 2.0 mit zehn Dimensionen, sechs Phasen, Ereignissen, Konflikten, offenen Versprechen und Tests.
- Gedächtnis liegt in einer SQLCipher-verschlüsselten Datenbank; Charaktere und Verläufe sind getrennt.
- Der CHANGELOG nennt mehrere Tests und Implementierungsphasen.

**Wichtig:** Diese Punkte sind zunächst Dokumentations- und CHANGELOG-Aussagen. Claude muss sie im aktuellen Code, in Tests und in der tatsächlichen App verifizieren. Nichts allein aufgrund des CHANGELOG als vollständig abgenommen betrachten.

## 1.1 Technische Leitplanken aus dem Repository

- Android / Kotlin / Jetpack Compose.
- Lokale KI-Inferenz, keine Cloud-LLM-APIs.
- Offline-Betrieb als verbindliches Ziel.
- Charaktere sind eindeutig erwachsene fiktive Figuren, wenn Romantik- oder Erwachsenenfunktionen freigeschaltet werden.
- Consent-, Grenz- und Modusentscheidungen bleiben deterministisch in App-Code.
- Modellausgaben werden validiert und dürfen keine App-Aktionen direkt ausführen.
- Avatar bleibt vorerst ein Bild; Unity/3D wurde verworfen.
- Keine unbelegten Geräte- oder Performanceaussagen.

---

# 2. Ziel des nächsten Entwicklungsschritts

Das Charakter-System soll von einer technisch vorhandenen Editor-/Importfunktion zu einem robusten, durchgängigen Charakter-Lebenszyklus werden:

1. Charakterdatei auswählen und sicher importieren.
2. Format und Version erkennen.
3. Daten vollständig und nachvollziehbar validieren.
4. Alte oder unbekannte Schema-Versionen kontrolliert behandeln.
5. Profilinformationen in die vorhandenen Charakterfelder überführen.
6. Einstellungen korrekt mit dem Character Profile Compiler verarbeiten.
7. Persönlichkeit, Steckbrief, Gesprächsstil und Einstiegssituation tatsächlich im Chat wirksam machen.
8. Pro Charakter getrennte Beziehung, Gedächtnis- und Erwachsenen-Einstellungen sicherstellen.
9. Charakter exportieren, erneut importieren und verlustfrei wiederherstellen.
10. Fehler verständlich anzeigen, ohne Daten zu verlieren.

**Keine neue Charakterverwaltung bauen, falls die vorhandene Architektur diese Funktionen bereits bietet. Bestehende Komponenten erweitern und Lücken gezielt schließen.**

---

# 3. Phase A – vollständiges Audit vor Änderungen

Claude muss zuerst den aktuellen Stand auf dem genannten Branch erfassen.

## 3.1 Repository und Build

- Aktuellen Branch und Commit-SHA dokumentieren.
- `git status` und offene Änderungen prüfen.
- Gradle-Projektstruktur und Module erfassen.
- Aktuelle Build- und Testbefehle ermitteln.
- CI-Workflow und letzten verfügbaren Build-Status prüfen.
- Vorhandene Fehler und Warnungen dokumentieren.
- Keine fremden oder uncommitteten Änderungen überschreiben.

## 3.2 Charakter-System untersuchen

Mindestens diese Bereiche prüfen:

- `:character:profile`
- CharacterRepository und Persistenz
- CharacterProfile / Datenklassen
- Profil-Compiler
- PromptBuilder
- Charaktereditor-Oberfläche
- Import-/Exportpfad
- JSON-Schemata unter `schemas/`
- Datenbank-Schema und Migrationen
- Versionshistorie und Wiederherstellung
- Charakterduplizierung
- Relationship-Module
- Consent-/Adult-Settings pro Figur
- Gedächtnisfilter nach `character_id`
- Chat-Auswahl und aktiver Charakter
- Opening Message / Gesprächseinstieg, soweit im aktuellen Code vorhanden

Für jeden Bereich eine Tabelle liefern:

| Bereich | Datei/Modul | Dokumentierter Stand | Tatsächlicher Code-Stand | Tests | Befund |
|---|---|---|---|---|---|

## 3.3 Keine unbelegten Behauptungen

- „Implementiert“ nur dann schreiben, wenn Code vorhanden und aufrufbar ist.
- „Getestet“ nur dann schreiben, wenn ein konkreter Test ausgeführt wurde.
- Fehlende Geräteprüfung ausdrücklich als offen markieren.
- Dokumentation, Code und tatsächliches UI miteinander vergleichen.
- Widersprüche zwischen README, CHANGELOG, ADRs und Code auflisten.

**Ergebnis Phase A:** Auditbericht mit Befunden, Priorität, betroffenen Dateien und konkreter Empfehlung. Noch keine großen Änderungen.

---

# 4. Phase B – Importformat `vera-figur` robust machen

Die aktuelle VERA-Exportdatei verwendet:

```json
{
  "format": "vera-figur",
  "version": 1,
  "name": "Mitsy",
  "age": 24,
  "description": "...",
  "appearance": "...",
  "origin": "...",
  "job": "...",
  "hobbies": "...",
  "backstory": "...",
  "settings": {
    "schema": 1,
    "values": [],
    "rules": []
  }
}
```

Das ist ein Beispiel für die vorhandene Datei-Form, kein Auftrag, alle Felder ungeprüft als Pflichtfelder festzuschreiben. Maßgeblich sind das bestehende JSON-Schema und der Importcode.

## 4.1 Importvalidierung

Prüfen und sicherstellen:

- `format` muss exakt erkannt werden.
- `version` muss unterstützt oder kontrolliert migriert werden.
- `name` darf nicht leer sein.
- Alter muss als Zahl vorliegen.
- Alters- und Volljährigkeitsregeln müssen konsistent mit den bestehenden Produktanforderungen sein.
- `settings.schema` muss separat geprüft werden.
- `values` und `rules` müssen typkorrekt sein.
- Unbekannte Keys dürfen nicht unkontrolliert App-Code beeinflussen.
- Ungültige Enum-Werte müssen kontrolliert behandelt werden.
- String-Längen und Listenlängen begrenzen.
- JSON-Größe begrenzen, um übergroße Importdateien abzuweisen.
- Unicode, Umlaute und Sonderzeichen korrekt erhalten.
- Doppelte Keys und widersprüchliche Einstellungen erkennen.
- Keine ausführbaren Inhalte oder Script-Auswertung aus Importdaten zulassen.

## 4.2 Importvorschau

Vor dem Speichern soll die App eine Vorschau anbieten:

- Name und Alter
- Kurzbeschreibung
- Aussehen, Herkunft und Beruf
- Persönlichkeit und Interessen
- Gesprächsstil
- Rollen-/Beziehungs-Ausgangspunkt
- Einstellungen und Regeln
- Erwachsenenbereich: nur Status anzeigen, geschützte Inhalte nicht ungeschützt offenlegen
- erkannte Warnungen und Konflikte

Der Nutzer muss den Import bestätigen können. Bei Fehlern darf die bestehende Figur nicht teilweise überschrieben werden.

## 4.3 Konfliktfälle

Folgende Fälle abdecken:

- Figur mit gleichem Namen existiert bereits.
- Gleiche Charakter-ID existiert bereits, falls IDs exportiert werden.
- Import als neue Figur.
- Import als Aktualisierung einer bestehenden Figur.
- Abbruch während Import.
- Datei mit unbekannter Version.
- Datei mit fehlenden optionalen Feldern.
- Datei mit unbekannten Einstellungs-Keys.
- Beschädigte oder abgeschnittene Datei.

Standardmäßig keine bestehende Figur still überschreiben. Eindeutige Auswahl und Bestätigung verlangen.

---

# 5. Phase C – Profil-Compiler und Prompt-Integration

Der Charaktereditor ist nur dann vollständig, wenn seine Einstellungen zuverlässig das tatsächliche Gespräch beeinflussen.

## 5.1 Compiler-Audit

- Welche Felder fließen in den finalen Charakterkontext?
- Werden alle 15 Kategorien korrekt berücksichtigt?
- Werden deaktivierte Einstellungen ausgeschlossen?
- Werden eigene Wenn-Dann-Regeln korrekt priorisiert?
- Wie werden widersprüchliche Einstellungen erkannt?
- Wie werden Standardwerte behandelt?
- Wie wird das Kontextbudget berechnet?
- Werden sensible Erwachsenen-Einstellungen getrennt geladen?
- Sind Charakterprofil, UserPersona, MoodState und RelationshipState sauber getrennt?

## 5.2 Verbindliche Prioritätsreihenfolge

Eine klare, dokumentierte Konfliktauflösung implementieren bzw. verifizieren:

1. App-Sicherheitsregeln und Consent-/Boundary-Entscheidungen.
2. Explizite Nutzergrenzen und aktive Gesprächssteuerung.
3. Aktuelle Szenen- und Gesprächsart.
4. Feste Charakteridentität und Kernpersönlichkeit.
5. Nutzerbestätigte Charaktereinstellungen.
6. Dynamische Stimmung und begrenzte Persönlichkeitsentwicklung.
7. Gesprächsverlauf und relevante Erinnerungen.
8. Stilistische Standardwerte.

Die genaue Reihenfolge muss mit bestehenden ADRs abgeglichen werden. Bei Widerspruch zuerst ADR dokumentieren und keine Sicherheitsregeln abschwächen.

## 5.3 Wirksamkeit im Chat testen

Für jede relevante Einstellung einen Test erstellen:

- humorvoll vs. sachlich
- extrovertiert vs. zurückhaltend
- gesprächig vs. knapp
- eigene Vorschläge häufig vs. gelegentlich
- Ich-Perspektive vs. andere unterstützte Perspektiven
- Rollenspiel kurz vs. lang
- realistisch vs. stärker erzählerisch
- Flirt zurückhaltend vs. deutlich
- eigenes Gesprächsthema beginnen
- eigene Meinung äußern und begründet widersprechen

Die Tests müssen prüfen, ob der Unterschied tatsächlich im generierten Kontext ankommt. Nicht nur prüfen, ob die UI den gespeicherten Wert anzeigt.

---

# 6. Phase D – Charakteridentität und Kontinuität

## 6.1 Charakterdaten sauber trennen

Für jede Figur getrennt halten:

- Stammdaten
- Persönlichkeit
- Gesprächsstil
- Vorlieben und Abneigungen
- Beruf und Hintergrund
- Opening Message / Einstiegsszene
- Galerie- und Avatar-Referenzen
- Beziehung
- Gedächtnis
- Story-/Branch-Kontext
- geschützte Erwachsenen-Einstellungen
- Versionshistorie

Keine globale VERA-Einstellung darf unbeabsichtigt das Profil einer anderen Figur überschreiben.

## 6.2 Erinnerungstrennung

Tests für mindestens zwei Charaktere:

- Figur A kennt nur ihre eigenen Erinnerungen.
- Figur B kennt nur ihre eigenen Erinnerungen.
- Ein gemeinsamer Nutzerfakt darf nur in dem dafür vorgesehenen Scope erscheinen.
- Fiktive Story-Ereignisse bleiben Branch-/Szenen-gebunden.
- Intime Erinnerungen dürfen niemals im normalen Prompt erscheinen.
- Gelöschte oder korrigierte Erinnerungen dürfen nicht über Zusammenfassungen oder andere Retrieval-Wege wieder auftauchen.

## 6.3 Duplizieren und Versionen

- Duplizieren übernimmt Profil und Einstellungen, aber keine Chats, Erinnerungen, Beziehungen oder geschützten Szenen.
- Export/Import muss die Profilversion erhalten oder nachvollziehbar migrieren.
- Versionen müssen wiederherstellbar sein.
- Änderungen an einer Figur dürfen andere Figuren nicht beeinflussen.

---

# 7. Phase E – Opening Message und Startszene

Prüfen, ob das vorhandene Opening-Message-System bereits vollständig umgesetzt ist.

Falls vorhanden: vervollständigen und testen, nicht parallel neu bauen.

Anforderungen:

- Jede Figur kann eine eigene Profilbeschreibung besitzen.
- Jede Figur kann eine eigene Einstiegsszene besitzen.
- Jede Figur kann eine eigene erste Nachricht besitzen.
- Neue Chats starten gemäß der konfigurierten Wiederholungslogik.
- Bereits laufende Chats zeigen die erste Nachricht nicht erneut.
- Zurück zum Profil und zurück in den Chat darf den Zustand nicht zurücksetzen.
- Platzhalter müssen sicher aufgelöst werden.
- Feste Texte und lokal generierte Varianten müssen unterscheidbar sein.
- Die Figur darf in der ersten Nachricht keine unbekannten Nutzerfakten behaupten.

Testfälle mit Mitsy und Yui als Testprofile verwenden, ohne diese Profile fest in die App einzubauen.

---

# 8. Phase F – UI/UX und Fehlerbehandlung

## 8.1 Charakterverwaltung

Prüfen und verbessern:

- Charakterübersicht
- Charakter erstellen
- Charakter bearbeiten
- Importieren
- Exportieren
- Duplizieren
- Löschen
- Version wiederherstellen
- Profilvorschau
- Suche und Filter, sofern vorhanden

## 8.2 Import- und Validierungsfeedback

Fehler verständlich und konkret darstellen:

- „Dateiformat nicht unterstützt“
- „Dateiversion neuer als diese App-Version“
- „Alter fehlt oder ist ungültig“
- „Einstellung unbekannt – wird ignoriert“
- „Widersprüchliche Einstellungen gefunden“
- „Import konnte nicht abgeschlossen werden“

Keine technischen Stacktraces in normalen Nutzeroberflächen anzeigen. Details gehören in redigierte Diagnoseberichte.

## 8.3 Datenschutz

- Keine Charakterprofile in Klartext-Logs schreiben.
- Keine geschützten Erwachsenen-Einstellungen in ungeschützten Diagnoseexport aufnehmen.
- Exportdateien mit sensiblen Daten müssen den vorhandenen Backup-/Schutzregeln folgen.
- Nutzer muss vor dem Export sehen, welche Daten enthalten sind.
- Keine Netzwerkverbindung für Import/Export benötigen.

---

# 9. Phase G – Testmatrix

Claude soll automatisierte Tests erstellen und ausführen.

## 9.1 JSON- und Schema-Tests

- gültige `vera-figur` Version 1
- fehlende optionale Felder
- fehlende Pflichtfelder
- ungültiger Datentyp
- unbekannte Schema-Version
- ungültige Settings
- unbekannte Keys
- doppelte/konfligierende Werte
- sehr lange Strings
- Unicode und Umlaute
- leere und übergroße Datei
- beschädigtes JSON

## 9.2 Roundtrip-Tests

1. Figur anlegen.
2. Figur exportieren.
3. Exportdatei importieren.
4. Profilfelder vergleichen.
5. Einstellungen vergleichen.
6. Regeln vergleichen.
7. Profil-Compiler-Ausgabe vergleichen.
8. Prüfen, dass keine Chats, Beziehungen oder Erinnerungen ungewollt kopiert wurden.

## 9.3 Integrationstests

- Charakter erstellen → bearbeiten → speichern → App neu starten.
- Charakter importieren → Chat starten.
- Profil ändern → neuer Chat verwendet neue Einstellungen.
- Laufender Chat bleibt stabil und wird nicht mitten im Zug unkontrolliert umgeschrieben.
- Figur A und B bleiben getrennt.
- Erwachsenenbereich bleibt pro Figur getrennt.
- Consent-Status wird nicht durch Import erhöht.
- Fehlerhafter Import verändert keine vorhandenen Daten.

## 9.4 Build und Qualität

- Unit-Tests aller betroffenen Module.
- Integrationstests.
- Android-Instrumentationstests, soweit verfügbar.
- Lint/Static Analysis.
- GitHub Actions Build.
- Keine Tests deaktivieren oder überspringen, um grüne CI zu erhalten.

---

# 10. Phase H – reale Beispielprofile als Testfixtures

Die folgenden Profile dienen nur als Testdaten. Sie müssen nicht als vorinstallierte Charaktere in VERA erscheinen.

### Mitsy
- Erwachsene fiktive Figur, 24 Jahre.
- Kein Schul- oder Minderjährigenkontext.
- Einstieg über versehentlich falsche Telefonnummer.
- Fragt nach ehrlicher Meinung zu ihrem Outfit.
- Verspielt, neugierig, zunächst etwas unsicher, später schlagfertig.
- Flirt entwickelt sich schrittweise.

### Yui
- Erwachsene fiktive Figur, 23 Jahre.
- Studentin an einer Hochschule.
- WG mit dem Nutzer seit einem Monat.
- Extrovertiert, humorvoll, energiegeladen, herzlich.
- Liebt Filme, Süßigkeiten, Schlüsselanhänger, Plüschtiere und Umarmungen.
- Einstieg: Nutzer kommt nach Hause, Yui schaut auf dem Sofa einen Film.

**Wichtig:** Diese Testprofile sind nicht als harte Sonderfälle im Produktionscode zu implementieren. Sie dienen zum Prüfen des generischen Charakterformats.

---

# 11. Phase I – Performance und Stabilität

- Import großer Charakterprofile messen.
- Profil-Compiler-Laufzeit messen.
- Prompt-Größe vor und nach Profiländerungen messen.
- Prüfen, dass der Compiler keine unnötigen Wiederholungen erzeugt.
- Speicherverbrauch bei vielen Charakteren prüfen.
- Wechsel zwischen Charakteren testen.
- Profiländerungen dürfen keine langen UI-Blockaden verursachen.
- Bei Fehlern muss der letzte gültige Profilstand erhalten bleiben.

Keine Zielwerte erfinden. Messwerte und Testgerät dokumentieren.

---

# 12. Phase J – Dokumentation

Nach Umsetzung aktualisieren:

- README
- CHANGELOG
- JSON-Schema und Beispielprofile
- ADRs bei neuen Architekturentscheidungen
- Import-/Export-Dokumentation
- Testbericht
- bekannte Einschränkungen

Dokumentation muss tatsächlichen Code-Stand widerspiegeln.

---

# 13. Verbindliche Arbeitsreihenfolge

## Phase 1 – Auditbericht
Nur untersuchen, testen und berichten. Keine umfangreichen Änderungen.

Erwartete Ergebnisse:
- Ist-Zustand
- Datei-/Modulübersicht
- Teststatus
- konkrete Lücken
- Risiken
- priorisierte Empfehlungen
- Umsetzungsvorschlag mit Aufwand

## Phase 2 – Freigabe
Auf Rückmeldung warten. Keine großen Codeänderungen vor Freigabe.

## Phase 3 – Umsetzung in kleinen Paketen
Reihenfolge nach Audit:
1. kritische Datenintegrität und Importvalidierung
2. Profil-Compiler und Prompt-Wirksamkeit
3. Charaktertrennung und Kontinuität
4. Opening Message / Startszene
5. UI/UX und Fehlerfeedback
6. Performance und Dokumentation

## Phase 4 – Abschluss
Vollständiger Bericht mit:
- geänderten Dateien
- Commit(s)
- Build-Ergebnis
- Testergebnissen
- offenen Problemen
- Screenshot-Nachweisen der UI
- klarer Aussage, was auf dem echten OPPO noch geprüft werden muss

---

# 14. Nicht-Ziele dieses Auftrags

- Kein neuer 3D-Avatar.
- Keine Unity-Integration.
- Keine Cloud-LLM-API.
- Keine Online-Bildgenerierung.
- Kein neues paralleles Charakterverwaltungssystem.
- Keine Änderung an Consent- oder Sicherheitsregeln zur Umgehung von Grenzen.
- Keine automatische Übernahme von Charakterprofilen in andere Figuren.
- Keine stillen Datenbank- oder Schemaänderungen ohne Migration und Tests.

---

# 15. Abnahmekriterien

Der Auftrag ist erst abgeschlossen, wenn:

1. Der Ist-Stand im Code verifiziert ist.
2. Import und Export schema-validiert sind.
3. Fehlerhafte Imports keine bestehenden Daten verändern.
4. Roundtrip-Tests erfolgreich sind.
5. Profil-Einstellungen tatsächlich im Prompt wirksam sind.
6. Charaktere, Erinnerungen und Beziehungen sauber getrennt bleiben.
7. Opening Messages pro Figur korrekt funktionieren.
8. Erwachsenen-Einstellungen getrennt und geschützt bleiben.
9. Die betroffenen Tests erfolgreich sind.
10. CI-Build erfolgreich ist.
11. Dokumentation aktualisiert ist.
12. Offene Geräteprüfungen ehrlich ausgewiesen sind.

**Leitlinie:** Bestehenden Code verstehen, vorhandene Architektur nutzen, echte Lücken schließen und Qualität nachweisen. Keine Funktionen doppelt bauen und keine Fertigstellung behaupten, die nicht durch Code und Tests belegt ist.
