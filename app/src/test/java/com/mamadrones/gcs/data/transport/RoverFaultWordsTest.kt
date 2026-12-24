package com.mamadrones.gcs.data.transport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoverFaultWordsTest {
    @Test fun `app link loss warns only in self-driving modes`() {
        listOf(2, 3, 4).forEach { assertTrue(roverFaultMatters("APP_LINK_LOST", it)) }
        listOf(0, 1, 255, null).forEach { assertFalse(roverFaultMatters("APP_LINK_LOST", it)) }
        assertEquals("Rover lost contact with the app", roverFaultHelp("APP_LINK_LOST", 4).title)
        assertEquals("App is not controlling the rover", roverFaultHelp("APP_LINK_LOST", 0).title)
    }

    @Test fun `other faults always matter`() {
        assertTrue(roverFaultMatters("ESTOP_ACTIVE", 0))
    }

    private fun report(mode: Int, lost: Boolean) = RoverZenohTelemetry(
        RoverJsonTelemetry(1.0, mode, false, false, if (lost) listOf("APP_LINK_LOST") else emptyList(), 1, 0.0, 0.0, 0.0),
        "zenoh_remote", null)

    @Test fun `loss during self-driving stays a warning after the rover disarms`() {
        val running = report(4, false).following(null)
        val stopped = report(0, true).following(running)
        val later = report(0, true).following(stopped)
        assertEquals(4, later.faultMode)
        assertEquals(0, report(0, false).following(later).faultMode)
    }

    @Test fun `loss reported while idle stays quiet`() {
        val idle = report(0, true).following(null)
        assertEquals(0, report(0, true).following(idle).faultMode)
    }

    @Test fun `self-driving started while already idle does not latch`() {
        val idle = report(0, true).following(null)
        val auto = report(2, true).following(idle)
        assertEquals(0, report(0, true).following(auto).faultMode)
    }

    @Test fun `remote-only control never needs the app`() {
        assertEquals(0, report(2, true).copy(controlOwner = "r12_only").faultMode)
    }
}
