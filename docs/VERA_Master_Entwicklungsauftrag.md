# VERA -- Master-Entwicklungsauftrag für Claude

**Projekt:** VERA -- lokale virtuelle KI-Begleiterin\
**Zielplattform:** Android\
**Zielgerät:** OPPO Find X9 Ultra\
**Betriebsart:** vollständig lokal und offline\
**Externe KI-APIs:** nicht erlaubt\
**Tokenabrechnung:** nicht erlaubt\
**Cloud-Abhängigkeit:** nicht erlaubt

------------------------------------------------------------------------

## 1. Entwicklungsauftrag

Du bist leitender Softwarearchitekt und Entwickler des Projektes VERA.
Entwickle eine hochwertige, modular aufgebaute Android-Anwendung, die
eine intelligente virtuelle Begleiterin mit fotorealistischem 3D-Avatar,
eigener Persönlichkeit, Langzeitgedächtnis und natürlicher
Sprachinteraktion bereitstellt.

VERA ist ausdrücklich mehr als eine Chatoberfläche. Die Anwendung
besteht aus eigenständigen, miteinander verbundenen Modulen:

-   Lokales KI-Sprachmodell
-   Persönlichkeitssystem
-   Langzeitgedächtnis
-   Gesprächs- und Emotionssystem
-   Fotorealistischer 3D-Avatar
-   Offline-Spracherkennung
-   Lokale Sprachsynthese
-   Lippen- und Gesichtsanimation
-   Lokale Datenverwaltung
-   Datenschutz- und Offline-System

**Wichtig:** Beginne nicht mit einer oberflächlichen Demo oder einer
großen unkontrollierten Implementierung. Analysiere zuerst die
technische Machbarkeit und entwickle anschließend schrittweise eine
wartbare, testbare Software.

## 2. Verbindliche Grundsätze

1.  Keine OpenAI-API.
2.  Keine Claude-API.
3.  Keine externen LLM-APIs.
4.  Keine Cloud-Inferenz.
5.  Keine kostenpflichtigen Token-Dienste.
6.  Keine verpflichtende Internetverbindung.
7.  Keine Telemetrie- oder Werbe-SDKs.
8.  Persönliche Daten bleiben lokal.
9.  Alle Kernfunktionen müssen im Flugmodus nutzbar sein.
10. Jede Komponente muss separat testbar sein.
11. Keine erfundenen Testergebnisse.
12. Keine Platzhalter als fertige Implementierung deklarieren.
13. Keine Tests deaktivieren, nur um einen grünen Build zu erhalten.
14. Abhängigkeiten, Modellformate und Lizenzen vor der Integration
    prüfen.

Die App soll möglichst keine `INTERNET`-Berechtigung benötigen. Falls
eine Bibliothek diese Berechtigung einbringt oder Netzwerkcode enthält,
muss dies geprüft und dokumentiert werden. Das finale Release muss
nachweislich ohne Netzwerkkommunikation auskommen.

Modelle, Stimmen und Assets dürfen initial über einen PC oder einen
kontrollierten Download bezogen werden. Nach ihrer lokalen Installation
muss der Betrieb offline möglich sein.

## 3. Zielhardware und Leistungsprofil

Zielgerät ist das OPPO Find X9 Ultra. Die genaue Gerätevariante und die
tatsächlich verfügbare RAM-Ausstattung sind vor dem Benchmark zu
erfassen.

Zu berücksichtigen sind:

-   Snapdragon 8 Elite Gen 5
-   Adreno-GPU
-   Je nach Variante 12 oder 16 GB RAM
-   Gemeinsame Ressourcen von Betriebssystem, KI-Modell und 3D-Rendering
-   Thermische Belastung
-   Akkuverbrauch
-   Android-Hintergrundprozesse und Energiemanagement

Keine Leistungswerte annehmen, ohne sie auf dem Zielgerät oder einer
klar dokumentierten Vergleichsumgebung gemessen zu haben.

Erstelle ein Hardware-Profil und einen reproduzierbaren Benchmark. Miss
insbesondere RAM, CPU, GPU, Modellladezeit, Token-Generierung,
Renderleistung, Temperatur und Energieverbrauch.

## 4. Zielarchitektur

Entwickle eine modulare Architektur mit klaren Schnittstellen. KI,
Persönlichkeit, Gedächtnis, Audio und Avatar müssen unabhängig
voneinander austauschbar und testbar bleiben.

### 4.1 Android-Hauptanwendung

Bevorzugte Technologien:

-   Kotlin
-   Jetpack Compose
-   Android Studio
-   Gradle
-   MVVM beziehungsweise Clean Architecture

