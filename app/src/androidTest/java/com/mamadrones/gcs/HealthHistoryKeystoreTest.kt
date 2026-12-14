package com.mamadrones.gcs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.core.health.HealthKind
import com.mamadrones.gcs.core.health.HealthObservation
import com.mamadrones.gcs.core.health.HealthStatus
import com.mamadrones.gcs.data.local.datastore.AndroidHealthHistoryCipher
import com.mamadrones.gcs.data.local.datastore.LocalHealthHistoryRepository
import java.io.File
import java.security.KeyStore
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Synthetic cache file and temporary key only; never opens the installed app's health store. */
class HealthHistoryKeystoreTest {
    private suspend fun withStore(file: File, alias: String,
        block: suspend (LocalHealthHistoryRepository, DataStore<Preferences>) -> Unit) {
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        try { block(LocalHealthHistoryRepository(store, AndroidHealthHistoryCipher(context, alias)), store) }
        finally { job.cancelAndJoin() }
    }

    @Test fun encryptedHistoryReopensAndWrongKeyPreservesCiphertext() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val id = UUID.randomUUID().toString()
        val alias = "mama_health_test_$id"
        val file = File(context.cacheDir, "health-history-test-$id.preferences_pb")
        val slot = stringPreferencesKey("events_v1")
        val now = System.currentTimeMillis()
        val observation = HealthObservation(HealthKind.GPS, HealthStatus.RTK_FLOAT, now, 77)
        try {
            withStore(file, alias) { repository, store ->
                assertEquals(1, repository.append(listOf(observation), now).size)
                val envelope = requireNotNull(store.data.first()[slot])
                assertTrue(envelope.startsWith("1:"))
                assertFalse(envelope.contains("RTK_FLOAT"))
            }
            withStore(file, alias) { repository, store ->
                assertEquals(HealthStatus.RTK_FLOAT, repository.load(now).single().status)
                val before = store.data.first()[slot]
                val wrong = LocalHealthHistoryRepository(store,
                    AndroidHealthHistoryCipher(context, "${alias}_missing"))
                assertTrue(runCatching { wrong.load(now) }.exceptionOrNull() is IllegalStateException)
                assertEquals(before, store.data.first()[slot])
                repository.clear()
                assertTrue(repository.load(now).isEmpty())
            }
        } finally {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
            if (file.exists()) assertTrue("temporary test file cleanup", file.delete())
        }
    }
}
