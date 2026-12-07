package fi.vladi.valvontapoytakirja

internal const val TRIAL_DURATION_MS = 7L * 24 * 60 * 60 * 1000
internal const val CHECKPOINT_MS = 60_000L

internal data class TrialTime(val wall: Long, val elapsed: Long, val boot: Int)

internal data class TrialRecord(
    val started: Long,
    val elapsedAtStart: Long,
    val bootAtStart: Int,
    val checkpoint: Long,
    val checkpointBoot: Int,
    val checkpointElapsed: Long,
    val dismissed: Boolean = false
) {
    fun effectiveTime(now: TrialTime): Long {
        if (started <= 0L || checkpoint < started || elapsedAtStart < 0L ||
            checkpointElapsed < 0L || now.wall < checkpoint - CHECKPOINT_MS && now.boot != checkpointBoot) {
            // No trusted clock offline after a reboot with substantial rollback.
            return Long.MAX_VALUE
        }
        fun wallFromElapsed(boot: Int, elapsed: Long, wall: Long): Long =
            if (boot >= 0 && now.boot == boot && now.elapsed >= elapsed)
                wall + (now.elapsed - elapsed).coerceAtMost(TRIAL_DURATION_MS)
            else wall
        return maxOf(now.wall, checkpoint,
            wallFromElapsed(bootAtStart, elapsedAtStart, started),
            wallFromElapsed(checkpointBoot, checkpointElapsed, checkpoint))
    }

    fun remaining(now: TrialTime): Long {
        val effectiveTime = effectiveTime(now)
        return if (effectiveTime == Long.MAX_VALUE) 0 else
            (TRIAL_DURATION_MS - (effectiveTime - started)).coerceAtLeast(0L)
    }

    companion object {
        fun start(now: TrialTime) =
            TrialRecord(now.wall, now.elapsed, now.boot, now.wall, now.boot, now.elapsed)
    }
}

internal data class TrialStatus(val started: Boolean = false, val remainingMillis: Long = 0, val dismissed: Boolean = false) {
    val active: Boolean get() = remainingMillis > 0
    val needsOffer: Boolean get() = started && !active && !dismissed
    val daysRemaining: Int get() = ((remainingMillis + 86_399_999L) / 86_400_000L).toInt()
}
