# VERA – Entwicklungsauftrag: Character Image Management & Image Import 2.0
## Zuverlässiger Bildimport, lokale Galerie, Charakterzuordnung und verständliche Fehlerbehandlung

**Priorität:** Hoch  
**Bereich:** Android-Bildauswahl, URI-Verarbeitung, Bilddekodierung, lokale Speicherung, Charakterprofile und Galerie  
**Vorgehen:** Zuerst vollständiges Audit und Reproduktion. Keine Codeänderungen ohne Freigabe.

---

## 1. Ziel

Die Bildverwaltung von VERA soll zuverlässig und nachvollziehbar funktionieren. Charakterbilder müssen sich importieren, dauerhaft lokal speichern, in der Galerie anzeigen, auswählen und wieder entfernen lassen.

Die bereitgestellten Screenshots zeigen zwei konkrete Fehlermeldungen:

- Im Bereich „Aussehen und Bilder“: **„Das Bild konnte nicht gelesen werden.“**
- In der Charakterübersicht: **„Bild nicht übernommen (unlesbar oder schon 30 Bilder).“**

Gleichzeitig zeigt die Galerie „Noch keine Bilder“. Aus den Screenshots allein lässt sich nicht erkennen, ob die Datei tatsächlich unlesbar ist, ob der Zugriff auf die ausgewählte Datei verloren geht oder ob die Begrenzung von 30 Bildern greift. Claude muss die tatsächliche Ursache im Code und anhand reproduzierbarer Tests feststellen.

## 2. Sichtbare Ausgangssituation

### Screenshot A – Aussehen und Bilder
- Charakter: Lena, 29.
- Feld „Aussehen (für die KI)“ enthält eine Beschreibung.
- Bildbereich zeigt „Kein Bild“.
- Nach Bildauswahl erscheint „Das Bild konnte nicht gelesen werden.“
- Speichern ist deaktiviert bzw. nicht möglich.

### Screenshot B – Charakterübersicht
- Charakter: Lena, 29.
- Galerie zeigt „Noch keine Bilder“.
- Hinweis: „Bilder bleiben auf dem Gerät und werden nie als Nachricht verschickt.“
- Fehlermeldung: „Bild nicht übernommen (unlesbar oder schon 30 Bilder).“

**Wichtig:** Die Screenshots sind Symptome, kein Beweis für eine bestimmte technische Ursache. Nicht vorschnell nur das Dateiformat oder nur das 30-Bilder-Limit verantwortlich machen.

## 3. Gewünschtes Nutzerverhalten

Der Nutzer soll ein Bild über die Android-Bildauswahl auswählen können. VERA soll es anschließend:
1. zuverlässig lesen,
2. auf technische Eignung prüfen,
3. bei Bedarf in ein unterstütztes internes Format umwandeln,
4. lokal und dauerhaft speichern,
5. dem ausgewählten Charakter zuordnen,
6. in der Galerie anzeigen,
7. für das Charakterprofil bzw. die KI-Bildreferenz verfügbar machen.

Der Nutzer muss eine klare Rückmeldung erhalten, ob der Import erfolgreich war. Bei einem Fehler muss die Meldung erklären, was fehlgeschlagen ist und was er tun kann.

## 4. Vollständiges Audit des Importpfads

Claude soll den gesamten Weg vom Antippen von „Bild auswählen“ bis zur Anzeige in der Galerie verfolgen.

Zu prüfen:

- verwendeter Android Photo Picker bzw. `ACTION_OPEN_DOCUMENT` oder vorhandener Auswahlmechanismus,
- erhaltene `content://`-URI,
- Berechtigungen und persistierbare URI-Rechte,
- Lebensdauer des URI-Zugriffs,
- Zugriff nach Activity-/Prozess-Neustart,
- tatsächliches Öffnen des InputStreams,
- Umgang mit `ContentResolver`,
- MIME-Type-Erkennung,
- Dateiendung im Verhältnis zum tatsächlichen Inhalt,
- Dateigröße und Bildabmessungen,
- Dekodierung und Fehlerfälle,
- Bildkonvertierung und Komprimierung,
- lokale Ablage und Datenbankeintrag,
- Zuordnung zur Character-ID,
- Aktualisierung der Galerie und des Profilbildes.

