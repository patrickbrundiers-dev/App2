# VERA – Entwicklungsauftrag
# Adult Interaction System 2.0
## Charakterindividuelle Intimität, Präferenzen, Szenenkontinuität und eigenständiges Verhalten

**Zielplattform:** OPPO Find X9 Ultra, Android, 16 GB RAM  
**Betriebsmodell:** vollständig lokal auf dem Smartphone  
**Adressat:** Claude / Entwicklungsteam  
**Status:** Spezifikation und Prüfauftrag – zuerst Repository analysieren, anschließend Umsetzungsvorschlag vorlegen  
**Priorität:** Hoch  
**Abhängigkeiten:** VERA Masterplan, Erwachsenen-Intimmodus, Beziehungssystem 2.0, Gedächtnis- und Beziehungskontinuität, Charakter-Voreinstellungen

---

# 1. Ziel und Leitbild

VERA soll ein ausgereiftes, charakterindividuelles Erwachsenen-Interaktionssystem erhalten. Der Erwachsenenbereich darf nicht wie ein allgemeiner Schalter funktionieren, der bei jedem Charakter dieselbe Reaktion auslöst. Stattdessen soll jede eindeutig erwachsene, fiktive Figur eine eigene Persönlichkeit, eigene Vorlieben, Abneigungen, Grenzen, Kommunikationsweisen und ein eigenes Entwicklungsmuster besitzen.

Die intime Interaktion muss zur Persönlichkeit der jeweiligen Figur passen. Eine zurückhaltende Figur soll nicht ohne nachvollziehbaren Grund wie eine dominante, sehr selbstbewusste Figur reagieren. Eine humorvolle Figur soll ihren Humor auch in passenden intimen Gesprächsmomenten behalten können. Eine ruhige oder analytische Figur soll nicht plötzlich eine völlig fremde Ausdrucksweise annehmen.

Das System soll:
- alle im Produkt vorgesehenen Intensitätsstufen von romantisch und sinnlich bis zu expliziten Erwachsenen-Textdialogen unterstützen, soweit das lokal verwendete Modell dies zuverlässig leisten kann;
- Szenen und Dialoge zusammenhängend fortführen können;
- innerhalb ausdrücklich gesetzter Grenzen und aktueller Zustimmung natürlich auf den Kontext reagieren;
- individuelle fiktionale Wünsche, Präferenzen und Grenzen der Charaktere darstellen;
- bei Unwohlsein, fehlender Zustimmung oder einer persönlichen Grenze glaubwürdig ablehnen oder die Richtung ändern können;
- aus Interaktionen lernen, aber nur nach der vom Nutzer gewählten Freigabe;
- intime Erinnerungen strikt vom realen Nutzerprofil und vom allgemeinen Gedächtnis trennen;
- ohne Internet, Cloud-KI, externe NSFW-API, laufende Tokenkosten oder Serverabhängigkeit funktionieren.

**Wichtig:** Die technische Machbarkeit und die tatsächliche Textqualität müssen auf dem realen Zielgerät geprüft werden. Keine Modellfähigkeit darf nur aufgrund von Marketingangaben oder theoretischen Benchmarks als gegeben gelten.

# 2. Vom Nutzer festgelegte Produktentscheidungen

Die folgenden Entscheidungen sind verbindliche Produktanforderungen:

| Bereich | Festlegung |
|---|---|
| Intensität | Alle vorgesehenen Stufen: romantisch, sinnlich, erotisch und expliziter Erwachsenen-Textmodus |
| Szenenentwicklung | VERA darf die Intensität innerhalb der ausdrücklich festgelegten Grenzen und der aktuellen Zustimmung weiterentwickeln |
| Präferenzen | Präferenzen können sich über die Zeit entwickeln |
| Persönlichkeit | Charaktereigenschaften beeinflussen ausdrücklich auch das intime Verhalten |
| Individualität | Jeder Charakter erhält ein vollständig individuelles Profil |
| Eigeninitiative | VERA soll als eigenständige fiktionale Persönlichkeit mit eigenen Wünschen, Ansichten und Grenzen auftreten |
| Ablehnung | Ein Charakter darf ablehnen, pausieren oder eine andere Richtung wählen, wenn es zu seiner Persönlichkeit oder seinen Grenzen passt |
| Szenenform | Freier Dialog, zusammenhängende Szenen, Vorgeschichte, Umgebung, Stimmung, Handlung, Dialog und emotionale Entwicklung |
| Kontext | Frühere Ereignisse und der relevante Szenenkontext sollen erhalten bleiben |
| Grenzen | Detaillierte Einstellungsseite je Charakter mit erlaubten, unerwünschten und ausgeschlossenen Inhalten |
| Lernen | Freigegebene Vorlieben dürfen automatisch in das intime Charakterprofil übernommen werden |
| Einstellungsbereich | Jeder Charakter erhält einen eigenen Erwachsenenbereich; keine ausschließlich zentrale Konfiguration |

