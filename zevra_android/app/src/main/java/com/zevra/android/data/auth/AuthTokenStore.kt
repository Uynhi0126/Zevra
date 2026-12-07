package com.zevra.android.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

interface AuthTokenStore {
    suspend fun getAccessToken(): String?
    suspend fun saveAccessToken(token: String, expiresInSeconds: Long)
    suspend fun clear()
}

private val Context.authSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zevra_auth_session"
)

/**
 * Stores only an AES-GCM encrypted access token. The encryption key never
 * leaves Android Keystore; DataStore contains ciphertext, IV and expiry.
 */
@Singleton
class EncryptedAuthTokenStore @Inject constructor(
    @ApplicationContext private val context: Context
) : AuthTokenStore {

    private object Keys {
        val ENCRYPTED_TOKEN = stringPreferencesKey("encrypted_access_token")
        val TOKEN_IV = stringPreferencesKey("access_token_iv")
        val EXPIRES_AT = longPreferencesKey("access_token_expires_at_epoch_seconds")
    }

    override suspend fun getAccessToken(): String? {
        val prefs = context.authSessionDataStore.data.first()
        val encrypted = prefs[Keys.ENCRYPTED_TOKEN] ?: return null
        val iv = prefs[Keys.TOKEN_IV] ?: return null
        val expiresAt = prefs[Keys.EXPIRES_AT] ?: 0L
        if (expiresAt <= System.currentTimeMillis() / 1000) {
            clear()
            return null
        }

        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateKey(),
                GCMParameterSpec(GCM_TAG_BITS, Base64.decode(iv, Base64.NO_WRAP))
            )
            String(
                cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)),
                Charsets.UTF_8
            )
        } catch (_: Exception) {
            clear()
            null
        }
    }

    override suspend fun saveAccessToken(token: String, expiresInSeconds: Long) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val expiresAt = System.currentTimeMillis() / 1000 + expiresInSeconds.coerceAtLeast(1)

        context.authSessionDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_TOKEN] = Base64.encodeToString(encrypted, Base64.NO_WRAP)
            prefs[Keys.TOKEN_IV] = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
            prefs[Keys.EXPIRES_AT] = expiresAt
        }
    }

    override suspend fun clear() {
        context.authSessionDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_TOKEN)
            prefs.remove(Keys.TOKEN_IV)
            prefs.remove(Keys.EXPIRES_AT)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "zevra_auth_token_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
    }
}
