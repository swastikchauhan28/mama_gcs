package com.mamadrones.gcs.presentation.dashboard

import android.os.SystemClock
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.mamadrones.gcs.core.health.RobotHealthMonitor
import com.mamadrones.gcs.core.health.RobotHealthSnapshot
import androidx.lifecycle.ViewModel
import com.mamadrones.gcs.domain.usecase.ObserveVehicleStateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import com.mamadrones.gcs.domain.model.VehicleState

@HiltViewModel
class DashboardViewModel @Inject constructor(observeVehicle: ObserveVehicleStateUseCase) : ViewModel() {
    val vehicleState: StateFlow<VehicleState> = observeVehicle()
    private val monitor = RobotHealthMonitor()
    private val mutableHealth = MutableStateFlow(RobotHealthSnapshot())
    val robotHealth = mutableHealth.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                mutableHealth.value = monitor.sample(vehicleState.value, SystemClock.elapsedRealtime(), System.currentTimeMillis())
                delay(1_000)
            }
        }
    }
}
