package com.droidforge.ai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DroidForgeUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomNavigationAndModelCenterLaunchCleanly() {
        composeRule.onNodeWithText("DroidForgeAI").assertIsDisplayed()
        composeRule.onNodeWithText("AI Model Center").performClick()
        composeRule.onNodeWithText("Qwen2.5-3B-Instruct").assertIsDisplayed()
        composeRule.onNodeWithText("Back").performClick()
        composeRule.onNodeWithText("Build").performClick()
        composeRule.onNodeWithText("Offline Build Engine").assertIsDisplayed()
    }
}
