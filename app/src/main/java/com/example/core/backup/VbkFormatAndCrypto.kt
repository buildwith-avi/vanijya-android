package com.example.core.backup

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

// ============================================================================
// STEP 8A: .vbk CONTAINER FORMAT, MANIFEST & STREAMING AES-256-GCM CRYPTO
// Zero INTERNET permission. Zero logging of passwords, keys, or business data.
// ============================================================================

object VbkConstants {
    const val MAGIC = "VANIJYA-VBK"
    val MAGIC_FRAME_BYTES: ByteArray = "VANIJYA-VBK\u0000".toByteArray(StandardCharsets.US_ASCII) // 12 bytes
    const val CURRENT_FORMAT_VERSION = 1
    const val MAX_HEADER_JSON_BYTES = 64 * 1024

    // Cryptographic parameters (PBKDF2-HMAC-SHA256 >= 600,000 iterations + AES-256-GCM 1 MB chunks)
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
    const val CIPHER_DISPLAY_NAME = "AES-256-GCM"
    const val PBKDF2_ITERATIONS = 600_000
    const val SALT_BYTES = 16
    const val NONCE_BYTES = 12
    const val GCM_TAG_BITS = 128
    const val KEY_BITS = 256
    const val CHUNK_SIZE_BYTES = 1024 * 1024 // 1 MB streaming chunks

    // Standard ZIP entry names inside the .vbk payload
    const val ENTRY_MANIFEST = "manifest.json"
    const val ENTRY_DATA_DB = "data/vanijya_snapshot.db"
    const val ENTRY_SETTINGS = "settings.json"
    const val ENTRY_CHECKSUMS = "checksums.json"
    const val MEDIA_PREFIX = "media/"

    // User-owned media subdirectories included in backups (generated PDFs & caches strictly excluded)
    val INCLUDED_MEDIA_DIRS = listOf(
        "item_images",
        "expense_receipts",
        "supplier_bills",
        "employee_photos",
        "employee_docs",
        "company_media",
        "party_attachments",
        "template_assets"
    )

    val EXCLUDED_DIRS = setOf("exports", "backups", "vbk_staging", "vbk_restore_stage", "cache")

    fun buildBackupFileName(businessName: String, timestampMs: Long = System.currentTimeMillis()): String {
        val cleanName = businessName
            .trim()
            .replace(Regex("[^A-Za-z0-9]+"), "-")
            .trim('-')
            .take(36)
            .ifBlank { "Business" }
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date(timestampMs))
        return "Vanijya-Backup_${cleanName}_${stamp}.vbk"
    }
}

enum class VbkErrorCode(val defaultUserMessage: String) {
    NOT_VANIJYA_FILE("This file is not a valid Vanijya (.vbk) backup."),
    WRONG_PASSWORD_OR_DAMAGED("Wrong password or damaged backup file."),
    CORRUPTED_OR_TRUNCATED("Backup file is corrupted or incomplete. Original data was not changed."),
    NEWER_APP_REQUIRED("This backup was created by a newer version of Vanijya. Please update the app first."),
    DESTINATION_UNAVAILABLE("Selected backup destination is unavailable. Please choose another folder."),
    STORAGE_FULL("Not enough storage space to complete the operation."),
    CANCELLED("Operation cancelled."),
    INTERRUPTED("Operation was interrupted before finishing. Original data remains intact."),
    VALIDATION_FAILED("Backup failed integrity validation. Original data was not changed."),
    UNKNOWN("Backup or restore could not be completed.")
}

class VbkException(
    val code: VbkErrorCode,
    message: String = code.defaultUserMessage,
    cause: Throwable? = null
) : IOException(message, cause)

class VbkCancelledException(message: String = "Operation cancelled") :
    IOException(message)

enum class PasswordStrength(val label: String, val score: Float) {
    EMPTY("Enter a password", 0f),
    WEAK("Weak", 0.33f),
    FAIR("Fair", 0.66f),
    STRONG("Strong", 1.0f)
}

object PasswordStrengthEvaluator {
    fun evaluate(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength.EMPTY
        var points = 0
        if (password.length >= 8) points++
        if (password.length >= 12) points++
        if (password.any { it.isLowerCase() } && password.any { it.isUpperCase() }) points++
        if (password.any { it.isDigit() }) points++
        if (password.any { !it.isLetterOrDigit() }) points++
        return when {
            password.length < 6 || points <= 1 -> PasswordStrength.WEAK
            points <= 3 -> PasswordStrength.FAIR
            else -> PasswordStrength.STRONG
        }
    }
}

