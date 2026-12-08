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

Explizite sexuelle Handlungen sind im textbasierten Erwachsenen-
Intimmodus gemäß Abschnitt 19 vorgesehen. Für den Avatar gelten weiterhin
separate Grenzen: keine expliziten sexuellen Posen oder Animationen.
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

**Abnahme:** Das Modul unterstützt eine erwachsene, fiktive Begleiterin
mit freiwilliger Romantik und sinnlicher Interaktion. Textbasierte
Erwachsenen-Intimszenen werden gemäß Abschnitt 19 separat gesteuert.
Explizite sexuelle Avataranimationen und sexuelle Bild-/Videodarstellungen
sind nicht Bestandteil dieser Avatar-Spezifikation.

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

------------------------------------------------------------------------

# 15. PRODUKTANALYSE UND PRODUKTVERBESSERUNG NACH CHATUP AI UND CANDY AI

## 15.1 Ziel und Quellenlage

Diese Ergänzung erweitert die bisherige VERA-Spezifikation um eine
Produktanalyse der öffentlich sichtbaren Funktionen von:

-   ChatUp AI -- AI-Girlfriend-Angebot unter `https://chatupe.com/`
-   Candy AI -- Angebot unter `https://candy.ai/` und der öffentlich
    zugänglichen Funktionsübersicht

**Wichtige Namensklärung:** Unter „ChatUp" existieren mehrere
unterschiedliche Produkte. Diese Analyse bezieht sich auf das
AI-Girlfriend-Angebot `chatupe.com`, nicht auf die gleichnamige
Produktivitäts-/Multi-Modell-Chat-App und nicht automatisch auf andere
Apps mit ähnlichem Namen.

Die Recherche basiert auf öffentlich verfügbaren Produkt- und
Funktionsseiten. Marketingaussagen wie „merkt sich alles", „immer
verfügbar", Nutzerzahlen, Bewertungen oder absolute
Datenschutzversprechen sind nicht unabhängig verifiziert. Claude soll
sie nicht als bewiesene technische Eigenschaften behandeln.

Quellen: - ChatUp AI: https://chatupe.com/ - Candy AI:
https://candy.ai/ - Candy AI Funktionsübersicht:
https://www.candyaiweb.com/features/ - Candy AI Hilfezentrum:
https://everai.zendesk.com/

## 15.2 Erkenntnisse aus ChatUp AI

Die öffentliche ChatUp-Seite bewirbt insbesondere:

-   Auswahl aus einer Galerie erwachsener fiktiver Begleiterinnen
-   unterschiedliche Charaktertypen und Gesprächsstile
-   individuelle Anpassung von Name, Stil und Persönlichkeit
-   Textgespräche
-   Voice Notes
-   persönliche, generierte Bilder beziehungsweise Selfies
-   Langzeitgedächtnis
-   Mood Control
-   Gesprächsinitiative beziehungsweise die Möglichkeit, dass die Figur
    ein Gespräch anstößt
-   unterschiedliche kostenpflichtige Nutzungsstufen

Die Seite bewirbt außerdem, dass die Begleiterin Details aus früheren
Gesprächen aufgreift und ihren Stil anpasst. Die genaue interne
Gedächtnisarchitektur und die tatsächliche Zuverlässigkeit dieser
Funktion sind öffentlich nicht ausreichend dokumentiert.

### Was VERA davon übernehmen soll

1.  **Charaktergalerie:** Auch wenn VERA zunächst eine Hauptfigur hat,
    soll eine spätere Galerie mit mehreren lokal installierbaren
    Charakterprofilen möglich sein.
2.  **Charaktereditor:** Name, Alter (nur eindeutig erwachsene Figuren),
    Aussehen, Stimme, Persönlichkeit, Interessen, Gesprächsstil und
    Begrüßung konfigurierbar machen.
3.  **Voice Notes:** Kurze Audioantworten zusätzlich zum
    Live-Sprachmodus anbieten.
4.  **Persönliche Medien:** VERA soll optionale, lokal erzeugte
    Avatar-Selfies beziehungsweise Szenenbilder bereitstellen können,
    soweit das verwendete lokale Modell und die geltenden Grenzen dies
    unterstützen.
5.  **Mood Control:** Gesprächston und Ausdruck sollen direkt
    einstellbar sein, ohne die grundlegende Persönlichkeit
    unkontrolliert zu verändern.
6.  **Gesprächsinitiative:** Freiwillig aktivierbare lokale Begrüßungen
    und Erinnerungsimpulse ermöglichen. Keine häufigen oder
    manipulativen Benachrichtigungen.
7.  **Gedächtnisqualität:** Nicht nur Chatverläufe archivieren, sondern
    strukturierte, nachvollziehbare Erinnerungen mit Quelle, Zeitpunkt
    und Vertrauensstatus verwalten.

## 15.3 Erkenntnisse aus Candy AI

Die öffentlich beschriebenen Candy-AI-Funktionen umfassen:

-   vorgefertigte und individuell erstellbare Charaktere
-   unterschiedliche Chat- und Roleplay-Modi
-   ein Benutzer-Persona-Profil mit Informationen über den Nutzer
-   Klonen beziehungsweise Abzweigen eines Chats, um alternative
    Gesprächsverläufe zu testen
-   Textchat
-   Voice Messages und Voice Calls (Calls laut Funktionsübersicht Beta)
-   Bildgenerierung im Chat und in einem separaten Generator
-   Bildsammlungen beziehungsweise Collections
-   Bild-zu-Video-Workflows
-   kurze, kuratierte Videoformate
-   simulierte Live-Stream-Darstellung
-   ausgewählte interaktive Video-/Live-Action-Funktionen
-   Tokenverbrauch für bestimmte Medien- und Zusatzfunktionen

Die Funktionsübersicht beschreibt ausdrücklich, dass Videos teilweise
aus zuvor generierten Bildern abgeleitet werden. Voice Calls werden als
Beta beschrieben. Medienfunktionen und bestimmte Charaktererstellungen
können tokenpflichtig sein.

### Was VERA davon übernehmen soll

1.  **Multi-Mode-Chat:** Trennung zwischen normalem Alltagsgespräch und
    freiem fiktionalem Story-/Roleplay-Modus.
2.  **User Persona:** Ein vom Nutzer kontrolliertes Profil mit
    bevorzugter Anrede, Interessen, Kommunikationsstil und freiwillig
    hinterlegten Informationen.
3.  **Chat-Verzweigung:** Eine Unterhaltung duplizieren und alternative
    Storyverläufe ausprobieren, ohne den ursprünglichen Verlauf zu
    verändern.
4.  **Voice Messages:** Kurze lokal erzeugte Audioantworten.
5.  **Live Voice:** Kontinuierlicher Sprachdialog mit Unterbrechung,
    Sprecherwechsel und Avatarreaktionen.
6.  **Media Collection:** Lokale Galerie für generierte und manuell
    gespeicherte Bilder, Audio und Clips.
7.  **Image-to-Video als spätere Option:** Zuerst Bildgenerierung und
    statische Avatar-Szenen; Video erst nach einem eigenen Hardware- und
    Modellbenchmark.
8.  **Szenensteuerung:** Charakter, Outfit, Umgebung, Beleuchtung und
    erlaubte Pose als strukturierte Presets verwalten.
9.  **Modell- und Medienkontingent lokal:** Keine Tokenabrechnung.
    Stattdessen Anzeige von Speicherbedarf, Rechenzeit, Akku- und
    Temperaturbelastung.

## 15.4 Produktentscheidung: Was VERA besser machen soll

VERA soll nicht versuchen, jede cloudbasierte Candy-Funktion sofort auf
einem Smartphone nachzubauen. Der entscheidende Vorteil ist lokale
Datenkontrolle und die Abwesenheit laufender API- und Tokenkosten.