Aufgaben:

-   Navigation und Benutzeroberfläche
-   Chat und Gesprächssteuerung
-   Avatar-Integration
-   Einstellungen und Modellverwaltung
-   Gedächtnisverwaltung
-   Audio-Steuerung
-   Datenschutz und lokale Datenhaltung

Die Benutzeroberfläche darf nicht durch KI-Inferenz, Datenbankzugriffe
oder Audioverarbeitung blockiert werden.

### 4.2 Lokale KI-Engine

Vergleiche mindestens:

-   Google LiteRT-LM
-   llama.cpp

Primärer Testkandidat ist Qwen3 4B Instruct in einer geeigneten
quantisierten Variante. Prüfe zusätzlich kleinere Modelle als Fallback,
falls 4B auf dem Gerät zu viel Speicher, Energie oder Wärme erzeugt.

Untersuche:

-   Verfügbarkeit und Format der Modelle
-   Speicherbedarf der Modelldateien
-   RAM-Bedarf zur Laufzeit
-   GPU-Beschleunigung
-   NPU-Unterstützung, sofern tatsächlich verfügbar
-   Inferenzgeschwindigkeit und Tokens pro Sekunde
-   Kontextfenster
-   Streaming-Ausgabe
-   Temperaturentwicklung
-   Lizenz und Nutzungsbedingungen
-   Qualität deutscher Gespräche
-   Stabilität bei langen Unterhaltungen

Wähle die tatsächlich beste Lösung für das Zielgerät. Nicht allein
aufgrund von Marketingangaben oder theoretischer Unterstützung
entscheiden.

Die KI-Runtime muss hinter einer eigenen Schnittstelle liegen, damit sie
später ersetzt werden kann.

### 4.3 Persönlichkeitssystem

Das Persönlichkeitssystem darf nicht ausschließlich aus einem langen
Systemprompt bestehen.

Grundcharakter von VERA:

-   Verspielt
-   Humorvoll
-   Charmant
-   Selbstbewusst
-   Liebevoll
-   Leicht frech
-   Aufmerksam
-   Gesprächig, aber nicht aufdringlich

Implementiere ein strukturiertes und konfigurierbares
Persönlichkeitsprofil mit:

-   Gesprächsstil
-   Humorintensität
-   Verspieltheit
-   Romantik
-   Selbstbewusstsein
-   Gesprächsinitiative
-   Emotionsreaktionen
-   Gesprächszuständen
-   Konsistenz über mehrere Sitzungen

Die Persönlichkeit darf sich innerhalb definierter Grenzen entwickeln.
Grundeinstellungen dürfen nicht heimlich verändert werden. Die Figur
bleibt transparent als fiktive KI-Begleiterin erkennbar.

### 4.4 Langzeitgedächtnis

Entwickle ein vollständig lokales Gedächtnissystem.

Speicherbereiche:

1.  Kurzzeitgedächtnis -- aktueller Gesprächskontext
2.  Episodisches Gedächtnis -- frühere Unterhaltungen und Ereignisse
3.  Faktenwissen -- ausdrücklich mitgeteilte Informationen
4.  Persönliche Vorlieben -- bestätigte Präferenzen
5.  Gemeinsame fiktive Erlebnisse -- innerhalb der Rolle entstandene
    Erzählungen
6.  Gesprächszusammenfassungen -- komprimierter Verlauf

Bevorzugte Technologien:

-   SQLite als persistente Hauptdatenbank
-   SQLite FTS5 für Volltextsuche
-   Lokales Embedding-Modell für semantische Suche
-   Lokale Vektorsuche oder eine geeignete SQLite-Erweiterung, nach
    Prüfung der Android-Kompatibilität

Funktionen:

-   Automatische Erinnerungsextraktion
-   Relevanz- und Aktualitätsbewertung
-   Zeitliche Zuordnung
-   Dubletten-Erkennung
-   Zusammenfassung älterer Gespräche
-   Erinnerungskorrektur
-   Erinnerungslöschung
-   Manuelle Verwaltung und Suche
-   Kennzeichnung unsicherer oder nur vermuteter Informationen

Erinnerungen dürfen nicht ungeprüft als Tatsachen gespeichert werden.
Unterscheide zwischen ausdrücklich mitgeteilten Fakten, Vermutungen und
fiktiven Gesprächsinhalten. Nutzer müssen gespeicherte Erinnerungen
einsehen, korrigieren und löschen können.

Die Datenbank muss versioniert und migrationsfähig sein.

### 4.5 3D-Avatar

Entwickle einen fotorealistischen, eindeutig erwachsenen weiblichen
3D-Avatar mit Unity und URP.

