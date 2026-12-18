package com.mamadrones.gcs

import com.mamadrones.gcs.data.transport.RoverJsonLineFramer
import com.mamadrones.gcs.data.transport.roverBridgeLocalHost
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class RoverJsonLineFramerTest {
    @Test fun boundsAndFramesWithoutLosingPartialLines() {
        val framer = RoverJsonLineFramer(8)
        assertNull(framer.offer('a'.code))
        assertNull(framer.offer('b'.code))
        assertEquals("ab", framer.offer('\n'.code))
        assertNull(framer.offer('c'.code))
        assertEquals("c", framer.offer('\n'.code))
        repeat(8) { framer.offer('x'.code) }
        try { framer.offer('x'.code); fail("oversized line accepted") }
        catch (_: IOException) { }
    }

    @Test fun localAddressOnly() {
        assertTrue(roverBridgeLocalHost("192.168.1.5"))
        assertTrue(roverBridgeLocalHost("10.0.0.1"))
        assertTrue(roverBridgeLocalHost("172.31.0.2"))
        assertTrue(roverBridgeLocalHost("127.0.0.1"))
        listOf("example.com", "8.8.8.8", "172.32.0.1", "192.168.1.999", "192.168.01.2", "192.168.1.2:5765")
            .forEach { assertFalse(it, roverBridgeLocalHost(it)) }
    }

    @Test fun rejectsInvalidUtf8AndAcceptsCrLf() {
        val framer = RoverJsonLineFramer()
        framer.offer(0xC3)
        try { framer.offer('\n'.code); fail("invalid UTF-8 accepted") }
        catch (_: IOException) { }
        assertNull(framer.offer('o'.code))
        assertNull(framer.offer('k'.code))
        assertNull(framer.offer('\r'.code))
        assertEquals("ok", framer.offer('\n'.code))
    }
}
