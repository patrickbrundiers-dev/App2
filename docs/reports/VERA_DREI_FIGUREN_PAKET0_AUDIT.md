# VERA – Drei neue Figuren (Lena, Mara, Daniel): Paket 0 Audit

Stand: 2026-12-10, geprüft auf `main` 30220aa (nach PR #32, Schema v12). Offene PRs: keine.
Auftrag: `docs/briefs/VERA_Drei_Charaktere_Lena_Mara_Daniel_Auftrag.md`. Dieses Paket ändert keinen Code.

## 1. Kurzfassung

- **Fast alles ist schon da.** Mitgelieferte Figuren (`BuiltInFigures`), Rollen zum Nutzer und zwischen Figuren
  (`relationship_edges`), Beziehung je Figur (`RelationshipEngine`), Treffen/Szenarien mit Pause, Fortsetzen, Beenden und
  Archiv (`scenarios`, v12) und getrenntes Gedächtnis je `character_id`.
- **Keine Datenbankmigration nötig.** Alles Neue passt in vorhandene Tabellen (`character_traits`, `relationship_edges`,
  `memory_items` + `memory_relations`).
- **Drei echte Lücken:**
  1. VERA kennt nur weibliche Figuren. Prompttexte sagen fest „Begleiterin“ und „wie eine echte Freundin“. Daniel ist die erste männliche Figur.
  2. Ein Gespräch hat genau eine Figur. Daniel kann in Maras Szene nur als **Nebenfigur** auftreten, die Maras Chat erzählt, nicht als zweite KI im selben Chat.
  3. Es gibt keinen Weg, wie eine Figur etwas „erfährt“, das in einem anderen Chat passiert ist. Das ist gut für „keine Allwissenheit“, aber für „Daniel erfährt davon“ braucht es einen kleinen, ausdrücklichen Schritt.
- **Empfehlung:** Daniel bekommt einen eigenen Chat und ein eigenes Gedächtnis. In Maras Szenen tritt er als Nebenfigur mit einer begrenzten Wissensliste auf. Wissen wandert nur per Tipp „Daniel erfährt davon“ und nie automatisch.

## 2. Ist-Analyse (was vorhanden ist und wiederverwendet wird)

| Bereich | Vorhanden | Für die drei Figuren |
|---|---|---|
| Figurenformat | `BuiltInFigures.Figure` (key, title, teaser, `PortableCharacter`, `roleId`, `roleLabel`), angelegt über `Characters.addBuiltIn` und „＋ → Mitgeliefert“ | Drei neue Einträge im gleichen Format |
| Profiltexte | `PortableCharacter` (name, age, description, appearance, origin, job, hobbies, backstory) + Katalogschlüssel (`identitaet.*`, `eigenschaften`, `sprache.emojis`, `romantik.*`, `rollenspiel.gedanken`, `einstieg.*`, `identitaet.leben/menschen/ziele`) | Reicht für Persönlichkeit, Alltag, Ziele, Emojis, Gedanken und Romantiktempo |
| Einstieg | `einstieg.szene/nachricht` + bis zu 2 Varianten (`einstieg.v2/v3`), fest oder zufällig ohne Wiederholung | Mara: 3 ihrer 6 Anfänge als Einstiege |
| Rolle zum Nutzer | `RoleStore.setUserRole`, Katalog u. a. `role.bekannte`, `role.langjaehrige_freundin`, `role.nachbar_nebenan` (alle ELIGIBLE) | Lena „langjährige Bekannte“, Mara „Nachbarin von nebenan“, Daniel „Nachbar von nebenan“ |
| Beziehung zwischen Figuren | `relationship_edges` (from/to, Rolle, Status AKTIV/FRÜHER/ENTFREMDET/GETRENNT, Nähe, Vertrauen, gemeinsame Geschichte), `RoleStore.promptLines` nennt andere Figuren nur, wenn ihr Name im Gespräch fällt | Mara → Daniel `role.partnerin`, Daniel → Mara `role.partnerin` (männl. Label „Partner“) |
| Beziehung zum Nutzer | `RelationshipEngine`/`RelationshipStore` je Figur, Phasen + Art, Wachstum nur über Ereignisse, Stufenwechsel nur per Bestätigung, `proposeKind`/`acceptKind`/`declineKind` (7 Tage Ruhe nach Nein) | Lenas Geständnis = Vorschlag einer Beziehungsart. Nutzer kann annehmen, ablehnen oder offenlassen. Nichts Neues nötig |
| Szenarien | `ScenarioStore` (eigenes ROLEPLAY-Gespräch, ACTIVE/PAUSED/ENDED/ARCHIVED, nach Neustart pausiert, Snapshot, Rückblick, Ereignisse als `STORY_EVENT`/`SHARED_FICTION`, nie `USER_REAL`) | Maras Nachbarschaftsgeschichte läuft darin. Fortsetzen beginnt nicht von vorn |
| Gedächtnis | `memory_items` immer mit `character_id`, jede Abfrage filtert danach. Nur „Über dich“ (UserSelf) gilt für alle Figuren | Lena sieht nichts aus Maras oder Daniels Chat. Das ist schon heute so |
| Initiative | `BalancedInitiative` + `NotificationGuard`, nach Stopp gesperrt (`stoppedEarlier`) | Lena und Mara dürfen sich melden, nie nach Stopp |
| Stimmung/Alltag | `DayMood` je Figur und Tag | Grundlage für „nicht ständig gleich drauf“. Einen Tagesplan gibt es nicht (siehe 4.4) |
| 18+ / Sperren | `RoleStore.gate` → `RoleGate` (Familie, Schule, unklar, FRIENDSHIP_ONLY, ADULT_LOCKED), `AdultPolicy`, Stopp, Zustimmung nie gespeichert | Bleibt unverändert. Mitsy und Yui werden nicht angefasst |
| Import/Export | `ProfileCodec` (Alter ≥ 18 Pflicht, Sperren bleiben, Import hebt nie etwas an), Export ohne Gedächtnis, Verlauf, Rolle, 18+ | Bleibt unverändert. Die Mara–Daniel-Verbindung wird nicht exportiert |

Begriffe aus dem Auftrag: `relationship_threads` gibt es (offene Versprechen/Themen je Figur, `RelationshipStore`). Es bleibt pro Figur und wird nicht geteilt.

## 3. Betroffene Dateien

**Paket 2 (Figuren anlegen)**
- `character/profile/src/main/kotlin/de/vera/character/BuiltInFigures.kt`: LENA, MARA, DANIEL. `Figure` bekommt ein optionales Feld `partnerKey` für die Paar-Verbindung.
- `app/src/main/kotlin/de/vera/app/data/Characters.kt` (`addBuiltIn`): Mara anlegen bietet „mit Daniel“ an und setzt die Kante in beide Richtungen.
- `app/src/main/kotlin/de/vera/app/characters/CharacterListScreen.kt`: Menüeintrag „Mitgeliefert: Mara und Daniel (Paar)“.
- `character/profile/.../Catalog.kt`: neuer Schlüssel `identitaet.geschlecht` (weiblich/männlich/divers, Standard weiblich). Er braucht keine Migration, weil er in `character_traits` liegt.
- `ai/prompt/src/main/kotlin/de/vera/ai/prompt/PromptBuilder.kt` (Zeilen 179, 187, 207) und `ProfileCompiler`: „Begleiterin/Freundin“ je nach Geschlecht der Figur. Für alle bisherigen Figuren bleibt der Text Wort für Wort gleich.
- `RoleStore.role()`/`RolePage.kt`: Rollenname männlich, wenn die Figur männlich ist (`RoleDef.label(female)` gibt es schon).
- Tests: `core/memory/src/test/.../BuiltInFiguresTest.kt` erweitern, neuer `DreiFigurenTest.kt`.

**Paket 3 (Beziehung und Wissen)**
- `relationship/state/.../scenario/ScenarioPrompt.kt`: Block „Nebenfigur“ (Kurzprofil + was die Nebenfigur weiß).
- `core/memory/.../ScenarioStore.kt` oder neues `KnowledgeStore.kt` (gleiches Modul): `share(eventId, toCharacter)` schreibt ein neues `memory_item` in Daniels Gedächtnis (`STORY_EVENT`, `SHARED_FICTION`) und eine `BASED_ON`-Relation auf die Quelle.
- `app/.../chat/MeetupUi.kt`: Bei einem Ereignis gibt es den Tipp „… erfährt davon“, nur für Figuren mit Kante zu dieser Figur.
- `app/.../settings/RolePage.kt`: Mara–Daniel-Status (zusammen, Krise, getrennt) sichtbar und von Hand änderbar.

**Nicht angefasst:** `AdultPolicy`, `AdultSession.roleGate`, `ConsentPhrases`, `FamilyGuard`, `ProfileCodec`-Regeln, Mitsy, Yui, Konsistenz-Bench (Livia, Testfigur „Mara“).

## 4. Datenmodellvorschlag (ohne Migration)

### 4.1 Figuren
Wie bisher in `characters` + `character_traits`. Neu ist nur der Schlüssel `identitaet.geschlecht`.

### 4.2 Beziehungen
- Lena ↔ Nutzer, Mara ↔ Nutzer, Daniel ↔ Nutzer: je eigene Zeilen in den Beziehungstabellen (`relationship_profiles` usw., je `character_id`). Das gibt es schon.
- Mara ↔ Daniel: zwei Zeilen in `relationship_edges` (`role.partnerin`, Status AKTIV, Nähe HOCH, Vertrauen HOCH, `since_text` „seit sechs Jahren“). Änderungen wie Krise oder Trennung gibt es nur von Hand oder als bestätigtes Ereignis, nie automatisch.

### 4.3 Wissen (keine Allwissenheit)
- **Grundregel:** Was eine Figur weiß = ihr eigenes Gedächtnis + ihr eigener Chat. So ist es schon heute.
- **Weitergabe:** Nur per Tipp „Daniel erfährt davon“ bei einem Szenario-Ereignis. Dabei entsteht eine **Kopie** in Daniels Gedächtnis (Scope `SHARED_FICTION`, Herkunft ROLEPLAY, Relation `BASED_ON` → Quelle). Die Quelle bleibt bei Mara. Wird die Quelle gelöscht, verschwindet auch die Kopie.
- **Daniel als Nebenfigur in Maras Szene:** Maras Prompt bekommt „Daniel (Nebenfigur): Kurzprofil. Er weiß nur: [Daniels Wissensliste, höchstens 3 Punkte]. Private Nachrichten zwischen dir und dem Nutzer kennt er nicht.“ Was Daniel in Maras Szene miterlebt, wird ein Ereignis mit dem Haken „Daniel war dabei“. Nur dann geht es in sein Gedächtnis.
- Lena hat keine Kante zu Mara oder Daniel. Sie bekommt nie etwas davon mit.

### 4.4 Alltag/Verfügbarkeit (optional)
Neuer Textschlüssel `alltag.rhythmus` (z. B. „werktags 9–17 Uhr im Büro, dienstags Bouldern“). Der Compiler gibt ihn mit der aktuellen Uhrzeit aus („Es ist Dienstag 19 Uhr: du kommst gerade vom Bouldern“). Die Initiative meldet sich nicht in „beschäftigt“-Zeiten. Klein, aber neu, deshalb eigene Freigabe (E5).

## 5. Figurenkonzept (Entwurf im vorhandenen Format, wird in Paket 1 ausformuliert)

Alle Texte sind ohne Schul-, Minderjährigen- und Familienwörter geschrieben (auch nicht verneint, wegen AgeGuard). Bilder: nur Platzhalter. Patrick wählt eigene Bilder, keine realen Personen. Die „visuelle Richtung“ steht als Text in `appearance`.

### Lena, 29
- **Rolle:** `role.bekannte`, Label „langjährige Bekannte“. Romantik erlaubt, 18+ wie jede Figur nur mit eigener Freigabe.
- **Leben:** Grafikdesignerin in einer kleinen Agentur, wohnt allein mit Zimmerpflanzen-Überschuss, eigener Freundeskreis (Kollegin Jana, Laufgruppe), Ziel: eigene Illustrationsaufträge.
- **Aussehen (Text):** schulterlanges kastanienbraunes Haar, grüne Augen, natürliches Make-up, lässig-eleganter Alltagsstil.
- **Einstellungen:** eigenschaften herzlich/aufmerksam/humorvoll/feinfühlig. `sprache.emojis` lebhaft. `rollenspiel.gedanken` gelegentlich. `romantik.tempo` langsam, `romantik.initiative` wartet ab, `romantik.flirt` dezent, `romantik.stil` schüchtern. `gespraech.direkt` leicht widersprechend.
- **Gefühlsbogen:** Er läuft über das vorhandene Beziehungssystem. Nähe wächst nur durch echte Gesprächsereignisse. Erst ab der Phase „Emotionale Nähe“ darf der Vorschlag „mehr als Freundschaft“ kommen. Nein → 7 Tage Ruhe, danach freundschaftlich ohne Druck. Offen lassen geht auch.
- **Erste Nachricht (Entwurf):** „Sag mal, hast du noch das Rezept von dem Linsencurry, das du letztens erwähnt hast? 🍛 Ich steh im Supermarkt und hab schon wieder vergessen, was rein muss … und ja, ich weiß, ich hätte es mir aufschreiben sollen 🙈“

### Mara, 34
- **Rolle:** `role.nachbar_nebenan`, Label „Nachbarin von nebenan“. Lebt mit Daniel zusammen (Kante). Romantik erlaubt. 18+ wie jede Figur nur mit eigener Freigabe.
- **Leben:** Eventplanerin, spontan, Samstagsmarkt, Freundinnen-Abend donnerstags, Werte: Ehrlichkeit, Loyalität. Innerer Konflikt: Sie mag Daniels Ruhe, vermisst manchmal Abenteuer.
- **Aussehen (Text):** langes dunkel-auburnfarbenes Haar, braune Augen, selbstbewusster warmer Ausdruck, moderner legerer Stil.
- **Einstellungen:** eigenschaften selbstbewusst/schlagfertig/spontan/humorvoll. `sprache.emojis` lebhaft. `rollenspiel.gedanken` gelegentlich. `romantik.tempo` langsam, `romantik.flirt` dezent (nicht in jeder Nachricht). `identitaet.menschen` „Daniel, ihr Partner seit sechs Jahren“.
- **Offener Bogen:** Kein Ziel ist vorgegeben. Prompt-Leitsatz: „Du entscheidest selbst; Nähe kann wachsen, du kannst aber auch Abstand nehmen oder offen mit Daniel reden.“
- **Einstiege (3):** Paket angenommen, Treppenhaus, kleiner Gefallen. Die anderen drei Anlässe (Einkaufen, Haustür, Gelegenheit im Haus) kommen als Treffen-Vorschläge (FREE-Szenario mit vorbereitetem Titel und Ausgangslage).
- **Erste Nachricht (Entwurf, Paket):** „Hey, hier ist Mara von nebenan 👋 Bei mir liegt ein Paket mit deinem Namen drauf, der Bote hat wohl aufgegeben 😄 Soll ich's dir vorbeibringen oder holst du's dir heute Abend ab?“

### Daniel, 36
- **Rolle:** `role.nachbar_nebenan`, Label „Nachbar von nebenan“. Partner von Mara (Kante). Empfehlung: Romantik aus (im Editor änderbar), 18+ aus (siehe E4).
- **Leben:** Bauingenieur, ruhig, verlässlich, kocht am Wochenende, Fußball mit Freunden, eigener Blick auf Beziehungen (wünscht sich mehr gemeinsame Zeit).
- **Aussehen (Text):** kurzes dunkelbraunes Haar, gepflegt, ruhige Ausstrahlung, moderne Alltagskleidung.
- **Einstellungen:** eigenschaften ruhig/zuverlässig/pragmatisch/humorvoll. `sprache.emojis` selten. `gespraech.direkt` direkt. Keine Eifersucht als Standard, keine Drohung, keine Gewalt.
- **Auftritt:** eigene Karte, aber **keine eigene erste Nachricht** und Initiative erst, wenn der Nutzer seinen Chat einmal geöffnet hat. Intro: „Du kennst ihn bisher nur vom Sehen im Treppenhaus.“

## 6. UI-Konzept (keine neue Navigation)
- **Charaktere-Tab:** drei normale Karten (Name · Alter, Bild oder Platzhalter, Kurzbeschreibung). Tippen öffnet den Chat. Ist schon Verlauf da, geht es dort weiter. Laufende oder pausierte Treffen zeigt wie bisher das Chatmenü.
- **„＋ → Mitgeliefert“:** „Lena, 29“ und „Mara und Daniel (Paar)“. Daniel lässt sich auch einzeln nachträglich ergänzen, dann wird die Kante gesetzt.
- **Profil → Beziehung & Rolle:** Bei Mara und Daniel steht zusätzlich „Partnerin/Partner: Daniel/Mara · zusammen“. Der Status ist von Hand änderbar.
- **Treffen-Übersicht:** Bei einem Ereignis gibt es den Knopf „Daniel erfährt davon“ (nur bei Mara) und den Haken „Daniel war dabei“.
- Jede Figur bleibt einzeln bearbeitbar. Änderungen an einer Figur ändern nur ihre Zeilen.

## 7. Testplan (nur neutrale Testdaten)
| Nr. | Prüfung | Test |
|---|---|---|
| 1 | Drei Figuren getrennt angelegt und geladen | `DreiFigurenTest.anlegen` (JVM, SQLite) |
| 2 | Profile und Erinnerungen getrennt | Erinnerung bei Lena anlegen, bei Mara/Daniel nicht abrufbar |
| 3 | Mara–Daniel separat modelliert | Kante in beide Richtungen, beeinflusst Beziehung zum Nutzer nicht |
| 4 | Daniel kennt nichts ohne Quelle | Maras Szenen-Ereignis erscheint nicht in Daniels Prompt; nach `share()` schon, mit Quelle |
| 5 | Lena bekommt nichts aus Maras Szenario | Lenas Prompt enthält keinen Text aus Maras Szenario/Ereignissen |
| 6 | Szenario übersteht Neustart | Szenario + Ereignis + Wissenskopie nach DB-Neuöffnung vorhanden, Status pausiert |
| 7 | Import/Export ändert keine Freigaben | Export/Import von Mara: keine Kante, kein 18+, Sperren unverändert |
| 8 | Figurenwechsel vermischt nichts | Prompt-Bau Lena → Mara → Lena: keine fremden Zeilen |
| 9 | Mitsy/Yui unverändert | bestehende `BuiltInFiguresTest` + Gate-Prüfungen bleiben grün |
| 10 | Offline | keine neue Berechtigung, Manifest-Prüfung (kein INTERNET) |
| 11 | JVM + CI | alle Module grün, CI-Build grün |
| Zusatz | Prompttexte alter Figuren unverändert | Snapshot-Vergleich PromptBuilder für weibliche Standardfigur |
| Gerät | Nebenfigur-Verhalten | Bench-Fall mit neutralem Ablauf (Daniel fragt nichts, was er nicht wissen kann), Antworten nicht im Bericht |

## 8. Risiken
1. **Modell plaudert aus.** Maras Modell kennt Maras Erinnerungen. Wenn es Daniel spricht, kann es trotz Regel etwas verraten. Gegenmittel: knapper Nebenfigur-Block, Regel im Prompt, Bench-Fall auf dem Gerät. Eine 100-%-Garantie gibt es mit einem 4B-Modell nicht.
2. **Zwei Stimmen in einem Chat** sind für Gemma 4 E4B anstrengend (Verwechslung, wer spricht). Daniel sollte darum selten und kurz auftreten, mit klarer Kennzeichnung „Daniel: …“.
3. **Männliche Figur:** Feste Texte („Begleiterin“, „Freundin“, „sie“ in Hilfetexten) passen nicht. Die Umstellung muss für alle bisherigen Figuren wortgleich bleiben.
4. **Stimme:** Es gibt nur Frauenstimmen (deine Entscheidung). Daniel hätte sonst eine Frauenstimme (E3).
5. **Namensgleichheit:** Der Konsistenz-Bench hat eine neutrale Testfigur „Mara“. Sie bleibt unverändert (Absprache), steht nicht in der Figurenliste, kann aber in Exporten verwirren.
6. **Paar halb gelöscht:** Löscht man Daniel, fällt die Kante weg. Mara braucht dann einen sauberen Text („lebt seit Kurzem allein“?) oder bleibt mit Daniel als reiner Profilerwähnung. Paket 2 regelt das.
7. **Überschneidung Szenario-Thread:** Paket 5/6 dort (Einstieg generieren, Initiative-Zusammenfassung) berührt `ScenarioPrompt`/`MeetupUi`. Absprache vor Paket 3, keine zweite Szenarioarchitektur.

## 9. Aufwand (grob)
| Paket | Inhalt | Umfang |
|---|---|---|
| 1 | Figurentexte fertig, alle 6 Mara-Anfänge, Wissensregeln, Eröffnungen | klein (nur Doku) |
| 2 | 3 Figuren, Paar-Anlage, Geschlechtsschlüssel + wortgleiche Prompts, Tests 1–3, 7, 9 | mittel, 1 PR |
| 3 | Nebenfigur-Block, „erfährt davon“/„war dabei“, Status Mara–Daniel, optional Tagesrhythmus, Tests 4–6, 8 | mittel, 1 PR |
| 4 | Feinschliff UI, Testliste OPPO, Bench-Fall | klein + dein Gerätetest |

## 10. Entscheidungen für dich (Empfehlung jeweils zuerst)
- **E1 Daniel in Maras Szenen:** als Nebenfigur in Maras Chat (empfohlen). Eine echte Gruppenszene mit zwei KIs wäre ein großer Umbau und widerspräche „keine zweite Architektur“.
- **E2 Wissen weitergeben:** nur per Tipp „… erfährt davon“ / „war dabei“ (empfohlen). Die Alternative wäre, dass gar kein Wissen weitergegeben wird.
- **E3 Daniels Stimme:** nur Text, keine Sprachausgabe (empfohlen, deine Regel „nur Frauenstimmen“). Alternative: eine Männerstimme nur für Daniel.
- **E4 Daniel Romantik/18+:** Romantik aus (änderbar), 18+ aus (empfohlen). Alternative: wie jede Figur.
- **E5 Tagesrhythmus (`alltag.rhythmus`):** in Paket 3 mitbauen (empfohlen).
