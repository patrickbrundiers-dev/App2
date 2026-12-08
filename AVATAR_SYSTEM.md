# AVATAR_SYSTEM.md – 3D-Avatar und Android-Integration

Stand: 2026-12-08 · Phase 1 (Analyse, keine Implementierung)

## 1. Technologie: Unity 6 LTS + URP als „Unity as a Library" (UaaL)

Geprüft anhand der offiziellen Unity-Doku (6000.3 LTS):

- Unity exportiert ein Gradle-Projekt mit Modul **`unityLibrary`** (Runtime + Player-Daten) und einem dünnen `launcher`, der durch unsere App ersetzt wird.
- Host-Klassen: `UnityPlayerForActivityOrService` (Activity/Service) oder `UnityPlayerForGameActivity`.
- Lebenszyklus-Callbacks: `onUnityPlayerLoaded`, `onUnityPlayerUnloaded`, `onUnityPlayerQuitted` (nach *Quit* endet der Prozess!).

**Offizielle Einschränkungen (relevant):**
1. Android/iOS: **nur Vollbild-Rendering** unterstützt (abweichend nur für Unity-Industry-Kunden).
2. Nur **eine** Unity-Runtime-Instanz.
3. Nach `Application.Unload` bleiben **80–180 MB** belegt.
4. Nicht als dynamisches Modul (Play Feature Delivery) nutzbar.
5. Native/managed Plug-ins müssen ggf. angepasst werden.

**Lizenz:** Unity Personal kostenlos bis 200.000 USD Umsatz + Finanzierung; Splash-Screen mit Unity 6 optional (Unity-Pricing-Seite). Unity-Editor läuft nur auf Patricks PC (nicht in der Cloud-Umgebung).

### Integrationskonzept

- Eine `AvatarActivity` (bzw. der Home-Screen) hostet den UnityPlayer **vollbildig**; die Compose-UI (Chat-Leiste, Buttons, „Pause/Neutral") liegt als `ComposeView` **darüber**. Das hält die offizielle Vollbild-Vorgabe ein und erfüllt „Avatar als visueller Mittelpunkt".
- Andere Bereiche (Gedächtnis, Einstellungen, Modelle) sind reine Compose-Screens; Unity wird dort pausiert (`pause()`), nicht beendet.
- Start ohne Avatar: Wenn `unityLibrary` fehlt/fehlschlägt, zeigt Home einen statischen Platzhalter mit verständlichem Fehlerzustand; Chat funktioniert weiter.
- **Netzwerk:** Unity-Player-Einstellung „Internet Access" auf *Auto*, Unity Analytics/Services deaktivieren, gemergtes Manifest im CI auf `INTERNET` prüfen.

### Kommunikationsprotokoll Android ↔ Unity (v1)

Unabhängig von der LLM-Runtime; Android sendet nur validierte Werte.

- Android → Unity: `UnityPlayer.UnitySendMessage("VeraBridge", "OnCommand", json)`
- Unity → Android: Callback über `AndroidJavaProxy` auf ein Kotlin-Interface `AvatarEvents`.

```json
{"protocol":1,"seq":42,"type":"set_state","emotion":"happy","expression":"smile","gesture":"wave","intensity":0.6}
{"protocol":1,"seq":43,"type":"speech_start","utterance_id":"u-17"}
{"protocol":1,"seq":44,"type":"visemes","utterance_id":"u-17","frames":[[0,"sil",1.0],[40,"aa",0.8]]}
{"protocol":1,"seq":45,"type":"speech_end","utterance_id":"u-17","reason":"completed|interrupted"}
{"protocol":1,"seq":46,"type":"listening","active":true}
{"protocol":1,"seq":47,"type":"set_quality","profile":"high|medium|low"}
```

Unity → Android: `ready`, `state_applied(seq)`, `error(code)`, `fps_report(avg, p95)`.

Regeln: Unity verwirft unbekannte `type`/Enum-Werte und hält eine **eigene Positivliste** (doppelte Absicherung). Die Avatar-Engine entscheidet selbst über konkrete Clips/Übergänge. Alle Nachrichten sind idempotent; `seq` erkennt Verlust/Reihenfolge.

```kotlin
interface AvatarController {
    val status: StateFlow<AvatarStatus>       // NotInstalled, Loading, Ready, Paused, Failed
    fun apply(state: AvatarState)             // aus validierter KI-Antwort
    fun speech(event: SpeechEvent)            // start/visemes/end
    fun setQuality(profile: QualityProfile)
}
```

## 2. Avatar-Inhalte

Anforderungen laut Auftrag: fotorealistisch, eindeutig erwachsen, Humanoid-Rig, Blend Shapes (ARKit-52-kompatibel empfohlen + Viseme), Haut/Haar/Augen-Shader, Animationen für Zuhören/Sprechen/Reagieren; ab §14.5 zusätzlich nur dezente, nicht explizite Ausdrücke.

Positivliste v1 (synchron mit `schemas/vera_response.v1.schema.json`):
- Ausdrücke: neutral, smile, laugh, wink, shy_smile, thoughtful, sad, surprised, attentive
- Gesten: none, wave, nod, head_tilt, shake_head, hand_on_heart, shrug
- Basiszustände: idle, listening, thinking, speaking; Blinzeln und Blickbewegung prozedural

Asset-Herkunft (Lizenz **vor** Kauf/Nutzung prüfen, nichts davon ist bisher geprüft):
- Reallusion Character Creator 4 (kommerzielle Lizenz, Unity-Export-Pipeline)
- Epic MetaHuman (Lizenzbedingungen für Nicht-Unreal-Engines prüfen; Polygon-/Shader-Last für Mobile hoch)
- Eigene Modellierung (Blender) / Auftragsarbeit
- Keine Nachbildung realer Personen oder bekannter Figuren.

Mobile-Budget (Zielwerte, zu validieren): ≤ 60–80 k Dreiecke für Kopf+Körper (LOD), Haarkarten statt Strand-Haar, 2K-Texturen (4K nur Gesicht im Profil „Hoch"), Skin-Shader mit vorintegrierter SSS, 30 FPS stabil.

## 3. Alternative: Google Filament (Plan B)

- Lizenz Apache-2.0 (LICENSE geprüft); natives Android-Rendering mit glTF 2.0 (Skinning, Morph Targets), sehr kleine Runtime, kein zweiter Engine-Prozess, frei in Compose einbettbar (kein Vollbild-Zwang).
- Nachteil: weniger Werkzeuge für realistische Haut/Haare/Animation-Blending; Animationslogik müsste selbst gebaut werden.
- Empfehlung: kurzer Spike nur, falls Unity-Messung B4/B5 zeigt, dass Unity + LLM thermisch/speicherseitig nicht zusammen passen.

## 4. Offene Punkte

- [ ] Unity-Version festlegen (6000.3 LTS empfohlen) und auf Patricks PC installieren
- [ ] Leeres URP-Testprojekt als UaaL in Test-App einbetten → RAM/APK-Größe/FPS messen (B4)
- [ ] Verhalten Compose-Overlay über UnityPlayer (Touch, Z-Order) prüfen
- [ ] Avatar-Asset-Quelle und -Lizenz entscheiden
