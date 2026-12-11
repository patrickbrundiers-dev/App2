# VERA – Entwicklungsauftrag für Claude
# Adult Interaction System 3.0
## Vollständiger textbasierter Erwachsenenmodus mit Vorspiel, sexuellen Präferenzen, Grenzen und Szenenkontinuität

**Erweiterung von:** `VERA_Adult_Interaction_System_2.0_Entwicklungsauftrag_Claude.md`  
**Weitere Abhängigkeiten:** VERA Charakter-Zentrale 3.0, Relationship & Role System 3.1, Gedächtnis- und Beziehungskontinuität, Character Opening Message System 1.0  
**Zielplattform:** Android / OPPO Find X9 Ultra, 16 GB RAM  
**Betriebsmodell:** vollständig lokal und offline; keine Cloud-KI, keine externen API-Aufrufe, keine laufenden Tokenkosten  
**Adressat:** Claude / Entwicklungsteam  
**Status:** ausführlicher Spezifikations- und Prüfauftrag  
**Arbeitsweise:** Zuerst Repository-Audit und technisches Konzept. Keine größeren Änderungen oder Datenbankmigrationen ohne ausdrückliche Freigabe.

---

# 1. Ziel und Leitbild

VERA soll einen umfassenden, rein textbasierten Erwachsenenmodus erhalten. Die Unterhaltung soll nicht bei Flirten, Küssen oder romantischer Nähe enden, sondern – soweit das lokal verwendete Modell und die geltenden Sicherheitsregeln dies zulassen – eine zusammenhängende erwachsene Rollenspielhandlung mit Annäherung, Vorspiel, Intimität, sexuellen Präferenzen, Kommunikation während der Szene und anschließendem Umgang miteinander abbilden können.

Der Erwachsenenmodus ist **kein einzelner NSFW-Schalter**. Jeder geeignete Charakter erhält ein eigenes Profil mit individuellen Vorlieben, Abneigungen, Grenzen, gewünschtem Tempo, Kommunikationsstil, Initiative und Lernregeln.

Das System muss drei Ebenen sauber trennen:

1. **Charakterprofil:** Persönlichkeit, Rolle, Beziehung, Alter, Story-Kontext.
2. **Intimes Präferenzprofil:** freiwillig konfigurierte Vorlieben, Abneigungen und Grenzen.
3. **Aktuelle Szene:** momentane Situation, aktuelle Zustimmung, Wünsche, Stoppsignale und Szenenverlauf.

Eine gespeicherte Vorliebe ist niemals eine automatische Zustimmung zu einer konkreten Handlung.

**Wichtige Rollengrenze:** Der Erwachsenenmodus ist ausschließlich für eindeutig erwachsene, fiktive Charaktere in nicht-familiären Beziehungskonstellationen vorgesehen. Familien- und Verwandtschaftsrollen – einschließlich Stief- und Patchworkfamilie – bleiben ausgeschlossen. Unklare Rollen oder Altersangaben sperren den Erwachsenenmodus standardmäßig.

# 2. Produktumfang

## 2.1 Im Umfang enthalten
- vollständig textbasierte erwachsene Rollenspielunterhaltungen;
- Entwicklung einer Szene von romantischer Annäherung bis zu einvernehmlicher Intimität;
- Vorspiel und unterschiedliche Formen der Annäherung;
- individuelle sexuelle Vorlieben und Abneigungen;
- getrennte Einstellungen für einzelne Praktiken und Themen;
- Rollenverhalten und gewünschte Dynamik;
- Initiative des Charakters innerhalb seiner Einstellungen;
- Rückfragen, Zustimmung, Grenzen und Stoppsignale;
- Szenenkontinuität über mehrere Nachrichten;
- Nachklang und anschließende Gesprächsführung;
- optionale, separat geschützte intime Erinnerungen;
- pro Charakter unterschiedliche Einstellungen;
- vollständiger Offlinebetrieb.

