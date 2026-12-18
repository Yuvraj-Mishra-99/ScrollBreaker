package com.scrollbreaker.app.domain.model

/** Quick reasons offered by the "Why did I open Instagram?" prompt. */
enum class IntentReason(val storageKey: String, val label: String) {
    CHECK_DM("check_dm", "Check a DM"),
    POST_SOMETHING("post_something", "Post something"),
    JUST_BORED("just_bored", "Just bored");

    companion object {
        fun fromStorageKey(key: String): IntentReason? =
            entries.firstOrNull { it.storageKey == key }
    }
}

/** Today's logged intent counts, derived from Room. */
data class IntentDaySummary(
    val total: Int = 0,
    val counts: Map<IntentReason, Int> = emptyMap(),
) {
    fun count(reason: IntentReason): Int = counts[reason] ?: 0

    /** Highest count first, then a stable enum order for ties. */
    fun ranked(): List<Pair<IntentReason, Int>> =
        IntentReason.entries
            .map { it to count(it) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<IntentReason, Int>> { it.second }.thenBy { it.first.ordinal })
}
