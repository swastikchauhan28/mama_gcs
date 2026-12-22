package com.mamadrones.gcs.data.transport.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.mamadrones.gcs.data.transport.ConnectionKeepaliveService
import java.util.Locale
import java.util.UUID

/** This interface deliberately has no write operation. An open socket proves only a T12 link. */
internal interface T12ReadOnlySocket : AutoCloseable {
    fun connect()
    fun read(buffer: ByteArray): Int
}

internal interface T12DeviceSource {
    fun pairedNames(): List<String>
    fun createSocket(selectedName: String): T12ReadOnlySocket
}

internal interface T12Keepalive {
    fun start(owner: String)
    fun stop(owner: String)
}

internal class AndroidT12Keepalive(private val context: Context) : T12Keepalive {
    override fun start(owner: String) = ConnectionKeepaliveService.start(context, owner)
    override fun stop(owner: String) = ConnectionKeepaliveService.stop(context, owner)
}

/** Accepts only known T12 Classic names and rejects ambiguous duplicate bonds. */
internal fun eligibleT12Names(names: List<String?>): List<String> {
    val matched = names.filterNotNull().filter { it.lowercase(Locale.ROOT) in T12_NAMES }
    check(matched.size == matched.map { it.lowercase(Locale.ROOT) }.toSet().size) {
        "Ambiguous T12 pairing"
    }
    return matched.sortedBy { it.lowercase(Locale.ROOT) }
}

private val T12_NAMES = setOf("t12_485", "t12_131")

/** Lists only existing Classic bonds. Never scans, auto-pairs, guesses a PIN or selects by address. */
internal class AndroidT12DeviceSource(private val context: Context) : T12DeviceSource {
    private fun adapter() = context.getSystemService(BluetoothManager::class.java)?.adapter
        ?: throw IllegalStateException("Bluetooth unavailable")

    private fun requirePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED) throw SecurityException("Nearby devices permission required")
    }

    @SuppressLint("MissingPermission") // Permission checked immediately above on Android 12+.
    private fun eligiblePeers(): List<BluetoothDevice> {
        requirePermission()
        val adapter = adapter()
        check(adapter.isEnabled) { "Bluetooth is off" }
        val classic = adapter.bondedDevices.orEmpty().filter { it.type != BluetoothDevice.DEVICE_TYPE_LE }
        eligibleT12Names(classic.map { it.name }) // Fail closed before showing or using a duplicate name.
        return classic.filter { it.name?.lowercase(Locale.ROOT) in T12_NAMES }
    }

    @SuppressLint("MissingPermission") // eligiblePeers() checks the permission before any name is read.
    override fun pairedNames(): List<String> = eligibleT12Names(eligiblePeers().map { it.name })

    @SuppressLint("MissingPermission") // eligiblePeers() checks the current permission again.
    override fun createSocket(selectedName: String): T12ReadOnlySocket {
        check(selectedName.lowercase(Locale.ROOT) in T12_NAMES) { "Unknown T12 peer" }
        val peer = eligiblePeers().singleOrNull { it.name == selectedName }
            ?: throw IllegalStateException("Selected T12 is not paired")
        val socket = peer.createRfcommSocketToServiceRecord(SPP_UUID)
        return object : T12ReadOnlySocket {
            override fun connect() = socket.connect()
            override fun read(buffer: ByteArray): Int = socket.inputStream.read(buffer)
            override fun close() = socket.close()
        }
    }

    private companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
    }
}
