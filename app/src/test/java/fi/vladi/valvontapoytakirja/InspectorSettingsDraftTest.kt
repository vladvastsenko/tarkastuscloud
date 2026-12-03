package fi.vladi.valvontapoytakirja

import fi.vladi.valvontapoytakirja.model.AppSettings
import fi.vladi.valvontapoytakirja.model.SignaturePoint
import fi.vladi.valvontapoytakirja.model.SignatureStroke
import org.junit.Assert.assertEquals
import org.junit.Test

class InspectorSettingsDraftTest {
    private val saved = AppSettings(
        inspectorName = "Original", inspectorCertificateNumber = "123",
        inspectorPhone = "555", inspectorEmail = "original@example.com",
        signatureImagePath = "/settings/signature_original.png",
        headerText = "Original header", footerText = "Original footer", logoPath = "/settings/logo_original.png"
    )

    @Test fun editingDraftDoesNotMutateSavedSettings() {
        val draft = saved.copy(inspectorName = "", signatureImagePath = "", headerText = "", footerText = "")
        assertEquals("", draft.inspectorName)
        assertEquals("Original", saved.inspectorName)
        assertEquals("Original header", saved.headerText)
        assertEquals("Original footer", saved.footerText)
        assertEquals("/settings/signature_original.png", saved.signatureImagePath)
    }

    @Test fun explicitSaveAppliesInspectorFieldsHeadersAndLogo() {
        val strokes = listOf(SignatureStroke(listOf(SignaturePoint(0.5f, 0.5f))))
        val draft = saved.copy(inspectorName = "New", inspectorCertificateNumber = "456",
            inspectorPhone = "777", inspectorEmail = "new@example.com",
            signatureImagePath = "", signatureStrokes = strokes,
            headerText = "new header", footerText = "new footer", logoPath = "/settings/logo_new.png")
        assertEquals(draft, saved.withInspectorDetailsFrom(draft))
    }

    @Test fun replacingOrRemovingLogoRequiresExplicitCommit() {
        val replacement = saved.copy(logoPath = "/settings/logo_new.png")
        val removal = saved.copy(logoPath = "")
        assertEquals("/settings/logo_original.png", saved.logoPath)
        assertEquals("/settings/logo_new.png", saved.withInspectorDetailsFrom(replacement).logoPath)
        assertEquals("", saved.withInspectorDetailsFrom(removal).logoPath)
    }

    @Test fun replacingImageRequiresExplicitCommit() {
        val draft = saved.copy(signatureImagePath = "/settings/signature_new.png")
        assertEquals("/settings/signature_original.png", saved.signatureImagePath)
        assertEquals("/settings/signature_new.png", saved.withInspectorDetailsFrom(draft).signatureImagePath)
    }
}
