package com.jesuslcorominas.teamflowmanager.domain.model

data class Player(
    val id: String,
    val firstName: String,
    val lastName: String,
    val number: Int,
    val positions: List<Position>,
    val teamId: String,
    val isCaptain: Boolean,
    val deleted: Boolean = false,
    /** Name printed on the shirt. Blank for players saved before the field existed. */
    val jerseyName: String = "",
) {
    /**
     * Name to show in the UI.
     *
     * The shirt name when there is one, else the first name. The surname is only used when both
     * are blank, so the label is never empty. This is the single place that decides it: call
     * sites must not format the name themselves.
     */
    val displayName: String
        get() =
            listOf(jerseyName, firstName, lastName)
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
                .trim()
}
