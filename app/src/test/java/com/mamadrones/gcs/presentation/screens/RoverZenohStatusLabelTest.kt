package com.mamadrones.gcs.presentation.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class RoverZenohStatusLabelTest {
    @Test fun `off opening and waiting remain unverified`() {
        assertEquals("Zenoh off · unverified", roverZenohStatusLabel(RoverZenohUiState(), 10_000))
        assertEquals("Zenoh opening · unverified", roverZenohStatusLabel(
            RoverZenohUiState(opening = true), 10_000))
        assertEquals("Zenoh waiting · unverified", roverZenohStatusLabel(
            RoverZenohUiState(sessionOpen = true), 10_000))
    }

    @Test fun `receipt age changes the unverified label without implying authority`() {
        val state = RoverZenohUiState(sessionOpen = true, receivedAtMs = 10_000)
        assertEquals("Zenoh recent · unverified", roverZenohStatusLabel(state, 11_000))
        assertEquals("Zenoh stale · unverified", roverZenohStatusLabel(state, 11_001))
        assertEquals("Zenoh silent · unverified", roverZenohStatusLabel(state, 12_501))
    }
}
