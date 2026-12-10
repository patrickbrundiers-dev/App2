# VERA – Entwicklungsauftrag für Claude
# App-Navigation 2.0: Charakterübersicht, Chatübersicht und kompakte Charakteransicht im Chat

**Zielplattform:** Android / OPPO Find X9 Ultra  
**Betrieb:** vollständig lokal, offlinefähig  
**Referenz:** vier vom Nutzer bereitgestellte Screenshots einer Roleplay-/Chat-App  
**Priorität:** Hoch  
**Status:** UI-/UX- und Implementierungsauftrag  
**Arbeitsweise:** Zuerst Repository-Audit und UI-Konzept, danach Umsetzung nach Freigabe

---

# 1. Ziel

Die bestehende VERA-App soll eine klare, moderne und leicht verständliche Navigation mit drei zentralen Ansichten erhalten:

1. **Charakterübersicht:** Alle verfügbaren Charaktere werden als visuelle Karten angezeigt. Nutzer können suchen, filtern, einen Charakter auswählen und dessen Profil öffnen.
2. **Chatübersicht:** Alle begonnenen Unterhaltungen werden als übersichtliche Liste angezeigt. Jede Zeile enthält Avatar, Charaktername und eine Vorschau der letzten Nachricht.
3. **Chatansicht mit kompakter Charakterkopfzeile:** Während eines Chats wird der Charakter oben nur klein mit Avatar und Name dargestellt. Ein Klick auf diesen Kopfbereich öffnet die vollständige Charakteransicht mit Details.

Die vollständige Charakteransicht soll also **nicht dauerhaft im Chat eingeblendet** sein. Im Chat bleibt mehr Platz für die Unterhaltung. Die Charakterdetails werden bei Bedarf über den kleinen Kopfbereich aufgerufen.

Die bereitgestellten Screenshots dienen als visuelle und funktionale Orientierung. VERA soll die Grundidee übernehmen, aber ein eigenständiges, konsistentes Design erhalten.

# 2. Aus den Referenzbildern abgeleitete Ansichten

## 2.1 Charakterübersicht / Rollenspiel

Der erste Screenshot zeigt:
- Überschrift „Rollenspiel“;
- Suchfeld „Bot-Freund suchen“;
- Filter-Schaltfläche;
- optional hervorgehobene Premium-/PRO-Funktion;
- dreispaltiges Raster aus Charakterkarten;
- jede Karte zeigt ein großes Charakterbild;
- Name und kurze Kategorie-/Eigenschafts-Tags liegen über dem unteren Bildbereich;
- abgerundete Karten;
- untere Navigation mit Home, Rolle, Chats und Ich.

**Übertragung auf VERA:**
- eine eigenständige Charakterübersicht mit Such- und Filterfunktion;
- Kartenraster auf Smartphonegröße;
- Bild, Name und kurze Beschreibung/Tags;
- Tap auf Karte öffnet die Charakteransicht;
- eine separate Aktion startet direkt einen Chat;
- eigene Charaktere und mitgelieferte/Beispielcharaktere müssen unterscheidbar sein;
- Favoriten und Sortierung sollen möglich sein.

## 2.2 Chatübersicht

Der zweite Screenshot zeigt:
- Überschrift „Chats“;
- Liste vorhandener Gespräche;
- runder Charakteravatar links;
- Charaktername rechts daneben;
- Vorschau der letzten Nachricht unter dem Namen;
- Trennlinien zwischen den Einträgen;
- untere Navigation.

**Übertragung auf VERA:**
- chronologisch sortierte Chatliste;
- Avatar, Charaktername, letzte Nachricht und Zeitpunkt;
- ungelesene Nachrichten bzw. neue Aktivität sichtbar markieren, sofern das Datenmodell dies unterstützt;
- langer Druck oder Kontextmenü für Chataktionen;
- Tap öffnet genau den zugehörigen Chat;
- Suche und Filter für Chats;
- leere Ansicht mit sinnvoller Aktion „Charakter entdecken“.

## 2.3 Chatansicht

