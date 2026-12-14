package com.mamadrones.gcs.data.local.datastore

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.preferences.core.edit
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mamadrones.gcs.core.health.*
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Context.healthHistoryStore by preferencesDataStore(name = "health_history")

/** Separate encrypted DataStore slot; a failed read never replaces existing ciphertext. */
@Singleton
class LocalHealthHistoryRepository internal constructor(private val store: DataStore<Preferences>,
    private val cipher: HealthEnvelopeCipher) {
    @Inject constructor(@ApplicationContext context: Context) : this(context.healthHistoryStore,
        AndroidHealthHistoryCipher(context))
    private val key = stringPreferencesKey("events_v1")
    private val mutex = Mutex()

    suspend fun load(now: Long): List<StoredHealthEvent> = mutex.withLock { withContext(Dispatchers.IO) {
        var result = emptyList<StoredHealthEvent>()
        store.edit { preferences ->
            val value = preferences[key] ?: return@edit
            val previous = decodeEncrypted(value)
            result = HealthHistoryPolicy.append(previous, emptyList(), now)
            if (result != previous) preferences[key] = cipher.encrypt(HealthHistoryCodec.encode(result))
        }
        result
    } }

    suspend fun append(observations: List<HealthObservation>, now: Long): List<StoredHealthEvent> =
        mutex.withLock { withContext(Dispatchers.IO) {
            var result = emptyList<StoredHealthEvent>()
            store.edit { preferences ->
                // Decrypt before writing; key loss/corruption aborts this transaction intact.
                val previous = preferences[key]?.let(::decodeEncrypted) ?: emptyList()
                result = HealthHistoryPolicy.append(previous, observations, now)
                preferences[key] = cipher.encrypt(HealthHistoryCodec.encode(result))
            }
            result
        } }

    suspend fun clear() = mutex.withLock { withContext(Dispatchers.IO) {
        store.edit { it.remove(key) }
        Unit
    } }

    private fun decodeEncrypted(value: String): List<StoredHealthEvent> {
        val plain = cipher.decrypt(value)
        return try { HealthHistoryCodec.decode(plain) } finally { plain.fill(0) }
    }
}

internal interface HealthEnvelopeCipher {
    fun encrypt(plain: ByteArray): String
    fun decrypt(envelope: String): ByteArray
}

internal class AndroidHealthHistoryCipher(context: Context, private val keyAlias: String = ALIAS) : HealthEnvelopeCipher {
    private val aad = "${context.packageName}|health-history|1".toByteArray(Charsets.UTF_8)
    override fun encrypt(plain: ByteArray): String = try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
        cipher.updateAAD(aad)
        val encrypted = cipher.doFinal(plain)
        val packed = cipher.iv + encrypted
        try { "1:" + Base64.getEncoder().encodeToString(packed) }
        finally { encrypted.fill(0); packed.fill(0) }
    } finally { plain.fill(0) }

    override fun decrypt(envelope: String): ByteArray {
        require(envelope.startsWith("1:") && envelope.length <= 140_000) { "Unsupported health history data." }
        val packed = Base64.getDecoder().decode(envelope.removePrefix("1:"))
        try {
            require(packed.size in 28..100_028) { "Invalid health history size." }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = packed.copyOfRange(0, 12)
            val encrypted = packed.copyOfRange(12, packed.size)
            return try {
                cipher.init(Cipher.DECRYPT_MODE, key(create = false), GCMParameterSpec(128, iv))
                cipher.updateAAD(aad)
                cipher.doFinal(encrypted)
            } finally { iv.fill(0); encrypted.fill(0) }
        } finally { packed.fill(0) }
    }

    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        check(create) { "The health history key is missing." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(keyAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
    }
    companion object { private const val ALIAS = "mama_gcs_health_history_v1" }
}