/**
 * Minimal unencrypted public header stored at byte 0 of every `.vbk` file.
 * Contains ONLY container magic, format version, and encryption metadata so the app can prompt
 * for a password before decrypting, without exposing any business data.
 */
data class VbkPublicHeader(
    val magic: String = VbkConstants.MAGIC,
    val formatVersion: Int = VbkConstants.CURRENT_FORMAT_VERSION,
    val encrypted: Boolean = false,
    val cipher: String = VbkConstants.CIPHER_DISPLAY_NAME,
    val kdf: String = VbkConstants.KDF_ALGORITHM,
    val saltBase64: String = "",
    val iterations: Int = VbkConstants.PBKDF2_ITERATIONS,
    val nonceSize: Int = VbkConstants.NONCE_BYTES,
    val chunkSize: Int = VbkConstants.CHUNK_SIZE_BYTES
) {
    fun toJsonString(): String = JSONObject().apply {
        put("magic", magic)
        put("formatVersion", formatVersion)
        put("encrypted", encrypted)
        if (encrypted) {
            put("cipher", cipher)
            put("kdf", kdf)
            put("saltBase64", saltBase64)
            put("iterations", iterations)
            put("nonceSize", nonceSize)
            put("chunkSize", chunkSize)
        }
    }.toString()

    companion object {
        fun fromJsonString(json: String): VbkPublicHeader {
            val obj = try {
                JSONObject(json)
            } catch (e: Exception) {
                throw VbkException(VbkErrorCode.NOT_VANIJYA_FILE, cause = e)
            }
            val magic = obj.optString("magic", "")
            if (magic != VbkConstants.MAGIC) {
                throw VbkException(VbkErrorCode.NOT_VANIJYA_FILE)
            }
            val formatVersion = obj.optInt("formatVersion", -1)
            if (formatVersion <= 0) {
                throw VbkException(VbkErrorCode.NOT_VANIJYA_FILE)
            }
            if (formatVersion > VbkConstants.CURRENT_FORMAT_VERSION) {
                throw VbkException(VbkErrorCode.NEWER_APP_REQUIRED)
            }
            val encrypted = obj.optBoolean("encrypted", false)
            return VbkPublicHeader(
                magic = magic,
                formatVersion = formatVersion,
                encrypted = encrypted,
                cipher = obj.optString("cipher", VbkConstants.CIPHER_DISPLAY_NAME),
                kdf = obj.optString("kdf", VbkConstants.KDF_ALGORITHM),
                saltBase64 = obj.optString("saltBase64", ""),
                iterations = obj.optInt("iterations", VbkConstants.PBKDF2_ITERATIONS),
                nonceSize = obj.optInt("nonceSize", VbkConstants.NONCE_BYTES),
                chunkSize = obj.optInt("chunkSize", VbkConstants.CHUNK_SIZE_BYTES)
            )
        }
    }
}

data class VbkCompanySummary(
    val id: String,
    val businessName: String,
    val legalName: String = "",
    val gstin: String = ""
)

data class VbkAreaCounts(
    val companies: Long = 0L,
    val parties: Long = 0L,
    val items: Long = 0L,
    val documents: Long = 0L,
    val payments: Long = 0L,
    val expenses: Long = 0L,
    val employees: Long = 0L,
    val payrollRuns: Long = 0L,
    val fixedAssets: Long = 0L,
    val gstSnapshots: Long = 0L,
    val tdsTcsEntries: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("companies", companies)
        put("parties", parties)
        put("items", items)
        put("documents", documents)
        put("payments", payments)
        put("expenses", expenses)
        put("employees", employees)
        put("payrollRuns", payrollRuns)
        put("fixedAssets", fixedAssets)
        put("gstSnapshots", gstSnapshots)
        put("tdsTcsEntries", tdsTcsEntries)
    }

    companion object {
        fun fromJson(obj: JSONObject?): VbkAreaCounts {
            if (obj == null) return VbkAreaCounts()
            return VbkAreaCounts(
                companies = obj.optLong("companies", 0L),
                parties = obj.optLong("parties", 0L),
                items = obj.optLong("items", 0L),
                documents = obj.optLong("documents", 0L),
                payments = obj.optLong("payments", 0L),
                expenses = obj.optLong("expenses", 0L),
                employees = obj.optLong("employees", 0L),
                payrollRuns = obj.optLong("payrollRuns", 0L),
                fixedAssets = obj.optLong("fixedAssets", 0L),
                gstSnapshots = obj.optLong("gstSnapshots", 0L),
                tdsTcsEntries = obj.optLong("tdsTcsEntries", 0L)
            )
        }
    }
}