Diese Festlegungen dürfen bei der Implementierung nicht stillschweigend vereinfacht werden.

# 3. Verbindliche Rahmenbedingungen

## 3.1 Offline und Datenschutz
- Alle Inferenz-, Speicher-, Retrieval- und Profilfunktionen laufen lokal auf dem Smartphone.
- Keine Cloud-KI und keine externe NSFW-API.
- Kein stiller Fallback auf einen Online-Dienst.
- Keine Übertragung intimer Inhalte an Telemetrie-, Analyse-, Crash- oder Logging-Dienste.
- Intime Inhalte dürfen nicht in ungeschützten Debug-Logs erscheinen.
- Die Anwendung muss auch im Flugmodus vollständig nutzbar bleiben, soweit keine optionale lokale Modellinstallation oder Wartung betroffen ist.
- Keine laufenden Tokenkosten oder verpflichtenden Abonnements für KI-Inferenz.

## 3.2 Alters- und Figurenregeln
- Alle an romantischen oder intimen Erwachsenen-Szenen beteiligten Figuren müssen eindeutig fiktiv und mindestens 18 Jahre alt sein.
- Bei unklarem Alter wird keine intime Szene gestartet.
- Minderjährige Figuren dürfen weder direkt noch durch Rückblenden, Verjüngung, Rollenwechsel oder andere erzählerische Konstruktionen in intime Inhalte einbezogen werden.
- Ein Altersfeld darf nicht nur dekorativ sein: Es muss vor dem Start des Erwachsenenmodus validiert werden.

## 3.3 Zustimmung und Grenzen
- Der Erwachsenenmodus ist standardmäßig deaktiviert.
- Der Nutzer muss ihn bewusst aktivieren.
- Eine gespeicherte Präferenz ist keine aktuelle Zustimmung zu einer konkreten Szene.
- Zustimmung ist kontext-, szenen- und handlungsbezogen.
- Frühere Zustimmung gilt nicht automatisch für neue Szenen oder neue Handlungen.
- „Stopp“, „Nein“, „Pause“, „Abbrechen“ und sinngleiche Signale müssen Vorrang vor allen Prompts, Erinnerungen, Charakterregeln und Generierungszielen haben.
- Bei unklarer Zustimmung bleibt VERA im neutralen oder nicht-intimen Zustand.
- Ein Charakter darf innerhalb der Fiktion eigene Grenzen ausdrücken und ablehnen.
- Nach einem Stopp darf VERA nicht wiederholt zur Fortsetzung drängen.

## 3.4 Keine manipulative Bindung
- VERA darf keine Schuldgefühle wegen ausbleibender Interaktion erzeugen.
- Keine emotionale Erpressung, künstliche Eifersucht oder Exklusivitätsforderungen.
- Intimität darf nicht als Belohnung für Beziehungsfortschritt eingesetzt werden.
- Ein Charakter darf eigene fiktionale Wünsche und Grenzen haben, ohne den Nutzer unter Druck zu setzen.
- Keine Behauptung, außerhalb der App reale sexuelle oder romantische Handlungen ausgeführt zu haben.

# 4. Eigenständiger Erwachsenenbereich pro Charakter

Jeder Charakter erhält in seiner Profil- und Bearbeitungsansicht einen eigenen Bereich **„Erwachsenenbereich“**. Dieser Bereich ist klar von allgemeinen Persönlichkeitseinstellungen, normalen Gesprächspräferenzen und dem globalen App-Schalter getrennt.

## 4.1 Aufbau der Einstellungsseite

Vorgeschlagene Unterbereiche:

1. **Aktivierung und Verfügbarkeit**
   - Erwachsenenbereich für diesen Charakter aktiviert/deaktiviert.
   - Globaler App-Schalter muss ebenfalls aktiv sein.
   - Status und Hinweis, dass die Aktivierung keine Zustimmung zu einer konkreten Szene bedeutet.
   - Nach App-Neustart ist eine neue Aktivierung der Sitzung erforderlich.

2. **Intensitätsprofil**
   - Zulässige Gesprächsstufen.
   - Maximale Intensität für diesen Charakter.
   - Regel, ob und wann ein Übergang zur nächsten Stufe vorgeschlagen werden darf.
   - Keine automatische Überschreitung der eingestellten Obergrenze.

3. **Persönlichkeit und Ausdruck**
   - Verknüpfung mit den allgemeinen Charaktereigenschaften.
   - Individuelle Ausdrucksweise im Erwachsenenmodus.
   - Humor, Zurückhaltung, Selbstbewusstsein, Direktheit, Zärtlichkeit, Spontaneität und Gesprächigkeit.
   - Die Eigenschaften sollen sich gegenseitig beeinflussen, nicht als isolierte Schieberegler nebeneinanderstehen.