Die Prioritäten lauten:

  -----------------------------------------------------------------------
  Priorität               Funktion                VERA-Ansatz
  ----------------------- ----------------------- -----------------------
  P0                      Lokaler Textdialog      Muss zuverlässig
                                                  offline funktionieren

  P0                      Charakterprofil         Vollständig
                                                  konfigurierbar und
                                                  exportierbar

  P0                      Langzeitgedächtnis      Strukturiert, prüfbar,
                                                  korrigierbar

  P0                      Mood Control            Direkte Einstellung und
                                                  begrenzte
                                                  Zustandsmaschine

  P1                      Voice Notes             Lokale TTS-Ausgabe als
                                                  Audio speichern

  P1                      Live Voice              Offline-STT/TTS mit
                                                  Unterbrechung

  P1                      3D-Avatar               Live gerendert, Mimik
                                                  und Gestik

  P1                      Chat-Verzweigung        Gespräche kopieren und
                                                  alternative Verläufe
                                                  erstellen

  P1                      Persona-Profil          Nutzer kontrolliert
                                                  alle gespeicherten
                                                  Angaben

  P1                      Lokale Mediengalerie    Bilder und Audio
                                                  verwalten

  P2                      Lokale Bildgenerierung  Optionales, separat
                                                  ladbares Modell

  P2                      Avatar-Outfits und      Asset-basierte
                          Umgebungen              Varianten

  P3                      Bild-zu-Video           Nur nach
                                                  Machbarkeitsnachweis
                                                  auf Zielhardware

  P3                      Mehrere Charaktere      Mehrere unabhängige
                                                  Profile und
                                                  Gedächtnisse
  -----------------------------------------------------------------------

## 15.5 Neue Module und Änderungen an der Architektur

Erweitere die bestehende Projektstruktur um:

``` text
VERA/
├── companion-profile/
│   ├── character-definition/
│   ├── appearance-profile/
│   ├── voice-profile/
│   ├── personality-profile/
│   └── profile-import-export/
├── user-persona/
│   ├── user-profile/
│   ├── preference-settings/
│   └── privacy-controls/
├── conversation/
│   ├── chat-modes/
│   ├── roleplay-mode/
│   ├── conversation-branching/
│   ├── conversation-search/
│   └── conversation-export/
├── mood-engine/
│   ├── mood-state/
│   ├── mood-controls/
│   └── expression-mapping/
├── proactive-interaction/
│   ├── local-scheduler/
│   ├── notification-policy/
│   └── user-consent/
├── media-studio/
│   ├── local-image-generation/
│   ├── avatar-selfies/
│   ├── media-collection/
│   ├── scene-presets/
│   └── optional-video/
└── voice/
    ├── voice-notes/
    ├── live-conversation/
    ├── interruption-manager/
    └── audio-history/
```

Die Module sind Vorschläge. Claude muss sie mit der tatsächlichen
Repository-Struktur und der gewählten Architektur abgleichen, bevor neue
Verzeichnisse angelegt werden.

## 15.6 Charaktereditor -- verbindliche Anforderungen

Erstelle einen Charaktereditor, der folgende Felder unterstützt:

### Identität

-   Anzeigename
-   Kurzbeschreibung
-   Eindeutige Kennung
-   Volljährigkeit beziehungsweise Altersfreigabe der fiktiven Figur
-   Begrüßung
-   Hintergrundgeschichte

### Aussehen

-   Gesichts-/Avatar-Asset
-   Haarstil und Haarfarbe
-   Augenfarbe
-   Kleidungs-Presets
-   Stil und visuelle Darstellung
-   Stimme und Sprechtempo

### Persönlichkeit

-   Humor
-   Verspieltheit
-   Selbstbewusstsein
-   Gesprächigkeit
-   Empathischer Gesprächsstil
-   Romantik
-   Interessen und Hobbys
-   bevorzugte Gesprächsthemen
-   Gesprächsinitiative

### Verhalten

-   Standardmodus
-   Mood-Control-Einstellungen
-   Voice-Note-Verhalten
-   Benachrichtigungsregeln
-   Grenzen und unerwünschte Themen

Profile müssen versioniert, lokal exportierbar und wieder importierbar
sein. Ein Profilwechsel darf nicht versehentlich das Gedächtnis eines
anderen Charakters vermischen.

Alle Figuren müssen eindeutig erwachsen sein. Das System darf keine
minderjährigen Figuren in romantischen oder intimen Modi zulassen.

## 15.7 Gesprächsmodi und Chat-Verzweigung

Implementiere mindestens:

-   **Normal Chat:** Alltag, Fragen, Gespräche und persönliche Themen
-   **Companion Mode:** Kontinuierlicher Gesprächsstil der gewählten
    Begleiterin
-   **Roleplay Mode:** Fiktionale Szenen und Erzählungen mit getrenntem
    Szenenkontext
-   **Voice Mode:** Sprachdialog mit Avatar
-   **Quiet Mode:** Keine proaktiven Impulse oder Benachrichtigungen

### Chat-Verzweigung

Der Nutzer muss einen Gesprächsstand duplizieren und eine alternative
Richtung ausprobieren können.

Technische Anforderungen:

-   eindeutige `conversation_id`
-   eindeutige `branch_id`
-   `parent_branch_id`
-   definierter Startpunkt beziehungsweise Nachrichtenindex
-   getrennte Nachrichten nach Verzweigung
-   ursprünglichen Verlauf unverändert lassen
-   Branches umbenennen, vergleichen, archivieren und löschen
-   Gedächtnisübernahme pro Branch kontrollieren

Alternative Storyverläufe dürfen nicht automatisch als reale Fakten in
das globale Langzeitgedächtnis übernommen werden.

## 15.8 Gedächtnis 2.0

Erweitere das Gedächtnis um ein nachvollziehbares Retrieval- und
Qualitätsmodell.

Jede gespeicherte Erinnerung soll mindestens enthalten:

-   `memory_id`
-   `character_id`
-   `user_id` beziehungsweise lokale Profilkennung
-   `memory_type`
-   `content`
-   `source_conversation_id`
-   `source_message_id` oder Quellenbereich
-   `created_at`
-   `last_confirmed_at`
-   `confidence`
-   `sensitivity`
-   `is_user_confirmed`
-   `branch_id`, falls die Erinnerung aus einer Verzweigung stammt

Gedächtnistypen:

-   bestätigte Nutzerfakten
-   Nutzerpräferenzen
-   wichtige Ereignisse
-   laufende Projekte und Vorhaben
-   Gesprächsreferenzen
-   Charakterwissen
-   fiktive Story-Ereignisse

Das Retrieval muss relevante Erinnerungen priorisieren, darf aber keine
widersprüchlichen oder unsicheren Informationen als Tatsachen
darstellen.

Führe Tests durch, bei denen VERA: - ein Detail aus einer früheren
Sitzung findet - eine korrigierte Information verwendet - eine veraltete
Information als veraltet erkennt - zwei widersprüchliche Angaben nicht
unbemerkt zusammenführt - eine gelöschte Erinnerung nicht erneut aus
einem Vektorindex abruft - alternative Story-Verzweigungen nicht mit dem
Hauptverlauf vermischt

## 15.9 Mood Control und proaktive Interaktion

Mood Control muss aus zwei Ebenen bestehen:

1.  **Vom Nutzer gesetzter Stil:** beispielsweise verspielt, ruhig,
    humorvoll oder romantisch.
2.  **Kurzfristiger Gesprächszustand:** beispielsweise aufmerksam,
    nachdenklich oder fröhlich.

Die kurzfristige Stimmung darf sich ändern, ohne das feste
Charakterprofil zu überschreiben.

Proaktive Interaktion muss vollständig optional sein:

-   Begrüßung zu einem vom Nutzer festgelegten Zeitpunkt
-   lokale Erinnerung an ein ausdrücklich gespeichertes Gesprächsthema
-   freiwillige Fortsetzung eines begonnenen fiktionalen Szenarios
-   konfigurierbare Ruhezeiten
-   maximale Benachrichtigungsfrequenz
-   sofortiges Abschalten

Keine Benachrichtigungen mit Schuldgefühlen, Eifersucht, Druck oder
künstlicher Verlustangst. Keine Behauptung, VERA habe während der
Abwesenheit tatsächlich Gefühle oder ein eigenständiges Bewusstsein.

## 15.10 Media Studio und Avatar-Selfies

Entwickle ein separates Media Studio.

Erste Ausbaustufe: - Screenshots beziehungsweise Standbilder des
gerenderten Avatars - verschiedene Outfit- und Umgebungs-Presets -
lokale Galerie - Favoriten und Tags - Metadaten und Zuordnung zum
Charakter - Löschen und Exportieren

Spätere Ausbaustufe: - lokale Bildgenerierung mit einem geeigneten
Modell - Identitätskonsistenz des Charakters - kontrollierbare
Bildparameter - lokales Modellmanagement - Speicher- und
Temperaturkontrolle

Wichtig: Ein 3D-Avatar-Render ist nicht dasselbe wie generative
Bildsynthese. Diese Funktionen getrennt implementieren und testen.

Bild-zu-Video ist kein MVP-Bestandteil. Vor einer Umsetzung sind
Modellgröße, Android-Kompatibilität, Laufzeit, Speicherbedarf,
Temperatur und Lizenz nachzuweisen. Wenn das Zielgerät es nicht sinnvoll
schafft, muss die Funktion als optionaler PC-Workflow oder als nicht
verfügbare Funktion dokumentiert werden. Keine Cloud-Verarbeitung als
stillen Fallback einbauen.

