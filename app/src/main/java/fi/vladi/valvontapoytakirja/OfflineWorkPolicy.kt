package fi.vladi.valvontapoytakirja

internal const val VALIDATED_HANDOFF_GRACE_MS = 15_000L

internal class ValidatedWorkConnection {
    private var lastValidatedAt: Long? = null

    fun permits(validated: Boolean, elapsedNow: Long): Boolean {
        if (validated) {
            lastValidatedAt = elapsedNow
            return true
        }
        val last = lastValidatedAt ?: return false
        return elapsedNow >= last && elapsedNow - last < VALIDATED_HANDOFF_GRACE_MS
    }
}

internal data class OfflineWorkClock(val wall: Long, val elapsed: Long, val boot: Int)

internal data class OfflineWorkProof(
    val owner: String,
    val expiresAt: Long,
    val checkpointWall: Long,
    val checkpointElapsed: Long,
    val boot: Int
) {
    // Use elapsed time within one boot; after reboot, accept only a non-regressing wall clock.
    fun trustedTime(now: OfflineWorkClock): Long? {
        if (checkpointWall <= 0L || checkpointElapsed < 0L || expiresAt <= 0L || now.elapsed < 0L) return null
        return if (boot >= 0 && boot == now.boot && now.elapsed >= checkpointElapsed)
            maxOf(now.wall, checkpointWall + (now.elapsed - checkpointElapsed).coerceAtMost(expiresAt))
        else now.wall.takeIf { it >= checkpointWall }
    }

    fun permits(account: String?, now: OfflineWorkClock): Boolean =
        account != null && account == owner && (trustedTime(now)?.let { it < expiresAt } == true)
}
