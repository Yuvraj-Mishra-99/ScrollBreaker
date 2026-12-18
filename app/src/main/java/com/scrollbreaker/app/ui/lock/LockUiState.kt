package com.scrollbreaker.app.ui.lock

/** Everything the lock overlay renders. The countdown comes straight from Room. */
data class LockUiState(
    val remainingMillis: Long = 0L,
    val totalMillis: Long = 1L,
    val nudge: String = "",
)

/** Nudges rotate every 30 seconds so a long cooldown never feels static. */
object LockNudges {
    private val lines = listOf(
        "The feed will survive without you for fifteen minutes.",
        "You opened this app to do something. Do that instead.",
        "Your thumbs are not the main character.",
        "Nobody's highlight reel is real. Take a walk.",
        "The next Reel is the same Reel.",
        "You've already seen the good part.",
        "Attention is the only currency you can't earn back.",
        "Close the loop. Open a window.",
        "Nothing new is waiting down there.",
        "Touch grass. It's still free.",
    )

    fun forTimestamp(nowMillis: Long): String {
        val index = ((nowMillis / 30_000L) % lines.size).toInt()
        return lines[(index % lines.size + lines.size) % lines.size]
    }
}