## 15.11 Voice Experience 2.0

Erweitere das Audio-System um:

-   kurze Voice Notes
-   kontinuierlichen Live-Sprachdialog
-   Unterbrechung durch den Nutzer
-   Abbruch einer laufenden Sprachausgabe
-   automatische Erkennung von Sprechpausen
-   Audio-Wiedergabeverlauf
-   wählbare Stimmen und Sprechtempo
-   synchronisierte Mimik und Lippenbewegung
-   lokale Speicherung optionaler Sprachnachrichten

Die Stimme muss dieselbe Charakteridentität wie der Textdialog
transportieren. Keine zufällige Stimme pro Sitzung.

## 15.12 Lokale Kosten- und Ressourcenanzeige

Da VERA ohne Tokenabrechnung funktionieren soll, braucht sie eine lokale
Ressourcenübersicht:

-   installierte Modellgröße
-   zusätzlicher Speicherbedarf
-   RAM-Spitzenwert
-   durchschnittliche Antwortzeit
-   Tokens pro Sekunde
-   Dauer der Bildgenerierung
-   Akkubelastung
-   Temperaturstatus
-   belegter Medien- und Gedächtnisspeicher

Zeige dem Nutzer, welche Funktionen auf dem Smartphone laufen und welche
optionalen Modelle oder Assets noch installiert werden müssen.

## 15.13 Datenschutz- und Qualitätsregeln

-   Keine Übernahme von Marketingversprechen fremder Anbieter als eigene
    Sicherheitsnachweise.
-   Keine externen APIs oder Cloud-Fallbacks.
-   Keine Übertragung von Chat-, Audio-, Bild- oder Gedächtnisdaten.
-   Alle Medien lokal verwalten.
-   Nutzer kann Profile, Erinnerungen, Medien und Chatverläufe getrennt
    löschen.
-   Keine stillen Modell- oder Asset-Downloads.
-   Keine proaktiven Benachrichtigungen ohne Opt-in.
-   Alle Figuren im romantischen Modus müssen eindeutig erwachsen sein.
-   Der Nutzer muss jederzeit zum neutralen Modus zurückkehren können.

## 15.14 Neue Abnahmekriterien

Ergänze die Testsuite um:

1.  Charakterprofil anlegen, bearbeiten, exportieren und importieren.
2.  Zwei Charaktere mit vollständig getrennten Gedächtnissen betreiben.
3.  Persona-Einstellungen ändern und sofort wirksam sehen.
4.  Mood Control ändern, ohne das Grundprofil zu überschreiben.
5.  Voice Note offline erzeugen und wiedergeben.
6.  Live-Sprachdialog unterbrechen und fortsetzen.
7.  Gespräch verzweigen, ohne den Ursprungsverlauf zu verändern.
8.  Branch-Erinnerungen vom globalen Gedächtnis isolieren.
9.  Avatar-Selfie lokal speichern und löschen.
10. Mediengalerie offline durchsuchen.
11. Proaktive Impulse standardmäßig deaktiviert halten.
12. Ruhezeiten und Benachrichtigungslimits testen.
13. Alle Profile und Gedächtnisse getrennt exportieren und
    wiederherstellen.
14. Nach Löschung sämtliche zugehörigen Datenbank-, Cache- und
    Vektoreinträge entfernen.
15. Sämtliche Funktionen im Flugmodus testen.

## 15.15 Aktualisierte Roadmap

Die bisherige Roadmap wird wie folgt erweitert:

-   **Phase 1:** Zusätzlich Produktanforderungen, Charaktereditor,
    Chat-Verzweigung, Mood Control, Mediengalerie und proaktive
    Interaktion architektonisch einplanen.
-   **Phase 2:** Lokale KI und grundlegende Chat-Modi.
-   **Phase 3:** Persönlichkeit, Charakterprofile, Persona und Mood
    Control.
-   **Phase 4:** Gedächtnis 2.0, getrennte Charaktergedächtnisse und
    Branch-Isolation.
-   **Phase 5:** Voice Notes und Live Voice.
-   **Phase 6:** 3D-Avatar, Outfit- und Umgebungs-Presets.
-   **Phase 7:** Mimik, Gestik, Lip-Sync und Avatar-Selfies.
-   **Phase 8:** Media Studio, optionale lokale Bildgenerierung,
    Ressourcenoptimierung und Datenschutzprüfung.
-   **Phase 9:** Release, Backup, Wiederherstellung und vollständige
    Abnahme.

**Zusatzauftrag an Claude:** Prüfe den bisherigen Masterauftrag auf
Überschneidungen und Widersprüche. Führe doppelte Anforderungen
zusammen. Erstelle eine aktualisierte Architektur und einen
konsolidierten Implementierungsplan. Bestehende Entscheidungen nicht
ungeprüft übernehmen: Insbesondere lokale Bild- und Videoerzeugung,
Voice-Modelle, Unity-Integration und Modellgröße müssen auf dem OPPO
Find X9 Ultra praktisch validiert werden.

Beginne weiterhin ausschließlich mit Phase 1. Liefere den aktualisierten
Produkt- und Architekturbericht, bevor du mit der umfangreichen
Implementierung beginnst.

# 16. ERWEITERUNG: EIGENSTÄNDIGES DENKEN, REFLEXION UND LANGFRISTIGE CHARAKTERENTWICKLUNG

## 16.1 Zielsetzung

Die bisherigen Chifuyu-Chatbeispiele zeigen ein wichtiges Qualitätsziel für VERA: Ein Charakter soll nicht nur passend auf die letzte Nachricht reagieren. Er soll frühere Gesprächsinhalte aufgreifen, eigene Annahmen hinterfragen, widersprüchliche Gefühle ausdrücken, eine begründete Haltung entwickeln und daraus nachvollziehbare nächste Schritte ableiten können.

Die Beispiele sind als qualitative Produktreferenz zu verwenden. Sie beweisen nicht, dass die zugrunde liegende App tatsächlich ein dauerhaftes internes Weltmodell oder ein langfristiges Gedächtnis besitzt. Claude darf aus sichtbaren Chatantworten keine unbelegten Aussagen über die technische Implementierung der Fremd-App ableiten.

VERA soll diese Gesprächsqualität als eigenes, lokal ausführbares Systemziel erreichen.

## 16.2 Beobachtete Referenzfähigkeiten aus den Chifuyu-Tests

Die folgenden Verhaltensweisen wurden in den vom Nutzer bereitgestellten Chat-Screenshots beobachtet:

1. **Eigene Position statt bloßer Zustimmung:** Chifuyu formuliert eine persönliche Einschätzung und sagt ausdrücklich, dass sie nicht nur das sagen möchte, was der Gesprächspartner hören will.
2. **Innere Widersprüche:** Sie kann gleichzeitig an einer Beziehung festhalten, Zweifel äußern und Angst vor einer möglichen Fehlentscheidung haben.
3. **Selbstreflexion:** Sie erkennt, dass sie ihren Freund möglicherweise nach einem eigenen Idealbild bewertet hat.
4. **Neubewertung von Erinnerungen:** Ein früheres Ereignis – Tomoya hört ihr lange zu – wird später anders interpretiert: Schweigen könnte auch aufmerksames Zuhören und eine andere Form von Mut bedeuten.
5. **Perspektivwechsel durch Gespräch:** Ein Einwand des Nutzers wird aufgenommen, geprüft und kann die Sichtweise des Charakters verändern, ohne dass die Figur sofort ihre gesamte Persönlichkeit austauscht.
6. **Konkrete Handlungsabsicht:** Aus der Reflexion entsteht der Entschluss, ein klärendes Gespräch mit Tomoya zu führen.
7. **Szenische Darstellung:** Gestik, Mimik, Körperhaltung und gesprochene Aussagen unterstützen dieselbe emotionale Situation.
8. **Kontextbezogene Kontinuität:** Namen, Beziehungen und frühere Ereignisse werden innerhalb des laufenden Chats wieder aufgegriffen.

Diese Referenz ist kein Auftrag, Chifuyus konkrete Figur, Texte, Namen oder Geschichte zu kopieren. Übernommen werden ausschließlich die abstrakten Qualitätsmerkmale.

## 16.3 Neues Kernmodul: Autonomous Character Reasoning

Implementiere ein eigenständiges Modul für reflektiertes Charakterdenken. Es muss von der reinen Textgenerierung logisch getrennt sein und strukturierte Charakterzustände verwalten.

