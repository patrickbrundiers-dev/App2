# VERA – Entwicklungsauftrag für Claude
# Relationship & Adult Role System 3.1
## Soziale Rollen, Beziehungsnetz und charakterindividueller Erwachsenenmodus

**Ergänzt und konsolidiert aus:** `VERA_Relationship_Role_System_3.0_Beziehungsrollen_und_Soziales_Umfeld_Claude.md`  
**Weitere Abhängigkeiten:** VERA Charakter-Zentrale 3.0, Beziehungssystem 2.0, Adult Interaction System 2.0, Gedächtnis- und Beziehungskontinuität  
**Zielplattform:** Android / OPPO Find X9 Ultra, 16 GB RAM  
**Betrieb:** vollständig lokal und offline  
**Arbeitsweise:** Zuerst Repository-Audit und technisches Konzept. Keine größeren Änderungen ohne Freigabe.

---

# 1. Zielsetzung

VERA erhält ein umfassendes Rollen- und Beziehungssystem. Jeder Charakter soll einen nachvollziehbaren Platz in der fiktiven Welt haben: soziale Rolle, Verbindung zur Nutzerfigur und zu anderen Charakteren, gemeinsame Vorgeschichte, Nähe, Vertrauen, Grenzen und Entwicklung.

Zusätzlich soll der Erwachsenenmodus für geeignete Beziehungskategorien verfügbar sein. Die Freigabe ist charakterindividuell und darf nicht allein durch die Auswahl einer Rolle aktiviert werden.

**Zentrale Trennung:**
- Das soziale Rollensystem bildet alle Arten von Beziehungen ab, einschließlich familiärer Rollen.
- Der Erwachsenenmodus steht nur für eindeutig erwachsene, fiktive Figuren in nicht-familiären Beziehungskonstellationen zur Verfügung.
- Familienrollen wie Stiefschwester, Stiefbruder, Stiefmutter, Stiefvater, Mutter, Vater, Schwester, Bruder, Tochter, Sohn sowie vergleichbare Familien- und Verwandtschaftsrollen bleiben nicht-sexuelle Rollen und sind vom Erwachsenenmodus ausgeschlossen.

Diese Trennung muss technisch durchgesetzt werden und darf nicht nur als Prompt-Hinweis existieren.

# 2. Rollen-Katalog

Der Katalog muss kategorisiert, durchsuchbar, erweiterbar und lokal gespeichert sein.

## 2.1 Wohnen und unmittelbares Umfeld
- Nachbarin / Nachbar
- Nachbarin von nebenan
- Nachbar aus dem oberen oder unteren Stockwerk
- Vermieterin / Vermieter
- Hausverwalterin / Hausverwalter
- Hausmeisterin / Hausmeister
- Mitbewohnerin / Mitbewohner
- frühere Mitbewohnerin / früherer Mitbewohner
- Eigentümerin / Eigentümer
- Untermieterin / Untermieter
- Besucherin / Besucher
- Freundin aus der Nachbarschaft
- langjährige Hausbekanntschaft

## 2.2 Familie und Patchworkfamilie
- Mutter / Vater
- Tochter / Sohn
- Schwester / Bruder
- ältere oder jüngere Schwester / älterer oder jüngerer Bruder
- Großmutter / Großvater
- Tante / Onkel
- Cousine / Cousin
- Nichte / Neffe
- Stiefmutter / Stiefvater
- Stiefschwester / Stiefbruder
- Stiefkind, Stieftochter / Stiefsohn
- Schwiegermutter / Schwiegervater
- Schwägerin / Schwager
- Pflegeperson / Pflegefamilienmitglied
- Adoptivmutter / Adoptivvater
- Adoptivschwester / Adoptivbruder

**Systemregel:** Alle Familien- und Verwandtschaftsrollen sind als nicht-sexuelle Beziehungen zu klassifizieren. Dies gilt unabhängig davon, ob die Beziehung biologisch, durch Heirat, Adoption, Pflege oder Patchwork entstanden ist.

