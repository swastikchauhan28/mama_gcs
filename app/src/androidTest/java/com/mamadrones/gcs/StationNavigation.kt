package com.mamadrones.gcs

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeTestRule

/** Navigate through the visible station menu. Opening a workspace never opens a hardware link. */
fun ComposeTestRule.openWorkspace(route: String) {
    if (route == "control") {
        onNodeWithTag("safety-shortcut").performClick()
    } else {
        val parent = when (route) {
            "map-settings" -> "general"
            "map" -> "dashboard"
            else -> route
        }
        onNodeWithTag("station-menu").performClick()
        onNodeWithTag("menu-$parent").performClick()
        if (parent != route && route != "map") {
            onNodeWithTag("category-$route").performScrollTo().assertIsDisplayed().performClick()
        }
    }
}

/** Both layouts must require physical-stop verification without implying it has passed. */
fun ComposeTestRule.assertMonitoringOnlySafety() {
    onNodeWithTag("safety-state").assertTextEquals("Not connected to the rover")
    onNodeWithTag("safety-estop").assertIsDisplayed().assertIsNotEnabled()
    onNodeWithText("In an emergency use the R12 E-stop or cut motor power")
        .assertIsDisplayed()
    onNodeWithTag("safety-shortcut").assertIsDisplayed().assertIsEnabled()
}

fun ComposeTestRule.openMissionFiles() {
    if (onAllNodesWithText("Close files").fetchSemanticsNodes().isEmpty()) {
        onNodeWithTag("mission-file-menu").performClick()
    }
}

fun ComposeTestRule.selectMissionTab(tab: String) {
    onNodeWithTag("mission-editor").performScrollToIndex(0)
    onNodeWithTag("mission-tab-$tab").performClick()
}
