package com.example.core.pdf

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin, zero-dependency streaming ZIP archive writer supporting:
 *  - Standard unencrypted streaming ZIP ([ZipOutputStream]) when password is blank
 *  - WinZip AES-256 (AE-2, Extra Field 0x9901, PBKDF2-HMAC-SHA1 + AES-256-CTR + HMAC-SHA1-80)
 *    streaming directly to disk in O(1) memory when a password is supplied.
 *
 * Compatible with 7-Zip, WinZip, macOS Archive Utility, and Android archive managers.
 * Verified via [VanijyaAesZipReader] in automated tests.
 */
class VanijyaStreamingZipWriter(
    outputFile: File,
    private val password: String? = null
) : Closeable {

    private val useAes: Boolean = !password.isNullOrBlank()
    private val rawOut: CountingOutputStream = CountingOutputStream(BufferedOutputStream(FileOutputStream(outputFile), 65536))
    private val plainZip: ZipOutputStream? = if (!useAes) ZipOutputStream(rawOut) else null
    private val aesRecords = mutableListOf<AesCentralDirRecord>()
    private val secureRandom = SecureRandom()
    private var closed = false

    fun addFileEntry(
        zipPath: String,
        sourceFile: File,
        isCancelled: () -> Boolean = { false }
    ) {
        BufferedInputStream(FileInputStream(sourceFile), 32768).use { input ->
            addStreamEntry(zipPath, input, isCancelled)
        }
    }

    fun addBytesEntry(
        zipPath: String,
        bytes: ByteArray,
        isCancelled: () -> Boolean = { false }
    ) {
        addStreamEntry(zipPath, bytes.inputStream(), isCancelled)
    }

    fun addStreamEntry(
        zipPath: String,
        input: InputStream,
        isCancelled: () -> Boolean = { false }
    ) {
        val normalized = zipPath.replace('\\', '/').trimStart('/')
        if (!useAes) {
            val zos = plainZip!!
            zos.putNextEntry(ZipEntry(normalized))
            val buf = ByteArray(32768)
            while (true) {
                if (isCancelled()) throw CaPackCancelledException()
                val read = input.read(buf)
                if (read <= 0) break
                zos.write(buf, 0, read)
            }
            zos.closeEntry()
            return
        }

        // WinZip AES-256 (AE-2, Extra Field 0x9901) streaming write with Data Descriptor (bit 3)
        val nameBytes = normalized.toByteArray(StandardCharsets.UTF_8)
        val localHeaderOffset = rawOut.bytesWritten
        val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
        val derived = deriveWinZipAes256Keys(password!!.toCharArray(), salt)

        val extraField = buildAesExtraField()
        val gpFlags = 0x0001 or 0x0008 or 0x0800 // Encrypted + Data Descriptor + UTF-8

        // Local File Header (30 bytes + name + extra)
        val lfh = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x04034b50) // Signature
            putShort(51)       // Version needed (5.1 for AES)
            putShort(gpFlags.toShort())
            putShort(99)       // Compression method 99 = WinZip AES
            putShort(0)        // Mod time
            putShort(0x5421)   // Mod date
            putInt(0)          // CRC-32 = 0 for AE-2
            putInt(0)          // Compressed size (in Data Descriptor)
            putInt(0)          // Uncompressed size (in Data Descriptor)
            putShort(nameBytes.size.toShort())
            putShort(extraField.size.toShort())
        }.array()
        rawOut.write(lfh)
        rawOut.write(nameBytes)
        rawOut.write(extraField)

        val payloadStart = rawOut.bytesWritten
        // AES header inside data stream: 16-byte salt + 2-byte password verification value
        rawOut.write(salt)
        rawOut.write(derived.pwdVerify)

        val cipher = Cipher.getInstance("AES/ECB/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(derived.aesKey, "AES"))
        }
        val hmac = Mac.getInstance("HmacSHA1").apply {
            init(SecretKeySpec(derived.hmacKey, "HmacSHA1"))
        }
        val ctr = WinZipAesCtrStream(cipher)
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true) // raw deflate

        val inBuf = ByteArray(16384)
        val defBuf = ByteArray(16384)
        var uncompressedBytes = 0L

        try {
            while (true) {
                if (isCancelled()) throw CaPackCancelledException()
                val read = input.read(inBuf)
                if (read <= 0) break
                uncompressedBytes += read.toLong()
                deflater.setInput(inBuf, 0, read)
                while (!deflater.needsInput()) {
                    val cLen = deflater.deflate(defBuf, 0, defBuf.size)
                    if (cLen > 0) {
                        ctr.cryptInPlace(defBuf, 0, cLen)
                        hmac.update(defBuf, 0, cLen)
                        rawOut.write(defBuf, 0, cLen)
                    }
                }
            }
            deflater.finish()
            while (!deflater.finished()) {
                if (isCancelled()) throw CaPackCancelledException()
                val cLen = deflater.deflate(defBuf, 0, defBuf.size)
                if (cLen > 0) {
                    ctr.cryptInPlace(defBuf, 0, cLen)
                    hmac.update(defBuf, 0, cLen)
                    rawOut.write(defBuf, 0, cLen)
                }
            }
        } finally {
            deflater.end()
        }

        // 10-byte HMAC-SHA1-80 authentication tag
        val authCode = hmac.doFinal().copyOf(10)
        rawOut.write(authCode)

        val compressedPayloadBytes = rawOut.bytesWritten - payloadStart

        // Data Descriptor (16 bytes)
        val dd = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x08074b50)
            putInt(0) // AE-2 CRC is 0
            putInt(compressedPayloadBytes.toInt())
            putInt(uncompressedBytes.toInt())
        }.array()
        rawOut.write(dd)

        aesRecords += AesCentralDirRecord(
            nameBytes = nameBytes,
            extraField = extraField,
            gpFlags = gpFlags,
            compressedSize = compressedPayloadBytes,
            uncompressedSize = uncompressedBytes,
            localHeaderOffset = localHeaderOffset
        )
    }

    override fun close() {
        if (closed) return
        closed = true
        if (!useAes) {
            plainZip?.close()
            return
        }
        try {
            val cdStart = rawOut.bytesWritten
            aesRecords.forEach { rec ->
                val cdh = ByteBuffer.allocate(46).order(ByteOrder.LITTLE_ENDIAN).apply {
                    putInt(0x02014b50) // Central dir header signature
                    putShort(51)       // Version made by
                    putShort(51)       // Version needed
                    putShort(rec.gpFlags.toShort())
                    putShort(99)       // Method 99 = AES
                    putShort(0)        // Mod time
                    putShort(0x5421)   // Mod date
                    putInt(0)          // CRC-32 = 0 (AE-2)
                    putInt(rec.compressedSize.toInt())
                    putInt(rec.uncompressedSize.toInt())
                    putShort(rec.nameBytes.size.toShort())
                    putShort(rec.extraField.size.toShort())
                    putShort(0)        // Comment length
                    putShort(0)        // Disk number start
                    putShort(0)        // Internal attrs
                    putInt(0)          // External attrs
                    putInt(rec.localHeaderOffset.toInt())
                }.array()
                rawOut.write(cdh)
                rawOut.write(rec.nameBytes)
                rawOut.write(rec.extraField)
            }
            val cdSize = rawOut.bytesWritten - cdStart

            // End of Central Directory (22 bytes)
            val eocd = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(0x06054b50)
                putShort(0)
                putShort(0)
                putShort(aesRecords.size.toShort())
                putShort(aesRecords.size.toShort())
                putInt(cdSize.toInt())
                putInt(cdStart.toInt())
                putShort(0)
            }.array()
            rawOut.write(eocd)
            rawOut.flush()
        } finally {
            rawOut.close()
        }
    }

    private fun buildAesExtraField(): ByteArray =
        ByteBuffer.allocate(11).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0x9901.toShort()) // WinZip AES Extra Field Header ID
            putShort(7)                // Data size = 7 bytes
            putShort(2)                // AE-2 (CRC-32 set to 0)
            put('A'.code.toByte())     // Vendor ID "AE"
            put('E'.code.toByte())
            put(3.toByte())            // AES strength: 3 = 256-bit
            putShort(8)                // Actual compression method = 8 (DEFLATE)
        }.array()

    private class AesCentralDirRecord(
        val nameBytes: ByteArray,
        val extraField: ByteArray,
        val gpFlags: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long
    )

    private class CountingOutputStream(private val delegate: OutputStream) : OutputStream() {
        var bytesWritten: Long = 0L
            private set

        override fun write(b: Int) {
            delegate.write(b)
            bytesWritten++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            bytesWritten += len.toLong()
        }

        override fun flush() = delegate.flush()
        override fun close() = delegate.close()
    }
}

