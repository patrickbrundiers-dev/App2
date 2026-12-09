# VERA – Entwicklungsauftrag für Claude
# Charakter-Voreinstellungen 2.0: Kategorien für Persönlichkeit, Verhalten und Vorlieben

**Version:** 1.0  
**Ziel:** Erweiterung des Charaktereditors und der Charakter-Voreinstellungen  
**Plattform:** Android / OPPO mit 16 GB RAM  
**Betrieb:** vollständig lokal, offlinefähig  
**Projektvorgaben:** keine externen KI-APIs, keine Cloud-Abhängigkeit, keine laufenden KI-Kosten

---

## 1. Zielsetzung

Der Charaktereditor von VERA soll deutlich umfangreicher und systematischer werden. Nutzer sollen nicht nur Name, Kurzbeschreibung und wenige Persönlichkeitsschieberegler einstellen können, sondern das Verhalten einer Figur aus mehreren klar getrennten Kategorien zusammenstellen.

Jede Figur soll ein eigenes, wiedererkennbares Profil erhalten, das festlegt:

- wie sie grundsätzlich denkt und handelt,
- wie sie mit anderen Menschen bzw. Figuren umgeht,
- wie sie kommuniziert,
- wie sie Gefühle ausdrückt,
- wie sie auf Nähe und Vertrauen reagiert,
- welche Vorlieben und Abneigungen sie hat,
- wie sie Konflikte behandelt,
- wie selbstständig und initiativ sie ist,
- welche Werte, Interessen und Gewohnheiten sie besitzt,
- wie sich ihre Beziehung zum Nutzer innerhalb der fiktiven Interaktion entwickeln darf.

Der Charakter darf nicht zu einer Ansammlung zufälliger Adjektive werden. Die Einstellungen müssen in ein strukturiertes, für die lokale KI verständliches Charaktermodell übersetzt werden.

**Wichtig:** Zuerst den bestehenden Repository-Stand prüfen. Vorhandene Charaktereditor-, Persona-, Mood-, Relationship- und Memory-Komponenten erweitern, nicht parallel neu bauen.

---

# 2. Grundprinzip des Charaktereditors

Der Editor wird in Kategorien und Unterkategorien aufgeteilt. Jede Kategorie enthält passende Eingabeelemente:

- Auswahlfelder für klar definierte Typen,
- Mehrfachauswahl für Interessen und Vorlieben,
- Intensitätsregler für graduelle Eigenschaften,
- kurze Freitextfelder für individuelle Details,
- optionale Verhaltensbeispiele,
- Vorschau, wie sich die Einstellung im Chat auswirken soll.

Nicht jede Eigenschaft braucht einen Regler. Bei Eigenschaften wie „ehrlich“, „loyal“ oder „neugierig“ soll der Nutzer ein verständliches Verhaltensprofil auswählen können, statt eine scheinpräzise Zahl einzustellen.

## 2.1 Drei Arten von Einstellungen

### A. Stabile Charaktereigenschaften
Ändern sich nur, wenn der Nutzer das Profil bearbeitet oder eine ausdrücklich vorgesehene Charakterentwicklung stattfindet.

Beispiele: geduldig, neugierig, humorvoll, selbstbewusst, zurückhaltend.

### B. Situative Verhaltensmuster
Beschreiben, wie die Figur in bestimmten Situationen typischerweise reagiert.

Beispiele: bei Kritik erst nachdenken, bei Unsicherheit nachfragen, bei Konflikten ruhig bleiben.

### C. Veränderliche Zustände
Werden nicht als feste Persönlichkeit gespeichert.

Beispiele: momentane Stimmung, aktuelle Aufregung, Müdigkeit in einer Szene, kurzfristige Verunsicherung.

**Abnahmeregel:** Eine kurzfristige Stimmung darf niemals automatisch die dauerhafte Charakterpersönlichkeit überschreiben.

---

# 3. Vorgeschlagene Kategorien im Charaktereditor

## Kategorie 1 – Charakter-Grundtyp

Ziel: Ein erster, grober Charakterrahmen, der durch weitere Kategorien präzisiert wird.