data class VbkEncryptionInfo(
    val encrypted: Boolean,
    val algorithm: String,
    val kdf: String,
    val saltBase64: String,
    val iterationCount: Int,
    val nonceSize: Int,
    val chunkSize: Int
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("encrypted", encrypted)
        put("algorithm", algorithm)
        put("kdf", kdf)
        put("saltBase64", saltBase64)
        put("iterationCount", iterationCount)
        put("nonceSize", nonceSize)
        put("chunkSize", chunkSize)
    }

    companion object {
        fun fromJson(obj: JSONObject?): VbkEncryptionInfo {
            if (obj == null) {
                return VbkEncryptionInfo(false, "NONE", "NONE", "", 0, 0, VbkConstants.CHUNK_SIZE_BYTES)
            }
            return VbkEncryptionInfo(
                encrypted = obj.optBoolean("encrypted", false),
                algorithm = obj.optString("algorithm", "NONE"),
                kdf = obj.optString("kdf", "NONE"),
                saltBase64 = obj.optString("saltBase64", ""),
                iterationCount = obj.optInt("iterationCount", 0),
                nonceSize = obj.optInt("nonceSize", 0),
                chunkSize = obj.optInt("chunkSize", VbkConstants.CHUNK_SIZE_BYTES)
            )
        }
    }
}

/**
 * Full manifest stored inside the ZIP payload at `manifest.json`.
 */
data class VbkManifest(
    val magic: String = VbkConstants.MAGIC,
    val formatVersion: Int = VbkConstants.CURRENT_FORMAT_VERSION,
    val appVersionName: String,
    val appVersionCode: Int,
    val dbSchemaVersion: Int,
    val createdAtUtc: String,
    val createdAtLocal: String,
    val createdAtMs: Long,
    val deviceModel: String,
    val companies: List<VbkCompanySummary>,
    val financialYear: String,
    val tableCounts: Map<String, Long>,
    val areaCounts: VbkAreaCounts,
    val mediaCount: Int,
    val mediaTotalBytes: Long,
    val includeMedia: Boolean,
    val encryptionInfo: VbkEncryptionInfo,
    val entryChecksums: Map<String, String>
) {
    val totalRecords: Long get() = tableCounts.values.sum()

    fun toJsonString(): String = JSONObject().apply {
        put("magic", magic)
        put("formatVersion", formatVersion)
        put("appVersionName", appVersionName)
        put("appVersionCode", appVersionCode)
        put("dbSchemaVersion", dbSchemaVersion)
        put("createdAtUtc", createdAtUtc)
        put("createdAtLocal", createdAtLocal)
        put("createdAtMs", createdAtMs)
        put("deviceModel", deviceModel)
        put("companies", JSONArray().apply {
            companies.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("businessName", c.businessName)
                    put("legalName", c.legalName)
                    put("gstin", c.gstin)
                })
            }
        })
        put("financialYear", financialYear)
        put("tableCounts", JSONObject().apply {
            tableCounts.toSortedMap().forEach { (k, v) -> put(k, v) }
        })
        put("areaCounts", areaCounts.toJson())
        put("mediaCount", mediaCount)
        put("mediaTotalBytes", mediaTotalBytes)
        put("includeMedia", includeMedia)
        put("encryptionInfo", encryptionInfo.toJson())
        put("entryChecksums", JSONObject().apply {
            entryChecksums.toSortedMap().forEach { (k, v) -> put(k, v) }
        })
    }.toString(2)

    companion object {
        fun fromJsonString(json: String): VbkManifest {
            val obj = try {
                JSONObject(json)
            } catch (e: Exception) {
                throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
            }
            val magic = obj.optString("magic", "")
            if (magic != VbkConstants.MAGIC) {
                throw VbkException(VbkErrorCode.NOT_VANIJYA_FILE)
            }
            val companiesArr = obj.optJSONArray("companies") ?: JSONArray()
            val companies = buildList {
                for (i in 0 until companiesArr.length()) {
                    val c = companiesArr.optJSONObject(i) ?: continue
                    add(
                        VbkCompanySummary(
                            id = c.optString("id", ""),
                            businessName = c.optString("businessName", ""),
                            legalName = c.optString("legalName", ""),
                            gstin = c.optString("gstin", "")
                        )
                    )
                }
            }
            val tableCountsObj = obj.optJSONObject("tableCounts") ?: JSONObject()
            val tableCounts = linkedMapOf<String, Long>()
            tableCountsObj.keys().forEach { k -> tableCounts[k] = tableCountsObj.optLong(k, 0L) }

            val checksumsObj = obj.optJSONObject("entryChecksums") ?: JSONObject()
            val entryChecksums = linkedMapOf<String, String>()
            checksumsObj.keys().forEach { k -> entryChecksums[k] = checksumsObj.optString(k, "") }

            return VbkManifest(
                magic = magic,
                formatVersion = obj.optInt("formatVersion", VbkConstants.CURRENT_FORMAT_VERSION),
                appVersionName = obj.optString("appVersionName", "1.0.0"),
                appVersionCode = obj.optInt("appVersionCode", 1),
                dbSchemaVersion = obj.optInt("dbSchemaVersion", 1),
                createdAtUtc = obj.optString("createdAtUtc", ""),
                createdAtLocal = obj.optString("createdAtLocal", ""),
                createdAtMs = obj.optLong("createdAtMs", 0L),
                deviceModel = obj.optString("deviceModel", ""),
                companies = companies,
                financialYear = obj.optString("financialYear", ""),
                tableCounts = tableCounts,
                areaCounts = VbkAreaCounts.fromJson(obj.optJSONObject("areaCounts")),
                mediaCount = obj.optInt("mediaCount", 0),
                mediaTotalBytes = obj.optLong("mediaTotalBytes", 0L),
                includeMedia = obj.optBoolean("includeMedia", true),
                encryptionInfo = VbkEncryptionInfo.fromJson(obj.optJSONObject("encryptionInfo")),
                entryChecksums = entryChecksums
            )
        }
    }
}

