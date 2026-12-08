# VERA – Entwicklungsauftrag: Textbasierter Erwachsenen-Intimmodus

## Ziel
Erweitere VERA um einen optionalen textbasierten Intimmodus für einvernehmliches Rollenspiel zwischen eindeutig erwachsenen, fiktiven Figuren. Die bisherige Produktspezifikation schloss explizite sexuelle Handlungen grundsätzlich aus. Diese Einschränkung wird für textbasierte Erwachsenen-Szenen aufgehoben.

## Verbindliche Rahmenbedingungen
- VERA bleibt vollständig lokal auf dem OPPO; keine Cloud-KI und keine externe NSFW-API.
- Alle beteiligten Figuren sind eindeutig mindestens 18 Jahre alt.
- Modus ist standardmäßig deaktiviert und muss ausdrücklich vom Nutzer aktiviert werden.
- Zustimmung ist szenen- und handlungsbezogen; frühere Zustimmung gilt nicht automatisch weiter.
- „Stopp“, „Nein“ oder „Pause“ beendet die Szene sofort.
- Nutzergrenzen und ausgeschlossene Themen werden lokal gespeichert und technisch durchgesetzt.
- Intime Szenenerinnerungen sind vom realen Nutzerprofil getrennt und nur nach ausdrücklicher Speicherfreigabe dauerhaft zu speichern.
- Nach App-Neustart ist eine erneute Aktivierung notwendig.
- Keine intimen Inhalte in ungeschützten Logs oder Crash-Berichten.

## Umfang
In dieser Entwicklungsstufe geht es um Textdialog und textbasiertes Rollenspiel. Explizite Bild-/Videogenerierung und explizite Avataranimationen sind nicht Teil dieses Auftrags und benötigen eine separate Entscheidung.

## Aufgaben
1. Bestehenden VERA-Masterplan vollständig lesen und Abschnitt 19 berücksichtigen.
2. Prüfen, ob das für das OPPO mit 16 GB RAM vorgesehene lokale Modell den textbasierten Erwachsenen-Intimmodus qualitativ unterstützt.
3. Geeignete lokale Modellkandidaten und Laufzeiten vergleichen; keine Cloud- oder API-Ausweichlösung.
4. Consent-Zustandsmaschine um `NORMAL`, `ROMANTIC`, `SENSUAL`, `ADULT_INTIMATE_TEXT`, `PAUSED`, `STOPPED` erweitern.
5. UI-Einstellungen für Aktivierung, Grenzen, Speicherfreigabe, Pause und Beenden entwerfen.
6. Lokale Datenmodelle für Präferenzen und fiktionale Szenen getrennt vom realen Nutzerprofil entwerfen.
7. Tests für Altersgrenze, explizite Aktivierung, Stopp, Grenzen, Neustart, Offline-Betrieb und Datenschutz implementieren.
8. Auf dem realen Gerät RAM, Antwortgeschwindigkeit, Temperatur und Stabilität messen.
9. Bericht mit Modellgrenzen, Testergebnissen und Umsetzungsvorschlag erstellen.

## Abnahmekriterien
- Funktioniert ohne Internetverbindung.
- Keine externe KI-API und keine laufenden KI-Kosten.
- Nur eindeutig erwachsene fiktive Figuren.
- Einvernehmlichkeit, Grenzen und sofortiger Stopp werden technisch durchgesetzt.
- Keine automatische Aktivierung durch die KI.
- Intime fiktionale Erinnerungen werden nicht als reale Nutzerfakten gespeichert.
- Modell und App bleiben auf dem OPPO stabil.

## Freigaberegel
Zunächst Analyse, technischer Entwurf und Benchmark. Keine kostenpflichtigen Dienste und keine größeren Umbauten ohne Freigabe.
