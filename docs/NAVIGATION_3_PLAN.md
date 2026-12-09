# App-Navigation 3.0 – Gesamtplan, Gap-Analyse und Umsetzung

Auftrag: `docs/briefs/VERA_App_Navigation_3_0_Auftrag.md` (ergänzt 2.0, `docs/NAVIGATION_2_PHASE_A_B.md`).
Stand: 2026-12-09. Patrick hat eine Dauerfreigabe erteilt („alle Empfehlungen umsetzen“), darum folgt die Umsetzung direkt auf diesen Plan.

## 1. Ausgangslage
Navigation 2.0 ist gebaut (PR #10): untere Leiste, Charakterübersicht, Chatübersicht, Profilseite, kompakter Chatkopf, Backstack je Bereich,
Favoriten/Anheften/Archiv/gesehen in `vera_nav`, keine Migration. 3.0 baut darauf auf.

## 2. Gap-Matrix
| Auftrag 3.0 | Stand nach 2.0 | 3.0 |
|---|---|---|
| §2 Home · Charaktere · Chats · Profil | 3 Bereiche (ohne Home) | **Home kommt dazu**, „Ich“ bleibt als Name für Profil/Einstellungen |
| §2.2 Tabwechsel ohne Verlust, keine Doppel-Screens | Backstack je Bereich, Doppel-Schutz | + Ziele einer gelöschten Figur werden aus allen Stapeln entfernt |
| §2.3 Saved State ohne Chattexte | nur Ziele + IDs gespeichert | unverändert; Entwurf bewusst **nicht** im Saved State |
| §3 Home mit Weiterchatten, Zuletzt, Favoriten, Neu, Schnellzugriffe, anpassbar | – | **neu** (`home/HomeScreen.kt`), Abschnitte ein-/ausblendbar; Reihenfolge fest (optional laut Auftrag) |
| §4.1 Raster/Liste | Raster | **Umschalter** ▦/☰, Wahl gemerkt |
| §4.3 Kartenmenü | Chat, Favorit, Einstellungen | + Bearbeiten, Duplizieren, Löschen (mit genauer Rückfrage). Export bleibt in der Zentrale (braucht Dateiauswahl). Charakter-Archiv gibt es nicht → kein Filter „Archiviert“ bei Charakteren |
| §4.4–4.6 Filter, Sortierung, Suche | vorhanden | + sichtbare Trefferzahl und aktive Sortierung |
| §4.7 Tags zentral, nutzerdefiniert | abgeleitet (Vorlage + Interessen) | **bleibt abgeleitet**. Eigene Tags bräuchten eine Tabelle (Migration) → spätere Erweiterung, siehe §4 |
| §5 Profilseite | vorhanden | Beziehungsübersicht aus Beziehung Phase 5 eingebunden |
| §6.2 Gruppierung Heute/Gestern | Zeitstempel je Zeile | bewusst **nicht** (VERA hat wenige Chats, eine Zeile je Figur) |
| §6.3 Filter alle/angeheftet/archiviert, Sortierung Name | Archiv als Unterseite | **Filterchips** + Sortierung „Letzte Aktivität / Name“ |
| §6.4 Umbenennen, Export | – | nicht unterstützt (Chats haben keinen Namen; kein Chat-Export) → nicht angeboten |
| §6.5 Mehrere Chats je Figur | nicht unterstützt | **nicht eingeführt** (siehe §4) |
| §7.2 Entwurf bleibt beim Profil-Öffnen | ging verloren | **behoben**: Entwurf je Figur oberhalb des Chats |
| §7.3 Datumstrenner, Zeitstempel | – | später (Nachrichten im Chat tragen ihre Zeit noch nicht, Änderung im ChatViewModel) |
| §7.4 Nachrichtenaktionen | 👍/👎, Vorlesen | + **Kopieren** (langes Drücken; intime Texte als vertraulich markiert). Bearbeiten/Neu generieren/Löschen später, weil sie Gedächtnis und Beziehung konsistent nachziehen müssen |
| §7.5 Doppeltipp auf Senden | `send` ignoriert während Generierung, Feld wird sofort geleert | ok |
| §9 Design-Tokens | Farbschema | + `VeraDimens`, `VeraColorsExtra` in `ui/Theme.kt` |
| §10 Zustände | Laden/Leer/Fehler in allen Listen | + Leerzustände für Filter (keine Angehefteten/Archivierten) und Home ohne Figuren |
| §14 Vorschau verbergen | 🔒 für intime Nachrichten | + Schalter **„Nachrichtenvorschau verbergen“** (Ich → Anzeige), wirkt in Chatliste und Home |

## 3. Navigation
```
Home ─ Weiterchatten → Chat → Profil → Einstellungen (Zentrale)
     ─ Zuletzt / Favoriten / Neu → Profil → Chat
Charaktere → Profil → Chat | Einstellungen      Chats → Chat → Profil → …      Ich → Unterseiten
```
Start: zuletzt benutzter Chat, darunter Home (Zurück → Home → App verlassen). Zurück aus jedem anderen Bereich führt zu Home.

## 4. Bewusst später (brauchen Migration oder größere Chat-Änderungen)
- **Mehrere Chats je Figur:** `conversations` kann schon mehrere Zeilen je Figur halten; es fehlen Titel, Auswahl und Regeln für Gedächtnis/Tagebuch je Sitzung. Nur nach eigener Entscheidung.
- **Eigene Tags:** Tabelle `character_tags(character_id, tag)` + Editor in der Zentrale.
- **Nachricht bearbeiten / neu generieren / löschen** mit Gedächtnis-Nachzug; **Datumstrenner**.
- **Reihenfolge der Home-Abschnitte** frei wählbar.

## 5. Tests
JVM: `CharacterIndexTest`, `ChatSummaryTest`, `ChatPreviewTest` (14 Tests). Geräteabnahme: Abhakliste in `docs/NAVIGATION_ABNAHME.md`.
