package com.mamadrones.gcs

import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.data.transport.RoverLogin
import com.mamadrones.gcs.data.transport.RoverLoginSaved
import com.mamadrones.gcs.data.transport.RoverLoginVault
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Test

/** Synthetic values only. Skipped when the app already holds a real saved login. */
class RoverLoginVaultTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.noBackupFilesDir, "rover_login_v1")
    private var owned = false

    @Before fun requireAnEmptyVault() {
        assumeFalse("A saved login exists; do not replace it", file.exists())
        owned = true
        RoverLoginVault.refresh(context)
    }

    @After fun clear() { if (owned) RoverLoginVault.forget(context) }

    @Test fun savedLoginIsEncryptedSurvivesReloadAndCanBeForgotten() {
        val login = RoverLogin("192.168.1.2", "fixture-account", "fixture-password", "fixture-token")
        RoverLoginVault.update(context) { login }
        val stored = String(file.readBytes(), Charsets.ISO_8859_1)
        for (secret in listOf("fixture", login.encode().lines()[4])) assertFalse(stored.contains(secret))
        RoverLoginVault.refresh(context)
        assertEquals(login, RoverLoginVault.login)
        assertEquals(RoverLoginSaved("192.168.1.2", account = true, token = true), RoverLoginVault.saved.value)
        RoverLoginVault.forget(context)
        RoverLoginVault.refresh(context)
        assertEquals(RoverLogin(), RoverLoginVault.login)
    }

    @Test fun damagedFileCountsAsNothingSaved() {
        RoverLoginVault.update(context) { it.copy(token = "fixture-token") }
        file.writeBytes(file.readBytes().also { it[it.lastIndex] = (it.last() + 1).toByte() })
        RoverLoginVault.refresh(context)
        assertEquals(RoverLoginSaved(), RoverLoginVault.saved.value)
    }
}