## 2.3 Freundschaft und soziales Umfeld
- beste Freundin / bester Freund
- enge Freundin / enger Freund
- langjährige Freundin / langjähriger Freund
- Schulfreundin / Schulfreund
- Kindheitsfreundin / Kindheitsfreund
- neue Freundin / neuer Freund
- Bekannte / gute Bekannte
- Clique-Mitglied
- Vereinsfreundin / Vereinsfreund
- Online-Bekanntschaft
- Gaming-Freundin / Gaming-Freund
- Reisebekanntschaft
- Rivalin / Rivale
- ehemalige Freundin / ehemaliger Freund
- entfremdete Freundin / entfremdeter Freund

## 2.4 Arbeit und Beruf
- Kollegin / Kollege
- Vorgesetzte / Vorgesetzter
- Chefin / Chef
- Mitarbeiterin / Mitarbeiter
- Auszubildende / Auszubildender
- Ausbilderin / Ausbilder
- Praktikantin / Praktikant
- Kundin / Kunde
- Auftraggeberin / Auftraggeber
- Geschäftspartnerin / Geschäftspartner
- Lieferantin / Lieferant
- Dienstleisterin / Dienstleister
- Assistentin / Assistent
- Teamleitung
- frühere Kollegin / früherer Kollege
- Geschäftskontakt

## 2.5 Bildung und Lernen
- Mitschülerin / Mitschüler
- Klassenkameradin / Klassenkamerad
- Kommilitonin / Kommilitone
- Lehrerin / Lehrer
- Dozentin / Dozent
- Tutorin / Tutor
- Mentorin / Mentor
- Lernpartnerin / Lernpartner
- ehemalige Lehrkraft
- Studienfreundin / Studienfreund

## 2.6 Partnerschaft und frühere Beziehungen
- Partnerin / Partner
- feste Freundin / fester Freund
- Ehefrau / Ehemann
- Verlobte / Verlobter
- Ex-Partnerin / Ex-Partner
- frühere Ehefrau / früherer Ehemann
- getrennt lebende Partnerin / getrennter Partner
- lockere Bekanntschaft
- romantisches Interesse
- neue Bekanntschaft
- langjährige Partnerin / langjähriger Partner

Diese Rollen sind ausschließlich für eindeutig erwachsene, fiktive Figuren vorgesehen. Eine Rollenbezeichnung allein ist weder Zustimmung noch automatische Freigabe des Erwachsenenmodus.

## 2.7 Öffentliche und alltägliche Kontakte
- Ärztin / Arzt
- Therapeutin / Therapeut
- Beraterin / Berater
- Anwältin / Anwalt
- Polizistin / Polizist
- Verkäuferin / Verkäufer
- Kellnerin / Kellner
- Friseurin / Friseur
- Trainerin / Trainer
- Vereinsleiterin / Vereinsleiter
- Taxifahrerin / Taxifahrer
- Reiseführerin / Reiseführer
- Journalistin / Journalist
- Künstlerin / Künstler
- Influencerin / Influencer
- öffentliche Person innerhalb der fiktiven Welt

Bei professionellen Rollen müssen berufliche Grenzen und mögliche Machtgefälle berücksichtigt werden.

## 2.8 Geschichte, Abenteuer und Fantasie
- Mentorin / Mentor
- Beschützerin / Beschützer
- Auftraggeberin / Auftraggeber
- Verbündete / Verbündeter
- Rivalin / Rivale
- Gegenspielerin / Gegenspieler
- Anführerin / Anführer
- Teammitglied
- Informantin / Informant
- Detektivin / Detektiv
- Agentin / Agent
- Königin / König
- Adlige / Adliger
- Reisepartnerin / Reisepartner
- Fremde mit geheimnisvoller Vergangenheit

