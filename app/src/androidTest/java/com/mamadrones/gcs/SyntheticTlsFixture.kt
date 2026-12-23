package com.mamadrones.gcs

import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.data.transport.RoverTlsMaterial

/** Keys and certificates here are synthetic and bundled only in the Android test APK. */
object SyntheticTlsFixture {
    fun bytes(name: String): ByteArray = InstrumentationRegistry.getInstrumentation()
        .context.assets.open("phase335/$name").use { it.readBytes() }

    fun client(): RoverTlsMaterial = RoverTlsMaterial(bytes("ca.crt"), bytes("client.crt"), bytes("client.key"))
    fun server(): RoverTlsMaterial = RoverTlsMaterial(bytes("ca.crt"), bytes("server.crt"), bytes("server.key"))
    fun wrongCaClient(): RoverTlsMaterial = RoverTlsMaterial(bytes("other-ca.crt"), bytes("client.crt"), bytes("client.key"))
}
