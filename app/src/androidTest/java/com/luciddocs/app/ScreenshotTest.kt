package com.luciddocs.app

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Captures the main screens in light and dark themes as PNG files so CI can publish them for a
 * visual review. The test itself only asserts that every capture produced a real bitmap.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shoot(name: String) {
        rule.waitForIdle()
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val directory = File(rule.activity.filesDir, "screenshots").apply { mkdirs() }
        val file = File(directory, "$name.png")
        FileOutputStream(file).use { out -> bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
        assertTrue("Screenshot $name was written", file.length() > 1000L)
    }

    @Test
    fun captureMainScreensInLightAndDark() {
        shoot("01-home-light")

        rule.onNodeWithContentDescription("Switch to dark theme").performClick()
        shoot("02-home-dark")
        rule.onNodeWithContentDescription("Switch to light theme").performClick()

        rule.onNodeWithText("Recent").performClick()
        shoot("03-recent-light")

        rule.onNodeWithText("Files").performClick()
        shoot("04-files-light")

        rule.onNodeWithText("Tools").performClick()
        shoot("05-tools-light")

        rule.onNodeWithText("Settings").performClick()
        shoot("06-settings-light")

        rule.onNodeWithText("Dark").performClick()
        shoot("07-settings-dark")
    }
}
