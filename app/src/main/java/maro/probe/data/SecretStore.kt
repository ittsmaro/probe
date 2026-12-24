package maro.probe.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The user's own key, encrypted with a key held by the Android keystore. The plain key never
 * touches disk and is never logged.
 */
object SecretStore {

    private const val PREFS = "probe_secrets"
    private const val SLOT = "user_key"
    private const val ALIAS = "probe_user_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun has(context: Context): Boolean = prefs(context).contains(SLOT)

    fun save(context: Context, secret: String): Boolean {
        if (secret.isBlank()) return false
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey())
            val encrypted = cipher.doFinal(secret.toByteArray(Charsets.UTF_8))
            val packed = cipher.iv + encrypted
            prefs(context).edit()
                .putString(SLOT, Base64.encodeToString(packed, Base64.NO_WRAP))
                .apply()
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun load(context: Context): String? {
        val packed = prefs(context).getString(SLOT, null) ?: return null
        return try {
            val bytes = Base64.decode(packed, Base64.NO_WRAP)
            if (bytes.size <= IV_BYTES) return null
            val iv = bytes.copyOfRange(0, IV_BYTES)
            val body = bytes.copyOfRange(IV_BYTES, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(body), Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (t: Throwable) {
            null
        }
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(SLOT).apply()
        try {
            keyStore().deleteEntry(ALIAS)
        } catch (ignored: Throwable) {
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun secretKey(): SecretKey {
        val store = keyStore()
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}
