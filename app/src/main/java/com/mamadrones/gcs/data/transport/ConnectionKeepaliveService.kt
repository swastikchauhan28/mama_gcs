package com.mamadrones.gcs.data.transport

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mamadrones.gcs.MainActivity
import com.mamadrones.gcs.R

/** Keeps an operator-started telemetry ViewModel/session alive while the UI is backgrounded. */
class ConnectionKeepaliveService : Service() {
    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Active rover connection",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shown while Mama GCS keeps an operator-started telemetry link active."
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Mama GCS connection active")
            .setContentText("Telemetry continues in the background. Open Mama GCS to disconnect.")
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "mama_gcs_active_connection"
        private const val NOTIFICATION_ID = 28401
        // Each ViewModel releases only its own claim, so an idle screen cannot stop another link.
        private val activeOwners = mutableSetOf<String>()

        /** Must be called from the visible, user-initiated Connect action. */
        @Synchronized
        fun start(context: Context, owner: String) {
            activeOwners += owner
            try {
                ContextCompat.startForegroundService(context, Intent(context, ConnectionKeepaliveService::class.java))
            } catch (error: Exception) {
                activeOwners -= owner
                throw error
            }
        }

        @Synchronized
        fun stop(context: Context, owner: String) {
            activeOwners -= owner
            if (activeOwners.isEmpty()) {
                context.stopService(Intent(context, ConnectionKeepaliveService::class.java))
            }
        }
    }
}
