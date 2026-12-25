package com.mamadrones.gcs.presentation.components

import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

/** The heading arithmetic only. No phone sensor is involved. */
class PhoneCompassTest {
    /** Device-to-world matrix of a level phone whose natural top edge faces [degrees], face up. */
    private fun level(degrees: Double): FloatArray {
        val a = Math.toRadians(degrees)
        val s = sin(a).toFloat(); val c = cos(a).toFloat()
        return floatArrayOf(c, s, 0f, -s, c, 0f, 0f, 0f, 1f)
    }

    @Test fun headingFollowsTheTopOfTheScreenInEveryDisplayRotation() {
        for (top in listOf(0.0, 45.0, 90.0, 180.0, 270.0)) {
            // Rotation 1 means the natural right edge is at the top, so it faces 90 degrees further right.
            for ((rotation, extra) in listOf(0 to 0.0, 1 to 90.0, 2 to 180.0, 3 to 270.0)) {
                val heading = phoneCompass(level(top), rotation, false).headingDeg!!
                val difference = (heading - top - extra).mod(360.0)
                assertTrue("$top/$rotation: $heading", difference < 0.01 || difference > 359.99)
            }
        }
    }

    @Test fun tiltedOrFaceDownPhoneIsNotFlat() {
        assertTrue(phoneCompass(level(10.0), 1, false).flat)
        assertFalse(phoneCompass(level(10.0).also { it[8] = 0.5f }, 1, false).flat)
        assertFalse(phoneCompass(level(10.0).also { it[8] = -1f }, 1, false).flat)
    }

    @Test fun directionNamesWrapAtNorth() {
        assertEquals("North", compassDirectionName(359.0))
        assertEquals("North", compassDirectionName(3.0))
        assertEquals("East", compassDirectionName(92.0))
        assertEquals("North-west", compassDirectionName(315.0))
    }
}