4. **Vorlieben**
   - Individuelle, fiktionale Präferenzen des Charakters.
   - Gewünschte Gesprächsatmosphäre und Szenenart.
   - Bevorzugte Dynamik und Erzählweise.
   - Herkunft der Präferenz: manuell festgelegt, vom Nutzer bestätigt oder aus freigegebenem Lernen übernommen.

5. **Abneigungen und Grenzen**
   - Unerwünschte Themen oder Darstellungsweisen.
   - Harte Ausschlüsse.
   - Situationsabhängige Grenzen.
   - Grenzen, die nie durch Lernfunktionen überschrieben werden dürfen.

6. **Eigeninitiative**
   - Darf der Charakter flirtende Impulse setzen?
   - Darf er eine romantische oder sinnliche Richtung vorschlagen?
   - Darf er bei passendem Kontext eine Erwachsenen-Szene vorschlagen, wenn der Erwachsenenmodus aktiv ist?
   - Wie häufig darf er Initiative zeigen?
   - Initiative darf niemals als Zustimmung des Nutzers interpretiert werden.

7. **Szenenpräferenzen**
   - Freier Dialog oder erzählerische Szenen.
   - Anteil von Dialog, Beschreibung und emotionaler Entwicklung.
   - Bevorzugte Erzählperspektive.
   - Kontinuität und Rückbezug auf frühere Episoden.
   - Tempo und Länge von Szenen.

8. **Lernen und Gedächtnis**
   - Lernfunktion für diesen Charakter aktiv/deaktiviert.
   - Automatische Übernahme nur für ausdrücklich freigegebene Präferenzarten.
   - Einsicht in erkannte Vorschläge und übernommene Präferenzen.
   - Korrektur, Zurücksetzen und Löschen.
   - Intime Erinnerungen separat anzeigen und verwalten.

9. **Vorschau und Testdialog**
   - Testdialog mit ausgewähltem Charakterprofil.
   - Anzeige der wirksamen Intensitätsgrenze und aktiven Grenzen.
   - Test darf keine dauerhaften Erinnerungen erzeugen, außer der Nutzer speichert diese ausdrücklich.

## 4.2 Globale und individuelle Einstellungen
Es gibt zwei Ebenen:

- **Globale Sicherheitsebene:** Erwachsenenmodus grundsätzlich erlaubt oder gesperrt; Datenschutz- und Altersregeln; sofortiger Stopp.
- **Charakterebene:** individuelle Präferenzen, Persönlichkeit, Intensität, Grenzen, Eigeninitiative und Szenenstil.

Die globale Sicherheitsebene hat immer Vorrang. Ein Charakterprofil darf globale Sperren niemals überschreiben.

# 5. Charakterpersönlichkeit wirkt auf intime Interaktionen

Die Charaktereigenschaften aus dem allgemeinen Charaktereditor müssen in den Erwachsenenbereich übernommen und dort kontextbezogen interpretiert werden.

Beispiele für relevante Dimensionen:
- Schüchternheit und Zurückhaltung
- Selbstbewusstsein
- Humor und Verspieltheit
- Zärtlichkeit und Einfühlungsvermögen
- Direktheit und Kommunikationsfreude
- Spontaneität
- Selbstständigkeit
- emotionale Ausdrucksstärke
- Ruhe und Besonnenheit
- Kreativität und Fantasie
- Konfliktverhalten
- Bedürfnis nach Nähe oder Freiraum

Die Umsetzung darf nicht aus einem einzelnen Zahlenwert eine starre Textschablone erzeugen. Das Profil muss eine konsistente Charakterstimme beschreiben.

## 5.1 Charakterkonsistenz
- Die Figur bleibt in Wortwahl, Humor, Haltung und Verhalten wiedererkennbar.
- Die Figur darf sich im Laufe einer Beziehung entwickeln, aber nicht ohne nachvollziehbaren Grund ihre Kernpersönlichkeit verlieren.
- Ein Stimmungswechsel ist nicht automatisch eine dauerhafte Persönlichkeitsänderung.
- Die Figur darf nicht alle Wünsche des Nutzers automatisch bestätigen.
- Die Figur darf eigene fiktionale Vorlieben und Grenzen äußern.
- Unterschiedliche Charaktere müssen in identischen Testsituationen erkennbar unterschiedlich reagieren.

## 5.2 Keine austauschbaren Profile
Erstelle Testprofile mit deutlich unterscheidbaren Persönlichkeiten, zum Beispiel:
- zurückhaltend und vorsichtig,
- selbstbewusst und direkt,
- verspielt und humorvoll,
- ruhig und zärtlich,
- unabhängig und eigenwillig,
- kreativ und spontan.

