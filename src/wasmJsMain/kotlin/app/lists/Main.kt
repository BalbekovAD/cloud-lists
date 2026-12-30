package app.lists

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import kotlinx.browser.window
import kotlinx.coroutines.launch

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            document.title = "Ready"
        }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        renderProbe {
            document.title = "Probe $it"
            if (window.location.hostname == "127.0.0.1" && window.location.search == "?integration") {
                scope.launch {
                    Emulator().verify()
                    document.body!!.setAttribute("data-rest", "pass")
                }
            }
        }
    }
}
