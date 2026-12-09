# VERA – Erweiterungsauftrag für Claude
# App-Navigation 3.0 – UX-Vertiefung, Interaktionen, Zustände und vollständige Nutzerführung

**Ergänzt:** `VERA_App_Navigation_2.0_Charakteruebersicht_Chatuebersicht_Charakteransicht_Claude.md`  
**Zielplattform:** Android / OPPO Find X9 Ultra  
**Betrieb:** lokal, offlinefähig  
**Priorität:** Hoch  
**Arbeitsweise:** Bestehenden Code prüfen, beide Aufträge zusammenführen, zuerst Konzept und Gap-Analyse, Umsetzung erst nach Freigabe.

---

# 1. Auftrag und Zielbild

Dieser Auftrag vertieft die bereits definierte Navigation mit Charakterübersicht, Chatübersicht, kompakter Chatkopfzeile und Charakterdetailansicht. Es geht nicht darum, vier statische Screens nachzubauen. Es soll ein vollständiger, durchdachter Navigations- und Bedienablauf entstehen, der sich wie eine ausgereifte Android-App anfühlt.

Die App muss drei Hauptaufgaben besonders gut lösen:

1. **Charaktere entdecken und verwalten:** schnell finden, vergleichen, favorisieren, öffnen und konfigurieren.
2. **Gespräche wieder aufnehmen:** sofort erkennen, mit welchem Charakter zuletzt gesprochen wurde und wo die Unterhaltung weitergeht.
3. **Im Chat konzentriert bleiben:** möglichst viel Platz für die Unterhaltung; Charakterdetails nur bei Bedarf öffnen.

Die Charakterübersicht, Chatübersicht, Charakterdetailseite und Chatansicht müssen visuell und funktional zusammengehören. Navigation, Daten, Zustände und Bedienverhalten dürfen nicht voneinander abweichen.

Der Auftrag ergänzt den bisherigen Navigation-2.0-Auftrag. Bei Widersprüchen zuerst den tatsächlichen Repository-Stand untersuchen und die Abweichung im Konzept dokumentieren. Nicht stillschweigend bestehende Funktionen entfernen.

# 2. Verbindliche Hauptnavigation

## 2.1 Navigationsbereiche

Die Hauptnavigation soll folgende Bereiche bereitstellen:

- **Home:** Startpunkt mit zuletzt genutzten Charakteren, letzten Chats und Schnellzugriffen.
- **Charaktere:** Entdecken, suchen, filtern und verwalten.
- **Chats:** alle laufenden bzw. gespeicherten Unterhaltungen.
- **Profil:** persönliche App-Einstellungen, lokale Datenverwaltung und globale Einstellungen.

Die endgültigen Labels können an das bestehende VERA-Branding angepasst werden. Die vier Bereiche müssen aber klar voneinander getrennt sein.

## 2.2 Verhalten der unteren Navigation
- Aktiver Tab ist eindeutig markiert.
- Jeder Tab hat Icon und Textlabel.
- Die Navigation respektiert Android-Systemleisten und Safe Areas.
- Wechsel zwischen Tabs darf keine ungespeicherten Eingaben verlieren.
- Ein laufender Chat bleibt erhalten, wenn der Nutzer vorübergehend einen anderen Bereich öffnet.
- Beim Zurückwechseln wird der bisherige Zustand des Tabs wiederhergestellt, soweit technisch sinnvoll.
- Back-Verhalten muss eindeutig sein: zuerst Unterseite schließen, dann zum vorherigen Tab/Screen, erst danach App verlassen.
- Keine doppelten Screens im Backstack erzeugen.

## 2.3 Navigationszustände
Implementiere einen nachvollziehbaren Navigationszustand:
- aktueller Hauptbereich;
- aktuell geöffneter Charakter;
- aktuell geöffneter Chat;
- Herkunft der Charakterdetailseite (Charakterübersicht oder Chat);
- vorheriger Navigationszustand;
- offene Dialoge/Bottom Sheets.

