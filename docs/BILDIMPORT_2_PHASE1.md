# Bildimport 2.0 – Phase 1: Audit (ohne Codeänderung)

Stand: 2026-12-10, Code-Stand `main` nach PR #66 (bc7f028). Auftrag: `docs/briefs/VERA_Character_Image_Management_Image_Import_2_0_Auftrag.md`.
In dieser Phase wurde **kein App-Code geändert**. Auf dem Handy konnte noch nichts nachgestellt werden (siehe Abschnitt 6).

## 1. Kurz gesagt

- Beide Fehlermeldungen haben **dieselbe Ursache**: Die App liest Bilder mit der alten Android-Schnittstelle `BitmapFactory.decodeStream`. Diese meldet bei jedem Problem nur „nichts“ (`null`), ohne Grund. Die App macht daraus eine Sammelmeldung.
- Das **30-Bilder-Limit ist bei Lena sehr wahrscheinlich nicht die Ursache**: Das Profilbild unter „Aussehen und Bilder“ hat gar kein Limit und scheitert trotzdem. Und die Galerie zeigt „Noch keine Bilder“.
- Ein **Rechte- oder Zugriffsproblem ist ebenfalls ausgeschlossen**: Ein solcher Fehler würde eine Ausnahme werfen, die der Code nicht abfängt. Die App wäre dann abgestürzt, statt eine Meldung zu zeigen.
- Übrig bleibt: **`BitmapFactory` kann die Datei nicht entschlüsseln.** Typische Gründe sind ein Format, das diese alte Schnittstelle über einen Datenstrom nicht sicher kann (z. B. HEIC/HEIF mit 10 Bit oder HDR, AVIF), oder eine Datei, die gar kein echtes Bild ist (z. B. abgebrochener Download). Welcher Fall genau vorliegt, lässt sich erst mit dem Testbild bzw. einer Diagnose auf dem Handy sagen.
- Die Lösung ist die neuere Schnittstelle `ImageDecoder` (gibt es ab Android 9, VERA verlangt mindestens Android 12). Sie kann mehr Formate, dreht Fotos automatisch richtig (EXIF) und nennt bei Fehlern den Grund.
- Nebenbei gefunden: ein **zweiter Fehler**, der heute verdeckt ist. Klappt der Import des Profilbilds, geht es beim nächsten „Speichern“ im Editor wieder verloren (B6).

## 2. Der Weg eines Bildes durch die App (Ist-Zustand)

### 2.1 Profilbild und Stimmungsbilder („Aussehen und Bilder“)
| Schritt | Ort im Code | Was passiert |
|---|---|---|
| Antippen „Bild auswählen“ | `app/.../settings/CharacterEditScreen.kt:355–359` | Neuer Charakter wird vorher gespeichert, dann Android-**Photo-Picker** (`PickVisualMedia`, nur Bilder) |
| Ergebnis | `CharacterEditScreen.kt:136–138` | `chars.importAvatar(original.id, uri)`; bei `false` → „Das Bild konnte nicht gelesen werden.“ |
| Lesen | `app/.../data/Characters.kt:271–279` `decodeScaled()` | `openInputStream` → `BitmapFactory.decodeStream` (erst nur Größe, dann verkleinert, max. 1536 px). Jeder Fehler → `null` |
| Speichern | `Characters.kt:255–262` `importAvatar()` | PNG (Qualität 100) nach `files/avatars/<id>.png`, Feld `avatar_file` in Tabelle `characters` |
| Stimmungsbilder | `Characters.kt:49–54` `importExpression()` | gleiches Lesen (max. 1024 px), PNG nach `files/avatars/<id>__<ausdruck>.png`, ohne DB-Eintrag |
| Anzeige nach Neustart | `Characters.kt:63–80` `refresh()` | lädt Datei über `avatar_file` |

### 2.2 Galerie (Charakterübersicht/Profilseite)
| Schritt | Ort im Code | Was passiert |
|---|---|---|
| Antippen „＋ Bild“ | `app/.../characters/GallerySection.kt:53–62` | **Dateiauswahl** (`OpenDocument`, `image/*`) – also ein anderer Auswahldialog als beim Profilbild |
| Ergebnis | `GallerySection.kt:55` | `gallery.add(id, uri)`; bei `false` → „Bild nicht übernommen (unlesbar oder schon 30 Bilder).“ |
| Prüfen + Lesen | `app/.../data/Gallery.kt:29–37` `add()` | erst Limit (`MAX = 30`, je Charakter), dann dieselbe `decodeScaled`-Logik (Kopie, `Gallery.kt:55–63`) |
| Speichern | `Gallery.kt:33–36` | JPEG 90 % in `files/galerie/<id>/<zufall>.jpg` über `.tmp`-Datei und Umbenennen. **Keine Datenbank** – die Galerie ist nur der Ordner |
| Anzeige | `Gallery.kt:23–26`, `46–53` | listet `*.jpg` im Ordner, Vorschau 320 px, groß 1536 px |
| Entfernen | `Gallery.kt:39–41` | löscht genau eine Datei im Ordner dieses Charakters |

