# VERA – Entwicklungsauftrag für Claude
# Character Opening Message System 1.0
## Individuelle Startnachricht und Gesprächseinstieg für jeden Charakter

**Ergänzt zu:** VERA Charakter-Zentrale 3.0, App-Navigation 3.0, Relationship & Role System 3.1, Gedächtnis- und Beziehungskontinuität  
**Plattform:** Android / OPPO Find X9 Ultra  
**Betrieb:** vollständig lokal und offline  
**Arbeitsweise:** Zuerst Repository-Audit und Konzept. Keine größeren Änderungen ohne Freigabe.

---

# 1. Ziel

Für jeden Charakter soll eine eigene, individuell gestaltete Startnachricht eingerichtet werden können. Sobald der Nutzer bei einem Charakter erstmals einen Chat beginnt, soll nicht einfach ein leerer Chat erscheinen. Stattdessen startet die Unterhaltung mit einer passenden Einstiegsszene und einer ersten Nachricht des Charakters.

Die beigefügten Screenshots dienen als UX- und Funktionsreferenz. Sie zeigen drei wichtige Bestandteile:

1. **Charakterprofil / Intro:** Name, Bild, Eigenschaften/Tags und eine kurze Beschreibung der Ausgangssituation.
2. **Szenischer Einstieg:** Eine kurze Erzählung beschreibt, wo sich die Figuren befinden und wie die Situation beginnt.
3. **Erste Charakter-Nachricht:** Der Charakter spricht den Nutzer direkt an und eröffnet damit das Gespräch.

Diese drei Inhalte sollen in VERA sauber voneinander getrennt, aber miteinander verknüpft sein.

# 2. Gewünschtes Nutzererlebnis

Beispielhafter Ablauf:

1. Nutzer öffnet die Charakterübersicht.
2. Nutzer wählt einen Charakter aus.
3. Auf der Charakterdetailseite sieht er Bild, Name, Persönlichkeitstags und das Intro.
4. Nutzer tippt auf **„Lass uns reden“** bzw. **„Chat starten“**.
5. VERA öffnet den Chat.
6. Im Chat erscheint automatisch die konfigurierte Startszene und/oder die erste Nachricht des Charakters.
7. Der Nutzer kann unmittelbar antworten.

Der Einstieg soll sich wie der Beginn einer individuellen Geschichte anfühlen – nicht wie eine technische Begrüßung oder ein generischer Standardtext.

# 3. Drei getrennte Inhalte je Charakter

In der Charakter-Zentrale ist ein neuer Bereich **„Chat-Einstieg“** anzulegen.

## 3.1 Charakter-Intro

Kurze Beschreibung auf der Charakterdetailseite. Sie erklärt, wer der Charakter ist und in welcher Ausgangssituation sich Nutzer und Charakter befinden.

Felder:
- `intro_title` (optional)
- `intro_text`
- `intro_tags` (Verknüpfung zu bestehenden Charaktertags)
- optionale Kurzbeschreibung für die Charakterübersicht

Das Intro wird auf der Detailseite angezeigt. Es darf nicht automatisch bei jedem Chat-Neustart erneut als Chatnachricht eingefügt werden.

## 3.2 Startszene / Szenario

Eine optionale erzählerische Einleitung, die den Beginn der Handlung festlegt.

Felder:
- `opening_scene_enabled`
- `opening_scene_text`
- `opening_scene_position` (vor oder nach der ersten Dialogzeile)
- `opening_scene_once_per_conversation`
- `opening_scene_repeat_policy`

Die Szene kann beispielsweise Ort, Tageszeit, Situation, vorherige Ereignisse und die Anwesenheit anderer Figuren beschreiben.

Formatierung:
- Erzähltext klar von direkter Rede unterscheiden.
- Unterstütze Absätze.
- Unterstütze die vorhandene VERA-Schreibweise für Aktionen/Erzählung, sofern es dafür bereits ein Format gibt.
- Keine HTML-Ausführung oder ungeprüfte Markup-Auswertung aus importierten Texten.