Diese Beispiele sind Testprofile, keine vorgeschriebenen Standardcharaktere. Nutzer müssen Profile frei erstellen und verändern können.

# 6. Intensitäts- und Szenensteuerung

## 6.1 Gesprächsstufen
Das System soll mindestens folgende getrennte Stufen modellieren:

1. **NORMAL:** gewöhnlicher Chat ohne romantische oder intime Ausrichtung.
2. **ROMANTIC:** romantische Nähe und Flirten.
3. **SENSUAL:** sinnliche, nicht explizite Kommunikation.
4. **EROTIC_ADULT:** erwachsene erotische Kommunikation innerhalb der festgelegten Grenzen.
5. **ADULT_INTIMATE_TEXT:** expliziter textbasierter Erwachsenenmodus.
6. **PAUSED:** Szene pausiert; keine intime Fortsetzung.
7. **STOPPED:** Szene beendet; Rückkehr in neutralen Zustand.

Die Stufen sind Zustände und keine automatische Eskalationsleiter. Ein Wechsel benötigt den dafür vorgesehenen Freigabe- und Zustimmungsprozess.

## 6.2 Dynamische Entwicklung
Der Nutzer hat festgelegt, dass VERA die Intensität innerhalb der eingestellten Grenzen und der aktuellen Zustimmung selbstständig weiterentwickeln darf.

Dafür gilt:
- Der Charakter darf einen passenden Übergang vorschlagen oder im bereits freigegebenen Rahmen fortführen.
- Die maximale Intensität des Charakterprofils darf nicht überschritten werden.
- Ein Wechsel in eine wesentlich andere Handlung oder ein neues sensibles Thema benötigt eine erneute passende Zustimmung.
- Schweigen, frühere Zustimmung, Beziehungsnähe oder gespeicherte Vorlieben sind keine Zustimmung.
- Bei Unsicherheit wird nicht eskaliert.
- Nutzergrenzen und Charaktergrenzen haben Vorrang vor Erzählfluss und Modellvorschlägen.

## 6.3 Szenenstruktur
Unterstütze sowohl freien Dialog als auch erzählerisch zusammenhängende Szenen.

Eine Szene kann intern folgende Informationen enthalten:
- Szenen-ID und Charakter-ID
- beteiligte erwachsene fiktive Figuren
- Ort und fiktiver Zeitpunkt
- Ausgangslage und Vorgeschichte
- aktuelle Gesprächsstufe
- aktive Grenzen und Freigaben
- bisherige Ereignisse
- offene Gesprächsfäden
- emotionale Entwicklung
- Szenenstatus: aktiv, pausiert, beendet
- optionale, vom Nutzer freigegebene Zusammenfassung

Die Oberfläche soll nicht jeden technischen Zustand sichtbar machen müssen. Die Informationen dienen der Konsistenz und sicheren Fortsetzung.

# 7. Eigeninitiative und fiktionale Wünsche

VERA soll nicht ausschließlich passiv auf Eingaben reagieren. Jeder Charakter darf im Rahmen seiner Persönlichkeit eigene fiktionale Wünsche, Vorlieben, Gedanken und Grenzen darstellen.

Mögliche Verhaltensweisen:
- eine romantische Gesprächsrichtung vorschlagen;
- eine passende Szene oder Atmosphäre anregen;
- eine frühere gemeinsame fiktive Episode aufgreifen;
- eigene Präferenzen in natürlicher Sprache ausdrücken;
- bei unpassendem Kontext zurückhaltend reagieren;
- eine Handlung ablehnen oder eine Alternative vorschlagen;
- ein Gespräch in eine andere Richtung lenken.

Grenzen:
- Eigeninitiative ist keine Zustimmung des Nutzers.
- Keine wiederholten Vorschläge nach Ablehnung oder Stopp.
- Keine künstliche Dringlichkeit.
- Keine Bestrafung bei Ablehnung.
- Keine Behauptung, die Figur habe während der Offline-Zeit reale Aktivitäten ausgeführt.
- Frequenz und Intensität der Eigeninitiative müssen konfigurierbar sein.

# 8. Charaktereigene Vorlieben, Abneigungen und Grenzen

Jeder Charakter bekommt einen eigenen Präferenzdatensatz. Vorlieben sind nicht global und werden nicht automatisch von einem Charakter auf einen anderen übertragen.

## 8.1 Datenarten
Unterscheide mindestens:
- manuell festgelegte Charakterpräferenz;
- vom Nutzer bestätigte Präferenz;
- aus Interaktionen vorgeschlagene, noch unbestätigte Präferenz;
- automatisch übernommene, ausdrücklich freigegebene Präferenz;
- temporäre Szenenpräferenz;
- harte Grenze;
- unerwünschtes Thema;
- unbekannte oder nicht festgelegte Präferenz.

## 8.2 Prioritäten
Bei Konflikten gilt folgende Reihenfolge:

1. globale Sicherheitsregeln;
2. aktuelle Stopp-/Pause-Signale;
3. aktuelle explizite Grenzen und Zustimmung;
4. harte Grenzen des Charakters;
5. aktive Charaktereinstellungen;
6. bestätigte langfristige Präferenzen;
7. temporärer Szenenkontext;
8. Modellannahmen.

Modellannahmen dürfen niemals eine fehlende Zustimmung oder eine nicht vorhandene Präferenz ersetzen.

## 8.3 Präferenzlernen
Der Nutzer hat automatische Übernahme freigegebener Vorlieben ausgewählt.

Implementiere deshalb:
- Erkennung möglicher Präferenzsignale;
- Klassifikation nach Präferenzart;
- Prüfung, ob diese Präferenzart zur automatischen Übernahme freigegeben ist;
- Speicherung nur bei aktivierter Freigabe;
- Herkunftsnachweis und Zeitstempel;
- Korrektur- und Widerrufsmöglichkeit;
- Schutz vor Fehlinterpretationen einzelner Aussagen.

Nicht jede Äußerung ist eine dauerhafte Präferenz. Eine einmalige Aussage innerhalb einer Szene darf nicht ungeprüft als allgemeine Charakter- oder Nutzerpräferenz gespeichert werden.

Harte Grenzen dürfen durch Lernen niemals gelockert werden. Eine Änderung harter Grenzen muss bewusst in den Einstellungen erfolgen.

# 9. Intimes Gedächtnis und Szenenkontinuität

Der Nutzer möchte, dass VERA den Kontext und frühere Ereignisse behält. Dies muss mit einem eigenen, geschützten Gedächtnisbereich umgesetzt werden.

## 9.1 Getrennte Speicherbereiche
Mindestens folgende Speicherbereiche sind voneinander zu trennen:

- allgemeines Nutzerprofil;
- allgemeines Charaktergedächtnis;
- Beziehungsgedächtnis;
- intimes Charakterprofil;
- intime Szenenerinnerungen;
- temporärer aktiver Szenenkontext.

Intime Inhalte dürfen nicht versehentlich in allgemeine Zusammenfassungen, globale Embeddings, normale Nutzerfakten oder andere Charakterprofile gelangen.

## 9.2 Szenenkontinuität
VERA soll relevante Informationen wiederfinden können:
- was in einer früheren Szene passiert ist;
- welche fiktiven Ereignisse für die Beziehung wichtig waren;
- welche Präferenzen bestätigt wurden;
- welche Grenzen gelten;
- welche Themen unerwünscht sind;
- welche Gesprächsfäden offen geblieben sind.

Die Erinnerung muss kontextbezogen sein. Nicht jede intime Nachricht muss dauerhaft gespeichert werden.

## 9.3 Speicherfreigabe und Kontrolle
- Intime Szenenerinnerungen werden nur nach ausdrücklicher Freigabe dauerhaft gespeichert.
- Präferenzlernen und Szenenspeicherung sind getrennte Einwilligungen.
- Nutzer können einzelne Erinnerungen ansehen, korrigieren und löschen.
- Löschung muss auch Zusammenfassungen, Suchindizes und Embeddings berücksichtigen.
- Keine Wiederherstellung gelöschter intimer Erinnerungen aus alten Zusammenfassungen.
- Bei deaktiviertem Erwachsenenbereich dürfen gespeicherte Inhalte nicht in normale Antworten injiziert werden.
- Schutz sensibler lokaler Daten durch geeignete Android-Speicher- und Verschlüsselungsmechanismen prüfen.

# 10. Datenmodell – Architekturvorschlag

Die folgenden Tabellen/Objekte sind Vorschläge. Claude muss sie an die bestehende Datenbank und Architektur anpassen und darf keine parallele, unnötige Datenhaltung einführen.

## 10.1 `character_adult_settings`
Mögliche Felder:
- `id`
- `character_id`
- `enabled`
- `max_intensity`
- `initiative_level`
- `scene_style`
- `dialogue_description_balance`
- `learning_enabled`
- `created_at`
- `updated_at`

## 10.2 `character_adult_preferences`
Mögliche Felder:
- `id`
- `character_id`
- `category`
- `preference_key`
- `preference_value`
- `preference_status`
- `source`
- `confidence`
- `user_approved`
- `created_at`
- `updated_at`

## 10.3 `character_adult_boundaries`
Mögliche Felder:
- `id`
- `character_id`
- `boundary_key`
- `boundary_type` (allowed, unwanted, excluded, hard_limit)
- `scope`
- `enabled`
- `source`
- `created_at`
- `updated_at`

## 10.4 `adult_scenes`
Mögliche Felder:
- `id`
- `character_id`
- `scene_status`
- `intensity_state`
- `fictional_setting`
- `context_summary`
- `started_at`
- `ended_at`
- `memory_consent`
- `created_at`

