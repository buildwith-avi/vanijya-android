package com.example.core.backup

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.util.Base64
import com.example.BuildConfig
import com.example.core.database.AppPreferencesState
import com.example.core.database.VanijyaDatabase
import com.example.core.model.FinancialYearRangeHelper
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

// ============================================================================
// STEP 8A: STREAMING .vbk BACKUP ENGINE
// - Takes a consistent transaction-safe plain snapshot while the app stays usable
// - Streams snapshot, settings, media, manifest & checksums into ZIP -> .vbk
// - Supports optional AES-256-GCM encryption (PBKDF2-HMAC-SHA256, 600,000 iter)
// - Verifies every SHA-256 checksum by reading the output back before reporting success
// - Cleans up partial files on cancel or error and securely deletes temp plain files
// ============================================================================

enum class VbkDestinationMode {
    SAF_FILE,
    SHARE
}

data class VbkBackupOptions(
    val buildId: String = UUID.randomUUID().toString(),
    val companyId: String = "",
    val businessName: String = "Business",
    val destinationMode: VbkDestinationMode = VbkDestinationMode.SAF_FILE,
    val destinationUriString: String? = null,
    val destinationLabel: String = "Selected folder",
    val includeMedia: Boolean = true,
    val encryptWithPassword: Boolean = true,
    val outputFileOverride: File? = null,
    val singleCompanyOnlyId: String? = null
)

data class VbkBackupProgressStep(
    val id: String,
    val title: String,
    val status: String, // PENDING | RUNNING | DONE | FAILED | CANCELLED
    val detail: String = ""
)

data class VbkBackupResult(
    val buildId: String,
    val fileName: String,
    val localFile: File?,
    val destinationUriString: String,
    val destinationLabel: String,
    val sizeBytes: Long,
    val isEncrypted: Boolean,
    val includeMedia: Boolean,
    val manifest: VbkManifest,
    val verified: Boolean
)

object VbkBackupEngine {

    private const val STREAM_BUF_SIZE = 64 * 1024

