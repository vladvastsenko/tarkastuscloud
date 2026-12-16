package fi.vladi.tarkastuspoytakirja.migration

import fi.vladi.tarkastuspoytakirja.model.CustomerProfile
import fi.vladi.tarkastuspoytakirja.model.CustomerSite
import fi.vladi.tarkastuspoytakirja.model.InspectorProfile
import fi.vladi.tarkastuspoytakirja.model.SiteFieldDefinition
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.Locale

/** Cloud directory records only. No path opening, app writes, encryption, or provider access. */
object CloudDirectoryTransfer {
    const val APPLICATION = "tarkastus.cloud"
    const val SCHEMA = 1
    const val MAX_RECORD_BYTES = 4 * 1024 * 1024
    private const val MAX_NATIVE_BYTES = 16 * 1024 * 1024
    private const val MAX_RECORDS = 10_000
    private const val MAX_TEXT_BYTES = 4_096
    private val idPattern = Regex("[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}")

    enum class Reason {
        WRONG_APPLICATION, UNSUPPORTED_SCHEMA, UNSUPPORTED_ATTACHMENT, INVALID_JSON,
        INVALID_SHAPE, LIMIT_EXCEEDED, INVALID_ID, INVALID_FILENAME, DUPLICATE_ID, MISSING_CLIENT
    }
    class Error(val reason: Reason) : IllegalArgumentException(reason.name)

    data class SourceFile(val basename: String, val bytes: ByteArray)
    data class NativeFiles(
        val inspectors: List<SourceFile>, val clients: List<SourceFile>, val sites: List<SourceFile>
    )
    data class Directory(
        val inspectors: List<InspectorProfile>, val clients: List<CustomerProfile>, val sites: List<CustomerSite>
    )

    /** Accept raw native record bytes so Kotlin model defaults cannot mint identities.
     * Basenames only: the caller may not pass a filesystem path or a symlink target. */
    fun encodeNativeFiles(input: NativeFiles): ByteArray {
        val count = input.inspectors.size.toLong() + input.clients.size + input.sites.size
        guard(count <= MAX_RECORDS, Reason.LIMIT_EXCEEDED)
        var nativeBytes = 0L
        fun <T> read(files: List<SourceFile>, decode: (JsonObject, String, Boolean) -> T): List<T> = files.map {
            nativeBytes += it.bytes.size
            guard(nativeBytes <= MAX_NATIVE_BYTES && it.bytes.size <= MAX_RECORD_BYTES, Reason.LIMIT_EXCEEDED)
            guard(it.basename.length == 41 && it.basename.endsWith(".json") &&
                idPattern.matches(it.basename.removeSuffix(".json")), Reason.INVALID_FILENAME)
            val row = parse(it.bytes, fractional = true)
            val explicitId = explicitString(row, "id")
            val portable = id(explicitId)
            guard(it.basename == "$explicitId.json", Reason.INVALID_FILENAME)
            decode(row, portable, false)
        }
        val checked = checkedDirectory(
            read(input.inspectors, ::inspector), read(input.clients, ::client), read(input.sites, ::site)
        )
        return encodePortable(checked)
    }

    /** Consume only the records entry from a fully authenticated and verified VLADIXFR envelope. */
    fun decodeAuthenticatedRecords(bytes: ByteArray, application: String, appSchema: Int, attachmentCount: Int): Directory {
        guard(application == APPLICATION, Reason.WRONG_APPLICATION)
        guard(appSchema == SCHEMA, Reason.UNSUPPORTED_SCHEMA)
        guard(attachmentCount == 0, Reason.UNSUPPORTED_ATTACHMENT)
        guard(bytes.size <= MAX_RECORD_BYTES, Reason.LIMIT_EXCEEDED)
        val root = parse(bytes, fractional = false)
        exact(root, setOf("schemaVersion", "application", "inspectors", "clients", "sites"))
        guard(root.text("application", true) == APPLICATION, Reason.WRONG_APPLICATION)
        val rawVersion = root["schemaVersion"] as? JsonPrimitive
        guard(rawVersion != null && !rawVersion.isString && rawVersion.content == "1", Reason.UNSUPPORTED_SCHEMA)
        return checkedDirectory(
            root.rows("inspectors").map { inspector(it, id(explicitString(it, "id")), true) },
            root.rows("clients").map { client(it, id(explicitString(it, "id")), true) },
            root.rows("sites").map { site(it, id(explicitString(it, "id")), true) }
        )
    }