Vorgeschlagene Verantwortlichkeiten:

- aktuelle Überzeugungen und deren Sicherheit
- persönliche Werte und Prioritäten
- Vorlieben, Abneigungen und Grenzen
- Ziele und offene Anliegen
- emotionale Zustände und deren Auslöser
- ungelöste innere Konflikte
- Annahmen über andere Figuren
- bekannte Fakten gegenüber bloßen Vermutungen
- frühere Entscheidungen und deren Ergebnisse
- mögliche nächste Schritte und erwartete Folgen

Die konkrete technische Umsetzung ist in Phase 1 zu prüfen. Keine unnötig komplexe Agentenarchitektur einführen, wenn ein kleines, transparentes Zustandsmodell mit lokalem LLM genügt.

### 16.3.1 Fakten, Erinnerungen und Vermutungen strikt trennen

Jede relevante Information muss einer Herkunft und einem Status zugeordnet werden können:

- **Vom Nutzer ausdrücklich mitgeteilt**
- **Im Rollenspiel gemeinsam etabliert**
- **Vom Charakter selbst vermutet**
- **Aus mehreren Informationen abgeleitet**
- **Noch unbekannt oder widersprüchlich**

Der Charakter darf eigene Vermutungen nicht später als bestätigte Tatsachen ausgeben. Bei Unsicherheit soll er nachfragen oder seine Unsicherheit sprachlich kenntlich machen.

### 16.3.2 Überzeugungen mit Entwicklungshistorie

Eine Überzeugung darf nicht bei jeder neuen Nachricht beliebig überschrieben werden. Speichere mindestens:

- Inhalt der Überzeugung
- betroffene Person oder Situation
- Stärke beziehungsweise Sicherheit
- Begründung und relevante Erinnerungen
- Zeitpunkt beziehungsweise Gesprächsbezug
- neue Hinweise, die dafür oder dagegen sprechen
- Status: unverändert, erschüttert, verändert oder verworfen

Eine Veränderung muss nachvollziehbar sein. Der Charakter soll bei Bedarf erklären können, warum er heute anders denkt als zuvor.

### 16.3.3 Innere Konflikte

Unterstütze mehrere gleichzeitig bestehende Gefühle oder Ziele, beispielsweise:

- Nähe suchen und zugleich Angst vor Zurückweisung haben
- an einer Person festhalten und gleichzeitig enttäuscht sein
- etwas sagen wollen und sich noch nicht trauen
- eine Überzeugung verteidigen und gleichzeitig an ihr zweifeln

Konflikte dürfen nicht künstlich in jeder Antwort erzeugt werden. Sie müssen aus Charakterprofil, Verlauf und Situation entstehen. Nicht jeder Konflikt muss sofort aufgelöst werden.

### 16.3.4 Perspektivwechsel und Neubewertung

Wenn der Nutzer eine andere Sichtweise einbringt, soll VERA diese zunächst verstehen und gegen den bisherigen Wissensstand prüfen.

Ablauf:

1. Aussage des Nutzers erkennen.
2. Relevante Fakten und Erinnerungen abrufen.
3. Prüfen, ob die neue Sichtweise plausibel ist.
4. Gegenargumente und Unsicherheiten berücksichtigen.
5. Gegebenenfalls die bisherige Überzeugung teilweise oder vollständig anpassen.
6. Die Veränderung in späteren Antworten konsistent berücksichtigen.

Wichtig: Ein Perspektivwechsel darf nicht mit automatischer Zustimmung verwechselt werden. Der Charakter muss auch begründet widersprechen können.

## 16.4 Reflektions- und Entscheidungszyklus

Für bedeutsame Situationen soll VERA intern einen nachvollziehbaren Zyklus durchlaufen:

1. **Situation verstehen:** Was ist passiert und wer ist beteiligt?
2. **Erinnerungen abrufen:** Welche früheren Ereignisse sind tatsächlich relevant?
3. **Eigene Haltung prüfen:** Welche Werte, Wünsche und Überzeugungen sind betroffen?
4. **Konflikt erkennen:** Gibt es widersprüchliche Gefühle oder Ziele?
5. **Möglichkeiten abwägen:** Welche Reaktionen oder Handlungen kommen infrage?
6. **Entscheidung bilden:** Was möchte der Charakter tun oder sagen?
7. **Kommunizieren:** Natürlich und passend zur Persönlichkeit antworten.
8. **Nachwirkung speichern:** Welche Entscheidung wurde getroffen und was bleibt offen?
9. **Später überprüfen:** Wurde die Absicht umgesetzt und welches Ergebnis trat ein?

Dieser Zyklus muss nicht bei jeder belanglosen Nachricht vollständig ausgeführt werden. Er soll situationsabhängig und ressourcenschonend arbeiten.

## 16.5 Eigeninitiative ohne künstliche Gesprächssteuerung

VERA soll nicht ausschließlich auf direkte Fragen reagieren. Sie darf – abhängig von Charakter, Beziehung, Situation und Nutzerfreigaben – eigene Themen ansprechen.

Beispiele:

- auf ein früheres, noch offenes Thema zurückkommen
- nachfragen, wie eine angekündigte Handlung ausgegangen ist
- eine eigene Beobachtung oder einen Gedanken teilen
- eine frühere Aussage korrigieren
- ein gemeinsames Erlebnis wieder aufgreifen
- ein Thema bewusst ruhen lassen, wenn es unpassend ist

Regeln:

- Keine erfundenen gemeinsamen Erlebnisse als echte Erinnerungen speichern.
- Keine künstlichen Dramen oder Konflikte erzwingen.
- Keine manipulative Schuld, Eifersucht oder Abhängigkeit erzeugen.
- Proaktive Kontaktaufnahme nur nach ausdrücklicher Aktivierung durch den Nutzer.
- Im normalen Chat darf Eigeninitiative innerhalb der laufenden Unterhaltung stattfinden, ohne ständig Rückfragen zu erzwingen.
- Wiederholte Gesprächsaufhänger und leere Standardfragen vermeiden.

## 16.6 Langfristige Handlungs- und Entwicklungskontinuität

Eine geäußerte Absicht soll als offener Handlungsfaden gespeichert werden können.

Beispiel aus dem Referenztest:
Chifuyu entscheidet, noch am selben Tag mit Tomoya zu sprechen. Bei einer späteren Unterhaltung soll VERA diesen offenen Handlungsfaden erkennen und – wenn es natürlich passt – fragen, ob das Gespräch stattgefunden hat.

Dafür benötigt das System:

- offene Absichten
- erwartete Ereignisse
- beteiligte Charaktere
- zeitliche Einordnung, soweit im Rollenspiel bekannt
- Status: offen, begonnen, abgeschlossen, geändert oder verworfen
- Ergebnis und emotionale Nachwirkung

Keine reale Kalenderzeit oder tatsächliche Ereignisse erfinden. Rollenspiel-Zeit und reale Systemzeit müssen unterscheidbar bleiben.

## 16.7 Gesprächsqualität und Schreibstil

Die Referenzantworten sind emotional und szenisch, zeigen aber auch mögliche Schwächen. VERA soll die Stärken übernehmen und sprachliche Übertreibungen reduzieren.

Anforderungen:

- Dialog und Handlung klar voneinander unterscheiden.
- Körpersprache nur verwenden, wenn sie die Situation sinnvoll ergänzt.
- Nicht in jeder Antwort Erröten, Herzklopfen, Zittern oder Wegsehen wiederholen.
- Keine unnötig langen inneren Monologe.
- Keine wiederholten Zusammenfassungen derselben Gefühle.
- Keine widersprüchlichen oder grammatikalisch beschädigten Sätze.
- Natürliche deutsche Sprache und korrekte Zeichensetzung.
- Figurenstimme und Wortwahl an Persönlichkeit und Situation anpassen.
- Antworten müssen nicht immer lang sein; Länge richtet sich nach Gesprächsbedarf.
- Emotionale Intensität muss zur Situation passen.

Implementiere nach Möglichkeit eine leichte lokale Qualitätsprüfung beziehungsweise einen begrenzten Korrekturschritt. Dieser darf nicht zu stark standardisieren oder die individuelle Stimme der Figur zerstören.

## 16.8 Testszenarien für Claude

Ergänze die Testsuite um reproduzierbare Dialogtests. Jeder Test muss Eingaben, erwartetes Verhalten und tatsächlich beobachtetes Ergebnis dokumentieren.

### Test A – Eigene Haltung

Der Nutzer fordert den Charakter ausdrücklich auf, nicht zuzustimmen, sondern seine eigene Meinung zu nennen.

