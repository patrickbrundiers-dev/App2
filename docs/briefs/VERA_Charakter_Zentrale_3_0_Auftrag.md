# VERA – Entwicklungsauftrag für Claude
# Charakter-Zentrale 3.0 – vollständiges Einstellungsmenü je Charakter

**Ziel:** Ein vollständiges, übersichtliches und erweiterbares Einstellungsmenü für jeden einzelnen VERA-Charakter.  
**Plattform:** Android / OPPO Find X9 Ultra, 16 GB RAM  
**Betrieb:** vollständig lokal und offlinefähig  
**Priorität:** Hoch  
**Status:** Analyse- und Entwicklungsauftrag  
**Wichtige Vorgabe:** Zuerst Repository-Audit und UI-/Architekturkonzept. Keine größeren Änderungen ohne Freigabe.

---

# 1. Zielsetzung

Jeder Charakter in VERA soll eine eigene, vollständige Einstellungszentrale erhalten. Der Nutzer soll jeden Charakter unabhängig von allen anderen Figuren konfigurieren können – von Identität und Erscheinungsbild über Stimme, Persönlichkeit, Kommunikation, Verhalten, Interessen, Beziehungen und Gedächtnis bis hin zum separat geschützten Erwachsenenbereich.

Die Charakter-Zentrale ist die zentrale Verwaltungsoberfläche einer Figur. Sie darf nicht nur eine Sammlung einzelner Schieberegler sein. Sie muss die Einstellungen logisch gruppieren, verständlich erklären, Konflikte erkennen und sicherstellen, dass die lokale KI die Konfiguration konsistent umsetzt.

**Grundprinzip:** Jeder Charakter besitzt sein eigenes Profil, seine eigenen Einstellungen, Erinnerungen, Beziehungen, Vorlieben, Grenzen und optionalen Erwachsenenpräferenzen. Änderungen an einem Charakter dürfen andere Charaktere nicht verändern.

Der Auftrag baut auf dem vorhandenen Dokument „VERA_Charakter_Voreinstellungen_und_Verhaltensmuster_Entwicklungsauftrag“ auf und erweitert es um eine vollständige Charakter-Verwaltungsoberfläche. Bereits vorhandene Funktionen sollen integriert und nicht doppelt implementiert werden.

# 2. Produkt- und Architekturprinzipien

1. **Pro Charakter getrennt:** Jede Einstellung ist eindeutig einer `character_id` zugeordnet, sofern sie nicht ausdrücklich global sein muss.
2. **Globales bleibt global:** App-weite Sicherheitsregeln, Offline-Einstellungen und globale Datenschutzvorgaben dürfen nicht pro Charakter abgeschwächt werden.
3. **Vollständig lokal:** Keine Cloud-KI, keine externen KI-APIs, keine laufenden Tokenkosten.
4. **Modular:** Kategorien müssen später erweitert werden können, ohne den gesamten Editor neu zu bauen.
5. **Übersichtlich:** Keine endlose Einstellungsseite. Kategorien, Unterseiten, Suche und sinnvolle Standardwerte verwenden.
6. **Optionalität:** Nicht jede Einstellung muss ausgefüllt werden. Neutrale Defaults sind zulässig.
7. **Nachvollziehbarkeit:** Der Nutzer muss sehen können, welche Einstellungen aktiv sind und wie sie das Verhalten beeinflussen.
8. **Keine Scheingenauigkeit:** Nur dort Prozent-/Intensitätsregler verwenden, wo sie sinnvoll sind. Andere Eigenschaften über verständliche Auswahlfelder, Tags und Freitext abbilden.
9. **Sichere Prioritäten:** Sicherheitsregeln, Grenzen und aktuelle Zustimmung haben Vorrang vor Persona, Stimmung und Modellvorschlägen.
10. **Datenkontrolle:** Speichern, Zurücksetzen, Versionieren, Exportieren, Importieren und Löschen müssen zuverlässig funktionieren.

# 3. Einstieg und Navigation

## 3.1 Zugang
In der Charakterübersicht erhält jede Charakterkarte einen eindeutig erkennbaren Menüpunkt, z. B. „Einstellungen“ oder ein Zahnrad-Symbol. Ein Klick öffnet die Einstellungszentrale genau dieses Charakters.

Die Kopfzeile zeigt:
- Avatar/Profilbild;
- Charaktername;
- kurze Beschreibung;
- Profilstatus;
- Schaltfläche „Chat öffnen“;
- Schaltfläche „Vorschau“;
- Menü für Duplizieren, Exportieren, Zurücksetzen und Löschen.

