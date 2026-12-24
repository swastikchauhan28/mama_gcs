package com.mamadrones.gcs.data.transport

import java.net.Socket
import java.security.KeyStore
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedKeyManager

/** Anything that can open the mTLS connection to the rover. */
interface RoverTls {
    fun sslContext(): SSLContext
}

/**
 * One rover CA, one client certificate chain and its key. [key] may be a handle to a key held by
 * Android Keystore, so nothing here may ask for its encoded bytes.
 */
internal class RoverTlsIdentity(
    val ca: X509Certificate,
    val chain: List<X509Certificate>,
    val key: PrivateKey,
) : RoverTls {
    fun validate() {
        ca.checkValidity()
        chain.first().checkValidity()
        require(ca.basicConstraints >= 0) { "CA certificate is not a CA" }
        val challenge = ByteArray(32).also { SecureRandom().nextBytes(it) }
        // Two instances: a Keystore key and a plain public key can need different providers.
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(key); update(challenge); sign()
        }
        val matches = Signature.getInstance("SHA256withECDSA").run {
            initVerify(chain.first().publicKey); update(challenge); verify(signature)
        }
        require(matches) { "Client key does not match certificate" }
    }

    override fun sslContext(): SSLContext {
        validate()
        val trustStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setCertificateEntry("rover-ca", ca)
        }
        val trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(trustStore) }
        return SSLContext.getInstance("TLS").apply {
            init(arrayOf(SingleKeyManager(chain.toTypedArray(), key)), trustManagers.trustManagers, SecureRandom())
        }
    }

    override fun toString(): String = "RoverTlsIdentity(redacted)"
}

/** Offers exactly one key. A Keystore-backed manager would also list the app's unrelated keys. */
private class SingleKeyManager(
    private val chain: Array<X509Certificate>,
    private val key: PrivateKey,
) : X509ExtendedKeyManager() {
    private fun aliasFor(types: Array<out String>?): String? =
        ALIAS.takeIf { types?.any { it.startsWith("EC") } == true }

    override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) =
        aliasFor(arrayOf(keyType.orEmpty()))?.let { arrayOf(it) }
    override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?) = getClientAliases(keyType, issuers)
    override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) =
        aliasFor(keyType)
    override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) =
        aliasFor(keyType)
    override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?) =
        aliasFor(arrayOf(keyType.orEmpty()))
    override fun chooseEngineServerAlias(keyType: String?, issuers: Array<out Principal>?, engine: SSLEngine?) =
        aliasFor(arrayOf(keyType.orEmpty()))
    override fun getCertificateChain(alias: String?) = if (alias == ALIAS) chain.clone() else null
    override fun getPrivateKey(alias: String?) = if (alias == ALIAS) key else null

    private companion object { const val ALIAS = "mama-gcs" }
}