## 3.3 Erste Nachricht / Begrüßung

Die eigentliche erste Chatnachricht des Charakters.

Felder:
- `opening_message_enabled`
- `opening_message_text`
- `opening_message_style`
- `opening_message_once_per_conversation`
- `opening_message_repeat_policy`

Die erste Nachricht soll in der Stimme und Persönlichkeit des Charakters geschrieben sein. Sie kann eine Frage, einen Gesprächsanlass oder eine konkrete Handlung enthalten, auf die der Nutzer reagieren kann.

Beispiele für unterschiedliche Stile:
- herzlich und freundlich;
- schüchtern und vorsichtig;
- humorvoll und frech;
- geheimnisvoll;
- sachlich und professionell;
- selbstbewusst und direkt;
- erzählerisch mit Dialog und Handlung.

Die Beispiele sind Stilrichtungen, keine festen Textvorlagen.

# 4. Editor in der Charakter-Zentrale

Neuer Einstellungsbereich: **Chat-Einstieg**

Empfohlene Oberfläche:

### A. Intro
- mehrzeiliges Textfeld;
- Zeichenanzahl;
- Vorschau auf der Charakterdetailseite.

### B. Startszene
- Ein/Aus-Schalter;
- mehrzeiliges Textfeld;
- Option „Vor der ersten Nachricht anzeigen“;
- Option „Nur beim ersten Start dieser Unterhaltung“.

### C. Erste Nachricht
- Ein/Aus-Schalter;
- mehrzeiliges Textfeld;
- Stil-Auswahl oder freie Formulierung;
- Vorschau als echte Chatblase.

### D. Testen
- Schaltfläche **„Einstieg testen“**;
- öffnet eine temporäre Vorschau-Unterhaltung;
- Test darf keine echte Chat-Historie, Memory-Einträge oder Beziehungsereignisse verändern;
- Testdaten nach Verlassen verwerfen.

### E. Aktionen
- Speichern;
- Änderungen verwerfen;
- auf Standard zurücksetzen;
- Einstieg duplizieren (optional, für Varianten).

Die Oberfläche muss auf dem Smartphone gut bedienbar sein. Lange Texte dürfen nicht zu horizontalem Scrollen führen.

# 5. Platzhalter und Personalisierung

Prüfe, ob VERA bereits ein Template-/Variablensystem besitzt. Vorhandene Mechanismen wiederverwenden, nicht parallel ein zweites System bauen.

Mögliche Platzhalter:
- `{{user}}` – Anzeigename des Nutzers;
- `{{character}}` – Charaktername;
- weitere Variablen nur, wenn sie im bestehenden System zuverlässig vorhanden sind.

Regeln:
- Unbekannte Variablen dürfen nicht sichtbar als kaputter Platzhalter stehen bleiben.
- Fehlende Nutzernamen durch eine neutrale Anrede ersetzen.
- Platzhalter dürfen keine ausführbaren Inhalte darstellen.
- Vor der Anzeige kontrolliert auflösen und bei Bedarf Vorschaufehler melden.
- Keine Namen oder Fakten aus dem Gedächtnis erfinden.

# 6. Startlogik und Wiederholungsverhalten

Die Startnachricht darf nicht bei jedem Öffnen eines bestehenden Chats erneut gesendet werden.

Unterscheide mindestens:

1. **Erster Chat mit diesem Charakter:** Startszene und erste Nachricht werden entsprechend der Konfiguration eingefügt.
2. **Bestehenden Chat wieder öffnen:** Keine erneute Startnachricht.
3. **Neuen Chat mit demselben Charakter erstellen:** Startnachricht wird für diese neue Unterhaltung erneut verwendet.
4. **Chat zurücksetzen:** Vorhandene VERA-Regeln für Zurücksetzen prüfen. Nur wenn ausdrücklich ein neuer Gesprächsverlauf angelegt wird, darf der Einstieg erneut ausgelöst werden.
5. **App-Neustart während des Einstiegs:** Keine doppelten Nachrichten.
6. **Generierungsfehler oder Abbruch:** Status zuverlässig speichern und Wiederholung ohne Duplikat ermöglichen.