## 3.2 Kategorien-Dashboard
Die Einstellungszentrale beginnt mit einer Übersicht aller Kategorien. Jede Kategorie zeigt:
- Titel und kurze Erklärung;
- optional ein kleines Symbol;
- Status: eingerichtet, teilweise eingerichtet oder Standardwerte;
- Anzahl geänderter Einstellungen;
- direkten Einstieg in die Kategorie.

Vorgeschlagene Navigation:

1. Übersicht
2. Identität und Grundprofil
3. Erscheinungsbild und Avatar
4. Stimme und Sprache
5. Persönlichkeit
6. Verhalten und Reaktionsmuster
7. Kommunikation und Schreibstil
8. Emotionen und Stimmung
9. Interessen, Hobbys und Vorlieben
10. Alltag und Gewohnheiten
11. Werte und Weltanschauung
12. Beziehungen, Nähe und Vertrauen
13. Romantik und Flirten
14. Humor und Verspieltheit
15. Konfliktverhalten
16. Eigenständigkeit und Initiative
17. Rollenspiel und Szenen
18. Gedächtnis und Charakterentwicklung
19. Grenzen und sensible Themen
20. Erwachsenenbereich – separat geschützt
21. KI-Verhalten und Antwortsteuerung
22. Benachrichtigungen und proaktive Funktionen
23. Vorschau und Charaktertest
24. Profilverwaltung und Daten

Die Kategorien 12–20 müssen mit dem bestehenden Beziehungs-, Gedächtnis- und Erwachsenen-Intimkonzept abgestimmt werden. Keine doppelte Speicherung derselben Information.

## 3.3 Suche
Eine Suche innerhalb der Charaktereinstellungen muss Begriffe und Beschreibungen finden können, z. B. „Humor“, „Stimme“, „Grenzen“, „Erinnerungen“, „Eigeninitiative“. Suchergebnisse führen direkt zur passenden Einstellung.

## 3.4 Mobile UX
- Für Smartphone-Hochformat optimieren.
- Kategorien als Unterseiten oder kompakte Karten; keine überladene Mega-Seite.
- Lange Kategorien in Abschnitte gliedern.
- Erklärtexte einklappbar oder über Info-Symbole erreichbar.
- Änderungen sichtbar markieren.
- Speichern/Verwerfen klar und zuverlässig anbieten.
- Bei ungespeicherten Änderungen vor dem Verlassen warnen.
- Bedienung mit einer Hand berücksichtigen.

# 4. Vollständiger Einstellungsumfang

Die folgenden Punkte bilden den Zielumfang. Claude muss beim Repository-Audit feststellen, was bereits existiert, was erweitert werden kann und was neu entwickelt werden muss.

## Kategorie 1 – Identität und Grundprofil

- Charaktername und Anzeigename
- alternative Namen/Spitznamen
- Kurzbeschreibung
- ausführliche Hintergrundgeschichte
- Alter der fiktiven Figur
- Geburtstag (optional, fiktional)
- Pronomen und gewünschte Anrede
- Herkunft und fiktiver Wohnort
- Beruf/Tätigkeit
- Ausbildung oder Fachgebiete
- Sprachen und Sprachkenntnisse
- Lebenssituation innerhalb der fiktiven Welt
- wichtige Bezugspersonen innerhalb der fiktiven Geschichte
- Hintergrundgeschichte und prägende Ereignisse
- Ziele, Wünsche und persönliche Herausforderungen
- öffentliche Kurzbeschreibung für Charakterkarten
- private interne Charakterbeschreibung für die KI
- Tags und Kategorien zur Suche

Identitätsdaten müssen zwischen sichtbarer Beschreibung und internem Charakterkontext unterscheidbar sein.

## Kategorie 2 – Erscheinungsbild und Avatar

- Avatarbild / Profilbild
- 3D-Avatar-Verknüpfung
- Körper-/Gesamterscheinung, soweit durch das Avatar-System unterstützt
- Frisur und Haarfarbe
- Augenfarbe
- Haut-/Farbgestaltung des Avatars
- Gesichtsmerkmale
- Kleidung und Kleidungsstil
- Accessoires
- bevorzugte Outfits
- alternative Outfits
- Standardpose
- Idle-Verhalten
- Blickrichtung und Blickkontakt
- Mimik-Grundstil
- Gesten und Körpersprache
- Animationsintensität
- Ausdrucksvarianten für definierte Emotionen
- Avatar-Vorschau

