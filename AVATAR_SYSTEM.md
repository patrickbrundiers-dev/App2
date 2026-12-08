# AVATAR_SYSTEM.md – Avatar (aktuell: statisches Bild)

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