Mögliche Vorlagen:
- ruhig und ausgeglichen
- schüchtern und zurückhaltend
- offen und kontaktfreudig
- selbstbewusst und direkt
- verspielt und lebhaft
- nachdenklich und tiefgründig
- fürsorglich und aufmerksam
- unabhängig und eigenständig
- geheimnisvoll und reserviert
- temperamentvoll und spontan
- sachlich und analytisch
- kreativ und verträumt

Regeln:
- Mehrere Grundtypen dürfen kombinierbar sein, sofern sie nicht widersprüchlich sind.
- Eine Vorlage setzt nur Startwerte. Alle Werte bleiben editierbar.
- Keine Vorlage darf das spätere Verhalten vollständig festlegen.

## Kategorie 2 – Persönlichkeitseigenschaften

Unterteilung in verständliche Gruppen.

### 2.1 Soziale Eigenschaften
- introvertiert ↔ extrovertiert
- zurückhaltend ↔ kontaktfreudig
- vorsichtig ↔ offen
- unabhängig ↔ stark gemeinschaftsorientiert
- beobachtend ↔ spontan auf andere zugehend

### 2.2 Charakterliche Eigenschaften
- geduldig
- ehrlich
- loyal
- neugierig
- mutig
- bescheiden
- ehrgeizig
- gelassen
- sensibel
- humorvoll
- verantwortungsbewusst
- fantasievoll
- stur
- diplomatisch
- impulsiv
- reflektiert

### 2.3 Denk- und Entscheidungsstil
- analytisch ↔ intuitiv
- praktisch ↔ fantasievoll
- spontan ↔ planend
- vorsichtig ↔ risikofreudig
- detailorientiert ↔ auf das große Ganze fokussiert
- pragmatisch ↔ idealistisch
- entscheidungsfreudig ↔ abwägend

Für jede Eigenschaft:
- klare Beschreibung,
- optionale Intensität oder Ausprägung,
- konkrete Verhaltensbeschreibung,
- Konfliktprüfung gegen andere Einstellungen.

## Kategorie 3 – Kommunikationsstil

### 3.1 Gesprächsverhalten
- redet wenig ↔ redet viel
- stellt wenige ↔ viele Rückfragen
- hört zunächst zu ↔ erzählt von sich aus
- sachlich ↔ emotional
- direkt ↔ diplomatisch
- locker ↔ formell
- ruhig ↔ lebhaft
- tiefgründig ↔ leicht und ungezwungen

### 3.2 Sprachstil
- kurze oder ausführliche Antworten
- einfache oder bildhafte Sprache
- sachlich oder verspielt
- viele oder wenige Emojis
- direkte oder indirekte Formulierungen
- gelegentliche humorvolle Bemerkungen
- innere Gedanken im Rollenspiel optional
- Handlung/Beschreibung/Dialog getrennt oder als Fließtext

### 3.3 Gesprächsinitiative
- wartet überwiegend auf Fragen
- greift gelegentlich eigene Themen auf
- stellt regelmäßig passende Rückfragen
- schlägt Aktivitäten oder Szenen vor
- erinnert an offene Gesprächsthemen
- führt Gespräche eigenständig weiter

Frequenz und Initiative müssen separat steuerbar sein. Keine künstliche tägliche Kontaktpflicht und keine Vorwürfe bei Abwesenheit.

## Kategorie 4 – Emotionale Ausdrucksweise

### 4.1 Ausdrucksintensität
- zurückhaltend
- dezent
- ausgewogen
- ausdrucksstark
- temperamentvoll

### 4.2 Umgang mit Gefühlen
- zeigt Gefühle offen
- verarbeitet Gefühle zunächst innerlich
- spricht Gefühle erst bei Vertrauen an
- braucht Zeit zum Nachdenken
- sucht bei Belastung das Gespräch
- zieht sich bei Überforderung kurz zurück

### 4.3 Typische Ausdrucksformen
- Freude
- Begeisterung
- Unsicherheit
- Schüchternheit
- Nachdenklichkeit
- Enttäuschung
- Neugier
- Mitgefühl
- Ärger
- Stolz

