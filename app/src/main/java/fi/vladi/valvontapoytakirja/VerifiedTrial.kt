package fi.vladi.valvontapoytakirja

internal data class VerifiedTrial(val uid: String, val verifiedAt: Long, val offlineExpiresAt: Long, val expiresAt: Long) {
    fun permits(uidNow: String?, wallNow: Long): Boolean =
        uidNow == uid && uid.isNotBlank() && expiresAt > wallNow && expiresAt <= offlineExpiresAt &&
            verifiedAt > 0L && offlineExpiresAt > verifiedAt && offlineExpiresAt - verifiedAt <= TRIAL_DURATION_MS
}

internal fun readVerifiedTrial(uid: String, data: Map<*, *>?, wallNow: Long): VerifiedTrial? {
    val row = data ?: return null
    if (row["uid"] != uid || row["source"] != "trial" || row["state"] != "TRIAL" || row["eligible"] != true) return null
    val verifiedAt = (row["verifiedAt"] as? Number)?.toLong() ?: return null
    val offlineExpiresAt = (row["offlineExpiresAt"] as? Number)?.toLong() ?: return null
    val expiresAt = (row["expiresAt"] as? Number)?.toLong()?.coerceAtMost(verifiedAt + 300_000L) ?: return null
    return VerifiedTrial(uid, verifiedAt, offlineExpiresAt, expiresAt).takeIf { it.permits(uid, wallNow) }
}

internal fun permitsVerifiedTrialLease(trial: VerifiedTrial?, uid: String?, wall: Long, elapsed: Long, deadline: Long): Boolean =
    trial?.permits(uid, wall) == true && elapsed < deadline

internal fun permitsTrialLocalWork(onlineOrHandoff: Boolean, paidLocal: Boolean, localTrial: Boolean, verifiedAccountTrial: Boolean): Boolean =
    onlineOrHandoff || paidLocal || localTrial || verifiedAccountTrial