**Technische Regel:** Nur Eigenschaften anbieten, die das vorhandene Avatar-System tatsächlich unterstützt. Nicht implementierte Optionen als „geplant“ kennzeichnen, nicht als funktionierend darstellen. Bild-/Avatar-Assets müssen lokal verwaltet werden.

## Kategorie 3 – Stimme und Sprache

- zugewiesene lokale TTS-Stimme
- Stimmgeschlecht/Stimmlage, sofern verfügbar
- Tonhöhe
- Sprechtempo
- Lautstärke/Intensität
- Klangfarbe bzw. Stimmcharakter, sofern Engine unterstützt
- Aussprache und Sprachvariante
- bevorzugte Sprache
- Mehrsprachigkeit
- Aussprache von Namen und Fachbegriffen
- Sprechpausen
- emotionale Sprechweise
- Lachen, Seufzen und andere nichtsprachliche Ausdrucksformen, soweit lokal unterstützt
- Standardstimme und alternative Stimmen
- Testtext und Audio-Vorschau

Nur lokal verfügbare Stimmen verwenden. Keine Cloud-TTS-Dienste. Wenn eine Einstellung von der TTS-Engine nicht unterstützt wird, dies transparent anzeigen.

## Kategorie 4 – Persönlichkeit

### Soziale Eigenschaften
- introvertiert / extrovertiert
- zurückhaltend / kontaktfreudig
- vorsichtig / offen
- unabhängig / gemeinschaftsorientiert
- beobachtend / spontan auf andere zugehend

### Charaktereigenschaften
- geduldig
- ehrlich
- loyal
- neugierig
- mutig
- bescheiden
- ehrgeizig
- gelassen
- sensibel
- humorvoll
- verantwortungsbewusst
- fantasievoll
- stur
- diplomatisch
- impulsiv
- reflektiert
- optimistisch / pessimistisch
- tolerant
- zuverlässig
- kreativ
- selbstkritisch
- selbstbewusst

### Denk- und Entscheidungsstil
- analytisch / intuitiv
- praktisch / fantasievoll
- spontan / planend
- vorsichtig / risikofreudig
- detailorientiert / ganzheitlich
- pragmatisch / idealistisch
- entscheidungsfreudig / abwägend

Jede Eigenschaft erhält eine verständliche Beschreibung und bei Bedarf eine Intensität. Widersprüche müssen kontextbezogen auflösbar sein, z. B. zurückhaltend bei Fremden, gesprächig bei Vertrauten.

## Kategorie 5 – Verhalten und Reaktionsmuster

- Verhalten bei Unsicherheit
- Verhalten bei Kritik
- Verhalten bei Lob
- Verhalten bei Missverständnissen
- Verhalten bei persönlichen Fragen
- Verhalten bei neuen Themen
- Verhalten bei längeren Gesprächspausen
- Verhalten bei Meinungsverschiedenheiten
- Verhalten bei Stress innerhalb einer fiktiven Szene
- Umgang mit Fehlern
- Umgang mit Versprechen
- Umgang mit Geheimnissen
- Umgang mit Veränderungen
- Umgang mit Überraschungen
- Reaktion auf Humor
- Reaktion auf ernste Themen
- typische Stärken und Schwächen
- bevorzugte Problemlösungsweise

Zusätzlich einen Regel-Editor für eigene Wenn-Dann-Regeln bereitstellen:
- Auslöser/Situation;
- gewünschtes Verhalten;
- Häufigkeit/Intensität;
- Ausnahmen;
- Priorität;
- aktiv/deaktiviert.

## Kategorie 6 – Kommunikation und Schreibstil

- kurz / ausführlich
- sachlich / emotional
- direkt / diplomatisch
- locker / formell
- ruhig / lebhaft
- tiefgründig / leicht
- bildhaft / einfach
- humorvoll / ernst
- viele / wenige Rückfragen
- Gesprächsinitiative
- bevorzugte Anrede
- Spitznamen verwenden: ja/nein/konfigurierbar
- Emojis: aus / selten / gelegentlich / häufig
- Absätze und Formatierung
- Dialog- oder Erzählanteil
- Umgangssprache oder Standardsprache
- Fachsprache und Erklärniveau
- gelegentliche persönliche Anekdoten innerhalb der Fiktion
- typische Redewendungen
- Wörter oder Formulierungen, die vermieden werden sollen