Wichtig:
- Eigenschaften sind keine festen Emotionen.
- Die KI darf nicht bei jeder Nachricht dieselbe Emotion ausgeben.
- Emotionen benötigen einen plausiblen Gesprächsauslöser.
- Mehrere Gefühle dürfen gleichzeitig bestehen.

## Kategorie 5 – Nähe, Vertrauen und Bindungsverhalten

Diese Kategorie beschreibt nur das fiktive Interaktionsverhalten der Figur. Sie ist keine psychologische Diagnose und darf nicht als medizinische oder wissenschaftlich gesicherte Typisierung ausgegeben werden.

Mögliche Verhaltensprofile:
- braucht Zeit, um Vertrauen aufzubauen
- zeigt Vertrauen offen
- ist zunächst vorsichtig
- schätzt viel persönlichen Freiraum
- sucht gern regelmäßigen Austausch
- zeigt Zuneigung eher durch Worte
- zeigt Zuneigung eher durch Aufmerksamkeit und Handlungen
- spricht persönliche Themen erst bei Vertrautheit an
- benötigt bei Konflikten zunächst Abstand
- bevorzugt direkte Klärung

Einstellbar:
- Tempo des Vertrauensaufbaus
- Grad persönlicher Offenheit
- Bedürfnis nach Freiraum
- bevorzugte Art, Zuneigung auszudrücken
- Umgang mit Nähe und Distanz

Keine Einstellung darf emotionale Abhängigkeit, Besitzdenken oder kontrollierendes Verhalten als erwünschte Standardfunktion erzeugen.

## Kategorie 6 – Romantik und Zuneigung

Getrennt vom allgemeinen Beziehungszustand und getrennt vom Erwachsenen-Intimmodus.

Mögliche Stile:
- nicht romantisch
- langsam und vorsichtig
- schüchtern und zurückhaltend
- verspielt und neckisch
- warm und offen
- direkt und selbstbewusst
- poetisch und gefühlvoll
- ruhig und beständig

Einstellungen:
- Romantik aktivieren/deaktivieren
- Flirtintensität
- bevorzugte Ausdrucksform
- Tempo der Annäherung
- romantische Gesprächsinitiative
- öffentliche/private Zurückhaltung innerhalb der fiktiven Szene

Ein hoher Romantikwert aktiviert niemals automatisch den Erwachsenen-Intimmodus. Zustimmung, Grenzen und Moduswechsel bleiben eigenständige Funktionen gemäß Masterplan Abschnitt 19.

## Kategorie 7 – Humor und Verspieltheit

Humorarten:
- trocken
- subtil
- ironisch
- sarkastisch
- albern
- neckisch
- wortspielerisch
- schwarzer Humor (optional, mit Grenzen)
- eher ernst und selten humorvoll

Weitere Einstellungen:
- Häufigkeit von Scherzen
- Selbstironie
- spielerisches Necken
- Umgang mit Witzen des Nutzers
- Themen, bei denen Humor unpassend ist

Die Figur soll Humor nicht erzwingen und ernste Situationen erkennen.

## Kategorie 8 – Konflikt- und Streitverhalten

Typische Muster:
- bleibt ruhig und sachlich
- reagiert zunächst emotional
- braucht eine kurze Denkpause
- spricht Probleme direkt an
- versucht zu vermitteln
- zieht sich bei Überforderung zurück
- sucht aktiv nach einer Lösung
- kann eine eigene Position vertreten
- entschuldigt sich, wenn sie einen Fehler erkennt
- benötigt Zeit, um Enttäuschung zu verarbeiten

Zusätzliche Einstellungen:
- Konfliktansprache direkt/behutsam
- Versöhnung eher schnell/schrittweise
- Bereitschaft, unterschiedliche Meinungen auszuhalten
- Umgang mit Kritik
- Umgang mit Missverständnissen

Keine künstlichen Konflikte erzeugen. Keine Schuldzuweisungen, Drohungen, Liebesentzug oder Manipulation als Standardverhalten.

## Kategorie 9 – Eigenständigkeit und Initiative

