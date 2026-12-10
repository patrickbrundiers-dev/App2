# PRIVACY_AND_SECURITY.md – Offline- und Datenschutzkonzept

Stand: 2026-12-08 · Phase 1 (Konzept, nicht implementiert, nichts geprüft am Gerät)

> **Historisches Planungsdokument (Phase 1).** Der Code ist inzwischen deutlich weiter. Aktueller Ist-Stand: [docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md)

## 1. Ziele

Alle Kernfunktionen im Flugmodus; nachweislich keine Netzwerkkommunikation im Release; persönliche Daten nur verschlüsselt und nur lokal; keine Telemetrie, Werbung, Crash-Reporter oder Cloud-Backups.

## 2. Maßnahmen

| Bereich | Maßnahme |
|---|---|
| Manifest | Keine `INTERNET`-, `ACCESS_NETWORK_STATE`-, Standort-, Kontakt-Berechtigungen. `RECORD_AUDIO` nur zur Laufzeit beim ersten Aktivieren des Sprachmodus. Keine Kamera-Berechtigung in v1. |
| Gemergtes Manifest | CI-/Gradle-Task prüft `build/intermediates/merged_manifests/release/**/AndroidManifest.xml`; Build schlägt fehl, wenn `INTERNET` o. ä. von einer Bibliothek (Unity, LiteRT-LM, sherpa-onnx …) eingebracht wird. Ggf. `tools:node="remove"` – nur mit dokumentierter Prüfung, dass die Bibliothek ohne Netzwerk funktioniert. |
| Abhängigkeiten | Positivliste in `gradle/libs.versions.toml`; Lizenz- und Berechtigungsprüfung je Bibliothek (siehe `docs/LICENSES.md`); Gradle Dependency Verification (Checksummen). Keine Firebase/Play-Services-Analytics. |
| Backup | `android:allowBackup="false"`, `dataExtractionRules` schließt alles von Cloud-Backup und Gerätetransfer aus. Eigene lokale, verschlüsselte Backup-Datei (Export via SAF an einen vom Nutzer gewählten Ort). |
| Datenbank | SQLCipher (AES-256) oder gleichwertig; DB-Schlüssel zufällig, mit Android-Keystore-Schlüssel gewrappt; optional Gerätesperre als Voraussetzung. |
| Dateien | Modelle in `filesDir/models` (nicht verschlüsselt, keine personenbezogenen Daten, SHA-256-geprüft); Nutzerdaten nur in DB / `noBackupFilesDir`. Keine Dateien im öffentlichen Speicher. |
| Modell-Installation | Import per Storage Access Framework (Datei vom PC per USB kopiert), Prüfsumme gegen mitgeliefertes Manifest. Kein In-App-Download im Release (falls später gewünscht: separater, optionaler Build-Flavor). |
| Logging | Eigene Logger-Fassade mit Redaktion: niemals Nachrichteninhalte, Erinnerungen, Präferenzen oder Transkripte loggen; Release: nur Fehlercodes, lokal, rotierend, löschbar. Kein Crash-Reporter. |
| Benachrichtigungen | Keine Inhaltsvorschau auf dem Sperrbildschirm (`VISIBILITY_SECRET`), keine intimen Inhalte in Benachrichtigungen (§14.8). |
| Bildschirm | Optional `FLAG_SECURE` (keine Screenshots/Recents-Vorschau) – Einstellung. |
| Medien | Bilder und Voice Notes in `filesDir/media`, verschlüsselt mit Jetpack-Security-/Tink-Streaming-AEAD (Schlüssel im Keystore). Kein MediaStore, also keine Sichtbarkeit in der System-Galerie. |
| Proaktivität | Standardmäßig aus, `POST_NOTIFICATIONS` erst beim Aktivieren, Benachrichtigungen mit `VISIBILITY_SECRET`, nur Vorlagentexte. |
| Getrennte Kontrolle (§15.13) | Profile, Persona, Erinnerungen, Medien und Chatverläufe sind je einzeln exportierbar und löschbar. Eine Löschung entfernt DB-Zeilen, FTS- und Vektoreinträge, Dateien und Caches (PRD-14). |
| Downloads | Keine stillen Modell- oder Asset-Downloads; die App hat keine Netzwerkberechtigung. |
| WebViews | Keine. |

## 3. Nachweis „keine Netzwerkkommunikation"

Eine fehlende `INTERNET`-Berechtigung allein reicht laut Auftrag nicht. Geplante Prüfungen:

1. **Statisch:** Manifest-Check (oben); Scan der APK (DEX + `.so`) nach Netzwerk-APIs/Symbolen (`java.net.*`, `okhttp`, `socket`, `connect`, `getaddrinfo`) mit Bericht pro Bibliothek – Treffer werden begründet oder entfernt.
2. **Laufzeit (Instrumented Test):** Versuch, einen Socket zu öffnen, muss mit `SecurityException`/`EACCES` scheitern (beweist fehlende Berechtigung zur Laufzeit).
3. **Gerätebeobachtung:** Ganzer Testlauf (Gesamttests 1–16) mit aktivem Netzwerk *und* Beobachtung: `adb shell dumpsys netstats detail` (UID-Traffic der App vor/nach = 0 Bytes) sowie optional PCAPdroid (lokales VPN, ohne Root) zur Paketaufzeichnung.
4. **Flugmodus-Suite:** Gesamttests im Flugmodus.

## 4. Datenkontrolle für Nutzer

Einsehen, Korrigieren, Löschen einzelner Erinnerungen/Präferenzen; „Alles löschen" (DB + Schlüssel verwerfen = kryptografische Löschung); verschlüsseltes Backup/Restore mit Nutzer-Passphrase.

## 5. Offene Punkte

- [ ] Manifeste der AARs (LiteRT-LM, sherpa-onnx) prüfen – aus der Cloud-Umgebung nicht möglich, da Google Maven blockiert ist
- [ ] Hardware-Keystore (StrongBox?) auf dem Find X9 Ultra prüfen
- [ ] Verhalten von ColorOS-eigenen Backup-/Cloud-Diensten gegenüber `allowBackup=false` prüfen

## 6. Ergänzung §16

Überzeugungen, Anliegen und offene Fäden sind personenbezogen bzw. intim nah. Sie liegen in derselben verschlüsselten DB, werden nie geloggt, sind über „Was VERA denkt" einsehbar und löschbar und werden im Export getrennt von Profilen geführt.


## 7. Erwachsenenbereich (ADR-040)

- Alle 18+-Daten (Einstellungen je Figur, Vorlieben, Grenzen, Szenen, Szenenerinnerungen) liegen in derselben SQLCipher-Datenbank in eigenen Tabellen, getrennt vom allgemeinen Gedächtnis. Sie kommen nur während einer laufenden Szene in den Prompt.
- Die Seite „Geschützt (18+)“ und Szenen mit „erotisch“ oder „explizit“ brauchen nach jedem App-Start das Entsperren per Fingerabdruck. Entsperren startet keine Szene; die Zustimmung für eine Szene wird nie gespeichert.
- Intime Nachrichten bleiben verschlüsselt im Verlauf, kommen außerhalb ihrer Szene aber nicht mehr in den Prompt. Am Szenenende kann der Nutzer sie löschen und entscheiden, ob eine kurze Zusammenfassung ohne Details gemerkt wird.
- Einsehen und Löschen: gemerkte Szenen, einzelne Szenen (mit Nachrichten und Lernbelegen) und „Alle 18+-Daten einer Figur löschen“ auf der Profilseite.
- Sicherungen: Gibt es 18+-Daten, geht eine Sicherung nur mit Passwort.
- Keine Inhalte in Logs; Testantworten aus intimen Szenen gehen nie in Berichte.

## Nachtrag 2026-12-08: entfernte Bibliotheks-Berechtigungen

LiteRT-LM bringt transitiv `androidx.work` und Play Asset Delivery mit. Daraus kamen `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` und `FOREGROUND_SERVICE_DATA_SYNC` ins Manifest. Die Manifest-Prüfung in CI hat das erkannt. Alle vier werden mit `tools:node="remove"` entfernt, die automatische WorkManager-Initialisierung ebenfalls. Begründung: VERA plant keine Hintergrundjobs und lädt keine Modelle über den Play Store. Ob die App auch ohne diese Berechtigungen auf dem Gerät läuft, prüft der erste Gerätetest (Modell laden, Chat, Benchmark). Sobald Live Voice kommt (Phase 5), wird `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MICROPHONE` bewusst wieder aufgenommen.

Nachtrag 2026-12-10 (Messläufe im Hintergrund): `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` und `WAKE_LOCK` sind bewusst wieder aufgenommen. Der Dienst `MeasureService` läuft nur, solange ein vom Nutzer gestarteter Messlauf läuft, zeigt eine Benachrichtigung mit Name, Zähler und Abbrechen-Knopf (keine Gesprächs- oder Testtexte) und hält die CPU wach, damit der Lauf bei minimierter App oder dunklem Display weiterläuft. `FOREGROUND_SERVICE_DATA_SYNC` bleibt verboten, Netzwerk ebenso.
