package com.example.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

private val Context.secureTokenDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scm_encrypted_auth_vault",
)

interface SecureTokenStorage {
    val hasTokenFlow: Flow<Boolean>
    suspend fun saveToken(token: String)
    suspend fun getToken(): String?
    fun getTokenBlocking(): String?
    suspend fun clearToken()
}

/**
 * Persists encrypted Sanctum Bearer tokens using AndroidKeystoreCryptoManager + DataStore.
 * Tokens are never written in plaintext and never logged.
 */
@Singleton
class EncryptedDataStoreTokenStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cryptoManager: CryptoManager,
) : SecureTokenStorage {

    @Volatile
    private var cachedToken: String? = null

    override val hasTokenFlow: Flow<Boolean> = context.secureTokenDataStore.data.map { prefs ->
        !prefs[ENCRYPTED_TOKEN_KEY].isNullOrBlank()
    }

    override suspend fun saveToken(token: String) {
        val sanitized = token.trim()
        require(sanitized.isNotEmpty()) { "Access token must not be blank" }
        val encrypted = cryptoManager.encrypt(sanitized)
        context.secureTokenDataStore.edit { prefs ->
            prefs[ENCRYPTED_TOKEN_KEY] = encrypted
        }
        cachedToken = sanitized
    }

    override suspend fun getToken(): String? {
        cachedToken?.let { return it }
        val encrypted = context.secureTokenDataStore.data.first()[ENCRYPTED_TOKEN_KEY] ?: return null
        val decrypted = cryptoManager.decrypt(encrypted)
        if (decrypted == null) {
            clearToken()
            return null
        }
        cachedToken = decrypted
        return decrypted
    }

    override fun getTokenBlocking(): String? {
        cachedToken?.let { return it }
        return runBlocking { getToken() }
    }

    override suspend fun clearToken() {
        cachedToken = null
        context.secureTokenDataStore.edit { prefs ->
            prefs.remove(ENCRYPTED_TOKEN_KEY)
        }
    }

    private companion object {
        val ENCRYPTED_TOKEN_KEY = stringPreferencesKey("sanctum_bearer_ciphertext_v1")
    }
}
