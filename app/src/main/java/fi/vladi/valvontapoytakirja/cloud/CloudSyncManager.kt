package fi.vladi.valvontapoytakirja.cloud

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * File-level two-way sync. Each device stores hashes of the last common version.
 * One-sided edits are copied; simultaneous edits preserve the local copy in Drive/Conflicts.
 * Missing files never authorize deletion of shared reports.
 */
object CloudSyncManager {
    private const val PREFS = "tarkastus_cloud_universal_sync"
    private const val BASELINE_KEY = "baseline_shared_v2"
    private const val SYNC_FOLDER = "TarkastusCloud_Sync"
    private const val DATA_FOLDER = "shared_v2"
    private const val CONFLICTS_FOLDER = "Conflicts"

    /**
     * Explicit shared-data allowlist. Inspector profiles, licenses, signatures,
     * app_settings.json, credentials, templates and local preferences stay private.
     * Report snapshots and their attachments are shared intentionally.
     * Never synchronize arbitrary files from the app-private directory.
     */
    internal fun customDocumentPath(path: String): Boolean =
        Regex("custom_reports/records/d-[0-9a-f]{64}\\.json").matches(path)

    private fun customPhotoPath(path: String): Boolean =
        Regex("custom_reports/[0-9a-fA-F-]{36}\\.(image|png)").matches(path)

    internal fun customAttachmentPath(path: String): Boolean =
        customPhotoPath(path) || (path.startsWith("custom_reports/") &&
            fi.vladi.tarkastuspoytakirja.plans.PlanPinStore.sharedPath(path))

    private fun customAttachmentReferences(document: fi.vladi.valvontapoytakirja.CustomDocument): Set<String> = buildSet {
        document.attachments.values.flatten().forEach { name ->
            val path = "custom_reports/$name"
            require(customPhotoPath(path)) { "Invalid custom photo attachment" }
            add(path)
        }
        document.planPages.forEach { attachment ->
            require(attachment.valid()) { "Invalid custom plan" }
            val annotation = attachment.annotationName()
            require(attachment.annotatedSnapshotName.isBlank() || annotation != null) { "Invalid plan annotation" }
            listOfNotNull(attachment.snapshotName, annotation).forEach { name ->
                val path = "custom_reports/${document.id}/plans/$name"
                require(customAttachmentPath(path)) { "Invalid custom plan path" }
                add(path)
            }
        }
    }