Keine Annahmen ohne Nachweis. Konkrete Klassen, Methoden und Dateipfade im Auditbericht nennen.

## 5. Unterstützte Formate und Dekodierung

Die Importstrecke soll gängige Bildformate zuverlässig behandeln.

Mindestens prüfen und testen:
- JPEG / JPG,
- PNG,
- WebP,
- HEIF / HEIC, soweit auf dem Zielgerät bzw. über die verwendete Bibliothek unterstützt.

Anforderungen:
- MIME-Type nicht ausschließlich aus der Dateiendung ableiten.
- Fehlerhafte, beschädigte oder unvollständige Dateien sicher erkennen.
- Nicht unterstützte Formate verständlich melden.
- Große Bilder nicht unkontrolliert vollständig in den Arbeitsspeicher laden.
- Bildabmessungen vor der vollständigen Dekodierung prüfen.
- Bei Bedarf mit geeigneter Sampling-/Downsampling-Strategie arbeiten.
- EXIF-Ausrichtung berücksichtigen.
- Transparenz bei PNG/WebP korrekt behandeln.
- Farbprofil-/Orientierungsprobleme prüfen.
- Konvertierung in ein einheitliches internes Format nur dann durchführen, wenn Qualität und Transparenzanforderungen berücksichtigt werden.

Das interne Zielformat und die maximal sinnvolle Bildgröße sollen nach Prüfung der vorhandenen Architektur festgelegt werden. Nicht ohne Benchmark eine willkürliche Komprimierung einbauen.

## 6. Dauerhafte lokale Speicherung

Die Galerie darf nicht nur auf einen temporären URI verweisen, dessen Zugriff später verloren geht.

Anforderungen:
- importierte Bilddatei in den vorgesehenen privaten App-Speicher kopieren oder sicher in der bestehenden lokalen Speicherarchitektur ablegen,
- dauerhafte interne Referenz bzw. eindeutige Asset-ID speichern,
- Datenbankeintrag und Dateiablage konsistent halten,
- Dateinamen kollisionsfrei erzeugen,
- unvollständige Importe bei Fehlern aufräumen,
- verwaiste Dateien und verwaiste Datenbankeinträge erkennen und behandeln,
- Galerie nach App-Neustart zuverlässig wiederherstellen,
- keine Cloud-Übertragung und keine externe Bildübermittlung.

Wenn VERA bereits eine lokale Medienverwaltung besitzt, diese zuerst prüfen und erweitern statt eine zweite parallele Ablage zu schaffen.

## 7. Charakterzuordnung und Trennung

Jedes Bild muss eindeutig dem richtigen Charakter zugeordnet sein.

Mindestens prüfen:
- `characterId`,
- eindeutige `imageId` bzw. `assetId`,
- Speicherpfad oder lokale Asset-Referenz,
- Erstellungszeitpunkt,
- optionaler Bildtyp bzw. Verwendungszweck,
- Status der Verarbeitung.

Verbindliche Regeln:
- Bilder von Lena dürfen nicht in Maras Galerie erscheinen.
- Bilder von Mara dürfen nicht in Lenas Galerie erscheinen.
- Ein Charakterwechsel darf keine Bildreferenzen des vorherigen Charakters übernehmen.
- Löschen eines Bildes darf nicht versehentlich andere Charakterbilder entfernen.
- Ein Profilbild und ein Galerieelement müssen klar unterschieden werden, sofern die bestehende Architektur beides unterstützt.

## 8. Galerie und Bildverwaltung

Die Galerie soll nach erfolgreichem Import sofort aktualisiert werden.