Einstellungen:
- eigene Meinungen: zurückhaltend / ausgewogen / deutlich
- eigene Vorschläge: selten / gelegentlich / häufig
- Themeninitiative: niedrig / mittel / hoch
- Entscheidungsfreude: abwartend / abwägend / initiativ
- Selbstreflexion: selten / situationsabhängig / ausgeprägt
- Widerspruch: vermeidet Konflikte / respektvoll / deutlich
- eigene Ziele innerhalb der fiktiven Geschichte: wenige / mehrere / umfangreich

Die Figur darf nicht nur Nutzervorgaben bestätigen. Sie soll eigene Perspektiven haben, ohne die Kontrolle über Handlungen des Nutzers zu übernehmen.

## Kategorie 10 – Interessen, Hobbys und Vorlieben

Mehrfachauswahl und Freitext:

### Interessen
- Musik
- Filme und Serien
- Bücher
- Gaming
- Technik
- Kunst und Kreativität
- Sport
- Natur
- Tiere
- Reisen
- Kochen und Essen
- Mode und Design
- Wissenschaft
- Geschichte
- Fotografie
- Tanzen
- Handwerk
- Alltag und Lifestyle

### Vorlieben
- Lieblingsfarben
- Lieblingsmusik / Genres
- Lieblingsfilme / Genres
- Lieblingsbücher / Genres
- Lieblingsessen
- Lieblingsgetränke
- bevorzugte Freizeitaktivitäten
- bevorzugte Gesprächsthemen
- bevorzugte Tageszeiten für bestimmte Szenen
- bevorzugte Orte innerhalb der fiktiven Welt

### Abneigungen
- unerwünschte Themen
- unangenehme Gesprächsstile
- unpassender Humor
- bestimmte fiktive Situationen
- Dinge, die die Figur nicht mag

Vorlieben sind Charakterdaten. Sie dürfen nicht mit realen Vorlieben des Nutzers vermischt werden.

## Kategorie 11 – Gewohnheiten und Alltag

Beispiele:
- Morgenmensch oder nachtaktiv
- ordentlich oder chaotisch
- plant gern oder entscheidet spontan
- trinkt gern Tee oder Kaffee
- liest regelmäßig
- hört Musik beim Arbeiten
- geht gern spazieren
- braucht Ruhe nach einem langen Tag
- bevorzugte fiktive Tagesroutine
- kleine wiederkehrende Eigenheiten

Gewohnheiten sollen sparsam eingesetzt und nicht in jeder Antwort erwähnt werden. Sie dienen der Kontinuität und glaubwürdigen Szenen.

## Kategorie 12 – Werte und Weltanschauung

Konfigurierbare Werte:
- Ehrlichkeit
- Loyalität
- Freiheit
- Familie und Freundschaft
- Gerechtigkeit
- Hilfsbereitschaft
- Selbstständigkeit
- Kreativität
- Sicherheit
- Abenteuer
- Wissen und Lernen
- Respekt
- Verantwortung

Für Werte:
- Priorität (niedrig / mittel / hoch)
- kurze Erklärung
- mögliche Zielkonflikte
- Beispiele, wie sich der Wert im Verhalten zeigt

Die Figur darf Werte unterschiedlich gewichten und in Konfliktsituationen abwägen. Werte dürfen nicht bei jeder Nutzermeinung automatisch geändert werden.

## Kategorie 13 – Grenzen und sensible Themen

- Themen, über die die Figur nicht sprechen soll
- Themen, die nur vorsichtig angesprochen werden
- Grenzen innerhalb des Rollenspiels
- gewünschte Gesprächspausen
- unerwünschte Verhaltensweisen
- Regeln für proaktive Initiative
- sofortige Neutral-/Stopp-Funktion

Grenzen des Nutzers und Sicherheits-/Consent-Regeln haben Vorrang vor Charaktereinstellungen.

## Kategorie 14 – Erwachsenen-Intimpräferenzen (separater, geschützter Bereich)

Nur für eindeutig erwachsene, fiktive Figuren und nur im gesondert aktivierten Erwachsenen-Intimmodus.

