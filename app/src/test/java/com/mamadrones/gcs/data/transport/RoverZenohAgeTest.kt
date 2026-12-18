package com.mamadrones.gcs.data.transport

import org.junit.Assert.assertEquals
import org.junit.Test

class RoverZenohAgeTest {
    @Test fun classifiesLocalReceiptAgeAtSpecifiedBoundaries() {
        assertEquals(RoverZenohAge.WAITING, roverZenohAge(3000, null))
        assertEquals(RoverZenohAge.FRESH, roverZenohAge(3000, 2000))
        assertEquals(RoverZenohAge.STALE, roverZenohAge(3001, 2000))
        assertEquals(RoverZenohAge.STALE, roverZenohAge(4500, 2000))
        assertEquals(RoverZenohAge.LOST, roverZenohAge(4501, 2000))
        assertEquals(RoverZenohAge.LOST, roverZenohAge(1900, 2000))
    }
}
