package com.mamadrones.gcs.data.transport

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which details are saved. Safe for UI state: it holds no password, token or caster address. */
data class RoverLoginSaved(val host: String = "", val account: Boolean = false, val token: Boolean = false,
    val caster: Boolean = false) {
    val any: Boolean get() = account || token || caster
}

/**
 * Keeps one [RoverLogin] in app-private storage that is never backed up, encrypted with a key that
 * cannot leave Android Keystore. This protects a copied file, not an unlocked phone: whoever can open
 * the app can use the login. Call everything except [login] and [saved] off the main thread.
 */
object RoverLoginVault {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "mama_gcs_rover_login_v1"
    private const val FILE = "rover_login_v1"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    private const val MAX_FILE_BYTES = 16 * 1024

    private val mutableSaved = MutableStateFlow(RoverLoginSaved())
    /** Empty until [refresh] or a save. */
    val saved = mutableSaved.asStateFlow()

    /** The decrypted login, so that E-STOP never waits for storage. */
    @Volatile internal var login = RoverLogin()
        private set

    /** Unreadable data counts as nothing saved: the operator types it again and the save replaces it. */
    @Synchronized fun refresh(context: Context) = publish(runCatching { read(context) }.getOrNull() ?: RoverLogin())

    @Synchronized internal fun update(context: Context, change: (RoverLogin) -> RoverLogin) {
        val next = change(login)
        if (next == login) return
        write(context, next)
        publish(next)
    }

    @Synchronized fun forget(context: Context) {
        publish(RoverLogin())
        file(context).delete()
        runCatching { keystore().deleteEntry(KEY_ALIAS) }
    }

    private fun publish(value: RoverLogin) {
        login = value
        mutableSaved.value = RoverLoginSaved(value.host, value.hasAccount, value.token.isNotEmpty(), value.casterUrl.isNotEmpty())
    }

    private fun read(context: Context): RoverLogin? {
        val stored = file(context)
        if (!stored.baseFile.exists()) return null
        require(stored.baseFile.length() in (IV_BYTES + 1L)..MAX_FILE_BYTES) { "Saved login size" }
        val packed = stored.readFully()
        val plain = cipher(context, Cipher.DECRYPT_MODE, GCMParameterSpec(TAG_BITS, packed, 0, IV_BYTES))
            .doFinal(packed, IV_BYTES, packed.size - IV_BYTES)
        return try { RoverLogin.decode(String(plain, Charsets.UTF_8)) } finally { plain.fill(0) }
    }

    private fun write(context: Context, value: RoverLogin) {
        val plain = value.encode().toByteArray(Charsets.UTF_8)
        val packed = try {
            cipher(context, Cipher.ENCRYPT_MODE, null).run { iv + doFinal(plain) }
        } finally { plain.fill(0) }
        val target = file(context)
        val stream = target.startWrite()
        try {
            stream.write(packed)
            target.finishWrite(stream)
        } catch (failure: Exception) {
            target.failWrite(stream)
            throw failure
        }
    }

    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, FILE))

    private fun cipher(context: Context, mode: Int, parameters: GCMParameterSpec?): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            if (parameters == null) init(mode, key(create = true)) else init(mode, key(create = false), parameters)
            updateAAD("${context.packageName}|rover-login|1".toByteArray(Charsets.UTF_8))
        }

    private fun keystore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun key(create: Boolean): SecretKey {
        (keystore().getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        check(create) { "Saved login key is missing" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
    }
}