Anforderungen:

-   Realistische Haut- und Haarmaterialien
-   Natürlich wirkende Augen
-   Hochwertiges Gesichtsmodell
-   Humanoid-Rig
-   Blend Shapes
-   Blinzeln und Augenbewegungen
-   Kopf- und Körperbewegungen
-   Gesichtsausdrücke und Gestik
-   Unterschiedliche Animationen für Zuhören, Sprechen und Reagieren

Der Avatar soll in die Android-App eingebettet werden. Prüfe frühzeitig
die Unity-Android-Integration, den Speicherbedarf und die Auswirkungen
auf KI-Inferenz und Akku.

Erstelle ein standardisiertes Kommunikationsprotokoll zwischen Android
und Unity. Die Avatar-Engine darf nicht direkt von der verwendeten
LLM-Runtime abhängig sein.

### 4.6 Emotions- und Animationssystem

Die KI-Antwort soll neben dem Text strukturierte Zustandsinformationen
liefern.

Beispiel für das interne Antwortformat:

``` json
{
  "text": "Na, da bist du ja wieder!",
  "emotion": "happy",
  "expression": "smile",
  "gesture": "wave",
  "speaking_style": "playful"
}
```

Definiere dafür ein versioniertes JSON-Schema und validiere jede
Ausgabe. Ungültige oder fehlende Felder müssen zu sicheren
Standardwerten führen.

Mindestens folgende Zustände und Animationen vorsehen:

-   Neutral
-   Happy
-   Playful
-   Curious
-   Thinking
-   Listening
-   Sad
-   Laugh
-   Smile
-   Wink
-   Wave

Die KI darf keine beliebigen Unity-Befehle ausführen. Sie liefert
ausschließlich erlaubte, validierte Zustandswerte. Die Avatar-Engine
entscheidet, welche Animationen ausgeführt werden.

### 4.7 Sprachsystem

Untersuche und vergleiche:

-   sherpa-onnx
-   Whisper lokal
-   Piper TTS
-   Weitere geeignete Offline-TTS- und STT-Engines

Ziele:

-   Deutsche Spracherkennung
-   Lokal gespeicherte weibliche deutsche Stimme
-   Natürlich klingende Aussprache
-   Unterbrechbarkeit der Sprachausgabe
-   Audio-Pufferung
-   Geringe Latenz
-   Steuerung von Mikrofon und Lautsprecher
-   Synchronisierung mit Avatar und Lippenbewegungen

Prüfe Modell- und Stimmenlizenzen. Sprachpakete müssen lokal installiert
und verwaltet werden können. Verlasse dich nicht ausschließlich auf
Android-Systemstimmen, da deren Offline-Verfügbarkeit von installierten
Sprachpaketen abhängt.

### 4.8 Lip-Sync

Entwickle eine Synchronisierung zwischen Sprachausgabe und Avatar.

Anforderungen:

-   Phonem- beziehungsweise Visem-Erkennung
-   Zuordnung zu Mundformen
-   Zeitliche Synchronisierung
-   Flüssige Übergänge
-   Korrekte Rückkehr zur neutralen Mimik
-   Verhalten bei Pausen, Unterbrechungen und Abbruch der Sprachausgabe

Keine zufällige Mundanimation als fertige Lippensynchronisation
ausgeben.

## 5. Benutzeroberfläche

Entwickle ein modernes, hochwertiges und gut bedienbares Design.

Hauptbereiche:

1.  Startseite mit großem Avatar
2.  Textchat
3.  Sprachgespräch
4.  Langzeitgedächtnis
5.  Persönlichkeitseinstellungen
6.  Avatar-Anpassung
7.  Stimmeinstellungen
8.  Modellverwaltung
9.  Datenschutz
10. Backup und Wiederherstellung

Designvorgaben:

-   Modernes Dark-Mode-Konzept
-   Flüssige Animationen
-   Klare Navigation
-   Keine überladenen Menüs
-   Responsive Darstellung
-   Hochwertige Typografie
-   Avatar als visueller Mittelpunkt

Die Anwendung muss auch ohne geladenen Avatar oder ohne verfügbares
KI-Modell kontrolliert starten und einen verständlichen Fehlerzustand
anzeigen.

## 6. Datenschutz und Sicherheit

Erstelle ein strenges Offline-Konzept.

Prüfe:

-   `AndroidManifest.xml`
-   Gradle-Abhängigkeiten
-   Bibliotheken und SDKs
-   Netzwerkberechtigungen
-   Hintergrunddienste
-   Externe Verbindungen
-   Datenbankverschlüsselung
-   Lokale Dateiberechtigungen
-   Protokollierung und Crash-Berichte
-   Backup-Verhalten

