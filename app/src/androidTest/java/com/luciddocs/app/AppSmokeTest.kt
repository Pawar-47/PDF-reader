package com.luciddocs.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeTabsAndSettingsAreReachable() {
        rule.onAllNodesWithText("Lucid Docs").onFirst().assertIsDisplayed()
        rule.onNodeWithText("Open a document").assertIsDisplayed()

        rule.onNodeWithText("Tools").performClick()
        rule.onNodeWithText("Create a blank document").assertIsDisplayed()

        rule.onNodeWithText("Recent").performClick()
        rule.onAllNodesWithText("Recent").onFirst().assertIsDisplayed()

        rule.onNodeWithText("Files").performClick()
        rule.onAllNodesWithText("Files").onFirst().assertIsDisplayed()

        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Privacy & offline").assertIsDisplayed()
    }

    @Test
    fun quickAccessTilesKeepIdenticalDimensions() {
        val heights = DocumentKind.entries.map { kind ->
            val bounds = rule.onNodeWithContentDescription("Open a ${kind.title} file").getBoundsInRoot()
            (bounds.bottom - bounds.top).value
        }
        val widths = DocumentKind.entries.map { kind ->
            val bounds = rule.onNodeWithContentDescription("Open a ${kind.title} file").getBoundsInRoot()
            (bounds.right - bounds.left).value
        }
        assertTrue("Quick Access tiles share one height", heights.maxOrNull()!! - heights.minOrNull()!! < 0.5f)
        assertTrue("Quick Access tiles share one width", widths.maxOrNull()!! - widths.minOrNull()!! < 0.5f)
    }
}
