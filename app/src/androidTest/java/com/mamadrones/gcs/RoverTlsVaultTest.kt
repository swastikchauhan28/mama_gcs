package com.mamadrones.gcs

import com.mamadrones.gcs.data.transport.RoverTlsMaterial
import com.mamadrones.gcs.data.transport.RoverTlsVault
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Test

/** Uses synthetic certificates only. Skipped when the app already holds a real saved identity. */
class RoverTlsVaultTest {
    private var owned = false

    @Before fun requireAnEmptyVault() {
        RoverTlsVault.refresh()
        assumeFalse("A saved identity exists; do not replace it", RoverTlsVault.saved.value)
        owned = true
    }

    @After fun clear() { if (owned) RoverTlsVault.forget() }

    @Test(timeout = 30_000) fun savedKeyIsNotReadableAndStillOpensMutualTls() {
        RoverTlsVault.save(SyntheticTlsFixture.client().identity())
        RoverTlsVault.refresh()
        assertTrue(RoverTlsVault.saved.value)
        val saved = RoverTlsVault.load()
        assertNull("The key bytes must not leave Keystore", saved.key.encoded)

        for (protocol in listOf("TLSv1.2", "TLSv1.3")) {
            val server = SyntheticTlsFixture.server().sslContext().serverSocketFactory
                .createServerSocket(0, 1, InetAddress.getByName("127.0.0.1")) as SSLServerSocket
            val pool = Executors.newSingleThreadExecutor()
            try {
                server.needClientAuth = true
                server.soTimeout = 5_000
                val peer = pool.submit(Callable {
                    (server.accept() as SSLSocket).use {
                        it.startHandshake(); it.outputStream.write(1); it.session.peerPrincipal.name
                    }
                })
                (saved.sslContext().socketFactory.createSocket("127.0.0.1", server.localPort) as SSLSocket).use {
                    it.soTimeout = 5_000
                    it.enabledProtocols = arrayOf(protocol)
                    it.startHandshake()
                    assertEquals(1, it.inputStream.read())
                }
                assertEquals("CN=Mama GCS synthetic client", peer.get(5, TimeUnit.SECONDS))
            } finally { server.close(); pool.shutdownNow() }
        }
    }

    @Test fun aBadSelectionDoesNotReplaceTheSavedIdentityAndForgetRemovesIt() {
        RoverTlsVault.save(SyntheticTlsFixture.client().identity())
        val mismatched = RoverTlsMaterial(SyntheticTlsFixture.bytes("ca.crt"),
            SyntheticTlsFixture.bytes("client.crt"), SyntheticTlsFixture.bytes("server.key"))
        assertThrows(IllegalArgumentException::class.java) { RoverTlsVault.save(mismatched.identity()) }
        RoverTlsVault.load().validate()
        RoverTlsVault.forget()
        assertFalse(RoverTlsVault.saved.value)
        assertThrows(IOException::class.java) { RoverTlsVault.load() }
    }
}
