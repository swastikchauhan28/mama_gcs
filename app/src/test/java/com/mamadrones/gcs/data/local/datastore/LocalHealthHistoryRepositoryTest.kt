package com.mamadrones.gcs.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mamadrones.gcs.core.health.*
import java.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.*
import org.junit.Test

class LocalHealthHistoryRepositoryTest {
    private val now = 2_000_000_000_000L
    @Test fun eventsSurviveRepositoryReopenAndClearOnlyAfterExplicitAction() = runBlocking {
        val store = HealthMemoryStore()
        val cipher = FakeHealthCipher()
        val first = LocalHealthHistoryRepository(store, cipher)
        val observation = HealthObservation(HealthKind.GPS, HealthStatus.RTK_FLOAT, now)
        assertEquals(1, first.append(listOf(observation), now).size)
        val encrypted = store.data.first()[stringPreferencesKey("events_v1")]
        assertNotNull(encrypted)
        assertFalse(encrypted!!.contains("RTK_FLOAT"))
        val reopened = LocalHealthHistoryRepository(store, cipher)
        assertEquals(1, reopened.load(now).size)
        reopened.clear()
        assertTrue(reopened.load(now).isEmpty())
    }

    @Test fun corruptOrMissingKeyCannotOverwriteExistingBytes() = runBlocking {
        val store = HealthMemoryStore()
        val good = FakeHealthCipher()
        val repository = LocalHealthHistoryRepository(store, good)
        repository.append(listOf(HealthObservation(HealthKind.CONNECTION, HealthStatus.FRESH, now)), now)
        val before = store.data.first()
        val bad = object : HealthEnvelopeCipher {
            override fun encrypt(plain: ByteArray): String = error("unavailable")
            override fun decrypt(envelope: String): ByteArray = error("key missing")
        }
        val failed = LocalHealthHistoryRepository(store, bad)
        assertThrows(IllegalStateException::class.java) { runBlocking { failed.load(now) } }
        assertThrows(IllegalStateException::class.java) { runBlocking {
            failed.append(listOf(HealthObservation(HealthKind.GPS, HealthStatus.NO_FIX, now)), now)
        } }
        assertEquals(before, store.data.first())
    }

    @Test fun expiredEventsArePrunedOnLoadWithoutNewTelemetry() = runBlocking {
        val store = HealthMemoryStore()
        val repo = LocalHealthHistoryRepository(store, FakeHealthCipher())
        val old = now - HealthHistoryPolicy.MAX_AGE_MILLIS - 1
        repo.append(listOf(HealthObservation(HealthKind.GPS, HealthStatus.NO_FIX, old)), old)
        assertTrue(repo.load(now).isEmpty())
        assertTrue(repo.load(now).isEmpty())
    }

    @Test fun damagedEnvelopeRemainsUntouchedAfterFailedLoad() = runBlocking {
        val store = HealthMemoryStore()
        val key = stringPreferencesKey("events_v1")
        store.edit { it[key] = "damaged" }
        val before = store.data.first()
        val repository = LocalHealthHistoryRepository(store, FakeHealthCipher())
        assertThrows(IllegalArgumentException::class.java) { runBlocking { repository.load(now) } }
        assertEquals(before, store.data.first())
    }
}

private class FakeHealthCipher : HealthEnvelopeCipher {
    override fun encrypt(plain: ByteArray): String = "enc:" + Base64.getEncoder().encodeToString(plain)
    override fun decrypt(envelope: String): ByteArray {
        require(envelope.startsWith("enc:"))
        return Base64.getDecoder().decode(envelope.removePrefix("enc:"))
    }
}

private class HealthMemoryStore : DataStore<Preferences> {
    private val current = MutableStateFlow<Preferences>(mutablePreferencesOf())
    private val mutex = Mutex()
    override val data: Flow<Preferences> = current
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = mutex.withLock {
        transform(current.value).also { current.value = it }
    }
}