Der dritte Screenshot zeigt:
- kompakte Kopfzeile;
- Zurück-Schaltfläche;
- kleiner runder Avatar;
- Charaktername;
- Menü mit weiteren Aktionen;
- darunter die Unterhaltung;
- Eingabefeld und Senden-Schaltfläche am unteren Rand.

**Übertragung auf VERA:**
- im Chat nur kleiner Avatar und Name;
- Kopfzeile bleibt platzsparend;
- Tap auf Avatar oder Namen öffnet Charakterdetails;
- Zurück führt zur vorherigen Ansicht;
- Chatmenü bietet nur tatsächlich unterstützte Funktionen;
- Nachrichtenverlauf nutzt den verfügbaren Bildschirmplatz;
- Eingabe bleibt am unteren Rand bedienbar;
- Tastatur darf Nachrichtenfeld und Senden nicht verdecken.

## 2.4 Charakterdetailansicht

Der vierte Screenshot zeigt:
- Zurück-Schaltfläche;
- zentralen Charaktername;
- großes rundes Profilbild;
- Kategorie-/Eigenschafts-Tags;
- Kennzahlen/Bewertungselemente;
- Intro-/Beschreibungskarte;
- Bereich mit ähnlichen Charakteren;
- große Schaltfläche „Lass uns reden“.

**Übertragung auf VERA:**
- vollständige Profilseite eines Charakters;
- Profilbild, Name, Alter (falls relevant und verifiziert), Kurzbeschreibung und Tags;
- ausführliche Charakterbeschreibung;
- Interessen und Persönlichkeit in übersichtlichen Abschnitten;
- optional Statistiken wie Anzahl eigener Chats oder lokal gespeicherte Favoriten – keine erfundenen Popularitätswerte;
- große Aktion „Chat starten“;
- Aktion „Einstellungen“ öffnet die individuelle Charakter-Zentrale;
- optionale ähnliche Charaktere nur, wenn VERA diese Funktion tatsächlich unterstützt.

# 3. Navigationsstruktur

## 3.1 Hauptnavigation

Die App erhält eine dauerhaft erreichbare untere Navigation mit klaren Hauptbereichen. Als Orientierung aus dem Screenshot:

- **Home**
- **Charaktere**
- **Chats**
- **Profil / Ich**

Die endgültigen Bezeichnungen müssen zum vorhandenen VERA-Konzept passen. Bestehende Navigation nicht parallel duplizieren, sondern gezielt umbauen.

Anforderungen:
- aktiver Bereich ist optisch erkennbar;
- Icons und Beschriftungen;
- Android-Systemnavigation und Safe Areas beachten;
- Wechsel zwischen Hauptbereichen darf keine laufende Unterhaltung versehentlich verlieren;
- Chat-Rückkehrverhalten muss konsistent sein;
- Status- und Navigationsleisten berücksichtigen.

## 3.2 Navigationsfluss

```text
Home
 ├── Charakterübersicht
 │    ├── Suche / Filter
 │    ├── Charakterkarte antippen
 │    │    └── Charakteransicht
 │    │         ├── Chat starten
 │    │         │    └── Chatansicht
 │    │         └── Einstellungen
 │    │              └── Charakter-Zentrale
 │    └── Favoriten
 │
 ├── Chatübersicht
 │    └── Chat-Eintrag antippen
 │         └── Chatansicht
 │              ├── Avatar/Name antippen
 │              │    └── Charakteransicht
 │              └── Chatmenü
 │
 └── Profil / Ich
```

# 4. Ansicht A – Charakterübersicht

## 4.1 Aufbau

Oben:
- Titel „Charaktere“ oder „Entdecken“;
- Suchfeld;
- Filter-Button;
- optional Sortierauswahl.

Darunter:
- optional horizontale Filterchips;
- Charakterkarten im responsiven Raster;
- bei schmalen Geräten zwei Spalten als Mindestlayout, drei Spalten nur wenn die Karten noch gut lesbar und bedienbar bleiben.

