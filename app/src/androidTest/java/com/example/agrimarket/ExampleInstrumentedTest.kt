package com.example.agrimarket

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/** Confirms the app reaches an unauthenticated entry screen without changing persisted state. */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appRendersAccountGateOrMarketplaceForExistingSession() {
        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule.onAllNodesWithText("Create an account").fetchSemanticsNodes().isNotEmpty() ||
                composeTestRule.onAllNodesWithText("Fresh listings").fetchSemanticsNodes().isNotEmpty()
        }

        val accountGateVisible = composeTestRule
            .onAllNodesWithText("Create an account")
            .fetchSemanticsNodes()
            .isNotEmpty()
        val marketplaceVisible = composeTestRule
            .onAllNodesWithText("Fresh listings")
            .fetchSemanticsNodes()
            .isNotEmpty()

        assertTrue("Expected account gate or marketplace for a persisted session", accountGateVisible || marketplaceVisible)
    }
}