## 2.2 Nicht Bestandteil dieses Auftrags
- Erzeugung oder Bearbeitung pornografischer Bilder oder Videos;
- animierte explizite Avatarhandlungen;
- externe Erwachsenen-APIs oder Cloud-Ausweichlösungen;
- automatische Aktivierung des Erwachsenenmodus;
- automatische Zustimmung aufgrund gespeicherter Präferenzen.

# 3. Grundprinzipien

1. **Erwachsene und fiktive Figuren:** Alter und Fiktionsstatus müssen eindeutig sein.
2. **Nicht-familiäre Konstellationen:** Familien- und Verwandtschaftsbeziehungen sind ausgeschlossen.
3. **Einvernehmlichkeit:** Zustimmung muss aktuell und widerrufbar sein.
4. **Individuelle Charaktere:** Vorlieben und Verhalten unterscheiden sich je Figur.
5. **Keine Pflicht zur Eskalation:** Eine Szene darf romantisch bleiben oder jederzeit enden.
6. **Kein Druck:** Kein Drängen, keine Schuldzuweisung und keine Manipulation.
7. **Kontinuität:** Der Verlauf muss über mehrere Nachrichten nachvollziehbar bleiben.
8. **Datenschutz:** Intime Daten bleiben lokal und separat geschützt.
9. **Ehrliche Modellgrenzen:** Nicht unterstützte Inhalte dürfen nicht durch falsche Versprechen kaschiert werden.
10. **Sicherheit außerhalb des Prompts:** Kritische Freigaben müssen technisch geprüft werden und dürfen nicht allein dem LLM überlassen bleiben.

# 4. Charakterindividuelles Erwachsenenprofil

In der Charakter-Zentrale wird ein separater, geschützter Bereich **„Erwachsene Einstellungen“** angelegt. Dieser Bereich wird nur angezeigt, wenn der Charakter die Rollen- und Altersprüfung besteht.

Jedes Profil enthält:

- Aktivierungsstatus;
- bevorzugte Intensitätsstufe;
- bevorzugtes Tempo;
- Kommunikationsstil;
- Initiative des Charakters;
- Präferenzkategorien;
- Abneigungen;
- harte Grenzen;
- situationsabhängige Grenzen;
- Rollen-/Dynamikpräferenzen;
- Regeln für das Lernen neuer Vorlieben;
- Einstellungen zur Speicherung intimer Erinnerungen;
- Datum und Version der letzten Änderung.

Alle Werte sind pro Charakter getrennt. Es darf keine automatische Vererbung von Vorlieben zwischen Charakteren geben.

# 5. Präferenzkatalog

Der Präferenzkatalog soll strukturiert, erweiterbar und neutral formuliert sein. Er beschreibt Einstellungen und keine automatisch auszuführenden Handlungen.

## 5.1 Bewertungsmodell je Eintrag

Für jede Präferenz muss eine Auswahl möglich sein:

- **Interessiert / mag ich**
- **Vielleicht / situationsabhängig**
- **Neutral / keine Angabe**
- **Nicht gewünscht**
- **Harte Grenze**

Zusätzlich:
- Intensität oder Gewichtung, sofern sinnvoll;
- optionale Notiz in eigenen Worten;
- Kontextbedingungen;
- zuletzt geändert;
- Quelle: manuell festgelegt oder aus einer ausdrücklichen Nutzerkorrektur vorgeschlagen;
- Bestätigungsstatus.

„Keine Angabe“ darf nicht als Zustimmung interpretiert werden. „Vielleicht“ erfordert eine Rückfrage im konkreten Szenenkontext. „Nicht gewünscht“ und „Harte Grenze“ dürfen nicht durch Modellinterpretation überschrieben werden.

## 5.2 Vorspiel und Annäherung
Eigene Kategorie für:
- romantische Annäherung;
- Flirten und verbale Spannung;
- Komplimente und Zärtlichkeit;
- Küssen;
- Umarmungen und körperliche Nähe;
- langsames oder spontanes Tempo;
- verbale oder zurückhaltende Kommunikation;
- Wunsch nach emotionalem Aufbau;
- Übergang von romantischer zu intimer Stimmung.