Jede Charakterkarte enthält:
- quadratisches oder leicht hochformatiges Bild;
- Name;
- einzeilige Kurzbeschreibung oder 1–2 Tags;
- optional Favoritenmarkierung;
- optional kleiner Hinweis „Eigener Charakter“ oder „Vorlage“.

Karten dürfen nicht mit zu vielen Texten überladen werden. Name und Bild sind die wichtigsten Elemente.

## 4.2 Suche
- Suche nach Name;
- Suche nach Tags;
- Suche nach Beschreibung;
- Ergebnisliste während der Eingabe aktualisieren;
- leere Suchergebnisse mit Hinweis und Suchfeld anzeigen;
- Suche lokal ausführen.

## 4.3 Filter und Sortierung
Mögliche Filter:
- alle Charaktere;
- eigene Charaktere;
- Vorlagen/Standardcharaktere;
- Favoriten;
- zuletzt verwendet;
- nach Tags/Kategorien;
- nach zuletzt hinzugefügt.

Sortierung:
- zuletzt verwendet;
- zuletzt hinzugefügt;
- alphabetisch;
- Favoriten zuerst.

Filteroptionen nur anzeigen, wenn die zugehörigen Daten tatsächlich vorhanden sind.

## 4.4 Interaktionen
- Tippen auf Karte: Charakteransicht öffnen.
- Separate Chat-Aktion auf Karte optional als klar erkennbare Schaltfläche oder über das Detailprofil.
- Favoriten-Symbol schaltet lokalen Favoritenstatus.
- Langer Druck öffnet ein Kontextmenü, sofern dies auf Android zuverlässig und zugänglich umgesetzt wird.

# 5. Ansicht B – Chatübersicht

## 5.1 Aufbau eines Chat-Eintrags

Links:
- runder Charakteravatar.

Rechts:
- Charaktername;
- Vorschau der letzten Nachricht;
- Zeitstempel;
- optional ungelesen-Indikator;
- optional angehefteter Status.

Die Vorschau soll:
- auf ein bis zwei Zeilen begrenzt sein;
- lange Inhalte sauber abschneiden;
- keine technischen Prompt- oder Systemtexte zeigen;
- bei leerem Chat einen passenden Starttext zeigen.

## 5.2 Sortierung
Standard:
- Chats mit neuester Aktivität zuerst.

Optional:
- angeheftete Chats oben;
- archivierte Chats separat;
- Filter nach Charakter.

Keine Aktivitätszeit erfinden. Zeitstempel aus dem tatsächlichen letzten Nachrichtenzeitpunkt ableiten.

## 5.3 Chataktionen
Über Kontextmenü:
- Chat öffnen;
- anheften/lösen;
- umbenennen, falls unterstützt;
- archivieren;
- Chatverlauf löschen.

Löschen muss eine Bestätigung verlangen. Vorhandene Charakterdaten und das Charakterprofil dürfen durch das Löschen eines Chats nicht unbeabsichtigt gelöscht werden. Falls Erinnerungen aus dem Chat entstanden sind, muss die Löschlogik die bestehenden Gedächtnisregeln berücksichtigen und transparent sein.

## 5.4 Leere Zustände
Wenn noch kein Chat existiert:
- kurze Erklärung;
- Schaltfläche „Charaktere entdecken“;
- kein leerer schwarzer Bildschirm.

# 6. Ansicht C – Chatansicht mit kompakter Kopfzeile

## 6.1 Kopfzeile

Die Kopfzeile bleibt bewusst klein und platzsparend.

Elemente:
- Zurück-Pfeil;
- kleiner runder Charakteravatar;
- Charaktername;
- optional Statusinformation, nur wenn fachlich sinnvoll;
- Menü (drei Punkte).

**Wichtig:** Keine große Charakterbeschreibung, keine Tags und kein großes Profilbild im Chatkopf. Die vollständigen Details erscheinen erst nach Klick.

## 6.2 Klickverhalten
- Tap auf Avatar öffnet Charakteransicht.
- Tap auf Namen öffnet dieselbe Charakteransicht.
- Der Chat bleibt im Hintergrund erhalten.
- Beim Zurückkehren aus der Charakteransicht wird exakt derselbe Chat an derselben Scrollposition fortgesetzt.
- Doppelte Navigation oder versehentliches Erstellen eines neuen Chats verhindern.

