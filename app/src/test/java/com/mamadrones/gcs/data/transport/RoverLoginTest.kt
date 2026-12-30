package com.mamadrones.gcs.data.transport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class RoverLoginTest {
    private val login = RoverLogin("192.168.1.2", "operator", "p\"a\nß 1", "fixture-token", "https://u:p%40@caster.test:443/M")

    @Test fun everyFieldSurvivesSaving() {
        assertEquals(login, RoverLogin.decode(login.encode()))
        assertEquals(RoverLogin(), RoverLogin.decode(RoverLogin().encode()))
    }

    @Test fun damagedOrForeignDataIsRefused() {
        for (text in listOf("", "2" + login.encode().drop(1), login.encode() + "\n", login.encode().substringBeforeLast('\n'),
            login.copy(host = "8.8.8.8").encode(), login.copy(token = "a\"b").encode()))
            assertThrows(IllegalArgumentException::class.java) { RoverLogin.decode(text) }
    }

    @Test fun textFormShowsNothing() {
        assertEquals("RoverLogin(redacted)", login.toString())
        assertFalse(RoverLogin(account = "operator").hasAccount)
    }
}