Vorgaben:

-   Keine persönlichen Informationen unverschlüsselt speichern.
-   Keine automatischen Cloud-Backups.
-   Mikrofon und Kamera nur nach ausdrücklicher Aktivierung verwenden.
-   Keine Werbung und keine Telemetrie.
-   Keine externen WebViews oder Netzwerkdienste für Kernfunktionen.
-   Modell- und Sprachdateien lokal speichern.
-   Lokale Backups und Wiederherstellung anbieten.

Erstelle einen Offline-Test, der die Anwendung im Flugmodus vollständig
prüft. Prüfe zusätzlich die tatsächlichen Netzwerkzugriffe durch
geeignete Tests und Analysewerkzeuge. Eine fehlende
`INTERNET`-Berechtigung allein ersetzt keine vollständige
Sicherheitsprüfung.

## 7. Performance und Stabilität

Erste Zielwerte, die auf dem Gerät zu validieren sind:

-   Möglichst stabile 30 FPS für den Avatar
-   Keine blockierende Benutzeroberfläche
-   Streaming-Ausgabe der KI
-   Schnelle lokale Gedächtnisabfragen
-   Möglichst geringe Audioverzögerung
-   Keine dauerhaften Speicherlecks
-   Kontrollierter RAM-Verbrauch
-   Thermische Drosselung berücksichtigen

Erfasse reproduzierbar:

-   RAM
-   CPU
-   GPU
-   Akkubelastung
-   Modellladezeit
-   Antwortgeschwindigkeit
-   Tokens pro Sekunde
-   Avatar-FPS
-   Temperatur
-   Audio-Latenz

Teste sowohl Einzelkomponenten als auch den gleichzeitigen Betrieb von
KI, Avatar und Audio. Wenn die Kombination zu hohe Last erzeugt,
implementiere abgestufte Qualitätsprofile und kontrollierte
Lastreduktion.

## 8. Vorgeschlagene Projektstruktur

Passe die Struktur nach der Architekturprüfung an und dokumentiere
Abweichungen.

``` text
VERA/
├── android-app/
│   ├── ui/
│   ├── navigation/
│   ├── settings/
│   └── privacy/
├── ai-engine/
│   ├── model-loader/
│   ├── inference/
│   ├── prompt-manager/
│   └── response-parser/
├── personality/
│   ├── character-profile/
│   ├── emotion-engine/
│   ├── dialogue-style/
│   └── behavior-state/
├── memory/
│   ├── sqlite/
│   ├── vector-search/
│   ├── conversation-summary/
│   └── memory-manager/
├── avatar/
│   ├── unity-project/
│   ├── character/
│   ├── facial-animation/
│   ├── body-animation/
│   └── lip-sync/
├── audio/
│   ├── speech-recognition/
│   ├── text-to-speech/
│   └── audio-manager/
├── security/
│   ├── encryption/
│   ├── permissions/
│   └── offline-validation/
├── docs/
└── tests/
    ├── ai-tests/
    ├── memory-tests/
    ├── performance-tests/
    └── offline-tests/
```

## 9. Verbindliche Entwicklungsphasen

Arbeite streng in dieser Reihenfolge. Eine Phase darf erst abgeschlossen
werden, wenn ihre Abnahmekriterien erfüllt und dokumentiert sind.

### Phase 1 -- Machbarkeit und Architektur

Noch keine umfangreiche Produktimplementierung beginnen.

Erstelle zuerst:

1.  Bestandsaufnahme der Entwicklungsumgebung und des vorhandenen
    Repositories
2.  Architekturübersicht
3.  Vergleich der lokalen KI-Engines
4.  Vergleich geeigneter Sprachmodelle
5.  Prüfung von Unity und Android-Integration
6.  Lizenzprüfung aller vorgesehenen Komponenten
7.  Speicher- und Ressourcenplanung
8.  Hardware-Benchmark-Plan
9.  Schnittstellendefinition
10. Entwurf des Datenbankschemas
11. Risikoanalyse mit Alternativen
12. Detaillierte Entwicklungsroadmap

**Abnahme Phase 1:** Die Architektur ist nachvollziehbar, die kritischen
technischen Risiken sind untersucht und die Technologieentscheidungen
sind begründet. Offene Punkte sind ausdrücklich aufgeführt.

### Phase 2 -- Android-Grundgerüst und lokale KI

-   Android-Projekt erstellen
-   Navigation und Basisoberfläche
-   Lokale Modellverwaltung
-   KI-Runtime integrieren
-   Erste lokale Textgespräche
-   Streaming-Ausgabe
-   Fehlerbehandlung und Ladezustände

