package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.data.transport.RoverMessageFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Synthetic messages only; no connection is opened. */
@RunWith(AndroidJUnit4::class)
class RoverMessageFieldsTest {
    private fun fields(json: String) = RoverMessageFields.of(json.toByteArray()).associateBy { it.path }

    @Test fun listsNestedValuesIncludingFieldsTheAppDoesNotUse() {
        val shown = fields("""{"seq":42,"armed":false,"faults":["IMU_STALE"],"gps":{"rtk":2,"hdop":0.7},
            "components":{"esp32":"OK"},"mode_reason":"sbus switch","empty":[]}""")
        assertEquals(42.0, shown.getValue("seq").number!!, 0.0)
        assertEquals(0.7, shown.getValue("gps.hdop").number!!, 0.0)
        assertEquals("false", shown.getValue("armed").text)
        assertEquals("IMU_STALE", shown.getValue("faults").text)
        assertEquals("OK", shown.getValue("components.esp32").text)
        assertEquals("sbus switch", shown.getValue("mode_reason").text)
        assertEquals("none", shown.getValue("empty").text)
    }

    @Test fun unknownTextIsNeverShown() {
        val shown = fields("""{"token":"s3cret","note":{"key":"s3cret"},"list":["s3cret"]}""")
        assertFalse(shown.values.any { "s3cret" in it.text })
        assertEquals("hidden text, 6 characters", shown.getValue("token").text)
        assertEquals("1 items", shown.getValue("list").text)
    }

    @Test fun badOrOversizedInputGivesNoFields() {
        assertTrue(RoverMessageFields.of("{bad".toByteArray()).isEmpty())
        assertTrue(RoverMessageFields.of(ByteArray(5_000) { 32 }).isEmpty())
        assertEquals(64, RoverMessageFields.of((0 until 90).joinToString(",", "{", "}") { "\"f$it\":$it" }.toByteArray()).size)
    }
}
