# VERA – lokale virtuelle KI-Begleiterin (Android)

VERA ist eine geplante Android-App für das OPPO Find X9 Ultra: eine fiktive, eindeutig erwachsene KI-Begleiterin mit 3D-Avatar, Persönlichkeit, Langzeitgedächtnis und Sprachinteraktion – **vollständig lokal und offline**, ohne externe KI-APIs, ohne Token-Kosten, ohne Telemetrie.

## Status

**Phase 1 – Machbarkeit und Architektur: Bericht liegt vor, wartet auf Freigabe für Phase 2.**
Es gibt noch keinen App-Code. Es wurden noch keine Messungen auf dem Zielgerät durchgeführt.

→ Einstieg: [`docs/PHASE1_REPORT.md`](docs/PHASE1_REPORT.md)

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
| [PERFORMANCE_REPORT.md](PERFORMANCE_REPORT.md) | Hardware-Profil, Benchmark-Plan (noch keine Werte) |
| [TEST_REPORT.md](TEST_REPORT.md) | Testergebnisse (noch keine) |
| [docs/LICENSES.md](docs/LICENSES.md) | Lizenzprüfung |
| [schemas/](schemas/) | Versionierte JSON-Schemata |
| [docs/VERA_Master_Entwicklungsauftrag.md](docs/VERA_Master_Entwicklungsauftrag.md) | Auftrag (maßgebliche Fassung) |