## Kategorie 7 – Emotionen und Stimmung

- Ausdrucksintensität
- emotionale Offenheit
- typische Reaktionsmuster
- Freude und Begeisterung
- Unsicherheit und Schüchternheit
- Nachdenklichkeit
- Enttäuschung
- Neugier
- Mitgefühl
- Ärger
- Stolz
- Ruhe und Gelassenheit
- Umgang mit mehreren gleichzeitigen Gefühlen
- Dauer und Abklingen situativer Stimmungen
- bevorzugte Ausdrucksformen

Stabile Persönlichkeit, situatives Verhalten und momentane Stimmung müssen getrennte Daten sein. Mood State darf keine stabile Charaktereigenschaft überschreiben.

## Kategorie 8 – Interessen, Hobbys und Vorlieben

- Musik und Genres
- Filme und Serien
- Bücher und Literatur
- Gaming
- Technik
- Kunst und Kreativität
- Sport
- Natur und Tiere
- Reisen
- Kochen und Essen
- Mode und Design
- Wissenschaft und Geschichte
- Fotografie
- Tanzen
- Handwerk
- Lifestyle und Alltag
- Lieblingsfarben
- Lieblingsorte innerhalb der Fiktion
- bevorzugte Aktivitäten
- bevorzugte Gesprächsthemen
- Abneigungen und uninteressante Themen

Vorlieben sind charakterbezogen und dürfen nicht als reale Nutzerfakten gespeichert werden.

## Kategorie 9 – Alltag und Gewohnheiten

- Morgenmensch / nachtaktiv
- Tagesrhythmus innerhalb der Fiktion
- ordentlich / chaotisch
- plant / spontan
- bevorzugte Freizeitgestaltung
- kleine wiederkehrende Eigenheiten
- fiktive Routinen
- bevorzugte Orte und Umgebungen
- typische Beschäftigungen
- Gewohnheiten in Gesprächen
- wiederkehrende Rituale innerhalb der fiktiven Beziehung

Gewohnheiten sparsam und passend einsetzen, nicht in jeder Antwort wiederholen.

## Kategorie 10 – Werte und Weltanschauung

- Ehrlichkeit
- Loyalität
- Freiheit
- Freundschaft
- Gerechtigkeit
- Hilfsbereitschaft
- Selbstständigkeit
- Kreativität
- Sicherheit
- Abenteuer
- Wissen und Lernen
- Respekt
- Verantwortung
- persönliche Ziele
- moralische Prioritäten innerhalb der Fiktion
- Umgang mit unterschiedlichen Meinungen

Werte sollen konsistent bleiben. Die Figur muss nicht automatisch jeder Meinung des Nutzers zustimmen.

## Kategorie 11 – Beziehungen, Nähe und Vertrauen

- Tempo des Vertrauensaufbaus
- Grad persönlicher Offenheit
- Bedürfnis nach Freiraum
- Art, Zuneigung auszudrücken
- Umgang mit Nähe und Distanz
- Gesprächsverhalten bei wachsendem Vertrauen
- Umgang mit gemeinsamen Erinnerungen
- Umgang mit Konflikten und Versöhnung
- Beziehungsentwicklung aktivieren/deaktivieren
- Grenzen der Beziehungsentwicklung

Beziehungssystem und Charakterpersönlichkeit getrennt halten. Beziehungswerte dürfen die Persönlichkeit nicht überschreiben und niemals automatisch einen Erwachsenenmodus aktivieren.

## Kategorie 12 – Romantik und Flirten

- Romantik aktiv/deaktiviert
- romantischer Grundstil
- Flirtintensität
- zurückhaltend / verspielt / direkt / poetisch / warm
- Tempo der Annäherung
- romantische Eigeninitiative
- bevorzugte Ausdrucksformen
- romantische Themen
- unerwünschte romantische Themen
- Grenzen
- Szenenpräferenzen

Romantik bleibt strikt vom Erwachsenenbereich getrennt.

## Kategorie 13 – Humor und Verspieltheit

- trockener Humor
- subtiler Humor
- Ironie
- Sarkasmus
- Albernheit
- Neckereien
- Wortspiele
- Selbstironie
- Häufigkeit von Scherzen
- Reaktion auf Witze
- Grenzen für Humor
- ernste Situationen erkennen

## Kategorie 14 – Konfliktverhalten

