package com.mamadrones.gcs

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mamadrones.gcs.data.transport.RoverJsonTelemetryParser
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoverJsonTelemetryParserTest {
    private val valid = """{"ts":1700000000.123,"mode":1,"armed":true,"estop":false,"faults":[],"gps":{"lat":0.0,"lon":0.0,"rtk":2},"vel_mps":0.45}"""

    @Test fun acceptsSpecifiedTelemetry() {
        val parsed = RoverJsonTelemetryParser.parse(valid)
        assertNotNull(parsed)
        assertEquals(1, parsed!!.mode)
        assertEquals(2, parsed.rtk)
        assertEquals(0.45, parsed.speedMps, 0.001)
        assertEquals(0.0, parsed.latitude, 0.0)
        assertEquals(0.0, parsed.longitude, 0.0)
    }

    @Test fun acceptsSignedSpeedAndRejectsImplausibleSpeed() {
        for (value in listOf("-0.35", "-0.0", "1.2"))
            assertEquals(value.toDouble(), RoverJsonTelemetryParser.parse(valid.replace("0.45", value))!!.speedMps, 0.0)
        for (value in listOf("-100.1", "100.1"))
            assertNull(RoverJsonTelemetryParser.parse(valid.replace("0.45", value)))
    }

    @Test fun acceptsAppLinkLostButNotAnUnknownFault() {
        assertEquals(listOf("APP_LINK_LOST"),
            RoverJsonTelemetryParser.parse(valid.replace("\"faults\":[]", "\"faults\":[\"APP_LINK_LOST\"]"))!!.faults)
        assertNull(RoverJsonTelemetryParser.parse(valid.replace("\"faults\":[]", "\"faults\":[\"OTHER\"]")))
    }

    @Test fun rejectsMalformedAndCoercedFields() {
        assertNull(RoverJsonTelemetryParser.parse("{bad"))
        assertNull(RoverJsonTelemetryParser.parse(valid.replace("\"mode\":1", "\"mode\":\"1\"")))
        assertNull(RoverJsonTelemetryParser.parse(valid.replace("\"rtk\":2", "\"rtk\":5")))
        assertNull(RoverJsonTelemetryParser.parse(valid.replace("\"lat\":0.0", "\"lat\":91")))
        assertNull(RoverJsonTelemetryParser.parse(valid.replace("\"armed\":true", "\"armed\":\"true\"")))
        assertNull(RoverJsonTelemetryParser.parse("""{"ack":true}"""))
    }
}