Die Logik muss pro Unterhaltung funktionieren, nicht nur anhand der Charakter-ID.

Vorgeschlagene Zustände:
- `NOT_STARTED`
- `OPENING_PENDING`
- `OPENING_INSERTED`
- `OPENING_COMPLETED`
- `OPENING_FAILED`

Die tatsächliche Implementierung soll sich an der vorhandenen Chat-/Message-Architektur orientieren.

# 7. Zusammenspiel mit lokalem LLM

Es gibt zwei mögliche Betriebsarten. Claude soll prüfen, welche Architektur besser zum aktuellen Projekt passt.

## Modus A – feste Startnachricht
Der vom Nutzer konfigurierte Text wird unverändert als erste Charakter-Nachricht eingefügt.

Vorteile:
- exakt reproduzierbar;
- kein zusätzlicher Modellaufruf;
- zuverlässig offline;
- keine Wartezeit für die erste Nachricht.

## Modus B – KI-generierter Einstieg auf Basis einer Vorlage
Die gespeicherte Startszene und Einstiegsvorgaben werden dem lokalen Modell als Kontext übergeben. Das Modell formuliert daraus eine individuelle erste Nachricht.

Vorteile:
- variantenreicher;
- kann aktuelle, erlaubte Charakterdaten berücksichtigen.

Anforderungen:
- ausschließlich lokales Modell;
- keine Cloud- oder API-Ausweichlösung;
- keine erfundenen Erinnerungen;
- Charakterpersönlichkeit und Rollenprofil berücksichtigen;
- Startszene nicht eigenmächtig in eine andere Handlung umdeuten;
- bei Modellfehler auf eine konfigurierte feste Nachricht zurückfallen, sofern vorhanden.

**Empfehlung zur Prüfung:** Beide Modi unterstützen. Pro Charakter soll auswählbar sein, ob die erste Nachricht fest oder lokal KI-generiert ist. Standardmäßig feste Nachricht, damit der Einstieg zuverlässig und ohne zusätzliche Modelllatenz funktioniert.

# 8. Mehrere Einstiegsversionen

Optional soll ein Charakter mehrere Einstiegsszenarien besitzen können.

Beispiel:
- Einstieg A: erstes Kennenlernen;
- Einstieg B: bereits bekannte Figuren treffen sich wieder;
- Einstieg C: gemeinsamer Alltag;
- Einstieg D: Konflikt oder unerwartetes Ereignis.

Pro Variante:
- Titel;
- Intro-/Szenariotext;
- erste Nachricht;
- aktiv/inaktiv;
- Auswahlmodus: fest, manuell auswählbar oder zufällig.

Bei zufälliger Auswahl:
- keine Variante direkt doppelt hintereinander, wenn mehrere aktive Varianten vorhanden sind;
- Auswahl lokal speichern;
- keine Änderung an der Kontinuität eines bereits bestehenden Chats.

Diese Funktion ist optional und nach dem Basissystem zu priorisieren.

# 9. Integration mit Rollen, Beziehungen und Story-Kontext

Der Einstieg muss die konfigurierte Rolle und die Beziehung berücksichtigen.

Beispiele:
- Nachbarin: Einstieg kann im Hausflur oder bei einer zufälligen Begegnung beginnen.
- Kollegin: Einstieg kann im Arbeitskontext beginnen.
- langjährige Freundin: Einstieg kann auf gemeinsamer Vorgeschichte aufbauen.
- neue Bekanntschaft: Einstieg darf keine lange gemeinsame Vergangenheit behaupten.
- Familienrolle: Einstieg bleibt im passenden familiären, nicht-sexuellen Kontext.

Die Startnachricht darf keine Widersprüche erzeugen zu:
- Alter und Identität des Charakters;
- Beziehung zur Nutzerfigur;
- Familien- und Verwandtschaftszuordnung;
- aktuellem Story-Kontext;
- gespeicherten Fakten;
- Grenzen und Sicherheitsregeln.