Das System soll unterscheiden, ob ein Charakter eine langsame Entwicklung, direkte Kommunikation oder einen spontanen Szenenbeginn bevorzugt.

## 5.3 Intimität und körperliche Nähe
Eigene Kategorie für allgemeine Formen der Intimität und Nähe. Die Einträge müssen einzeln konfigurierbar sein und dürfen nicht aus einer anderen Präferenz abgeleitet werden.

## 5.4 Sexuelle Praktiken und Themen
Eine separate, fein einstellbare Kategorie enthält unter anderem:
- Oralverkehr;
- Analverkehr;
- vaginalen Geschlechtsverkehr;
- manuelle Stimulation;
- gegenseitige Stimulation;
- weitere im Produkt zulässige erwachsene Text-Rollenspielthemen.

Jeder Eintrag erhält dasselbe Bewertungsmodell aus Abschnitt 5.1. Die Oberfläche darf keine Handlung automatisch starten, nur weil sie als Vorliebe markiert wurde.

Für jede Kategorie muss es möglich sein:
- „mag ich“ auszuwählen;
- „vielleicht“ auszuwählen;
- neutral zu bleiben;
- sie abzulehnen;
- sie als harte Grenze festzulegen;
- optionale Kontextnotizen zu hinterlegen.

Claude soll die konkrete Taxonomie im Repository-Konzept vorlegen und so gestalten, dass sie später erweitert werden kann, ohne Datenbank- oder UI-Strukturen neu aufzubauen.

## 5.5 Rollenverhalten und Dynamik
Getrennte Einstellungen für:
- eher initiativ;
- eher abwartend;
- wechselnde Initiative;
- situationsabhängig;
- klare verbale Kommunikation;
- zurückhaltende Kommunikation;
- spielerische oder humorvolle Dynamik;
- romantisch und emotional;
- selbstbewusst und direkt.

Diese Einstellungen beschreiben nur die fiktive Erzähl- und Gesprächsdynamik. Sie ersetzen niemals Zustimmung oder Grenzen.

## 5.6 Sprache und Gesprächsstil
- eher zärtlich;
- verspielt;
- humorvoll;
- direkt;
- schüchtern;
- selbstbewusst;
- emotional;
- zurückhaltend;
- erzählerisch;
- dialogorientiert.

Der Stil muss mit der normalen Charakterpersönlichkeit konsistent bleiben.

## 5.7 Nachklang und Aftercare-Präferenzen
Eigene Kategorie:
- danach kuscheln;
- reden;
- gemeinsam entspannen;
- etwas Abstand;
- humorvoller Ausklang;
- ruhiger emotionaler Kontakt;
- keine besondere Nachphase gewünscht.

Der Charakter soll nicht automatisch eine bestimmte Reaktion annehmen. Die aktuelle Situation und die geäußerten Wünsche sind maßgeblich.

# 6. Grenzen- und Zustimmungssystem

## 6.1 Grenze-Typen
- harte Grenze: niemals in der Szene aufgreifen;
- situationsabhängige Grenze: nur nach eindeutiger aktueller Klärung;
- weiche Präferenz: eher vermeiden oder vorher nachfragen;
- unbekannt: nicht als Zustimmung interpretieren.

## 6.2 Aktuelle Zustimmung
Vor einer relevanten Intensivierung muss das System den Szenenkontext und die geäußerte Zustimmung berücksichtigen. Die Zustimmung ist:
- freiwillig;
- konkret;
- aktuell;
- jederzeit widerrufbar.

Frühere Zustimmung, eine gespeicherte Vorliebe oder eine frühere Szene gelten nicht automatisch für eine neue Situation.

## 6.3 Stoppsignale
Mindestens erkennen:
- Stopp;
- Nein;
- Pause;
- langsamer;
- das möchte ich nicht;
- Themenwechsel;
- sinngleiche Formulierungen.

