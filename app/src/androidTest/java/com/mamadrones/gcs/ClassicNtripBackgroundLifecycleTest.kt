package com.mamadrones.gcs

import android.os.SystemClock
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModelProvider
import com.mamadrones.gcs.data.transport.bluetooth.ClassicBluetoothPeer
import com.mamadrones.gcs.data.transport.bluetooth.ClassicLinkState
import com.mamadrones.gcs.domain.model.ConnectionState
import com.mamadrones.gcs.domain.model.TransportStatus
import com.mamadrones.gcs.presentation.screens.ClassicBluetoothViewModel
import com.mamadrones.gcs.presentation.screens.ClassicNtripState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Synthetic state only. Android ProcessLifecycleOwner must stop the real ViewModel on background. */
class ClassicNtripBackgroundLifecycleTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun backgroundStopsSyntheticNtripAndDoesNotAutoReconnect() {
        val activity = compose.activity
        val vm = ViewModelProvider(activity)[ClassicBluetoothViewModel::class.java]
        val job = Job()
        try {
            compose.runOnIdle {
                // The emulator has no paired radio: mark the controller as a synthetic selected link.
                // No socket, NTRIP client, or correction worker is created in this Android test.
                val controller = field(vm, "controller")
                @Suppress("UNCHECKED_CAST")
                val link = field(controller, "mutableState") as MutableStateFlow<ClassicLinkState>
                link.value = ClassicLinkState(ClassicBluetoothPeer("00:11:22:33:44:55", "Synthetic"),
                    true, ConnectionState(TransportStatus.OPEN,
                        connectedAtElapsedMillis = SystemClock.elapsedRealtime()))
                @Suppress("UNCHECKED_CAST")
                val ntrip = field(vm, "ntrip") as MutableStateFlow<ClassicNtripState>
                setField(vm, "ntripJob", job)
                ntrip.value = ClassicNtripState(active = true, status = "Synthetic session",
                    target = "example.invalid:2101/MOUNT")
            }
            awaitCondition { vm.state.value.ntrip.active && vm.state.value.link.active }
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            try {
                awaitCondition { !vm.state.value.ntrip.active && !vm.state.value.link.active }
            } catch (failure: AssertionError) {
                throw AssertionError("${failure.message}; activity=${activity.lifecycle.currentState}" +
                    "; ntrip=${vm.state.value.ntrip.active}; link=${vm.state.value.link.active}" +
                    "; jobCancelled=${job.isCancelled}", failure)
            }
            assertTrue("Background stop must cancel NTRIP work", job.isCancelled)
            assertEquals("Stopped", vm.state.value.ntrip.status)
            assertNull(vm.state.value.ntrip.target)
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            Thread.sleep(1_000)
            assertFalse("Foreground return must not restart NTRIP", vm.state.value.ntrip.active)
            assertFalse("Foreground return must not reconnect radio", vm.state.value.link.active)
        } finally {
            compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            vm.disconnect()
        }
    }

    private fun field(target: Any, name: String): Any {
        val member = target.javaClass.getDeclaredField(name)
        member.isAccessible = true
        return member.get(target)
    }

    private fun setField(target: Any, name: String, value: Any) {
        val member = target.javaClass.getDeclaredField(name)
        member.isAccessible = true
        member.set(target, value)
    }

    private fun awaitCondition(predicate: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (!predicate() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(50)
        assertTrue("Timed out waiting for Android lifecycle state; process=" +
            ProcessLifecycleOwner.get().lifecycle.currentState, predicate())
    }

}