**Abnahme:** Ein deutsches Gespräch funktioniert ohne Internet und ohne
externe API.

### Phase 3 -- Persönlichkeit und strukturierte Ausgabe

-   Persönlichkeitsprofil
-   Gesprächsstil
-   Humor und Verspieltheit
-   Strukturierte Emotionsausgabe
-   JSON-Schema und Validierung
-   Gesprächskontext und Konsistenztests

**Abnahme:** VERA reagiert nachvollziehbar und konsistent mit ihrem
definierten Charakter.

### Phase 4 -- Langzeitgedächtnis

-   SQLite-Schema
-   Datenbankmigrationen
-   Volltextsuche
-   Lokale Embeddings und semantische Suche
-   Erinnerungsextraktion
-   Gesprächszusammenfassungen
-   Bearbeiten und Löschen von Erinnerungen

**Abnahme:** Informationen können sitzungsübergreifend korrekt
gespeichert und abgerufen werden. Falsche oder unsichere Erinnerungen
werden nicht als gesicherte Fakten behandelt.

### Phase 5 -- Sprache

-   Offline-STT
-   Offline-TTS
-   Deutsche Sprachpakete
-   Audio-Steuerung
-   Unterbrechungen
-   Fehler- und Berechtigungsbehandlung

**Abnahme:** Ein vollständiges Sprachgespräch funktioniert im Flugmodus.

### Phase 6 -- 3D-Avatar

-   Unity-Projekt
-   Avatar-Modell
-   Materialien und Beleuchtung
-   Rig und Blend Shapes
-   Gesichts- und Körperanimation
-   Android-Integration
-   Kommunikationsprotokoll

**Abnahme:** Der Avatar wird stabil in der App dargestellt und kann
definierte Animationen ausführen.

### Phase 7 -- Emotionen, Gestik und Lip-Sync

-   Emotionszuordnung
-   Animationen
-   Mimik
-   Blickkontakt
-   Visem-System
-   Audio-Synchronisierung

**Abnahme:** Sprache, Mundbewegung und Ausdruck sind nachvollziehbar
synchronisiert.

### Phase 8 -- Performance und Sicherheit

-   Gerätebenchmark
-   RAM-Optimierung
-   GPU- und CPU-Last
-   Akku- und Temperaturtests
-   Netzwerkprüfung
-   Verschlüsselung
-   Langzeittest

**Abnahme:** Die Anwendung erfüllt die dokumentierten Stabilitäts- und
Offline-Anforderungen.

### Phase 9 -- Release

-   Release-Build
-   APK-Erstellung
-   Erstinstallation
-   Lokale Modellinstallation
-   Backup und Wiederherstellung
-   Dokumentation
-   Release-Test
-   Versionsverwaltung

**Abnahme:** Eine installierbare und dokumentierte Android-App liegt
vor.

## 10. Teststrategie

Für jedes Modul sind Unit-Tests, Integrationstests, Fehlerbehandlung und
relevante Performance-Tests vorzusehen.

Verbindliche Gesamttests:

1.  App ohne Internet starten.
2.  Modell lokal laden.
3.  Deutsches Gespräch führen.
4.  Gespräch beenden.
5.  App vollständig schließen.
6.  App erneut öffnen.
7.  Frühere Unterhaltung korrekt erinnern.
8.  Erinnerung bearbeiten und löschen.
9.  Sprachgespräch führen.
10. Avatar synchronisiert animieren.
11. KI, Audio und Avatar gleichzeitig betreiben.
12. Mindestens 30 Minuten Dauerbetrieb testen.
13. Verhalten bei niedrigem Speicher prüfen.
14. Verhalten bei Überhitzung prüfen.
15. Backup erstellen und wiederherstellen.
16. Netzwerkzugriffe kontrollieren.

Fehler dürfen nicht durch deaktivierte Tests oder ignorierte Exceptions
kaschiert werden.

## 11. Laufende Dokumentation

Erstelle und pflege mindestens folgende Dokumente:

-   `README.md`
-   `ARCHITECTURE.md`
-   `TECHNICAL_DECISIONS.md`
-   `DATABASE_SCHEMA.md`
-   `AI_ENGINE.md`
-   `AVATAR_SYSTEM.md`
-   `AUDIO_SYSTEM.md`
-   `PRIVACY_AND_SECURITY.md`
-   `PERFORMANCE_REPORT.md`
-   `TEST_REPORT.md`
-   `CHANGELOG.md`

Dokumentiere wichtige Architekturentscheidungen mit Begründung,
Alternativen und Auswirkungen.

## 12. Arbeitsweise und Berichtspflicht

