package com.ntrwxqzk.bumperboatlagoon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ntrwxqzk.bumperboatlagoon.data.StartResult
import com.ntrwxqzk.bumperboatlagoon.ui.theme.BumperCityTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun privacyActionsKeepTheCurrentTabOnCompactScreens() {
        var opens = 0
        compose.setContent {
            BumperCityTheme {
                Box(Modifier.width(320.dp)) {
                    BumperCityApp(onOpenPolicy = { opens++ })
                }
            }
        }

        val profile = compose.onNode(hasText("Profile") and hasClickAction()).assertIsDisplayed()
        val privacy = compose.onNodeWithText("Privacy").assertIsDisplayed()
        assertTrue(privacy.fetchSemanticsNode().boundsInRoot.left >= profile.fetchSemanticsNode().boundsInRoot.right)

        profile.performClick()
        compose.onNodeWithText("Privacy Policy").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, opens) }
        profile.assertIsSelected()

        privacy.performClick()
        compose.runOnIdle { assertEquals(2, opens) }
        profile.assertIsSelected()

        val picks = compose.onNode(hasText("Match Picks") and hasClickAction())
        picks.performClick()
        privacy.performClick()
        compose.runOnIdle { assertEquals(3, opens) }
        picks.assertIsSelected()
    }

    @Test
    fun retryAfterFailedStartOpensScores() {
        var attempts = 0
        compose.setContent {
            BumperCityTheme {
                StartScreen(
                    load = {
                        attempts++
                        if (attempts == 1) StartResult.Unavailable else StartResult.Native
                    },
                    onOpenPolicy = {},
                    onOpenPage = { error("Neither retries nor scores should open the reader") },
                )
            }
        }

        compose.onNodeWithText("Scores").assertDoesNotExist()
        compose.onNodeWithText("Try again").assertIsDisplayed().performClick()
        compose.onNodeWithText("Scores").assertIsDisplayed().assertIsSelected()
        compose.runOnIdle { assertEquals(2, attempts) }
    }
}