Der Navigationszustand muss bei Konfigurationswechseln und Prozesswiederherstellung angemessen behandelt werden. Keine sensiblen Chattexte unnötig in Saved State duplizieren.

# 3. Home – sinnvoller Startbildschirm

Der bisherige Auftrag beschreibt die Hauptnavigation, aber der Home-Bereich soll zusätzlich einen konkreten Nutzen erhalten.

## 3.1 Möglicher Aufbau
- Begrüßungsbereich ohne künstliche Personalisierung;
- „Weiterchatten“ mit dem zuletzt aktiven Chat;
- zuletzt verwendete Charaktere;
- Favoriten;
- zuletzt hinzugefügte Charaktere;
- Schnellzugriff auf Charakterübersicht;
- Schnellzugriff auf Chatübersicht.

Die Bereiche sollen nur erscheinen, wenn Daten vorhanden sind. Keine künstlichen Aktivitäts- oder Popularitätswerte erzeugen.

## 3.2 Anpassbarkeit
- Nutzer kann optionale Home-Abschnitte ein-/ausblenden.
- Reihenfolge optional konfigurierbar.
- Keine überladene Startseite.
- Home muss auch bei leerem Datenbestand eine klare erste Aktion anbieten.

# 4. Charakterübersicht – Entdecken und Verwalten

## 4.1 Ansichtsmodi
Zwei Ansichtsmodi prüfen:
- **Rasteransicht:** visuelle Karten mit Bild, Name und wenigen Tags.
- **Listenansicht:** kompakte Zeilen mit Bild, Name und Beschreibung.

Standardmäßig Raster auf Smartphones. Die Listenansicht kann optional über eine Umschaltfunktion aktiviert werden.

## 4.2 Karteninhalt
Eine Karte zeigt:
- Charakterbild;
- Charaktername;
- maximal 1–2 kurze Tags;
- Favoritenstatus;
- optional Kennzeichnung „Eigener Charakter“ oder „Vorlage“.

Nicht auf der Karte anzeigen:
- lange Biografien;
- technische IDs;
- interne Promptdaten;
- intime Präferenzen;
- umfangreiche Statistiken.

## 4.3 Karteninteraktionen
- Einmal tippen: Charakterdetailseite öffnen.
- Favoriten-Icon: Favorit setzen/entfernen, ohne die Karte zu öffnen.
- Kontextmenü: bearbeiten, duplizieren, exportieren, archivieren oder löschen – nur soweit vorhanden.
- Optionaler Schnellstart-Button: Chat starten bzw. vorhandenen Chat fortsetzen.
- Touch-Ziele ausreichend groß.
- Aktionen dürfen nicht versehentlich durch Scrollen ausgelöst werden.

## 4.4 Filter
Mindestens prüfen und bei vorhandenen Daten implementieren:
- Alle;
- Eigene Charaktere;
- Vorlagen;
- Favoriten;
- Zuletzt verwendet;
- Archiviert.

Zusätzliche Filter über Tags und Kategorien ermöglichen. Filterkombinationen müssen verständlich funktionieren und zurücksetzbar sein.

## 4.5 Sortierung
- Zuletzt verwendet;
- zuletzt hinzugefügt;
- alphabetisch;
- Favoriten zuerst.

Aktive Sortierung sichtbar anzeigen. Keine Sortieroption anbieten, wenn sie mangels Daten keinen Sinn ergibt.

## 4.6 Suche
- Name;
- Kurzbeschreibung;
- Tags;
- optional Hintergrundbeschreibung, wenn die lokale Suche dies performant unterstützt.

Suchverhalten:
- Sucheingabe bleibt beim Wechsel in ein Profil und zurück erhalten.
- Löschsymbol leert die Suche.
- Filter und Suche wirken zusammen.
- Ergebnisanzahl optional anzeigen.
- Keine Treffer: klare Meldung plus Filter zurücksetzen.
- Keine Cloud-Suche.