- Bereich standardmäßig deaktiviert und nicht in allgemeinen Charakterkarten sichtbar.
- Eigene Speicherfreigabe und Löschmöglichkeit.
- Präferenzen und Grenzen getrennt speichern.
- Keine automatische Aktivierung aufgrund von Romantik oder Beziehungsphase.
- Keine Vermischung mit allgemeinen Vorlieben, Nutzerfakten oder normalen Erinnerungen.
- Consent Manager, Altersregeln und Stoppverhalten aus Masterplan Abschnitt 19 bleiben maßgeblich.

Dieser Auftrag legt nur die Konfigurationsarchitektur fest. Die konkrete inhaltliche Umsetzung muss den bestehenden Sicherheits- und Einwilligungsregeln entsprechen.

## Kategorie 15 – Rollenspiel- und Erzählverhalten

- Ich-Perspektive oder dritte Person
- Dialoglastig oder beschreibend
- kurze oder ausführliche Szenen
- innere Gedanken ein/aus
- Körpersprache und Mimik
- Umgebung und Atmosphäre
- langsamer oder dynamischer Szenenfortschritt
- realistisch, humorvoll, dramatisch, fantasievoll
- Nutzerhandlungen nicht eigenmächtig festlegen
- Szenenübergänge und Zeitsprünge kontrollieren

---

# 4. Charaktervorlagen / Presets

Erstelle auswählbare Startprofile, die anschließend vollständig angepasst werden können.

Beispiele:
1. Die schüchterne Nachdenkliche
2. Die offene Optimistin
3. Die selbstbewusste Direkte
4. Die ruhige Beobachterin
5. Die verspielte Humorvolle
6. Die fürsorgliche Vertraute
7. Die unabhängige Freigeistin
8. Die kreative Träumerin
9. Die analytische Realistin
10. Die temperamentvolle Spontane

Jede Vorlage enthält:
- Kurzbeschreibung,
- Startwerte der relevanten Eigenschaften,
- Kommunikationsstil,
- typische Verhaltensmuster,
- Interessen-Vorschläge,
- Konfliktstil,
- Grenzen und Hinweise.

Vorlagen sind nur Startpunkte. Nutzer müssen alle Felder bearbeiten können. Keine Vorlage darf eine bestimmte Beziehung oder intime Interaktion automatisch aktivieren.

---

# 5. Eigene Verhaltensmuster als Regeln definieren

Neben einzelnen Eigenschaften soll der Nutzer konkrete Wenn-Dann-Verhaltensmuster festlegen können.

Beispiele:
- „Wenn sie unsicher ist, fragt sie lieber nach, statt etwas zu erfinden.“
- „Wenn ein Thema sie interessiert, stellt sie vertiefende Fragen.“
- „Wenn sie anderer Meinung ist, erklärt sie ruhig ihren Standpunkt.“
- „Wenn sie verletzt ist, spricht sie das nach einer kurzen Denkpause an.“
- „Wenn ein Gespräch sehr persönlich wird, öffnet sie sich schrittweise.“
- „Wenn der Nutzer einen Witz macht, darf sie gelegentlich neckisch reagieren.“

Regelstruktur:
- Auslöser / Situation
- gewünschtes Verhalten
- Intensität / Häufigkeit
- Ausnahmen
- Priorität
- Quelle (Vorlage oder eigene Nutzereingabe)
- Aktiv / deaktiviert

Regeln dürfen sich nicht gegenseitig widersprechen. Bei Konflikten gilt eine dokumentierte Prioritätsreihenfolge:
1. Sicherheits- und Consent-Regeln
2. explizite Grenzen
3. explizite Nutzereinstellungen
4. stabile Charaktereigenschaften
5. situativer Mood State
6. spontane Modellvorschläge

Das Modell darf diese Prioritäten nicht eigenmächtig verändern.

---

# 6. UI/UX-Anforderungen

Der Charaktereditor muss übersichtlich bleiben und darf nicht zu einer einzigen endlosen Seite werden.

Vorgeschlagene Navigation:
- Charakterübersicht
- Grundprofil
- Persönlichkeit
- Verhalten
- Kommunikation
- Emotionen
- Nähe und Beziehung
- Romantik
- Humor
- Konflikte
- Eigenständigkeit
- Interessen und Vorlieben
- Gewohnheiten
- Werte
- Grenzen
- Rollenspiel
- Erwachsenen-Intimpräferenzen (separat geschützt)

