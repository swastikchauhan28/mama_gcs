package com.mamadrones.gcs

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

/** A local, disconnected dialog check: no caster or vehicle socket is opened. */
class NtripPromptUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun bluetoothUrlFormatIsCheckedWithoutAConnectedCube() {
        compose.onNodeWithTag("station-menu").performClick()
        compose.onNodeWithTag("menu-general").performClick()
        compose.onNodeWithTag("category-classic-bluetooth").performScrollTo().performClick()
        compose.onNodeWithTag("classic-ntrip-start").performScrollTo().performClick()
        compose.onNodeWithTag("classic-ntrip-url")
            .performTextInput("http://demo:sample@192.0.2.4/MOUNT")
        compose.onNodeWithTag("classic-ntrip-confirm").performClick()
        compose.onNodeWithTag("classic-ntrip-prompt-error").performScrollTo()
            .assertTextEquals("Add a valid caster port after the host, for example :2101.")
    }

    @Test fun tcpRtkPanelStartsWithNoStreamEvidence() {
        compose.onNodeWithTag("station-menu").performClick()
        compose.onNodeWithTag("menu-general").performClick()
        compose.onNodeWithTag("category-tcp").performScrollTo().performClick()
        compose.onNodeWithTag("ntrip-input-rate").performScrollTo()
            .assertTextEquals("Caster input: 0 bps")
        compose.onNodeWithTag("ntrip-output-rate").performScrollTo()
            .assertTextEquals("Validated RTCM forwarded: 0 bps")
        compose.onNodeWithTag("ntrip-base-id").performScrollTo()
            .assertTextEquals("Reference station ID: Unavailable")
        compose.onNodeWithTag("ntrip-type-1077").assertDoesNotExist()
        compose.onNodeWithTag("rtk-receiver-panel").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("rtk-receiver-empty").performScrollTo()
            .assertTextEquals("Connect this Cube link to observe receiver RTK reports.")
        compose.onNodeWithTag("rtk-session-log").performScrollTo().assertIsDisplayed()
    }

    @Test fun tcpFormatCheckStaysLocalWithoutALink() {
        compose.onNodeWithTag("station-menu").performClick()
        compose.onNodeWithTag("menu-general").performClick()
        compose.onNodeWithTag("category-tcp").performScrollTo().performClick()
        compose.onNodeWithTag("ntrip-start").performScrollTo().performClick()
        compose.onNodeWithTag("ntrip-url")
            .performTextInput("http://demo:sample@192.0.2,4:2105/MOUNT")
        compose.onNodeWithTag("ntrip-check-format").performScrollTo().performClick()
        compose.onNodeWithTag("ntrip-format-result").performScrollTo()
            .assertTextEquals("Check caster host punctuation: use periods in an IPv4 address, not commas or brackets.")
    }

    @Test fun remoteHostPromptRequiresExplicitHttpOptInAndCanBeCancelled() {
        compose.onNodeWithTag("station-menu").performClick()
        compose.onNodeWithTag("menu-general").performClick()
        compose.onNodeWithTag("category-tcp").performScrollTo().performClick()
        compose.onNodeWithTag("ntrip-start").performScrollTo().performClick()

        compose.onNodeWithText("NTRIP remote host").assertIsDisplayed()
        compose.onNodeWithTag("ntrip-url").performTextInput("http://demo:sample@127.0.0.1:2105/TEST")
        compose.onNodeWithText("HTTP is unencrypted.", substring = true).assertExists()
        compose.onNodeWithTag("ntrip-http-opt-in").assertIsOff()
        compose.onNodeWithTag("ntrip-gga").assertIsOff()
        compose.onNodeWithText("For this session only.", substring = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ntrip-mp-profile").performScrollTo().assertIsOff()
        compose.onNodeWithTag("ntrip-mp-profile").performClick()
        compose.onNodeWithText("Cancel").performClick()

        compose.onNodeWithText("NTRIP remote host").assertDoesNotExist()
        compose.onNodeWithTag("ntrip-status").performScrollTo().assertTextEquals("NTRIP: Stopped")
        compose.onNodeWithTag("ntrip-start").performScrollTo().performClick()
        compose.onNodeWithTag("ntrip-mp-profile").performScrollTo().assertIsOff()
    }
}
