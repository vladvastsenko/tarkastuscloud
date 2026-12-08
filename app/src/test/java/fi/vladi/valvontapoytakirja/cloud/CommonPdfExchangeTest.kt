package fi.vladi.valvontapoytakirja.cloud

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

class CommonPdfExchangeTest {
    private val pdf = "%PDF-1.7\nsynthetic Site report\n".toByteArray()

    @Test fun nonemptyParentKeepsForeignPdfAndPublishesOnlyIntoCommonChild() = runBlocking {
        val root = mutableListOf(SharedPdfChild("foreign-id", "Site report.pdf", false),
            SharedPdfChild("legacy", "TarkastusPro_PDF", true),
            SharedPdfChild("oldData", "TarkastusCloud_Sync", true))
        assertTrue(isSharedPdf(root[0].name, null))
        assertTrue(showSharedPdfFolder(root[1].name, true))
        assertFalse(showSharedPdfFolder(root[2].name, true))
        assertTrue(showSharedPdfFolder("Tarkastus_PDF", true))
        val shared = resolveCommonPdfFolder({ root }, {
            assertEquals("Tarkastus_PDF", it)
            root += SharedPdfChild("common", it, true)
            "common"
        }, { root })
        assertEquals("common", shared)
        assertEquals("common", resolveCommonPdfFolder({ root }, { error("Do not recreate") }, { root }))
        val output = ByteArrayOutputStream()
        val destination = publishSharedPdf(publishedPdfName("Site report.pdf", "00000000-001"), setOf("older"),
            pdf.inputStream(), {}, { label ->
                assertEquals("Site report - 00000000-001.pdf", label)
                "new"
            }, { output }, { error("No deletion") })
        assertEquals("new", destination)
        assertArrayEquals(pdf, output.toByteArray())
        assertEquals("foreign-id", root.first().id)
        assertNotEquals(publishedPdfName("Site report.pdf"), publishedPdfName("Site report.pdf"))
    }

    @Test fun existingProviderDocumentIsNeverOpenedOrRemoved() = runBlocking {
        val failure = runCatching {
            publishSharedPdf("new.pdf", setOf("older"), pdf.inputStream(), {}, { "older" },
                { fail("existing PDF must not be opened"); ByteArrayOutputStream() },
                { fail("existing PDF must not be removed") })
        }
        assertTrue(failure.isFailure)
    }

    @Test fun failedUploadRemovesOnlyFreshPartial() = runBlocking {
        val removed = mutableListOf<String>()
        val failure = runCatching {
            publishSharedPdf("new.pdf", setOf("older"), pdf.inputStream(), {}, { "fresh" },
                { object : OutputStream() { override fun write(b: Int) { throw IOException() } } },
                { removed += it })
        }
        assertTrue(failure.exceptionOrNull() is IOException)
        assertEquals(listOf("fresh"), removed)
    }

    @Test fun interruptedPermissionPreventsAnyWriteOrCreate() = runBlocking {
        val failure = runCatching {
            publishSharedPdf("new.pdf", setOf("older"), pdf.inputStream(), { error("Access expired") },
                { fail("must not create"); "fresh" },
                { fail("must not open"); ByteArrayOutputStream() },
                { fail("must not delete") })
        }
        assertTrue(failure.isFailure)
    }
}