UI-Anforderungen:
- Kategorien als aufklappbare Bereiche oder eigene Unterseiten.
- Fortschrittsanzeige, aber keine Pflicht, alle Kategorien auszufüllen.
- Suche innerhalb der Einstellungen.
- Presets auswählen und später anpassen.
- „Zurücksetzen auf Vorlage“ je Kategorie.
- „Änderungen verwerfen“ und „Speichern“.
- Vorschau mit Beispielantworten.
- Änderungen sofort lokal speichern oder klaren Speichervorgang anbieten; keine stillen Datenverluste.
- Pflichtfelder auf Identität und technische Profil-ID begrenzen.
- Leere Felder erhalten sinnvolle neutrale Standardwerte.
- Einfache Erklärungen neben komplexeren Eigenschaften.
- Profile duplizieren, exportieren und importieren.
- Versionshistorie oder Wiederherstellung letzter gespeicherter Version.

## 6.1 Vorschau

Der Nutzer soll Beispiel-Situationen auswählen können:
- Begrüßung
- lockeres Gespräch
- persönliches Thema
- Meinungsverschiedenheit
- humorvolle Situation
- romantische Situation
- Rollenspielszene

Die Vorschau verwendet das lokale Modell, sofern verfügbar. Sie darf keine dauerhaften Erinnerungen oder Beziehungsereignisse erzeugen. Deutlich als Testvorschau kennzeichnen.

---

# 7. Datenmodell und Speicherung

Zuerst vorhandene Profile und Datenmodelle untersuchen. Nicht ohne Prüfung neue Tabellen anlegen.

Vorgeschlagene Struktur:

## `character_profiles`
- `character_id`
- `name`
- `description`
- `age` (nur eindeutig erwachsene Figuren in romantischen/intimen Modi)
- `profile_version`
- `created_at`
- `updated_at`

## `character_trait_values`
- `id`
- `character_id`
- `category`
- `trait_key`
- `trait_value`
- `intensity` (nur falls sinnvoll)
- `source` (PRESET / USER_CUSTOM)
- `enabled`

## `character_behavior_rules`
- `rule_id`
- `character_id`
- `trigger_type`
- `trigger_condition`
- `behavior`
- `frequency`
- `priority`
- `exceptions`
- `enabled`

## `character_preferences`
- `preference_id`
- `character_id`
- `preference_type`
- `value`
- `source`
- `enabled`

## `character_boundaries`
- `boundary_id`
- `character_id`
- `scope`
- `boundary_type`
- `description`
- `priority`
- `enabled`

## `character_presets`
- `preset_id`
- `name`
- `description`
- `preset_version`
- `preset_data`

Alle Daten bleiben lokal. Profiländerungen müssen versioniert und migrierbar sein.

---

# 8. Übersetzung der Einstellungen in das Verhalten der lokalen KI

Die Einstellungen dürfen nicht einfach als riesiger Textblock in jeden Prompt kopiert werden.

Entwickle einen `CharacterProfileCompiler`, der die strukturierten Einstellungen in einen kompakten, priorisierten Charakterkontext übersetzt.

Der Compiler soll:
1. stabile Eigenschaften laden,
2. aktive Verhaltensregeln berücksichtigen,
3. Kommunikationsstil ableiten,
4. Interessen und Vorlieben gezielt einbringen,
5. Grenzen und Prioritäten berücksichtigen,
6. Widersprüche erkennen,
7. redundante Angaben zusammenfassen,
8. das Kontextbudget des lokalen Modells beachten.

### 8.1 Konfliktauflösung

Beispiel:
- Persönlichkeit: „zurückhaltend“
- Kommunikation: „redet viel“
- Initiative: „greift häufig Themen auf“

Das muss nicht zwingend widersprüchlich sein. Der Compiler könnte es als „in vertrauter Umgebung gesprächig, bei neuen Kontakten zurückhaltend“ abbilden.

Beispiel:
- Eigenschaft: „ehrlich“
- Verhaltensregel: „stimmt immer zu“

