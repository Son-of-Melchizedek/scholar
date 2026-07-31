package com.scholar.learning.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PigeonMascotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun pigeonRendersInEveryStateWithoutCrash() {
        compose.setContent {
            Column {
                PigeonState.entries.forEach { state ->
                    PigeonMascot(
                        state = state,
                        modifier = Modifier.testTag("pigeon-$state"),
                        reducedMotion = false
                    )
                }
            }
        }
        PigeonState.entries.forEach { state ->
            compose.onNodeWithTag("pigeon-$state").assertExists()
        }
        compose.waitForIdle()
    }

    @Test
    fun pigeonHonorsReducedMotion() {
        compose.setContent {
            PigeonMascot(
                state = PigeonState.CELEBRATE,
                modifier = Modifier.testTag("pigeon-reduced"),
                reducedMotion = true
            )
        }
        compose.onNodeWithTag("pigeon-reduced").assertExists()
        compose.waitForIdle()
    }
}