## 4.7 Kategorien und Tags
- Tags müssen zentral und konsistent gespeichert werden.
- Ein Charakter kann mehrere Tags besitzen.
- Tag-Auswahl darf keine doppelten oder widersprüchlichen Einträge erzeugen.
- Nutzerdefinierte Tags unterstützen, sofern das Datenmodell es zulässt.
- Tags sind beschreibende Metadaten und dürfen nicht automatisch KI-Verhalten oder Erwachsenenmodus aktivieren.

# 5. Charakterdetailseite – Informationsarchitektur

Die Charakterdetailseite ist die gemeinsame Profilansicht, egal ob sie aus der Charakterübersicht oder aus einem Chat geöffnet wird.

## 5.1 Aufbau
1. Zurücknavigation.
2. Großes Charakterbild oder Avatar.
3. Name und Kurzbeschreibung.
4. Tags.
5. Hauptaktion „Chat starten“ oder „Weiterchatten“.
6. Sekundäraktion „Einstellungen“.
7. Favoritenaktion.
8. Informationsabschnitte.

## 5.2 Informationsabschnitte
- Über den Charakter;
- Persönlichkeit in kurzen, lesbaren Merkmalen;
- Interessen und Hobbys;
- Kommunikationsstil;
- Hintergrundgeschichte, falls freigegeben;
- optional Beziehungskontext, nur wenn passend und datenschutzgerecht.

Die Detailseite ist keine vollständige Einstellungsseite. Die umfangreiche Charakter-Zentrale wird über „Einstellungen“ geöffnet.

## 5.3 Inhaltliche Sichtbarkeit
Es muss zwischen öffentlichen Profilinformationen und privaten internen Charakterdaten unterschieden werden.

Nicht automatisch auf der Profilseite zeigen:
- interne Systemprompts;
- private Gedächtnisnotizen;
- interne Modellparameter;
- intime Präferenzen;
- nicht freigegebene Erinnerungen;
- technische Diagnoseinformationen.

## 5.4 Chat-Aktion
Wenn ein Chat für diesen Charakter existiert:
- primär „Weiterchatten“;
- sekundär optional „Neuen Chat starten“, falls mehrere Chats pro Charakter unterstützt werden.

Wenn kein Chat existiert:
- primär „Chat starten“.

Vor dem Erstellen eines neuen Chats prüfen, ob das Produkt Mehrfach-Chats pro Charakter unterstützt. Keine doppelten Chats durch Doppeltippen erstellen.

# 6. Chatübersicht – Gespräche effizient verwalten

## 6.1 Chat-Zeile
Jeder Eintrag enthält:
- Charakteravatar;
- Charaktername;
- letzte Nachricht als Vorschau;
- Zeit/Datum der letzten Nachricht;
- optional ungelesen-Indikator;
- optional Anheftsymbol;
- optional Archivstatus.

Die Vorschau darf keine internen Prompts, Tool-Ausgaben, Fehlermeldungen oder nicht für den Chat bestimmten Systeminhalte zeigen.

## 6.2 Gruppierung
Mögliche Gruppierungen:
- Angeheftet;
- Heute;
- Gestern;
- Diese Woche;
- Älter.

Nur verwenden, wenn sie die Orientierung verbessern. Alternativ chronologische Liste mit Zeitstempeln. Keine unnötigen Überschriften bei wenigen Chats.

## 6.3 Suche und Filter
- Suche nach Charaktername;
- Suche in Nachrichtenvorschauen bzw. Chatverlauf nur lokal und nur, wenn performant;
- Filter: alle, angeheftet, archiviert;
- Sortierung: letzte Aktivität, Name.

Suchtreffer müssen klar anzeigen, ob sie den Charakter oder eine Nachricht betreffen.

## 6.4 Chataktionen
- Öffnen;
- Anheften/Lösen;
- Archivieren/Wiederherstellen;
- Umbenennen, wenn unterstützt;
- Verlauf löschen;
- Export, falls bereits vorgesehen.

Löschen verlangt Bestätigung. Chatlöschung und Charakterlöschung sind strikt getrennt. Das Löschen eines Chats darf nicht versehentlich das Charakterprofil oder andere Chats entfernen.