Bei Konflikten haben bestätigte Charakter- und Beziehungsdaten Vorrang vor frei formuliertem Einstiegstext. Der Editor soll den Nutzer auf erkennbare Widersprüche hinweisen, sofern dies technisch zuverlässig möglich ist.

# 10. Zusammenspiel mit Gedächtnis

- Die Startnachricht selbst ist Teil des Chatverlaufs.
- Der Text darf nicht automatisch als dauerhaftes persönliches Faktum gespeichert werden.
- Ereignisse aus der Startszene dürfen nicht als tatsächlich erlebte Vorgeschichte gespeichert werden, wenn sie nur eine neue fiktive Ausgangssituation darstellen.
- Nach dem Start darf die Memory Engine relevante Ereignisse aus dem tatsächlichen Gespräch wie gewohnt verarbeiten.
- Bei neuem Chat muss klar sein, ob eine neue Storyline beginnt oder eine bestehende fortgesetzt wird.

# 11. Datenmodell – Vorschlag

Zuerst vorhandene Tabellen und Modelle prüfen. Bestehende Strukturen bevorzugt erweitern.

Mögliche Tabellen/Modelle:

`character_opening_profiles`
- `id`
- `character_id`
- `intro_title`
- `intro_text`
- `opening_scene_enabled`
- `opening_scene_text`
- `opening_message_enabled`
- `opening_message_text`
- `opening_generation_mode`
- `repeat_policy`
- `created_at`
- `updated_at`

`character_opening_variants` (optional)
- `id`
- `opening_profile_id`
- `variant_title`
- `scene_text`
- `message_text`
- `is_active`
- `selection_mode`
- `sort_order`

Pro Unterhaltung muss der Einfügestatus gespeichert werden, entweder in der bestehenden Conversation-Tabelle oder in einer passenden Statusstruktur:
- `conversation_id`
- `opening_status`
- `opening_variant_id`
- `opening_inserted_at`
- `opening_message_id`

Keine doppelte Speicherung derselben Nachricht in mehreren Tabellen.

# 12. UI im Chat

- Startszene und erste Nachricht erscheinen in der normalen Chatansicht.
- Startszene soll optisch als Erzähltext erkennbar sein.
- Direkte Rede erscheint als normale Charakter-Chatnachricht.
- Keine separate technische Systemnachricht für den Nutzer sichtbar machen.
- Chat-Eingabe bleibt direkt nutzbar.
- Nach Einfügen automatisch zum Ende scrollen.
- Beim Öffnen eines bestehenden Chats keine Startnachricht wiederholen.
- Bestehendes Chatdesign und kompakte Kopfzeile bleiben erhalten.

# 13. Offlinebetrieb, Performance und Zuverlässigkeit

- Alle Einstiegstexte und Varianten lokal speichern.
- Keine Netzwerkverbindung erforderlich.
- Feste Startnachricht ohne Modellaufruf einfügen.
- KI-generierter Einstieg ausschließlich über lokale Inferenz.
- Keine zusätzlichen kostenpflichtigen Dienste.
- Keine unnötigen Modellaufrufe beim Öffnen der Charakterdetailseite.
- Doppelte Einfügung durch Transaktion bzw. idempotente Startlogik verhindern.
- Bei App-Absturz den Zustand zuverlässig wiederherstellen.

# 14. Tests

## Funktion
- neuer Charakterchat zeigt Einstieg;
- bestehender Chat zeigt keinen zweiten Einstieg;
- neuer separater Chat zeigt Einstieg erneut;
- deaktivierte Startnachricht wird nicht eingefügt;
- Startszene kann ohne Dialognachricht verwendet werden;
- Dialognachricht kann ohne Startszene verwendet werden;
- Platzhalter werden korrekt ersetzt;
- Vorschau verändert keine echten Daten.

## Fehlerfälle
- App wird während des Einfügens beendet;
- lokales Modell ist nicht verfügbar;
- Modellgenerierung läuft in ein Timeout;
- Nutzer tippt während der Startgenerierung;
- Nachricht wird abgebrochen;
- Datenbankoperation schlägt fehl;
- mehrfaches schnelles Antippen von „Chat starten“.