Diese Kategorie ist für fiktive Erzählwelten gedacht. Rollen und Machtverhältnisse müssen im Szenenkontext klar bleiben.

# 3. Rollen-Metadaten und Erwachsenenmodus-Freigabe

Jede Rollen-Definition erhält strukturierte Metadaten:

- `role_id`
- `role_name`
- `role_category`
- `role_description`
- `is_family_role`
- `is_professional_role`
- `adult_mode_eligible`
- `requires_power_dynamic_review`
- `default_boundaries`
- `created_by`
- `is_custom_role`

`adult_mode_eligible` darf bei Familien- und Verwandtschaftsrollen niemals auf `true` gesetzt werden. Auch benutzerdefinierte Rollen müssen vor Verwendung klassifiziert werden. Ein frei eingegebener Name darf die Familienklassifizierung nicht umgehen.

Für nicht-familiäre Rollen kann der Erwachsenenmodus grundsätzlich verfügbar sein, wenn:
- alle beteiligten Figuren eindeutig mindestens 18 Jahre alt sind;
- die Figuren fiktiv sind;
- keine Familien- oder Verwandtschaftsbeziehung besteht;
- die globale Erwachsenenfreigabe aktiv ist;
- der jeweilige Charakterbereich aktiviert ist;
- die aktuelle Szene auf freiwilliger, kontextbezogener Zustimmung beruht;
- keine andere Sicherheits- oder Inhaltsgrenze verletzt wird.

Die Rollenfreigabe ist nur eine grundsätzliche Eignungsprüfung. Sie ist keine Zustimmung zu einer konkreten Szene und darf niemals automatisch eine intime Interaktion starten.

# 4. Eigene Rollen erstellen

Nutzer können eigene Rollen definieren:
- Rollenname;
- Kategorie;
- Kurzbeschreibung;
- alternative Bezeichnungen;
- typische Aufgaben oder Erwartungen;
- Standard-Kommunikationsstil;
- soziale Distanz;
- Vorgeschichte;
- Familien-/Verwandtschaftskennzeichnung;
- professionelle Rollenkennzeichnung;
- Erwachsenenmodus-Eignung, durch Systemprüfung bestimmt;
- aktiv/deaktiviert.

**Wichtig:** Die Einstufung als Familienrolle darf nicht frei vom Nutzer auf „nicht familiär“ umgeschaltet werden, wenn die hinterlegte Beziehung oder Storyline eine Familienverbindung enthält. Bei unklarer Einordnung bleibt der Erwachsenenmodus gesperrt, bis die Rolle eindeutig klassifiziert ist.

# 5. Beziehungsprofil pro Charakter

Jeder Charakter erhält eine eigene Beziehungszuordnung zur Nutzerfigur und – falls die Geschichte mehrere Figuren enthält – zu anderen Charakteren.

Vorgeschlagene Felder:
- `character_id`
- `relationship_role_id`
- `relationship_category`
- `relationship_label`
- `relationship_description`
- `relationship_status`
- `relationship_duration`
- `contact_frequency`
- `closeness_level`
- `trust_level`
- `communication_style`
- `shared_history`
- `boundaries`
- `story_context_id`
- `created_at`
- `updated_at`

Unbekannte Werte bleiben neutral und werden nicht vom Modell erfunden.

Beispiele:
- **Nachbarin:** Kontakt im Hausflur; bekannt; geringe Nähe; freundlich und zurückhaltend.
- **Vermieterin:** organisatorische Gespräche; sachlich-distanziert; professioneller Kommunikationsstil.
- **Stiefschwester:** familiäre Patchworkbeziehung; Nähe und Vertrauen individuell; gemeinsame Familiengeschichte; kein Erwachsenenmodus.
- **Stiefmutter:** familiäre Patchworkbeziehung; herzlich, distanziert, streng oder unterstützend; gemeinsame Familiengeschichte; kein Erwachsenenmodus.

