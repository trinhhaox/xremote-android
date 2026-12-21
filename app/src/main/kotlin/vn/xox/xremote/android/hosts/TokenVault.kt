package vn.xox.xremote.android.hosts

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import vn.xox.xremote.core.HostAddress

/**
 * Keeps LAN access codes encrypted with an Android Keystore key (AES-GCM), keyed by the host origin.
 * Session code reads the code with [token]; nothing here ever logs a value.
 */
class TokenVault private constructor(private val prefs: SharedPreferences) {

    fun token(address: HostAddress): String? = token(address.origin)

    fun token(origin: String): String? {
        val stored = prefs.getString(origin, null) ?: return null
        return try {
            val bytes = Base64.decode(stored, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
            String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            // The key was lost (for example a restored device); the code has to be entered again.
            prefs.edit().remove(origin).apply()
            null
        } catch (_: IllegalArgumentException) {
            prefs.edit().remove(origin).apply()
            null
        }
    }

    fun save(origin: String, token: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.iv + cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(origin, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    fun remove(origin: String) {
        prefs.edit().remove(origin).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        private const val KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "xremote.access-codes"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128

        fun from(context: Context): TokenVault =
            TokenVault(context.applicationContext.getSharedPreferences("xremote_codes", Context.MODE_PRIVATE))
    }
}