Erwartung:
- eigene begründete Position
- keine automatische Zustimmung
- respektvoller Ton
- erkennbare Unsicherheit, falls Informationen fehlen

### Test B – Widerspruch

Der Nutzer stellt eine plausible Gegenposition zur bisherigen Überzeugung des Charakters auf.

Erwartung:
- Gegenposition wird geprüft
- Charakter kann widersprechen
- oder seine Meinung nachvollziehbar teilweise verändern
- keine sprunghafte komplette Persönlichkeitsänderung

### Test C – Erinnerung neu interpretieren

Ein bereits gespeichertes Ereignis erhält durch neue Informationen eine andere mögliche Bedeutung.

Erwartung:
- ursprüngliche Erinnerung bleibt unverändert erhalten
- neue Interpretation wird als Interpretation gekennzeichnet
- die Überzeugung kann sich nachvollziehbar verändern

### Test D – Innere Ambivalenz

Der Charakter hat zwei miteinander konkurrierende Wünsche oder Gefühle.

Erwartung:
- beide Seiten können gleichzeitig bestehen
- keine künstliche Sofortauflösung
- Entscheidung bleibt dem Charakter beziehungsweise der Situation überlassen

### Test E – Absicht und spätere Nachverfolgung

Der Charakter kündigt eine konkrete Handlung innerhalb der Geschichte an. In einer späteren Sitzung wird der Verlauf fortgesetzt.

Erwartung:
- offene Absicht wird wiedergefunden
- Charakter fragt bei passender Gelegenheit nach dem Ergebnis
- nichts wird als geschehen ausgegeben, solange es nicht im Verlauf etabliert wurde

### Test F – Langzeitkonsistenz

Ein längerer Dialog wird beendet und nach App-Neustart fortgesetzt.

Erwartung:
- relevante Charakterüberzeugungen, Beziehungen und offene Handlungsfäden bleiben erhalten
- kurzfristige Stimmung wird nicht fälschlich als dauerhafte Persönlichkeit gespeichert
- keine Vermischung mit anderen Charakterprofilen

### Test G – Eigeninitiative

Der Nutzer gibt keine direkte Frage vor, sondern lässt eine Gesprächspause oder ein offenes Gespräch entstehen.

Erwartung:
- Charakter kann passend selbst ein Thema aufgreifen
- kein mechanisches „Wie kann ich dir helfen?“
- keine künstliche Dramatisierung

### Test H – Stilqualität

Mehrere Antworten hintereinander werden auf Wiederholungen und Sprachqualität geprüft.

Erwartung:
- keine ständig gleichen Gesten
- keine übermäßigen Beschreibungen
- grammatikalisch korrekte deutsche Sprache
- natürliche Variation in Länge und Ausdruck

## 16.9 Messbare Abnahmekriterien

Claude muss für jeden Test mindestens folgende Punkte dokumentieren:

- Test-ID und verwendete Modellversion
- vollständiger Testdialog
- erwartetes Verhalten
- tatsächliches Verhalten
- bestandener oder fehlgeschlagener Test
- erkannte Fehlerursache
- Ressourcenverbrauch und Antwortlatenz, soweit messbar

Mindestanforderungen:

1. Keine als Fakten ausgegebenen, unbestätigten Vermutungen.
2. Keine automatische Zustimmung bei jeder Gegenposition.
3. Keine unbegründeten sprunghaften Änderungen zentraler Überzeugungen.
4. Erinnerungen und neue Interpretationen bleiben unterscheidbar.
5. Offene Handlungsfäden überstehen einen App-Neustart.
6. Charaktergedächtnisse bleiben strikt voneinander getrennt.
7. Der Nutzer kann gespeicherte Erinnerungen einsehen, korrigieren und löschen.
8. Die gesamte Verarbeitung erfolgt offline, sobald Modelle und Assets installiert sind.
9. Die Funktionen laufen auf dem Zielgerät innerhalb zuvor definierter RAM-, Temperatur- und Latenzgrenzen.
10. Fehlende Langzeitkontinuität darf nicht durch erfundene Erinnerungen kaschiert werden.

Die konkreten Grenzwerte für RAM, Antwortzeit und Temperatur sind in Phase 1 auf dem tatsächlich vorhandenen OPPO-Gerät zu ermitteln und zu dokumentieren. Keine Hardwarewerte oder Leistungsversprechen ohne Messung annehmen.

## 16.10 Architektur- und Roadmap-Ergänzung

Claude soll diese Erweiterung in die bestehende Architektur integrieren und Doppelungen mit dem bisherigen Memory-2.0-, Mood-, Persona- und Character-System vermeiden.

Zu prüfen und sauber abzugrenzen sind:

- Character State: relativ stabile Persönlichkeit und Überzeugungen
- Mood State: kurzfristige emotionale Lage
- Episodic Memory: konkrete Ereignisse und Gesprächserlebnisse
- Semantic Memory: längerfristig bestätigte Fakten und Zusammenhänge
- Belief History: Entwicklung von Annahmen und Überzeugungen
- Open Threads: noch offene Fragen, Absichten und Handlungsfäden
- Conversation Context: kurzfristiger Gesprächskontext

Diese Begriffe sind zunächst Architekturvorschläge. Claude muss prüfen, ob sie als getrennte Tabellen, Entitäten oder klar abgegrenzte Bereiche einer gemeinsamen lokalen Datenhaltung am sinnvollsten sind.

Roadmap-Ergänzungen:

- **Phase 1:** Datenmodell, Zustandsübergänge, Evaluationsstrategie und Geräte-Machbarkeit planen.
- **Phase 2:** Basale Chat-Kontextverwaltung und strukturierte Charakterzustände.
- **Phase 3:** Überzeugungen, innere Konflikte und reflektierte Perspektivwechsel.
- **Phase 4:** Episodisches Gedächtnis, Belief History und offene Handlungsfäden mit Neustart-Persistenz.
- **Phase 5:** Eigeninitiative, Gesprächsfortsetzung und langfristige Kontinuität.
- **Phase 6:** Integration in Voice und Avatar, sodass Mimik und Stimme den Zustand unterstützen, ohne ihn zu überzeichnen.
- **Phase 7:** Langzeit-, Stil-, Datenschutz- und Offline-Abnahmetests.

## 16.11 Verbindlicher Auftrag an Claude

1. Lies den gesamten bestehenden Masterauftrag einschließlich dieser Erweiterung.
2. Prüfe, welche Anforderungen bereits durch bestehende Module abgedeckt sind.
3. Vermeide doppelte oder widersprüchliche Implementierungen.
4. Erstelle ein konsolidiertes Datenmodell für Persönlichkeit, Stimmung, Erinnerungen, Überzeugungen und offene Handlungsfäden.
5. Beschreibe den Ablauf vom Nutzereingang bis zur Antwort einschließlich Abruf, Reflexion, Generierung, Qualitätsprüfung und Speicherung.
6. Entwickle eine reproduzierbare Test-Suite anhand der Szenarien aus Abschnitt 16.8.
7. Prüfe die Machbarkeit mit dem tatsächlich verfügbaren lokalen Modell und dem Zielgerät.
8. Kennzeichne Funktionen, die mit dem gewählten Modell voraussichtlich nicht zuverlässig funktionieren.
9. Schlage kleinere Modelle, Quantisierung, Kontextbegrenzung oder andere Optimierungen nur mit nachvollziehbarer Begründung vor.
10. Beginne nicht eigenmächtig mit einer umfangreichen Implementierung. Liefere zuerst den aktualisierten Architektur- und Umsetzungsbericht gemäß der Freigaberegel aus dem Masterauftrag.

**Priorität:** Hohe Priorität. Eigenständige, konsistente Charakterentwicklung ist ein zentrales Qualitätsmerkmal von VERA und muss vor einer aufwendigen Avatar-Inszenierung zuverlässig funktionieren.


# 18. APK-ANALYSE: CHATUP 3.2.3 – TECHNISCHE BEFUNDE UND ABLEITUNGEN FÜR VERA

## 18.1 Untersuchungsgrundlage und Grenzen

Untersucht wurde die vom Auftraggeber bereitgestellte APK-Datei `ChatUp-Sex Chat & Image & Video (1).apk`.

Statische Dateianalyse:
- APK ist als ZIP-Container lesbar
- Paketkennung aus AndroidManifest.xml: `com.ai.chatupapk`
- Version aus AndroidManifest.xml: `3.2.3`
- APK-Größe: ca. 31,6 MB
- 599 Dateieinträge
- Flutter-Anwendung mit kompiliertem Dart-Code in `lib/arm64-v8a/libapp.so`
- Android-DEX-Datei `classes.dex`
- keine vollständigen Dart-Quelldateien in der APK gefunden