Zu prüfen und umzusetzen, sofern noch nicht vorhanden:
- importiertes Bild als Vorschau anzeigen,
- mehrere Bilder verwalten,
- Bild als Profil-/Referenzbild auswählen,
- einzelne Bilder entfernen,
- verständliche Anzeige bei leerer Galerie,
- Ladezustand und Fehlerzustand unterscheiden,
- nach App-Neustart korrekten Bestand anzeigen,
- Duplikate erkennen oder bewusst zulassen und dokumentieren.

### 8.1 Begrenzung auf 30 Bilder

Im Screenshot wird ein Limit von 30 Bildern erwähnt. Claude soll untersuchen:
- wo diese Grenze definiert ist,
- ob sie fachlich oder technisch begründet ist,
- ob sie pro Charakter oder global gilt,
- ob ein Import fälschlich als Limitüberschreitung behandelt wird,
- ob die UI den tatsächlichen Fehlergrund kennt.

Das Limit nicht einfach entfernen oder erhöhen, ohne Speicherbedarf, Modellkontext und UI-Auswirkungen zu prüfen.

Wenn das Limit bestehen bleibt:
- Anzahl der bereits vorhandenen Bilder korrekt zählen,
- Import bei Erreichen der Grenze verhindern,
- eine eindeutige Meldung anzeigen, z. B. „Du hast bereits 30 Bilder für diesen Charakter gespeichert.“
- bei einem unlesbaren Bild eine andere, konkrete Meldung anzeigen.

## 9. Verständliche Fehlerbehandlung

Die aktuelle Sammelmeldung „unlesbar oder schon 30 Bilder“ ist zu ungenau.

Fehlerzustände müssen getrennt werden, beispielsweise:
- `PERMISSION_DENIED` – kein Zugriff auf die ausgewählte Datei.
- `URI_ACCESS_FAILED` – URI kann nicht mehr geöffnet werden.
- `UNSUPPORTED_FORMAT` – Format nicht unterstützt.
- `DECODE_FAILED` – Bild beschädigt oder nicht dekodierbar.
- `FILE_TOO_LARGE` – Datei überschreitet eine definierte Grenze.
- `INVALID_DIMENSIONS` – Bildabmessungen ungültig oder nicht unterstützt.
- `CHARACTER_IMAGE_LIMIT_REACHED` – Bildlimit erreicht.
- `STORAGE_FAILED` – lokales Speichern fehlgeschlagen.
- `DATABASE_FAILED` – Metadaten konnten nicht gespeichert werden.
- `UNKNOWN_IMPORT_ERROR` – unerwarteter Fehler.

Die UI soll verständliche deutsche Meldungen zeigen. Technische Details gehören in ein datensparsames Diagnoseprotokoll, nicht in die normale Benutzeroberfläche.

Beispiele:
- „Auf diese Bilddatei kann nicht zugegriffen werden. Bitte wähle sie erneut aus.“
- „Dieses Bildformat wird nicht unterstützt.“
- „Das Bild ist beschädigt und konnte nicht geöffnet werden.“
- „Du hast bereits 30 Bilder für diesen Charakter gespeichert.“
- „Das Bild konnte nicht lokal gespeichert werden. Bitte versuche es erneut.“

Keine Sammelfehlermeldung für unterschiedliche Ursachen.

## 10. Bildverarbeitung für KI und Charakterprofil

Die Bildverwaltung muss zwischen Bilddatei, Galerieanzeige und KI-Verwendung unterscheiden.

Claude soll feststellen:
- welche Bilder nur in der Galerie angezeigt werden,
- welches Bild als Charakterreferenz dient,
- ob mehrere Referenzbilder an das lokale Modell übergeben werden,
- ob die Bildbeschreibung im Feld „Aussehen (für die KI)“ unabhängig vom Bild gespeichert wird,
- wie die App mit einem Charakter ohne Bild umgeht.