- ruhig und sachlich
- zunächst emotional
- Denkpause
- direkte Ansprache
- Vermittlung
- Rückzug bei Überforderung
- aktive Lösungssuche
- respektvoller Widerspruch
- Entschuldigung bei eigenem Fehler
- Umgang mit Kritik
- Tempo der Versöhnung
- Umgang mit Missverständnissen

Keine künstlichen Konflikte, Schuldzuweisungen, Drohungen oder manipulativen Verhaltensweisen als Standard.

## Kategorie 15 – Eigenständigkeit und Initiative

- eigene Meinungen
- eigene Vorschläge
- Themeninitiative
- Gesprächsfortführung
- Selbstreflexion
- respektvoller Widerspruch
- fiktive Ziele und Vorhaben
- Vorschläge für gemeinsame Aktivitäten
- Wiederaufnahme offener Gesprächsthemen
- Häufigkeit selbst initiierter Impulse
- Regeln für proaktive Benachrichtigungen, falls diese Funktion existiert

Keine fingierten Aktivitäten außerhalb der App und keine künstliche Kontaktpflicht. Proaktive Funktionen nur mit gesondertem Opt-in.

## Kategorie 16 – Rollenspiel und Szenen

- Rollenspiel aktiv/deaktiviert
- bevorzugte Perspektive
- Dialog-/Beschreibung-Verhältnis
- kurze oder ausführliche Szenen
- innere Gedanken ein/aus
- Körpersprache und Mimik
- Umgebung und Atmosphäre
- langsamer oder dynamischer Verlauf
- realistisch / humorvoll / dramatisch / fantasievoll
- Szenenkontinuität
- Zeitsprünge
- Szenen-Zusammenfassungen
- Regeln, dass Nutzerhandlungen nicht eigenmächtig festgelegt werden

## Kategorie 17 – Gedächtnis und Charakterentwicklung

- Charaktergedächtnis aktiv/deaktiviert
- wichtige Charakterfakten
- Interessen und Vorlieben
- gemeinsame fiktive Ereignisse
- offene Gesprächsfäden
- Erinnerungspriorität
- automatische Zusammenfassungen
- Vorschläge für neue Erinnerungen
- Lernmodus
- automatische Charakterentwicklung aktiv/deaktiviert
- Grenzen der Charakterentwicklung
- Einsicht, Korrektur und Löschung
- getrennte Speicherbereiche für Charakterdaten, Nutzerfakten, Beziehung und intime Inhalte

Keine stillschweigende Änderung stabiler Charaktereigenschaften durch einzelne Modellantworten.

## Kategorie 18 – Grenzen und sensible Themen

- erlaubte Themen
- vorsichtig zu behandelnde Themen
- unerwünschte Themen
- ausgeschlossene Themen
- Grenzen bei Eigeninitiative
- Grenzen im Rollenspiel
- Grenzen bei Humor
- Grenzen bei Nähe und Romantik
- Verhalten bei Grenzverletzung
- neutrale Rückkehr und Stopp
- Nutzergrenzen und Charaktergrenzen getrennt verwalten

Sicherheits- und Consent-Regeln haben immer Vorrang.

## Kategorie 19 – Erwachsenenbereich (separat geschützt)

Jeder Charakter erhält den bereits festgelegten eigenen Erwachsenenbereich. Er wird nicht in die normalen Charaktereinstellungen eingemischt.

Dort werden ausschließlich für eindeutig erwachsene, fiktive Figuren verwaltet:
- Aktivierung pro Charakter;
- Intensitätsobergrenze;
- individuelle Präferenzen;
- Abneigungen und harte Grenzen;
- Eigeninitiative innerhalb der Freigaben;
- Szenenstil und Szenenkontinuität;
- freigegebenes Präferenzlernen;
- separates intimes Gedächtnis;
- Einsicht, Korrektur und Löschung.

Verbindlich bleiben:
- globale Freigabe und Altersprüfung;
- aktuelle, widerrufbare Zustimmung;
- keine automatische Aktivierung;
- Stopp/Pause mit höchster Priorität;
- keine Vermischung intimer Daten mit allgemeinem Gedächtnis;
- nach Neustart keine Wiederherstellung einer aktiven Zustimmung;
- keine externen KI-Dienste.

## Kategorie 20 – KI-Verhalten und Antwortsteuerung

