package app.lists

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    var title by remember { mutableStateOf("Cloud Lists") }
    Window(onCloseRequest = ::exitApplication, title = title) {
        renderProbe { title = "Probe $it" }
    }
}
