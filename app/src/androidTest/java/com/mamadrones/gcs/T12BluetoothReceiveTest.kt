package com.mamadrones.gcs

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mamadrones.gcs.data.transport.bluetooth.T12DeviceSource
import com.mamadrones.gcs.data.transport.bluetooth.T12Keepalive
import com.mamadrones.gcs.data.transport.bluetooth.T12ReadOnlySocket
import com.mamadrones.gcs.data.transport.bluetooth.eligibleT12Names
import com.mamadrones.gcs.data.transport.RoverReceiveLinkGate
import com.mamadrones.gcs.presentation.screens.T12BluetoothReceiveViewModel
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class T12BluetoothReceiveTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

    @Test fun unpairedDeviceCannotOpenSocket() {
        val source = FakeSource(names = emptyList())
        val keepalive = FakeKeepalive()
        val model = T12BluetoothReceiveViewModel(instrumentation.targetContext, source, keepalive)
        instrumentation.runOnMainSync {
            model.refreshPairing()
            assertFalse(model.state.value.paired)
            assertFalse(model.connect())
        }
        assertEquals(0, source.created.get())
        assertEquals(0, keepalive.starts.get())
    }

    @Test fun twoKnownNamesRequireExplicitSelectionAndUseOnlyTheChosenPeer() {
        val source = FakeSource(names = listOf("T12_485", "t12_131"))
        val model = T12BluetoothReceiveViewModel(instrumentation.targetContext, source, FakeKeepalive())
        instrumentation.runOnMainSync {
            model.refreshPairing()
            assertEquals(2, model.state.value.pairedNames.size)
            assertFalse(model.connect())
            assertEquals(0, source.created.get())
            model.selectDevice("t12_131")
            assertTrue(model.connect())
        }
        await { model.state.value.connected }
        assertEquals("t12_131", source.lastSelected)
        instrumentation.runOnMainSync { model.disconnect() }
    }

    @Test fun duplicateNamesFailClosed() {
        try {
            eligibleT12Names(listOf("T12_485", "t12_485", "other-device"))
            fail("Duplicate T12 bonds should be rejected")
        } catch (expected: IllegalStateException) {
            assertEquals("Ambiguous T12 pairing", expected.message)
        }
        assertEquals(listOf("t12_131", "T12_485"),
            eligibleT12Names(listOf("other-device", "t12_131", "T12_485")))
    }

    @Test fun secureTcpClaimPreventsT12SocketCreation() {
        val holder = "synthetic-zenoh-holder"
        assertTrue(RoverReceiveLinkGate.tryAcquire(holder, RoverReceiveLinkGate.Kind.SECURE_ZENOH))
        try {
            val source = FakeSource()
            val model = T12BluetoothReceiveViewModel(instrumentation.targetContext, source, FakeKeepalive())
            instrumentation.runOnMainSync {
                model.refreshPairing()
                model.selectDevice("T12_485")
                assertFalse(model.connect())
            }
            assertEquals(0, source.created.get())
            assertEquals("Disconnect secure TCP before opening T12 Bluetooth.", model.state.value.message)
        } finally {
            RoverReceiveLinkGate.release(holder)
        }
    }

    @Test fun countsOnlyBytesAndManualDisconnectReleasesLink() {
        val socket = FakeSocket()
        val keepalive = FakeKeepalive()
        val model = T12BluetoothReceiveViewModel(instrumentation.targetContext,
            FakeSource(socket = socket), keepalive)
        instrumentation.runOnMainSync {
            model.refreshPairing()
            model.selectDevice("T12_485")
            assertTrue(model.connect())
        }
        await { model.state.value.connected }
        socket.offer(byteArrayOf(1, 2, 3))
        socket.offer(byteArrayOf(4, 5))
        await { model.state.value.bytesReceived == 5L }
        assertEquals(2L, model.state.value.chunksReceived)
        assertEquals(1, keepalive.starts.get())
        instrumentation.runOnMainSync { model.disconnect() }
        await { keepalive.stops.get() == 1 }
        assertFalse(model.state.value.connected)
        assertTrue(socket.closed)
        assertTrue(model.state.value.message.contains("operator"))
    }

    @Test fun unexpectedReadEndClosesAndReleasesLink() {
        val socket = FakeSocket()
        val keepalive = FakeKeepalive()
        val model = T12BluetoothReceiveViewModel(instrumentation.targetContext,
            FakeSource(socket = socket), keepalive)
        instrumentation.runOnMainSync {
            model.refreshPairing()
            model.selectDevice("T12_485")
            assertTrue(model.connect())
        }
        await { model.state.value.connected }
        socket.end()
        await { !model.state.value.connected && keepalive.stops.get() == 1 }
        assertEquals("T12 serial link closed.", model.state.value.message)
        assertTrue(socket.closed)
    }

    private fun await(condition: () -> Boolean) {
        val until = SystemClock.elapsedRealtime() + 3_000
        while (SystemClock.elapsedRealtime() < until) {
            if (condition()) return
            Thread.sleep(10)
        }
        assertTrue("Timed out waiting for T12 state", condition())
    }

    private class FakeSource(private val names: List<String> = listOf("T12_485"),
        private val socket: FakeSocket = FakeSocket()) : T12DeviceSource {
        val created = AtomicInteger()
        @Volatile var lastSelected: String? = null
        override fun pairedNames() = names
        override fun createSocket(selectedName: String): T12ReadOnlySocket {
            check(selectedName in names)
            created.incrementAndGet()
            lastSelected = selectedName
            return socket
        }
    }

    private class FakeKeepalive : T12Keepalive {
        val starts = AtomicInteger()
        val stops = AtomicInteger()
        override fun start(owner: String) { starts.incrementAndGet() }
        override fun stop(owner: String) { stops.incrementAndGet() }
    }

    private class FakeSocket : T12ReadOnlySocket {
        private val queue = LinkedBlockingQueue<ByteArray>()
        @Volatile var closed = false
            private set
        override fun connect() = Unit
        override fun read(buffer: ByteArray): Int {
            val next = queue.poll(2, TimeUnit.SECONDS) ?: return if (closed) -1 else 0
            if (next.isEmpty()) return -1
            next.copyInto(buffer)
            return next.size
        }
        fun offer(bytes: ByteArray) { queue.put(bytes) }
        fun end() { queue.put(byteArrayOf()) }
        override fun close() { closed = true; end() }
    }
}