## 6.5 Mehrere Chats pro Charakter
Claude muss im Repository feststellen, ob mehrere Chat-Sitzungen pro Charakter bereits unterstützt werden.

Falls ja:
- Chatübersicht zeigt jede Sitzung separat;
- Charakterprofil zeigt „Weiterchatten“ zum zuletzt aktiven Chat;
- weitere Chats können über eine separate Aktion erreicht werden.

Falls nein:
- keine UI entwerfen, die Mehrfach-Chats suggeriert;
- Datenmodell und Migrationsbedarf separat als mögliche spätere Erweiterung beschreiben;
- nicht ungefragt in diesem Auftrag einführen.

# 7. Chatansicht – Fokus auf die Unterhaltung

## 7.1 Kompakte Kopfzeile
Die Kopfzeile bleibt klein:
- Zurück-Pfeil;
- runder Charakteravatar;
- Charaktername;
- optional dezenter Status;
- Drei-Punkte-Menü.

Kein großes Profilbild, keine Tags, keine Biografie in der Kopfzeile.

**Tap auf Avatar oder Name öffnet immer dieselbe Charakterdetailseite.**

## 7.2 Profilaufruf und Rückkehr
Wenn die Charakterdetailseite aus dem Chat geöffnet wird:
- Chat bleibt im Navigationsstack erhalten;
- Chat-ID bleibt identisch;
- Scrollposition bleibt erhalten;
- Entwurf im Eingabefeld bleibt erhalten;
- laufende Generierung wird nicht unbeabsichtigt abgebrochen;
- beim Zurückkehren wird keine neue Chatinstanz erstellt.

Wenn der Nutzer in der Charakterdetailseite „Einstellungen“ öffnet, muss die Rückkehrkette ebenfalls nachvollziehbar sein:
Chat → Charakterdetails → Charaktereinstellungen → zurück zu Details → zurück zum selben Chat.

## 7.3 Nachrichtenlayout
- klare visuelle Trennung zwischen Nutzer und Charakter;
- gut lesbare Zeilenlänge;
- Absätze und Formatierung bewahren;
- lange Nachrichten ohne Layoutfehler;
- optional Zeitstempel;
- Datumstrenner bei längeren Verläufen;
- optional Sprung zum letzten Beitrag;
- Ladezustand bei älteren Nachrichten;
- Fehlerzustände bei fehlgeschlagener Generierung.

## 7.4 Nachrichtenaktionen
Nur wenn technisch unterstützt:
- Nachricht kopieren;
- Nachricht erneut generieren;
- Nachricht bearbeiten;
- Nachricht löschen;
- Antwort erneut vorlesen;
- Nachricht als Erinnerung markieren.

Aktionen müssen klar zwischen Nutzer- und Charakter-Nachrichten unterscheiden. Eine bearbeitete oder neu generierte Nachricht darf nicht unbemerkt Erinnerungen inkonsistent machen.

## 7.5 Eingabe
- Eingabefeld bleibt am unteren Rand;
- mehrzeilige Eingabe;
- Senden-Schaltfläche;
- Senden per Tastatur optional;
- Entwurf lokal halten, bis gesendet oder verworfen;
- Tastatur darf Eingabe nicht verdecken;
- klare Zustände: bereit, sendet, generiert, Fehler, abgebrochen;
- Doppeltippen auf Senden darf keine doppelten Nachrichten erzeugen.

## 7.6 Generierungssteuerung
Wenn die lokale Modelllaufzeit es unterstützt:
- Generierung abbrechen;
- Antwortstatus anzeigen;
- bei Fehler erneut versuchen;
- bei App-Unterbrechung definierter Zustand;
- keine unvollständigen Antworten als abgeschlossene Nachrichten markieren.

# 8. Charakter-Zentrale – Verbindung mit der Navigation

Die Charakter-Zentrale aus dem separaten Auftrag „VERA Charakter-Zentrale 3.0“ muss direkt von der Charakterdetailseite erreichbar sein.

