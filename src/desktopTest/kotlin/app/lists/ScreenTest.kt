package app.lists

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ScreenTest {
    @Test
    fun clickChangesLabel() = runComposeUiTest {
        setContent { renderProbe() }
        onNodeWithTag("increment").assertTextEquals("Probe 0").performClick().assertTextEquals("Probe 1")
    }
}
