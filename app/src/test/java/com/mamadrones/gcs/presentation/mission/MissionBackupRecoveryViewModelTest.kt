package com.mamadrones.gcs.presentation.mission

import androidx.lifecycle.ViewModelStore
import com.mamadrones.gcs.data.local.backup.EncryptedMissionBackupCodec
import com.mamadrones.gcs.data.local.datastore.MissionDraftGeoJsonCodec
import com.mamadrones.gcs.data.local.datastore.MissionDraftGpxCodec
import com.mamadrones.gcs.data.local.datastore.MissionDraftRouteCodec
import com.mamadrones.gcs.domain.model.DraftWaypoint
import com.mamadrones.gcs.domain.model.MissionDraft
import com.mamadrones.gcs.domain.model.MissionLibraryEntry
import com.mamadrones.gcs.domain.model.MissionRouteBackup
import com.mamadrones.gcs.domain.repository.MissionDraftRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Synthetic storage only: verifies the recovery exception without an Android device or route file. */
@OptIn(ExperimentalCoroutinesApi::class)
class MissionBackupRecoveryViewModelTest {
    @Before fun setup() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun cleanup() { Dispatchers.resetMain() }

    private fun await(condition: () -> Boolean) = runBlocking {
        withTimeout(30_000) { while (!condition()) delay(20) }
    }

    @Test fun failedLocalLoadKeepsEditsBlockedUntilConfirmedBackupRestore() {
        val old = MissionDraft("Unreadable local", listOf(DraftWaypoint("old", 1.0, 2.0)))
        val replacement = MissionRouteBackup(
            MissionDraft("Backup saved", listOf(DraftWaypoint("new", 10.0, 20.0))),
            MissionDraft("Backup working", listOf(DraftWaypoint("edit", 11.0, 21.0))),
            listOf(MissionLibraryEntry("copy", MissionDraft("Backup library"), 2L)),
        )
        val repository = FaultyRouteStore(old)
        val model = MissionPlanViewModel(
            repository, MissionDraftRouteCodec(MissionDraftGeoJsonCodec(), MissionDraftGpxCodec()),
        )
        val models = ViewModelStore().apply { put("recovery", model) }
        val encrypted = EncryptedMissionBackupCodec().encode(replacement, "synthetic passphrase only".toCharArray())
        try {
            await { model.state.value.loadFailed && !model.state.value.loading }
            assertFalse(model.state.value.editable)
            assertTrue(model.state.value.canRestoreEncryptedBackup)
            model.dispatch(MissionPlanAction.Add(3.0, 4.0))
            model.dispatch(MissionPlanAction.Save)
            assertEquals(old, repository.saved)
            assertEquals(0, repository.saveCalls)

            model.dispatch(MissionPlanAction.PreviewEncryptedBackup(
                encrypted.copyOf(), "synthetic passphrase only".toCharArray(),
            ))
            await { model.state.value.pendingBackupRestore != null }
            assertTrue(model.state.value.loadFailed)
            assertFalse(model.state.value.editable)
            assertEquals(old, repository.saved)

            repository.failRestore = true
            model.dispatch(MissionPlanAction.ConfirmBackupRestore)
            await { !model.state.value.saving && model.state.value.backupError != null }
            assertTrue(model.state.value.loadFailed)
            assertNotNull(model.state.value.pendingBackupRestore)
            assertEquals(old, repository.saved)

            repository.failRestore = false
            model.dispatch(MissionPlanAction.ConfirmBackupRestore)
            await { !model.state.value.saving && model.state.value.pendingBackupRestore == null }
            assertFalse(model.state.value.loadFailed)
            assertNull(model.state.value.backupError)
            assertEquals(replacement.savedDraft, repository.saved)
            assertEquals(replacement.recoveryDraft, repository.recovery)
            assertEquals(replacement.library, repository.library)
            assertEquals(replacement.recoveryDraft, model.state.value.draft)
        } finally {
            encrypted.fill(0)
            models.clear()
        }
    }

    private class FaultyRouteStore(initial: MissionDraft) : MissionDraftRepository {
        var saved = initial
        var recovery: MissionDraft? = null
        var library = emptyList<MissionLibraryEntry>()
        var saveCalls = 0
        var failRestore = false
        override suspend fun load(): MissionDraft = error("synthetic local key unavailable")
        override suspend fun save(draft: MissionDraft) { saveCalls++; saved = draft }
        override suspend fun loadRecovery(): MissionDraft? = recovery
        override suspend fun saveRecovery(draft: MissionDraft) { recovery = draft }
        override suspend fun clearRecovery() { recovery = null }
        override suspend fun loadLibrary(): List<MissionLibraryEntry> = library
        override suspend fun saveToLibrary(draft: MissionDraft): MissionLibraryEntry = error("not used")
        override suspend fun deleteFromLibrary(id: String) = Unit
        override suspend fun restoreBackup(backup: MissionRouteBackup) {
            if (failRestore) error("synthetic storage failure")
            saved = backup.savedDraft
            recovery = backup.recoveryDraft
            library = backup.library
        }
    }
}
