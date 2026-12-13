package com.example.core.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.annotation.VisibleForTesting
import androidx.sqlite.db.SupportSQLiteOpenHelper
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Typed exception raised on real Android devices when Android Keystore cannot generate or unwrap
 * the local SQLCipher vault key. Caught during startup so the user sees the friendly recovery
 * screen (Retry / Restore from Backup / Reset) instead of a crash or half-created database.
 */
class VaultKeystoreException(
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * Manages the 256-bit SQLCipher database encryption key wrapped by an AES-256-GCM master key
 * stored inside the hardware-backed Android Keystore.
 */
object KeystoreSqlCipherManager {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "vanijya_sqlcipher_master_key_v1"
    private const val PREFS_NAME = "vanijya_vault_keystore_prefs"
    private const val PREF_ENCRYPTED_PASSPHRASE = "encrypted_db_passphrase"
    private const val PREF_IV = "encrypted_db_iv"
    private const val PREF_ROBOLECTRIC_FALLBACK = "fallback_test_key"
    private const val GCM_TAG_BITS = 128

    /**
     * Test hook for deterministic Keystore failure verification under Robolectric.
     * Always null in production builds.
     */
    @VisibleForTesting
    @Volatile
    var testKeystoreFailureOverride: Throwable? = null

    private fun isRobolectricRuntime(): Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    /**
     * Loads the native `sqlcipher` library and returns an encrypted [SupportSQLiteOpenHelper.Factory].
     */
    fun createEncryptedOpenHelperFactory(context: Context): SupportSQLiteOpenHelper.Factory {
        val passphraseBytes = getOrCreateDatabasePassphrase(context)
        System.loadLibrary("sqlcipher")
        return SupportOpenHelperFactory(passphraseBytes)
    }

    @Synchronized
    fun getOrCreateDatabasePassphrase(context: Context): ByteArray {
        testKeystoreFailureOverride?.let { simulated ->
            throw VaultKeystoreException(
                "Secure storage key could not be accessed. Tap Retry or restore from a backup.",
                simulated
            )
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existingCiphertext = prefs.getString(PREF_ENCRYPTED_PASSPHRASE, null)
        val existingIv = prefs.getString(PREF_IV, null)

        return try {
            val secretKey = getOrCreateSecretKey()
            if (existingCiphertext != null && existingIv != null) {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                val ivBytes = Base64.decode(existingIv, Base64.NO_WRAP)
                val cipherBytes = Base64.decode(existingCiphertext, Base64.NO_WRAP)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, ivBytes))
                cipher.doFinal(cipherBytes)
            } else {
                val rawPassphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val ivBytes = cipher.iv
                val encryptedBytes = cipher.doFinal(rawPassphrase)

                prefs.edit()
                    .putString(PREF_ENCRYPTED_PASSPHRASE, Base64.encodeToString(encryptedBytes, Base64.NO_WRAP))
                    .putString(PREF_IV, Base64.encodeToString(ivBytes, Base64.NO_WRAP))
                    .remove(PREF_ROBOLECTRIC_FALLBACK)
                    .commit()
                rawPassphrase
            }
        } catch (e: Exception) {
            if (isRobolectricRuntime()) {
                // Strictly restricted to Robolectric JVM tests where AndroidKeyStore is stubbed
                val fallbackKey = prefs.getString(PREF_ROBOLECTRIC_FALLBACK, null)
                if (fallbackKey != null) {
                    Base64.decode(fallbackKey, Base64.NO_WRAP)
                } else {
                    val generated = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    prefs.edit()
                        .putString(PREF_ROBOLECTRIC_FALLBACK, Base64.encodeToString(generated, Base64.NO_WRAP))
                        .commit()
                    generated
                }
            } else {
                throw VaultKeystoreException(
                    "Android Keystore could not open the local vault key. Please retry, restore from a backup, or reset the vault.",
                    e
                )
            }
        }
    }

    /**
     * Removes the wrapped database passphrase preferences and deletes the Android Keystore alias.
     * Used during confirmed Reset App or Corrupted Vault Reset so the next launch behaves like
     * a brand-new install.
     */
    @Synchronized
    fun clearVaultKey(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
        }
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