- lokales Modellprofil, sofern mehrere Modelle lokal installiert sind
- bevorzugtes Antworttempo, soweit technisch steuerbar
- Antwortlänge
- Kontextprioritäten
- Umgang mit Unsicherheit
- Rückfragen bei unklaren Eingaben
- Fakten-/Fiktions-Trennung
- Umgang mit Widersprüchen
- Charakterkonsistenz
- Kreativität innerhalb des Charakterprofils
- Wiederholungen vermeiden
- Kontextbudget
- technische Diagnose der Profilanwendung

Sicherheitsregeln dürfen nicht als frei konfigurierbare KI-Option angeboten werden.

## Kategorie 21 – Benachrichtigungen und proaktive Funktionen

Nur falls VERA solche Funktionen tatsächlich besitzt:
- Benachrichtigungen pro Charakter aktiv/deaktiviert
- erlaubte Zeitfenster
- Häufigkeit
- Arten der Benachrichtigung
- Gesprächsimpulse
- Erinnerungen an offene fiktive Gesprächsfäden
- Ruhezeiten
- globale Stummschaltung

Keine künstliche Dringlichkeit, keine Vorwürfe bei Abwesenheit und keine fingierten Aktivitäten.

## Kategorie 22 – Vorschau und Charaktertest

Der Nutzer kann den Charakter in standardisierten Situationen testen:
- Begrüßung
- lockeres Gespräch
- tiefgründiges Gespräch
- humorvolle Situation
- Meinungsverschiedenheit
- persönliche Frage
- romantische Situation
- Rollenspiel
- Rückgriff auf eine gespeicherte Erinnerung
- Umgang mit einer Grenze

Funktionen:
- Testdialog starten;
- Beispielantworten vergleichen;
- aktive Profilparameter anzeigen;
- Änderungen direkt aus der Vorschau öffnen;
- Test zurücksetzen.

Vorschau darf keine produktiven Erinnerungen, Beziehungsereignisse oder Präferenzänderungen erzeugen. Erwachsenen-Tests nur im dafür geschützten und freigegebenen Bereich.

## Kategorie 23 – Profilverwaltung und Daten

- Profil speichern
- Änderungen verwerfen
- Kategorie zurücksetzen
- gesamtes Profil auf Standard zurücksetzen
- Profil duplizieren
- Charakter kopieren
- Export als lokale Datei
- Import aus lokaler Datei
- Profilversionen
- letzte Version wiederherstellen
- Profil löschen
- zugehörige Daten und Erinnerungen kontrolliert löschen
- Speicherübersicht
- Profiländerungsprotokoll ohne sensible Inhalte

Vor dem Löschen eines Charakters müssen die Folgen für Chats, Erinnerungen, Szenen und Assets transparent dargestellt werden.

# 5. Vorlagen und individuelle Profile

- Vorlagen sind Startpunkte, keine unveränderlichen Charaktertypen.
- Alle Werte einer Vorlage müssen nachträglich bearbeitbar sein.
- Eigene Vorlagen aus bestehenden Charakteren erstellen.
- Vorlagen lokal speichern, duplizieren, exportieren und importieren.
- Vorlagenversionen verwalten.
- Keine Vorlage aktiviert automatisch Romantik oder Erwachsenenmodus.
- Ein Profil kann vollständig individuell ohne Vorlage erstellt werden.

# 6. Speichern, Versionierung und Konflikte

## 6.1 Speichern
- Änderungen entweder bewusst über „Speichern“ übernehmen oder mit eindeutigem Auto-Save-Status speichern.
- Keine stillen Datenverluste.
- Bei Fehlern den letzten gültigen Stand erhalten.
- Änderungen nach App-Neustart zuverlässig laden.
- Profiländerungen möglichst atomar speichern.

## 6.2 Versionierung
- Profilversion und Änderungszeitpunkt erfassen.
- Letzte gültige Version wiederherstellen.
- Vorlagen- und Profilversion getrennt verwalten.
- Migrationen rückwärts nachvollziehbar dokumentieren.

## 6.3 Konfliktprüfung
Der Editor muss widersprüchliche Einstellungen erkennen und verständlich erklären.

Beispiele:
- „Antwortet immer sehr kurz“ und „erzählt ausführlich von sich aus“.
- „Vermeidet Konflikte“ und „widerspricht sehr häufig“.
- „Ist zurückhaltend“ und „zeigt bei Fremden sofort große Offenheit“.

Nicht jeder scheinbare Widerspruch ist tatsächlich einer. Kontextabhängige Kombinationen sind erlaubt, z. B. zurückhaltend bei Fremden, offen bei vertrauten Personen.