## 6.3 Nachrichtenbereich
- Nachrichten klar zwischen Nutzer und Charakter unterscheiden;
- lange Nachrichten gut lesbar;
- Absätze und Zeilenumbrüche bewahren;
- optional Zeitstempel;
- Scrollposition bei neuen Nachrichten sinnvoll handhaben;
- bei älteren Nachrichten schrittweise laden, falls erforderlich;
- keine Nachrichten beim Navigieren verlieren.

## 6.4 Eingabebereich
- Textfeld;
- Senden-Schaltfläche;
- optional vorhandene lokale Sprach-/Audiofunktionen;
- Eingabe darf bei längeren Texten wachsen, aber den Chat nicht vollständig verdrängen;
- Tastatur- und Insets-Verhalten korrekt;
- Senden nur bei gültigem Inhalt;
- Sende-/Generierungsstatus sichtbar;
- Abbruch einer laufenden Generierung nur, wenn die Engine dies unterstützt.

## 6.5 Chatmenü
Mögliche Einträge, sofern implementiert:
- Charakterdetails öffnen;
- Chat umbenennen;
- Chat archivieren;
- Chatverlauf löschen;
- Chat-Einstellungen;
- Debug-/Modellinformationen nur in einem separaten Entwicklerbereich.

Keine nicht vorhandenen Funktionen als aktive Menüpunkte darstellen.

# 7. Ansicht D – Charakteransicht / Profil

Die Charakteransicht ist die Detailseite, die sowohl aus der Charakterübersicht als auch über die kompakte Chatkopfzeile geöffnet wird.

## 7.1 Kopfbereich
- Zurück;
- großes Profilbild/Avatar;
- Charaktername;
- kurze Beschreibung;
- optionale Tags.

## 7.2 Inhaltsbereiche
Vorgeschlagene Abschnitte:
1. **Über den Charakter:** Intro und Hintergrundbeschreibung.
2. **Persönlichkeit:** ausgewählte Eigenschaften.
3. **Interessen:** Hobbys und Gesprächsthemen.
4. **Kommunikation:** kurze Beschreibung des Gesprächsstils.
5. **Beziehung / Kontext:** nur Informationen, die für diesen Nutzer und diesen Charakter relevant und freigegeben sind.
6. **Eigene Notizen:** optional, lokal und klar als Nutzernotiz gekennzeichnet.

Nicht alle internen Einstellungen offenlegen. Die Charakteransicht ist eine lesbare Profilseite, nicht der vollständige Einstellungseditor.

## 7.3 Aktionen
Am unteren Rand oder als gut sichtbare primäre Aktion:
- **Chat starten** / **Weiterchatten**;
- **Einstellungen**;
- **Favorit**.

Wenn bereits ein Chat existiert:
- primäre Aktion „Weiterchatten“;
- optional sekundäre Aktion „Neuen Chat starten“, falls mehrere Chats pro Charakter unterstützt werden.

Wenn mehrere Chats pro Charakter nicht unterstützt werden, darf kein irreführender „Neuer Chat“-Button erscheinen.

## 7.4 Profil aus dem Chat öffnen
Wenn die Charakteransicht aus einem Chat geöffnet wurde:
- Rückkehr führt zum gleichen Chat;
- kein Zurücksetzen des Verlaufs;
- keine neue Chatinstanz;
- Profilansicht darf den laufenden Generierungsstatus nicht verlieren.

# 8. Visuelle Gestaltung

Die Screenshots zeigen ein dunkles Design mit:
- sehr dunklem Hintergrund;
- hellen Texten;
- grüner Akzentfarbe;
- abgerundeten Karten und Eingabefeldern;
- klarer Typografie;
- großzügigen Touch-Flächen;
- kompakter unterer Navigation.

