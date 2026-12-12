package com.mamadrones.gcs

import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.mamadrones.gcs.data.mavlink.MavlinkChecksum
import com.mamadrones.gcs.data.mavlink.MavlinkMessageRouter
import com.mamadrones.gcs.data.mavlink.MavlinkParser
import com.mamadrones.gcs.data.mavlink.MavlinkSession
import com.mamadrones.gcs.data.mavlink.MavlinkSessionFactory
import com.mamadrones.gcs.data.repository.VehicleRepositoryImpl
import com.mamadrones.gcs.data.rtk.Rtcm3Framer
import com.mamadrones.gcs.data.transport.TelemetryLinkGate
import com.mamadrones.gcs.data.transport.bluetooth.BluetoothTransport
import com.mamadrones.gcs.data.transport.bluetooth.ClassicBluetoothDeviceSource
import com.mamadrones.gcs.data.transport.bluetooth.ClassicBluetoothPeer
import com.mamadrones.gcs.data.transport.bluetooth.ClassicSerialSocket
import com.mamadrones.gcs.domain.model.TransportStatus
import com.mamadrones.gcs.presentation.screens.ClassicBluetoothViewModel
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Real ViewModel/lifecycle/worker and parser; only the local caster and serial socket are fake. */
class ClassicNtripEndToEndShutdownTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun backgroundKeepsCasterAndRadioUntilManualDisconnect() {
        val peer = ClassicBluetoothPeer("00:11:22:33:44:55", "Synthetic radio")
        val radio = FakeSerialSocket()
        val source = object : ClassicBluetoothDeviceSource {
            val creations = AtomicInteger()
            override fun pairedDevices() = listOf(peer)
            override fun createTransport(selectedPeer: ClassicBluetoothPeer): BluetoothTransport {
                assertEquals(peer, selectedPeer)
                creations.incrementAndGet()
                return BluetoothTransport({ radio })
            }
        }
        val repository = VehicleRepositoryImpl()
        val store = ViewModelStore()
        lateinit var vm: ClassicBluetoothViewModel
        val first = rtcm(1075)
        val second = rtcm(1085)
        val allowSecond = CountDownLatch(1)
        val executor = Executors.newSingleThreadExecutor()
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { listener ->
            val caster = executor.submit<Boolean> {
                listener.accept().use { socket ->
                    socket.soTimeout = 10_000
                    val request = readHeader(socket.getInputStream())
                    check(request.startsWith("GET /MOUNT HTTP/1.1\r\n"))
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Type: gnss/data\r\n\r\n".toByteArray())
                        write(first)
                        flush()
                    }
                    check(allowSecond.await(10, TimeUnit.SECONDS))
                    // A closed client may reject this write; either way it must not reach the radio.
                    runCatching { socket.getOutputStream().write(second); socket.getOutputStream().flush() }
                    socket.getInputStream().read() == -1
                }
            }
            try {
                awaitCondition { ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }
                compose.runOnIdle {
                    vm = ViewModelProvider(store, object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            ClassicBluetoothViewModel(source,
                                MavlinkSessionFactory { transport, scope ->
                                    MavlinkSession(transport, MavlinkParser(),
                                        MavlinkMessageRouter(repository), repository, scope = scope)
                                }, TelemetryLinkGate(), repository, InstrumentationRegistry.getInstrumentation().targetContext) as T
                    })[ClassicBluetoothViewModel::class.java]
                    vm.refresh()
                    vm.connect(peer)
                }
                awaitCondition { vm.state.value.link.connection.status == TransportStatus.OPEN }
                radio.offer(heartbeat())
                awaitCondition { repository.vehicleState.value.connected &&
                    repository.vehicleState.value.mavlinkDiagnostics.active }
                var startError: String? = "not started"
                compose.runOnIdle {
                    startError = vm.startNtrip("http://127.0.0.1:${listener.localPort}/MOUNT",
                        allowPlainHttp = true, sendGga = false, useMissionPlannerProfile = false)
                }
                assertNull(startError)
                assertTrue("First validated correction was not sent", radio.firstWrite.await(8, TimeUnit.SECONDS))
                awaitCondition { vm.state.value.ntrip.sent == 1L }
                compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
                awaitCondition { vm.state.value.ntrip.active && vm.state.value.link.active && !radio.closed.get() }
                allowSecond.countDown()
                awaitCondition { vm.state.value.ntrip.sent == 2L && radio.writes.size == 2 }
                assertFalse("Caster closed merely because the app entered background", caster.isDone)
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                compose.runOnIdle { vm.disconnect() }
                awaitCondition { !vm.state.value.ntrip.active && !vm.state.value.link.active && radio.closed.get() }
                assertTrue("Caster socket did not close after explicit Disconnect", caster.get(8, TimeUnit.SECONDS))
                assertEquals(1, radio.connects.get())
                assertEquals(1, source.creations.get())
                assertEquals(2, radio.writes.size)
                val packet = radio.writes.last()
                assertEquals(0xfd, packet[0].toInt() and 0xff)
                assertEquals(233, packet[7].toInt() and 0xff)
                val length = packet[11].toInt() and 0xff
                assertArrayEquals(second, packet.copyOfRange(12, 12 + length))

            } finally {
                allowSecond.countDown()
                compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
                compose.runOnIdle { store.clear() }
                executor.shutdownNow()
            }
        }
    }

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (!condition() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(40)
        assertTrue("Timed out waiting for synthetic NTRIP stage", condition())
    }

    private fun readHeader(input: InputStream): String {
        val text = StringBuilder()
        while (!text.endsWith("\r\n\r\n")) {
            check(text.length < 8_192)
            val next = input.read()
            check(next >= 0)
            text.append(next.toChar())
        }
        return text.toString()
    }

    private fun heartbeat(): ByteArray {
        val payload = byteArrayOf(0, 0, 0, 0, 10, 3, 0, 4, 3)
        val body = byteArrayOf(0xfd.toByte(), 9, 0, 0, 7, 42, 1, 0, 0, 0) + payload
        val crc = MavlinkChecksum.calculate(body.copyOfRange(1, body.size), 50)
        return body + byteArrayOf(crc.toByte(), (crc shr 8).toByte())
    }

    private fun rtcm(type: Int): ByteArray {
        val bytes = ByteArray(46)
        bytes[0] = 0xd3.toByte()
        bytes[2] = 40
        bytes[3] = (type shr 4).toByte()
        bytes[4] = ((type and 15) shl 4).toByte()
        for (index in 5 until 43) bytes[index] = (index * 37).toByte()
        val crc = Rtcm3Framer.crc24q(bytes, 43)
        bytes[43] = (crc shr 16).toByte()
        bytes[44] = (crc shr 8).toByte()
        bytes[45] = crc.toByte()
        return bytes
    }

    private class FakeSerialSocket : ClassicSerialSocket {
        val writes = CopyOnWriteArrayList<ByteArray>()
        val firstWrite = CountDownLatch(1)
        val connects = AtomicInteger()
        val closed = AtomicBoolean()
        private val incoming = LinkedBlockingQueue<ByteArray>(8)
        fun offer(frame: ByteArray) { check(incoming.offer(frame)) }
        override fun connect() { connects.incrementAndGet() }
        override fun read(buffer: ByteArray): Int {
            val frame = incoming.take()
            if (closed.get()) return -1
            frame.copyInto(buffer)
            return frame.size
        }
        override fun write(data: ByteArray) {
            check(!closed.get())
            writes += data.copyOf()
            firstWrite.countDown()
        }
        override fun close() {
            closed.set(true)
            incoming.offer(ByteArray(0))
        }
    }
}