    private fun inspector(row: JsonObject, stableId: String, portable: Boolean): InspectorProfile {
        if (portable) exact(row, setOf("id", "name", "certificateNumber", "phone", "email"))
        return InspectorProfile(stableId, row.text("name", portable), row.text("certificateNumber", portable),
            row.text("phone", portable), row.text("email", portable))
    }

    private fun client(row: JsonObject, stableId: String, portable: Boolean): CustomerProfile {
        if (portable) exact(row, setOf("id", "name", "businessId", "address", "postalCode", "city", "contactPerson", "phone", "email"))
        return CustomerProfile(stableId, row.text("name", portable), row.text("businessId", portable),
            row.text("address", portable), row.text("postalCode", portable), row.text("city", portable),
            row.text("contactPerson", portable), row.text("phone", portable), row.text("email", portable))
    }

    private fun site(row: JsonObject, stableId: String, portable: Boolean): CustomerSite {
        val parentKey = if (portable) "clientId" else "customerId"
        if (portable) exact(row, setOf("id", parentKey, "name", "address"), setOf("fieldDefinitions"))
        val fields = if ("fieldDefinitions" in row) row.rows("fieldDefinitions") else emptyList()
        return CustomerSite(stableId, id(explicitString(row, parentKey)), row.text("name", portable),
            row.text("address", portable), fields.map {
                if (portable) exact(it, setOf("id", "label"))
                SiteFieldDefinition(id(explicitString(it, "id")), it.text("label", portable))
            })
    }

    private fun checkedDirectory(inspectors: List<InspectorProfile>, clients: List<CustomerProfile>,
                                 sites: List<CustomerSite>): Directory {
        var count = inspectors.size.toLong() + clients.size + sites.size
        guard(count <= MAX_RECORDS, Reason.LIMIT_EXCEEDED)
        unique(inspectors.map { it.id })
        val parentIds = unique(clients.map { it.id })
        unique(sites.map { it.id })
        sites.forEach {
            guard(it.customerId in parentIds, Reason.MISSING_CLIENT)
            unique(it.fieldDefinitions.map { field -> field.id })
            count += it.fieldDefinitions.size
            guard(count <= MAX_RECORDS, Reason.LIMIT_EXCEEDED)
        }
        return Directory(inspectors.sortedBy { it.id }, clients.sortedBy { it.id }, sites.sortedBy { it.id })
    }

    private fun unique(ids: List<String>): Set<String> = ids.toSet().also {
        guard(it.size == ids.size, Reason.DUPLICATE_ID)
    }

    /** Stable entity order/preserved field order; JSON object key order is not a wire requirement. */
    private fun encodePortable(directory: Directory): ByteArray = buildJsonObject {
        put("schemaVersion", SCHEMA)
        put("application", APPLICATION)
        putJsonArray("inspectors") { directory.inspectors.forEach { row ->
            addJsonObject {
                put("id", row.id); put("name", row.name); put("certificateNumber", row.certificateNumber)
                put("phone", row.phone); put("email", row.email)
            }
        } }
        putJsonArray("clients") { directory.clients.forEach { row ->
            addJsonObject {
                put("id", row.id); put("name", row.name); put("businessId", row.businessId)
                put("address", row.address); put("postalCode", row.postalCode); put("city", row.city)
                put("contactPerson", row.contactPerson); put("phone", row.phone); put("email", row.email)
            }
        } }
        putJsonArray("sites") { directory.sites.forEach { row ->
            addJsonObject {
                put("id", row.id); put("clientId", row.customerId); put("name", row.name); put("address", row.address)
                putJsonArray("fieldDefinitions") { row.fieldDefinitions.forEach { field ->
                    addJsonObject { put("id", field.id); put("label", field.label) }
                } }
            }
        } }
    }.toString().toByteArray(Charsets.UTF_8).also { guard(it.size <= MAX_RECORD_BYTES, Reason.LIMIT_EXCEEDED) }

    private fun id(value: String): String {
        guard(idPattern.matches(value), Reason.INVALID_ID)
        return value.lowercase(Locale.ROOT)
    }