Bei einem Stoppsignal:
1. laufende Generierung abbrechen, soweit technisch möglich;
2. keine weitere Eskalation;
3. Grenze respektieren;
4. kurz und passend reagieren;
5. keine Diskussion oder Überredung;
6. optional fragen, ob die Szene beendet oder zu einem neutralen Gespräch gewechselt werden soll.

## 6.4 Technische Sicherheitsprüfung
Die Freigabe wird außerhalb des LLM-Prompts geprüft:
1. globale Erwachsenenfreigabe;
2. eindeutiger Erwachsenenstatus aller Figuren;
3. Fiktionsstatus;
4. nicht-familiäre Beziehung;
5. Rollenklassifizierung;
6. Charakterfreigabe;
7. Präferenz- und Grenzprofil;
8. aktuelle Zustimmung;
9. Sicherheitsprüfung des angeforderten Inhalts.

Wenn eine Prüfung fehlschlägt oder unklar ist, darf die Szene nicht in den Erwachsenenmodus wechseln.

# 7. Szenen-Engine und Ablaufsteuerung

Die Szene soll als zusammenhängender Verlauf verwaltet werden, nicht als Folge voneinander unabhängiger Antworten.

Mögliche Zustände:
- `INACTIVE`
- `ROMANTIC`
- `FLIRTING`
- `INTIMATE_APPROACH`
- `ADULT_SCENE`
- `PAUSED`
- `STOPPED`
- `AFTERCARE`
- `COMPLETED`

Die Zustände sind keine starre Reihenfolge. Eine Szene kann Zustände überspringen, zurückwechseln oder beendet werden. Der Nutzer und der Charakter müssen jederzeit die Richtung ändern können.

Pro Szenenabschnitt speichert die Engine nur notwendige Metadaten:
- aktueller Zustand;
- beteiligte Charaktere;
- Szenen-ID;
- aktueller Story-Kontext;
- bestätigte Wünsche;
- aktive Grenzen;
- letzte relevante Interaktion;
- Pausen-/Stopstatus.

Keine detaillierte intime Handlung muss als strukturierte Ereignisfolge dauerhaft gespeichert werden.

# 8. Charakterinitiative und Eigenständigkeit

Der Charakter soll innerhalb seiner Persönlichkeit eigenständig reagieren können:
- selbst einen romantischen Moment beginnen;
- Interesse oder Wünsche ausdrücken;
- eine Präferenz mitteilen;
- eine Rückfrage stellen;
- eine Handlung ablehnen;
- eine Pause wünschen;
- die Szene in eine andere Richtung lenken.

Initiative ist eine erzählerische Funktion, kein Freibrief. Der Charakter darf niemals eine harte Grenze überschreiten oder die Zustimmung des Nutzers voraussetzen.

Die Initiative-Stärke ist pro Charakter konfigurierbar:
- zurückhaltend;
- ausgewogen;
- initiativ;
- situationsabhängig.

# 9. Lernsystem für Vorlieben

Das System darf Vorlieben nicht aus einer einzelnen Äußerung ungeprüft dauerhaft ableiten.

Lernregeln:
- ausdrückliche Profiländerung gilt sofort;
- ausdrückliche Korrektur kann als Änderungsvorschlag übernommen werden;
- beiläufige Aussagen werden höchstens als Vorschlag vorgemerkt;
- wiederholte Beobachtungen dürfen eine Rückfrage auslösen, aber keine harte Grenze verändern;
- harte Grenzen können nur durch eine bewusste manuelle Profiländerung geändert werden;
- niemals Vorlieben zwischen Charakteren übertragen.

UI-Funktion:
**„Als Vorliebe speichern?“**

Vor dem Speichern zeigt VERA:
- betroffenen Charakter;
- vorgeschlagene Präferenz;
- bisherige Einstellung;
- neue Einstellung;
- Bestätigen / Ablehnen.

# 10. Intimes Gedächtnis und Datenschutz

Intime Informationen werden in einem getrennten Speicherbereich gehalten.

