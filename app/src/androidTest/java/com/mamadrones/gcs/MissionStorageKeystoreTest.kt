package com.mamadrones.gcs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.data.local.backup.EncryptedMissionBackupCodec
import com.mamadrones.gcs.data.local.datastore.AndroidKeystoreMissionPayloadCipher
import com.mamadrones.gcs.data.local.datastore.LocalMissionDraftRepository
import com.mamadrones.gcs.data.local.datastore.MissionDraftCodec
import com.mamadrones.gcs.domain.model.DraftWaypoint
import com.mamadrones.gcs.domain.model.MissionDraft
import com.mamadrones.gcs.domain.model.MissionRouteBackup
import java.io.File
import java.security.KeyStore
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uses synthetic values and an isolated Android Keystore alias; it never touches app route storage. */
class MissionStorageKeystoreTest {
    private suspend fun withTemporaryStore(
        file: File,
        alias: String,
        block: suspend (LocalMissionDraftRepository, DataStore<Preferences>) -> Unit,
    ) {
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        try {
            block(LocalMissionDraftRepository(store, AndroidKeystoreMissionPayloadCipher(context, alias)), store)
        } finally {
            job.cancelAndJoin() // DataStore must close before this file can be reopened.
        }
    }

    @Test
    fun encryptedDraftRoundTripsAndRejectsTamperingOrSlotSwaps() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val alias = "mama_gcs_test_${System.currentTimeMillis()}"
        val cipher = AndroidKeystoreMissionPayloadCipher(context, alias)
        val draft = MissionDraft(
            "Synthetic test route",
            listOf(DraftWaypoint("test-point", 12.3456789, 77.1234567)),
        )
        val plaintext = MissionDraftCodec.encode(draft)
        try {
            val envelope = cipher.encrypt("draft", plaintext)
            assertTrue(cipher.isEncrypted(envelope))
            assertFalse(envelope.contains("Synthetic test route"))
            assertFalse(envelope.contains("12.3456789"))
            assertEquals(plaintext, AndroidKeystoreMissionPayloadCipher(context, alias).decrypt("draft", envelope))

            assertThrows(Exception::class.java) { cipher.decrypt("library", envelope) }

            val prefix = "!MAMA-GCS-ROUTE!1:"
            val packed = Base64.getDecoder().decode(envelope.removePrefix(prefix))
            packed[packed.lastIndex] = (packed.last().toInt() xor 0x01).toByte()
            val tampered = prefix + Base64.getEncoder().encodeToString(packed)
            assertThrows(Exception::class.java) { cipher.decrypt("draft", tampered) }
        } finally {
            val keyStore = KeyStore.getInstance(AndroidKeystoreMissionPayloadCipher.ANDROID_KEYSTORE)
            keyStore.load(null)
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        }
    }

    @Test
    fun encryptedRouteSlotsSurviveStoreReopenAndWrongKeyReadPreservesBytes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val id = UUID.randomUUID().toString()
        val alias = "mama_gcs_test_$id"
        val file = File(context.cacheDir, "mission-keystore-test-$id.preferences_pb")
        val saved = MissionDraft("Synthetic saved", listOf(DraftWaypoint("saved", 12.3456789, 77.1234567)))
        val recovery = MissionDraft("Synthetic recovery", listOf(DraftWaypoint("edit", 12.3456790, 77.1234570)))
        val libraryDraft = MissionDraft("Synthetic library", listOf(DraftWaypoint("library", 12.3456800, 77.1234580)))
        val keys = listOf("draft", "working_copy", "library").map(::stringPreferencesKey)
        try {
            lateinit var libraryId: String
            withTemporaryStore(file, alias) { repository, store ->
                repository.save(saved)
                repository.saveRecovery(recovery)
                libraryId = repository.saveToLibrary(libraryDraft).id
                val values = store.data.first()
                keys.forEach { key ->
                    val envelope = requireNotNull(values[key])
                    assertTrue("$key must be encrypted", envelope.startsWith("!MAMA-GCS-ROUTE!1:"))
                    assertFalse(envelope.contains("Synthetic"))
                    assertFalse(envelope.contains("12.3456789"))
                }
            }

            withTemporaryStore(file, alias) { repository, store ->
                assertEquals(saved, repository.load())
                assertEquals(recovery, repository.loadRecovery())
                assertEquals(listOf(libraryId), repository.loadLibrary().map { it.id })
                assertEquals(listOf(libraryDraft), repository.loadLibrary().map { it.draft })

                val before = store.data.first()
                val wrongKeyRepository = LocalMissionDraftRepository(
                    store, AndroidKeystoreMissionPayloadCipher(context, "${alias}_missing"),
                )
                val failure = runCatching { wrongKeyRepository.load() }.exceptionOrNull()
                assertTrue("wrong-key read must fail closed", failure is IllegalStateException)
                val after = store.data.first()
                keys.forEach { key -> assertEquals("$key changed after failed read", before[key], after[key]) }
                assertEquals(saved, repository.load())
                assertEquals(recovery, repository.loadRecovery())
                assertEquals(listOf(libraryDraft), repository.loadLibrary().map { it.draft })
            }
        } finally {
            val keyStore = KeyStore.getInstance(AndroidKeystoreMissionPayloadCipher.ANDROID_KEYSTORE)
            keyStore.load(null)
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
            if (file.exists()) assertTrue("temporary DataStore file cleanup", file.delete())
        }
    }

    @Test
    fun portableBackupRestoresTemporaryStoreAfterItsKeyIsDeleted() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val id = UUID.randomUUID().toString()
        val alias = "mama_gcs_test_$id"
        val file = File(context.cacheDir, "mission-keystore-test-$id.preferences_pb")
        val saved = MissionDraft("Backup saved", listOf(DraftWaypoint("saved", 12.3456789, 77.1234567)))
        val recovery = MissionDraft("Backup working", listOf(DraftWaypoint("edit", 12.3456790, 77.1234570)))
        val libraryDraft = MissionDraft("Backup library", listOf(DraftWaypoint("library", 12.3456800, 77.1234580)))
        val keys = listOf("draft", "working_copy", "library").map(::stringPreferencesKey)
        val backupCodec = EncryptedMissionBackupCodec()
        var encryptedBackup: ByteArray? = null
        var original: MissionRouteBackup? = null
        try {
            withTemporaryStore(file, alias) { repository, _ ->
                repository.save(saved)
                repository.saveRecovery(recovery)
                repository.saveToLibrary(libraryDraft)
                original = repository.createBackupSnapshot(recovery)
                encryptedBackup = backupCodec.encode(
                    requireNotNull(original), "synthetic passphrase only".toCharArray(),
                )
            }

            val keyStore = KeyStore.getInstance(AndroidKeystoreMissionPayloadCipher.ANDROID_KEYSTORE)
            keyStore.load(null)
            assertTrue("isolated test key should exist", keyStore.containsAlias(alias))
            keyStore.deleteEntry(alias) // Only this randomly named test key is removed.

            withTemporaryStore(file, alias) { repository, store ->
                val before = store.data.first()
                val failure = runCatching { repository.load() }.exceptionOrNull()
                assertTrue("deleted-key read must fail closed", failure is IllegalStateException)
                val afterFailure = store.data.first()
                keys.forEach { key -> assertEquals("$key changed after key loss", before[key], afterFailure[key]) }

                val restored = backupCodec.decode(
                    requireNotNull(encryptedBackup), "synthetic passphrase only".toCharArray(),
                )
                assertEquals(original, restored)
                repository.restoreBackup(restored)
                assertEquals(saved, repository.load())
                assertEquals(recovery, repository.loadRecovery())
                assertEquals(listOf(libraryDraft), repository.loadLibrary().map { it.draft })
            }

            withTemporaryStore(file, alias) { repository, _ ->
                assertEquals(saved, repository.load())
                assertEquals(recovery, repository.loadRecovery())
                assertEquals(listOf(libraryDraft), repository.loadLibrary().map { it.draft })
            }
        } finally {
            encryptedBackup?.fill(0)
            val keyStore = KeyStore.getInstance(AndroidKeystoreMissionPayloadCipher.ANDROID_KEYSTORE)
            keyStore.load(null)
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
            if (file.exists()) assertTrue("temporary DataStore file cleanup", file.delete())
        }
    }
}
