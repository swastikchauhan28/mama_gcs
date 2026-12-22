package com.mamadrones.gcs.data.transport

import android.content.ContentResolver
import android.net.Uri
import android.os.SystemClock
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyStore
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.InvalidKeySpecException
import java.util.Base64
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory

/** URI grants and PEM bytes exist only for the current foreground connection attempt. */
data class RoverTlsSelection(val ca: Uri? = null, val clientCert: Uri? = null, val clientKey: Uri? = null) {
    val complete: Boolean get() = ca != null && clientCert != null && clientKey != null

    fun load(resolver: ContentResolver): RoverTlsMaterial {
        require(complete) { "Select all three TLS files" }
        return RoverTlsMaterial(
            readBounded(resolver, requireNotNull(ca)),
            readBounded(resolver, requireNotNull(clientCert)),
            readBounded(resolver, requireNotNull(clientKey)),
        ).also { it.validate() }
    }

    private fun readBounded(resolver: ContentResolver, uri: Uri): ByteArray {
        resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            val started = SystemClock.elapsedRealtime()
            var emptyReads = 0
            while (true) {
                if (SystemClock.elapsedRealtime() - started > 5000) throw IOException("TLS file read timed out")
                val count = input.read(buffer)
                if (count < 0) break
                if (count == 0) {
                    if (++emptyReads > 8) throw IOException("TLS file did not make progress")
                    continue
                }
                emptyReads = 0
                if (out.size() + count > RoverTlsMaterial.MAX_PEM_BYTES) throw IOException("TLS file too large")
                out.write(buffer, 0, count)
            }
            return out.toByteArray().also { if (it.isEmpty()) throw IOException("Empty TLS file") }
        }
        throw IOException("TLS file unavailable")
    }
}

/** Fixed messages only: provider exceptions may contain private URI paths or document names. */
internal fun roverTlsLoadFailureMessage(failure: Exception): String = when {
    failure is CertificateExpiredException -> "A selected certificate has expired. Request renewed rover certificates."
    failure is CertificateNotYetValidException -> "A selected certificate is not valid yet. Check the phone date and certificates."
    failure.message == "CA certificate missing" -> "The selected rover CA is not an X.509 certificate. Select ca.crt."
    failure.message == "Client certificate missing" -> "The selected client certificate is not an X.509 certificate. Select mama_gcs.crt."
    failure.message == "CA certificate is not a CA" -> "The selected CA file is not a CA certificate. Select ca.crt."
    failure.message == "Client key does not match certificate" -> "The client key does not match the client certificate. Select the matching mama_gcs files."
    failure.message == "Use an unencrypted EC private key in PEM format" ||
        failure.message == "Invalid PEM block" || failure is InvalidKeySpecException ->
        "The selected client key is not a supported unencrypted EC PEM key. Select mama_gcs.key."
    failure is CertificateException -> "A selected certificate is invalid. Re-select the rover CA and client certificate."
    failure is IOException || failure is SecurityException ->
        "A selected certificate file could not be read. Re-select the three files from phone storage."
    else -> "Certificate files could not be validated. Re-select ca.crt, mama_gcs.crt and mama_gcs.key."
}

/** Never log, persist, or include this object in a UI state. */
class RoverTlsMaterial(val caPem: ByteArray, val clientCertPem: ByteArray, val clientKeyPem: ByteArray) {
    companion object { const val MAX_PEM_BYTES = 32 * 1024 }

    fun validate() {
        require(caPem.size in 1..MAX_PEM_BYTES && clientCertPem.size in 1..MAX_PEM_BYTES &&
            clientKeyPem.size in 1..MAX_PEM_BYTES) { "Invalid TLS material size" }
        val ca = certificates(caPem).firstOrNull() ?: throw IOException("CA certificate missing")
        val client = certificates(clientCertPem).firstOrNull() ?: throw IOException("Client certificate missing")
        ca.checkValidity()
        client.checkValidity()
        require(ca.basicConstraints >= 0) { "CA certificate is not a CA" }
        val privateKey = parsePrivateKey(clientKeyPem)
        val challenge = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(challenge)
        val signature = signer.sign()
        signer.initVerify(client.publicKey)
        signer.update(challenge)
        require(signer.verify(signature)) { "Client key does not match certificate" }
    }

    fun sslContext(): SSLContext {
        validate()
        val ca = certificates(caPem).first()
        val clients = certificates(clientCertPem)
        val key = parsePrivateKey(clientKeyPem)
        val trustStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setCertificateEntry("rover-ca", ca)
        }
        val keyStore = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setKeyEntry("mama-gcs", key, CharArray(0), clients.toTypedArray())
        }
        val trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
            .apply { init(trustStore) }
        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(keyStore, CharArray(0)) }
        return SSLContext.getInstance("TLS").apply {
            init(keyManagers.keyManagers, trustManagers.trustManagers, SecureRandom())
        }
    }

    private fun certificates(pem: ByteArray): List<X509Certificate> =
        CertificateFactory.getInstance("X.509")
            .generateCertificates(ByteArrayInputStream(pem))
            .map { it as X509Certificate }

    private fun parsePrivateKey(pem: ByteArray): java.security.PrivateKey {
        val text = String(pem, StandardCharsets.US_ASCII)
        val pkcs8 = when {
            text.contains("-----BEGIN PRIVATE KEY-----") -> decodePem(text, "PRIVATE KEY")
            text.contains("-----BEGIN EC PRIVATE KEY-----") -> wrapP256Sec1(decodePem(text, "EC PRIVATE KEY"))
            else -> throw IOException("Use an unencrypted EC private key in PEM format")
        }
        return KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(pkcs8))
    }

    private fun decodePem(text: String, label: String): ByteArray {
        val start = "-----BEGIN $label-----"
        val end = "-----END $label-----"
        val encoded = text.substringAfter(start, "").substringBefore(end, "")
            .replace(Regex("\\s"), "")
        if (encoded.isEmpty()) throw IOException("Invalid PEM block")
        return Base64.getDecoder().decode(encoded)
    }

    // SEC1 P-256 keys from OpenSSL need a PKCS#8 algorithm wrapper for Android KeyFactory.
    private fun wrapP256Sec1(sec1: ByteArray): ByteArray {
        val ecP256Algorithm = byteArrayOf(
            0x30, 0x13, 0x06, 0x07, 0x2a, 0x86.toByte(), 0x48, 0xce.toByte(), 0x3d, 0x02, 0x01,
            0x06, 0x08, 0x2a, 0x86.toByte(), 0x48, 0xce.toByte(), 0x3d, 0x03, 0x01, 0x07)
        val body = byteArrayOf(0x02, 0x01, 0x00) + ecP256Algorithm + byteArrayOf(0x04) +
            derLength(sec1.size) + sec1
        return byteArrayOf(0x30) + derLength(body.size) + body
    }

    private fun derLength(size: Int): ByteArray = when {
        size < 128 -> byteArrayOf(size.toByte())
        size < 256 -> byteArrayOf(0x81.toByte(), size.toByte())
        else -> byteArrayOf(0x82.toByte(), (size shr 8).toByte(), size.toByte())
    }

    override fun toString(): String = "RoverTlsMaterial(redacted)"
}