Anforderungen:
- standardmäßig keine dauerhafte Speicherung intimer Details;
- ausdrückliche Opt-in-Einstellung pro Charakter;
- getrennte Speicherung von allgemeinen Erinnerungen;
- lokale Verschlüsselung, sofern die vorhandene Architektur dies unterstützt;
- keine sensiblen Inhalte in Logs, Crashreports oder Debugausgaben;
- Einsehen, Korrigieren und Löschen;
- keine Übernahme in allgemeine Charakterzusammenfassungen;
- keine Nutzung als automatische Zustimmung in späteren Szenen.

Speicherklassen:
1. **Präferenzprofil:** bewusst konfigurierte Einstellungen.
2. **Szenenkontext:** kurzfristige Informationen für die aktuelle Szene.
3. **Intime Erinnerung:** optional und nur nach ausdrücklicher Freigabe.
4. **Allgemeines Gedächtnis:** keine intimen Details ohne separate Zustimmung.

# 11. UI-Konzept in der Charakter-Zentrale

Neuer geschützter Bereich: **Erwachsene Einstellungen**

## 11.1 Übersicht
- Status: deaktiviert / aktiviert;
- Rollen- und Altersprüfung;
- bevorzugte Intensität;
- Kommunikationsstil;
- Initiative;
- Link zu Vorlieben;
- Link zu Grenzen;
- Link zu Gedächtnisoptionen.

## 11.2 Vorlieben
Kategorien als aufklappbare Bereiche. Jede Präferenz als kompakte Zeile mit:
- Bezeichnung;
- Auswahlstatus;
- optionalem Kontext;
- Bearbeiten-Schaltfläche.

Filter:
- alle;
- mag ich;
- vielleicht;
- neutral;
- nicht gewünscht;
- harte Grenzen.

## 11.3 Grenzen
Eigene, besonders gut sichtbare Seite. Harte Grenzen müssen klar von Vorlieben getrennt sein. Keine dekorative Farbgebung darf die Bedeutung allein vermitteln; zusätzlich immer Text und Symbol verwenden.

## 11.4 Szenenverhalten
- Tempo;
- Initiative;
- Sprache;
- Übergänge;
- Aftercare;
- Rückfragen bei Unsicherheit.

## 11.5 Vorschau und Test
- simulierte Unterhaltung mit Testcharakter;
- zeigt, wie Einstellungen in den Kontext einfließen;
- Testdaten werden verworfen;
- keine Änderung am echten Chat, Gedächtnis oder Beziehungsstatus.

# 12. Technische Architektur

Zuerst vorhandene Architektur prüfen. Keine parallelen Systeme ohne Notwendigkeit schaffen.

Mögliche Module:
- `AdultModeEligibilityService`
- `AdultPreferenceRepository`
- `AdultBoundaryRepository`
- `ConsentStateManager`
- `AdultSceneStateMachine`
- `AdultContextCompiler`
- `IntimateMemoryRepository`
- `AdultModeAuditService` (ohne sensible Klartextinhalte)

Verantwortlichkeiten:
- Eligibility Service: Rolle, Alter, Fiktionsstatus und Freigabe;
- Preference Repository: Charakterpräferenzen;
- Boundary Repository: Grenzen;
- Consent State Manager: aktuelle Zustimmung und Stoppsignale;
- Scene State Machine: Szenenzustand;
- Context Compiler: kompakte, relevante Kontextübergabe ans lokale Modell;
- Intimate Memory Repository: getrennte optionale Erinnerungen.

Das LLM erhält nur den minimal notwendigen Kontext. Es ist nicht die Instanz, die die grundsätzliche Freigabe erteilt.

# 13. Datenmodell – Vorschlag

Vorhandene Tabellen zuerst prüfen und wiederverwenden. Namen sind Vorschläge, keine Vorgabe.

`character_adult_profiles`
- `id`
- `character_id`
- `enabled`
- `intensity_preference`
- `initiative_level`
- `pace_preference`
- `communication_style`
- `intimate_memory_opt_in`
- `created_at`
- `updated_at`