Keine Bilddatei automatisch als Chatnachricht versenden. Die im Screenshot angezeigte Zusicherung, dass Bilder lokal bleiben und nicht als Nachricht verschickt werden, muss technisch überprüft und eingehalten werden.

Keine stillschweigende Cloud-Verarbeitung. Der gesamte Bildimport und die Speicherung müssen mit der Offline-Anforderung von VERA vereinbar sein.

## 11. Performance und Speicher

Auf dem Zielgerät testen:
- große Fotos,
- hochauflösende Smartphone-Bilder,
- mehrere Bilder hintereinander,
- langsame Speicherzugriffe,
- wenig freier Speicher,
- App-Wechsel während des Imports,
- Prozessabbruch während des Imports.

Anforderungen:
- keine unnötigen Full-Resolution-Bitmaps im Speicher halten,
- Vorschauauflösungen passend erzeugen,
- Originale nur aufbewahren, wenn es einen konkreten Zweck gibt,
- Speicherbedarf transparent und nachvollziehbar verwalten,
- keine UI-Blockade während Import oder Verarbeitung,
- Importfortschritt anzeigen, wenn die Verarbeitung spürbar dauert.

Konkrete Grenzwerte erst nach Analyse und Messung festlegen.

## 12. Automatisierte Testfälle

Mindestens folgende Tests erstellen:

### Test A – JPEG-Import
Ein gültiges JPG auswählen.
Erwartung: Import erfolgreich, Galerie zeigt Bild, Bild bleibt nach Neustart vorhanden.

### Test B – PNG-Import
Ein gültiges PNG auswählen.
Erwartung: Import erfolgreich, Transparenz bleibt korrekt erhalten.

### Test C – WebP-Import
Ein gültiges WebP auswählen.
Erwartung: Import erfolgreich oder klare Formatmeldung, abhängig von der tatsächlich unterstützten Implementierung.

### Test D – HEIC/HEIF
Ein gültiges HEIC-Bild auswählen.
Erwartung: auf dem Zielgerät korrekt dekodieren oder verständlich als nicht unterstützt melden; kein Absturz.

### Test E – URI-Zugriff nach Prozesswechsel
Bild auswählen, App-Prozess beenden und Galerie erneut öffnen.
Erwartung: lokal gespeichertes Bild bleibt verfügbar, kein erneuter Zugriff auf einen abgelaufenen temporären URI erforderlich.

### Test F – beschädigte Datei
Eine absichtlich beschädigte Bilddatei auswählen.
Erwartung: sauberer Fehlerzustand, kein Absturz und kein unvollständiger Galerieeintrag.

### Test G – sehr große Bilddatei
Ein hochauflösendes Bild importieren.
Erwartung: keine Out-of-Memory-Fehler, kontrollierte Verarbeitung.

### Test H – 30-Bilder-Grenze
Grenze gezielt testen.
Erwartung: korrekte Zählung und eindeutige Limitmeldung; kein falscher Decode-Fehler.

### Test I – Charaktertrennung
Bilder für Lena und Mara importieren.
Erwartung: jede Galerie zeigt ausschließlich die zugehörigen Bilder.

### Test J – App-Neustart
Mehrere Bilder importieren und App vollständig neu starten.
Erwartung: Galerie und Profilreferenzen bleiben korrekt.

### Test K – Speicherfehler
Speicherzugriff bzw. Schreibvorgang kontrolliert fehlschlagen lassen.
Erwartung: verständliche Meldung, keine inkonsistenten Datenbank- oder Dateireste.

### Test L – mehrfaches Antippen
Importaktion schnell mehrfach auslösen.
Erwartung: keine unkontrollierten doppelten Importe oder doppelten Datenbankeinträge.

### Test M – Bild löschen
Ein Bild aus der Galerie entfernen.
Erwartung: nur das ausgewählte Bild wird entfernt; keine fremden Charakterbilder und keine anderen Referenzen werden beschädigt.

## 13. Datenschutz und Offline-Anforderung

