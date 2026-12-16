package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.migration.CloudDirectoryTransfer as Transfer
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CloudDirectoryTransferTest {
    private val source = requireNotNull(javaClass.getResourceAsStream("/cloud-directory/records-v1.json")).use { it.readBytes() }
    private val clientId = "0bc43050-55a4-4d90-8734-200000000001"
    private val inspectorId = "1ac43050-55a4-4d90-8734-200000000001"

    private fun native() = Json.parseToJsonElement(source.decodeToString()).jsonObject.let { document ->
        fun files(key: String, map: (JsonObject) -> JsonObject) = document.getValue(key).jsonArray.map {
            val row = it.jsonObject
            Transfer.SourceFile(row.getValue("id").jsonPrimitive.content + ".json", map(row).toString().encodeToByteArray())
        }
        Transfer.NativeFiles(files("inspectors") {
            JsonObject(it + ("signatureImagePath" to JsonPrimitive("/private/synthetic-signature.png")) +
                ("signatureStrokes" to buildJsonArray {
                    addJsonObject { putJsonArray("points") { addJsonObject { put("x", 0.125); put("y", 0.42) } } }
                }))
        }, files("clients") { it }, files("sites") {
            JsonObject((it - "clientId") + ("customerId" to it.getValue("clientId")))
        })
    }

    private fun decode(bytes: ByteArray, app: String = Transfer.APPLICATION, schema: Int = 1, attachments: Int = 0) =
        Transfer.decodeAuthenticatedRecords(bytes, app, schema, attachments)

    @Test fun exactIosBytesAndDeterministicKotlinOutputMapTheSameRecords() {
        val expected = decode(source)
        val native = native()
        val reordered = native.copy(sites = native.sites.reversed())
        val first = Transfer.encodeNativeFiles(native)
        val second = Transfer.encodeNativeFiles(reordered)
        assertArrayEquals(first, second)
        assertEquals(expected, decode(first))
        assertEquals("000123", expected.inspectors.single().certificateNumber)
        assertEquals("Ääni Test", expected.inspectors.single().name)
        assertEquals("00100", expected.clients.single().postalCode)
        assertEquals("Łukasz", expected.clients.single().contactPerson)
        assertEquals(listOf(clientId, clientId), expected.sites.map { it.customerId })
        assertEquals(listOf("Kerros", "Huone"), expected.sites.first().fieldDefinitions.map { it.label })
        assertTrue(expected.inspectors.single().signatureStrokes.isEmpty())
        assertFalse(first.decodeToString().contains("signature"))
        assertFalse(first.decodeToString().contains("/private"))
        System.getenv("CLOUD_DIRECTORY_CONFORMANCE_IN")?.let { path ->
            val swiftBytes = File(path).readBytes()
            assertFalse("Expected bytes emitted by Swift, not a duplicate of the checked-in fixture", source.contentEquals(swiftBytes))
            assertEquals("Swift native encoder and Kotlin validator must agree on every field", expected, decode(swiftBytes))
        }
        // Test-only output: the paired Swift CLI consumes these exact bytes in CI.
        System.getenv("CLOUD_DIRECTORY_CONFORMANCE_OUT")?.let { File(it).writeBytes(first) }
    }

    @Test fun nativeRecordsCannotInventOrMisattributeUuid() {
        val native = native()
        val inspector = native.inspectors.single()
        fun with(file: Transfer.SourceFile) = native.copy(inspectors = listOf(file))
        val parent = inspector.copy(basename = "../" + inspector.basename)
        fails(Transfer.Reason.INVALID_FILENAME) { Transfer.encodeNativeFiles(with(parent)) }
        val mismatch = inspector.copy(basename = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa.json")
        fails(Transfer.Reason.INVALID_FILENAME) { Transfer.encodeNativeFiles(with(mismatch)) }
        val upper = inspector.copy(basename = inspector.basename.uppercase().removeSuffix(".JSON") + ".json")
        fails(Transfer.Reason.INVALID_FILENAME) { Transfer.encodeNativeFiles(with(upper)) }
        val raw = Json.parseToJsonElement(inspector.bytes.decodeToString()).jsonObject
        val missing = inspector.copy(bytes = JsonObject(raw - "id").toString().encodeToByteArray())
        fails(Transfer.Reason.INVALID_ID) { Transfer.encodeNativeFiles(with(missing)) }
        val missingDefinition = native.sites.first().let { file ->
            val site = Json.parseToJsonElement(file.bytes.decodeToString()).jsonObject
            val definitions = buildJsonArray { addJsonObject { put("label", "Missing id") } }
            file.copy(bytes = JsonObject(site + ("fieldDefinitions" to definitions)).toString().encodeToByteArray())
        }
        fails(Transfer.Reason.INVALID_ID) { Transfer.encodeNativeFiles(native.copy(sites = listOf(missingDefinition))) }
        fails(Transfer.Reason.MISSING_CLIENT) { Transfer.encodeNativeFiles(native.copy(clients = emptyList())) }
        val explicitUpper = inspector.copy(basename = upper.basename, bytes =
            JsonObject(raw + ("id" to JsonPrimitive(inspectorId.uppercase()))).toString().encodeToByteArray())
        assertEquals(inspectorId, decode(Transfer.encodeNativeFiles(with(explicitUpper))).inspectors.single().id)
        fails(Transfer.Reason.DUPLICATE_ID) {
            Transfer.encodeNativeFiles(native.copy(inspectors = listOf(inspector, explicitUpper)))
        }
    }

    @Test fun rejectsUnknownWrongEnvelopeDuplicateOrIllTypedPortableRecords() {
        fun replaced(a: String, b: String) = source.decodeToString().replace(a, b).encodeToByteArray()
        fails(Transfer.Reason.WRONG_APPLICATION) { decode(source, app = "tarkastus.pro") }
        fails(Transfer.Reason.UNSUPPORTED_SCHEMA) { decode(source, schema = 2) }
        fails(Transfer.Reason.UNSUPPORTED_ATTACHMENT) { decode(source, attachments = 1) }
        fails(Transfer.Reason.WRONG_APPLICATION) { decode(replaced("tarkastus.cloud", "tarkastus.pro")) }
        fails(Transfer.Reason.INVALID_JSON) { decode(replaced("\"schemaVersion\": 1", "\"schemaVersion\": 1.0")) }
        fails(Transfer.Reason.INVALID_JSON) {
            decode(replaced("\"application\": \"tarkastus.cloud\"", "\"application\": \"tarkastus.cloud\",\"applic\\u0061tion\": \"tarkastus.cloud\""))
        }
        fails(Transfer.Reason.INVALID_JSON) { decode(byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + source) }
        fails(Transfer.Reason.INVALID_JSON) { decode(source + "{}".encodeToByteArray()) }
        fails(Transfer.Reason.INVALID_SHAPE) { decode(replaced("\"phone\":\"\"", "\"phone\":null")) }
        fails(Transfer.Reason.INVALID_SHAPE) {
            decode(replaced("\"name\":\"Ääni Test\"", "\"name\":\"Ääni Test\",\"signatureImagePath\":\"synthetic.png\""))
        }
        fails(Transfer.Reason.MISSING_CLIENT) {
            decode(replaced("\"clientId\":\"$clientId\"", "\"clientId\":\"0ec43050-55a4-4d90-8734-200000000001\""))
        }
        fails(Transfer.Reason.DUPLICATE_ID) {
            decode(replaced("2dc43050-55a4-4d90-8734-200000000002", "2DC43050-55A4-4D90-8734-200000000001"))
        }
        fails(Transfer.Reason.DUPLICATE_ID) {
            decode(replaced("3ec43050-55a4-4d90-8734-200000000002", "3ec43050-55a4-4d90-8734-200000000001"))
        }
        fails(Transfer.Reason.INVALID_JSON) { decode(replaced("Ääni Test", "\\uD800")) }
        fails(Transfer.Reason.LIMIT_EXCEEDED) { decode(replaced("Ääni Test", "ä".repeat(2049))) }
        fails(Transfer.Reason.LIMIT_EXCEEDED) { decode(ByteArray(Transfer.MAX_RECORD_BYTES + 1)) }
        assertTrue(decode(replaced(",\"fieldDefinitions\":[]", "")).sites.last().fieldDefinitions.isEmpty())
    }

    private fun fails(why: Transfer.Reason, block: () -> Unit) {
        try {
            block()
            fail("Expected $why")
        } catch (error: Transfer.Error) {
            assertEquals(why, error.reason)
        }
    }
}
