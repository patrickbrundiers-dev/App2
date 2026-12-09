# AVATAR_SYSTEM.md – Avatar (aktuell: Bild) und Media Studio

Stand: 2026-12-08

## Entscheidung (Patrick, 2026-12-08)

**Unity wird verworfen.** Der Avatar ist vorerst ein **Bild**. Animation, Mimik und Lip-Sync kommen später dazu; die Technik dafür wird dann neu entschieden (siehe ADR-011).

Folgen:
- Kein zweiter Grafik-Stack, keine Unity-Runtime im Speicher (spart nach Planung 0,6–1,0 GB RAM), kein Wettbewerb mit dem LLM um die GPU. Risiko R1 sinkt deutlich.
- Unity-spezifische Punkte (Vollbild-Zwang, Lizenz, Unity-Analytics) entfallen.

## Umsetzung jetzt

- Compose-`Image` als visueller Mittelpunkt des Home-Screens.
- Bild wird vom Nutzer **lokal importiert** (Storage Access Framework), in `filesDir/avatar/` abgelegt; ohne Bild zeigt die App einen neutralen Platzhalter mit Hinweis.
- Optional (kleiner Schritt, jederzeit ergänzbar): **ein Bild pro Ausdruck** (neutral, smile, laugh, wink, shy_smile, thoughtful, sad, surprised, attentive). Fehlt ein Ausdrucksbild, wird das Standardbild genutzt. Wechsel mit sanfter Überblendung (`Crossfade`). Das ist bereits eine echte Reaktion auf das validierte Antwortschema, ohne 3D.
- Zustände `listening`/`thinking`/`speaking` werden vorerst durch dezente UI-Elemente am Bildrand angezeigt (z. B. pulsierender Rahmen), nicht durch Bildanimation.
- Inhaltliche Vorgaben bleiben: eindeutig erwachsene, fiktive Figur; keine Nachbildung realer Personen; keine expliziten Darstellungen (Auftrag §14.5).

## Schnittstelle (unverändert nutzbar für spätere Animation)

```kotlin
interface AvatarController {
    val status: StateFlow<AvatarStatus>       // NotInstalled, Ready, Failed
    fun apply(state: AvatarState)             // validierte Werte aus vera_response v1
    fun speech(event: SpeechEvent)            // start / visemes / end – vom Bild-Avatar ignoriert
}
```

Implementierung jetzt: `StaticImageAvatarController`. Spätere Implementierungen (z. B. Filament mit glTF-Morph-Targets, 2D-Rigging, Video-Loops) ersetzen nur diese Klasse. Die Positivliste der Ausdrücke/Gesten aus `schemas/vera_response.v1.schema.json` bleibt verbindlich; unbekannte Werte → neutral.

## Später (nicht geplant, nur Optionen)

| Option | Lizenz | Bemerkung |
|---|---|---|
| Google Filament (glTF, Skinning, Morph Targets) | Apache-2.0 | nativ, klein, in Compose einbettbar, kein Vollbild-Zwang |
| 2D-Ausdrucksbilder + Mund-Overlays (Viseme) | – | sehr leicht, einfache Lippen-Synchronisation |
| Unity | proprietär | verworfen am 2026-12-08 |

## 5. Media Studio (§15.10) – angepasst an den Bild-Avatar

**Stufe 1 (Phase 6, P1):** lokale Galerie (Modul `:media`)
- Avatarbild, Ausdrucksbilder (je Ausdruck aus der Positivliste), Szenen-/Outfit-Bilder (Presets: Outfit, Umgebung, Licht, erlaubte Pose als strukturierte Daten) und Voice Notes
- Import über SAF, Favoriten, Tags, Suche (offline, FTS über Tags/Metadaten), Zuordnung zum Charakter, Löschen und Exportieren
- Statt der „Screenshots des gerenderten Avatars" aus §15.10 dienen in Stufe 1 die gespeicherten Ausdrucks- und Szenenbilder als „Avatar-Selfies" (PRD-9).
- Dateien app-intern und verschlüsselt (siehe `PRIVACY_AND_SECURITY.md`)

**Stufe 2 (Phase 8, P2, nur nach Gerätebenchmark):** lokale Bildgenerierung (Modul `:imagegen`, separat ladbares Modell)

| Kandidat | Lizenz | Befund | Offene Punkte |
|---|---|---|---|
| Stable Diffusion 1.5 (quantisiert, Qualcomm AI Hub) | CreativeML OpenRAIL-M (Nutzungsbeschränkungen) | ca. 1 GB; AI Hub listet nur Snapdragon 8 Gen 2/Gen 3 (Galaxy S23/S24) | Läuft es auf SM8850? QNN-SDK-Bedingungen |
| Open-Source-App „local-dream" (SD1.5/SDXL über QNN-NPU, MNN-CPU, GPU) | Lizenzdatei vorhanden, Typ nicht geprüft | NPU ab Hexagon V68 (SD1.5) bzw. ab 8 Gen 3 (SDXL) | nur als Referenz oder Bibliothek nutzbar, Lizenz prüfen |
| SDXL-Varianten | OpenRAIL++ | deutlich höherer Speicherbedarf | RAM neben dem LLM |

Anforderungen: Identitätskonsistenz der Figur (z. B. Referenzbild/LoRA, Machbarkeit offen), kontrollierbare Parameter, Nicht-Explizit-Grenze (§14) über Prompt-Vorlagen und eine lokale Ausgabeprüfung, keine Cloud als stiller Fallback. LLM und Bildmodell werden nicht gleichzeitig geladen (RAM).

**Bild-zu-Video (P3, nicht geplant):** Veröffentlichte Arbeiten (z. B. MobileI2V, 270M Parameter, 17 Frames 720p in ~2 s) wurden auf einem iPhone 16 Pro gemessen. Für Android und das Find X9 Ultra gibt es keinen Nachweis, die Lizenz ist unklar. Daher gilt: kein MVP-Bestandteil. Vor einer Umsetzung muss die Machbarkeit auf dem Gerät nachgewiesen werden. Andernfalls wird die Funktion als „nicht verfügbar" bzw. als optionaler PC-Workflow dokumentiert (§15.10).