## 8.1 Einstieg
- Detailseite → Einstellungen;
- optional Kontextmenü in der Charakterkarte → Bearbeiten;
- optional Profilübersicht → Charakter verwalten.

## 8.2 Rückkehr
Nach Speichern:
- zurück zur Charakterdetailseite;
- geänderte Daten sofort sichtbar;
- bei Avatar-/Namensänderung alle Ansichten aktualisieren;
- keine veralteten Daten in Chatkopf oder Chatliste.

## 8.3 Rollen trennen
- Charakterdetailseite = lesbares Profil;
- Charakter-Zentrale = Bearbeiten aller Charaktereigenschaften;
- Chatkopf = kompakter Zugriff;
- Charakterübersicht = Entdecken und Auswählen.

# 9. Designsystem und visuelle Konsistenz

## 9.1 Design-Tokens
Ein zentrales Theme definieren:
- Hintergrund;
- Oberflächen/Karten;
- Primärfarbe;
- Sekundärfarbe;
- Text primär/sekundär;
- Trennlinien;
- Fehler-/Warn-/Erfolgsfarben;
- Abstände;
- Eckenradien;
- Typografiestufen;
- Icongrößen;
- Touch-Zielgrößen.

Keine individuellen zufälligen Farben pro Screen.

## 9.2 Dark Mode
Dark Mode als primäres Design berücksichtigen, aber Kontrast und Lesbarkeit sicherstellen. Tiefschwarz nicht zwangsläufig für jede Fläche verwenden; Ebenen müssen unterscheidbar bleiben.

## 9.3 Komponenten
Wiederverwendbare Komponenten:
- CharacterCard;
- CharacterListItem;
- CharacterAvatar;
- CharacterHeader;
- TagChip;
- SearchField;
- FilterSheet;
- EmptyState;
- ErrorState;
- LoadingSkeleton;
- ChatListItem;
- MessageBubble;
- ChatInputBar;
- PrimaryActionButton;
- ConfirmDialog.

Vorhandene Komponenten bevorzugt wiederverwenden.

## 9.4 Animationen
- kurze, dezente Übergänge;
- keine übermäßigen Bewegungen;
- reduzierte Animationen bei Android-Systemeinstellung berücksichtigen;
- Navigation darf nicht durch Animation verzögert wirken;
- Avatar-/Bildladevorgänge ohne Layoutsprünge.

# 10. Zustände, Fehlerfälle und leere Ansichten

Jede Ansicht benötigt definierte Zustände:

## Laden
- Skeleton oder ruhiger Ladeindikator;
- keine springenden Layouts;
- Ladefehler abfangen.

## Leer
- keine Charaktere;
- keine Chats;
- keine Favoriten;
- keine Suchtreffer;
- keine archivierten Chats.

Jeder Leerzustand enthält eine passende nächste Aktion.

## Fehler
- lokale Datenbank nicht erreichbar;
- Bild fehlt oder beschädigt;
- Chat nicht ladbar;
- Charakterprofil unvollständig;
- Nachricht konnte nicht gespeichert werden;
- lokale Modelllaufzeit nicht bereit.

Fehler verständlich anzeigen und, wenn möglich, Wiederherstellung anbieten. Keine technischen Stacktraces in der normalen Nutzeroberfläche.

## Offline
Offline ist der Normalbetrieb:
- keine Warnung nur deshalb anzeigen, weil kein Internet vorhanden ist;
- lokale Charaktere, Chats und Einstellungen bleiben nutzbar;
- Funktionen, die tatsächlich Internet benötigen würden, dürfen nicht Bestandteil des Kernflusses sein.

# 11. Barrierefreiheit und Bedienbarkeit

- ausreichend große Touch-Ziele;
- ausreichender Farbkontrast;
- skalierbare Schriftgrößen;
- Screenreader-Beschriftungen;
- sinnvolle Fokusreihenfolge;
- nicht ausschließlich Farbe als Statussignal verwenden;
- Bedienung bei großer Schrift testen;
- Hochformat priorisieren;
- Querformat nicht beschädigen;
- Android Zurück-Geste berücksichtigen.