## 3. Befunde mit Belegen

**B1 – Sammelfehler statt Grund (Ursache beider Meldungen).**
`decodeScaled()` gibt in vier verschiedenen Fällen `null` zurück: kein Datenstrom (`Characters.kt:274`), Größe nicht lesbar (`:275`), Bild nicht lesbar (`:278`), und in der Galerie zusätzlich das Limit (`Gallery.kt:31`). Die Oberfläche kennt nur `true/false`. Der eigentliche Grund geht verloren.

**B2 – Ursache liegt beim Entschlüsseln, nicht bei Rechten oder Limit.**
- Keine der beiden Stellen fängt Ausnahmen ab (`scope.launch { … }` ohne `try`/`runCatching`). Fehlende Rechte (`SecurityException`) oder ein abgelaufener Link (`FileNotFoundException`) würden die App abstürzen lassen. Die Meldung erscheint aber – also kam keine Ausnahme.
- Das Profilbild hat kein Limit und scheitert trotzdem. Beide Wege teilen nur das Lesen mit `BitmapFactory`.
- Schluss: `BitmapFactory.decodeStream` liefert für dieses Bild `null`. Das passiert, wenn es das Format über einen Datenstrom nicht erkennt oder die Datei kein gültiges Bild ist.
- Offen bis zum Gerätetest: welches Format Lenas Bild genau hat (Abschnitt 6).

**B3 – Limitprüfung zählt falsch.** `Gallery.kt:31` zählt **alle** Dateien im Ordner (auch liegengebliebene `.tmp`-Dateien), angezeigt werden nur `*.jpg` (`:24`). Theoretisch kann die Galerie leer aussehen und trotzdem „voll“ sein. Bei Lena unwahrscheinlich, weil `.tmp` nur nach erfolgreichem Lesen entsteht, aber es ist ein echter Fehler.

**B4 – Fotos können verdreht ankommen.** `BitmapFactory` beachtet die EXIF-Drehung nicht. Hochkant-Fotos aus der Kamera landen dann quer. Es gibt nirgends eine Drehung im Code.

**B5 – Unaufgeräumte Reste und Abstürze bei Speicherfehlern.** Schlägt das Schreiben fehl (Speicher voll), wirft `compress`/`outputStream` eine Ausnahme → Absturz, `.tmp` bleibt liegen (`Gallery.kt:35`). Beim Profilbild wird direkt in die Zieldatei geschrieben (`Characters.kt:258`), ein Abbruch hinterlässt eine halbe Datei.

**B6 – Profilbild geht beim Speichern wieder verloren (heute verdeckt).** Der Editor merkt sich den Charakter beim Öffnen (`CharacterEditScreen.kt:78`, `original`). `importAvatar` trägt danach `avatar_file` in die Datenbank ein. Beim Tippen auf „Speichern“ baut `validated()` den Datensatz aus dem alten `original` (`:146`, `avatarFile` noch leer) und `upsertCharacter` überschreibt `avatar_file` (`core/memory/.../ChatRepository.kt:35`). Nach dem nächsten Neustart fehlt das Bild. Betrifft jeden Charakter, der beim Öffnen des Editors noch kein Bild hatte – also genau Lena.

**B7 – „Speichern“ ist beim Bildimport nicht der Weg.** Der Bildimport speichert sofort und ändert nichts am „ungespeichert“-Zustand (`:532`). Dass „Speichern“ im Screenshot ausgegraut ist, ist also normales Verhalten, kein Fehler.

**B8 – Zugriff auf die gewählte Datei ist in Ordnung.** Beide Auswahldialoge geben eine vorübergehende Leseerlaubnis. VERA kopiert das Bild sofort in den eigenen Speicher und braucht den Link danach nie wieder. Dauerhafte Rechte (`takePersistableUriPermission`) sind deshalb nicht nötig. Nach Neustart wird nur aus dem App-Ordner gelesen.

