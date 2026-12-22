package com.mamadrones.gcs

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Manual hardware inventory only. No bytes are written or retained. */
@RunWith(AndroidJUnit4::class)
class T12ReadOnlyProbeTest {
    @SuppressLint("MissingPermission") // Runtime grant checked before listing or connecting.
    @Test(timeout = 20_000) fun pairedT12SerialLinkReceivesOnly() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue("Manual live T12 probe requires explicit argument",
            InstrumentationRegistry.getArguments().getString("allow_live_t12") == "yes")
        val context = instrumentation.targetContext
        assertTrue("Bluetooth Connect permission missing", ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED)
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: throw AssertionError("Bluetooth unavailable")
        assertTrue("Bluetooth is off", adapter.isEnabled)
        val peer = adapter.bondedDevices.orEmpty().firstOrNull {
            it.name == "T12_485" && it.type != BluetoothDevice.DEVICE_TYPE_LE
        } ?: throw AssertionError("T12_485 is not paired as Bluetooth Classic")

        val socket = peer.createRfcommSocketToServiceRecord(SPP_UUID)
        val connected = AtomicBoolean(false)
        val bytes = AtomicLong()
        val chunks = AtomicLong()
        val stage = AtomicReference("connecting")
        val reader = thread(name = "manual-t12-readonly-probe") {
            try {
                socket.connect()
                connected.set(true)
                stage.set("reading")
                val started = SystemClock.elapsedRealtime()
                val buffer = ByteArray(512)
                while (SystemClock.elapsedRealtime() - started < 5_000) {
                    val count = socket.inputStream.read(buffer)
                    if (count < 0) break
                    if (count > 0) {
                        bytes.addAndGet(count.toLong())
                        chunks.incrementAndGet()
                    }
                }
                stage.set("read_complete")
            } catch (failure: Exception) {
                stage.set(if (connected.get()) "read_closed" else
                    "connect_${failure.javaClass.simpleName}")
            }
        }
        try {
            reader.join(8_000)
        } finally {
            socket.close() // Unblocks a pending connect or read without sending data.
            reader.join(2_000)
        }
        Log.i("T12ReadOnlyProbe", "connected=${connected.get()} bytes=${bytes.get()} " +
            "chunks=${chunks.get()} stage=${stage.get()}")
        assertTrue("T12 probe worker remained active", !reader.isAlive)
        assertTrue("T12 Classic serial socket did not connect", connected.get())
    }

    private companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
    }
}