# 12. Performance und Speicher

- Lazy Lists/Grids verwenden;
- Avatarbilder lokal cachen;
- Bildgrößen und Auflösung passend skalieren;
- keine unnötigen Neuberechnungen beim Tabwechsel;
- Chatvorschau nicht für jeden Eintrag durch erneutes Laden des kompletten Verlaufs ermitteln;
- letzte Nachricht effizient aus Datenbank/Repository bereitstellen;
- Suche und Filter lokal und performant ausführen;
- Profil- und Chatnavigation ohne unnötige Datenbankvollabfragen;
- bei großen Chatverläufen paginieren;
- Speicher- und Ladezeiten auf dem OPPO messen.

# 13. Datenintegrität und Synchronität der Ansichten

Die folgenden Informationen müssen aus einer konsistenten Datenquelle stammen:
- Charaktername;
- Charakteravatar;
- Kurzbeschreibung;
- Tags;
- Favoritenstatus;
- Chat-ID;
- letzte Nachricht;
- Zeitstempel;
- Archiv-/Anheftstatus.

Nach einer Änderung müssen alle betroffenen Ansichten aktualisiert werden:
- Charakterübersicht;
- Chatübersicht;
- Charakterdetailseite;
- Chatkopf;
- Charakter-Zentrale.

Keine getrennten, widersprüchlichen Kopien derselben Charakterdaten in UI-Komponenten anlegen.

# 14. Datenschutz und sichere Darstellung

- Chatvorschauen dürfen sensible Inhalte nicht ungewollt auf dem Home-Bildschirm zeigen, wenn eine Vorschau-Ausblendung angeboten wird.
- Option „Nachrichtenvorschau verbergen“ prüfen.
- Lokale App-Sperre oder biometrische Sperre nur integrieren, wenn sie im bestehenden Sicherheitskonzept vorgesehen ist.
- Intime Präferenzen und geschützte Erinnerungen niemals in Charakterkarten oder allgemeinen Profilabschnitten anzeigen.
- Profil- und Chatexport muss transparent machen, welche Daten enthalten sind.
- Keine externen Analytics- oder Tracking-Aufrufe ergänzen.

# 15. Tests – erweiterte Abnahmematrix

## Navigation
1. Home → Charaktere → Profil → Chat.
2. Chatübersicht → Chat → Profil → zurück zum Chat.
3. Chat → Profil → Einstellungen → zurück zu Profil → zurück zum selben Chat.
4. Tabwechsel während eines Chat-Entwurfs.
5. Android-Zurück-Geste auf jeder Ebene.
6. App-Prozess wird beendet und wiederhergestellt.

## Listen
1. 0, 1, 20, 100 und mehrere hundert Charaktere.
2. 0, 1, 20, 100 und mehrere hundert Chats.
3. Lange Namen und Beschreibungen.
4. Fehlende Bilder.
5. Filterkombinationen.
6. Suche ohne Treffer.
7. Favoriten und Sortierung.
8. Archivieren und Wiederherstellen.

## Chat
1. Kurze und sehr lange Nachrichten.
2. Mehrzeiliger Entwurf.
3. Tastatur auf/zu.
4. Doppeltippen auf Senden.
5. Generierung abbrechen.
6. App-Unterbrechung während Generierung.
7. Profil öffnen und zurückkehren.
8. Scrollposition und Entwurf bleiben erhalten.

## Datenintegrität
1. Charaktername ändern.
2. Avatar ändern.
3. Tags ändern.
4. Chat löschen.
5. Charakter löschen.
6. Profil duplizieren.
7. Archivierten Chat wiederherstellen.
8. Datenbankmigration und Wiederherstellung.

## Performance
- Kaltstart;
- Wechsel zwischen Tabs;
- Öffnen von Charakterprofilen;
- Scrollen durch große Listen;
- Öffnen langer Chats;
- lokale Suche;
- Speicherverbrauch;
- Bildcache;
- Akku-/Thermalverhalten bei längerer Nutzung.