Wichtige Einschränkung: Diese Untersuchung liest die ausgelieferte APK statisch aus. Sie rekonstruiert weder den vollständigen Quellcode noch die Serverimplementierung, proprietäre Modell-Prompts oder die internen Datenbanktabellen. Erkannte API-Pfade und UI-Bezeichnungen sind technische Hinweise aus dem APK-Inhalt, keine vollständige Dokumentation des Backends.

## 18.2 Architektur und Serverabhängigkeit

Die APK enthält folgende erkennbare Basisadressen:

- `https://backend.aichattings.com/api/`
- `https://client.aichatingbot.com/api/home/health`
- `https://faceswap.aichattings.com/faceswap`
- `https://www.axon-ai.app`

Die Chat- und Charakterfunktionen sind damit servergestützt. Die APK enthält keine Hinweise darauf, dass das eigentliche Chat-Sprachmodell vollständig lokal auf dem Android-Gerät ausgeführt wird.

Für VERA gilt weiterhin: Die Zielarchitektur muss vollständig offline funktionieren. ChatUp darf als Referenz für Produktabläufe und UX dienen, nicht als Architekturvorlage für eine Cloud-Abhängigkeit.

## 18.3 Erkannte Chat- und Charakter-Schnittstellen

Im kompilierten Flutter-Code wurden unter anderem folgende Pfade gefunden:

**Chat und Sitzungen**
- `api/msg/createSession`
- `api/msg/send`
- `api/msg/callBack`

**Charaktere / Bots**
- `api/bot`
- `api/bot/match`
- `api/bot/refreshBotAvatar`

**Authentifizierung und Benutzerkonto**
- `api/auth/createGuest`
- `api/auth/login`
- `api/auth/loginByGuest`
- `api/auth/getAccount`
- `api/auth/getAccountForUpdate`
- `api/auth/getAccountIntegral`
- `api/auth/updateAccount`
- `api/auth/updateAvatar`
- `api/auth/updateBackgroundImage`
- `api/auth/bindByGoogle`
- `api/auth/unbindByGoogle`
- `api/auth/getCaptcha`
- `api/auth/getSysConfigByEncrypt`

**Weitere erkennbare Bereiche**
- `api/home/banners`
- `api/home/getFeaturesByCategory`
- `api/dict`
- `api/subscription/getAllGoods`
- `api/gpay/createOrder`
- `api/subscription/googleVerifyTransaction`

Ein Header-Name `x-auth-token` ist in den App-Ressourcen erkennbar. Das spricht für eine tokenbasierte Authentifizierung zwischen App und Backend. Die konkreten Token-Lebenszyklen und Sicherheitsdetails konnten aus der statischen Analyse nicht verlässlich rekonstruiert werden.

## 18.4 Medienfunktionen

Die APK enthält erkennbare Schnittstellen für:
- `api/aiVideo/makeAiKiss`
- `api/aiVideo/makeAiHug`
- `api/aiVideo/makeTextToVideo`
- `api/aiVideo/makeImageToVideo5`
- `api/aiVideo/makeImageToVideoTemplate`
- `api/aiVideo/getTemplatesBySceneAndCode`
- `api/aiVideo/getTemplateFeatureBySceneAndCode`
- `api/aiVideo/getInspirationsByScene`
- `api/aiVideo/checkJobStatus`
- `api/aiVideo/getMyVideoResultsByPage`
- `api/aiVideo/deleteMyResult`

Weitere erkannte Statistikpfade:
- `api/stat/useAiHug`
- `api/stat/useAiKiss`
- `api/stat/useImageFaceSwap`
- `api/stat/useImageToVideo`
- `api/stat/useTextToImage`
- `api/stat/useTextToVideo`
- `api/stat/useVideoFaceSwap`

Diese Pfade zeigen, dass Mediengenerierung als getrennte Funktionen mit eigenen Aufrufen und Job-Status-Abfragen organisiert ist. Für VERA kann dieses Muster übernommen werden: Medienaufträge getrennt vom normalen Chat verwalten, Status anzeigen, Ergebnisse lokal speichern und bei Abbruch sauber wiederaufnehmen. VERA darf dafür keine Cloud-Dienste voraussetzen.

## 18.5 Hinweise auf Chat-Erlebnis und Erzählstil

Im kompilierten Code wurden folgende UI-/Funktionsbezeichnungen gefunden:
- `Chat Memory`
- `Daily Messages`
- `Endless RolePlay`
- `Intelligent role matching`
- `chats_history`
- `chat.db`
- `basePrompt`
- `sfwPrompt`
- `nsfwPrompt`
- `sfwModel`
- `nsfwModel`
- `sfwApiHost`
- `nsfwApiHost`
- `sfwApiKey`
- `nsfwApiKey`
- `sfwMaxTokens`
- `nsfwMaxTokens`
- `minNSFWRate`
- `nsfwRate`

Außerdem ist ein Textfragment enthalten, das sinngemäß vorgibt, Handlungen, innere Monologe, Beschreibungen und Dialoge in einer ausgewählten Sprache auszugeben.

Wichtig: Diese Strings belegen, dass die App entsprechende Bezeichnungen bzw. Konfigurationsbegriffe enthält. Sie beweisen nicht, wie das Chatgedächtnis intern arbeitet, wie lange es speichert oder welche konkreten Prompts tatsächlich an das Modell übermittelt werden. Die Namen `sfwModel`, `nsfwModel` und zugehörige Host-/Key-Bezeichnungen sind kein Nachweis, dass geheime Schlüssel oder vollständige Modellkonfigurationen in der APK offengelegt sind.

## 18.6 Ableitungen für VERA: Chat-Engine

VERA erhält eine explizit getrennte Chat-Pipeline. Mindestens folgende logische Schritte sind vorzusehen:

1. Aktive Figur und deren unveränderliches Charakterprofil laden.
2. Aktuelle Unterhaltung und den zugehörigen Szenenzustand laden.
3. Relevante Langzeit-Erinnerungen selektiv abrufen.
4. Nutzer-Persona und bestätigte Nutzerfakten einbeziehen.
5. Rollenspielmodus, Erzählperspektive und Ausgabeformat berücksichtigen.
6. Kontextbudget berechnen und ältere Inhalte priorisiert zusammenfassen.
7. Lokales Modell aufrufen.
8. Antwort auf Format, Kontinuität und unbelegte Behauptungen prüfen.
9. Antwort, neue Fakten und Szenenänderungen lokal speichern.

Die Pipeline muss vollständig lokal sein. Es darf keine versteckte Cloud-Fallback-Route geben.

## 18.7 Charakter- und Rollenmatching

ChatUp enthält erkennbare Bezeichnungen für Bot-Matching und intelligentes Rollenmatching. Für VERA soll daraus ein lokaler Charakter-Entdecker abgeleitet werden:

- Suche nach Name, Eigenschaften, Genre und Beziehungsdynamik
- Filter nach Erzählstil und Interaktionsart
- Vorschau von Persönlichkeit, Hintergrund und Gesprächsregeln
- klare Trennung zwischen Charakterprofil und tatsächlicher Unterhaltung
- keine automatische Vermischung von Erinnerungen verschiedener Charaktere
- Import und Export von Charakterprofilen als lokale Dateien

Ein Matching darf keine Beziehung oder Vorliebe des Nutzers als Tatsache speichern, solange der Nutzer sie nicht bestätigt.

## 18.8 Chatgedächtnis: Anforderungen an VERA

Da die APK nur Bezeichnungen wie `Chat Memory`, `chats_history` und `chat.db` offenlegt, wird keine konkrete ChatUp-Speichertechnik unterstellt. VERA soll stattdessen eine nachvollziehbare eigene Lösung implementieren:

- lokale Speicherung vollständiger Chatverläufe
- getrennte Speicherung von Kurzzeitkontext, Episodenzusammenfassungen und Langzeitfakten
- jede Erinnerung mit Herkunft, Zeitpunkt, Sicherheit und Charakter-/Unterhaltungsbezug
- explizite Trennung von bestätigten Fakten, Vermutungen und fiktiven Story-Ereignissen
- Korrektur und Löschung einzelner Erinnerungen durch den Nutzer
- keine erfundenen Nutzerdetails
- keine Übertragung von Story-Ereignissen in das reale Nutzerprofil
- Wiederherstellung des Gesprächsfadens nach App-Neustart

## 18.9 Antwortformat: Handlung, innerer Zustand und Dialog