class CaPackCancelledException : RuntimeException("CA Pack build cancelled by user")

internal data class WinZipAesKeys(
    val aesKey: ByteArray,
    val hmacKey: ByteArray,
    val pwdVerify: ByteArray
)

internal fun deriveWinZipAes256Keys(password: CharArray, salt: ByteArray): WinZipAesKeys {
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
    // 32 bytes AES-256 key + 32 bytes HMAC-SHA1 key + 2 bytes password verifier = 66 bytes (528 bits)
    val spec = PBEKeySpec(password, salt, 1000, 66 * 8)
    val keyMaterial = factory.generateSecret(spec).encoded
    return WinZipAesKeys(
        aesKey = keyMaterial.copyOfRange(0, 32),
        hmacKey = keyMaterial.copyOfRange(32, 64),
        pwdVerify = keyMaterial.copyOfRange(64, 66)
    )
}

internal class WinZipAesCtrStream(private val ecbCipher: Cipher) {
    private val counter = ByteArray(16)
    private var keystream = ByteArray(16)
    private var keystreamPos = 16

    private fun nextBlock() {
        // WinZip AES uses little-endian 128-bit counter starting at 1
        var carry = 1
        for (i in 0 until 16) {
            val sum = (counter[i].toInt() and 0xFF) + carry
            counter[i] = (sum and 0xFF).toByte()
            carry = sum ushr 8
            if (carry == 0) break
        }
        keystream = ecbCipher.update(counter) ?: ecbCipher.doFinal(counter)
        keystreamPos = 0
    }