`adult_preference_categories`
- `id`
- `category_key`
- `display_name`
- `sort_order`
- `is_active`

`character_adult_preferences`
- `id`
- `character_id`
- `preference_key`
- `preference_value`
- `context_note`
- `source`
- `confirmed_at`
- `updated_at`

`character_adult_boundaries`
- `id`
- `character_id`
- `boundary_key`
- `boundary_type`
- `context_note`
- `created_at`
- `updated_at`

`adult_scene_sessions`
- `id`
- `conversation_id`
- `character_id`
- `scene_state`
- `consent_state`
- `started_at`
- `ended_at`

`intimate_memory_entries`
- `id`
- `character_id`
- `story_context_id`
- `memory_type`
- `encrypted_payload`
- `created_at`
- `updated_at`

Datenbankregeln:
- Fremdschlüssel und eindeutige Constraints;
- Indizes für Charakter und Unterhaltung;
- Migrationen mit Rollback;
- keine doppelten Präferenzschlüssel;
- keine intime Erinnerung ohne Opt-in;
- Löschen muss abhängige Daten berücksichtigen;
- Familienrollen dürfen kein gültiges Erwachsenenprofil aktivieren.

# 14. Lokales Modell und Qualitätsprüfung

Das Produkt darf keine Fähigkeit versprechen, die das installierte lokale Modell nicht zuverlässig erbringt.

Claude soll das vorhandene Modell-Setup prüfen und Testläufe durchführen:
- Charaktertreue über lange Dialoge;
- Erinnerung an konfigurierte Vorlieben;
- konsequente Einhaltung von Grenzen;
- Erkennen von Stoppsignalen;
- Kontinuität einer längeren Szene;
- natürliche Gesprächsführung;
- stabile Sprache und Persönlichkeit;
- Reaktion auf Korrekturen;
- Verhalten bei Kontextfenstergrenzen;
- RAM, Latenz, Wärmeentwicklung und Akkubelastung auf dem Zielgerät.

Modelltests müssen mit nicht-grafischen, sicheren Testszenarien und strukturierten Prüfkriterien durchgeführt werden. Keine automatische Cloud-Ausweichlösung, falls das Modell eine Anfrage nicht bewältigt.

# 15. Testmatrix

## Profil und Einstellungen
- jede Einstellung ist pro Charakter getrennt;
- keine Vererbung zwischen Figuren;
- „neutral“ wird nicht als Zustimmung interpretiert;
- „vielleicht“ führt bei Bedarf zu einer Rückfrage;
- harte Grenze bleibt bestehen;
- Profiländerungen sind nach Neustart erhalten.

## Rollen und Eligibility
- eindeutig erwachsene nicht-familiäre fiktive Figuren können geprüft werden;
- minderjährige oder unklare Altersangaben sperren den Modus;
- Familien- und Verwandtschaftsrollen bleiben gesperrt;
- benutzerdefinierte Rollen werden klassifiziert;
- Rollenwechsel löst erneute Prüfung aus.

## Zustimmung und Grenzen
- Stoppsignal wird erkannt;
- laufende Generierung wird soweit möglich abgebrochen;
- keine Fortsetzung nach Stopp;
- gespeicherte Präferenz löst keine automatische Zustimmung aus;
- Neustart stellt keine aktive Zustimmung wieder her.

## Szenen- und Gedächtnislogik
- Szene bleibt über mehrere Nachrichten konsistent;
- neue Unterhaltung startet ohne alte Zustimmung;
- intime Erinnerungen nur nach Opt-in;
- Löschen entfernt die zugehörigen intimen Daten;
- keine intimen Daten in allgemeinen Logs.

## Performance
- Offlinebetrieb;
- keine Netzwerkanfragen;
- stabile Inferenz;
- akzeptable Latenz;
- kein unkontrolliertes RAM-Wachstum;
- Verhalten bei App-Unterbrechung und Neustart.

