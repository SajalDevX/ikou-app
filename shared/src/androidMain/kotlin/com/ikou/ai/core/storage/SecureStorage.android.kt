package com.ikou.ai.core.storage

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidSecureStorage(
    private val context: Context
) : SecureStorage {
    private val masterKeyAlias by lazy {
        MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
    }

    private val encryptedSharedPreferences by lazy {
        EncryptedSharedPreferences.create(
            "ikou_secure_prefs",
            masterKeyAlias,
            context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override suspend fun put(key: String, value: String) = withContext(Dispatchers.IO) {
        encryptedSharedPreferences.edit().putString(key, value).apply()
    }

    override suspend fun get(key: String): String? = withContext(Dispatchers.IO) {
        encryptedSharedPreferences.getString(key, null)
    }

    override suspend fun delete(key: String) = withContext(Dispatchers.IO) {
        encryptedSharedPreferences.edit().remove(key).apply()
    }

    override suspend fun clear() = withContext(Dispatchers.IO) {
        encryptedSharedPreferences.edit().clear().apply()
    }
}