    fun cryptInPlace(data: ByteArray, offset: Int, length: Int) {
        for (i in offset until offset + length) {
            if (keystreamPos >= 16) nextBlock()
            data[i] = (data[i].toInt() xor keystream[keystreamPos++].toInt()).toByte()
        }
    }
}

/**
 * Verifier / Reader for WinZip AES-256 (AE-2) archives created by [VanijyaStreamingZipWriter].
 * Parses the Central Directory, checks password verifier + HMAC-SHA1-80 integrity, and decrypts entries.
 */
object VanijyaAesZipReader {

    data class AesZipEntryInfo(
        val name: String,
        val isEncrypted: Boolean,
        val compressionMethod: Int,
        val compressedSize: Long,
        val uncompressedSize: Long,
        val localHeaderOffset: Long
    )

    fun listEntries(zipFile: File): List<AesZipEntryInfo> {
        RandomAccessFile(zipFile, "r").use { raf ->
            val fileLen = raf.length()
            val searchStart = (fileLen - 65557L).coerceAtLeast(0L)
            val tailLen = (fileLen - searchStart).toInt()
            val tail = ByteArray(tailLen)
            raf.seek(searchStart)
            raf.readFully(tail)

            var eocdIdx = -1
            for (i in tailLen - 22 downTo 0) {
                if (tail[i] == 0x50.toByte() && tail[i + 1] == 0x4b.toByte() &&
                    tail[i + 2] == 0x05.toByte() && tail[i + 3] == 0x06.toByte()
                ) {
                    eocdIdx = i
                    break
                }
            }
            require(eocdIdx >= 0) { "Invalid ZIP: EOCD not found" }
            val bb = ByteBuffer.wrap(tail, eocdIdx, 22).order(ByteOrder.LITTLE_ENDIAN)
            bb.int // signature
            bb.short // disk
            bb.short // start disk
            bb.short // entries on disk
            val totalEntries = bb.short.toInt() and 0xFFFF
            val cdSize = bb.int.toLong() and 0xFFFFFFFFL
            val cdOffset = bb.int.toLong() and 0xFFFFFFFFL

            val cdBytes = ByteArray(cdSize.toInt())
            raf.seek(cdOffset)
            raf.readFully(cdBytes)
            val cdBuf = ByteBuffer.wrap(cdBytes).order(ByteOrder.LITTLE_ENDIAN)

            val result = mutableListOf<AesZipEntryInfo>()
            repeat(totalEntries) {
                val sig = cdBuf.int
                require(sig == 0x02014b50) { "Invalid Central Directory header" }
                cdBuf.short // version made by
                cdBuf.short // version needed
                val flags = cdBuf.short.toInt() and 0xFFFF
                val method = cdBuf.short.toInt() and 0xFFFF
                cdBuf.short // time
                cdBuf.short // date
                cdBuf.int // crc
                val compSize = cdBuf.int.toLong() and 0xFFFFFFFFL
                val uncompSize = cdBuf.int.toLong() and 0xFFFFFFFFL
                val nameLen = cdBuf.short.toInt() and 0xFFFF
                val extraLen = cdBuf.short.toInt() and 0xFFFF
                val commentLen = cdBuf.short.toInt() and 0xFFFF
                cdBuf.short // disk start
                cdBuf.short // internal attr
                cdBuf.int // external attr
                val lfhOffset = cdBuf.int.toLong() and 0xFFFFFFFFL
                val nameArr = ByteArray(nameLen)
                cdBuf.get(nameArr)
                cdBuf.position(cdBuf.position() + extraLen + commentLen)
                result += AesZipEntryInfo(
                    name = String(nameArr, StandardCharsets.UTF_8),
                    isEncrypted = (flags and 0x0001) != 0,
                    compressionMethod = method,
                    compressedSize = compSize,
                    uncompressedSize = uncompSize,
                    localHeaderOffset = lfhOffset
                )
            }
            return result
        }
    }