**B9 – Zwei verschiedene Auswahldialoge.** Profilbild: Photo-Picker. Galerie: Dateimanager. Das ist verwirrend und der Dateimanager zeigt auch Bilder aus Cloud-Apps. Einheitlich der Photo-Picker wäre einfacher.

**B10 – Charaktertrennung ist sauber.** Galerie je Charakter in eigenem Ordner (`Gallery.kt:21`), Entfernen nur im eigenen Ordner mit bereinigtem Namen (`:40`), Löschen eines Charakters räumt Profilbild, Stimmungsbilder und Galerie weg (`Characters.kt:238–250`). Duplizieren und Export nehmen keine Bilder mit. Kein Weg gefunden, über den Lenas Bilder bei Mara erscheinen.

**B11 – Profilbild und Galerie sind getrennt.** Ein Galeriebild lässt sich heute nicht als Profilbild wählen. Doppelte Bilder werden nicht erkannt (zweimal dasselbe Bild = zwei Einträge). Mehrfaches Antippen ist unkritisch, weil der Auswahldialog immer nur ein Ergebnis liefert.

**B12 – Datenschutz hält.**
- Kein Internet: Der Build prüft das fertige Manifest und bricht ab, wenn `INTERNET` oder Speicherrechte auftauchen (`app/build.gradle.kts:108–140`). Keine Speicherberechtigung nötig, weil nur Auswahldialoge genutzt werden.
- Bilder gehen nicht ins Modell: In den KI-Modulen (`ai/`, `conversation/`, `character/`) gibt es keinen Bildcode. Das Modell bekommt nur den Text aus „Aussehen (für die KI)“, der unabhängig vom Bild gespeichert wird (`characters.appearance`).
- Die Bilder gehen mit in die lokale `.vera`-Sicherung (ganzer App-Ordner, Datei wählt der Nutzer selbst). Das ist gewollt und bleibt auf dem Gerät.
- Die Aussage „Bilder bleiben auf dem Gerät und werden nie als Nachricht verschickt“ stimmt also technisch.

**B13 – Speicherbedarf.** Profilbild als PNG mit 1536 px kann 3–6 MB groß werden, jedes Stimmungsbild bis ca. 2–3 MB. Alle Profil- und Stimmungsbilder werden beim Start voll in den Arbeitsspeicher geladen (`Characters.kt:69–77`). Bei wenigen Charakteren unkritisch, sollte aber mit JPEG/WebP und kleinerer Größe sparsamer werden. Galerie (JPEG 90 %, 1536 px, ca. 0,3–0,8 MB je Bild, max. 30) ist vertretbar. Echte Werte erst nach Messung.

## 4. Woher kommt das 30-Bilder-Limit?
Festgelegt in `Gallery.kt:66` (`MAX = 30`), beschlossen in `docs/LIVIA_PLAN.md` §1 („Maximal 30 Bilder je Figur“). Gilt je Charakter, nicht gesamt. Es ist eine Produktentscheidung zum Schutz des Speichers, kein technischer Zwang. Vorschlag: so lassen, aber richtig zählen (nur echte Bilder) und mit eigener Meldung.

## 5. Korrekturplan (Phase 2, erst nach Freigabe)

Ziel: die vorhandene Ablage erweitern, keine zweite bauen, **keine Datenbankmigration nötig**.