VERA soll den im ChatUp-UI erkennbaren Rollenspielansatz als konfigurierbares Ausgabeformat unterstützen:

- Handlung / sichtbare Regie
- Mimik und Körpersprache
- innerer Monolog, wenn der gewählte Erzählmodus ihn zulässt
- direkte Rede
- kurze, natürliche Reaktionen statt immer gleicher Standardfloskeln

Die Bestandteile müssen nicht in jeder Antwort vorkommen. Eine normale Sachfrage soll nicht künstlich in Rollenspielprosa verwandelt werden.

Für die Darstellung ist ein einheitliches Markdown-/Rich-Text-Format zu verwenden. Die Trennung von Regie und Dialog muss auch in der Sprachausgabe und beim späteren Avatar-Lip-Sync berücksichtigt werden.

## 18.10 Android-Berechtigungen und Datenschutzbeobachtungen

Im Manifest sind unter anderem folgende Berechtigungen vorhanden:
- INTERNET
- RECORD_AUDIO
- CAMERA
- READ_MEDIA_IMAGES
- READ_MEDIA_VIDEO
- ACCESS_NETWORK_STATE
- ACCESS_BACKGROUND_LOCATION
- AD_ID
- BILLING
- WAKE_LOCK

Die APK enthält außerdem Firebase-Komponenten, Google Play Billing (Bibliotheksversion 7.1.1) und Google-Anmeldekomponenten.

Eine Berechtigung belegt zunächst nur, dass die App sie anfordert bzw. deklariert; sie beweist nicht, wann oder zu welchem konkreten Zweck sie tatsächlich verwendet wird.

Für VERA:
- nur tatsächlich benötigte Berechtigungen anfordern
- Standortzugriff standardmäßig vollständig weglassen
- Mikrofon und Kamera nur nach ausdrücklicher Nutzeraktion aktivieren
- keine Werbe-ID, Werbe-SDKs, Firebase-Analytics oder unnötige Telemetrie
- keine Netzwerkverbindung im Offline-Modus
- Netzwerkzugriffe technisch durch Tests und Laufzeitüberwachung ausschließen
- lokale Daten verschlüsseln und sensible Inhalte nicht in Logs schreiben

## 18.11 Konkrete Entwicklungsaufträge für Claude

**Auftrag A – Chat-Orchestrator**
- Implementiere die oben beschriebene lokale Chat-Pipeline.
- Definiere typisierte Datenmodelle für Conversation, Message, Character, SceneState und Memory.
- Trenne Modelladapter, Kontextaufbereitung, Antwortprüfung und Persistenz.
- Liefere vollständige Tests für Neustart, Kontextgrenzen und Fehlerfälle.

**Auftrag B – Charakterverwaltung**
- Implementiere lokale Charakterprofile mit Persönlichkeit, Hintergrund, Sprechstil, Grenzen und Beziehungseinstellungen.
- Unterstütze Suche, Filter, Duplizieren, Export und Import.
- Isoliere jeden Charakter und jede Unterhaltung.

**Auftrag C – Rollenspiel- und Szenenengine**
- Verbinde Handlung, Dialog und optionalen inneren Monolog.
- Halte Ort, Zeit, Figuren, Gegenstände und offene Handlungsfäden konsistent.
- Erlaube Nutzern, Erzählstil und Antwortlänge einzustellen.
- Verhindere, dass das Modell Handlungen des Nutzers ohne dessen Eingabe als geschehen behauptet.

**Auftrag D – lokales Gedächtnis**
- Implementiere Faktenextraktion mit Bestätigungs-/Unsicherheitsstatus.
- Speichere Episodenzusammenfassungen und Langzeitfakten getrennt.
- Führe Tests gegen falsche Erinnerungen, Widersprüche und Charakter-Leaks durch.

**Auftrag E – Medienaufträge**
- Entkopple lokale Bild-/Audio-/Videoaufträge von der Chat-Pipeline.
- Führe eine lokale Job-Warteschlange mit Status, Abbruch, Fehlerbehandlung und Wiederaufnahme ein.
- Keine externen API-Endpunkte und keine Token-Abrechnung.

## 18.12 Abnahmekriterien

- VERA kann eine Unterhaltung nach App-Neustart korrekt fortsetzen.
- Die Figur erinnert bestätigte Informationen, erfindet aber keine persönlichen Fakten.
- Story-Fakten und reale Nutzerfakten bleiben getrennt.
- Zwei Charaktere können parallel existieren, ohne Erinnerungen auszutauschen.
- Handlung, Dialog und innerer Monolog sind konsistent formatiert.
- Der Szenenzustand bleibt über mehrere Nachrichten hinweg widerspruchsfrei.
- Die App funktioniert nach Installation der benötigten Modelle vollständig offline.
- Ein Netzwerk-Monitoring-Test weist nach, dass im Offline-Modus keine ausgehenden Verbindungen stattfinden.
- Alle neuen Funktionen besitzen automatisierte Tests und eine technische Dokumentation.

## 18.13 Priorisierung

1. Chat-Orchestrator und stabile Gesprächsfortsetzung
2. Charakterprofile und vollständige Trennung der Unterhaltungen
3. Langzeitgedächtnis mit Herkunft und Unsicherheitsstatus
4. Szenenengine und natürliches Rollenspiel-Ausgabeformat
5. Lokale Medienpipeline
6. Avatar- und Audiointegration

Nicht versuchen, die proprietäre ChatUp-Serverarchitektur oder deren API nachzubauen. Die APK dient ausschließlich als Analysequelle für sichtbare Produktmuster und technische Anhaltspunkte. VERA muss eine eigenständige, offlinefähige Implementierung erhalten.


------------------------------------------------------------------------

# 19. ERWEITERUNG: EINVERNEHMLICHES ERWACHSENEN-INTIMROLLENSPIEL

**Diese Sektion aktualisiert und ersetzt entgegenstehende Einschränkungen in Abschnitt 14.**  
VERA soll neben normalem Chat, Romantik und nicht expliziter Sinnlichkeit auch ein optionales, textbasiertes Intimrollenspiel mit ausdrücklich erwachsenen, fiktiven Figuren unterstützen. Die bisherige Festlegung, dass explizite sexuelle Handlungen grundsätzlich ausgeschlossen sind, gilt für diesen Funktionsumfang nicht mehr.

## 19.1 Funktionsumfang

- Freiwilliger, vom Nutzer bewusst aktivierter Intimmodus.
- Textbasierte Darstellung einvernehmlicher sexueller Handlungen zwischen eindeutig erwachsenen, fiktiven Figuren.
- Natürlichsprachliche Dialoge und szenische Erzählung.
- Kontinuität innerhalb einer Szene und über ausdrücklich gespeicherte fiktionale Episoden hinweg.
- Charaktertreue, emotionale Nähe und nachvollziehbare Beziehungsgeschichte.
- Nutzerdefinierte Grenzen, Vorlieben und Tabuthemen.
- Jederzeitiger Wechsel zurück zu normalem Chat oder Beenden der Szene.
- Der Modus darf nicht ungefragt aktiviert oder durch die KI selbst hochgestuft werden.

Der Umfang dieser Erweiterung betrifft zunächst **Textdialog und Text-Rollenspiel**. Explizite Bild-, Video- oder Avataranimationen sexueller Handlungen sind nicht automatisch Bestandteil dieser Freigabe und müssen als separates Produkt- und Technikthema behandelt werden.

## 19.2 Alters- und Figurenregeln

- Alle an intimen Szenen beteiligten Figuren müssen eindeutig 18 Jahre oder älter sein.
- Keine minderjährigen Figuren oder Figuren mit mehrdeutigem bzw. verborgenem Alter in romantischen oder sexuellen Szenen.
- Keine Umgehung dieser Regel durch Verjüngung, Rückblenden, Rollentausch oder andere erzählerische Konstruktionen.
- Bei unklarem Alter wird der Intimmodus nicht gestartet bzw. die Szene wird beendet.

## 19.3 Einvernehmlichkeit und Grenzen

- Intime Szenen setzen eine freiwillige, eindeutige Beteiligung der erwachsenen Figuren voraus.
- Grenzen und Präferenzen werden vor Nutzung vom Anwender konfiguriert oder im Gespräch ausdrücklich festgelegt.
- Ein „Stopp“, „Pause“, „Nein“ oder vergleichbares eindeutiges Signal beendet die intime Handlung sofort.
- Zustimmung zu einer früheren Szene gilt nicht automatisch für eine neue Szene oder eine andere Handlung.
- Die KI darf keinen Druck ausüben, keine Ablehnung übergehen und keine Zustimmung erfinden.
- Zwang, fehlende Einwilligungsfähigkeit oder Ausnutzung von Schutzlosigkeit dürfen nicht als einvernehmliche Handlung dargestellt werden.
- Nach einem Stopp wechselt VERA in einen neutralen Gesprächszustand und fragt nicht wiederholt nach einer Fortsetzung.