/**
 * Chunked streaming AES-256-GCM encryption & `.vbk` framing helper.
 * Supports 500 MB+ files in bounded O(1) memory (~2 MB buffers) without ever loading the payload into RAM.
 */
object VbkContainerCrypto {

    private val secureRandom = SecureRandom()

    fun generateSalt(): ByteArray = ByteArray(VbkConstants.SALT_BYTES).also { secureRandom.nextBytes(it) }

    fun deriveAesKey(password: CharArray, salt: ByteArray, iterations: Int = VbkConstants.PBKDF2_ITERATIONS): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, VbkConstants.KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(VbkConstants.KDF_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            try {
                SecretKeySpec(keyBytes, "AES")
            } finally {
                keyBytes.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }

    /**
     * Reads ONLY the minimal unencrypted public header from the start of a `.vbk` stream.
     * Leaves the underlying [input] positioned immediately at byte 0 of the payload (ZIP or encrypted chunks).
     */
    fun readPublicHeader(input: InputStream): VbkPublicHeader {
        val dis = DataInputStream(input)
        val magicBuf = ByteArray(VbkConstants.MAGIC_FRAME_BYTES.size)
        try {
            dis.readFully(magicBuf)
        } catch (e: EOFException) {
            throw VbkException(VbkErrorCode.NOT_VANIJYA_FILE, cause = e)
        }
        if (!magicBuf.contentEquals(VbkConstants.MAGIC_FRAME_BYTES)) {
            throw VbkException(VbkErrorCode.NOT_VANIJYA_FILE)
        }
        val headerLen = try {
            dis.readInt()
        } catch (e: EOFException) {
            throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
        }
        if (headerLen <= 0 || headerLen > VbkConstants.MAX_HEADER_JSON_BYTES) {
            throw VbkException(VbkErrorCode.NOT_VANIJYA_FILE)
        }
        val jsonBytes = ByteArray(headerLen)
        try {
            dis.readFully(jsonBytes)
        } catch (e: EOFException) {
            throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
        }
        return VbkPublicHeader.fromJsonString(String(jsonBytes, StandardCharsets.UTF_8))
    }

    /**
     * Writes the framed `.vbk` file from a staged plain ZIP payload [plainZipFile] to [output].
     * When [password] is non-null/non-empty, streams 1 MB chunks encrypted with AES-256-GCM
     * using PBKDF2-HMAC-SHA256 (600,000 iterations), fresh random 12-byte nonces, and AAD binding
     * the chunk index and final-chunk marker to thwart truncation, tampering, or reordering.
     */
    fun writeVbkContainer(
        plainZipFile: File,
        output: OutputStream,
        header: VbkPublicHeader,
        password: CharArray? = null,
        isCancelled: () -> Boolean = { false },
        onBytesProcessed: (bytesDone: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ) {
        val totalLen = plainZipFile.length().coerceAtLeast(1L)
        val headerJsonBytes = header.toJsonString().toByteArray(StandardCharsets.UTF_8)
        val dos = DataOutputStream(BufferedOutputStream(output, 64 * 1024))
        dos.write(VbkConstants.MAGIC_FRAME_BYTES)
        dos.writeInt(headerJsonBytes.size)
        dos.write(headerJsonBytes)

        if (!header.encrypted) {
            val buf = ByteArray(64 * 1024)
            var done = 0L
            FileInputStream(plainZipFile).use { fis ->
                while (true) {
                    if (isCancelled()) throw VbkCancelledException()
                    val n = fis.read(buf)
                    if (n < 0) break
                    dos.write(buf, 0, n)
                    done += n
                    onBytesProcessed(done, totalLen)
                }
            }
            dos.flush()
            return
        }

        require(password != null && password.isNotEmpty()) { "Password required for encrypted .vbk container" }
        val salt = Base64.decode(header.saltBase64, Base64.NO_WRAP)
        val key = deriveAesKey(password, salt, header.iterations)
        val chunkSize = header.chunkSize.coerceIn(64 * 1024, 4 * 1024 * 1024)
        val chunkBuf = ByteArray(chunkSize)
        val nextProbeBuf = ByteArray(1)
        var chunkIndex = 0
        var done = 0L

        BufferedInputStream(FileInputStream(plainZipFile), 64 * 1024).use { bis ->
            var pendingByte: Int = bis.read()
            while (true) {
                if (isCancelled()) throw VbkCancelledException()
                var filled = 0
                if (pendingByte >= 0) {
                    chunkBuf[0] = pendingByte.toByte()
                    filled = 1
                    pendingByte = -1
                }
                while (filled < chunkSize) {
                    val r = bis.read(chunkBuf, filled, chunkSize - filled)
                    if (r < 0) break
                    filled += r
                }
                if (filled == 0 && chunkIndex > 0) break
                val probeRead = bis.read(nextProbeBuf, 0, 1)
                val isFinal = probeRead < 0
                if (!isFinal) {
                    pendingByte = nextProbeBuf[0].toInt() and 0xFF
                }

                val nonce = ByteArray(header.nonceSize).also { secureRandom.nextBytes(it) }
                val cipher = Cipher.getInstance(VbkConstants.CIPHER_ALGORITHM)
                cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(VbkConstants.GCM_TAG_BITS, nonce))
                cipher.updateAAD(buildChunkAad(chunkIndex, isFinal))
                val encryptedChunk = cipher.doFinal(chunkBuf, 0, filled)

                dos.writeInt(chunkIndex)
                dos.writeByte(if (isFinal) 1 else 0)
                dos.write(nonce)
                dos.writeInt(encryptedChunk.size)
                dos.write(encryptedChunk)

                done += filled
                onBytesProcessed(done, totalLen)
                chunkIndex++
                if (isFinal) break
            }
        }
        dos.flush()
    }

    /**
     * Reads a `.vbk` file from [input], verifies header + decrypts (if encrypted) in streaming chunks,
     * and writes the verified raw ZIP archive to [destPlainZipFile].
     * Never exposes internal crypto reasons on failure — throws [VbkException] with
     * [VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED] or [VbkErrorCode.CORRUPTED_OR_TRUNCATED].
     */
    fun unpackVbkPayloadToZip(
        input: InputStream,
        destPlainZipFile: File,
        password: CharArray? = null,
        isCancelled: () -> Boolean = { false },
        onBytesWritten: (Long) -> Unit = {}
    ): VbkPublicHeader {
        val bis = BufferedInputStream(input, 64 * 1024)
        val header = readPublicHeader(bis)

        if (!header.encrypted) {
            val buf = ByteArray(64 * 1024)
            var total = 0L
            BufferedOutputStream(FileOutputStream(destPlainZipFile), 64 * 1024).use { bos ->
                while (true) {
                    if (isCancelled()) throw VbkCancelledException()
                    val n = bis.read(buf)
                    if (n < 0) break
                    bos.write(buf, 0, n)
                    total += n
                    onBytesWritten(total)
                }
                bos.flush()
            }
            if (total < 22L) {
                throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
            }
            return header
        }

        if (password == null || password.isEmpty()) {
            throw VbkException(VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED)
        }
        val salt = try {
            Base64.decode(header.saltBase64, Base64.NO_WRAP)
        } catch (e: Exception) {
            throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
        }
        val key = deriveAesKey(password, salt, header.iterations)
        val dis = DataInputStream(bis)
        val nonce = ByteArray(header.nonceSize)
        var expectedIndex = 0
        var totalWritten = 0L
        var sawFinalChunk = false

        BufferedOutputStream(FileOutputStream(destPlainZipFile), 64 * 1024).use { bos ->
            while (true) {
                if (isCancelled()) throw VbkCancelledException()
                val chunkIndex = try {
                    dis.readInt()
                } catch (_: EOFException) {
                    break
                }
                if (chunkIndex != expectedIndex) {
                    throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                }
                val finalFlagByte = try {
                    dis.readUnsignedByte()
                } catch (e: EOFException) {
                    throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
                }
                val isFinal = when (finalFlagByte) {
                    0 -> false
                    1 -> true
                    else -> throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                }
                val cipherLen = try {
                    dis.readFully(nonce)
                    dis.readInt()
                } catch (e: EOFException) {
                    throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
                }
                if (cipherLen < 16 || cipherLen > header.chunkSize + 64) {
                    throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                }
                val cipherBytes = ByteArray(cipherLen)
                try {
                    dis.readFully(cipherBytes)
                } catch (e: EOFException) {
                    throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
                }

                val plainChunk = try {
                    val cipher = Cipher.getInstance(VbkConstants.CIPHER_ALGORITHM)
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(VbkConstants.GCM_TAG_BITS, nonce))
                    cipher.updateAAD(buildChunkAad(chunkIndex, isFinal))
                    cipher.doFinal(cipherBytes)
                } catch (e: AEADBadTagException) {
                    throw VbkException(VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED, cause = e)
                } catch (e: GeneralSecurityException) {
                    throw VbkException(VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED, cause = e)
                }

                bos.write(plainChunk)
                totalWritten += plainChunk.size
                onBytesWritten(totalWritten)
                expectedIndex++
                if (isFinal) {
                    sawFinalChunk = true
                    break
                }
            }
            bos.flush()
        }

        // Trailing garbage or missing final chunk indicates truncation or corruption
        if (!sawFinalChunk || bis.read() != -1) {
            throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
        }
        return header
    }