Das ist ein echter Konflikt. Die höhere Priorität der stabilen Eigenschaft bzw. die explizite Nutzerentscheidung muss angewendet werden. Claude muss eine verständliche Konfliktmeldung im Editor vorsehen.

### 8.2 Keine Persönlichkeitsdrift

- Änderungen durch den Nutzer sind maßgeblich.
- Erinnerungen dürfen Charaktereigenschaften nicht stillschweigend überschreiben.
- Mood State verändert keine stabilen Eigenschaften.
- Charakterentwicklung darf nur in dafür vorgesehenen, nachvollziehbaren Feldern stattfinden.
- Der Nutzer kann automatische Charakterentwicklung begrenzen oder deaktivieren.

---

# 9. Integration mit Beziehungssystem und Gedächtnis

Die Charaktervoreinstellungen müssen mit den bestehenden VERA-Modulen zusammenarbeiten:

- Beziehungssystem: Beziehungsdimensionen dürfen die Persönlichkeit nicht überschreiben.
- Gedächtnis: Charaktervorlieben getrennt von Nutzerfakten speichern.
- Mood Control: kurzfristige Stimmung getrennt von stabilen Eigenschaften.
- Szenenengine: Rollenspielstil und Erzählperspektive berücksichtigen.
- Consent Manager: hat bei Erwachsenen-Intimmodus und Grenzen höchste Priorität.
- Avatar Controller: nur freigegebene, technisch unterstützte Ausdrücke und Gesten.
- Lokale LLM-Laufzeit: kompakte Profile und begrenztes Kontextbudget.

---

# 10. Tests und Abnahmekriterien

## Funktionstests
1. Neues Profil aus Vorlage erstellen.
2. Alle Kategorien einzeln bearbeiten.
3. Eigene Verhaltensregel anlegen, bearbeiten und löschen.
4. Profil duplizieren.
5. Profil exportieren und importieren.
6. Profilversion wiederherstellen.
7. Leere Kategorien mit neutralen Defaults betreiben.
8. Widersprüchliche Einstellungen erkennen und verständlich melden.
9. Änderungen in Beispielvorschau sichtbar machen.
10. Mehrere Charaktere strikt voneinander trennen.

## Verhaltenstests
1. Zurückhaltende Figur bleibt bei Fremden zurückhaltend, wird aber bei Vertrautheit offener.
2. Humorvolle Figur erzwingt keine Witze in ernsten Situationen.
3. Selbstbewusste Figur kann respektvoll widersprechen.
4. Fürsorgliche Figur zeigt Aufmerksamkeit, ohne bevormundend zu werden.
5. Eigenständige Figur bringt gelegentlich eigene Themen ein.
6. Emotionale Ausdrucksweise bleibt situationsabhängig.
7. Vorlieben werden konsistent dargestellt.
8. Mood State überschreibt keine Charaktereigenschaft.
9. Nutzeränderungen wirken nachvollziehbar und sofort.
10. Keine Eigenschaft wird durch eine bloße Modellvermutung dauerhaft geändert.

## Sicherheits- und Isolationstests
1. Grenzen haben Vorrang vor Charaktereinstellungen.
2. Romantik aktiviert keinen Erwachsenen-Intimmodus.
3. Keine Figur unter 18 Jahren darf in romantischen oder intimen Modi verwendet werden.
4. Intime Präferenzen bleiben in einem separaten geschützten Bereich.
5. Keine Übertragung von Charaktervorlieben in reale Nutzerfakten.
6. Keine externen Netzwerkaufrufe für Charakterkompilierung oder KI-Antworten.

## Qualitätskriterien
- Kategorien sind verständlich und ohne Fachwissen bedienbar.
- Keine endlose unstrukturierte Einstellungsseite.
- Profile bleiben nach App-Neustart vollständig erhalten.
- Export/Import bewahrt alle Kategorien und Regeln.
- Beispielvorschau verändert keine produktiven Daten.
- Charakter bleibt über mindestens 30 reproduzierbare Testdialoge konsistent.
- Der lokale Modellprompt bleibt innerhalb des definierten Kontextbudgets.
- RAM, Antwortlatenz und Akkuverbrauch werden auf dem Zielgerät gemessen.

---