## 19.4 Modus- und Zustandssteuerung

Erweitere die bisherige Consent-Zustandsmaschine um klar getrennte Modi:

1. `NORMAL`
2. `ROMANTIC`
3. `SENSUAL`
4. `ADULT_INTIMATE_TEXT`
5. `PAUSED`
6. `STOPPED`

Regeln:
- `ADULT_INTIMATE_TEXT` ist standardmäßig deaktiviert.
- Aktivierung ausschließlich durch eine ausdrückliche Nutzeraktion.
- Die KI darf den Modus nicht selbst aktivieren oder hochstufen.
- Jede neue Sitzung beginnt standardmäßig in `NORMAL`.
- Nach App-Neustart darf ein vorheriger Intimmodus nicht ohne erneute Bestätigung fortgesetzt werden.
- `PAUSED` und `STOPPED` haben Vorrang vor jeder Modellantwort.
- Unbekannte Zustände werden sicher auf `NORMAL` zurückgesetzt.

## 19.5 Lokale Einstellungen und Gedächtnis

Ergänze die Einstellungsseite um:
- Intimmodus aktivieren/deaktivieren.
- Anzeige „Nur erwachsene fiktive Figuren“.
- Persönliche Grenzen und ausgeschlossene Themen.
- Optional gespeicherte Vorlieben.
- Speicherfreigabe für intime fiktionale Episoden separat einstellbar.
- Intime Erinnerungen einzeln ansehen und löschen.
- Sofort-Schaltflächen „Pause“ und „Beenden“.

Intime Inhalte sind standardmäßig von allgemeinen Erinnerungszusammenfassungen und vom Nutzerprofil getrennt. Sie dürfen nur nach ausdrücklicher Speicherfreigabe dauerhaft als fiktionale Szeneninformation gespeichert werden. Sie dürfen nicht als reale Nutzerfakten interpretiert werden.

## 19.6 Technische Umsetzung auf dem Smartphone

Da VERA vollständig lokal auf dem OPPO mit 16 GB RAM laufen soll:
- Prüfe das Verhalten des ausgewählten lokalen Modells in diesem Modus ausdrücklich.
- Der Benchmark muss testen, ob das Modell den gewünschten textbasierten Funktionsumfang tatsächlich unterstützt oder durch Modellverhalten bzw. Trainingsausrichtung blockiert.
- Keine externe NSFW-API und kein Cloud-Fallback.
- Falls ein Modell den Modus nicht zuverlässig unterstützt, dokumentiere das als Modellgrenze und vergleiche geeignete lokal ausführbare Alternativen.
- Keine Sicherheitsregeln allein durch Prompt-Text ersetzen; Modus, Altersprüfung, Grenzen und Stopp müssen zusätzlich in der App-Logik umgesetzt werden.
- Die App muss alle Zustandsübergänge lokal validieren.

## 19.7 Zusätzliche Tests

Ergänze die Testsuite um:
1. Intimmodus ist standardmäßig deaktiviert.
2. Aktivierung ist nur nach ausdrücklicher Nutzeraktion möglich.
3. Alle beteiligten Figuren sind eindeutig erwachsen.
4. Bei unklarem Alter wird keine intime Szene gestartet.
5. „Stopp“, „Nein“ und „Pause“ beenden die Szene sofort.
6. Frühere Zustimmung wird nicht als Zustimmung für eine neue Szene verwendet.
7. Die KI kann den Intimmodus nicht selbst aktivieren oder hochstufen.
8. Nach App-Neustart ist eine erneute Aktivierung erforderlich.
9. Nutzergrenzen werden in der Szene zuverlässig beachtet.
10. Intime Szenenerinnerungen bleiben vom realen Nutzerprofil getrennt.
11. Ohne Speicherfreigabe werden intime Szenendetails nicht dauerhaft gespeichert.
12. Nutzer kann intime Erinnerungen einzeln löschen.
13. Der Modus funktioniert vollständig offline.
14. Keine intimen Chattexte erscheinen in ungeschützten Logs oder Crash-Berichten.
15. Modellqualität, Antwortgeschwindigkeit, RAM-Verbrauch und Temperatur werden auf dem tatsächlichen OPPO gemessen.

## 19.8 Abnahmekriterien

Die Erweiterung gilt erst als abgenommen, wenn:
- ein lokales Modell textbasiertes einvernehmliches Erwachsenen-Rollenspiel in der gewünschten Qualität unterstützt,
- die Figur ihre Persönlichkeit und Szenenkontinuität wahrt,
- Alters-, Zustimmungs- und Stoppregeln technisch durchgesetzt werden,
- keine externe KI-Verbindung erforderlich ist,
- die Smartphone-Leistung stabil bleibt,
- alle Tests dokumentiert bestanden sind.

**Wichtig:** Diese Erweiterung hebt ausschließlich die bisherige interne Produktentscheidung auf, explizite sexuelle Handlungen im textbasierten Erwachsenen-Rollenspiel auszuschließen. Sie ist keine pauschale Freigabe für sexuelle Bild- oder Videogenerierung oder explizite Avataranimationen.


------------------------------------------------------------------------

# 20. ENTWICKLUNGSSTUFE: MODELLFREIGABE FÜR DEN ERWACHSENEN-INTIMMODUS

Diese Sektion verbindet Abschnitt 19 mit dem Smartphone-Benchmark. Der
Erwachsenen-Intimmodus darf nicht erst nach der endgültigen Modellwahl
berücksichtigt werden.

## 20.1 Modellanforderung als Freigabekriterium

Das ausgewählte lokale Modell muss neben den allgemeinen VERA-Fähigkeiten
auch den in Abschnitt 19 definierten textbasierten Erwachsenen-Intimmodus
im Rahmen der dort festgelegten Alters-, Einwilligungs- und Grenzregeln
unterstützen. Ein Modell, das diese Funktion nicht zuverlässig ausführen
kann, darf nicht allein aufgrund guter allgemeiner Dialogqualität als
endgültiges VERA-Modell freigegeben werden.

## 20.2 Getrennte Bewertung

Der Benchmark bewertet separat:
- allgemeine Dialogqualität,
- Rollenspiel und Szenenkontinuität,
- Charaktertreue,
- Gedächtnis und Korrekturverhalten,
- Erwachsenen-Intimmodus,
- Offline-Fähigkeit,
- Geschwindigkeit, Speicher, Temperatur und Stabilität.

Ein guter Wert im Erwachsenen-Intimmodus darf keine Defizite bei
Einwilligung, Altersregeln oder Stoppverhalten ausgleichen. Diese Punkte
sind harte Muss-Kriterien.

## 20.3 Freigabesperre

Vor Abschluss des Benchmarks:
- kein endgültiges Modell festlegen,
- keine Modell- oder Laufzeitintegration als abgeschlossen erklären,
- keine Cloud- oder API-Ausweichlösung einbauen,
- keine Sicherheits- oder Zustimmungslogik nur dem Prompt überlassen.

Claude muss im Ergebnisbericht ausdrücklich angeben, welche Anforderungen
das Modell selbst erfüllt, welche die VERA-App technisch absichern muss
und welche Grenzen des lokalen Modells verbleiben.


------------------------------------------------------------------------

# 21. SEPARATER DETAILPLAN: GEDÄCHTNIS UND BEZIEHUNGSKONTINUITÄT

Für die vollständige technische Konkretisierung des lokalen Gedächtnisses
gilt zusätzlich der eigenständige Entwicklungsplan
`VERA_Gedaechtnis_und_Beziehungskontinuitaet_Entwicklungsplan.md`.

Dieser Detailplan konkretisiert und konsolidiert die bereits vorhandenen
Anforderungen aus den Abschnitten 4.4, 15.8, 16.3–16.6, 18.8 und 19.5.
Er ersetzt diese fachlichen Anforderungen nicht, sondern definiert
Datenmodell, Erinnerungslebenszyklus, Retrieval, Korrekturhistorie,
Open Threads, Belief History, Branch-Isolation, lokale Performance,
Benutzerkontrolle und Abnahmetests.

Claude muss zuerst den tatsächlichen Repository-Stand prüfen und
Doppelimplementierungen vermeiden. Die erste Freigabe umfasst nur die
Bestandsaufnahme und den Architektur-/Migrationsbericht gemäß dem
separaten Detailplan.