| Nr. | Was | Behebt |
|---|---|---|
| P1 | Ein gemeinsamer `ImageImporter` für Profilbild, Stimmungsbilder und Galerie statt zwei Kopien von `decodeScaled`. Lesen mit `ImageDecoder` (Größe vorab prüfen, verkleinern beim Lesen, EXIF-Drehung automatisch). `BitmapFactory` nur noch als Rückfall | B1, B2, B4 |
| P2 | Ergebnis mit Grund statt `true/false`: `PERMISSION_DENIED`, `URI_ACCESS_FAILED`, `UNSUPPORTED_FORMAT`, `DECODE_FAILED`, `FILE_TOO_LARGE`, `INVALID_DIMENSIONS`, `CHARACTER_IMAGE_LIMIT_REACHED`, `STORAGE_FAILED`, `UNKNOWN_IMPORT_ERROR`. Alle Ausnahmen abfangen, kein Absturz mehr. Deutsche Meldungen wie im Auftrag. (`DATABASE_FAILED` nur fürs Profilbild, weil die Galerie keine DB nutzt) | B1, B5 |
| P3 | Kleines Diagnoseprotokoll ohne Bildinhalt: Format laut Android, erkannter Dateityp aus den ersten Bytes, Größe in Pixeln und Bytes, Fehlercode. Sichtbar unter „Datenschutz/Diagnose“, damit Patrick es bei Problemen zeigen kann | Ursachenfindung |
| P4 | Speichern immer über `.tmp` + Umbenennen, bei Fehler aufräumen. Beim Start alte `.tmp`-Reste löschen. Limit zählt nur fertige Bilder | B3, B5 |
| P5 | Editor: `avatarFile` beim Speichern aus dem aktuellen Stand nehmen statt aus `original` | B6 |
| P6 | Galerie nutzt ebenfalls den Photo-Picker | B9 |
| P7 | Transparenz: Profil- und Stimmungsbilder bleiben PNG, wenn das Bild Transparenz hat, sonst JPEG. Galerie bleibt JPEG (Transparenz wird auf Weiß gelegt). Endgültige Größe nach Messung auf dem OPPO | B13 |
| P8 | Galerie: „Als Profilbild verwenden“ im großen Bild. Duplikate bewusst zulassen und so dokumentieren | B11 (Wunsch aus Auftrag §8) |
| P9 | Tests: JVM-Tests für Dateityp-Erkennung, Fehlerzuordnung, Limitzählung, Aufräumen, Charaktertrennung. Formattests (A–D, F, G) laufen als Gerätetest per Anleitung, weil die Cloud-Umgebung kein Android hat | Testmatrix |

Empfohlene Reihenfolge: P1–P5 zuerst (das repariert Lenas Fall), dann P6–P9.

## 6. Nachstellen: was noch fehlt

Die Ursache „`BitmapFactory` kann diese Datei nicht lesen“ ist durch den Code belegt. **Welches Format** Lenas Bild hat, kann ich ohne das Bild nicht sehen. Hilfreich von Patrick:
1. Woher kommt das Bild? (Kamera des OPPO, WhatsApp, Download aus dem Internet, KI-Bildgenerator, Screenshot)
2. Funktioniert ein **Screenshot** als Bild? (Screenshots sind PNG. Klappt das, ist das Format von Lenas Bild der Grund.)
3. Wenn möglich: das Bild selbst hier hochladen, dann prüfe ich das Format direkt.

Ohne diese Angaben liefert P3 die Antwort beim ersten Test nach Phase 2.

## 7. Testmatrix

| Test | Was | Wie geprüft | Erwartung |
|---|---|---|---|
| A | JPEG | Gerät | Import ok, nach Neustart da |
| B | PNG mit Transparenz | Gerät + JVM (Formatwahl) | Import ok, Transparenz im Profilbild erhalten |
| C | WebP | Gerät | Import ok |
| D | HEIC/HEIF (OPPO-Kamera, falls eingestellt) | Gerät | Import ok oder Meldung „Format nicht unterstützt“, kein Absturz |
| D2 | AVIF (z. B. aus Browser-Download) | Gerät | wie D |
| E | Bild wählen, App beenden, Galerie öffnen | Gerät | Bild da, kein Zugriff auf alten Link |
| F | Kaputte Datei (umbenannte Textdatei, halbes JPEG) | JVM + Gerät | „Das Bild ist beschädigt…“, kein Eintrag, kein Rest |
| G | Sehr großes Foto (≥ 50 MP) | Gerät | kein Absturz, Import in wenigen Sekunden |
| H | 30 Bilder, dann 31. | JVM + Gerät | „Du hast bereits 30 Bilder für diesen Charakter gespeichert.“ |
| I | Bilder für Lena und Mara | JVM + Gerät | jede Galerie nur eigene Bilder |
| J | Mehrere Bilder, Neustart | Gerät | Galerie und Profilbild unverändert |
| K | Schreibfehler simuliert | JVM | Meldung „konnte nicht lokal gespeichert werden“, keine Reste |
| L | Schnell mehrfach tippen | Gerät | kein Doppeleintrag ohne neue Auswahl |
| M | Ein Bild löschen | JVM + Gerät | nur dieses weg |
| N | Profilbild setzen, dann im Editor „Speichern“, Neustart | Gerät | Profilbild bleibt (B6) |
| O | Hochkant-Foto aus der Kamera | Gerät | richtig herum (B4) |

