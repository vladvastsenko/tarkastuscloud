package fi.vladi.valvontapoytakirja

import fi.vladi.valvontapoytakirja.model.AppSettings

/** Commit only inspector fields; unrelated settings may have changed during editing. */
internal fun AppSettings.withInspectorDetailsFrom(draft: AppSettings): AppSettings = copy(
    inspectorName = draft.inspectorName,
    inspectorCertificateNumber = draft.inspectorCertificateNumber,
    inspectorPhone = draft.inspectorPhone,
    inspectorEmail = draft.inspectorEmail,
    signatureStrokes = draft.signatureStrokes,
    signatureImagePath = draft.signatureImagePath
)
