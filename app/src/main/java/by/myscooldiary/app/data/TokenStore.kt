package by.myscooldiary.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Tokens never leave the device and are never logged. */
class TokenStore(context: Context) {
    private val prefs: SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "myscooldiary_tokens",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrElse {
        // Encryption may be unavailable on a broken/unusual firmware. A plain
        // private preferences file is still sandboxed to this app.
        context.getSharedPreferences("myscooldiary_tokens_fallback", Context.MODE_PRIVATE)
    }

    fun load(): AuthSession? {
        val token = prefs.getString(KEY_AUTH, null)?.trim().orEmpty()
        val refresh = prefs.getString(KEY_REFRESH, null)?.trim().orEmpty()
        if (token.isEmpty() || refresh.isEmpty()) return null
        return AuthSession(token, refresh, prefs.getLong(KEY_ISSUED, System.currentTimeMillis()))
    }

    fun save(session: AuthSession) {
        // commit(): the session must survive an immediate app kill, e.g. when
        // the user closes the app right after signing in.
        prefs.edit()
            .putString(KEY_AUTH, session.authToken.trim())
            .putString(KEY_REFRESH, session.refreshToken.trim())
            .putLong(KEY_ISSUED, session.issuedAt)
            .commit()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY_AUTH = "auth_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_ISSUED = "issued_at"
    }
}
