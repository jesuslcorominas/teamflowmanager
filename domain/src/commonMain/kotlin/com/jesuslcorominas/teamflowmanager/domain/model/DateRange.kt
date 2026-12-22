package com.jesuslcorominas.teamflowmanager.domain.model

/** Range of instants in epoch milliseconds, both limits inclusive. Without limits it covers everything. */
data class DateRange(
    val startMillis: Long? = null,
    val endMillis: Long? = null,
) {
    init {
        require((startMillis == null) == (endMillis == null)) { "A range needs both limits or none" }
    }

    val isUnbounded: Boolean
        get() = startMillis == null

    /** An unknown instant (null) only belongs to the unbounded range. */
    operator fun contains(instantMillis: Long?): Boolean =
        when {
            startMillis == null || endMillis == null -> true
            instantMillis == null -> false
            else -> instantMillis in startMillis..endMillis
        }

    companion object {
        val ALL = DateRange()
    }
}