    private fun buildChunkAad(chunkIndex: Int, isFinal: Boolean): ByteArray {
        return ByteBuffer.allocate(VbkConstants.MAGIC_FRAME_BYTES.size + 5)
            .put(VbkConstants.MAGIC_FRAME_BYTES)
            .putInt(chunkIndex)
            .put(if (isFinal) 1.toByte() else 0.toByte())
            .array()
    }

    fun sha256File(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        FileInputStream(file).use { fis ->
            while (true) {
                val n = fis.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun sha256Bytes(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(bytes).joinToString("") { "%02x".format(it) }
    }

    /**
     * Overwrites sensitive temporary plain SQLite files with zeros before unlinking.
     */
    fun secureDeleteFile(file: File?) {
        if (file == null || !file.exists()) return
        runCatching {
            if (file.isFile) {
                val len = file.length()
                if (len in 1..(64L * 1024L * 1024L)) {
                    RandomAccessFile(file, "rw").use { raf ->
                        val zeros = ByteArray(64 * 1024)
                        var remaining = len
                        raf.seek(0L)
                        while (remaining > 0L) {
                            val toWrite = minOf(remaining, zeros.size.toLong()).toInt()
                            raf.write(zeros, 0, toWrite)
                            remaining -= toWrite
                        }
                        raf.fd.sync()
                    }
                }
            }
        }
        runCatching { file.delete() }
    }

    fun secureDeleteDirectory(dir: File?) {
        if (dir == null || !dir.exists()) return
        dir.walkBottomUp().forEach { f ->
            if (f.isFile) secureDeleteFile(f) else runCatching { f.delete() }
        }
    }
}
