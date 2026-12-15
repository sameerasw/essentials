package com.sameerasw.essentials.island.ui.components

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RollingTextTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun mixedScriptCharactersShareBaselineAfterTextUpdates() {
        val text = mutableStateOf("下午3:48")
        compose.setContent { RollingText(text.value) }
        assertSharedBaseline(text.value)

        compose.runOnIdle { text.value = "下午3:59" }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        assertSharedBaseline(text.value)
    }

    private fun assertSharedBaseline(text: String) {
        val baselines = text.map { char ->
            val node = compose.onNodeWithText(char.toString())
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            node.fetchSemanticsNode().positionInRoot.y + layouts.single().firstBaseline
        }
        baselines.forEach { baseline ->
            assertEquals("Character baselines for $text", baselines.first(), baseline, 1f)
        }
    }
}