Für VERA:
- bestehendes VERA-Branding und Theme berücksichtigen;
- Dark Mode als primäres Design prüfen;
- Farben zentral über Theme-Tokens definieren;
- ausreichenden Kontrast und Lesbarkeit sicherstellen;
- einheitliche Abstände, Rundungen, Icons und Typografie;
- keine übermäßigen Animationen;
- flüssiges Scrollen bei vielen Charakteren und Chats;
- barrierearme Touch-Ziele und Screenreader-Beschriftungen.

Die Referenzbilder sind ein UX-Vorbild, keine Aufforderung, fremde Markenlogos, Premium-Badges oder fremde App-Assets zu kopieren.

# 9. Datenmodell und technische Integration

Zuerst bestehende Datenstrukturen untersuchen. Keine parallelen Datenmodelle ohne Notwendigkeit schaffen.

Benötigte Informationen:
- Charakter-ID;
- Anzeigename;
- Avatar-/Bildreferenz;
- Kurzbeschreibung;
- Tags;
- Favoritenstatus;
- Charaktertyp (eigener Charakter/Vorlage);
- letzter Verwendungszeitpunkt;
- Chat-ID(s);
- letzter Nachrichtenzeitpunkt;
- letzte Nachrichten-Vorschau;
- ungelesen-Status, sofern vorhanden;
- Archiv-/Anheftstatus, sofern vorhanden.

Mögliche Komponenten:
- `CharacterListScreen`
- `CharacterCard`
- `CharacterSearchBar`
- `CharacterFilterSheet`
- `CharacterDetailScreen`
- `ChatListScreen`
- `ChatListItem`
- `ChatScreen`
- `ChatTopBar`
- `ChatActionsMenu`
- `CharacterNavigationCoordinator`
- `CharacterRepository`
- `ChatRepository`

Die Namen sind Vorschläge. Vorhandene Komponenten bevorzugt erweitern.

## 9.1 Datenkonsistenz
- Avatar und Name müssen in Charakterübersicht, Chatübersicht, Chatkopf und Detailansicht aus derselben Charakterquelle kommen.
- Änderungen am Charakterbild oder Namen müssen überall konsistent erscheinen.
- Chatvorschau muss aus der tatsächlich letzten Nachricht stammen.
- Gelöschte oder archivierte Chats müssen korrekt aus der Übersicht verschwinden.
- Profilnavigation darf keine Chatdaten verändern.

# 10. Performance und Offlinebetrieb

- Alle Listen lokal laden.
- Bei vielen Charakteren Lazy-Loading/virtuelle Listen verwenden.
- Bilder lokal cachen und angemessen skalieren.
- Keine unnötigen Bild-Neuladungen beim Tabwechsel.
- Suche und Filter ohne Cloud durchführen.
- Chatliste bei großen Verläufen performant halten.
- App muss im Flugmodus nutzbar bleiben.
- Keine externen Analytics- oder Tracking-Aufrufe ergänzen.

# 11. Tests

## Navigation
1. Charakterübersicht öffnen.
2. Karte auswählen und Detailseite öffnen.
3. Chat starten.
4. Im Chat Avatar anklicken.
5. Detailseite öffnen.
6. Zurück zum exakt gleichen Chat und Scrollpunkt.
7. App-Neustart und Wiederherstellung des letzten Navigationszustands prüfen, soweit vorgesehen.

## Charakterübersicht
- Suche nach Namen;
- Suche nach Tags;
- Filter;
- Sortierung;
- Favoriten;
- leere Liste;
- sehr viele Charakterkarten;
- fehlendes Avatarbild.

## Chatübersicht
- mehrere Chats;
- korrekte Sortierung;
- korrekte Nachrichtenvorschau;
- langer Charaktername;
- lange letzte Nachricht;
- fehlender Avatar;
- archivierter Chat;
- gelöschter Chat;
- keine Chats.

## Chatansicht
- kleine Kopfzeile;
- Avatar und Name führen zum selben Profil;
- Tastatur verdeckt Eingabe nicht;
- lange Nachrichten;
- laufende Generierung;
- Navigieren zum Profil und zurück;
- Scrollposition bleibt erhalten.