    internal fun customReferences(path: String, bytes: ByteArray): Set<String> {
        require(customDocumentPath(path))
        require(bytes.size <= 16 * 1024 * 1024)
        val document = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            .decodeFromString(fi.vladi.valvontapoytakirja.CustomDocument.serializer(), bytes.decodeToString())
        val key = MessageDigest.getInstance("SHA-256").digest(document.id.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        require(path == "custom_reports/records/d-$key.json")
        return customAttachmentReferences(document)
    }

    internal fun validateCustomRecord(path: String, bytes: ByteArray, root: File) {
        for (relative in customReferences(path, bytes)) {
            val image = File(root.canonicalFile, relative)
            require(image.isFile && image.canonicalFile == image.absoluteFile &&
                image.length() in 1..(50L * 1024 * 1024)) { "Missing or invalid custom attachment: $relative" }
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(image.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid custom image: $relative" }
        }
    }

    internal fun referencedCustomPaths(root: File): Set<String> {
        val store = fi.vladi.valvontapoytakirja.CustomStore(File(root, "custom_reports"))
        return store.load().documents.flatMap { document ->
            val key = MessageDigest.getInstance("SHA-256").digest(document.id.toByteArray())
                .joinToString("") { "%02x".format(it.toInt() and 255) }
            listOf("custom_reports/records/d-$key.json") + customAttachmentReferences(document)
        }.toSet()
    }

    internal fun isSharedPath(path: String): Boolean {
        val parts = path.split('/')
        if (parts.size < 2 || parts.any { it.isBlank() || it == "." || it == ".." || it.contains('\\') }) return false
        return when (parts.first()) {
            "custom_reports" -> customDocumentPath(path) || customAttachmentPath(path)
            "site_plans" -> fi.vladi.tarkastuspoytakirja.plans.SitePlanStore.sharedPath(path)
            "customers", "customer_sites" -> parts.size == 2 &&
                parts.last().endsWith(".json")
            "tarkastus_reports" ->
                fi.vladi.tarkastuspoytakirja.plans.PlanPinStore.sharedPath(path) ||
                (parts.size == 2 && parts.last().endsWith(".json")) ||
                (parts.size == 4 && parts[2] == "photos" &&
                    parts.last().substringAfterLast('.', "").lowercase() in
                    setOf("jpg", "jpeg", "png", "webp")) ||
                (parts.size == 3 &&
                    parts.last().substringAfterLast('.', "").lowercase() in
                    setOf("jpg", "jpeg", "png", "webp"))
            else -> false
        }
    }

    data class Result(
        val uploaded: Int,
        val downloaded: Int,
        val deleted: Int,
        val conflicts: Int,
        val pdfUploaded: Int = 0,
        val pdfDownloaded: Int = 0,
        val pdfDeleted: Int = 0,
        val pdfConflicts: Int = 0,
        val pdfFoundLocal: Int = 0,
        val pdfFoundDrive: Int = 0
    ) {
        fun asMessage(): String =
            "Synkronointi valmis. Tiedostot: lähetetty $uploaded, ladattu $downloaded, poistettu $deleted, ristiriitoja $conflicts. " +
                "PDF:t löytyi laitteelta $pdfFoundLocal, Drivesta $pdfFoundDrive; lähetetty $pdfUploaded, ladattu $pdfDownloaded, poistettu $pdfDeleted, ristiriitoja $pdfConflicts."
    }

    @Synchronized
    // Historical migration and reconciliation code only. Shared Drive now publishes finished PDFs
    // through CommonPdfExchange; no app entry point may invoke this legacy transfer.
    private fun sync(context: Context, treeUri: Uri): Result {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        val selectedRoot = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Valittua Google Drive -kansiota ei voi avata.")
        check(selectedRoot.isDirectory && selectedRoot.canWrite()) { "Valittuun kansioon ei voi tallentaa." }

        val syncRoot = selectedRoot.findFile(SYNC_FOLDER) ?: selectedRoot.createDirectory(SYNC_FOLDER)
            ?: error("Synkronointikansiota ei voitu luoda.")
        // Older builds synchronized every private file into TarkastusCloud_Sync/data.
        // Refuse to silently treat that unsafe folder as the new shared dataset.
        // The old folder is left untouched for the owner to review and remove.
        val legacyData = syncRoot.findFile("data")
        check(legacyData == null || !legacyData.isDirectory ||
            legacyData.listFiles().isEmpty()) {
            "Vanhassa TarkastusCloud_Sync/data-kansiossa voi olla henkilökohtaisia tietoja. " +
                "Tarkista ja poista vanha data-kansio Google Drivesta ennen uutta synkronointia."
        }
        val remoteData = syncRoot.findFile(DATA_FOLDER) ?: syncRoot.createDirectory(DATA_FOLDER)
            ?: error("Synkronoinnin tietokansiota ei voitu luoda.")
        val conflictRoot = syncRoot.findFile(CONFLICTS_FOLDER) ?: syncRoot.createDirectory(CONFLICTS_FOLDER)
            ?: error("Ristiriitakansiota ei voitu luoda.")

        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            ?: error("Pilvisynkronointi vaatii kirjautumisen.")
        val scope = java.security.MessageDigest.getInstance("SHA-256")
            .digest("$uid|$treeUri".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val baselineKey = "${BASELINE_KEY}_$scope"
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val oldBaseline = runCatching {
            JSONObject(preferences.getString(baselineKey, "{}") ?: "{}")
        }.getOrDefault(JSONObject())
        val nextBaseline = JSONObject()

        val localRoot = context.filesDir
        // Recover interrupted replacements before scanning files for synchronization.
        localRoot.walkTopDown().filter { it.isFile && it.name.endsWith(".sync_backup") }
            .forEach { backup ->
                val target = File(backup.parentFile, backup.name.removeSuffix(".sync_backup"))
                val relativePath = target.relativeTo(localRoot).invariantSeparatorsPath
                if (isSharedPath(relativePath) && !target.exists()) {
                    check(restoreInterruptedLocalFile(backup, target)) {
                        "Keskeytyneen synkronoinnin palautus epäonnistui: $relativePath"
                    }
                } else if (isSharedPath(relativePath) && target.exists()) {
                    val retained = File(backup.parentFile, backup.name + "." + java.util.UUID.randomUUID() + ".sync_backup")
                    check(backup.renameTo(retained)) { "Cannot retain ambiguous local backup: $relativePath" }
                }
            }
        val customPaths = referencedCustomPaths(localRoot)
        val localFiles = localRoot.walkTopDown().filter { it.isFile }.mapNotNull { file ->
            val path = file.relativeTo(localRoot).invariantSeparatorsPath
            // Never publish interrupted downloads or temporary local files to colleagues.
            if (!isSharedPath(path) || (path.startsWith("custom_reports/") && path !in customPaths) || path.endsWith(".sync_tmp") || path.endsWith(".sync_backup") || path.endsWith(".tmp")
            ) null else path to file
        }.toMap()
        val remoteFiles = linkedMapOf<String, DocumentFile>()
        collectRemoteFiles(remoteData, "", remoteFiles)

        // JSONObject.keys() is an Iterator, not a Collection. Materialize it first
        // so Kotlin keeps the path set strongly typed as String throughout the sync.
        val remoteCustomAttachments = remoteFiles.filterKeys { customDocumentPath(it) }
            .flatMap { (path, file) ->
                context.contentResolver.openInputStream(file.uri)?.use { input ->
                    val bytes = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(65536)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        require(bytes.size() + n <= 16 * 1024 * 1024)
                        bytes.write(buffer, 0, n)
                    }
                    customReferences(path, bytes.toByteArray())
                } ?: error("Cannot read custom record: $path")
            }.toSet()
        val baselinePaths: Set<String> = oldBaseline.keys().asSequence().toSet()
        val allPaths: List<String> = buildSet {
            addAll(localFiles.keys)
            addAll(remoteFiles.keys)
            addAll(baselinePaths)
        }.sortedWith(compareBy<String> { if (it.endsWith(".json")) 1 else 0 }.thenBy { it })
        var uploaded = 0
        var downloaded = 0
        var deleted = 0
        var conflicts = 0

        for (path in allPaths) {
            validateRelativePath(path)
            if (!isSharedPath(path)) continue
            if (customAttachmentPath(path) && path !in customPaths && path !in remoteCustomAttachments) continue
            // A local tombstone hides the document on this device only.
            // Never remove the shared copy or abort unrelated transfers.
            if (customDocumentPath(path) && File(localRoot, path + ".deleted").exists()) {
                continue
            }
            var local = localFiles[path]?.takeIf { it.isFile }
            var remote = remoteFiles[path]?.takeIf { it.exists() }
            if (customDocumentPath(path) && local != null) {
                require(local.length() <= 16L * 1024 * 1024)
                validateCustomRecord(path, local.readBytes(), localRoot)
            }
            var localHash = local?.let(::sha256)
            var remoteHash = remote?.let { sha256(context, it) }
            val baseHash = oldBaseline.optString(path).takeIf { it.isNotBlank() }

            if (localHash == remoteHash) {
                if (localHash != null) nextBaseline.put(path, localHash)
                continue
            }

            // Recheck just before acting: another device may have edited the
            // Drive document since our initial directory scan. Preserve the
            // local version rather than overwrite a newly changed remote.
            val currentRemote = findRemoteFile(remoteData, path)
            val currentRemoteHash = currentRemote?.let { sha256(context, it) }
            if (currentRemoteHash != remoteHash) {
                if (local != null) saveConflict(context, conflictRoot, path, local)
                conflicts++
                if (baseHash != null) nextBaseline.put(path, baseHash)
                continue
            }

            when (syncDecision(localHash, remoteHash, baseHash)) {
                SyncDecision.NONE -> Unit
                SyncDecision.UPLOAD -> { upload(context, remoteData, path, requireNotNull(local), remoteHash); uploaded++ }
                SyncDecision.DOWNLOAD -> { download(context, requireNotNull(remote), localRoot, path, localHash, requireNotNull(remoteHash)); downloaded++ }
                SyncDecision.CONFLICT -> {
                    saveConflict(context, conflictRoot, path, requireNotNull(local))
                    // Keep both live revisions until an explicit conflict resolution.
                    // Replacing a single file can detach photographs from its report.
                    conflicts++
                }
            }

            local = File(localRoot, path).takeIf { it.isFile }
            remote = findRemoteFile(remoteData, path)
            localHash = local?.let(::sha256)
            remoteHash = remote?.let { sha256(context, it) }
            if (localHash != null && localHash == remoteHash) nextBaseline.put(path, localHash)
            else if (baseHash != null) nextBaseline.put(path, baseHash)
        }

        check(preferences.edit().putString(baselineKey, nextBaseline.toString()).commit()) {
            "Synkronoinnin tilaa ei voitu tallentaa laitteelle."
        }

        // Synchronize exported PDFs from Documents/TarkastusCloud as a separate dataset.
        val pdfResult = PdfArchiveSyncManager.sync(context, selectedRoot, syncRoot, conflictRoot)
        return Result(
            uploaded = uploaded,
            downloaded = downloaded,
            deleted = deleted,
            conflicts = conflicts,
            pdfUploaded = pdfResult.uploaded,
            pdfDownloaded = pdfResult.downloaded,
            pdfDeleted = pdfResult.deleted,
            pdfConflicts = pdfResult.conflicts,
            pdfFoundLocal = pdfResult.foundLocal,
            pdfFoundDrive = pdfResult.foundDrive
        )
    }

    private fun collectRemoteFiles(
        directory: DocumentFile,
        prefix: String,
        result: MutableMap<String, DocumentFile>
    ) {
        // Recover an interrupted replacement before listing the shared files.
        directory.listFiles().filter { it.isFile && it.name?.endsWith(".sync_backup") == true }.forEach { backup ->
            val original = backup.name!!.removeSuffix(".sync_backup")
            val path = if (prefix.isEmpty()) original else "$prefix/$original"
            if (isSharedPath(path) && directory.findFile(original) == null) {
                fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
                check(backup.renameTo(original)) { "Drive recovery failed: $path" }
            }
        }
        val children = directory.listFiles()
        check(children.filter { it.isDirectory || (it.isFile && !it.name.orEmpty().endsWith(".sync_tmp") && !it.name.orEmpty().endsWith(".sync_backup")) }.groupBy { it.name }.none { it.value.size > 1 }) { "Ambiguous Drive directory: $prefix" }
        children.forEach { child ->
            val name = child.name ?: return@forEach
            val path = if (prefix.isEmpty()) name else "$prefix/$name"
            if (child.isDirectory && !(prefix.isEmpty() && name == "Versions")) {
                collectRemoteFiles(child, path, result)
            }
            else if (child.isFile && !name.endsWith(".sync_tmp") &&
                !name.endsWith(".sync_backup") && isSharedPath(path)) {
                check(result.put(path, child) == null) { "Duplicate shared Drive path: $path" }
            }
        }
    }

    private fun findRemoteFile(root: DocumentFile, relativePath: String): DocumentFile? {
        val segments = relativePath.split('/')
        var current = root
        for (segment in segments.dropLast(1)) {
            current = current.findFile(segment)?.takeIf { it.isDirectory } ?: return null
        }
        return current.findFile(segments.last())?.takeIf { it.isFile && it.exists() }
    }

    private fun ensureRemoteParent(root: DocumentFile, relativePath: String): DocumentFile {
        val segments = relativePath.split('/')
        var current = root
        for (segment in segments.dropLast(1)) {
            current = current.findFile(segment)?.takeIf { it.isDirectory }
                ?: current.createDirectory(segment)
                ?: error("Drive-kansiota ei voitu luoda: $segment")
        }
        return current
    }

    /**
     * Immutable, content-addressed report history. The snapshot is created before
     * any mutable Drive file is replaced. Separate devices can add snapshots
     * without touching each other's snapshot files.
     */
    private fun preserveReportVersion(context: Context, root: DocumentFile, path: String, source: File) {
        if (!(path.startsWith("reports/") || path.startsWith("tarkastus_reports/") || customDocumentPath(path)) ||
            !path.endsWith(".json")) return
        val digest = sha256(source)
        val versions = root.findFile("Versions") ?: root.createDirectory("Versions")
            ?: error("Raporttiversioiden kansiota ei voitu luoda")
        val folder = ensureRemoteParent(versions, path)
        val name = path.substringAfterLast('/').removeSuffix(".json") + "_$digest.json"
        val existing = folder.findFile(name)
        if (existing != null) {
            check(existing.isFile && sha256(context, existing) == digest) {
                "Raporttiversion tarkistussumma ei täsmää: $path"
            }
            return
        }
        val snapshot = folder.createFile("application/json", name)
            ?: error("Raporttiversiota ei voitu tallentaa: $path")
        try {
            context.contentResolver.openOutputStream(snapshot.uri, "w")?.use { output ->
                source.inputStream().buffered().use { it.copyTo(output) }
            } ?: error("Raporttiversion kirjoitus epäonnistui: $path")
            check(sha256(context, snapshot) == digest) {
                "Raporttiversion tarkistus epäonnistui: $path"
            }
        } catch (error: Throwable) {
            snapshot.delete()
            throw error
        }
    }

    private fun upload(context: Context, root: DocumentFile, path: String, source: File, expectedRemoteHash: String?) {
        val snapshot = File.createTempFile("sync_snapshot_", ".tmp", context.cacheDir)
        try {
            source.copyTo(snapshot, overwrite = true)
            check(sha256(source) == sha256(snapshot)) { "Local file changed during snapshot: $path" }
            uploadSnapshot(context, root, path, snapshot, expectedRemoteHash)
        } finally {
            snapshot.delete()
        }
    }

    private fun uploadSnapshot(context: Context, root: DocumentFile, path: String, source: File, expectedRemoteHash: String?) {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        // Persist this exact report version before modifying the shared head.
        preserveReportVersion(context, root, path, source)
        val parent = ensureRemoteParent(root, path)
        val name = path.substringAfterLast('/')
        // Never delete the old Drive document before the replacement is ready.
        // SAF cannot guarantee an atomic rename; use a staging document and
        // retain a backup in Conflicts if replacing an existing remote file.
        val existing = parent.findFile(name)?.takeIf { it.isFile }
        val originalHash = existing?.let { sha256(context, it) }
        check(originalHash == expectedRemoteHash) { "Drive file changed since sync decision: $path" }
        // Preserve the prior remote report revision too, including changes
        // authored by a different employee on another device.
        if (existing != null && path.endsWith(".json") &&
            (path.startsWith("reports/") || path.startsWith("tarkastus_reports/") || customDocumentPath(path))) {
            val previous = File.createTempFile("report_previous_", ".json", context.cacheDir)
            try {
                context.contentResolver.openInputStream(existing.uri)?.use { input ->
                    previous.outputStream().buffered().use { output -> input.copyTo(output) }
                } ?: error("Vanhaa raporttiversiota ei voitu lukea: $path")
                preserveReportVersion(context, root, path, previous)
            } finally {
                previous.delete()
            }
        }
        val stagedName = "upload_${java.util.UUID.randomUUID()}.sync_tmp"
        val staged = parent.createFile("application/octet-stream", stagedName)
            ?: error("Väliaikaista Drive-tiedostoa ei voitu luoda: $path")
        try {
            context.contentResolver.openOutputStream(staged.uri, "w")?.use { output ->
                source.inputStream().buffered().use { input -> input.copyTo(output) }
            } ?: error("Drive-tiedoston kirjoittaminen epäonnistui: $path")
            check(sha256(context, staged) == sha256(source)) {
                "Drive-siirron tarkistussumma ei täsmää: $path"
            }
            // Rename the verified old file rather than deleting it. Keep its
            // original name in the recovery suffix so a later sync can restore it.
            val candidates = parent.listFiles().filter { it.name == name }
            check(candidates.size <= 1 && candidates.all { it.isFile }) { "Ambiguous Drive file during staging: $path" }
            val current = candidates.singleOrNull()
            check(current?.let { sha256(context, it) } == originalHash) { "Drive file changed during staging: $path" }
            val backupName = name + ".sync_backup"
            parent.findFile(backupName)?.let { pending ->
                // Preserve ambiguous prior versions under a unique non-shared name.
                val archivedName = name + "." + java.util.UUID.randomUUID() + ".sync_backup"
                check(pending.renameTo(archivedName)) { "Cannot preserve unresolved Drive backup: $path" }
            }
            if (existing != null) {
                check(current != null && current.renameTo(backupName)) { "Cannot preserve Drive file: $path" }
                check(sha256(context, current) == originalHash) { "Drive revision changed during rename: $path" }
            }
            try {
                check(staged.renameTo(name)) { "Cannot publish staged Drive file: $path" }
                val published = parent.listFiles().filter { it.name == name }.singleOrNull() ?: error("Ambiguous published file: $path")
                check(sha256(context, published) == sha256(source)) { "Published checksum mismatch: $path" }
                // Keep the previous revision; another device may be replacing the shared file.
            } catch (error: Throwable) {
                if (parent.findFile(name) == null) parent.findFile(backupName)?.renameTo(name)
                throw error
            }
        } finally {
            if (staged.name?.endsWith(".sync_tmp") == true) staged.delete()
        }
    }

    internal fun readVerifiedDocument(context: Context, source: DocumentFile, destination: File, expectedHash: String) {
        try {
            context.contentResolver.openInputStream(source.uri)?.use { input ->
                destination.outputStream().buffered().use { output -> input.copyTo(output) }
            } ?: error("Cannot open Drive document")
            check(sha256(destination) == expectedHash && sha256(context, source) == expectedHash) {
                "Download checksum mismatch"
            }
        } catch (failure: Throwable) {
            destination.delete()
            throw failure
        }
    }

    private fun download(context: Context, source: DocumentFile, localRoot: File, path: String, expectedLocalHash: String?, expectedRemoteHash: String) {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        val target = File(localRoot, path)
        val canonicalRoot = localRoot.canonicalFile
        val canonicalTarget = target.canonicalFile
        require(canonicalTarget.path.startsWith(canonicalRoot.path + File.separator)) {
            "Virheellinen paikallinen tiedostopolku."
        }
        target.parentFile?.mkdirs()
        val temporary = File.createTempFile("download_", ".sync_tmp", target.parentFile)
        try {
            readVerifiedDocument(context, source, temporary, expectedRemoteHash)
            if (customDocumentPath(path)) {
                require(temporary.length() <= 16L * 1024 * 1024)
                validateCustomRecord(path, temporary.readBytes(), localRoot)
                check(!File(target.path + ".deleted").exists()) { "Custom document deleted during transfer: $path" }
            }
            // Stage a complete download before touching the current file.
            // Keep a rollback copy until the replacement has succeeded.
            val backup = File(target.parentFile, target.name + ".sync_backup")
            check(target.takeIf { it.isFile }?.let(::sha256) == expectedLocalHash) { "Local file changed during download: $path" }
            if (backup.exists()) {
                val retained = File(backup.parentFile, backup.name + "." + java.util.UUID.randomUUID() + ".sync_backup")
                check(backup.renameTo(retained)) { "Cannot retain previous local backup: $path" }
            }
            if (target.exists() && !target.renameTo(backup)) {
                error("Paikallista tiedostoa ei voitu varmuuskopioida: $path")
            }
            try {
                check(!target.exists()) { "Local file appeared during replacement: $path" }
                check(restoreInterruptedLocalFile(temporary, target)) { "Cannot publish downloaded file: $path" }
                backup.delete()
            } catch (error: Throwable) {
                if (backup.exists() && !target.exists()) {
                    if (!restoreInterruptedLocalFile(backup, target)) {
                        error("Tiedoston palautus epäonnistui; varmuuskopio on tallessa: ${backup.absolutePath}")
                    }
                }
                throw error
            }
        } finally {
            temporary.delete()
        }
    }

    internal fun restoreInterruptedLocalFile(backup: File, target: File): Boolean {
        if (!backup.isFile || target.exists()) return false
        // A hard link publishes without replacing a concurrently created target.
        // Both files are in the same app-private directory.
        return try {
            java.nio.file.Files.createLink(target.toPath(), backup.toPath())
            backup.delete()
            true
        } catch (_: java.io.IOException) {
            false
        }
    }

    private fun saveConflict(context: Context, conflictRoot: DocumentFile, path: String, localFile: File) {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        val expectedHash = sha256(localFile)
        val safeName = path.replace('/', '_').replace('\\', '_')
        val name = "${safeName}_local_${expectedHash}.conflict"
        // Repeated syncs of an unresolved conflict need only one verified copy.
        if (conflictRoot.listFiles().any { it.isFile && it.name == name && sha256(context, it) == expectedHash }) return
        val target = conflictRoot.createFile("application/octet-stream", name)
            ?: error("Ristiriitaisen version tallentaminen epäonnistui.")
        try {
            context.contentResolver.openOutputStream(target.uri, "w")?.use { output ->
                localFile.inputStream().buffered().use { input -> input.copyTo(output) }
            } ?: error("Ristiriitaisen version kirjoittaminen epäonnistui.")
            check(sha256(context, target) == expectedHash) { "Conflict copy checksum mismatch" }
        } catch (error: Throwable) {
            target.delete()
            throw error
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256(context: Context, file: DocumentFile): String {
        val digest = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(file.uri)?.buffered()?.use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        } ?: error("Drive-tiedoston tarkistussummaa ei voitu lukea.")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun validateRelativePath(path: String) {
        require(path.isNotBlank() && !path.startsWith("/") &&
            path.split('/').none { it.isBlank() || it == "." || it == ".." } &&
            !path.contains('\\')
        ) { "Synkronoinnissa havaittiin virheellinen tiedostopolku." }
    }

    private fun mimeType(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "json" -> "application/json"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "pdf" -> "application/pdf"
        else -> "application/octet-stream"
    }
}