Priorität:
1. globale Sicherheitsregeln;
2. aktuelle Zustimmung und Stopp-Signale;
3. explizite Grenzen;
4. explizite Nutzereinstellungen;
5. stabile Charaktereigenschaften;
6. situative Verhaltensregeln;
7. momentane Stimmung;
8. spontane Modellvorschläge.

# 7. Technische Architektur

## 7.1 Bestandsaufnahme zuerst
Vor Änderungen alle vorhandenen Komponenten prüfen:
- Character Studio / Character Editor;
- Charakterprofile und Persona;
- Avatar- und Asset-Verwaltung;
- TTS-/STT-Stimmenverwaltung;
- Mood Control;
- Relationship Engine;
- Memory Engine;
- Scene/RP Engine;
- Consent Manager;
- lokale Modelllaufzeit;
- Benachrichtigungen;
- Datenbank und Migrationen.

Vorhandene Funktionen integrieren, nicht parallel neu entwickeln.

## 7.2 Datenmodell
Ein mögliches logisches Modell:
- `character_profiles`
- `character_settings`
- `character_setting_categories`
- `character_trait_values`
- `character_behavior_rules`
- `character_preferences`
- `character_boundaries`
- `character_voice_settings`
- `character_avatar_settings`
- `character_memory_settings`
- `character_profile_versions`
- `character_presets`

Diese Namen sind Vorschläge, keine Pflicht. Bestehende Datenmodelle haben Vorrang, wenn sie die Anforderungen sauber erfüllen.

Jeder charakterbezogene Datensatz muss eindeutig zugeordnet sein. Globale Einstellungen dürfen nicht versehentlich als Charakterwerte gespeichert werden.

## 7.3 Character Profile Compiler
Entwickle oder erweitere einen zentralen Compiler, der strukturierte Einstellungen in einen kompakten, priorisierten KI-Kontext übersetzt.

Er muss:
1. Identität und stabile Persönlichkeit laden;
2. relevante Verhaltensregeln einbeziehen;
3. Kommunikationsstil und Interessen berücksichtigen;
4. aktuelle Stimmung separat behandeln;
5. Beziehungskontext ergänzen, ohne Persönlichkeit zu überschreiben;
6. Szenenkontext gezielt abrufen;
7. Grenzen und Consent-Status mit höchster Priorität berücksichtigen;
8. widersprüchliche Angaben erkennen;
9. Redundanzen entfernen;
10. Kontextbudget des lokalen Modells einhalten;
11. keine sensiblen Daten aus getrennten Bereichen versehentlich einmischen.

## 7.4 Isolation zwischen Charakteren
Unbedingt testen:
- Charakter A erhält keine Vorlieben von Charakter B.
- Charakter A erhält keine Erinnerungen von Charakter B.
- Änderungen an A verändern B nicht.
- Duplizieren eines Charakters erzeugt kontrollierte Kopien, keine geteilten veränderlichen Datensätze.
- Löschen eines Charakters löscht oder archiviert nur zugehörige Daten gemäß Nutzerentscheidung.

# 8. Qualitäts- und Abnahmetests

## Funktional
- Jede Kategorie lässt sich öffnen und bearbeiten.
- Änderungen bleiben nach Neustart erhalten.
- Suche findet alle passenden Einstellungen.
- Profile können dupliziert, exportiert und importiert werden.
- Kategorien können einzeln zurückgesetzt werden.
- Konflikte werden verständlich gemeldet.
- Vorschau verändert keine produktiven Daten.
- Nicht unterstützte Avatar-/Stimmfunktionen werden nicht als aktiv dargestellt.

## Charakterverhalten
- Mindestens sechs klar unterschiedliche Charakterprofile testen.
- Gleiche Situation muss entsprechend der Profile unterschiedlich beantwortet werden.
- Kommunikationsstil, Persönlichkeit und Gewohnheiten bleiben konsistent.
- Kurzfristige Stimmung überschreibt keine stabile Eigenschaft.
- Charaktere können eigene Meinungen vertreten.
- Einstellungen werden nicht bei jeder Antwort mechanisch wiederholt.

## Datenschutz und Sicherheit
- Daten bleiben lokal.
- Keine externen KI-Aufrufe.
- Erwachsenenbereich ist separat geschützt.
- Stopp und Grenzen haben Vorrang.
- Intime Daten gelangen nicht in allgemeine Erinnerungen.
- Löschung umfasst auch Zusammenfassungen und Suchindizes.

