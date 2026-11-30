package com.mamadrones.gcs.presentation.mission

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mamadrones.gcs.domain.model.DraftWaypoint
import com.mamadrones.gcs.domain.model.MissionDraft
import com.mamadrones.gcs.domain.model.MissionLibraryEntry
import com.mamadrones.gcs.domain.model.MissionRouteBackup
import com.mamadrones.gcs.data.local.backup.EncryptedMissionBackupCodec
import com.mamadrones.gcs.domain.repository.MissionDraftFileCodec
import com.mamadrones.gcs.domain.repository.MissionDraftFileFormat
import com.mamadrones.gcs.domain.repository.MissionDraftRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class MissionPlanUiState(
    val draft: MissionDraft = MissionDraft(),
    val loading: Boolean = true,
    val saving: Boolean = false,
    val loadFailed: Boolean = false,
    val dirty: Boolean = false,
    val recovered: Boolean = false,
    val recoverySaved: Boolean = false,
    val recoveryCleanupFailed: Boolean = false,
    val pendingImport: MissionDraft? = null,
    val exportContent: String? = null,
    val exportFileName: String? = null,
    val exportFormat: MissionDraftFileFormat? = null,
    val backupExportBytes: ByteArray? = null,
    val backupExportPickerLaunched: Boolean = false,
    val backupImportInProgress: Boolean = false,
    val pendingBackupRestore: MissionRouteBackup? = null,
    val backupError: String? = null,
    val library: List<MissionLibraryEntry> = emptyList(),
    val libraryError: String? = null,
    val error: String? = null
) {
    val editable: Boolean get() = !loading && !saving && !loadFailed &&
        backupExportBytes == null && !backupImportInProgress && pendingBackupRestore == null
    // A verified portable backup can be opened even when the local Keystore key is unavailable.
    val canRestoreEncryptedBackup: Boolean get() = !loading && !saving &&
        backupExportBytes == null && !backupImportInProgress && pendingBackupRestore == null
}

sealed interface MissionPlanAction {
    data class Add(val latitude: Double, val longitude: Double) : MissionPlanAction
    data class AddFenceVertex(val latitude: Double, val longitude: Double) : MissionPlanAction
    data class EditFenceVertex(val expected: DraftWaypoint, val latitude: Double, val longitude: Double) : MissionPlanAction
    data class RemoveFenceVertex(val id: String) : MissionPlanAction
    data class MoveFenceVertex(val id: String, val offset: Int) : MissionPlanAction
    data object ClearFence : MissionPlanAction
    data class Edit(val waypoint: DraftWaypoint) : MissionPlanAction
    data class Remove(val id: String) : MissionPlanAction
    data class Move(val id: String, val offset: Int) : MissionPlanAction
    data class Rename(val name: String) : MissionPlanAction
    data object New : MissionPlanAction
    data object Save : MissionPlanAction
    data class SaveToLibrary(val name: String) : MissionPlanAction
    data class OpenLibraryEntry(val id: String) : MissionPlanAction
    data class DeleteLibraryEntry(val id: String) : MissionPlanAction
    data class Export(val format: MissionDraftFileFormat = MissionDraftFileFormat.GEOJSON) : MissionPlanAction
    data class ExportFinished(val error: String? = null) : MissionPlanAction
    data class ImportContent(val content: String) : MissionPlanAction
    data object ConfirmImport : MissionPlanAction
    data object CancelImport : MissionPlanAction
    data class ImportFailed(val message: String) : MissionPlanAction
    data class CreateEncryptedBackup(val passphrase: CharArray) : MissionPlanAction
    data object BackupPickerLaunched : MissionPlanAction
    data class BackupExportFinished(val error: String? = null) : MissionPlanAction
    data class PreviewEncryptedBackup(val bytes: ByteArray, val passphrase: CharArray) : MissionPlanAction
    data class BackupImportFailed(val message: String) : MissionPlanAction
    data object CancelBackupRestore : MissionPlanAction
    data object ConfirmBackupRestore : MissionPlanAction
    data object RetryLoad : MissionPlanAction
}

