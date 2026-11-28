package fi.vladi.valvontapoytakirja.cloud

internal enum class SyncDecision { NONE, UPLOAD, DOWNLOAD, CONFLICT }

internal fun syncDecision(local: String?, remote: String?, baseline: String?): SyncDecision = when {
    local == remote -> SyncDecision.NONE
    local == null -> SyncDecision.DOWNLOAD
    remote == null -> SyncDecision.UPLOAD
    local == baseline -> SyncDecision.DOWNLOAD
    remote == baseline -> SyncDecision.UPLOAD
    else -> SyncDecision.CONFLICT
}