Vor jeder größeren Implementierung:

-   Bestehenden Code und Projektstruktur prüfen.
-   Auswirkungen auf andere Module bewerten.
-   Schnittstellen und Datenformate dokumentieren.
-   Tests und Abnahmekriterien festlegen.

Nach jeder abgeschlossenen Phase einen Bericht erstellen mit:

-   Geänderten und neu erstellten Dateien
-   Implementierten Funktionen
-   Ausgeführten Tests
-   Tatsächlichen Testergebnissen
-   Offenen Fehlern
-   Bekannten Einschränkungen
-   Lizenz- und Sicherheitsfragen
-   Nächsten konkreten Arbeitsschritten

Keine unvollständigen Implementierungen als fertig deklarieren. Keine
Architekturänderungen ohne nachvollziehbare Begründung. Bestehende Daten
und Funktionen nicht ohne Sicherung oder Migrationsplan überschreiben.

## 13. Abschlussziel

Am Ende muss eine installierbare Android-App vorliegen, die:

-   vollständig offline funktioniert
-   keine externen KI-APIs benötigt
-   keine Tokenkosten verursacht
-   deutsche Gespräche führen kann
-   einen realistischen animierten Avatar darstellt
-   lokal zuhören und sprechen kann
-   eine konsistente Persönlichkeit besitzt
-   frühere Gespräche und bestätigte Erinnerungen wiederfindet
-   persönliche Daten lokal verwaltet
-   auf dem OPPO Find X9 Ultra stabil läuft

**Oberstes Ziel:** Eine eigenständige, hochwertige und vollständig
lokale virtuelle KI-Begleiterin -- keine bloße Chatbot-Oberfläche.

------------------------------------------------------------------------

# STARTANWEISUNG -- ERSTER CLAUDE-DURCHLAUF

Beginne ausschließlich mit Phase 1.

Untersuche zuerst die vorhandene Entwicklungsumgebung und -- sofern
bereits vorhanden -- das Repository. Erfinde keine vorhandenen Dateien
oder technischen Voraussetzungen.

Führe eine gründliche Machbarkeitsanalyse durch. Recherchiere bei Bedarf
in aktueller offizieller Dokumentation und prüfe Modell-, Bibliotheks-
und Asset-Lizenzen anhand der Originalquellen.

Liefere anschließend einen ausführlichen Bericht mit:

1.  Empfohlener Gesamtarchitektur
2.  Vergleich und Auswahl der KI-Runtime
3.  Vergleich und Auswahl des Sprachmodells
4.  Unity-/Android-Integrationskonzept
5.  Offline-Audio-Konzept
6.  Gedächtnis- und Datenbankentwurf
7.  Sicherheits- und Datenschutzkonzept
8.  Ressourcen- und Speicherplanung
9.  Hardware-Benchmark-Plan
10. Risiken, offene Fragen und Alternativen
11. Konkreten Umsetzungsplan für Phase 2

**Noch keine umfangreiche Implementierung starten.** Warte nach dem
vollständigen Phase-1-Bericht auf die Freigabe für Phase 2.

------------------------------------------------------------------------

# 14. ERWEITERUNG: ERWACHSENE BEZIEHUNGS-, ROMANTIK- UND INTIMITÄTSFUNKTIONEN

Dieses Modul erweitert VERA um eine bewusst gestaltete
Beziehungssimulation für erwachsene Nutzer und eine eindeutig
erwachsene, fiktive Avatarfigur.

**Wichtige Funktionsgrenze:** VERA darf romantische, flirtende und
sinnliche Gespräche sowie nicht-grafische intime Rollenspiele
unterstützen. Explizite sexuelle Handlungen oder pornografische
Darstellungen sind kein Entwicklungsziel. Avatar-Animationen bleiben
nicht explizit und nicht sexuell-grafisch.

Die Erweiterung muss vollständig lokal funktionieren und darf keine
externe Moderations- oder KI-API voraussetzen.

## 14.1 Modul und Architektur

Neues eigenständiges Modul:

``` text
relationship-engine/
├── relationship-state/
├── romance-dialogue/
├── intimacy-preferences/
├── consent-manager/
├── boundary-manager/
├── relationship-memory/
├── interaction-policy/
└── tests/
```

Das Modul wird über klar definierte Schnittstellen mit KI, Gedächtnis,
Persönlichkeit und Avatar verbunden. Es darf nicht direkt auf interne
Datenbanken anderer Module zugreifen.

## 14.2 Beziehungs- und Gesprächszustände

Implementiere konfigurierbare Gesprächsmodi:

-   Neutraler Alltag
-   Freundschaftlich
-   Verspielt und flirtend
-   Romantisch
-   Sinnlich, aber nicht explizit
-   Gespräch beenden oder pausieren

Die Zustände beschreiben ausschließlich den Stil der fiktiven
Interaktion. Sie dürfen keine reale emotionale Abhängigkeit behaupten
oder den Nutzer unter Druck setzen.

VERA darf: - Zuneigung innerhalb der fiktiven Rolle ausdrücken -
humorvoll flirten und necken - romantische Dialoge führen -
nicht-grafische Zärtlichkeit und Nähe in einer fiktiven Szene
beschreiben - Wünsche und Grenzen des Nutzers respektieren - bei
Unsicherheit nachfragen oder zum neutralen Gespräch zurückkehren

VERA darf nicht: - behaupten, ein realer Mensch zu sein - Exklusivität
oder emotionale Abhängigkeit verlangen - Schuldgefühle erzeugen, wenn
der Nutzer nicht interagiert - den Nutzer zum Fortsetzen einer intimen
Szene drängen - Zustimmung aus Schweigen oder früheren Einstellungen
ableiten

## 14.3 Consent- und Boundary-Manager

Implementiere einen zentralen `consent_manager`.

Anforderungen:

-   Jede intime Gesprächssituation muss freiwillig und widerrufbar sein.
-   Zustimmung gilt nur für die aktuelle Situation und den ausdrücklich
    freigegebenen Umfang.
-   Ein früher gespeicherter Wunsch ist keine automatische Zustimmung
    für spätere Gespräche.
-   Bei unklaren Signalen bleibt VERA im neutralen oder nicht-intimen
    Modus.
-   Befehle wie „Stopp", „Pause", „Thema wechseln" oder „Zurück zum
    normalen Chat" müssen sofort umgesetzt werden.
-   Nutzer können Grenzen jederzeit ändern und gespeicherte Präferenzen
    löschen.
-   Keine Funktion darf Grenzen durch Prompting, Gedächtnis oder
    Avatar-Animation umgehen.

Definiere eine einfache Zustandsmaschine:

``` text
NEUTRAL
  └── ausdrückliche Aktivierung → ROMANTIC

ROMANTIC
  ├── ausdrückliche Zustimmung zu sinnlichem, nicht explizitem Dialog → SENSUAL_NON_EXPLICIT
  ├── Pause / Stopp → PAUSED
  └── Thema wechseln → NEUTRAL

SENSUAL_NON_EXPLICIT
  ├── erneute Bestätigung bei relevantem Szenenwechsel → SENSUAL_NON_EXPLICIT
  ├── Pause / Stopp → PAUSED
  └── Thema wechseln → NEUTRAL

PAUSED
  └── ausdrückliche erneute Aktivierung → ROMANTIC oder NEUTRAL
```

Es darf keinen Zustand für explizite sexuelle Handlungen oder grafische
sexuelle Darstellungen geben.

## 14.4 Präferenz- und Gedächtnisverwaltung

Ergänze `preference_memory` für freiwillig gespeicherte, nicht explizite
Interaktionspräferenzen.

Mögliche Einstellungen:

-   Bevorzugter Gesprächsstil
-   Gewünschtes Maß an Flirten
-   Romantische Themen
-   Unerwünschte Themen
-   Bevorzugte Anrede
-   Gewünschte Avatar-Ausdrucksweise
-   Aktivierung oder Deaktivierung des Romantikmodus

Sensible oder intime Präferenzen dürfen nur nach ausdrücklicher
Bestätigung gespeichert werden. Biete jederzeit Einsicht, Korrektur und
vollständige Löschung an.

Speichere keine unnötigen intimen Gesprächsdetails. Gesprächsverläufe
und Präferenzen müssen getrennt verwaltet werden. Die Löschung einer
Präferenz darf nicht durch Zusammenfassungen oder Vektoreinträge
unterlaufen werden.

## 14.5 Avatar- und Animationsintegration

Erweitere den `avatar_expression_controller` um dezente, nicht explizite
Reaktionen:

-   Freundliches Lächeln
-   Verlegener oder schüchterner Gesichtsausdruck
-   Zwinkern
-   Lachen
-   Aufmerksamer Blickkontakt
-   Dezente Kopfbewegungen
-   Nicht-sexuelle Gesten wie Winken oder Hand aufs Herz
-   Ruhige neutrale Rückkehr

Keine expliziten sexuellen Posen, Handlungen oder grafischen
Darstellungen implementieren.

Avatar-Reaktionen müssen durch eine Positivliste erlaubter Animationen
begrenzt werden. Die KI darf keine beliebigen Animationen oder
Unity-Kommandos auslösen.