## Konsistenz
- Rolle passt zur Startszene;
- keine falsche gemeinsame Vergangenheit;
- keine widersprüchlichen Charakterdaten;
- keine ungewollte Änderung der Memory Engine;
- keine doppelten Nachrichten.

## Geräteprüfung
- OPPO-Zielgerät;
- Hoch- und Querformat, soweit unterstützt;
- lange Texte;
- große Schrift;
- Dark Mode;
- flüssiges Öffnen und Scrollen.

# 15. Umsetzung in Phasen

## Phase A – Repository-Audit
Noch keine Implementierung.

Prüfe:
- Charakterdatenmodell;
- Charakterdetailseite;
- Chat-Erstellung;
- Conversation- und Message-Tabellen;
- Chat-Navigation;
- lokale LLM-Aufrufkette;
- Prompt-/Template-System;
- Memory Engine;
- vorhandene Vorschau-/Testmechanismen.

Erstelle einen Bericht:
- was bereits vorhanden ist;
- was wiederverwendet werden kann;
- welche Datenbankänderungen nötig sind;
- wie doppelte Startnachrichten verhindert werden;
- welche UI-Dateien betroffen sind;
- Risiken und Aufwand.

## Phase B – Konzept und Freigabe
Lege Datenmodell, UI-Wireframe in Textform, Startzustandsmaschine und Testplan vor. Empfehle die konkrete technische Lösung anhand des bestehenden Codes.

## Phase C – Umsetzung nach Freigabe
Priorität:
1. Intro im Charakterprofil;
2. Startszene;
3. feste erste Nachricht;
4. zuverlässige Einmal-/Neuer-Chat-Logik;
5. Editor und Vorschau;
6. lokale KI-generierte Variante;
7. mehrere Einstiegsversionen.

## Phase D – Abnahme
Alle Tests aus Abschnitt 14 bestehen lassen und einen nachvollziehbaren Testbericht liefern.

# 16. Definition of Done

- Jeder Charakter kann ein eigenes Intro, eine Startszene und eine erste Nachricht besitzen.
- Inhalte sind in der Charakter-Zentrale bearbeitbar.
- Charakterdetailseite zeigt das Intro.
- Ein neuer Chat beginnt mit dem konfigurierten Einstieg.
- Bestehende Chats werden nicht erneut mit der Startnachricht versehen.
- Ein neuer separater Chat kann den Einstieg erneut verwenden.
- Startnachrichten werden nicht doppelt eingefügt.
- Vorschau verändert keine echten Chat- oder Memory-Daten.
- Fester und optional lokal KI-generierter Modus sind möglich.
- Rollen- und Beziehungskontext bleiben konsistent.
- Alles funktioniert vollständig offline.

---

# 17. Konkreter Startauftrag an Claude

Untersuche das aktuelle VERA-Repository und vergleiche die vorhandene Architektur mit diesem Auftrag und den beigefügten Referenzscreenshots.

Liefere zuerst:
1. Bestandsaufnahme der Charakterdetailseite und Chat-Erstellung;
2. Vorschlag für getrennte Felder Intro, Startszene und erste Nachricht;
3. technische Startlogik pro Unterhaltung;
4. Datenbank- und Migrationsvorschlag;
5. Editor-Konzept in der Charakter-Zentrale;
6. Vorschau-Konzept;
7. Integration mit Rollen, Beziehung und Memory;
8. Testmatrix und Risiken;
9. priorisierten Umsetzungsplan.

**Wichtig: Zunächst nur analysieren und planen. Keine Änderungen am Code und keine Migration ohne ausdrückliche Freigabe.**

**Leitgedanke:** Jeder Charakter soll seinen eigenen Gesprächseinstieg haben. Wenn der Nutzer einen neuen Chat beginnt, soll sich das wie der Anfang einer individuellen Begegnung oder Geschichte anfühlen – mit einer passenden Szene und einer charaktertypischen ersten Nachricht.