    fun decryptEntry(zipFile: File, entryName: String, password: String): ByteArray {
        val entry = listEntries(zipFile).firstOrNull { it.name == entryName }
            ?: throw IllegalArgumentException("Entry not found: $entryName")
        require(entry.isEncrypted && entry.compressionMethod == 99) { "Entry is not WinZip AES encrypted" }

        RandomAccessFile(zipFile, "r").use { raf ->
            raf.seek(entry.localHeaderOffset)
            val lfh = ByteArray(30)
            raf.readFully(lfh)
            val lb = ByteBuffer.wrap(lfh).order(ByteOrder.LITTLE_ENDIAN)
            require(lb.int == 0x04034b50) { "Invalid Local File Header" }
            lb.position(26)
            val nameLen = lb.short.toInt() and 0xFFFF
            val extraLen = lb.short.toInt() and 0xFFFF
            raf.seek(entry.localHeaderOffset + 30L + nameLen + extraLen)

            val salt = ByteArray(16)
            val pwdVerify = ByteArray(2)
            raf.readFully(salt)
            raf.readFully(pwdVerify)

            val derived = deriveWinZipAes256Keys(password.toCharArray(), salt)
            if (!pwdVerify.contentEquals(derived.pwdVerify)) {
                throw SecurityException("Invalid ZIP password")
            }

            val encLen = (entry.compressedSize - 16L - 2L - 10L).toInt()
            require(encLen >= 0) { "Corrupt AES payload size" }
            val cipherBytes = ByteArray(encLen)
            raf.readFully(cipherBytes)
            val storedAuth = ByteArray(10)
            raf.readFully(storedAuth)

            val hmac = Mac.getInstance("HmacSHA1").apply {
                init(SecretKeySpec(derived.hmacKey, "HmacSHA1"))
                update(cipherBytes)
            }
            val computedAuth = hmac.doFinal().copyOf(10)
            if (!storedAuth.contentEquals(computedAuth)) {
                throw SecurityException("HMAC authentication failed — wrong password or tampered archive")
            }

            val cipher = Cipher.getInstance("AES/ECB/NoPadding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(derived.aesKey, "AES"))
            }
            WinZipAesCtrStream(cipher).cryptInPlace(cipherBytes, 0, cipherBytes.size)

            val inflater = Inflater(true)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            try {
                inflater.setInput(cipherBytes)
                while (!inflater.finished()) {
                    val count = inflater.inflate(buf)
                    if (count == 0 && inflater.needsInput()) break
                    out.write(buf, 0, count)
                }
            } finally {
                inflater.end()
            }
            return out.toByteArray()
        }
    }
}