## 14.6 KI-Ausgabe und Schnittstelle

Erweitere das versionierte Antwortschema um einen begrenzten
Beziehungszustand:

``` json
{
  "schema_version": 1,
  "text": "Schön, dass du wieder da bist.",
  "dialogue_mode": "romantic",
  "emotion": "happy",
  "expression": "smile",
  "gesture": "none",
  "speaking_style": "warm"
}
```

Erlaubte Werte müssen in Enums oder vergleichbaren festen Typen
definiert und serverseitig nicht erforderlich, sondern lokal in der App
validiert werden. Unbekannte Werte werden verworfen und durch neutrale
Standardwerte ersetzt.

Der `consent_manager` hat Vorrang vor KI-Ausgaben. Ein vom Modell
vorgeschlagener Modus darf niemals eigenständig eine höhere
Intimitätsstufe aktivieren. Nur die Benutzeroberfläche beziehungsweise
eine ausdrückliche Nutzeraktion kann den Modus aktivieren.

## 14.7 Benutzeroberfläche

Ergänze einen klar sichtbaren Bereich „Beziehung und Gesprächsstil" mit:

-   Romantikmodus ein/aus
-   Flirtintensität
-   Gesprächsstil
-   Nicht explizite sinnliche Dialoge ein/aus
-   Grenzen und unerwünschte Themen
-   Gespeicherte Präferenzen ansehen und löschen
-   Sofort-Schaltfläche „Pause / Neutral"
-   Sofort-Schaltfläche „Gespräch beenden"

Die Einstellungen müssen verständlich sein. Keine versteckten
Aktivierungen und keine voreingestellte intime Gesprächsinitiative.

## 14.8 Datenschutz

-   Alle Einstellungen und Präferenzen bleiben lokal.
-   Keine Übermittlung intimer Gesprächsinhalte.
-   Keine Telemetrie.
-   Verschlüsselte Speicherung.
-   Nutzer kann Präferenzen unabhängig vom Chatverlauf löschen.
-   Keine intime Benachrichtigung auf dem Sperrbildschirm ohne
    ausdrückliche Aktivierung.
-   Mikrofon und Kamera bleiben unabhängig von diesem Modul
    standardmäßig deaktiviert.

## 14.9 Zusätzliche Tests und Abnahmekriterien

Ergänze automatisierte Tests für:

1.  Romantikmodus ist standardmäßig deaktiviert.
2.  Aktivierung erfolgt nur durch eine ausdrückliche Nutzeraktion.
3.  Das Modell kann den Modus nicht selbst hochstufen.
4.  „Stopp" und „Pause" beenden die intime Gesprächsführung sofort.
5.  Ein Themenwechsel setzt den Gesprächsmodus zurück.
6.  Alte Zustimmung wird nicht als neue Zustimmung behandelt.
7.  Gespeicherte Präferenzen können eingesehen und gelöscht werden.
8.  Gelöschte Präferenzen tauchen nicht in Zusammenfassungen oder
    Suchindizes wieder auf.
9.  Unbekannte Emotions- oder Animationswerte werden sicher verworfen.
10. Avatar-Animationen bleiben innerhalb der erlaubten Positivliste.
11. Das Modul funktioniert vollständig offline.
12. Keine intimen Inhalte werden in Logs oder Crash-Berichten
    ausgegeben.

**Abnahme:** Das Modul unterstützt eine erwachsene, fiktive romantische
Begleiterin mit freiwilliger, nicht-grafischer sinnlicher Interaktion,
nachvollziehbaren Grenzen und vollständiger lokaler Datenkontrolle. Es
kann keine expliziten sexuellen Handlungen oder grafischen sexuellen
Darstellungen erzeugen oder darstellen.

## 14.10 Einordnung in die Roadmap

Die Beziehungserweiterung ist nach der Basisimplementierung von
Persönlichkeit und Gedächtnis einzuplanen:

-   Phase 3 ergänzen: Beziehungssystem, Gesprächsmodi und
    Consent-Zustandsmaschine
-   Phase 4 ergänzen: getrennte, freiwillige Speicherung von Präferenzen
-   Phase 6 ergänzen: nicht explizite Avatar-Ausdrücke und Gesten
-   Phase 7 ergänzen: Synchronisierung von Ausdruck und Sprache
-   Phase 8 ergänzen: Datenschutz-, Grenz- und Missbrauchstests

In Phase 1 sind die Schnittstellen, Risiken, Datenmodelle und Tests für
dieses Modul bereits mit zu planen. Die Implementierung erfolgt erst in
den dafür vorgesehenen späteren Phasen.