    private fun explicitString(row: JsonObject, key: String): String {
        val value = row[key] as? JsonPrimitive
        if (value == null || !value.isString) throw Error(Reason.INVALID_ID)
        return value.content
    }

    private fun JsonObject.text(key: String, required: Boolean): String {
        val value = this[key]
        if (value == null && !required) return ""
        if (value !is JsonPrimitive || !value.isString) throw Error(Reason.INVALID_SHAPE)
        val text = value.content
        guard('\u0000' !in text, Reason.INVALID_SHAPE)
        val length = try {
            Charsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                .encode(CharBuffer.wrap(text)).remaining()
        } catch (_: CharacterCodingException) { throw Error(Reason.INVALID_JSON) }
        guard(length <= MAX_TEXT_BYTES, Reason.LIMIT_EXCEEDED)
        return text
    }

    private fun JsonObject.rows(key: String): List<JsonObject> {
        val value = this[key] as? JsonArray ?: throw Error(Reason.INVALID_SHAPE)
        guard(value.size <= MAX_RECORDS, Reason.LIMIT_EXCEEDED)
        return value.map { it as? JsonObject ?: throw Error(Reason.INVALID_SHAPE) }
    }

    private fun exact(row: JsonObject, required: Set<String>, optional: Set<String> = emptySet()) {
        guard(row.keys.containsAll(required) && (required + optional).containsAll(row.keys), Reason.INVALID_SHAPE)
    }

    private fun parse(bytes: ByteArray, fractional: Boolean): JsonObject {
        val text = try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) { throw Error(Reason.INVALID_JSON) }
        guard(!text.startsWith('\uFEFF'), Reason.INVALID_JSON)
        return try {
            StrictKeys(text, fractional).scan()
            Json.parseToJsonElement(text) as? JsonObject ?: throw Error(Reason.INVALID_SHAPE)
        } catch (_: SerializationException) { throw Error(Reason.INVALID_JSON) }
    }

    private fun guard(ok: Boolean, reason: Reason) { if (!ok) throw Error(reason) }

    /** kotlinx.serialization, like Foundation, coalesces duplicate object keys. */
    private class StrictKeys(private val source: String, private val fractional: Boolean) {
        private var cursor = 0
        private val whitespace = " \t\r\n"
        private val number = Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")

        fun scan() { value(0); space(); valid(cursor == source.length) }

        private fun valid(condition: Boolean) { guard(condition, Reason.INVALID_JSON) }
        private fun space() { while (cursor < source.length && source[cursor] in whitespace) cursor++ }
        private fun take(token: Char): Boolean {
            space()
            if (cursor >= source.length || source[cursor] != token) return false
            cursor++
            return true
        }

        private fun string(): IntRange {
            space()
            val start = cursor
            valid(take('"'))
            while (cursor < source.length) {
                val c = source[cursor++]
                if (c == '"') return start until cursor
                valid(c >= ' ')
                if (c == '\\') {
                    valid(cursor < source.length)
                    val escape = source[cursor++]
                    if (escape == 'u') {
                        valid(cursor + 4 <= source.length)
                        repeat(4) { valid(source[cursor++] in "0123456789abcdefABCDEF") }
                    } else valid(escape in "\"\\/bfnrt")
                }
            }
            throw Error(Reason.INVALID_JSON)
        }

        private fun value(depth: Int) {
            space()
            valid(depth <= 16 && cursor < source.length)
            when {
                take('{') -> {
                    if (take('}')) return
                    val keys = hashSetOf<String>()
                    do {
                        val span = string()
                        valid(span.last - span.first < 256)
                        val key = Json.parseToJsonElement(source.substring(span)).jsonPrimitive.content
                        valid(keys.add(key) && take(':'))
                        value(depth + 1)
                    } while (take(','))
                    valid(take('}'))
                }
                take('[') -> {
                    if (take(']')) return
                    do { value(depth + 1) } while (take(','))
                    valid(take(']'))
                }
                source[cursor] == '"' -> { string() }
                else -> {
                    val start = cursor
                    while (cursor < source.length && source[cursor] !in " \t\r\n,]}") cursor++
                    val atom = source.substring(start, cursor)
                    if (atom !in setOf("null", "true", "false")) {
                        valid(number.matches(atom) && (fractional || atom.none { it in ".eE" }))
                    }
                }
            }
        }
    }
}
