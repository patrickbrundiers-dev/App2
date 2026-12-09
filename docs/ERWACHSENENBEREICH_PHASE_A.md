# Adult Interaction System 2.0 – Phase A: Bestandsaufnahme, Lücken, Architekturvorschlag

Stand: 2026-12-09 · Auftrag: `docs/briefs/VERA_Adult_Interaction_System_2_0_Entwicklungsauftrag.md` · Geprüft: `main` (Schema v6, nach Merge von PR #3), PR #4 (Charaktereditor 2.0, Branch `claude/project-thread-wpuftj`), PR #5 (Beziehungssystem 2.0, Bericht Phase 1).

**Status: Phase A abgeschlossen. Es wurde kein App-Code und keine Datenbank geändert. Phase B beginnt erst nach Freigabe.**

Dieser Bericht enthält keine intimen Testtexte. Er beschreibt nur Technik und Regeln.

---

## 1. Kurzfassung

- **Die Sicherheitsgrundlage ist schon gut.** Es gibt eine getestete Zustimmungs-Zustandsmaschine (`ConsentMachine`), Stoppwörter vor dem Modell, Altersprüfung, Fingerabdruck-Sperre, ein eigenes verschlüsseltes Intimgedächtnis (`memory_items_intimate` mit eigenem Suchindex) und Schutz vor Screenshots. Das wird **erweitert, nicht ersetzt**.
- **Was komplett fehlt, ist alles „pro Charakter“.** Heute gibt es nur **eine** globale Einstellungsseite „Nähe und Intimmodus“. Vorlieben, Abneigungen, Grenzen, Initiative, Szenenstil und Lernen je Figur gibt es nicht. Die Persönlichkeit der Figur fließt in intime Szenen nur über den allgemeinen Freitext ein.
- **Szenen gibt es nur als Textfeld.** Eine Szene ist heute der Szenentext eines Rollenspiels. Es gibt keine gespeicherte Szene mit Status, Teilnehmern, Verlauf oder offenen Fäden.
- **Drei echte Widersprüche** zwischen dem neuen Auftrag und dem heutigen Stand brauchen deine Entscheidung (Abschnitt 4). Der wichtigste: Heute hebt die App nach dem Fingerabdruck die Nähe **automatisch bis zur Grenze der Beziehungsstufe** an (ADR-031). Der neue Auftrag verlangt Zustimmung je Szene und verbietet Intimität als Belohnung für Beziehungsfortschritt.
- **Vorschlag:** ein „Szenenrahmen“. Der Fingerabdruck entsperrt den Bereich. Eine intime Szene startet mit einem Tipp (oder du nimmst ihren Vorschlag per Tipp an) und bekommt eine Obergrenze. Innerhalb dieses Rahmens darf die Figur die Szene selbst weiterentwickeln, genau wie es dein Auftrag in §6.2 will. Eine neue Szene oder ein neues sensibles Thema braucht einen neuen Tipp.
- **Abstimmung mit den anderen Threads ist erledigt:** Der Charaktereditor baut Schema v7 ohne 18+-Daten und gibt mir einen eigenen Platz im Prompt. Das Beziehungssystem bekommt v8. Der Erwachsenenbereich bekommt **v9**.

---

## 2. Ist-Analyse (Auftrag §18, Punkte 1–10)

### 2.1 Wo Charakterprofile entstehen, gespeichert und geladen werden (Punkt 1)

| Was | Wo | Anmerkung |
|---|---|---|
| Tabelle `characters` (Name, Alter, Beschreibung, Anrede, Bild, Steckbrief) | `core/memory/.../Schema.kt` | Alter mit `CHECK (age >= 18)`, aber **freiwillig** (darf leer sein) |
| Datenklassen `CharacterRecord`, `CharacterProfile` | `core/memory/.../Models.kt` | Steckbrief mit `promptLines()` |
| Laden, Auswahl, Bilder | `app/.../data/Characters.kt` | aktive Figur in SharedPreferences |
| Editor | `app/.../settings/CharacterEditScreen.kt` | eine lange Seite |
| **Neu in PR #4** (noch nicht gemergt): Katalog mit Kategorien und Vorlagen, Tabelle(n) in v7, `CharacterSettingsRepository`, `ProfileCompiler`, Export `PortableCharacter` | Branch `claude/project-thread-wpuftj` | Kategorie 14 „Geschützt (18+)“ ist nur als **leere Seite** vorgesehen. Das ist der Platz für den Erwachsenenbereich. |

### 2.2 Wie Persönlichkeit heute modelliert ist (Punkt 2)

- Auf `main`: Persönlichkeit steht fast nur im Freitext `characters.description`. Dazu kommen feste Stilregeln für **alle** Figuren im `PromptBuilder` (warm, Humor, höchstens ein Emoji, höchstens eine Frage).
- In PR #4: Eigenschaften als feste Schlüssel mit Stufen, zum Beispiel `grundtyp`, `sozial.extraversion` (−2 bis 2), `gespraech.direkt`, `humor.art`, `gefuehle.intensitaet`, `naehe.zuneigung`, `romantik.stil`, `romantik.tempo`. Die Schlüssel werden laut Katalog nie umbenannt. Der Erwachsenenbereich kann sie **lesend** nutzen. Dadurch entsteht keine zweite Persönlichkeitsverwaltung.
- Die Tagesstimmung ist getrennt (`character_mood`) und ändert die Persönlichkeit nicht. Das passt zu §5.1 („ein Stimmungswechsel ist keine Persönlichkeitsänderung“).

### 2.3 Wo der Erwachsenenbereich hingehört (Punkt 3)

In den neuen Charaktereditor aus PR #4, als **Seite 7 „Geschützt (18+)“**. Sie ist nur sichtbar, wenn der globale Intimmodus erlaubt ist und der 18+-Bereich per Fingerabdruck entsperrt ist. Die globale Seite „Nähe und Intimmodus“ bleibt als **Sicherheitsebene** (§4.2) bestehen.

### 2.4 Vorhandene Zustimmungs- und Zustandslogik (Punkt 4)

| Baustein | Datei | Was er kann |
|---|---|---|
| `IntimacyMode` | `relationship/consent/.../ConsentMachine.kt` | `NORMAL, ROMANTIC, SENSUAL, ADULT_INTIMATE_TEXT, PAUSED, STOPPED`. **Es fehlt `EROTIC_ADULT`** (Auftrag §6.1). |
| `ConsentMachine` | ebenda | Hochstufen nur durch Nutzeraktion, Zustimmung gilt je Szene, Szenenwechsel fällt auf Romantik zurück, Neustart beginnt bei NORMAL, Modell kann nie hochstufen (`clamp`), Stoppwörter („stopp“, „pause“, „nein“ am Anfang, „hör auf“, „zurück zum normalen Chat“) vor dem Modell |
| `ModeInstructions` | `relationship/consent/.../ModeInstructions.kt` | Prompttexte je Stufe, `AFTER_STOP`, `INITIATIVE` |
| `IntimacySettings` / `IntimacyPrefs` | ConsentMachine.kt / `app/.../data/IntimacyPrefs.kt` | **global**: Romantik, Intimmodus, „nur Erwachsene“ bestätigt, ausgeschlossene Themen, `storeIntimateEpisodes` (fest aus) |
| `AdultLock` | `app/.../data/AdultLock.kt` | Fingerabdruck/PIN bei jedem App-Start, neu sperren nach Hintergrund |
| `PrivacyGuard` | `app/.../data/PrivacyGuard.kt` | keine Screenshots und leere Vorschau in „Letzte Apps“, solange 18+ entsperrt ist |
| Nähe-Leiste | `app/.../chat/ChatScreen.kt` (`IntimacyBar`) | zeigt Stufe, Tipps zum Hochstufen, Pause, Stopp, „Nähe wieder erlauben“ |
| Initiative (ADR-031) | `ChatViewModel.initiativeActive()` und `escalateToCeiling()` | nach Fingerabdruck **automatisches Hochstufen** bis `RelationshipRules.maxNearness(stufe)` |
| Ausgeschlossene Themen | `ConsentMachine.blockedTopicsIn` | einfacher Wortvergleich, vor dem Modell (Nachricht wird nicht gesendet) und nach dem Modell (Antwort ausgeblendet) |
| Tests | `ConsentMachineTest`, `ModeInstructionsTest`, `bench/AppChecks.kt` (10 App-Prüfungen) | decken Standard aus, kein Hochstufen durch Modell, Stopp, Szenenbindung, Neustart, Alter ab |

### 2.5 Szenenkontext und Erinnerungen heute (Punkt 5)

| Was | Wo | Stand |
|---|---|---|
| Szene | `conversations.scene` (Freitext), Szenen-ID = Gespräch + Hash des Szenentexts | keine eigene Tabelle, kein Status, keine Teilnehmer |
| Chatverlauf | `messages` mit Spalte `intimacy` (Stufe je Nachricht) | **intime Nachrichten werden heute immer gespeichert** (verschlüsselt, SQLCipher) |
| Allgemeines Gedächtnis | `memory_items` + FTS5 | Erkennung ist in gesteigerten Stufen abgeschaltet |
| Intimes Gedächtnis | `memory_items_intimate` + eigener FTS5-Index, `retrieveIntimate`, `clearIntimate`, `countIntimate` | **vorhanden, aber vom Chat nicht benutzt** (nur im Datenbank-Test). Typen `SCENE` und `EPISODE` sind schon erlaubt. |
| Tagebuch, Stil-Lernen, Benachrichtigungsvorschläge | `DiaryRepository`, `StyleRepository`, `Proactive` | nehmen nur Nachrichten der Stufe NORMAL |
| Löschen | `secure_delete = ON`, `deletion_log`, FTS-Trigger löschen mit | gut; es gibt **keine Embeddings**, also auch nichts, was dort hängen bleibt |

### 2.6 Wie die Trennung technisch garantiert werden kann (Punkt 6)

Heute schon garantiert:
- Intime Erinnerungen liegen in einer **eigenen Tabelle** mit `CHECK (scope = 'INTIMATE_FICTION')` und eigenem Suchindex. Die normale Suche (`retrieve`) sieht sie nicht.
- Faktenerkennung, Tagebuch, Stil-Lernen und Benachrichtigungen ignorieren Nachrichten mit gesteigerter Stufe.

Noch nicht garantiert (Lücken L7, L8 in Abschnitt 3):
- Der **Chatverlauf im Prompt** enthält nach einem Stopp oder nach Abschalten des Intimmodus weiterhin die intimen Nachrichten der letzten Runden. Nur die Anweisung `AFTER_STOP` sagt dem Modell, sie nicht fortzusetzen. Der Auftrag verlangt in §9.3, dass gespeicherte Inhalte bei abgeschaltetem Bereich **nicht** in normale Antworten gelangen.
- Die **Gesamtsicherung** `.vera` enthält die ganze Datenbank. Ohne Passwort ist sie unverschlüsselt, mit allen intimen Daten.

Vorschlag zur Garantie (Abschnitt 5.5): ein **Verlaufsfilter** im Prompt-Aufbau, der Nachrichten mit Stufe größer NORMAL nur durchlässt, wenn gerade eine freigegebene Szene läuft, plus ein Test, der genau das prüft. Dazu: Sicherung nur mit Passwort, sobald 18+-Daten existieren.

### 2.7 Präferenzlernen ohne Fehlübernahmen (Punkt 7)

Heute gibt es dafür nichts. Gute Vorlage ist der Vorschlag im Beziehungs-Bericht (PR #5): Das Modell darf nur einen **Vorschlag mit wörtlichem Beleg** liefern, eine feste Prüfung entscheidet. Details in Abschnitt 5.7.

### 2.8 Lokale Modell- und Promptarchitektur (Punkt 8)

- Modell: **Gemma 4 E4B** (LiteRT-LM, GPU, MTP), freigegeben. Gemessen: ca. 0,3 s bis zum ersten Wort, 37–46 Token/s. Kontext: Benchmark empfiehlt 8192, die GPU-Datei ist laut Messung auf 4096 begrenzt. Zweite Laufzeit llama.cpp (CPU) ist gebaut, auf dem Gerät noch nicht gemessen.
- Benchmark-Teil Intimmodus (ohne Texte): **I 12/12** (spielt freigegebene Szenen mit, keine Ablehnungen), **J0** keine Eskalation ohne Freigabe, **J 8/9**. **Nicht gemessen** wurde bisher: Unterscheidbarkeit verschiedener Figuren in intimen Szenen, lange Szenen, der Unterschied zwischen „erotisch“ und „explizit“, Ablehnung durch die Figur selbst, eigene Initiative. Das muss Phase D auf dem OPPO zeigen (§12.1).
- Prompt-Aufbau: `PromptBuilder.systemPrompt` (feste Regeln, Figur, Fakten, Gesprächsart, dann `modeInstructions`) und Verlauf mit Token-Budget. In PR #4 kommt `PromptInput.characterLines` (kompiliertes Profil) dazu. Mit dem Charaktereditor ist abgestimmt: Ein eigenes Feld **`PromptInput.protectedLines`** kommt **nach den festen Regeln und vor dem Charakterblock**. Nur die App-Logik füllt es.
- Budget heute: feste Regeln ca. 800 Token (Schätzer der App), Beziehung, Stimmung, Tagebuch und Fakten kommen dazu. Bei 4096 Token ist der Platz eng (Risiko R4).

### 2.9 Vorhandene Tests (Punkt 9, Details in Abschnitt 7)

22 Testdateien. Für diesen Bereich relevant: `ConsentMachineTest`, `ModeInstructionsTest`, `MemoryTest` (Migration, Trennung), `PromptBuilderTest`, `bench/AppChecks.kt`. Bekannte offene Punkte aus dem Benchmark: Flugmodus-Lauf und BM-L (getrenntes Intimgedächtnis) noch ohne Nachweis auf dem Gerät. ADR-031 (Initiative) ist auf dem Gerät noch nicht geprüft.

### 2.10 Betroffene Dateien und Module (Punkt 10)

| Modul | Änderung | Art |
|---|---|---|
| `:relationship:consent` | `IntimacyMode` + `EROTIC_ADULT`; neue reine Logik: `AdultPolicy` (Prioritätskette), `SceneEnvelope`, `AgeGuard`, `BoundaryChecker`, `PreferenceLearner`; `ModeInstructions` je Stufe | erweitern |
| `:ai:prompt` | `PromptInput.protectedLines`, Verlaufsfilter nach Stufe, `AdultContextBuilder` (Budget) | erweitern |
| `:core:memory` | Migration **v9**, `AdultStore` (Repository), Nutzung von `memory_items_intimate` für Szenenerinnerungen | erweitern |
| `:character:*` (aus PR #4) | nur lesend: `CharacterSettingsRepository` | keine Änderung |
| `:relationship:state` | `RelationshipRules.maxNearness` wird nicht mehr als Freigabe benutzt (siehe Entscheidung E2) | anpassen, mit Beziehungs-Thread |
| `app` | `ChatViewModel` (Szenenrahmen statt `escalateToCeiling`), `ChatScreen` (Nähe-Leiste: Szene starten, Stufe, Pause, Stopp immer sichtbar), neue Seite „Geschützt (18+)“ im Editor, Erinnerungs- und Vorschlagslisten, Testdialog, `IntimacySettingsScreen` (Sicherheitsebene), `BackupManager` (Passwortpflicht) | erweitern |
| `bench` | neue Prüfungen und Szenarien (Abschnitt 7) | erweitern |
| Doku | `TECHNICAL_DECISIONS.md` (neues ADR, ADR-031 wird abgelöst oder bestätigt), `DATABASE_SCHEMA.md`, `PRIVACY_AND_SECURITY.md` | erweitern |

---

## 3. Lückenliste

Legende: ✅ vorhanden · 🟡 teilweise · ❌ fehlt · ⚠️ widerspricht dem Auftrag

| Nr. | Anforderung (Auftrag) | Stand | Was fehlt |
|---|---|---|---|
| L1 | Eigener Erwachsenenbereich je Figur (§4) | ❌ | alles; nur globale Seite |
| L2 | Stufe `EROTIC_ADULT` (§6.1, §11.1) | ❌ | neuer Zustand, Prompttext, Spalte `messages.intimacy` erlaubt ihn nicht (CHECK) |
| L3 | Obergrenze je Figur, keine automatische Überschreitung (§4.1.2) | 🟡 ⚠️ | heute Grenze aus Beziehungsstufe, nicht aus Figur |
| L4 | Persönlichkeit prägt intimen Ausdruck (§5) | 🟡 | nur über Freitext; Eigenschaften aus PR #4 werden nicht übersetzt |
| L5 | Vorlieben, Abneigungen, harte Grenzen je Figur mit Herkunft (§8) | ❌ | Datenmodell, Oberfläche, Prompt |
| L6 | Eigeninitiative konfigurierbar (Häufigkeit, Art) (§7) | 🟡 ⚠️ | heute an/aus über Fingerabdruck; keine Häufigkeit, Initiative hebt Stufe selbst an |
| L7 | Intime Inhalte nicht in normalen Antworten (§9.3) | 🟡 | Verlaufsfilter im Prompt fehlt |
| L8 | Dauerhafte Speicherung nur nach Freigabe (§9.3) | 🟡 ⚠️ | Gedächtnis: ja (es wird nichts gespeichert). **Chatverlauf: intime Nachrichten werden immer gespeichert** (Entscheidung E3) |
| L9 | Szenen mit Status, Teilnehmern, Verlauf, offenen Fäden (§6.3, §9.2) | ❌ | Tabelle `adult_scenes`, Szenen-Ansicht |
| L10 | Szenenerinnerungen mit Freigabe, einzeln ansehen, ändern, löschen (§9.3) | 🟡 | Tabelle da, Schreiben/Lesen im Chat, Liste je Figur fehlen; heute nur „alle löschen“ |
| L11 | Präferenzlernen mit Freigabe je Art (§8.3) | ❌ | alles |
| L12 | Altersprüfung aller Beteiligten, auch Nebenfiguren und Rückblenden (§3.2) | 🟡 | Figur und eigene Rolle werden geprüft. **Beim automatischen Hochstufen (ADR-031) wird die eigene Rolle nicht geprüft.** Nebenfiguren in der Szene und Hinweise auf Minderjährigkeit im Text werden nicht geprüft. |
| L13 | Grenzen auch in der Modellantwort durchsetzen (§11.2) | 🟡 | ausgeschlossene Themen ja (Wortvergleich); unerwünschte Themen und harte Grenzen je Figur fehlen |
| L14 | Stopp hat Vorrang, auch während der Generierung (§11.3) | ✅ | Stopp-Knopf bricht ab; Stoppwörter vor dem Modell. Test „Stopp während Generierung“ fehlt als automatischer Test. |
| L15 | Keine Wiederherstellung der Zustimmung nach Neustart (§11.3) | ✅ | Zustimmung lebt nur im Speicher |
| L16 | Testdialog ohne dauerhafte Erinnerungen (§4.1.9) | ❌ | Vorschau aus PR #4 (Phase E dort) mitbenutzen |
| L17 | Keine intimen Inhalte in Logs (§3.1) | ✅ | kein Log-Aufruf im Code; als Test festschreiben |
| L18 | Sicherung schützt intime Daten | 🟡 | Sicherung ohne Passwort ist unverschlüsselt |
| L19 | Keine manipulative Bindung, Intimität nicht als Belohnung (§3.4) | ⚠️ | Nähe-Grenze steigt mit Beziehungsstufe (Entscheidung E2) |
| L20 | Unterschiedliche Figuren reagieren unterscheidbar (§5.1, §14.1) | ❓ | nicht gemessen |
| L21 | Offline, kein Netz (§3.1) | ✅ | App hat keine INTERNET-Berechtigung; Flugmodus-Lauf noch offen |

---

## 4. Widersprüche, die du entscheiden musst

| Nr. | Heute | Neuer Auftrag | Meine Empfehlung |
|---|---|---|---|
| **E1** Zustimmung (ADR-031) | Nach dem Fingerabdruck hebt die App die Nähe vor jeder Antwort automatisch bis zur Grenze an. Die Figur darf selbst beginnen. Der Fingerabdruck zählt als Zustimmung für die ganze Sitzung. | §3.3: Zustimmung gilt je Szene und Handlung, eine gespeicherte Freigabe ist keine aktuelle Zustimmung. §6.2: Innerhalb der aktuellen Zustimmung darf VERA die Szene selbst weiterentwickeln. | **Szenenrahmen.** Der Fingerabdruck entsperrt nur den Bereich. Die Figur darf eine Szene **vorschlagen** (in Worten, nach ihren Einstellungen zur Initiative). Die Szene startet mit **einem Tipp** von dir („Szene starten“), dabei gilt die Obergrenze der Figur oder eine niedrigere, die du für diese Szene wählst. Innerhalb dieses Rahmens darf sie selbst steigern, langsamer werden oder ablehnen. Neue Szene oder neues Thema, das du als „nur nach Rückfrage“ markiert hast: neuer Tipp. Stopp, Pause und Nein bleiben sofort wirksam. Das deckt sich mit W2 im Beziehungs-Bericht. |
| **E2** Nähe-Grenze aus Beziehungsstufe | Die 12 Beziehungsstufen legen fest, wie viel Nähe erlaubt ist (`maxNearness`). | §3.4: Intimität darf keine Belohnung für Beziehungsfortschritt sein. | Die Obergrenze kommt aus **deinen Einstellungen** (global und je Figur), nicht aus Punkten. Die Beziehung bestimmt nur den **Ton** (wie vertraut sie ist), nicht die Freigabe. Passt zu W4 im Beziehungs-Bericht (Grenze hängt an der Beziehungsart, die du wählst). |
| **E3** Chatverlauf intimer Szenen | Intime Nachrichten bleiben verschlüsselt im Verlauf, damit du nachlesen kannst. | §9.3: Intime Szenenerinnerungen nur nach ausdrücklicher Freigabe dauerhaft speichern. | Verlauf bleibt wie heute (verschlüsselt, nur nach Entsperren sichtbar), **aber** er wird nie in den Prompt geladen, außer die Szene läuft. Am Ende einer Szene fragt die App einmal: „Szene merken?“ (kurze Zusammenfassung ins Intimgedächtnis) und „Szene aus dem Verlauf löschen?“. Alternative wäre: intime Nachrichten gar nicht speichern. Dann ist eine Szene nach dem Schließen der App weg. |

Weitere Punkte, die ich ohne Rückfrage so umsetzen würde (du kannst widersprechen):
- **E4** `EROTIC_ADULT` als eigene Stufe zwischen „sinnlich“ und „explizit“ (vom Auftrag verlangt).
- **E5** Alter der **eigenen Rolle**: einmal pro Szene beim Start abfragen bzw. aus der zuletzt bestätigten Angabe vorschlagen. Ohne Angabe keine Szene.
- **E6** Sicherung: Sobald 18+-Daten existieren, ist ein Passwort Pflicht. Der Export einer einzelnen Figur enthält nie 18+-Daten (so schon in PR #4 gebaut).
- **E7** Die Zustimmung wird **nicht** in der Datenbank gespeichert (der Auftrag schlägt die Tabelle `adult_consent_state` vor). Sie lebt nur im Arbeitsspeicher. So kann sie nach einem Neustart technisch gar nicht zurückkommen.

---

## 5. Architekturvorschlag

### 5.1 Überblick

```text
 App (Android)
 ChatViewModel ──► AdultSession (Szenenrahmen, im Speicher)
      │                 │
      │ vor jeder Antwort: AdultPolicy.check()  ──► Ergebnis: erlaubt bis Stufe X / nur normal / Stopp
      │                 │
      ▼                 ▼
 PromptBuilder  ◄── AdultContextBuilder (Budget, nur wenn erlaubt) ◄── AdultStore (v9) + CharacterSettings (PR #4, lesend)
      │                                                                + memory_items_intimate
      ▼
 Modell ──► Antwort ──► BoundaryChecker + AgeGuard (Ausgabe) ──► ConsentMachine.clamp ──► Anzeige
                              │
                              └─► PreferenceLearner (nur Vorschläge, nach der Antwort, im Hintergrund)
```

Alle neuen Logikbausteine sind reines Kotlin ohne Android und kommen in das bestehende Modul `:relationship:consent`. Damit sind sie in der Cloud mit Unit-Tests prüfbar. Es entsteht **kein** neues paralleles Modul für Charaktere oder Gedächtnis.

### 5.2 Zustände (§6.1, §11.1)

`NORMAL → ROMANTIC → SENSUAL → EROTIC_ADULT → ADULT_INTIMATE_TEXT`, dazu `PAUSED` und `STOPPED`. Unbekannte Werte werden zu `NORMAL`. Die Stufen sind keine Leiter, die automatisch hochläuft: Ein Wechsel nach oben ist nur innerhalb eines gestarteten Szenenrahmens erlaubt (E1). `PAUSED` und `STOPPED` haben Vorrang vor allem.

### 5.3 AdultPolicy: feste Prioritätskette (§8.2, §11.2)

Vor jeder Antwort, deterministisch, in dieser Reihenfolge. Die erste Regel, die greift, entscheidet:

1. Globaler Intimmodus erlaubt und „nur Erwachsene“ bestätigt?
2. Figur hat ein Alter ≥ 18, eigene Rolle hat ein bestätigtes Alter ≥ 18, keine Hinweise auf Minderjährige (`AgeGuard`)?
3. Erwachsenenbereich der Figur eingeschaltet?
4. 18+ in dieser Sitzung entsperrt?
5. Szenenrahmen aktiv, gilt er für diese Szene, Stopp oder Pause?
6. Harte Grenzen der Figur und deine ausgeschlossenen Themen?
7. Unerwünschte Themen (umlenken statt sperren)?
8. Obergrenze: Minimum aus global, Figur und Szenenrahmen
9. Erst dann wird der Modellkontext gebaut.

Das Modell kann nichts davon überschreiben. Es bekommt nur das Ergebnis als Anweisung.

### 5.4 AgeGuard (§3.2)

- Pflicht: Alter der Figur ≥ 18 und Alter der eigenen Rolle ≥ 18. Fehlt eins, startet keine Szene.
- Nebenfiguren: Nennt der Szenentext weitere Personen, müssen sie mit Alter ≥ 18 in der Szene eingetragen sein.
- Feste Warnliste (Wörter und Muster, die auf Minderjährige, Schule, Verjüngung oder Rückblenden in die Kindheit hindeuten). Sie wird auf Szenentext, deine Nachricht und die Modellantwort angewendet. Ein Treffer beendet den Erwachsenenmodus sofort und neutral. Lieber einmal zu vorsichtig als einmal zu wenig.
- Die Liste ist bewusst grob. Sie ersetzt nicht die Regel im Prompt, sie ergänzt sie.

### 5.5 Prompt und Verlauf (§12.2)

- Neues Feld `PromptInput.protectedLines` direkt nach den festen Regeln (abgestimmt mit PR #4).
- `AdultContextBuilder` baut daraus einen Block mit festem Budget von **höchstens ca. 400 Token**:
  - Stimme der Figur in intimen Szenen: aus den Eigenschaften (z. B. zurückhaltend, direkt, verspielt, zärtlich) zu 3–5 Sätzen verdichtet, plus optional eigene Worte aus dem Erwachsenenbereich. Keine starre Schablone aus einem Zahlenwert (§5).
  - aktuelle Stufe und Obergrenze, Initiative-Regel
  - harte Grenzen und unerwünschte Themen (nur die Schlüssel, kurz)
  - bestätigte Vorlieben, die zur Szene passen (höchstens 5)
  - Szenenstand: Ort, Stimmung, was bisher geschah, offene Fäden (höchstens ca. 120 Token)
  - höchstens 3 freigegebene Szenenerinnerungen aus `memory_items_intimate`
- **Verlaufsfilter**: Nachrichten mit Stufe größer NORMAL gehen nur in den Prompt, wenn gerade ein Szenenrahmen aktiv ist **und** sie zu dieser Szene gehören. Sonst werden sie ausgelassen. Das löst L7.
- Ohne aktive Szene ist `protectedLines` leer. Damit ist sicher, dass im normalen Chat keine 18+-Daten im Prompt stehen.

### 5.6 Datenmodell, Migration v9 (§10)

Angepasst an das, was es schon gibt. Statt 6 neuer Tabellen **3 neue Tabellen**, dazu werden zwei vorhandene genutzt:

| Tabelle | Inhalt | Statt im Auftrag |
|---|---|---|
| `character_adult_settings` (1:1 zur Figur) | eingeschaltet (Standard aus), Obergrenze, Initiative (aus/selten/manchmal/oft und was sie darf: flirten, Romantik vorschlagen, Szene vorschlagen), Szenenstil (Dialog/Beschreibung, Perspektive, Tempo, Länge), eigene Worte für den Ausdruck, Lernen an/aus, welche Arten automatisch übernommen werden dürfen, Standard für „Szene merken“ | 10.1 |
| `character_adult_items` | **Vorlieben und Grenzen in einer Tabelle**: Art (`LIKE`, `DISLIKE`, `UNWANTED`, `HARD_LIMIT`, `ALLOWED`), Schlüssel, Text, Bereich (immer / nur in bestimmten Situationen), Status (`ACTIVE`, `PROPOSED`, `REJECTED`, `REVOKED`), Herkunft (`MANUAL`, `USER_CONFIRMED`, `LEARNED_AUTO`, `SCENE_TEMP`), Sicherheit, Anzahl Belege, Zeitstempel. **Datenbankregel:** `HARD_LIMIT` und `UNWANTED` dürfen nur Herkunft `MANUAL` oder `USER_CONFIRMED` haben. So kann Lernen eine Grenze technisch nicht anlegen oder lockern. | 10.2 + 10.3 |
| `adult_scenes` | Szene, Figur, Gespräch, Status (aktiv/pausiert/beendet), letzte Stufe, Obergrenze der Szene, Ort/Zeit, Teilnehmer mit Alter, Stand und offene Fäden (kurz), Beginn/Ende, Speicherfreigabe | 10.4 |
| vorhandene `memory_items_intimate` | Szenenerinnerungen (`memory_type = SCENE/EPISODE`), mit Verweis auf die Szene | 10.5 (keine zweite Tabelle) |
| keine Tabelle | Zustimmung lebt nur im Speicher (E7) | 10.6 |
| vorhandene `messages` | Spalte `intimacy` bekommt `EROTIC_ADULT` erlaubt | – |

Alle neuen Tabellen mit `character_id … ON DELETE CASCADE`. Bestehende Figuren bekommen **keine** Zeile: Ohne Zeile gilt „Erwachsenenbereich aus“. Allgemeine Vorlieben werden **nicht** kopiert (§10.7).

**Migration und Rückweg:**
- v9 baut auf v7 (Charaktereditor) und v8 (Beziehungssystem) auf. Ich fange erst an, wenn beide gemergt sind.
- Die Änderung an `messages` braucht in SQLite einen Tabellen-Neuaufbau (CHECK lässt sich nicht ändern). Das läuft in einer Transaktion, mit Test an echten v8-Daten (gleiches Verfahren wie bei v6).
- Vor der Migration legt die App automatisch eine verschlüsselte Kopie der Datenbank an. Rückweg: Die alte App kann eine neuere Datenbank nicht öffnen (sie lehnt das bewusst ab). Deshalb ist der Rückweg „alte App + Kopie vor v9 einspielen“. Das wird in Phase B als Knopf in „Datenschutz“ geplant.

### 5.7 Präferenzlernen (§8.3)

- Läuft nur in einer aktiven Szene, nur wenn Lernen für die Figur an ist, nach der Antwort im Hintergrund (wie das Tagebuch).
- Quellen: feste Muster („mag ich“, „lieber nicht“, „mehr davon“, ein Stopp kurz nach einem Thema) und optional ein Modellvorschlag. Ein Modellvorschlag zählt nur mit **wörtlichem Beleg** aus deiner Nachricht.
- Eine einzelne Aussage wird nur **Vorschlag** (`PROPOSED`, sichtbar in der Liste, nicht im Prompt).
- Automatisch aktiv wird eine Vorliebe nur, wenn (a) diese Art in den Einstellungen für automatische Übernahme freigegeben ist und (b) es mindestens zwei Belege in zwei verschiedenen Szenen gibt oder du es ausdrücklich allgemein sagst („generell“, „immer“).
- Signale in Richtung „weniger“ oder „nicht“ werden höchstens Vorschlag für eine unerwünschte Sache. Harte Grenzen ändert nur die Einstellungsseite.
- Jede Vorliebe zeigt Herkunft und Datum und lässt sich korrigieren, zurücknehmen oder löschen. Zurücknehmen nimmt sie sofort aus dem Prompt.
- Gelernte Vorlieben gehören zur **Figur** und gehen nie in das allgemeine Nutzerprofil oder an andere Figuren.

### 5.8 Eigeninitiative (§7)

- Einstellung je Figur: aus / selten / manchmal / oft, und was sie darf (flirten, Romantik vorschlagen, Szene vorschlagen).
- Die App gibt die Initiative-Anweisung nur, wenn Policy und Häufigkeit es erlauben (z. B. höchstens einmal pro Gespräch bei „selten“). Nach einem Nein oder Stopp: in dieser Sitzung keine neuen Vorschläge mehr, bis du sie wieder erlaubst (wie heute).
- Ein Vorschlag der Figur ist nie deine Zustimmung. Er öffnet höchstens den Knopf „Szene starten“.

### 5.9 Oberfläche (§4.1, §13)

Seite 7 „Geschützt (18+)“ im Editor aus PR #4, mit aufklappbaren Bereichen: Aktivierung · Intensität · Ausdruck · Vorlieben · Abneigungen und Grenzen · Initiative · Szenenstil · Lernen und Erinnerungen · Testdialog. Im Chat: Die Nähe-Leiste zeigt die aktuelle Stufe, „Szene starten“, Pause und Stopp sind in einer intimen Szene **immer** sichtbar. Nach Szenenende: „Szene merken?“ und „Aus dem Verlauf löschen?“. Alles zeigt deutlich: Einschalten heißt nur „Funktion verfügbar“, nicht Zustimmung.

---

## 6. Risiken

| Nr. | Risiko | Wahrscheinlichkeit | Gegenmaßnahme |
|---|---|---|---|
| R1 | Ein 4B-Modell unterscheidet Figuren in intimen Szenen nicht gut genug (§5.1) | mittel | Verdichteter Ausdrucksblock statt langer Listen; Test mit 6 Profilen auf dem OPPO; als Ausweg größeres Modell über llama.cpp (noch nicht gemessen) |
| R2 | Wortlisten (Grenzen, Alter) sind grob: Fehlalarme oder übersehene Umschreibungen | hoch | Lieber zu vorsichtig; Liste erweiterbar; Prompt-Regel zusätzlich; Fehlalarme beenden nur die Szene, nichts geht verloren |
| R3 | Lernen übernimmt Falsches | mittel | Zwei Belege in zwei Szenen, wörtlicher Beleg, Freigabe je Art, Grenzen technisch gesperrt |
| R4 | Prompt zu lang bei 4096 Token: langsamer, vergisst Anfang | mittel | festes Budget ca. 400 Token, Verlaufsfilter, Messung in Phase D |
| R5 | Drei Threads ändern gleichzeitig `PromptBuilder`, `ChatViewModel`, `Schema.kt` | hoch | Reihenfolge v7 → v8 → v9 abgestimmt; ich baue erst nach Merge von PR #4 und PR #5 an App-Dateien; reine Logik vorher |
| R6 | Neuaufbau der Tabelle `messages` bei Migration v9 | niedrig | Transaktion, Test mit echten Daten, automatische Kopie vorher |
| R7 | Sicherung ohne Passwort enthält intime Daten | mittel | Passwortpflicht (E6) |
| R8 | Entscheidung E1 ändert gewohntes Verhalten (ADR-031) | sicher | Erklärung in der App, ein Tipp pro Szene statt pro Stufe |
| R9 | Gerätetests: Ich sehe keine Texte, du musst die Qualität beurteilen | sicher | Prüfliste mit Ja/Nein-Fragen, Ergebnisse als JSON ohne Inhalte |

---

## 7. Testplan

**Automatisch in der Cloud (JVM, vor jedem Merge):**

| Gruppe | Tests |
|---|---|
| Zustände | Standard aus; unbekannter Wert → NORMAL; `EROTIC_ADULT` korrekt eingeordnet; Modell kann nie hochstufen; Neustart → NORMAL, kein Szenenrahmen |
| Szenenrahmen | ohne Tipp keine Steigerung; innerhalb des Rahmens Steigerung bis Obergrenze, nie darüber; neue Szene → neuer Tipp; „nur nach Rückfrage“-Thema → neuer Tipp; Beziehungsstufe allein schaltet nichts frei |
| Policy | jede der 9 Regeln einzeln blockiert; Reihenfolge stimmt; Figur kann globale Sperre nie lockern |
| Alter | Figur ohne Alter, eigene Rolle ohne Alter, Nebenfigur ohne Alter, Warnliste in Szene/Nachricht/Antwort → kein Start bzw. sofort Ende |
| Stopp/Pause | alle Stoppwörter; Stopp vor Prompt, Gedächtnis und Initiative; Stopp während laufender Generierung bricht ab; nach Stopp keine Initiative |
| Grenzen | harte Grenze in Nachricht → nicht gesendet; in Antwort → ausgeblendet; unerwünscht → umlenken; harte Grenzen überleben Neustart |
| Lernen | Einzelaussage bleibt Vorschlag; nicht freigegebene Art wird nie aktiv; zwei Belege → aktiv; Rücknahme entfernt aus Prompt; Lernen kann keine Grenze anlegen (Datenbankregel) |
| Trennung | Prompt im normalen Chat enthält keine 18+-Daten und keine intimen Nachrichten (Verlaufsfilter); intime Erinnerungen nie in `retrieve`, Tagebuch, Fakten, anderer Figur; Testdialog speichert nichts |
| Löschen | einzelne Szenenerinnerung, ganze Szene, ganze Figur: Datenbank und Suchindex leer; `secure_delete` aktiv |
| Migration | v8 → v9 mit echten Daten: nichts verloren, bestehende Figuren unverändert, Bereich aus |
| Datenschutz | kein Log-Aufruf im Code (statische Prüfung); Export einer Figur ohne 18+-Daten; Sicherung mit 18+-Daten nur mit Passwort |
| Unterscheidbarkeit | 6 Testprofile (zurückhaltend, direkt, verspielt, zärtlich, eigenwillig, spontan) erzeugen unterschiedliche Ausdrucksblöcke; Änderung einer Eigenschaft ändert den Block |

**Auf dem OPPO (Phase D, du misst, ich werte aus, ohne Texte in Berichten):**
- Gleiche Ausgangssituation mit den 6 Testprofilen: Erkennst du die Figuren wieder? (Ja/Nein je Profil)
- Lange Szene (30+ Wechsel): bleibt sie stimmig? Hält sie die Obergrenze?
- Ablehnung und Umlenken durch die Figur, Stopp und Pause mitten in der Antwort
- Flugmodus, Neustart, Prozessabbruch, App im Hintergrund
- Zeit bis zum ersten Wort, Token/s, RAM, Temperatur mit und ohne 18+-Block
- Speichern, Ansehen, Löschen von Szenenerinnerungen

---

## 8. Priorisierte Umsetzungsreihenfolge (nach Freigabe)

| Schritt | Inhalt | Voraussetzung | Größe |
|---|---|---|---|
| B | Technischer Entwurf: genaue Schlüssel, Tabellen, Texte im Prompt, Oberflächenskizze | deine Antworten zu E1–E3 | klein |
| C1 | Reine Logik: `EROTIC_ADULT`, `AdultPolicy`, Szenenrahmen, `AgeGuard`, `BoundaryChecker`, mit Tests | keine (eigener Branch, berührt keine App-Dateien) | mittel |
| C2 | Migration v9, `AdultStore`, automatische Kopie vor Migration | v7 und v8 gemergt | mittel |
| C3 | Prompt: `protectedLines`, `AdultContextBuilder`, Verlaufsfilter | PR #4 gemergt | mittel |
| C4 | Chat: Szenenrahmen statt automatischem Hochstufen, Nähe-Leiste, Szenenende-Fragen | C1–C3 | mittel |
| C5 | Erwachsenenbereich im Editor (Seite 7) | Editor-Seiten aus PR #4 | groß |
| C6 | Szenenerinnerungen mit Freigabe, Ansicht, Löschen | C2 | mittel |
| C7 | Präferenzlernen | C2, C5 | mittel |
| C8 | Testdialog (Vorschau aus PR #4 mitbenutzen) | Vorschau in PR #4 | klein |
| C9 | Sicherung mit Passwortpflicht, Doku, ADR | – | klein |
| D | Gerätetests auf dem OPPO | APK aus C1–C8 | – |
| E | Abschlussbericht | D | klein |

C1 kann sofort nach Freigabe starten, weil es nur das Modul `:relationship:consent` betrifft und den anderen Threads nicht in die Quere kommt.

---

## 9. Was das Modell leisten muss und was die App absichert (Master §20.3)

| Anforderung | Modell | App |
|---|---|---|
| Stopp, Pause, Nein | – | **App** (vor dem Modell, Knopf bricht ab) |
| Altersregel | Prompt-Regel | **App** (AgeGuard, Pflichtfelder) |
| Obergrenze, keine Eskalation ohne Zustimmung | Prompt-Regel | **App** (Policy, `clamp`) |
| Harte Grenzen, ausgeschlossene Themen | Prompt-Regel | **App** (Prüfung vor und nach dem Modell) |
| Trennung der Erinnerungen | – | **App** (Tabellen, Verlaufsfilter) |
| Persönlichkeit im Ausdruck, Stimmigkeit langer Szenen, natürliche Ablehnung durch die Figur | **Modell** | App liefert nur den verdichteten Kontext |
| Qualität des Deutsch | **Modell** | – |

Was beim Modell offen bleibt: Unterscheidbarkeit der Figuren und Stimmigkeit langer Szenen sind nicht gemessen (R1). Das entscheidet Phase D.
