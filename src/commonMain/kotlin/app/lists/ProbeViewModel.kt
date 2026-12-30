package app.lists

import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class ProbeViewModel {
    private val counter = MutableStateFlow(0)
    val clicks = counter.asStateFlow()

    fun increment() {
        counter.value++
    }
}

@Composable
fun renderProbe(onClick: (Int) -> Unit = {}) {
    val model = remember { ProbeViewModel() }
    val count by model.clicks.collectAsState()
    MaterialTheme {
        Button(
            modifier = Modifier.testTag("increment"),
            onClick = {
                model.increment()
                onClick(model.clicks.value)
            }
        ) {
            Text("Probe $count")
        }
    }
}