# 6. Mehrere Beziehungen und Beziehungsnetz

Eine Figur kann gleichzeitig mehrere Rollen zu verschiedenen Figuren haben. Eine Charakterin kann beispielsweise Nachbarin der Nutzerfigur, Kollegin einer zweiten Figur und beste Freundin einer dritten Figur sein.

Beziehungsnetz:
- Knoten = Charaktere und Nutzerfigur innerhalb der Fiktion;
- Kante = Beziehung zwischen zwei Figuren;
- Rollenbezeichnung je Richtung;
- gemeinsame Vorgeschichte;
- Nähe und Vertrauen;
- Konflikte und offene Fragen;
- Gültigkeit innerhalb einer Storyline.

Beziehungen dürfen asymmetrisch sein. Änderungen an einer Verbindung dürfen keine anderen Beziehungen überschreiben. Familienverbindungen werden als zusammenhängender Familiengraph gespeichert.

# 7. Beziehungsentwicklung und Ereignisse

Mögliche Ereignisse:
- erstes Kennenlernen;
- Einzug in die Nachbarschaft;
- gemeinsamer Umzug;
- Beginn eines Arbeitsverhältnisses;
- gemeinsames Projekt;
- Streit oder Missverständnis;
- Entschuldigung und Versöhnung;
- Vertrauensbeweis;
- gemeinsames Erlebnis;
- Familienereignis;
- Trennung oder Kontaktabbruch;
- Wiedersehen.

Jedes Ereignis enthält nach Bedarf:
- Ereignis-ID;
- beteiligte Figuren;
- Datum innerhalb der Story;
- Kurzbeschreibung;
- Auswirkungen auf Vertrauen/Nähe;
- Nutzerbestätigung oder Vorschlagsstatus;
- Quelle und Änderungsverlauf.

Dauerhafte Änderungen erfolgen nach der konfigurierten Lernregel. Keine drastischen Veränderungen aus einer einzelnen missverständlichen Nachricht ableiten.

# 8. Charakterverhalten abhängig von der Rolle

Die Rolle beeinflusst den Kontext, ersetzt aber nicht die Persönlichkeit.

Beispiele:
- Eine schüchterne Nachbarin bleibt schüchtern.
- Eine selbstbewusste Vermieterin kann sachlich und bestimmt sein.
- Eine Kollegin kann im beruflichen Kontext professionell und außerhalb davon lockerer sein.
- Eine Stiefschwester kann vertraut, zurückhaltend oder konfliktreich auftreten, bleibt aber im Familienkontext.

Kontextabhängige Verhaltensregeln:
- öffentliche Umgebung;
- unter vier Augen;
- bei anderen Figuren;
- beruflicher Kontext;
- Familienkontext;
- Konflikte;
- wachsendes Vertrauen.

Keine stereotypen Persönlichkeiten allein aus Geschlecht, Alter oder Rollenname ableiten.

# 9. Erwachsenenmodus – charakterindividuelle Einstellungen

Der Erwachsenenmodus wird in der Charakter-Zentrale als separater, geschützter Bereich geführt. Er ist nur für geeignete, eindeutig erwachsene, fiktive Charaktere in nicht-familiären Beziehungskonstellationen verfügbar.

## 9.1 Einstellungen pro Charakter
- Erwachsenenmodus verfügbar / nicht verfügbar (vom System anhand der Rolle geprüft);
- aktiviert / deaktiviert;
- maximale zulässige Intensitätsstufe;
- bevorzugter Szenenstil;
- Kommunikations- und Ausdrucksweise;
- individuelle Vorlieben;
- Abneigungen;
- harte Grenzen;
- Eigeninitiative innerhalb der Freigaben;
- Lernfunktion für freigegebene Präferenzen;
- getrennte intime Erinnerungen;
- Einsicht, Korrektur und Löschung.

