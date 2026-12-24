package com.mamadrones.gcs.data.transport

import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import java.io.IOException
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps one rover identity in Android Keystore. After import the key can sign for this app but its
 * bytes cannot be read back, not even by this app. Call off the main thread.
 */
object RoverTlsVault {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val CLIENT_ALIAS = "mama_gcs_rover_client_v1"
    private const val CA_ALIAS = "mama_gcs_rover_ca_v1"

    private val mutableSaved = MutableStateFlow(false)
    /** False until [refresh] or [save] finds a complete identity. */
    val saved = mutableSaved.asStateFlow()

    @Synchronized fun refresh() {
        mutableSaved.value = runCatching {
            keystore().run { isKeyEntry(CLIENT_ALIAS) && isCertificateEntry(CA_ALIAS) }
        }.getOrDefault(false)
    }

    /** Replaces the saved identity. Validates first, so an unusable selection cannot displace a good one. */
    @Synchronized internal fun save(identity: RoverTlsIdentity) {
        identity.validate()
        try {
            keystore().apply {
                setEntry(CLIENT_ALIAS, KeyStore.PrivateKeyEntry(identity.key, identity.chain.toTypedArray()),
                    KeyProtection.Builder(KeyProperties.PURPOSE_SIGN)
                        // TLS hands the key an already computed digest, which needs DIGEST_NONE.
                        .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                            KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                        .build())
                setCertificateEntry(CA_ALIAS, identity.ca)
            }
            // Prove that the stored copy works before anyone is told to delete the files.
            read().validate()
        } catch (failure: Exception) {
            forget()
            throw failure
        }
        mutableSaved.value = true
    }

    @Synchronized internal fun load(): RoverTlsIdentity = try {
        read()
    } catch (_: Exception) {
        throw IOException(SAVED_UNREADABLE)
    }

    @Synchronized fun forget() {
        mutableSaved.value = false
        val store = keystore()
        for (alias in listOf(CLIENT_ALIAS, CA_ALIAS)) runCatching { store.deleteEntry(alias) }
    }

    private fun read(): RoverTlsIdentity {
        val store = keystore()
        return RoverTlsIdentity(
            store.getCertificate(CA_ALIAS) as X509Certificate,
            store.getCertificateChain(CLIENT_ALIAS).map { it as X509Certificate },
            store.getKey(CLIENT_ALIAS, null) as PrivateKey,
        )
    }

    private fun keystore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    internal const val SAVED_UNREADABLE = "Saved rover certificates unavailable"
}