# 16. Entwicklungsphasen

## Phase A – Vollständiges Audit
Keine Implementierung.

Claude prüft:
- vorhandene Screens und Navigation;
- Backstack und State Restoration;
- Charakter- und Chatdatenmodelle;
- Repositories und Datenbank;
- UI-Komponenten und Theme;
- Such-/Filtermöglichkeiten;
- Avatar-/Assetverwaltung;
- Chat- und Generierungszustände;
- Tests und bekannte Fehler.

Ergebnis: Gap-Matrix, Risiken, Wiederverwendungsplan und Liste konkreter Dateien.

## Phase B – UX-Konzept
- vollständige Screenstruktur;
- Wireframe-/Layoutbeschreibung;
- Interaktionsabläufe;
- Navigation und Rückkehrverhalten;
- leere, ladende und fehlerhafte Zustände;
- Designsystem;
- Barrierefreiheit.

## Phase C – Architektur
- Routing;
- ViewModel-/State-Management;
- Datenfluss;
- Repository-Schnittstellen;
- Bildcache;
- Suche und Filter;
- Backstack-Wiederherstellung;
- Datenmigration nur falls erforderlich.

## Phase D – Umsetzung nach Freigabe
In kleinen, testbaren Arbeitspaketen. Nach jedem Paket Build, Tests und Screenshots.

## Phase E – Geräteabnahme
Auf dem OPPO:
- Hochformat;
- große Schrift;
- Android-Zurück-Geste;
- Tastatur;
- viele Einträge;
- Offlinebetrieb;
- lange Chats;
- Prozesswiederherstellung.

# 17. Konkreter Auftrag an Claude

Lies:
1. den bisherigen Auftrag `VERA_App_Navigation_2.0_Charakteruebersicht_Chatuebersicht_Charakteransicht_Claude.md`;
2. diesen Erweiterungsauftrag;
3. den Auftrag `VERA_Charakter_Zentrale_3.0_Vollstaendiges_Einstellungsmenue_Claude.md`.

Untersuche dann den aktuellen Repository-Stand und erstelle einen zusammengeführten Gesamtplan.

Liefere:
- Ist-Zustand;
- Gap-Matrix je Screen und Funktion;
- mobile Wireframe-Beschreibung;
- Navigationsdiagramm;
- Backstack- und State-Restoration-Konzept;
- Designsystem;
- Datenfluss und Datenmodell;
- Komponenten-/Dateiliste;
- Testplan;
- Performance- und Datenschutzrisiken;
- priorisierte Umsetzung in kleinen Arbeitspaketen.

**Wichtig: Zuerst nur analysieren und planen. Keine Implementierung, keine Migration und keine bestehenden Screens entfernen, bevor der Gesamtplan freigegeben wurde.**

# 18. Definition of Done

Die Navigation ist erst fertig, wenn:
- Home, Charaktere, Chats und Profil klar getrennt sind;
- Charaktere visuell entdeckt, gesucht, gefiltert und verwaltet werden können;
- Chats schnell wieder aufgenommen werden können;
- der Chat eine kompakte Kopfzeile mit Avatar und Namen besitzt;
- ein Tap auf Avatar/Name dieselbe Charakterdetailseite öffnet;
- der Rückweg zum Chat exakt dessen Zustand erhält;
- Charakterdetails und Charakter-Zentrale klar getrennt sind;
- alle Lade-, Leer- und Fehlerzustände gestaltet sind;
- alle Ansichten konsistente Daten zeigen;
- die App auf dem OPPO flüssig und mobil bedienbar bleibt;
- die Kernfunktionen vollständig offline funktionieren;
- Datenschutz und Trennung sensibler Charakterdaten gewährleistet sind.

**Leitgedanke:** VERA soll nicht nur einzelne schöne Screens besitzen. Die gesamte App muss sich wie ein zusammenhängendes Produkt bedienen lassen: Charakter entdecken, Profil verstehen, Chat beginnen, jederzeit Details aufrufen und ohne Unterbrechung zur Unterhaltung zurückkehren.