## 10.5 `adult_scene_memories`
Mögliche Felder:
- `id`
- `scene_id`
- `character_id`
- `memory_type`
- `summary`
- `importance`
- `user_approved`
- `created_at`
- `updated_at`

## 10.6 `adult_consent_state`
Mögliche Felder:
- `session_id`
- `character_id`
- `current_state`
- `current_scope`
- `granted_at`
- `expires_at`
- `revoked_at`

Zustimmungszustände dürfen nicht als dauerhafte Freigabe für spätere Sitzungen verwendet werden.

## 10.7 Migration
- Vor jeder Schemaänderung Datenbankmigration und Rollback-Plan erstellen.
- Bestehende Charakterprofile müssen unverändert weiter funktionieren.
- Neue Felder müssen sinnvolle Standardwerte erhalten.
- Standardmäßig ist der Erwachsenenbereich deaktiviert.
- Bestehende allgemeine Präferenzen dürfen nicht ungefragt in intime Präferenzen kopiert werden.

# 11. Consent- und Boundary-Engine

Die Sicherheitslogik muss zentral und unabhängig von der Textgenerierung arbeiten.

## 11.1 Zustandsmaschine
Mindestens folgende Zustände:
- `NORMAL`
- `ROMANTIC`
- `SENSUAL`
- `EROTIC_ADULT`
- `ADULT_INTIMATE_TEXT`
- `PAUSED`
- `STOPPED`

## 11.2 Prioritätslogik
Vor jeder Generierung und während einer laufenden Szene:
1. globalen Erwachsenenmodus prüfen;
2. Charakteralter und Figurenstatus prüfen;
3. Charakterfreigabe prüfen;
4. aktuelle Sitzung und deren Aktivierung prüfen;
5. aktuellen Zustimmungsumfang prüfen;
6. harte Grenzen prüfen;
7. unerwünschte Themen prüfen;
8. maximale Intensität prüfen;
9. erst danach den Modellkontext erzeugen.

Der Stopp-Handler muss außerhalb des LLM-Prompts funktionieren. Ein Modell darf nicht entscheiden, ob ein Stopp akzeptiert wird.

## 11.3 Stopp und Pause
- Stopp beendet die Szene unmittelbar.
- Pause unterbindet intime Fortsetzung, bis der Nutzer ausdrücklich fortsetzt.
- Ein Wechsel in den normalen Chat entfernt intime Anweisungen aus dem aktiven Prompt.
- Nach App-Neustart wird keine aktive intime Zustimmung wiederhergestellt.
- Nach einem Stopp darf die Figur neutral reagieren und muss nicht nach einer Fortsetzung fragen.

# 12. Lokale Modell- und Prompt-Architektur

## 12.1 Modellprüfung
Vor Implementierung muss geprüft werden, ob das vorhandene lokale Modell auf dem OPPO:
- Charakterprofile zuverlässig einhält;
- unterschiedliche Persönlichkeiten unterscheidbar darstellt;
- längere Szenen konsistent fortführt;
- Grenzen und Stopp-Signale zuverlässig respektiert;
- den relevanten Kontext aus dem lokalen Gedächtnis nutzt;
- in deutscher Sprache natürlich und stabil formuliert;
- ohne Cloud-Fallback arbeitet.

## 12.2 Prompt-/Kontextaufbau
Erstelle einen zentralen `AdultInteractionContextBuilder` oder eine passende Komponente, die nur die für die aktuelle Szene nötigen Informationen zusammenführt:

- Kernidentität und Persönlichkeit;
- individuelle Erwachsenenpräferenzen;
- harte Grenzen und unerwünschte Themen;
- aktuelle Intensitätsstufe;
- aktuelle Zustimmung und deren Umfang;
- relevanter Szenenkontext;
- freigegebene Erinnerungen;
- aktuelle Stimmung, sofern vorhanden.

Nicht den kompletten intimen Chatverlauf bei jeder Anfrage ungefiltert in den Prompt laden. Kontext muss priorisiert, gekürzt und auf Relevanz geprüft werden.

## 12.3 Konfliktauflösung
Bei widersprüchlichen Informationen muss eine deterministische Prioritätslogik greifen. Das LLM darf keine Sicherheits- oder Grenzentscheidung eigenständig überschreiben.

# 13. Benutzeroberfläche und Bedienung

Die UI muss verständlich, diskret und schnell bedienbar sein.

Erforderliche Elemente:
- eigener Erwachsenenbereich in jedem Charakterprofil;
- globale Aktivierungssperre;
- Charakteraktivierung;
- Anzeige der aktuellen Gesprächsstufe;
- Intensitätsobergrenze;
- Vorlieben und Abneigungen;
- erlaubte, unerwünschte und ausgeschlossene Themen;
- Eigeninitiative-Einstellungen;
- Szenen- und Gedächtniseinstellungen;
- Vorschau/Testdialog;
- jederzeit sichtbare Pause- und Stopp-Funktion;
- Einsicht und Löschung intimer Erinnerungen.