@HiltViewModel
class MissionPlanViewModel @Inject constructor(
    private val repository: MissionDraftRepository,
    private val fileCodec: MissionDraftFileCodec,
) : ViewModel() {
    private val backupCodec = EncryptedMissionBackupCodec()
    private val mutableState = MutableStateFlow(MissionPlanUiState())
    val state = mutableState.asStateFlow()
    private var savedDraft = MissionDraft()
    private var recoveryJob: Job? = null
    private val persistenceMutex = Mutex()

    init { load() }

    fun dispatch(action: MissionPlanAction) {
        if (action is MissionPlanAction.Export) {
            exportDraft(action.format)
            return
        }
        if (action is MissionPlanAction.ExportFinished) {
            mutableState.value = state.value.copy(exportContent = null, exportFileName = null, exportFormat = null, error = action.error)
            return
        }
        if (action is MissionPlanAction.ImportContent) {
            importDraft(action.content)
            return
        }
        if (action is MissionPlanAction.ImportFailed) {
            mutableState.value = state.value.copy(error = action.message)
            return
        }
        if (action is MissionPlanAction.CreateEncryptedBackup) {
            createEncryptedBackup(action.passphrase)
            return
        }
        if (action == MissionPlanAction.BackupPickerLaunched) {
            mutableState.value = state.value.copy(backupExportPickerLaunched = true)
            return
        }
        if (action is MissionPlanAction.BackupExportFinished) {
            state.value.backupExportBytes?.fill(0)
            mutableState.value = state.value.copy(
                backupExportBytes = null,
                backupExportPickerLaunched = false,
                backupError = action.error,
            )
            return
        }
        if (action is MissionPlanAction.PreviewEncryptedBackup) {
            previewEncryptedBackup(action.bytes, action.passphrase)
            return
        }
        if (action is MissionPlanAction.BackupImportFailed) {
            mutableState.value = state.value.copy(backupError = action.message)
            return
        }
        if (action == MissionPlanAction.CancelBackupRestore) {
            mutableState.value = state.value.copy(pendingBackupRestore = null, backupError = null)
            return
        }
        if (action == MissionPlanAction.ConfirmBackupRestore) {
            restoreBackup()
            return
        }
        if (action == MissionPlanAction.CancelImport) {
            mutableState.value = state.value.copy(pendingImport = null)
            return
        }
        if (action == MissionPlanAction.RetryLoad) {
            if (state.value.loadFailed && !state.value.loading) load()
            return
        }
        val current = state.value
        if (!current.editable) return
        if (action == MissionPlanAction.Save) {
            save()
            return
        }
        if (action is MissionPlanAction.SaveToLibrary) {
            saveToLibrary(action.name)
            return
        }
        if (action is MissionPlanAction.OpenLibraryEntry) {
            val entry = current.library.firstOrNull { it.id == action.id } ?: return
            val opened = entry.draft
            recoveryJob?.cancel()
            mutableState.value = current.copy(
                draft = opened,
                dirty = opened != savedDraft,
                recovered = false,
                recoverySaved = false,
                pendingImport = null,
                error = null
            )
            scheduleRecovery(opened)
            return
        }
        if (action is MissionPlanAction.DeleteLibraryEntry) {
            deleteLibraryEntry(action.id)
            return
        }
        if (action == MissionPlanAction.ConfirmImport) {
            val imported = current.pendingImport ?: return
            mutableState.value = current.copy(
                draft = imported,
                pendingImport = null,
                dirty = imported != savedDraft,
                recovered = false,
                recoverySaved = false,
                error = null
            )
            scheduleRecovery(imported)
            return
        }
        // A dialog must not overwrite a newer vertex with the same ID.
        if (action is MissionPlanAction.EditFenceVertex &&
            current.draft.keepInFence.firstOrNull { it.id == action.expected.id } != action.expected) {
            mutableState.value = current.copy(error = "The outline vertex changed. Review it and try again.")
            return
        }
        try {
            val next = when (action) {
                is MissionPlanAction.Add -> current.draft.add(DraftWaypoint(UUID.randomUUID().toString(), action.latitude, action.longitude))
                is MissionPlanAction.AddFenceVertex -> current.draft.copy(
                    keepInFence = current.draft.keepInFence + DraftWaypoint(UUID.randomUUID().toString(), action.latitude, action.longitude)
                )
                is MissionPlanAction.EditFenceVertex -> current.draft.editFenceVertex(
                    action.expected.copy(latitude = action.latitude, longitude = action.longitude)
                )
                is MissionPlanAction.RemoveFenceVertex -> current.draft.copy(
                    keepInFence = current.draft.keepInFence.filterNot { it.id == action.id }
                )
                is MissionPlanAction.MoveFenceVertex -> current.draft.moveFenceVertex(action.id, action.offset)
                MissionPlanAction.ClearFence -> current.draft.copy(keepInFence = emptyList())
                is MissionPlanAction.Edit -> current.draft.edit(action.waypoint)
                is MissionPlanAction.Remove -> current.draft.remove(action.id)
                is MissionPlanAction.Move -> current.draft.move(action.id, action.offset)
                is MissionPlanAction.Rename -> current.draft.copy(name = action.name.trim())
                MissionPlanAction.New -> MissionDraft()
                else -> current.draft
            }
            if ((action is MissionPlanAction.MoveFenceVertex || action is MissionPlanAction.EditFenceVertex) && next == current.draft) return
            mutableState.value = current.copy(
                draft = next,
                dirty = next != savedDraft,
                recovered = false,
                recoverySaved = false,
                error = null
            )
            scheduleRecovery(next)
        } catch (_: IllegalArgumentException) {
            mutableState.value = current.copy(error = "Invalid waypoint, name or draft size. The route was not changed.")
        }
    }

    private fun exportDraft(format: MissionDraftFileFormat) {
        val current = state.value
        if (!current.editable) return
        try {
            val content = fileCodec.encode(current.draft, format)
            val safeName = current.draft.name
                .replace(Regex("[^A-Za-z0-9_-]+"), "_")
                .trim('_')
                .take(48)
                .ifBlank { "route" }
            mutableState.value = current.copy(
                exportContent = content,
                exportFileName = "$safeName.${format.extension}",
                exportFormat = format,
                error = null
            )
        } catch (_: Exception) {
            mutableState.value = current.copy(error = "Route could not be exported.")
        }
    }

    private fun createEncryptedBackup(passphrase: CharArray) {
        val current = state.value
        if (!current.editable) {
            passphrase.fill('\u0000')
            return
        }
        mutableState.value = current.copy(saving = true, backupError = null, error = null)
        viewModelScope.launch {
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    persistenceMutex.withLock { repository.createBackupSnapshot(current.draft) }
                }
                val encrypted = withContext(Dispatchers.Default) { backupCodec.encode(snapshot, passphrase) }
                mutableState.value = state.value.copy(
                    saving = false,
                    backupExportBytes = encrypted,
                    backupExportPickerLaunched = false,
                    backupError = null,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = state.value.copy(saving = false, backupError = "Encrypted route backup could not be created.")
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    private fun previewEncryptedBackup(bytes: ByteArray, passphrase: CharArray) {
        val current = state.value
        if (!current.canRestoreEncryptedBackup) {
            bytes.fill(0)
            passphrase.fill('\u0000')
            return
        }
        mutableState.value = current.copy(backupImportInProgress = true, backupError = null, error = null)
        viewModelScope.launch {
            try {
                val snapshot = withContext(Dispatchers.Default) { backupCodec.decode(bytes, passphrase) }
                mutableState.value = state.value.copy(
                    backupImportInProgress = false,
                    pendingBackupRestore = snapshot,
                    backupError = null,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = state.value.copy(
                    backupImportInProgress = false,
                    backupError = "Backup could not be opened. Check the passphrase and file; your routes are unchanged.",
                )
            } finally {
                bytes.fill(0)
                passphrase.fill('\u0000')
            }
        }
    }

    private fun restoreBackup() {
        val current = state.value
        val backup = current.pendingBackupRestore ?: return
        if (current.backupImportInProgress || current.saving || current.loading) return
        recoveryJob?.cancel()
        recoveryJob = null
        mutableState.value = current.copy(saving = true, backupError = null, error = null)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    persistenceMutex.withLock { repository.restoreBackup(backup) }
                }
                savedDraft = backup.savedDraft
                val workingDraft = backup.recoveryDraft ?: backup.savedDraft
                mutableState.value = state.value.copy(
                    draft = workingDraft,
                    loading = false,
                    saving = false,
                    loadFailed = false,
                    dirty = workingDraft != backup.savedDraft,
                    recovered = workingDraft != backup.savedDraft,
                    recoverySaved = workingDraft != backup.savedDraft,
                    recoveryCleanupFailed = false,
                    library = backup.library.sortedByDescending { it.savedAtEpochMillis },
                    pendingBackupRestore = null,
                    backupError = null,
                    error = null,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = state.value.copy(saving = false, backupError =
                    "Backup restore failed. Existing saved routes were kept; you can retry or cancel.")
            }
        }
    }

    private fun importDraft(content: String) {
        val current = state.value
        if (!current.editable) return
        try {
            val imported = fileCodec.decode(content)
            mutableState.value = current.copy(pendingImport = imported, error = null)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            mutableState.value = current.copy(
                error = error.message?.take(180) ?: "Route file could not be read. The current draft is unchanged."
            )
        }
    }

    private fun load() {
        mutableState.value = state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                savedDraft = repository.load()
                var libraryError: String? = null
                val library = try {
                    repository.loadLibrary().sortedByDescending { it.savedAtEpochMillis }
                } catch (_: Exception) {
                    libraryError = "The local route library could not be read. The saved draft is still available."
                    emptyList()
                }
                val recovery = try {
                    repository.loadRecovery()
                } catch (_: Exception) {
                    mutableState.value = MissionPlanUiState(
                        draft = savedDraft,
                        loading = false,
                        library = library,
                        libraryError = libraryError,
                        error = "The recovery copy could not be read. The last saved draft is loaded; save any new edits explicitly."
                    )
                    return@launch
                }
                if (recovery == null || recovery == savedDraft) {
                    mutableState.value = MissionPlanUiState(draft = savedDraft, loading = false, library = library, libraryError = libraryError)
                } else {
                    mutableState.value = MissionPlanUiState(
                        draft = recovery,
                        loading = false,
                        dirty = true,
                        recovered = true,
                        recoverySaved = true,
                        library = library,
                        libraryError = libraryError
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = state.value.copy(loading = false, loadFailed = true,
                    error = "Cannot read the saved draft. Stored data has not been replaced. Retry loading.")
            }
        }
    }

    private fun save() {
        recoveryJob?.cancel()
        recoveryJob = null
        val snapshot = state.value.draft
        mutableState.value = state.value.copy(saving = true, error = null)
        viewModelScope.launch {
            try {
                persistenceMutex.withLock { repository.save(snapshot) }
                savedDraft = snapshot
                mutableState.value = state.value.copy(saving = false, dirty = false, recovered = false,
                    recoverySaved = false, recoveryCleanupFailed = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = state.value.copy(saving = false,
                    error = "Draft could not be saved. Keep this screen open and try Save draft again.")
                scheduleRecovery(snapshot)
            }
        }
    }

    private fun saveToLibrary(name: String) {
        val current = state.value
        val safeName = name.trim().take(MissionDraft.MAX_NAME_LENGTH)
        if (safeName.isBlank()) {
            mutableState.value = current.copy(error = "Enter a route name before saving to the library.")
            return
        }
        val snapshot = try {
            current.draft.copy(name = safeName)
        } catch (_: IllegalArgumentException) {
            mutableState.value = current.copy(error = "The route name is invalid.")
            return
        }
        mutableState.value = current.copy(saving = true, error = null, libraryError = null)
        viewModelScope.launch {
            try {
                val entry = persistenceMutex.withLock { repository.saveToLibrary(snapshot) }
                mutableState.value = state.value.copy(
                    saving = false,
                    library = (state.value.library + entry).sortedByDescending { it.savedAtEpochMillis },
                    libraryError = null,
                    error = null
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableState.value = state.value.copy(
                    saving = false,
                    error = failure.message?.take(180) ?: "Route could not be saved to the library."
                )
            }
        }
    }

    private fun deleteLibraryEntry(id: String) {
        val current = state.value
        mutableState.value = current.copy(saving = true, error = null, libraryError = null)
        viewModelScope.launch {
            try {
                persistenceMutex.withLock { repository.deleteFromLibrary(id) }
                mutableState.value = state.value.copy(
                    saving = false,
                    library = state.value.library.filterNot { it.id == id },
                    libraryError = null
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = state.value.copy(
                    saving = false,
                    libraryError = "That library route could not be deleted. It has been kept on this device."
                )
            }
        }
    }

    private fun scheduleRecovery(draft: MissionDraft) {
        recoveryJob?.cancel()
        val matchesSaved = draft == savedDraft
        recoveryJob = viewModelScope.launch {
            // Debounce edits, but discard obsolete recovery immediately when an edit is undone.
            // Use the same mutex as save so an older in-flight write cannot follow this cleanup.
            if (!matchesSaved) delay(350)
            try {
                persistenceMutex.withLock {
                    if (matchesSaved) repository.clearRecovery() else repository.saveRecovery(draft)
                }
                if (state.value.draft == draft) {
                    mutableState.value = state.value.copy(recoveryCleanupFailed = false)
                }
                if (state.value.draft == draft && state.value.dirty) {
                    mutableState.value = state.value.copy(recoverySaved = true)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (state.value.draft == draft) {
                    mutableState.value = state.value.copy(
                        recoverySaved = false,
                        recoveryCleanupFailed = matchesSaved,
                        error = if (matchesSaved)
                            "The old recovery copy could not be cleared. Use Save draft before leaving or a discarded edit may return."
                        else "Automatic recovery could not be saved. Use Save draft before leaving this screen."
                    )
                }
            }
        }
    }
}
