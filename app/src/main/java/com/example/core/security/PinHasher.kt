package com.example.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Generates salted slow cryptographic hashes (PBKDF2-HMAC-SHA256) for 6-digit app PINs
 * and local user switch PINs.
 *
 * Format:
 * - Current (v2): `v2:<iterations>:<hex>` with 100,000 PBKDF2-HMAC-SHA256 iterations
 * - Legacy (v1): raw `<hex>` using 12,000 PBKDF2-HMAC-SHA256 iterations (transparently verified)
 */
object PinHasher {

    const val CURRENT_ITERATIONS = 100_000
    private const val LEGACY_ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256
    private const val V2_PREFIX = "v2:"

    data class SaltedPin(val hashHex: String, val saltHex: String)

    fun hashPin(
        pin: String,
        saltHex: String = generateSaltHex(),
        iterations: Int = CURRENT_ITERATIONS
    ): SaltedPin {
        val saltBytes = hexToBytes(saltHex)
        val derivedHex = derivePbkdf2Hex(pin, saltBytes, iterations)
        val encoded = if (iterations == LEGACY_ITERATIONS) {
            derivedHex
        } else {
            "$V2_PREFIX$iterations:$derivedHex"
        }
        return SaltedPin(hashHex = encoded, saltHex = saltHex)
    }

    fun verifyPin(inputPin: String, expectedHashHex: String, saltHex: String): Boolean {
        if (inputPin.length != 6 || expectedHashHex.isBlank() || saltHex.isBlank()) return false
        val saltBytes = hexToBytes(saltHex)
        val (iterations, expectedHex) = parseStoredHash(expectedHashHex) ?: return false
        val computedHex = derivePbkdf2Hex(inputPin, saltBytes, iterations)
        return MessageDigest.isEqual(
            computedHex.toByteArray(Charsets.UTF_8),
            expectedHex.toByteArray(Charsets.UTF_8)
        )
    }

    fun isLegacyHash(storedHash: String): Boolean = !storedHash.startsWith(V2_PREFIX)

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytesToHex(bytes)
    }

    private fun parseStoredHash(stored: String): Pair<Int, String>? {
        return if (stored.startsWith(V2_PREFIX)) {
            val parts = stored.split(":")
            if (parts.size != 3) return null
            val iters = parts[1].toIntOrNull()?.takeIf { it >= 10_000 } ?: return null
            iters to parts[2]
        } else {
            LEGACY_ITERATIONS to stored
        }
    }

    private fun derivePbkdf2Hex(pin: String, saltBytes: ByteArray, iterations: Int): String {
        val pinChars = pin.toCharArray()
        val spec = PBEKeySpec(pinChars, saltBytes, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hashBytes = factory.generateSecret(spec).encoded
            try {
                bytesToHex(hashBytes)
            } finally {
                Arrays.fill(hashBytes, 0.toByte())
            }
        } finally {
            spec.clearPassword()
            Arrays.fill(pinChars, '\u0000')
        }
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = if (hex.length % 2 == 0) hex else "0$hex"
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
