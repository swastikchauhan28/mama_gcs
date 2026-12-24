package com.mamadrones.gcs.presentation.components

import android.content.Context
import android.net.wifi.WifiManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

/**
 * While a rover session is open, asks Android for low-latency Wi-Fi and keeps the screen on.
 * Phone Wi-Fi power saving can hold telemetry back long enough to read as stale. Android applies
 * the low-latency lock only while the app is in front with the screen on.
 */
@Composable
fun RoverLinkKeepAwake(sessionOpen: Boolean) {
    val context = LocalContext.current.applicationContext
    val view = LocalView.current
    DisposableEffect(sessionOpen, context, view) {
        val lock = if (!sessionOpen) null else
            (context.getSystemService(Context.WIFI_SERVICE) as? WifiManager)
                ?.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "MamaGcs:rover-link")
                ?.apply { setReferenceCounted(false); acquire() }
        view.keepScreenOn = sessionOpen
        onDispose {
            view.keepScreenOn = false
            if (lock?.isHeld == true) lock.release()
        }
    }
}
