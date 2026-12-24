package com.mamadrones.gcs.data.transport

import java.io.File
import java.net.InetAddress
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real loopback mTLS with the synthetic certificates that the device tests also use. */
class RoverTlsIdentityTest {
    private fun bytes(name: String) = File("src/androidTest/assets/phase335/$name").readBytes()
    private fun material(ca: String, cert: String, key: String) = RoverTlsMaterial(bytes(ca), bytes(cert), bytes(key))

    private fun handshake(client: RoverTls, protocol: String): String {
        val server = material("ca.crt", "server.crt", "server.key").sslContext().serverSocketFactory
            .createServerSocket(0, 1, InetAddress.getByName("127.0.0.1")) as SSLServerSocket
        val pool = Executors.newSingleThreadExecutor()
        try {
            server.needClientAuth = true
            server.soTimeout = 5_000
            val peer = pool.submit(Callable {
                (server.accept() as SSLSocket).use {
                    it.soTimeout = 5_000
                    it.startHandshake()
                    it.outputStream.write(1)
                    it.session.peerPrincipal.name
                }
            })
            (client.sslContext().socketFactory.createSocket("127.0.0.1", server.localPort) as SSLSocket).use {
                it.soTimeout = 5_000
                it.enabledProtocols = arrayOf(protocol)
                it.sslParameters = it.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                it.startHandshake()
                // TLS 1.3 reports a refused client certificate only on the first read.
                assertEquals(1, it.inputStream.read())
            }
            return peer.get(5, TimeUnit.SECONDS)
        } finally {
            server.close()
            pool.shutdownNow()
        }
    }

    @Test fun presentsTheClientCertificateOnBothAllowedTlsVersions() {
        val client = material("ca.crt", "client.crt", "client.key")
        for (protocol in listOf("TLSv1.2", "TLSv1.3"))
            assertEquals("CN=Mama GCS synthetic client", handshake(client, protocol))
    }

    @Test fun refusesARoverSignedByAnotherCa() {
        assertThrows(Exception::class.java) {
            handshake(material("other-ca.crt", "client.crt", "client.key"), "TLSv1.3")
        }
    }

    @Test fun refusesAKeyThatDoesNotMatchAndACertificateThatIsNotACa() {
        assertThrows(IllegalArgumentException::class.java) {
            material("ca.crt", "client.crt", "server.key").validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            material("client.crt", "client.crt", "client.key").validate()
        }
    }

    @Test fun savedCertificatesAreUsedOnlyWhenNothingIsPicked() {
        assertTrue(RoverTlsSelection().usable(saved = true))
        assertFalse(RoverTlsSelection().usable(saved = false))
    }

    @Test fun anUnreadableSavedIdentityHasItsOwnMessage() {
        assertTrue(roverTlsLoadFailureMessage(java.io.IOException(RoverTlsVault.SAVED_UNREADABLE)).contains("Forget"))
    }
}
