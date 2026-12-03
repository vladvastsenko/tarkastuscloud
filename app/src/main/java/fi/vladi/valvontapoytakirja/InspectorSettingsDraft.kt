package fi.vladi.valvontapoytakirja

import fi.vladi.valvontapoytakirja.model.AppSettings

/** Commit inspector details, logo and report headers/footers; preserve unrelated settings. */
internal fun AppSettings.withInspectorDetailsFrom(draft: AppSettings): AppSettings = copy(
    inspectorName = draft.inspectorName,
    inspectorCertificateNumber = draft.inspectorCertificateNumber,
    inspectorPhone = draft.inspectorPhone,
    inspectorEmail = draft.inspectorEmail,
    signatureStrokes = draft.signatureStrokes,
    signatureImagePath = draft.signatureImagePath,
    headerText = draft.headerText,
    footerText = draft.footerText,
    logoPath = draft.logoPath
)
