package com.mamadrones.gcs.presentation.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class RoverZenohStatusLabelTest {
    @Test fun `off opening and waiting never read as live`() {
        assertEquals("Rover not connected", roverZenohStatusLabel(RoverZenohUiState(), 10_000))
        assertEquals("Connecting to rover", roverZenohStatusLabel(
            RoverZenohUiState(opening = true), 10_000))
        assertEquals("Waiting for rover data", roverZenohStatusLabel(
            RoverZenohUiState(sessionOpen = true), 10_000))
    }

    @Test fun `only a report under one second old reads as live`() {
        val state = RoverZenohUiState(sessionOpen = true, receivedAtMs = 10_000)
        assertEquals("Rover data live", roverZenohStatusLabel(state, 11_000))
        assertEquals("Rover data delayed", roverZenohStatusLabel(state, 11_001))
        assertEquals("No rover data", roverZenohStatusLabel(state, 12_501))
    }
}
