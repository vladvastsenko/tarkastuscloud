package fi.vladi.valvontapoytakirja

internal const val VALIDATED_HANDOFF_GRACE_MS = 15_000L

internal class ValidatedWorkConnection {
    private var wasValidated = false
    private var disconnectedAt: Long? = null

    fun permits(validated: Boolean, elapsedNow: Long): Boolean {
        if (validated) {
            wasValidated = true
            disconnectedAt = null
            return true
        }
        if (wasValidated) {
            wasValidated = false
            disconnectedAt = elapsedNow
        }
        return graceRemaining(elapsedNow) != null
    }

    fun graceRemaining(elapsedNow: Long): Long? = disconnectedAt?.let { lost ->
        (VALIDATED_HANDOFF_GRACE_MS - (elapsedNow - lost))
            .takeIf { elapsedNow >= lost && it > 0L }
    }

    fun reset() {
        wasValidated = false
        disconnectedAt = null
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