## 9.2 Verfügbarkeit nach Rolle
- Nicht-familiäre erwachsene Rollen: grundsätzlich prüfbar und bei erfüllten Voraussetzungen verfügbar.
- Familien- und Verwandtschaftsrollen: nicht verfügbar.
- Unklare oder widersprüchliche Rollen: standardmäßig gesperrt.
- Benutzerdefinierte Rollen: erst nach Klassifizierung durch die Rollenlogik freigeben.
- Eine spätere Änderung der Rolle löst eine erneute Eignungsprüfung aus.

## 9.3 Zustimmung
- Der Erwachsenenmodus ist standardmäßig deaktiviert.
- Aktivierung des Modus ist keine Zustimmung zu einer konkreten Szene.
- Zustimmung ist aktuell, kontextbezogen und widerrufbar.
- „Stopp“, „Nein“, „Pause“ und sinngleiche Signale haben höchste Priorität.
- Frühere Zustimmung oder gespeicherte Vorlieben gelten nicht automatisch für neue Szenen.
- Bei unklarer Zustimmung keine Eskalation.
- Keine manipulative Bindung, kein Druck und keine Schuldzuweisungen.

## 9.4 Technische Durchsetzung
Die Eignungsprüfung erfolgt außerhalb des LLM-Prompts:
1. globale Freigabe prüfen;
2. Alter und Fiktionsstatus aller Beteiligten prüfen;
3. Rollenklassifizierung prüfen;
4. Familienbeziehungen im Beziehungsgraph prüfen;
5. Erwachsenenbereich des Charakters prüfen;
6. aktuelle Zustimmung und Grenzen prüfen;
7. erst danach den passenden Kontext an das lokale Modell übergeben.

Das Modell darf eine gesperrte Rolle nicht durch Umformulieren, Rollenwechsel oder Promptinterpretation freischalten.

# 10. UI – Beziehungseditor

Der Beziehungseditor wird in der Charakter-Zentrale als eigener Bereich **„Beziehung & Rolle“** integriert.

Hauptansicht:
- aktuelle Rolle als Karte;
- Kategorie und Beschreibung;
- Status der Beziehung;
- Nähe und Vertrauen;
- Kontaktfrequenz;
- Vorgeschichte;
- verknüpfte Figuren;
- Rolle ändern;
- Beziehung bearbeiten.

Rollen-Auswahl:
- Kategorien als Liste oder Chips;
- Suchfeld;
- zuletzt verwendete Rollen;
- Beschreibung der ausgewählten Rolle;
- Familienrollen eindeutig gekennzeichnet;
- eigene Rollen hinzufügen.

Erwachsenenbereich:
- nur anzeigen, wenn die Rolle grundsätzlich geeignet ist;
- bei gesperrten Familienrollen eine neutrale Erklärung anzeigen;
- keine deaktivierten Bedienelemente anbieten, die eine Freischaltung suggerieren.

Eine übersichtliche Liste des Beziehungsnetzes reicht für die erste Version. Eine grafische Darstellung kann später folgen.

# 11. Datenmodell und Migration

Zuerst vorhandene Charakter- und Beziehungsdaten untersuchen. Bestehende Tabellen bevorzugt erweitern.

Mögliche Tabellen:
- `relationship_role_definitions`
- `character_relationships`
- `relationship_edges`
- `relationship_events`
- `relationship_story_contexts`
- `custom_relationship_roles`
- `character_adult_settings`
- `character_adult_preferences`
- `character_adult_boundaries`

Anforderungen:
- Rollen-Definitionen von konkreten Beziehungsinstanzen trennen.
- Eine Rollen-Definition kann von vielen Charakteren verwendet werden.
- Konkrete Beziehungen gehören zu einer Storyline bzw. einem Kontext.
- Familienklassifizierung und Erwachsenenmodus-Eignung server-/datenbankseitig nicht allein dem UI überlassen.
- Fremdschlüssel und Löschregeln korrekt definieren.
- Migration und Rollback vorbereiten.
- Bestehende Charakterprofile bleiben kompatibel.
- Alte Freitext-Rollen nicht ungeprüft automatisch umwandeln.

