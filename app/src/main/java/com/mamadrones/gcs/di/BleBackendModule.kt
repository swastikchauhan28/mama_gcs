package com.mamadrones.gcs.di

import com.mamadrones.gcs.data.transport.bluetooth.AndroidBleConnectionBackend
import com.mamadrones.gcs.data.transport.bluetooth.BleConnectionBackend
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import dagger.hilt.android.scopes.ViewModelScoped

@Module
@InstallIn(ViewModelComponent::class)
abstract class BleBackendModule {
    @Binds
    @ViewModelScoped
    abstract fun bindBleConnectionBackend(implementation: AndroidBleConnectionBackend): BleConnectionBackend
}
