package com.curestream.mobile.data.secure

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.curestream.mobile.domain.model.ServerConfig
import com.curestream.mobile.domain.model.Session
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SecureStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = EncryptedSharedPreferences.create(
        "curestream_secure",
        MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
        context,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun deviceId(): String {
        val existing = prefs.getString("deviceId", null)
        if (!existing.isNullOrBlank()) return existing
        val created = "curestream-android-${UUID.randomUUID()}"
        prefs.edit().putString("deviceId", created).apply()
        return created
    }

    fun saveServer(config: ServerConfig) {
        prefs.edit()
            .putString("host", config.host)
            .putInt("port", config.port)
            .apply()
    }

    fun server(): ServerConfig? {
        val host = prefs.getString("host", null) ?: return null
        val port = prefs.getInt("port", 8096)
        return ServerConfig(host, port)
    }

    fun saveSession(session: Session) {
        prefs.edit()
            .putString("userId", session.userId)
            .putString("username", session.username)
            .putString("token", session.token)
            .apply()
    }

    fun session(): Session? {
        val server = server() ?: return null
        val userId = prefs.getString("userId", null) ?: return null
        val username = prefs.getString("username", null) ?: return null
        val token = prefs.getString("token", null) ?: return null
        return Session(server, userId, username, token, deviceId())
    }

    fun clearSession() {
        prefs.edit()
            .remove("userId")
            .remove("username")
            .remove("token")
            .apply()
    }
}
