package com.jesuslcorominas.teamflowmanager.domain.model

/** Range of instants in epoch milliseconds. Both limits are inclusive and a null limit is open. */
data class DateRange(
    val startMillis: Long? = null,
    val endMillis: Long? = null,
) {
    val isUnbounded: Boolean
        get() = startMillis == null && endMillis == null

    /** An unknown instant (null) only belongs to the unbounded range. */
    operator fun contains(instantMillis: Long?): Boolean =
        when {
            isUnbounded -> true
            instantMillis == null -> false
            else -> (startMillis == null || instantMillis >= startMillis) && (endMillis == null || instantMillis <= endMillis)
        }

    companion object {
        val ALL = DateRange()
    }
}
