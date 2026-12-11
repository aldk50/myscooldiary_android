package by.myscooldiary.app.data

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class StoredCredentials(val login: String, val password: String)

/**
 * Stores the parent account login/password as ciphertext in private prefs.
 * The AES key lives in Android Keystore (StrongBox/TEE where available) and
 * the ciphertext is additionally bound to the device via AES-GCM AAD, so it
 * cannot be decrypted on another device. No plaintext fallback is used.
 */
class CredentialStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("myscooldiary_credentials", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val deviceAad: ByteArray = buildString {
        append(Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID).orEmpty())
        append('|').append(Build.FINGERPRINT).append('|').append(Build.MODEL)
    }.toByteArray(Charsets.UTF_8)

    fun hasCredentials(): Boolean = prefs.contains(KEY_DATA)

    fun save(login: String, password: String) {
        runCatching {
            val cipher = prepareEncryptCipher()
            cipher.updateAAD(deviceAad)
            val blob = cipher.doFinal(
                json.encodeToString(StoredCredentials(login, password)).toByteArray(Charsets.UTF_8),
            )
            prefs.edit()
                .putString(KEY_DATA, Base64.encodeToString(blob, Base64.NO_WRAP))
                .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .apply()
        }
    }

    fun load(): StoredCredentials? {
        val iv = prefs.getString(KEY_IV, null) ?: return null
        val blob = prefs.getString(KEY_DATA, null) ?: return null
        val cipher = try {
            Cipher.getInstance("AES/GCM/NoPadding").also {
                it.init(
                    Cipher.DECRYPT_MODE,
                    key(),
                    GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)),
                )
                it.updateAAD(deviceAad)
            }
        } catch (e: Exception) {
            clear()
            return null
        }
        return try {
            json.decodeFromString<StoredCredentials>(
                String(cipher.doFinal(Base64.decode(blob, Base64.NO_WRAP)), Charsets.UTF_8),
            )
        } catch (e: KeyPermanentlyInvalidatedException) {
            clear()
            null
        } catch (e: AEADBadTagException) {
            clear()
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun prepareEncryptCipher(): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").also { it.init(Cipher.ENCRYPT_MODE, key()) }

    fun clear() {
        prefs.edit().clear().apply()
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply {
                load(null)
                deleteEntry(KEY_KEY)
            }
        }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(KEY_KEY, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }

        val specBuilder = KeyGenParameterSpec.Builder(
            KEY_KEY,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)

        fun generate(strongBox: Boolean): SecretKey {
            val spec = specBuilder.apply { setIsStrongBoxBacked(strongBox) }.build()
            return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                .apply { init(spec) }
                .generateKey()
        }
        return try {
            generate(strongBox = true)
        } catch (e: StrongBoxUnavailableException) {
            generate(strongBox = false)
        }
    }

    private companion object {
        const val KEY_DATA = "credentials.data"
        const val KEY_IV = "credentials.iv"
        const val KEY_KEY = "myscooldiary_credentials_key"
    }
}
