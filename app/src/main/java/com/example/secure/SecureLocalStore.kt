package com.example.secure

import android.content.Context
import android.content.SharedPreferences
import com.example.model.UserProfile
import org.json.JSONObject

/**
 * Penyimpanan lokal terenkripsi menggunakan AES-256-GCM ([CryptoManager]).
 *
 * Sesuai PROMPT UPDATE v2.1 Bagian 2.2 & 2.3:
 * - Data user/kredensial dan cache sensitif lokal dienkripsi sebelum disimpan.
 * - Proses enkripsi/dekripsi terisolasi di layer service/utility.
 * - Jika integritas/Auth Tag gagal saat dekripsi, data rusak langsung dibersihkan
 *   dan ciphertext TIDAK PERNAH diekspos ke UI.
 */
class SecureLocalStore(
    private val storage: KeyValueBackend,
    private val cryptoManager: CryptoManager
) {
    constructor(context: Context, cryptoManager: CryptoManager) : this(
        storage = SharedPrefsBackend(
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ),
        cryptoManager = cryptoManager
    )

    interface KeyValueBackend {
        fun putString(key: String, value: String)
        fun getString(key: String): String?
        fun remove(key: String)
        fun clear()
    }

    private class SharedPrefsBackend(
        private val prefs: SharedPreferences
    ) : KeyValueBackend {
        override fun putString(key: String, value: String) {
            prefs.edit().putString(key, value).apply()
        }

        override fun getString(key: String): String? = prefs.getString(key, null)

        override fun remove(key: String) {
            prefs.edit().remove(key).apply()
        }

        override fun clear() {
            prefs.edit().clear().apply()
        }
    }

    fun saveEncryptedValue(key: String, plainText: String) {
        val cipherBase64 = cryptoManager.encrypt(plainText)
        storage.putString(key, cipherBase64)
    }

    fun readEncryptedValue(key: String): String? {
        val cipherBase64 = storage.getString(key) ?: return null
        return try {
            cryptoManager.decrypt(cipherBase64)
        } catch (_: SecurityException) {
            // Hapus payload korup/tampered tanpa mengekspos ciphertext ke UI
            storage.remove(key)
            null
        }
    }

    fun saveUserSessionSnapshot(profile: UserProfile) {
        val json = JSONObject().apply {
            put("userId", profile.userId)
            put("name", profile.name)
            put("email", profile.email)
            put("major", profile.major)
            put("grade", profile.grade)
            put("points", profile.points)
            put("streakDays", profile.streakDays)
        }.toString()
        saveEncryptedValue(KEY_USER_SESSION_SNAPSHOT, json)
    }

    fun readUserSessionSnapshot(): UserProfile? {
        val decryptedJson = readEncryptedValue(KEY_USER_SESSION_SNAPSHOT) ?: return null
        return runCatching {
            val obj = JSONObject(decryptedJson)
            UserProfile(
                userId = obj.optString("userId", ""),
                name = obj.optString("name", ""),
                email = obj.optString("email", ""),
                major = obj.optString("major", "SMA"),
                grade = obj.optLong("grade", 10L),
                points = obj.optLong("points", 0L),
                streakDays = obj.optLong("streakDays", 0L)
            )
        }.getOrNull()
    }

    fun clearSession() {
        storage.clear()
    }

    companion object {
        private const val PREFS_NAME = "solotryout_secure_store"
        const val KEY_USER_SESSION_SNAPSHOT = "encrypted_user_session_v1"
    }
}
