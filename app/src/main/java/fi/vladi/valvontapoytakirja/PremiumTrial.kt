package fi.vladi.valvontapoytakirja

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

/** One trial per installation. This is not a paid entitlement or a Firebase identity.
 * The state lives outside filesDir (ZIP and Drive contents), and Android backup is disabled. */
internal class PremiumTrial(context: Context, private val now: () -> TrialTime = installationClock(context)) {
    private val prefs = context.applicationContext.getSharedPreferences("cloud_installation_trial", Context.MODE_PRIVATE)
    private var record = load()
    var status by mutableStateOf(snapshot())
        private set

    private fun load(): TrialRecord? {
        if (!prefs.contains("started")) return null
        return runCatching {
            TrialRecord(prefs.getLong("started", 0), prefs.getLong("elapsed_at_start", -1),
                prefs.getInt("boot_at_start", -1), prefs.getLong("checkpoint", 0),
                prefs.getInt("checkpoint_boot", -1), prefs.getLong("checkpoint_elapsed", -1),
                prefs.getBoolean("dismissed", false))
        }.getOrElse { TrialRecord(0, -1, -1, 0, -1, -1) }
    }

    private fun persist(value: TrialRecord): Boolean {
        val stored = prefs.edit().putLong("started", value.started).putLong("elapsed_at_start", value.elapsedAtStart)
            .putInt("boot_at_start", value.bootAtStart).putLong("checkpoint", value.checkpoint)
            .putInt("checkpoint_boot", value.checkpointBoot).putLong("checkpoint_elapsed", value.checkpointElapsed)
            .putBoolean("dismissed", value.dismissed).commit()
        if (stored) record = value
        return stored
    }

    private fun snapshot(time: TrialTime = now()): TrialStatus =
        record?.let { TrialStatus(true, it.remaining(time), it.dismissed) } ?: TrialStatus()

    fun activeNow(): Boolean = snapshot().active

    fun proposedCloudEnd(): Long? {
        val time = now()
        val remaining = snapshot(time).remainingMillis
        return if (remaining > 0) time.wall + remaining else null
    }

    fun start(): Boolean {
        if (record != null) return false
        val time = now()
        if (time.wall <= 0 || !persist(TrialRecord.start(time))) return false
        status = snapshot(time)
        return status.active
    }

    fun refresh() {
        val time = now()
        record?.let {
            val effective = it.effectiveTime(time)
            if (effective != Long.MAX_VALUE && effective - it.checkpoint >= CHECKPOINT_MS && it.remaining(time) > 0)
                persist(it.copy(checkpoint = effective, checkpointBoot = time.boot, checkpointElapsed = time.elapsed))
            else if (it.remaining(time) == 0L && it.checkpoint < it.started + TRIAL_DURATION_MS) {
                val expired = it.copy(checkpoint = it.started + TRIAL_DURATION_MS, checkpointBoot = time.boot, checkpointElapsed = time.elapsed)
                if (!persist(expired)) record = expired
            }
        }
        val fresh = snapshot(time)
        // Do not recompose on every tick; status and rounded days are all the UI displays.
        if (status.active != fresh.active || status.daysRemaining != fresh.daysRemaining || status.needsOffer != fresh.needsOffer) {
            status = fresh
        }
    }

    fun dismissOffer() {
        val current = record ?: return
        val time = now()
        if (current.remaining(time) != 0L) return
        if (!persist(current.copy(dismissed = true, checkpoint = maxOf(current.checkpoint, current.started + TRIAL_DURATION_MS),
                checkpointBoot = time.boot, checkpointElapsed = time.elapsed)))
            record = current.copy(dismissed = true)
        status = snapshot(time)
    }
}

private fun installationClock(context: Context): () -> TrialTime {
    val boot = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1)
    return { TrialTime(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot) }
}

@Composable
internal fun rememberPremiumTrial(): PremiumTrial {
    val context = LocalContext.current.applicationContext
    val trial = remember(context) { PremiumTrial(context) }
    LaunchedEffect(trial) {
        while (true) {
            trial.refresh()
            delay(1_000)
        }
    }
    return trial
}
