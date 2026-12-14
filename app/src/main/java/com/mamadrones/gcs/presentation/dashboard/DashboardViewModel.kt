package com.mamadrones.gcs.presentation.dashboard

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.mamadrones.gcs.core.health.RobotHealthMonitor
import com.mamadrones.gcs.core.health.RobotHealthSnapshot
import com.mamadrones.gcs.core.health.StoredHealthEvent
import com.mamadrones.gcs.data.local.datastore.LocalHealthHistoryRepository
import androidx.lifecycle.ViewModel
import com.mamadrones.gcs.domain.usecase.ObserveVehicleStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import com.mamadrones.gcs.domain.model.VehicleState

data class HealthHistoryUiState(val events: List<StoredHealthEvent> = emptyList(), val loading: Boolean = true,
    val error: String? = null)

@HiltViewModel
class DashboardViewModel @Inject constructor(observeVehicle: ObserveVehicleStateUseCase,
    private val historyRepository: LocalHealthHistoryRepository) : ViewModel() {
    val vehicleState: StateFlow<VehicleState> = observeVehicle()
    private val monitor = RobotHealthMonitor()
    private val mutableHealth = MutableStateFlow(RobotHealthSnapshot())
    val robotHealth = mutableHealth.asStateFlow()
    private val mutableHistory = MutableStateFlow(HealthHistoryUiState())
    val healthHistory = mutableHistory.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                mutableHistory.value = HealthHistoryUiState(
                    withTimeout(5_000) { historyRepository.load(System.currentTimeMillis()) }, false)
            } catch (error: Exception) {
                if (error is CancellationException && error !is TimeoutCancellationException) throw error
                mutableHistory.value = HealthHistoryUiState(loading = false,
                    error = "Saved health history is unavailable. Existing data was preserved.")
            }
            while (isActive) {
                val now = System.currentTimeMillis()
                val snapshot = monitor.sample(vehicleState.value, SystemClock.elapsedRealtime(), now)
                mutableHealth.value = snapshot
                if (snapshot.observations.isNotEmpty() && mutableHistory.value.error == null) {
                    try {
                        mutableHistory.value = HealthHistoryUiState(
                            withTimeout(5_000) { historyRepository.append(snapshot.observations, now) }, false)
                    } catch (error: Exception) {
                        if (error is CancellationException && error !is TimeoutCancellationException) throw error
                        mutableHistory.value = mutableHistory.value.copy(
                            error = "Health history save could not be confirmed. Existing data was not cleared.")
                    }
                }
                delay(1_000)
            }
        }
    }

    fun clearHealthHistory() {
        viewModelScope.launch {
            try {
                withTimeout(5_000) { historyRepository.clear() }
                mutableHistory.value = HealthHistoryUiState(loading = false)
            } catch (error: Exception) {
                if (error is CancellationException && error !is TimeoutCancellationException) throw error
                mutableHistory.value = mutableHistory.value.copy(error = "Could not confirm history clear. Reopen to check.")
            }
        }
    }
}
