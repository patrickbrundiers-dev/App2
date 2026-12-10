# VERA – lokale virtuelle KI-Begleiterin (Android)

VERA ist eine Android-App für das OPPO Find X9 Ultra: eine fiktive, eindeutig erwachsene KI-Begleiterin mit Bild-Avatar (3D verworfen, ADR-011), Persönlichkeit, Langzeitgedächtnis und Sprachinteraktion – **vollständig lokal und offline**, ohne externe KI-APIs, ohne Token-Kosten, ohne Telemetrie.

## Status

**Stand 2026-12-10:** Die App ist gebaut und läuft auf dem Zielgerät (Releases `build-N` auf GitHub, automatisch aus `main`).
15 Gradle-Module, 517 Unit-Tests (alle grün). Hauptmodell Gemma 4 E4B über LiteRT-LM, zweite Laufzeit llama.cpp.
Vorhanden u. a.: verschlüsselte Datenbank mit Gedächtnis, Beziehungssystem 2.0, Szenario 1.0, Rollensystem, Charaktereditor, Erwachsenenbereich (18+, je Figur), Stimme.

→ Aktueller Ist-Stand und offene Punkte: [`docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md`](docs/audit/VERA_REPOSITORY_AUDIT_2026-12.md)
→ Änderungen: [`CHANGELOG.md`](CHANGELOG.md) · Historischer Phase-1-Bericht: [`docs/PHASE1_REPORT.md`](docs/PHASE1_REPORT.md)

Einige Konzeptdokumente unten tragen noch den Kopf „Phase 1, nicht implementiert“. Sie beschreiben die ursprüngliche Planung; der Code ist weiter (siehe Audit).

## Dokumente

| Dokument | Inhalt |
|---|---|
| [ARCHITECTURE.md](ARCHITECTURE.md) | Gesamtarchitektur, Module, Ressourcenplanung |
| [TECHNICAL_DECISIONS.md](TECHNICAL_DECISIONS.md) | Architekturentscheidungen (ADR) |
| [docs/PRODUCT_REQUIREMENTS.md](docs/PRODUCT_REQUIREMENTS.md) | Konsolidierte Anforderungen §1–§15, Widersprüche, Prioritäten |
| [CONVERSATION_AND_CHARACTERS.md](CONVERSATION_AND_CHARACTERS.md) | Charaktereditor, Persona, Gesprächsarten, Verzweigung, Mood, Proaktivität |
| [CHARACTER_REASONING.md](CHARACTER_REASONING.md) | Charakterdenken §16: Überzeugungen, Konflikte, Fäden, Ablauf, Machbarkeit |
| [tests/dialogue/](tests/dialogue/) | Dialog-Testsuite A–H (Spezifikation) |
| [AI_ENGINE.md](AI_ENGINE.md) | LLM-Runtime- und Modellvergleich, Schnittstelle, Antwortformat |
| [RELATIONSHIP_ENGINE.md](RELATIONSHIP_ENGINE.md) | Beziehungsmodul, Consent-Zustandsmaschine, Tests |
| [AUDIO_SYSTEM.md](AUDIO_SYSTEM.md) | Offline-STT/TTS, Lip-Sync-Daten |
| [AVATAR_SYSTEM.md](AVATAR_SYSTEM.md) | Avatar (vorerst Bild), Media Studio, Bildgenerierung |
| [DATABASE_SCHEMA.md](DATABASE_SCHEMA.md) | Gedächtnis, SQLite-Schema-Entwurf |
| [PRIVACY_AND_SECURITY.md](PRIVACY_AND_SECURITY.md) | Offline- und Datenschutzkonzept |
| [PERFORMANCE_REPORT.md](PERFORMANCE_REPORT.md) | Hardware-Profil, Benchmark-Plan (Messwerte: docs/VERA_SMARTPHONE_KI_BENCHMARK.md) |
| [TEST_REPORT.md](TEST_REPORT.md) | Testergebnisse (Stand 2026-12-10) |
| [docs/LICENSES.md](docs/LICENSES.md) | Lizenzprüfung |
| [schemas/](schemas/) | Versionierte JSON-Schemata |
| [docs/VERA_Master_Entwicklungsauftrag.md](docs/VERA_Master_Entwicklungsauftrag.md) | Auftrag (maßgebliche Fassung) |
