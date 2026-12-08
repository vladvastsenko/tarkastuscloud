package fi.vladi.valvontapoytakirja.cloud

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class CommonPdfExchangeTest {
    @Test fun manuallyAddedAndLegacyPdfFoldersRemainVisible() {
        assertTrue(isSharedPdf("Site report.pdf", null))
        assertTrue(isSharedPdf("report", SHARED_PDF_TYPE))
        assertFalse(isSharedPdf("Private backup.zip", "application/zip"))
        assertFalse(isSharedPdf(".suite-in-progress.part.pdf", SHARED_PDF_TYPE))
        assertFalse(isSharedPdf("tarkastus-pdf-upload-stale.pdf", SHARED_PDF_TYPE))
        assertFalse(isSharedPdf("unfinished.part", SHARED_PDF_TYPE))
        assertTrue(showSharedPdfFolder("Site 42"))
        assertTrue(showSharedPdfFolder("TarkastusPro_PDF"))
        assertTrue(showSharedPdfFolder("Tarkastus_PDF"))
        assertTrue(showSharedPdfFolder("_Café SA — Tower_sync", underCommonRoot = true))
        assertFalse(showSharedPdfFolder("TarkastusCloud_Sync"))
        assertFalse(showSharedPdfFolder("TarkastusSite_Workspace"))
        assertFalse(showSharedPdfFolder("Private backups"))
    }

    @Test fun sharedPdfCopyOnlyAcceptsAndroidLocalDocumentProviders() {
        assertTrue(isLocalPdfCopyAuthority("com.android.externalstorage.documents"))
        assertTrue(isLocalPdfCopyAuthority("com.android.providers.downloads.documents"))
        assertFalse(isLocalPdfCopyAuthority("com.google.android.apps.docs.storage"))
        assertFalse(isLocalPdfCopyAuthority("third.party.documents"))
        assertFalse(isLocalPdfCopyAuthority(null))
    }

    @Test fun localCopyKeepsPdfBytesAndRefusesNonPdfInput() = runBlocking {
        val pdf = "%PDF-1.7\nSynthetic report\n".toByteArray()
        val out = ByteArrayOutputStream()
        copySharedPdf(pdf.inputStream(), out) {}
        assertArrayEquals(pdf, out.toByteArray())

        val rejected = ByteArrayOutputStream()
        assertTrue(runCatching { copySharedPdf("PK zip".byteInputStream(), rejected) {} }.isFailure)
        assertEquals(0, rejected.size())
    }
}