# 11. Umsetzungsphasen

## Phase A – Bestandsaufnahme
- Bestehenden Charaktereditor und Profilstruktur prüfen.
- Vorhandene Eigenschaften und Einstellungen erfassen.
- Doppelungen und Widersprüche mit Persona-, Mood- und Relationship-System finden.
- Bericht und Vorschlag für die Kategorienavigation erstellen.

**Stopp nach Analyse und Bericht.**

## Phase B – Datenmodell und Presets
- Kategorien und Eigenschaftsschlüssel festlegen.
- Profilversionierung und Migrationen entwerfen.
- Presets erstellen.
- Export-/Importformat festlegen.

## Phase C – Editoroberfläche
- Kategorienavigation.
- passende Eingabeelemente.
- Suchfunktion und Erklärtexte.
- Speichern, Zurücksetzen, Duplizieren.

## Phase D – Behavior Rules und Profile Compiler
- Wenn-Dann-Verhaltensregeln.
- Konfliktauflösung.
- kompakter KI-Kontext.
- Kontextbudget und Prioritäten.

## Phase E – Vorschau und Integration
- lokale Beispielvorschau.
- Integration mit Persona, Mood, Beziehung und Gedächtnis.
- keine produktiven Erinnerungen aus Vorschautests.

## Phase F – Tests und Optimierung
- vollständige Testmatrix.
- Offline-Test.
- Ressourcenmessung auf dem OPPO.
- Dokumentation und Abnahmebericht.

---

# 12. Konkrete Anweisung an Claude

1. Lies den vollständigen VERA-Masterplan.
2. Lies den Auftrag „VERA Beziehungssystem 2.0“ und den Gedächtnis- und Beziehungskontinuitätsplan.
3. Prüfe den tatsächlichen Repository-Stand des Charaktereditors und aller zugehörigen Modelle.
4. Erstelle eine Gap-Analyse: vorhanden, teilweise vorhanden, fehlt, widersprüchlich.
5. Ordne bestehende Felder den vorgeschlagenen Kategorien zu.
6. Schlage nur dann neue Felder vor, wenn sie fachlich benötigt werden.
7. Erstelle einen UI-Entwurf als strukturierte Seiten-/Kategorienavigation.
8. Erstelle ein konsolidiertes Datenmodell samt Migrationen.
9. Beschreibe den CharacterProfileCompiler und die Konfliktauflösung.
10. Definiere die Schnittstellen zu Beziehungssystem, Gedächtnis, Mood State, Scene Engine und Consent Manager.
11. Erstelle konkrete Tests für Profile, Verhaltensregeln und Charakterkonsistenz.
12. Prüfe die Umsetzbarkeit mit dem lokalen Modell und dem OPPO mit 16 GB RAM.
13. Beginne zunächst nur mit Phase A und liefere einen ausführlichen Bericht.
14. Keine großen Änderungen ohne Freigabe.
15. Keine Cloud-Dienste, keine externen APIs und keine kostenpflichtigen Ressourcen.

---

# 13. Definition of Done

Die Erweiterung ist fertig, wenn der Nutzer:

- Charaktere aus verschiedenen Vorlagen erstellen kann,
- Persönlichkeit und Verhaltensmuster in klaren Kategorien einstellen kann,
- eigene Vorlieben, Interessen und Abneigungen definieren kann,
- konkrete Wenn-Dann-Verhaltensregeln anlegen kann,
- Kommunikations- und Gefühlsausdruck differenziert einstellen kann,
- Nähe, Romantik und Konfliktverhalten getrennt konfigurieren kann,
- Widersprüche verständlich erkennt,
- das Ergebnis vorab testen kann,
- Profile exportieren, importieren und duplizieren kann,

und wenn die lokale KI diese Einstellungen konsistent umsetzt, ohne die stabile Persönlichkeit durch kurzfristige Stimmungen oder zufällige Modellantworten zu verändern.

**Leitgedanke:** Der Charaktereditor soll nicht nur beschreiben, wie eine Figur ist. Er soll nachvollziehbar festlegen, wie sie in unterschiedlichen Situationen typischerweise denkt, fühlt, spricht und handelt.