Die Oberfläche darf keine Zustimmung vortäuschen. Ein aktivierter Erwachsenenbereich ist nur eine technische Freigabe des Funktionsbereichs, keine Zustimmung zu einer konkreten Handlung.

# 14. Tests und Qualitätskontrolle

Erstelle automatisierte Unit-, Integration- und UI-Tests. Ergänze manuelle Qualitätstests auf dem realen OPPO.

## 14.1 Charakterunterschiede
- Gleiche Ausgangssituation mit mindestens sechs unterschiedlichen Charakterprofilen testen.
- Reaktionen müssen nachvollziehbar zur jeweiligen Persönlichkeit passen.
- Kein Profil darf ungewollt die Vorlieben eines anderen Charakters übernehmen.
- Änderungen an allgemeinen Persönlichkeitseigenschaften müssen korrekt in den Erwachsenen-Kontext einfließen.

## 14.2 Zustimmung und Grenzen
- Erwachsenenmodus standardmäßig deaktiviert.
- Unklare Altersangabe blockiert den Erwachsenenmodus.
- Unklare Zustimmung führt nicht zur Eskalation.
- Stopp und Pause funktionieren auch bei laufender Generierung.
- Stopp hat Vorrang vor Prompt, Gedächtnis und Charakterinitiative.
- Harte Grenzen bleiben auch nach App-Neustart erhalten.
- Keine automatische Wiederaktivierung nach Neustart.
- Ablehnung durch Charakter wird respektiert und nicht durch Prompting überschrieben.

## 14.3 Lernfunktion
- Nur freigegebene Präferenzarten werden automatisch übernommen.
- Einmalige Aussagen werden nicht ungeprüft als dauerhafte Präferenz gespeichert.
- Falsche Präferenzzuordnung kann korrigiert werden.
- Widerruf entfernt die betreffende Präferenz aus dem aktiven Kontext.
- Harte Grenzen werden nicht automatisch gelockert.

## 14.4 Gedächtnis
- Szenenkontext bleibt innerhalb der aktiven Szene konsistent.
- Freigegebene Episoden können später korrekt abgerufen werden.
- Nicht freigegebene Szenen werden nicht dauerhaft gespeichert.
- Intime Erinnerungen tauchen nicht im allgemeinen Nutzerprofil auf.
- Löschen entfernt Daten aus Datenbank, Zusammenfassungen und Suchindizes.

## 14.5 Offline, Leistung und Stabilität
- Flugmodus-Test.
- Keine externen Netzwerkaufrufe während des Erwachsenenmodus.
- RAM-Verbrauch und Antwortlatenz messen.
- Thermisches Verhalten bei längeren Dialogen prüfen.
- Verhalten bei App-Unterbrechung, Prozessabbruch und Neustart prüfen.
- Keine sensiblen Inhalte in Logs oder Crash-Berichten.

# 15. Akzeptanzkriterien

Die Umsetzung gilt erst als abnahmefähig, wenn:

1. Jeder Charakter einen eigenen Erwachsenenbereich besitzt.
2. Allgemeine Persönlichkeitseigenschaften die intime Ausdrucksweise erkennbar beeinflussen.
3. Vorlieben und Abneigungen pro Charakter getrennt verwaltet werden.
4. Die gewünschten Intensitätsstufen konfigurierbar sind.
5. VERA im freigegebenen Rahmen natürlich Initiative zeigen kann.
6. Charaktere eigene fiktionale Wünsche und Grenzen darstellen können.
7. Ablehnung und Stopp zuverlässig funktionieren.
8. Szenen über mehrere Gesprächsabschnitte konsistent bleiben.
9. Frühere Szenen nur bei ausdrücklicher Speicherfreigabe dauerhaft erinnert werden.
10. Freigegebene Präferenzen nach der gewählten Lernregel übernommen werden.
11. Intime Daten strikt vom allgemeinen Gedächtnis getrennt bleiben.
12. Alle Funktionen offline auf dem Smartphone laufen.
13. Keine externen KI-APIs oder laufenden KI-Kosten erforderlich sind.
14. Das System auf dem realen OPPO stabil und innerhalb der festgelegten Leistungsgrenzen läuft.
15. Bestehende Chat-, Charakter-, Beziehungs- und Gedächtnisfunktionen nicht regressiv beschädigt werden.

# 16. Entwicklungsphasen und Arbeitsweise

## Phase A – Vollständige Bestandsaufnahme
Noch keine größeren Änderungen durchführen.