## Datenkonsistenz
- Charaktername ändern und alle Ansichten prüfen;
- Avatar ändern und alle Ansichten prüfen;
- Charakter löschen und abhängige Chats gemäß definierter Löschlogik behandeln;
- Chat löschen ohne Charakterprofil zu löschen;
- mehrere Charaktere mit ähnlichen Namen unterscheiden.

# 12. Entwicklungsphasen

## Phase A – Repository-Audit
Noch keine Implementierung.

Claude prüft:
- aktuelle Navigation;
- vorhandene Home-/Charakter-/Chat-Screens;
- Charakterdaten und Avatarverwaltung;
- Chatdaten und Nachrichtenpreview;
- Routing und Backstack;
- Theme und UI-Komponenten;
- lokale Datenbank und Repositories;
- bestehende Tests.

Ergebnis:
- Ist-Zustand;
- vorhandene Screens und Komponenten;
- fehlende Funktionen;
- Wiederverwendungsmöglichkeiten;
- Risiken;
- konkrete Dateien/Klassen;
- Vorschlag der Navigationsstruktur.

## Phase B – UI-Konzept
- mobile Wireframes oder Screenspezifikation für alle vier Ansichten;
- Navigationsfluss;
- Zustände für leere/geladene/fehlerhafte Listen;
- Theme- und Komponentenregeln;
- Beschreibung des Zurück-Verhaltens.

## Phase C – Umsetzung nach Freigabe
1. Hauptnavigation;
2. Charakterübersicht;
3. Chatübersicht;
4. kompakte Chatkopfzeile;
5. Charakterdetailseite;
6. Profilnavigation aus Chat;
7. Suche, Filter und Favoriten;
8. Datenkonsistenz und Performance.

## Phase D – Tests und Abnahme
- Testmatrix vollständig ausführen;
- Offlinebetrieb prüfen;
- Screenshots der fertigen Ansichten erstellen;
- Abweichungen zur Spezifikation dokumentieren;
- Abschlussbericht erstellen.

# 13. Konkreter Startauftrag an Claude

Analysiere den aktuellen VERA-Repository-Stand und vergleiche ihn mit den vier bereitgestellten Referenzscreenshots.

Erstelle zuerst:
1. eine Bestandsaufnahme der bestehenden Navigation und Screens;
2. eine Zuordnung, welche Komponenten weiterverwendet werden können;
3. ein konkretes UI-Konzept für Charakterübersicht, Chatübersicht, kompakte Chatkopfzeile und Charakterdetailseite;
4. einen Navigationsplan mit Backstack-Verhalten;
5. einen Datenfluss für Charakterdaten und Chatvorschau;
6. eine Liste aller notwendigen Dateien und Änderungen;
7. eine Test- und Abnahmematrix.

**Noch keine Implementierung und keine Datenbankmigration ohne Freigabe.**

# 14. Definition of Done

Die Funktion ist fertig, wenn:
- eine eigene Charakterübersicht vorhanden ist;
- eine eigene Chatübersicht vorhanden ist;
- Chatansicht oben nur einen kleinen Avatar und den Namen zeigt;
- Tippen auf Avatar oder Namen die vollständige Charakteransicht öffnet;
- die Charakteransicht aus allen Einstiegspunkten identisch aufgebaut ist;
- Chat starten/weiterchatten korrekt funktioniert;
- Zurück aus der Charakteransicht zum unveränderten Chat führt;
- Suche, Filter und Listen auch bei vielen Einträgen performant bleiben;
- Daten in allen Ansichten konsistent sind;
- UI auf dem OPPO im Hochformat sauber funktioniert;
- alles lokal und offline nutzbar bleibt.

**Leitgedanke:** Die Charakterübersicht dient zum Entdecken und Auswählen. Die Chatübersicht dient zum schnellen Wiederaufnehmen von Gesprächen. Der Chat selbst bleibt auf die Unterhaltung konzentriert. Die vollständigen Charakterdetails sind jederzeit über den kleinen Avatar und Namen oben erreichbar.