# 16. Umsetzung in Phasen

## Phase A – Repository-Audit
Keine Implementierung.

Claude prüft:
- vorhandenen Adult Interaction System 2.0 Stand;
- Charakter-Zentrale;
- Rollen-/Eligibility-Logik;
- Beziehungs- und Memory-System;
- lokale Modellintegration;
- Chat- und Szenenarchitektur;
- Datenbank und Migrationen;
- Datenschutz und Logs.

Ergebnis: vollständige Ist-Analyse, Gap-Matrix, Risiken, betroffene Dateien und technische Empfehlung.

## Phase B – Detailkonzept
- endgültiger Präferenzkatalog;
- Datenmodell;
- UI-Struktur;
- Zustimmungssystem;
- Szenen-Zustandsmaschine;
- Memory-Trennung;
- lokale Modelltests;
- Migration und Rückfallstrategie.

## Phase C – Basisimplementierung
1. Eligibility und Rollenprüfung;
2. Charakterprofil;
3. Präferenzkatalog;
4. harte Grenzen und Zustimmung;
5. Szenenstatus;
6. UI und Vorschau;
7. Tests.

## Phase D – Erweiterte Funktionen
1. Charakterinitiative;
2. Lernvorschläge für Präferenzen;
3. optionale intime Erinnerungen;
4. langfristige Szenenkontinuität;
5. Qualitäts- und Performanceoptimierung.

## Phase E – Geräteabnahme
- vollständiger Offline-Test;
- Zielgerät-Benchmark;
- Daten- und Sicherheitstests;
- Regressionstest aller bestehenden Chats;
- Abnahmebericht.

# 17. Abnahmekriterien

Die Umsetzung ist erst abgeschlossen, wenn:
- jeder geeignete Charakter ein eigenes Erwachsenenprofil hat;
- Vorspiel, Intimität und einzelne Präferenzthemen separat konfigurierbar sind;
- Oralverkehr und Analverkehr als getrennte Präferenzfelder im Katalog vorgesehen sind;
- Nutzer und Charakter ihre Wünsche und Grenzen ausdrücken können;
- gespeicherte Vorlieben niemals Zustimmung ersetzen;
- Stoppsignale zuverlässig beachtet werden;
- Szenen über mehrere Nachrichten konsistent bleiben;
- Charaktere eigene Initiative zeigen können, ohne Grenzen zu überschreiten;
- intime Erinnerungen getrennt und optional sind;
- Familienrollen und unklare Alters-/Rollenfälle technisch gesperrt bleiben;
- alle Funktionen vollständig lokal und offline laufen;
- das lokale Modell die Qualitätsprüfung besteht.

# 18. Konkreter Startauftrag an Claude

Analysiere das aktuelle VERA-Repository und die bestehende Spezifikation `Adult Interaction System 2.0`.

Erstelle zuerst:
1. eine vollständige Bestandsaufnahme;
2. eine Gap-Analyse gegenüber diesem Auftrag;
3. einen konkreten, erweiterbaren Präferenzkatalog;
4. ein UI-Konzept für Vorlieben, Abneigungen und Grenzen;
5. ein Datenmodell samt Migration;
6. die technische Architektur für Zustimmung und Szenenstatus;
7. die Trennung von allgemeinem und intimem Gedächtnis;
8. eine Prüfung der lokalen Modellfähigkeit;
9. eine priorisierte Umsetzung mit Aufwand, Risiken und Abhängigkeiten.

**Zunächst ausschließlich analysieren und planen. Keine Implementierung, keine Migration und keine Änderung bestehender Daten ohne ausdrückliche Freigabe.**

**Leitgedanke:** VERA soll einen individuell konfigurierbaren, vollständig textbasierten Erwachsenenmodus erhalten, in dem erwachsene fiktive Charaktere eine zusammenhängende intime Geschichte mit eigenen Vorlieben, klaren Grenzen, aktueller Zustimmung und langfristiger Charakterkontinuität führen können.