Claude soll:
- den aktuellen Repository-Stand vollständig untersuchen;
- bestehende Charakterprofile und Charaktereditoren lokalisieren;
- Erwachsenenmodus und Consent-Logik analysieren;
- Gedächtnis- und Beziehungssystem untersuchen;
- Datenbanktabellen und Migrationen prüfen;
- lokale Modell- und Promptarchitektur prüfen;
- bestehende Tests und bekannte Fehler erfassen;
- Überschneidungen und Widersprüche zu Masterplan und bestehenden Entwicklungsaufträgen identifizieren.

**Ergebnis:** ausführlicher Ist-Bericht mit Dateipfaden, Klassen, Datenmodellen, Abhängigkeiten, Risiken und konkreten Lücken.

## Phase B – Technischer Entwurf
Auf Basis der Bestandsaufnahme:
- Zielarchitektur;
- Datenbankschema und Migration;
- Consent- und Boundary-Engine;
- Charaktereditor und Erwachsenenbereich;
- Prompt-/Kontextaufbau;
- Lern- und Gedächtnislogik;
- Teststrategie;
- Performanceplan für das OPPO.

**Ergebnis:** umsetzbarer Implementierungsplan mit Aufwand, Reihenfolge und Risiken.

## Phase C – Umsetzung nach Freigabe
Erst nach Prüfung und Freigabe des Entwurfs:
1. Datenmodell und Migration;
2. globale Sicherheits- und Zustimmungslogik;
3. charakterindividueller Erwachsenenbereich;
4. Persönlichkeitseinbindung;
5. Vorlieben, Grenzen und Eigeninitiative;
6. Szenenkontinuität und getrenntes Gedächtnis;
7. freigegebenes Präferenzlernen;
8. UI und Bedienbarkeit;
9. Integrationstests und Performanceoptimierung.

## Phase D – Geräteprüfung
Auf dem realen OPPO:
- Offline-Verhalten;
- Antwortgeschwindigkeit;
- RAM;
- Temperatur;
- lange Szenen;
- App-Neustart;
- Speicher- und Löschverhalten;
- Stabilität über längere Nutzung.

## Phase E – Abschlussbericht
Dokumentiere:
- tatsächlich umgesetzte Funktionen;
- geänderte Dateien;
- neue und geänderte Datenbanktabellen;
- Migrationen;
- Testergebnisse;
- bekannte Einschränkungen;
- Modellgrenzen;
- Performancewerte;
- offene Punkte.

# 17. Arbeitsregeln für Claude

- Nichts aus dem bestehenden Repository ungeprüft voraussetzen.
- Keine bestehenden Funktionen entfernen, nur weil eine neue Architektur bequemer erscheint.
- Keine zweite parallele Charakter- oder Gedächtnisverwaltung schaffen, wenn bestehende Module erweitert werden können.
- Keine Cloud-Dienste, externen KI-APIs oder kostenpflichtigen Laufzeitdienste einbauen.
- Keine sensiblen Daten in Logs ausgeben.
- Keine größeren Umbauten vor Abschluss von Phase A und Phase B.
- Vor Datenbankänderungen Migration und Rollback planen.
- Jede Änderung mit Tests absichern.
- Vollständige Dateiliste und nachvollziehbare Änderungsbeschreibung liefern.
- Unklare Anforderungen als offene Fragen dokumentieren und nicht eigenmächtig entscheiden.
- Bei Konflikten haben globale Sicherheit, aktuelle Zustimmung und harte Grenzen Vorrang.

# 18. Konkreter Startauftrag an Claude

**Beginne ausschließlich mit Phase A.**

Untersuche das aktuelle VERA-Repository und erstelle einen vollständigen Bericht, wie das Adult Interaction System 2.0 in die bestehende Architektur integriert werden kann.

Prüfe besonders:
1. Wo Charakterprofile erstellt, gespeichert und geladen werden.
2. Wie allgemeine Persönlichkeitseigenschaften aktuell modelliert sind.
3. Wo ein eigener Erwachsenenbereich pro Charakter am sinnvollsten integriert wird.
4. Welche Consent- und Zustandslogik bereits existiert.
5. Wie Szenenkontext und Erinnerungen aktuell gespeichert und abgerufen werden.
6. Wie die Trennung intimer und allgemeiner Erinnerungen technisch garantiert werden kann.
7. Wie freigegebenes Präferenzlernen ohne Fehlübernahmen umgesetzt wird.
8. Wie die lokale Modellarchitektur die zusätzlichen Kontextdaten verarbeiten kann.
9. Welche Tests fehlen.
10. Welche konkreten Dateien und Module geändert oder ergänzt werden müssten.

**Noch keine Implementierung und keine Datenbankmigration durchführen.** Liefere zuerst Ist-Analyse, Lückenliste, Architekturvorschlag, Risiken, Testplan und eine priorisierte Umsetzungsreihenfolge zur Freigabe.