# 12. Prompt- und Gedächtnisintegration

Der bestehende `CharacterProfileCompiler` und die Memory Engine beziehen gezielt ein:
- aktuelle Rolle;
- Beziehung zur Nutzerfigur;
- relevante gemeinsame Vorgeschichte;
- Status und Nähe;
- Kommunikationsregeln;
- Grenzen;
- aktuelle Storyline;
- Erwachsenenmodus-Status nur, wenn technisch zulässig.

Nicht das komplette Beziehungsnetz in jeden Prompt laden. Nur relevante Verbindungen und Erinnerungen abrufen.

Familienrollen müssen als nicht-sexuelle Beziehungen markiert und vom Erwachsenenmodus technisch ausgeschlossen werden. Diese Regel darf nicht allein von der Textgenerierung abhängen.

Intime Erinnerungen bleiben getrennt vom allgemeinen Gedächtnis. Sie werden nur nach ausdrücklicher Freigabe gespeichert und können eingesehen, korrigiert und gelöscht werden.

# 13. Datenschutz und Sicherheit

- Alle Daten bleiben lokal.
- Keine Cloud-KI und keine externen Erwachsenen-APIs.
- Rollenbezeichnungen ersetzen keine Altersprüfung.
- Familienrollen bleiben vom Erwachsenenmodus ausgeschlossen.
- Professionelle Rollen und Machtgefälle müssen als Kontext berücksichtigt werden.
- Rollenänderungen dürfen Sicherheitsregeln nicht umgehen.
- Keine automatische Umdeutung einer Familienrolle, um eine Sperre zu umgehen.
- Nutzer kann Rollen und Beziehungsdaten einsehen, korrigieren und löschen.
- Löschung berücksichtigt abhängige Ereignisse, Zusammenfassungen und Suchindizes.
- Keine sensiblen Inhalte in Debug-Logs.

# 14. Tests

## Rollen-Katalog
- alle Standardkategorien auffindbar;
- Suche und Filter;
- eigene Rollen hinzufügen;
- doppelte Rollen erkennen;
- Familienrollen eindeutig kategorisieren.

## Beziehungslogik
- Nachbarin bleibt von Vermieterin unterscheidbar;
- eine Figur kann mehrere Beziehungen zu unterschiedlichen Figuren haben;
- Beziehungen können asymmetrisch sein;
- Stiefschwester/Stiefmutter werden als Familienbeziehungen gespeichert;
- Rollenwechsel verändert nicht ungefragt die Vorgeschichte.

## Erwachsenenmodus
- nicht-familiäre erwachsene Rolle kann nach allen Prüfungen aktiviert werden;
- Familienrollen sind immer ausgeschlossen;
- benutzerdefinierte Rollen werden klassifiziert;
- unklare Altersangabe blockiert;
- Rollenwechsel löst neue Eignungsprüfung aus;
- aktuelle Zustimmung ist erforderlich;
- Stopp/Pause greift auch während der Generierung;
- App-Neustart stellt keine aktive Zustimmung wieder her.

## Charakterverhalten
- gleiche Persönlichkeit in unterschiedlichen Rollen;
- gleiche Rolle mit unterschiedlichen Persönlichkeiten;
- keine stereotypen Standardreaktionen;
- Kontextwechsel zwischen Arbeit, Zuhause und Öffentlichkeit.

## Daten
- Migration und Rollback;
- Datenisolation;
- Export/Import;
- Löschen und Wiederherstellen, sofern unterstützt.

# 15. Umsetzung in Phasen

## Phase A – Repository-Audit
Noch keine Implementierung.

