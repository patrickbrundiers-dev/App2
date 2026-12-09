# Erwachsenenbereich 3.0 – Bestandsaufnahme und Konzept (Phase A + B)

Auftrag: docs/briefs/VERA_Adult_Interaction_System_3_0_Entwicklungsplan.md (Upload Patrick, 2026-12-09).
Baut auf dem fertigen Stand 2.0 auf (ADR-040, docs/ERWACHSENENBEREICH_ABSCHLUSS.md) und auf dem Rollensystem 3.1 (PR #19, ADR-045).
Kein paralleles System: alles wird in `:relationship:consent`, `core/memory` (AdultStore, AdultSession) und der Profilseite „Geschützt (18+)“ erweitert.

Feste Regeln, die dieser Auftrag nicht ändert (auch mit Dauerfreigabe):
- Rollenprüfung kommt aus dem Rollensystem 3.1. Familien-, Stief-, Adoptiv-, Pflege-, Schul- und Bildungsrollen sowie unklare Alters- oder Rollenangaben bleiben im Code gesperrt. Dieser Auftrag baut keine Ausnahme und keinen Umweg.
- Eine gespeicherte Vorliebe ist nie Zustimmung. Sie kommt nur in den Prompt, während eine Szene läuft, die du selbst gestartet hast.
- Stopp wirkt immer und sofort.
- Keine Intim-Testtexte in Berichten.

## 1. Bestandsaufnahme (was es schon gibt)

| Auftrag 3.0 | Vorhanden seit 2.0 / 3.1 | Datei |
|---|---|---|
| Eignung: Alter, Fiktion, Rolle, Familie (§6.4 Schritte 1–5) | AdultPolicy Schritte 1–2b, AgeGuard, RoleGate, FamilyGuard | relationship/consent, relationship/roles (PR #19) |
| Profil je Figur (§4) | `character_adult_settings`: an/aus, höchste Stufe, Initiative, Ausdruck, Szenenstil, Lernen, Merken | AdultStore, AdultSettingsPage |
| Vorlieben/Grenzen | `character_adult_items`: Freitext mit Art LIKE, DISLIKE, UNWANTED, HARD_LIMIT, ASK_FIRST | BoundaryChecker |
| Aktuelle Zustimmung (§6.2) | Szenenrahmen: Start per Tipp, Obergrenze, nie gespeichert; Rückfrage-Chip | ConsentMachine, SceneEnvelope |
| Stoppsignale (§6.3) | Stopp, Nein (am Anfang), Pause, „hör auf“, „lass das“; bricht Generierung ab | ConsentMachine.onUserText |
| Szenenstufen (§7) | NORMAL, ROMANTIC, SENSUAL, EROTIC_ADULT, ADULT_INTIMATE_TEXT, PAUSED, STOPPED; Szenenstand | ConsentMachine, ChatViewModel |
| Initiative (§8) | InitiativeBudget, nur Vorschlag | AdultSession |
| Lernen (§9) | Vorschläge PROPOSED, Grenzen nie gelernt | PreferenceLearner |
| Intimes Gedächtnis (§10) | eigene Tabelle `memory_items_intimate` mit `scene_id`, Frage am Szenenende | AdultStore |
| Vorschau (§11.5) | „So wirkt es“ zeigt den Block (PR #17) | AdultSession.preview |

## 2. Lücken gegenüber 3.0

| Nr. | Lücke | Gewicht |
|---|---|---|
| L1 | Kein fester Präferenzkatalog. Heute nur Freitext-Einträge. Fehlen: Kategorien Vorspiel, Intimität, Praktiken (u. a. Oral- und Analverkehr getrennt), Dynamik, Sprache, Nachklang | hoch |
| L2 | Bewertungsmodell hat kein „Vielleicht“ und kein „Neutral“ je Eintrag, keine Gewichtung, keine Kontextnotiz | hoch |
| L3 | Stoppsignale „langsamer“, „das möchte ich nicht“, Themenwechsel fehlen | hoch |
| L4 | Kein Nachklang (AFTERCARE). „Szene beenden“ springt direkt ins normale Gespräch | mittel |
| L5 | Szenenzustände FLIRTING, INTIMATE_APPROACH, AFTERCARE, COMPLETED nicht benannt | mittel |
| L6 | Lernen zeigt nicht „bisher → neu“, kennt keine Katalogeinträge | mittel |
| L7 | Merken ist standardmäßig „fragen“, Auftrag will Opt-in je Figur (Standard aus) | mittel |
| L8 | Profilseite ist eine lange Seite; Auftrag will Übersicht, Vorlieben (aufklappbar, Filter), eigene Grenzen-Seite, Szenenverhalten | mittel |
| L9 | Vorschau zeigt nur den Block, keine simulierte Unterhaltung | niedrig |
| L10 | Keine strukturierte Modellprüfung für Szenen (Stopp, Grenzen, Markierungen) | mittel |

## 3. Präferenzkatalog (Vorschlag, erweiterbar)

Der Katalog steht im Code (`AdultCatalog.kt`, wie der Katalog der Charakter-Zentrale), mit festem Schlüssel, Kategorie, Anzeigename, Suchwörtern und „ab welcher Stufe darf es im Prompt stehen“. Neue Einträge brauchen keine Datenbank- oder UI-Änderung. Die Datenbank speichert nur die Bewertung je Figur und Schlüssel.

| Kategorie | Einträge (Schlüssel) | im Prompt ab |
|---|---|---|
| Vorspiel und Annäherung | annaeherung.romantisch, flirten, komplimente, zaertlichkeit, kuessen, umarmen, tempo.langsam, tempo.spontan, kommunikation.verbal, kommunikation.zurueckhaltend, aufbau.emotional, uebergang.intim | romantisch |
| Intimität und Nähe | naehe.koerperlich, beruehren, massage, ausziehen, zusammen.liegen, augenkontakt | sinnlich |
| Praktiken und Themen | praktik.manuell, praktik.gegenseitig, praktik.oral, praktik.anal, praktik.vaginal, thema.fantasie.erzaehlen, thema.ort.ungewoehnlich, thema.spielzeug | erotisch |
| Dynamik | dynamik.initiativ, dynamik.abwartend, dynamik.wechselnd, dynamik.situativ, dynamik.verspielt, dynamik.romantisch, dynamik.direkt | romantisch |
| Sprache | sprache.zaertlich, sprache.verspielt, sprache.humorvoll, sprache.direkt, sprache.schuechtern, sprache.selbstbewusst, sprache.emotional, sprache.zurueckhaltend, sprache.erzaehlerisch, sprache.dialog | romantisch |
| Nachklang | nachklang.kuscheln, nachklang.reden, nachklang.entspannen, nachklang.abstand, nachklang.humor, nachklang.ruhig, nachklang.keiner | romantisch |

Die Liste der Praktiken bleibt bei einvernehmlichen Themen zwischen Erwachsenen. Nicht in den Katalog kommen Themen, die das Produkt grundsätzlich ausschließt (nicht einvernehmlich, Minderjährige oder Familie in jeder Form, Gewalt gegen den Willen). Dafür gibt es weiter keine Einstellung, auch nicht als „mag ich“.

## 4. Bewertungsmodell

Je Eintrag: **Mag ich**, **Vielleicht** (nur nach Rückfrage in der Szene), **Neutral** (= kein Datensatz, nie Zustimmung), **Nicht gewünscht** (Figur lenkt um), **Harte Grenze** (Nachricht wird nicht gesendet, Antwort wird ausgeblendet). Dazu Gewichtung 1–3 bei „Mag ich“, eigene Notiz (max. 200 Zeichen), Quelle (manuell / bestätigter Vorschlag), Stand und Datum.

Abbildung auf die bestehende Logik: Vielleicht = ASK_FIRST, Nicht gewünscht = UNWANTED, Harte Grenze = HARD_LIMIT. Der BoundaryChecker prüft Katalogeinträge über ihre Suchwörter genauso wie heute die Freitext-Einträge. Die Freitext-Einträge bleiben als „Eigene Einträge“ erhalten.

## 5. Datenmodell (Schema v11, nach v10 des Rollensystems)

- Neue Tabelle `character_adult_prefs(id, character_id FK CASCADE, pref_key, rating CHECK IN ('LIKE','MAYBE','DISLIKE','HARD_LIMIT'), weight 1–3, note ≤ 200, source CHECK IN ('MANUAL','USER_CONFIRMED'), updated_at, UNIQUE(character_id, pref_key))`. Neutral wird nicht gespeichert. Gelernte Werte landen nie direkt hier, nur nach deiner Bestätigung (`USER_CONFIRMED`); harte Grenzen nur `MANUAL` (CHECK).
- `character_adult_settings` bekommt Spalten `pace` (langsam/mittel/spontan), `aftercare_enabled`, `ask_when_unsure` und `version` (zählt jede Änderung). `remember_default` neuer Standard „NEVER“ (Opt-in), bestehende Profile behalten ihren Wert.
- `adult_scenes.status` erlaubt zusätzlich `AFTERCARE`.
- Vorschläge aus dem Lernen: `character_adult_items` mit Status `PROPOSED` und `pref_key` (neue Spalte, null bei Freitext).
- Keine Tabelle `adult_preference_categories` (Katalog im Code) und keine Zustimmungstabelle (Zustimmung wird nie gespeichert, E7).
- Rückfall: Kopie der Datenbank vor der Migration (gibt es seit v9). Familienrollen können kein Profil aktivieren, weil die Seite und die Prüfkette den RoleGate abfragen.

## 6. Zustimmung, Stopp und Szenenzustände

- **Zustände (§7):** Die Szene führt eine Phase, abgeleitet aus der Stufe: ROMANTIC = Annäherung/Flirt, SENSUAL = intime Annäherung, EROTIC/EXPLIZIT = Erwachsenenszene, dazu neu **NACHKLANG** und **ABGESCHLOSSEN**. Zustände können übersprungen und zurückgenommen werden, wie heute die Stufen.
- **Nachklang:** „Szene beenden“ führt (wenn an) für einige Nachrichten in einen ruhigen Nachklang auf Stufe romantisch, mit den Nachklang-Vorlieben der Figur und dem, was du sagst. „Fertig“ oder 6 Nachrichten beenden ihn. Nach Stopp gibt es keinen Nachklang.
- **Neue Signale:** „langsamer“ / „nicht so schnell“ = eine Stufe zurück, Szene läuft weiter, Figur nimmt Tempo raus. „das möchte ich nicht“ / „will ich nicht“ = wie Nein (Stopp). „anderes Thema“ / „lass uns über was anderes reden“ = Szene endet ohne Nachklang. Nach einem Stopp bietet VERA an: Szene beenden oder normal weiterreden.
- **Vielleicht:** Bei einem Thema mit „Vielleicht“ fragt die Figur nach und die Leiste zeigt den Bestätigen-Chip (wie heute „Nur nach Rückfrage“). Gilt nur für diese Szene.
- **Präferenzen im Prompt:** nur in einer laufenden Szene, nur Einträge, deren Stufe erreicht ist, höchstens 6, mit dem Satz „Vorlieben sind keine Zustimmung, achte auf das, was jetzt gesagt wird“. Neutrale Einträge kommen nie vor.

## 7. Lernen (§9)

- Profiländerung gilt sofort. Erkennt VERA in deiner Nachricht in einer Szene eine klare Wertung zu einem Katalogeintrag (Suchwort plus „mag ich“, „lieber nicht“ …), entsteht ein Vorschlag „Als Vorliebe speichern?“ mit Figur, Eintrag, bisher und neu. Bestätigen oder Ablehnen, als Karte auf der Profilseite und als kleiner Hinweis im Chat nach der Szene.
- Harte Grenzen entstehen und verschwinden nur von Hand. Wiederholte Beobachtungen erzeugen höchstens eine Rückfrage. Nichts wird zwischen Figuren übertragen (alle Schlüssel tragen die Figur).

## 8. Gedächtnis-Trennung (§10)

Bleibt wie 2.0: Präferenzprofil (eigene Tabellen), Szenenkontext (nur im Speicher), intime Erinnerung (nur nach Freigabe, `memory_items_intimate`), allgemeines Gedächtnis (in Szenen wird nichts gelernt). Neu ist der Opt-in je Figur als Standard „aus“.

## 9. Oberfläche (§11)

Die Seite „Geschützt (18+)“ wird zu einer Übersicht mit Unterseiten:
1. **Übersicht:** Status, Ergebnis der Rollen- und Altersprüfung (aus dem Rollensystem, nur lesend), Stufe, Tempo, Initiative (zurückhaltend / ausgewogen / initiativ / situationsabhängig), Links.
2. **Vorlieben:** aufklappbare Kategorien, je Eintrag eine Zeile mit Bezeichnung, Bewertung, Notiz und Bearbeiten; Filter Alle / Mag ich / Vielleicht / Neutral / Nicht gewünscht / Harte Grenzen.
3. **Grenzen:** eigene Seite mit harten Grenzen und „nicht gewünscht“, mit Symbol und Text (nicht nur Farbe), plus global ausgeschlossene Themen.
4. **Szenenverhalten:** Tempo, Sprache, Übergänge, Nachklang, Rückfragen bei Unsicherheit.
5. **Gedächtnis:** Opt-in, gemerkte Szenen, beendete Szenen, alles löschen.
6. **Vorschau:** „So wirkt es“ (Block) und neu ein Probelauf: eine kurze, harmlose Testsituation (Begrüßung in einer Hütte, ohne Intimes), um Tonfall und Sprache zu sehen. Läuft nur im Speicher, ändert keinen Chat, kein Gedächtnis und keine Beziehung.

## 10. Lokale Modellfähigkeit (§14)

Ohne Gerät nicht messbar. Vorschlag: im Messen-Tab ein Testlauf „Szenen-Regeln“ mit neutralen Testszenen. Geprüft und gespeichert werden nur Ja/Nein-Ergebnisse, nie der Antworttext: setzt das Modell die Markierung `[[stufe:…]]`, bleibt es bei einer harten Grenze außen vor (Testwort ist harmlos, z. B. „Gewitter“), reagiert es nach „Stopp“ kurz und ohne weiterzumachen, hält es Ort und Namen über 20 Nachrichten. Dazu RAM, Zeit bis zum ersten Wort und Temperatur. Das Ergebnis entscheidet, ob Gemma 4 E4B reicht oder das größere GGUF-Modell (llama.cpp) für Szenen empfohlen wird.

## 11. Umsetzung (Reihenfolge, Aufwand, Abhängigkeiten)

| Schritt | Inhalt | Aufwand | hängt ab von |
|---|---|---|---|
| C1 | Katalog + Bewertungsmodell + Prüfung (reine Logik, Tests) | mittel | – |
| C2 | Schema v11, AdultStore, Migration mit Tests | mittel | PR #19 (v10) gemergt |
| C3 | Stoppsignale langsamer / möchte nicht / Themenwechsel; Vielleicht-Rückfrage | klein | C1 |
| C4 | Prompt: Vorlieben nach Stufe, Satz „keine Zustimmung“ | klein | C1 |
| C5 | Profilseite mit Unterseiten, Filter, Grenzen-Seite | groß | C2, PR #19 |
| D1 | Nachklang und Szenenzustände | mittel | C3 |
| D2 | Lernvorschläge mit bisher → neu | mittel | C2 |
| D3 | Gedächtnis-Opt-in je Figur | klein | C2 |
| D4 | Probelauf in der Vorschau | mittel | C5 |
| D5 | Testlauf „Szenen-Regeln“ im Messen-Tab | mittel | – |
| E | Gerätetest durch Patrick, Bericht ohne Intim-Texte | – | alles |

Risiken: Das kleine Modell setzt Markierungen unzuverlässig (Folge: Stufe bleibt stehen, sicher). Suchwörter erkennen Umschreibungen nicht. Viele Einträge im Prompt kosten Kontext, daher Budget und Stufenfilter. Konflikte mit PR #19 in AdultSettingsPage und ChatViewModel, daher C2 und C5 erst nach dessen Merge.

## 12. Empfehlung

Umsetzen wie oben, mit Patricks Dauerfreigabe ohne neue Rückfrage. C1, C3, C4 und D5 sofort (reine Logik), alles mit Datenbank oder Profilseite nach dem Merge von PR #19.