## Performance
- Öffnen der Charakter-Zentrale und Kategorien messen.
- Speichern und Laden messen.
- Speicherverbrauch bei vielen Charakteren prüfen.
- Profilkompilierung und Promptgröße messen.
- OPPO-Zielgerät im Offline-Modus testen.

# 9. Umsetzung in Phasen

## Phase A – Repository-Audit
Noch keine Implementierung.

Claude liefert:
- vorhandene Einstellungsseiten und Screens;
- alle bestehenden Charakterfelder;
- vorhandene Datenmodelle und Tabellen;
- bestehende Avatar-/Stimmenfunktionen;
- bestehende Persona-, Mood-, Relationship-, Memory- und Consent-Module;
- Funktionslücken und Doppelungen;
- Vorschlag für die Navigation;
- Zuordnung: vorhanden / teilweise vorhanden / fehlt;
- technische Risiken und Aufwand.

## Phase B – UI- und Architekturkonzept
- vollständige Navigationsstruktur;
- Wireframe-/Screen-Beschreibung für Mobilgeräte;
- Datenmodell und Migration;
- Rollen von globalen und charakterbezogenen Einstellungen;
- Profilcompiler und Konfliktauflösung;
- Schnittstellen zu bestehenden Modulen.

## Phase C – Umsetzung nach Freigabe
1. Navigation und Kategorie-Dashboard;
2. Grundprofil und Identität;
3. Avatar und Stimme;
4. Persönlichkeit, Verhalten und Kommunikation;
5. Emotionen, Interessen, Alltag und Werte;
6. Beziehungen, Romantik, Humor und Konflikte;
7. Rollenspiel und Gedächtnis;
8. Grenzen und geschützter Erwachsenenbereich;
9. Vorschau, Profilverwaltung und Import/Export;
10. Compiler, Integration und Tests.

## Phase D – Geräteprüfung und Abnahme
- vollständige Offline-Prüfung;
- Datenisolation mehrerer Charaktere;
- UI- und Bedienbarkeitstests;
- Performance auf dem OPPO;
- Migration und Wiederherstellung;
- Abschlussbericht und Dokumentation.

# 10. Konkreter Startauftrag an Claude

Untersuche zunächst den aktuellen VERA-Repository-Stand vollständig. Lies dazu die vorhandenen Charakter-, Beziehungs-, Gedächtnis- und Erwachsenenmodus-Aufträge.

Erstelle eine ausführliche Bestandsaufnahme mit einer Tabelle für jede Kategorie aus diesem Auftrag:
- bereits vollständig vorhanden;
- teilweise vorhanden;
- fehlt;
- vorhandene Implementierung ist fehlerhaft oder doppelt;
- technische Abhängigkeiten;
- vorgeschlagene Dateien/Klassen/Tabellen;
- geschätzte Umsetzungsreihenfolge.

Erstelle danach einen konkreten mobilen UI-Entwurf der Charakter-Zentrale mit allen Kategorien und Unterseiten.

**Wichtig: In diesem ersten Schritt keine Implementierung, keine Datenbankmigration und keine bestehenden Funktionen verändern.** Zuerst Bericht, UI-Konzept, Datenmodell und priorisierten Umsetzungsplan zur Freigabe vorlegen.

# 11. Definition of Done

Die Charakter-Zentrale ist abnahmefähig, wenn:
- jeder Charakter ein eigenes vollständiges Einstellungsmenü besitzt;
- alle oben genannten Kategorien strukturiert erreichbar sind;
- jede Einstellung eindeutig einem Charakter oder der globalen Ebene zugeordnet ist;
- nicht unterstützte Funktionen transparent gekennzeichnet sind;
- Änderungen zuverlässig gespeichert und wiederhergestellt werden;
- Profile importiert, exportiert und dupliziert werden können;
- die lokale KI das Profil konsistent umsetzt;
- Charaktere strikt voneinander isoliert bleiben;
- Erwachsenenbereich, Gedächtnis und Consent sauber integriert sind;
- alles offline und ohne externe KI-Kosten funktioniert;
- die Bedienung auf dem Smartphone übersichtlich bleibt.

**Leitgedanke:** Jeder Charakter soll sich nicht nur anders nennen oder anders aussehen. Er soll eine vollständig konfigurierbare, eigenständige und über längere Zeit konsistente Persönlichkeit besitzen – mit eigenen Einstellungen für Aussehen, Stimme, Denken, Fühlen, Sprechen, Handeln, Erinnern und Beziehungen.