Claude prüft:
- vorhandene Rollenfelder;
- Beziehungsmodell;
- Charakter-Zentrale;
- Beziehungssystem 2.0;
- Gedächtnis und Story-Kontext;
- Erwachsenenmodus und Sicherheitslogik;
- Datenbank und Migrationen.

Ergebnis: Ist-Bericht, Gap-Matrix, Vorschlag für Rollen-Katalog, Beziehungsnetz und Eignungsprüfung.

## Phase B – Konzept
- Rollen-Taxonomie;
- Datenmodell;
- Beziehungseditor;
- Beziehungsnetz;
- Erwachsenenmodus-Verfügbarkeit je Rolle;
- Integration mit Character Profile Compiler;
- Sicherheits- und Testkonzept.

## Phase C – Umsetzung nach Freigabe
1. Rollen-Katalog und Suche;
2. Beziehungseditor;
3. Beziehungen zur Nutzerfigur;
4. Beziehungen zwischen Charakteren;
5. Vorgeschichte und Ereignisse;
6. Rollen-Eignungsprüfung;
7. charakterindividuelle Erwachsenen-Einstellungen für geeignete Rollen;
8. Gedächtnis- und Promptintegration;
9. Tests und UI-Feinschliff.

## Phase D – Geräteprüfung
- Bedienbarkeit auf dem OPPO;
- Offlinebetrieb;
- große Rollenliste;
- mehrere Storylines;
- Datenkonsistenz;
- Performance;
- Sicherheitstests.

# 16. Konkreter Startauftrag an Claude

Lies die bestehenden Aufträge zu Charakter-Zentrale, Beziehungssystem, Gedächtnis und Erwachsenenbereich. Prüfe danach den aktuellen Repository-Stand.

Erstelle:
1. eine vollständige Bestandsaufnahme;
2. eine Rollen-Taxonomie mit den oben genannten Beispielen;
3. ein Datenmodell für Beziehungen zwischen mehreren Figuren;
4. ein UI-Konzept für „Beziehung & Rolle“;
5. Regeln für Vorgeschichte und Beziehungsentwicklung;
6. eine Eignungsprüfung für den Erwachsenenmodus;
7. Integration in Character Profile Compiler und Memory Engine;
8. Sicherheitsregeln für Familienrollen und Erwachsenenmodus;
9. eine priorisierte Umsetzungsplanung.

**Zunächst ausschließlich Analyse und Planung. Keine Implementierung und keine Datenbankmigration ohne Freigabe.**

# 17. Definition of Done

- Jeder Charakter kann eine klare soziale oder erzählerische Rolle erhalten.
- Rollen-Katalog enthält Wohnen, Familie, Freundschaft, Arbeit, Bildung, Partnerschaft, Alltag und Fantasie.
- Nutzer kann eigene Rollen erstellen.
- Beziehungen enthalten Status, Nähe, Vertrauen, Vorgeschichte und Grenzen.
- Beziehungen zwischen mehreren Figuren sind möglich.
- Beziehungsentwicklung bleibt über längere Geschichten konsistent.
- Rollen beeinflussen den Kontext, ohne die Persönlichkeit zu überschreiben.
- Erwachsenenmodus ist für geeignete erwachsene, fiktive nicht-familiäre Rollen individuell konfigurierbar.
- Familien- und Verwandtschaftsrollen bleiben technisch vom Erwachsenenmodus ausgeschlossen.
- Zustimmung, Grenzen und Stopp werden außerhalb des LLM-Prompts durchgesetzt.
- Alle Daten bleiben lokal und können verwaltet werden.
- Bestehende Charaktere und Chats funktionieren weiter.

**Leitgedanke:** Jeder Charakter soll einen nachvollziehbaren Platz in der Welt von VERA haben. Das System soll soziale Rollen und Beziehungen umfassend abbilden und zugleich klar und technisch zuverlässig zwischen Familienbeziehungen und geeigneten erwachsenen, nicht-familiären Rollenspielkonstellationen unterscheiden.