## 8. Offene Entscheidungen für Patrick
- **E1** Plan P1–P9 so freigeben? (Empfehlung: ja, P1–P5 zuerst)
- **E2** 30-Bilder-Limit je Charakter beibehalten? (Empfehlung: ja)
- **E3** Galerie auf den Photo-Picker umstellen? (Empfehlung: ja)

---

## 9. Phase 2 – umgesetzt (Freigabe Patrick 2026-12-10, „Freigeben mit Empfehlungen“)

| Plan | Umsetzung |
|---|---|
| P1 | `app/.../data/ImageImporter.kt`: ein Weg für Profilbild, Stimmungsbilder, Galerie. `ImageDecoder` mit Zielgröße, EXIF-Drehung, Software-Bitmap, unvollständige Datei = Fehler. Rückfall `BitmapFactory`. Die zwei alten `decodeScaled`-Kopien sind entfernt |
| P2 | `core/storage/.../ImageImport.kt`: `ImageImportError` mit eigener deutscher Meldung je Grund. Alle Ausnahmen abgefangen (kein Absturz). `ImageResult` für die Oberfläche |
| P3 | Diagnose `files/diagnose/bildimport.txt` (letzte 30 Importe: Ziel, gemeldeter MIME-Typ, erkannter Typ aus den Kopfbytes, Bytes, Pixel, Ergebnis, Ursache ohne Pfad). Unter jeder Fehlermeldung steht „Technisch: HEIF/HEIC · 4032×3024 · 3,1 MB · DECODE_FAILED“ |
| P4 | `core/storage/.../ImageFileStore.kt`: Schreiben über `.tmp` + Umbenennen, Reste älter als 10 min werden beim Öffnen der Galerie entfernt, Limit zählt nur fertige Bilder, wenig Speicher (< 32 MB frei) wird vorher erkannt |
| P5 | `CharacterEditScreen.validated()` übernimmt `avatarFile` aus dem aktuellen Stand |
| P6 | Galerie nutzt den Photo-Picker (`PickVisualMedia`, nur Bilder) |
| P7 | Profilbild: Transparenz → PNG, sonst JPEG 92 (`<id>.png`/`<id>.jpg`); altes Bild wird erst nach dem DB-Eintrag gelöscht. Stimmungsbilder bleiben PNG (1024 px). Galerie JPEG 90, Transparenz wird weiß |
| P8 | Großes Galeriebild: „Als Profilbild“. Anzeige „x von 30 Bildern“. Bei voller Galerie öffnet sich kein Auswahldialog, sondern gleich die Limitmeldung. Duplikate bleiben bewusst erlaubt |
| P9 | `core/storage/.../ImageImportTest.kt`: 15 JVM-Tests (Formaterkennung, Fehlergründe, Meldungen, Größen, Limit, Charaktertrennung, Löschen, Speicherfehler ohne Reste, Aufräumen, Neustart, Diagnose ohne Pfade) |

Weiteres: Knopf während des Imports gesperrt („Bild wird übernommen …“), damit kein Doppelimport entsteht (Test L). Keine Migration, keine neue Berechtigung. ADR-053.

**Bekannte Grenzen:** Ob HEIC/AVIF gelesen wird, hängt vom Handy ab. Wenn nicht, kommt jetzt die Meldung „Format nicht unterstützt“ statt der Sammelmeldung. Die Gerätetests (A–E, G, J, L, N, O) kann nur Patrick machen.

## 10. Testliste fürs Handy (nach dem neuen Build)

1. **Lena, Profilbild:** „Aussehen und Bilder“ → „Bild auswählen“ → dasselbe Bild wie vorher. Klappt es? Wenn nicht: Meldung und die Zeile „Technisch: …“ abfotografieren.
2. **Lena, Galerie:** Profilseite → „＋ Bild“ → dasselbe Bild. Erscheint es? Steht „1 von 30 Bildern“ da?
3. **Speichern-Test (B6):** Profilbild setzen, im Editor etwas ändern, „Speichern“, App ganz schließen und neu öffnen. Ist das Bild noch da?
4. **Hochkant-Foto** aus der Kamera als Galeriebild: steht es richtig herum?
5. **Als Profilbild:** ein Galeriebild antippen → „Als Profilbild“. Wird es oben übernommen?
6. **Trennung:** ein Bild bei Mara hinzufügen. Taucht es bei Lena nicht auf?
7. **Entfernen:** ein Bild löschen. Bleiben die anderen?
8. **Neustart:** App schließen, neu öffnen. Ist die Galerie vollständig?