/**
 * True O(1)-memory streaming CSV & OpenXML (.xlsx) writers for massive registers (50,000+ rows)
 * so the CA Pack Builder never builds giant in-memory DOMs or hits OutOfMemoryError.
 */
object StreamingTabularFileWriter {

    fun writeCsvStreaming(
        outFile: File,
        headers: List<String>,
        rowCount: Int,
        rowProvider: (index: Int) -> List<String>,
        isCancelled: () -> Boolean = { false }
    ): File {
        BufferedWriter(OutputStreamWriter(BufferedOutputStream(FileOutputStream(outFile), 65536), StandardCharsets.UTF_8)).use { w ->
            w.write(headers.joinToString(",") { escapeCsv(it) })
            w.newLine()
            for (i in 0 until rowCount) {
                if ((i and 0xFF) == 0 && isCancelled()) throw CaPackCancelledException()
                val cells = rowProvider(i)
                w.write(cells.joinToString(",") { escapeCsv(it) })
                w.newLine()
            }
        }
        return outFile
    }

    fun writeXlsxStreaming(
        outFile: File,
        sheetTitle: String,
        headers: List<String>,
        rowCount: Int,
        rowProvider: (index: Int) -> List<Any>,
        isCancelled: () -> Boolean = { false }
    ): File {
        val safeTitle = sheetTitle.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().take(31).ifBlank { "Data" }
        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile), 65536)).use { zos ->
            fun putText(path: String, text: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(text.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
            putText(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""
            )
            putText(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            putText(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="${escapeXml(safeTitle)}" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""
            )
            putText(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""
            )

            // Stream sheet1.xml row-by-row directly into ZipOutputStream (O(1) RAM!)
            zos.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val w = BufferedWriter(OutputStreamWriter(zos, StandardCharsets.UTF_8), 65536)
            w.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            w.write("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
            // Header row (r=1)
            w.write("""<row r="1">""")
            headers.forEachIndexed { colIdx, h ->
                val ref = "${colLetters(colIdx)}1"
                w.write("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(h)}</t></is></c>""")
            }
            w.write("</row>")

            for (i in 0 until rowCount) {
                if ((i and 0xFF) == 0 && isCancelled()) throw CaPackCancelledException()
                val excelRow = i + 2
                w.write("""<row r="$excelRow">""")
                val cells = rowProvider(i)
                cells.forEachIndexed { colIdx, v ->
                    val ref = "${colLetters(colIdx)}$excelRow"
                    when (v) {
                        is Number -> w.write("""<c r="$ref"><v>$v</v></c>""")
                        else -> w.write("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(v.toString())}</t></is></c>""")
                    }
                }
                w.write("</row>")
            }
            w.write("</sheetData></worksheet>")
            w.flush()
            zos.closeEntry()
        }
        return outFile
    }

    private fun escapeCsv(v: String): String =
        if (v.contains(',') || v.contains('"') || v.contains('\n') || v.contains('\r')) {
            "\"${v.replace("\"", "\"\"")}\""
        } else {
            v
        }

    private fun escapeXml(s: String): String = buildString(s.length) {
        s.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n') append(ch)
            }
        }
    }

    private fun colLetters(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }
}
