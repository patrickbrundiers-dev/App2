package de.vera.relationship.consent

/**
 * Szenenrahmen (Adult Interaction System 2.0, Phase B §1.2; Entscheidung Patrick 2026-12-09).
 * Lebt nur im Arbeitsspeicher der [ConsentMachine]. Nach Neustart, Szenen-, Figuren- oder Gesprächswechsel ist er weg.
 *
 * @param ceiling höchste Stufe, bis zu der die Figur in dieser Szene selbst steigern darf
 * @param participants alle beteiligten Figuren mit Alter (Figur, eigene Rolle, Nebenfiguren)
 * @param confirmedAskFirst Themen aus „nur nach Rückfrage“, die in dieser Szene schon per Tipp bestätigt wurden
 */
data class SceneEnvelope(
    val sceneId: String,
    val characterId: String,
    val ceiling: IntimacyMode,
    val participants: SceneParticipants,
    val confirmedAskFirst: Set<String> = emptySet(),
    /**
     * Intimes Erleben L7: was der Nutzer nur für diese Szene ausgeschlossen hat („heute bitte kein …“). Nur im Speicher,
     * endet mit der Szene, wird nie zu einer dauerhaften Grenze.
     */
    val sceneLimits: Set<String> = emptySet(),
    val startedAt: Long = 0L,
) {
    init {
        require(ceiling.rank >= IntimacyMode.ROMANTIC.rank) { "Obergrenze muss eine Nähe-Stufe sein" }
    }
}