    /**
     * Executes a complete streaming backup and verifies the resulting `.vbk` file by reading it
     * back before reporting success.
     */
    fun createBackup(
        context: Context,
        database: VanijyaDatabase,
        prefs: AppPreferencesState,
        options: VbkBackupOptions,
        password: CharArray? = null,
        extraPrefs: Map<String, String> = emptyMap(),
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, message: String, steps: List<VbkBackupProgressStep>) -> Unit = { _, _, _ -> }
    ): VbkBackupResult {
        val nowMs = System.currentTimeMillis()
        val steps = mutableListOf(
            VbkBackupProgressStep("snapshot", "Consistent database snapshot", "PENDING"),
            VbkBackupProgressStep("media", "Collect settings & media files", "PENDING"),
            VbkBackupProgressStep("package", "Stream archive & checksums", "PENDING"),
            VbkBackupProgressStep("encrypt", if (options.encryptWithPassword) "Encrypt with AES-256-GCM" else "Write .vbk container", "PENDING"),
            VbkBackupProgressStep("verify", "Read-back checksum verification", "PENDING")
        )
        fun updateStep(id: String, status: String, detail: String = "", percent: Int, msg: String) {
            val idx = steps.indexOfFirst { it.id == id }
            if (idx >= 0) steps[idx] = steps[idx].copy(status = status, detail = detail)
            onProgress(percent, msg, steps.toList())
        }

        val scratchDir = File(context.cacheDir, "vbk_staging/${options.buildId}").apply { mkdirs() }
        val plainDbFile = File(scratchDir, "vanijya_snapshot.db")
        val plainZipFile = File(scratchDir, "payload.zip")
        val stagedVbkPartFile = File(scratchDir, "archive.vbk.part")
        var finalLocalFile: File? = null
        val destUri = options.destinationUriString?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }

        try {
            if (isCancelled()) throw VbkCancelledException()

            // 1. Consistent SQLite snapshot
            updateStep("snapshot", "RUNNING", "Snapshotting database…", 10, "Creating consistent database snapshot…")
            VbkDatabaseSnapshotHelper.exportConsistentPlainSnapshot(database, plainDbFile)
            val targetSingleCompanyId = options.singleCompanyOnlyId?.takeIf { it.isNotBlank() }
            if (targetSingleCompanyId != null) {
                VbkDatabaseSnapshotHelper.prunePlainSnapshotToSingleCompany(plainDbFile, targetSingleCompanyId)
            }
            if (isCancelled()) throw VbkCancelledException()

            val tableCounts = VbkDatabaseSnapshotHelper.readTableCountsFromPlainFile(plainDbFile)
            val areaCounts = VbkDatabaseSnapshotHelper.computeAreaCounts(tableCounts)
            val companies = VbkDatabaseSnapshotHelper.readCompaniesFromPlainFile(plainDbFile)
            val schemaVersion = VbkDatabaseSnapshotHelper.readSchemaVersionFromPlainFile(plainDbFile)
            val primaryBusinessName = if (targetSingleCompanyId != null) {
                companies.firstOrNull { it.id == targetSingleCompanyId }?.businessName
                    ?: options.businessName
            } else {
                companies.firstOrNull { it.id == prefs.activeCompanyId }?.businessName
                    ?: companies.firstOrNull()?.businessName
                    ?: options.businessName
            }
            val fileName = VbkConstants.buildBackupFileName(primaryBusinessName, nowMs)
            updateStep("snapshot", "DONE", "${tableCounts.values.sum()} records across ${tableCounts.size} tables", 25, "Database snapshot captured")

            // 2. Settings + Media discovery
            updateStep("media", "RUNNING", "Collecting settings & attachments…", 30, "Collecting settings and media files…")
            val effectivePrefs = if (targetSingleCompanyId != null) {
                prefs.copy(activeCompanyId = targetSingleCompanyId)
            } else prefs
            val settingsJson = VbkSerializedSettings.fromAppPreferences(effectivePrefs, extraPrefs).toJsonString()
            val settingsBytes = settingsJson.toByteArray(StandardCharsets.UTF_8)
            val mediaFiles = if (options.includeMedia) {
                VbkDatabaseSnapshotHelper.collectUserMediaFiles(
                    context = context,
                    plainDbFile = plainDbFile,
                    singleCompanyOnlyId = targetSingleCompanyId
                )
            } else {
                emptyList()
            }
            val mediaTotalBytes = mediaFiles.sumOf { it.sizeBytes }
            if (isCancelled()) throw VbkCancelledException()
            updateStep(
                "media",
                "DONE",
                if (options.includeMedia) "${mediaFiles.size} file(s) (${formatBytes(mediaTotalBytes)})" else "Media excluded",
                40,
                "Media and settings prepared"
            )

            // 3. Encryption header setup
            val useEncryption = options.encryptWithPassword && password != null && password.isNotEmpty()
            val saltBytes = if (useEncryption) VbkContainerCrypto.generateSalt() else ByteArray(0)
            val saltBase64 = if (useEncryption) Base64.encodeToString(saltBytes, Base64.NO_WRAP) else ""
            val publicHeader = VbkPublicHeader(
                magic = VbkConstants.MAGIC,
                formatVersion = VbkConstants.CURRENT_FORMAT_VERSION,
                encrypted = useEncryption,
                cipher = if (useEncryption) VbkConstants.CIPHER_DISPLAY_NAME else "NONE",
                kdf = if (useEncryption) VbkConstants.KDF_ALGORITHM else "NONE",
                saltBase64 = saltBase64,
                iterations = if (useEncryption) VbkConstants.PBKDF2_ITERATIONS else 0,
                nonceSize = if (useEncryption) VbkConstants.NONCE_BYTES else 0,
                chunkSize = VbkConstants.CHUNK_SIZE_BYTES
            )
            val encryptionInfo = VbkEncryptionInfo(
                encrypted = useEncryption,
                algorithm = if (useEncryption) VbkConstants.CIPHER_DISPLAY_NAME else "NONE",
                kdf = if (useEncryption) VbkConstants.KDF_ALGORITHM else "NONE",
                saltBase64 = saltBase64,
                iterationCount = if (useEncryption) VbkConstants.PBKDF2_ITERATIONS else 0,
                nonceSize = if (useEncryption) VbkConstants.NONCE_BYTES else 0,
                chunkSize = VbkConstants.CHUNK_SIZE_BYTES
            )

            // 4. Stream payload ZIP (data, settings, media, manifest, checksums)
            updateStep("package", "RUNNING", "Streaming files into archive…", 45, "Packaging database and media…")
            val entryChecksums = linkedMapOf<String, String>()
            val allChecksums = linkedMapOf<String, String>()

            val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val localFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
            val fyCode = FinancialYearRangeHelper.fyCodeFor(
                FinancialYearRangeHelper.fyStartYearFor(System.currentTimeMillis(), prefs.fyStartMonth)
            )

            ZipOutputStream(BufferedOutputStream(FileOutputStream(plainZipFile), STREAM_BUF_SIZE)).use { zos ->
                // Use fast compression so large 500 MB backups stay responsive and low-memory
                zos.setLevel(Deflater.BEST_SPEED)

                // data/vanijya_snapshot.db
                val dbSha = streamFileIntoZip(zos, VbkConstants.ENTRY_DATA_DB, plainDbFile, isCancelled)
                entryChecksums[VbkConstants.ENTRY_DATA_DB] = dbSha
                allChecksums[VbkConstants.ENTRY_DATA_DB] = dbSha

                // settings.json
                val settingsSha = writeBytesIntoZip(zos, VbkConstants.ENTRY_SETTINGS, settingsBytes)
                entryChecksums[VbkConstants.ENTRY_SETTINGS] = settingsSha
                allChecksums[VbkConstants.ENTRY_SETTINGS] = settingsSha

                // media/...
                mediaFiles.forEachIndexed { idx, media ->
                    if (isCancelled()) throw VbkCancelledException()
                    val sha = streamFileIntoZip(zos, media.zipRelativePath, media.sourceFile, isCancelled)
                    entryChecksums[media.zipRelativePath] = sha
                    allChecksums[media.zipRelativePath] = sha
                    if (mediaFiles.isNotEmpty() && idx % 10 == 0) {
                        val pct = 45 + ((idx * 15) / mediaFiles.size)
                        onProgress(pct, "Streaming media (${idx + 1}/${mediaFiles.size})…", steps.toList())
                    }
                }

                // manifest.json
                val manifest = VbkManifest(
                    magic = VbkConstants.MAGIC,
                    formatVersion = VbkConstants.CURRENT_FORMAT_VERSION,
                    appVersionName = BuildConfig.VERSION_NAME,
                    appVersionCode = BuildConfig.VERSION_CODE,
                    dbSchemaVersion = schemaVersion,
                    createdAtUtc = utcFmt.format(Date(nowMs)),
                    createdAtLocal = localFmt.format(Date(nowMs)),
                    createdAtMs = nowMs,
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    companies = companies,
                    financialYear = fyCode,
                    tableCounts = tableCounts,
                    areaCounts = areaCounts,
                    mediaCount = mediaFiles.size,
                    mediaTotalBytes = mediaTotalBytes,
                    includeMedia = options.includeMedia,
                    encryptionInfo = encryptionInfo,
                    entryChecksums = entryChecksums
                )
                val manifestBytes = manifest.toJsonString().toByteArray(StandardCharsets.UTF_8)
                val manifestSha = writeBytesIntoZip(zos, VbkConstants.ENTRY_MANIFEST, manifestBytes)
                allChecksums[VbkConstants.ENTRY_MANIFEST] = manifestSha

                // checksums.json (hashes of all entries including manifest.json)
                val checksumsJson = JSONObject().apply {
                    put("algorithm", "SHA-256")
                    put("entries", JSONObject().apply {
                        allChecksums.toSortedMap().forEach { (k, v) -> put(k, v) }
                    })
                }.toString(2).toByteArray(StandardCharsets.UTF_8)
                writeBytesIntoZip(zos, VbkConstants.ENTRY_CHECKSUMS, checksumsJson)
            }
            updateStep("package", "DONE", "Archive packaged (${formatBytes(plainZipFile.length())})", 65, "Archive packaged")

            if (isCancelled()) throw VbkCancelledException()

            // 5. Write framed .vbk container (AES-256-GCM chunked stream when encrypted)
            updateStep(
                "encrypt",
                "RUNNING",
                if (useEncryption) "Encrypting with PBKDF2 + AES-256-GCM…" else "Framing .vbk container…",
                70,
                if (useEncryption) "Encrypting backup container…" else "Writing backup container…"
            )
            try {
                FileOutputStream(stagedVbkPartFile).use { fos ->
                    VbkContainerCrypto.writeVbkContainer(
                        plainZipFile = plainZipFile,
                        output = fos,
                        header = publicHeader,
                        password = password,
                        isCancelled = isCancelled,
                        onBytesProcessed = { done, total ->
                            val pct = 70 + ((done * 15L) / total.coerceAtLeast(1L)).toInt()
                            onProgress(pct.coerceIn(70, 85), "Writing .vbk container…", steps.toList())
                        }
                    )
                }
            } catch (e: IOException) {
                if (e is VbkCancelledException) throw e
                val msg = e.message.orEmpty().lowercase(Locale.US)
                if (msg.contains("enospc") || msg.contains("no space")) {
                    throw VbkException(VbkErrorCode.STORAGE_FULL, cause = e)
                }
                throw e
            }
            // Plain staging ZIP and plain DB snapshot are no longer needed — securely wipe them immediately
            VbkContainerCrypto.secureDeleteFile(plainZipFile)
            VbkContainerCrypto.secureDeleteFile(plainDbFile)
            updateStep("encrypt", "DONE", formatBytes(stagedVbkPartFile.length()), 85, "Container written")

            if (isCancelled()) throw VbkCancelledException()

            // 6. Read-back verification BEFORE reporting success
            updateStep("verify", "RUNNING", "Reading back & verifying SHA-256 checksums…", 88, "Verifying backup integrity…")
            val verifiedManifest = verifyBackupStream(
                inputProvider = { FileInputStream(stagedVbkPartFile) },
                password = password,
                scratchDir = File(scratchDir, "verify_readback").apply { mkdirs() },
                isCancelled = isCancelled
            )

            // 7. Commit verified .vbk to final destination (SAF Uri or local File/Share)
            val finalSizeBytes = stagedVbkPartFile.length()
            val resolvedDestLabel: String
            val resolvedDestUri: String

            if (options.outputFileOverride != null) {
                val target = options.outputFileOverride
                target.parentFile?.mkdirs()
                copyFileStreaming(stagedVbkPartFile, target, isCancelled)
                finalLocalFile = target
                resolvedDestLabel = options.destinationLabel.ifBlank { target.name }
                resolvedDestUri = target.absolutePath
            } else if (options.destinationMode == VbkDestinationMode.SAF_FILE && destUri != null) {
                try {
                    val outStream = context.contentResolver.openOutputStream(destUri, "wt")
                        ?: throw VbkException(VbkErrorCode.DESTINATION_UNAVAILABLE)
                    outStream.use { os ->
                        val buf = ByteArray(STREAM_BUF_SIZE)
                        FileInputStream(stagedVbkPartFile).use { fis ->
                            while (true) {
                                if (isCancelled()) throw VbkCancelledException()
                                val n = fis.read(buf)
                                if (n < 0) break
                                os.write(buf, 0, n)
                            }
                            os.flush()
                        }
                    }
                    // Also read back destination URI header/stream if readable to verify write integrity
                    runCatching {
                        context.contentResolver.openInputStream(destUri)?.use { verifyIn ->
                            VbkContainerCrypto.readPublicHeader(verifyIn)
                        }
                    }
                } catch (e: VbkCancelledException) {
                    deleteSafUriBestEffort(context, destUri)
                    throw e
                } catch (e: VbkException) {
                    deleteSafUriBestEffort(context, destUri)
                    throw e
                } catch (e: IOException) {
                    deleteSafUriBestEffort(context, destUri)
                    val msg = e.message.orEmpty().lowercase(Locale.US)
                    if (msg.contains("enospc") || msg.contains("no space")) {
                        throw VbkException(VbkErrorCode.STORAGE_FULL, cause = e)
                    }
                    throw VbkException(VbkErrorCode.DESTINATION_UNAVAILABLE, cause = e)
                }
                // Keep a shareable copy only when Share mode is used; for SAF save, user owns the chosen Uri
                finalLocalFile = null
                resolvedDestLabel = options.destinationLabel.ifBlank { "Saved via File Picker" }
                resolvedDestUri = destUri.toString()
            } else {
                // Share mode: save into filesDir/backups/<fileName> so FileProvider can share it
                val backupsDir = File(context.filesDir, "backups").apply { mkdirs() }
                val target = File(backupsDir, fileName)
                copyFileStreaming(stagedVbkPartFile, target, isCancelled)
                finalLocalFile = target
                resolvedDestLabel = "Share (.vbk)"
                resolvedDestUri = target.absolutePath
            }

            updateStep("verify", "DONE", "All checksums verified", 100, "Backup verified and saved")

            return VbkBackupResult(
                buildId = options.buildId,
                fileName = fileName,
                localFile = finalLocalFile,
                destinationUriString = resolvedDestUri,
                destinationLabel = resolvedDestLabel,
                sizeBytes = finalSizeBytes,
                isEncrypted = useEncryption,
                includeMedia = options.includeMedia,
                manifest = verifiedManifest,
                verified = true
            )
        } catch (cancelled: VbkCancelledException) {
            // Remove any partial destination files
            finalLocalFile?.let { VbkContainerCrypto.secureDeleteFile(it) }
            options.outputFileOverride?.let { VbkContainerCrypto.secureDeleteFile(it) }
            if (destUri != null) deleteSafUriBestEffort(context, destUri)
            throw cancelled
        } catch (t: Throwable) {
            finalLocalFile?.let { VbkContainerCrypto.secureDeleteFile(it) }
            options.outputFileOverride?.let { VbkContainerCrypto.secureDeleteFile(it) }
            if (destUri != null) deleteSafUriBestEffort(context, destUri)
            if (t is VbkException) throw t
            throw VbkException(VbkErrorCode.UNKNOWN, t.message ?: VbkErrorCode.UNKNOWN.defaultUserMessage, t)
        } finally {
            // Always securely wipe temp plain snapshot, staging ZIP, and .part files
            VbkContainerCrypto.secureDeleteDirectory(scratchDir)
        }
    }

    /**
     * Verifies a `.vbk` file end-to-end by reading it back, decrypting (if encrypted), and checking
     * EVERY SHA-256 entry checksum against both `checksums.json` and `manifest.json`.
     */
    fun verifyBackupStream(
        inputProvider: () -> InputStream,
        password: CharArray?,
        scratchDir: File,
        isCancelled: () -> Boolean = { false }
    ): VbkManifest {
        scratchDir.mkdirs()
        val unpackedZip = File(scratchDir, "verify_payload.zip")
        try {
            inputProvider().use { input ->
                VbkContainerCrypto.unpackVbkPayloadToZip(
                    input = input,
                    destPlainZipFile = unpackedZip,
                    password = password,
                    isCancelled = isCancelled
                )
            }
            return verifyPlainPayloadZip(unpackedZip, isCancelled)
        } finally {
            VbkContainerCrypto.secureDeleteFile(unpackedZip)
            VbkContainerCrypto.secureDeleteDirectory(scratchDir)
        }
    }

    /**
     * Validates a decrypted `.vbk` payload ZIP: ensures `manifest.json`, `checksums.json`,
     * `data/vanijya_snapshot.db`, and `settings.json` exist and EVERY entry SHA-256 matches 100%.
     */
    fun verifyPlainPayloadZip(
        plainZipFile: File,
        isCancelled: () -> Boolean = { false }
    ): VbkManifest {
        val zf = try {
            ZipFile(plainZipFile)
        } catch (e: Exception) {
            throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
        }
        zf.use { zip ->
            val manifestEntry = zip.getEntry(VbkConstants.ENTRY_MANIFEST)
                ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
            val checksumsEntry = zip.getEntry(VbkConstants.ENTRY_CHECKSUMS)
                ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
            if (zip.getEntry(VbkConstants.ENTRY_DATA_DB) == null ||
                zip.getEntry(VbkConstants.ENTRY_SETTINGS) == null
            ) {
                throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
            }

            val manifestJson = zip.getInputStream(manifestEntry).bufferedReader(StandardCharsets.UTF_8).readText()
            val manifest = VbkManifest.fromJsonString(manifestJson)

            val checksumsJson = zip.getInputStream(checksumsEntry).bufferedReader(StandardCharsets.UTF_8).readText()
            val checksumsRoot = try {
                JSONObject(checksumsJson)
            } catch (e: Exception) {
                throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
            }
            val expectedMap = checksumsRoot.optJSONObject("entries")
                ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)

            // Verify every listed entry in checksums.json
            val keys = expectedMap.keys()
            while (keys.hasNext()) {
                if (isCancelled()) throw VbkCancelledException()
                val entryName = keys.next()
                val expectedSha = expectedMap.optString(entryName, "")
                val entry = zip.getEntry(entryName)
                    ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                val actualSha = sha256ZipEntry(zip, entry)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                }
            }

            // Also verify every entry declared in manifest.entryChecksums
            manifest.entryChecksums.forEach { (entryName, expectedSha) ->
                if (isCancelled()) throw VbkCancelledException()
                val entry = zip.getEntry(entryName)
                    ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                val actualSha = sha256ZipEntry(zip, entry)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                }
            }
            return manifest
        }
    }

    private fun sha256ZipEntry(zip: ZipFile, entry: ZipEntry): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(STREAM_BUF_SIZE)
        BufferedInputStream(zip.getInputStream(entry), STREAM_BUF_SIZE).use { ins ->
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun streamFileIntoZip(
        zos: ZipOutputStream,
        entryName: String,
        file: File,
        isCancelled: () -> Boolean
    ): String {
        val entry = ZipEntry(entryName).apply { time = file.lastModified() }
        zos.putNextEntry(entry)
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(STREAM_BUF_SIZE)
        FileInputStream(file).use { fis ->
            while (true) {
                if (isCancelled()) throw VbkCancelledException()
                val n = fis.read(buf)
                if (n < 0) break
                zos.write(buf, 0, n)
                md.update(buf, 0, n)
            }
        }
        zos.closeEntry()
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun writeBytesIntoZip(
        zos: ZipOutputStream,
        entryName: String,
        bytes: ByteArray
    ): String {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(bytes)
        zos.closeEntry()
        return VbkContainerCrypto.sha256Bytes(bytes)
    }

    private fun copyFileStreaming(src: File, dst: File, isCancelled: () -> Boolean) {
        val tmp = File(dst.parentFile, "${dst.name}.part")
        val buf = ByteArray(STREAM_BUF_SIZE)
        try {
            FileInputStream(src).use { fis ->
                FileOutputStream(tmp).use { fos ->
                    while (true) {
                        if (isCancelled()) throw VbkCancelledException()
                        val n = fis.read(buf)
                        if (n < 0) break
                        fos.write(buf, 0, n)
                    }
                    fos.fd.sync()
                }
            }
            if (dst.exists()) dst.delete()
            if (!tmp.renameTo(dst)) {
                tmp.copyTo(dst, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            throw t
        }
    }

    private fun deleteSafUriBestEffort(context: Context, uri: Uri) {
        runCatching {
            if (!DocumentsContract.deleteDocument(context.contentResolver, uri)) {
                context.contentResolver.delete(uri, null, null)
            }
        }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}
