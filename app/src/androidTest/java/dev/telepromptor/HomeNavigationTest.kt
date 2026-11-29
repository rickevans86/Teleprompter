package dev.telepromptor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class HomeNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun bothModesOpenFromTheHomeScreen() {
        compose.onNodeWithText("HOST").performScrollTo().performClick()
        compose.onNodeWithText("Script editor").assertIsDisplayed()
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("CLIENT").performScrollTo().performClick()
        compose.onNodeWithText("Scan Wi-Fi QR code").assertIsDisplayed()
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Teleprompter").assertIsDisplayed()
    }

    @Test
    fun settingsShowsInstalledVersionAndUpdateAction() {
        compose.onNodeWithText("Settings").performScrollTo().performClick()
        compose.onNodeWithText("Installed version ${BuildConfig.VERSION_NAME}").assertIsDisplayed()
        compose.onNodeWithText("Check for updates").assertIsDisplayed()
        compose.onNodeWithContentDescription("Latest Teleprompter APK download QR code").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Back").performScrollTo().performClick()
        compose.onNodeWithText("Teleprompter").assertIsDisplayed()
    }
}
