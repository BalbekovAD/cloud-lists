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
            val mode = window.location.search
            if (window.location.hostname == "127.0.0.1" && mode in setOf("?integration", "?auth")) {
                scope.launch {
                    Emulator().verify(authOnly = mode == "?auth")
                    document.body!!.setAttribute("data-rest", "pass")
                }
            }
        }
    }
}
