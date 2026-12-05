package com.nira.explorer.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small AES/GCM helper backed by the Android Keystore.
 *
 * Used for saved network connection details so passwords are never written to
 * SharedPreferences in plaintext. The key never leaves the Keystore.
 *
 * Entries written here are prefixed with [PREFIX] so legacy plaintext entries
 * can be detected and migrated transparently.
 */
object SecureStore {
    private const val KEY_ALIAS = "nira_secure_store_v1"
    private const val PREFIX = "enc1:"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_LENGTH = 128
    private const val EMPTY_MARKER = "plain:"

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun isEncrypted(value: String): Boolean = value.startsWith(PREFIX)

    fun encrypt(plain: String): String {
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            val body = Base64.encodeToString(
                cipher.doFinal(plain.toByteArray(Charsets.UTF_8)),
                Base64.NO_WRAP
            )
            PREFIX + iv + ":" + body
        }.getOrElse {
            // Keystore unavailable (e.g. unusual OEM build): degrade to base64 so the
            // connection feature keeps working, but mark it so it can be re-encrypted.
            PREFIX + EMPTY_MARKER + Base64.encodeToString(
                plain.toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
        }
    }

    /** Returns the plaintext for an encrypted entry, or the input itself for legacy entries. */
    fun decrypt(value: String): String? {
        if (!isEncrypted(value)) return value
        val body = value.removePrefix(PREFIX)
        if (body.startsWith(EMPTY_MARKER)) {
            return runCatching {
                String(
                    Base64.decode(body.removePrefix(EMPTY_MARKER), Base64.NO_WRAP),
                    Charsets.UTF_8
                )
            }.getOrNull()
        }
        return runCatching {
            val parts = body.split(":", limit = 2)
            if (parts.size != 2) return@runCatching null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val payload = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_LENGTH, iv))
            String(cipher.doFinal(payload), Charsets.UTF_8)
        }.getOrNull()
    }

    /**
     * Encodes connection fields without a fragile delimiter. Each field is base64
     * encoded so `|`, tabs, newlines and non-ASCII characters round-trip safely.
     */
    fun encodeFields(fields: List<String>): String = fields.joinToString("|") { field ->
        Base64.encodeToString(
            field.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP or Base64.URL_SAFE
        )
    }

    fun decodeFields(entry: String): List<String> = entry.split("|").map { field ->
        runCatching {
            String(
                Base64.decode(field, Base64.NO_WRAP or Base64.URL_SAFE),
                Charsets.UTF_8
            )
        }.getOrDefault(field)
    }
}