Verbindlich:
- Bilder bleiben lokal auf dem Gerät.
- Keine automatische Übertragung an externe Server.
- Keine Bild-URLs oder externen Speicherorte als Ersatz für lokale Speicherung.
- Keine privaten Bildinhalte in Produktionslogs.
- Diagnoseprotokolle enthalten nur erforderliche technische Metadaten.
- Berechtigungen nach dem Prinzip der geringsten erforderlichen Rechte.
- Keine unnötige Berechtigung für den gesamten Gerätespeicher, wenn der Android Photo Picker ausreicht.

Die tatsächlichen Netzwerkpfade der Bildverarbeitung prüfen. Die Aussage „Bilder bleiben auf dem Gerät“ darf nur dann in der UI stehen, wenn sie technisch zutrifft.

## 14. Technische Bestandsaufnahme

Vor Änderungen folgende Bereiche konkret lokalisieren:
- Android Photo Picker / Dateiauswahl,
- Activity Result API,
- URI- und Permission-Verarbeitung,
- `ContentResolver`-Zugriff,
- Bilddecoder und Konvertierung,
- lokale Dateiablage,
- Datenbank und Medienmetadaten,
- Charakterprofil und Galerie-UI,
- Bildlimit,
- Fehlerzustände und UI-Meldungen,
- App-Neustart und Wiederherstellung,
- Netzwerk- und Offline-Verhalten.

Der Auditbericht muss konkrete Dateipfade, Klassen, Methoden, Datenmodelle und den tatsächlichen Datenfluss nennen.

## 15. Vorgehen für Claude

### Phase 1 – Audit und Fehlerreproduktion (keine Codeänderungen)
1. Den Bildimport vom UI-Ereignis bis zur Galerie vollständig verfolgen.
2. Beide Screenshot-Fehler als getrennte Fehlerfälle analysieren.
3. URI-Zugriff, Berechtigungen und Lebensdauer untersuchen.
4. Format- und Dekodierungsunterstützung prüfen.
5. Speicher- und Datenbankablage untersuchen.
6. Charakterzuordnung und 30-Bilder-Limit prüfen.
7. Galerieaktualisierung und Wiederherstellung nach Neustart untersuchen.
8. Offline- und Datenschutzverhalten nachweisen.
9. Ursache(n) mit konkreten Codebelegen dokumentieren.
10. Minimalinvasiven Korrekturplan und Testmatrix erstellen.

**Danach anhalten und den Auditbericht zur Freigabe vorlegen. Keine Implementierung.**

### Phase 2 – Umsetzung nach Freigabe
Nur nachgewiesene Fehler beheben. Bestehende Medienverwaltung möglichst erweitern, statt unnötig ein zweites System einzubauen.

### Phase 3 – Tests und Abschlussbericht
- alle Testfälle ausführen,
- Ergebnisse auf dem Zielgerät dokumentieren,
- Speicher- und Performanceverhalten messen,
- Charaktertrennung nachweisen,
- Offline-Verhalten überprüfen,
- geänderte Dateien und Datenbankmigrationen auflisten,
- bekannte Einschränkungen offen benennen.

## 16. Definition of Done

Die Funktion gilt erst als abgeschlossen, wenn:
- unterstützte Bilder zuverlässig importiert werden,
- Fehlerursachen getrennt und verständlich angezeigt werden,
- Bilder dauerhaft lokal gespeichert bleiben,
- Galerie und Profil nach App-Neustart korrekt angezeigt werden,
- Charakterbilder strikt getrennt bleiben,
- die 30-Bilder-Grenze korrekt behandelt wird,
- keine unvollständigen Importe zurückbleiben,
- keine unnötigen Berechtigungen oder Cloud-Übertragungen stattfinden,
- alle automatisierten Tests erfolgreich sind.

**Leitgedanke:** Ein Bild auswählen muss einfach funktionieren. Wenn es nicht funktioniert, muss VERA genau sagen können, warum – ohne Datenverlust und ohne Rätselraten.
