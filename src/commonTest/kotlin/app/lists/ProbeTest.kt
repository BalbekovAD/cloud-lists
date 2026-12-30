package app.lists

import kotlin.test.Test
import kotlin.test.assertEquals

class ProbeTest {
    @Test
    fun stateIsIndependent() {
        val first = ProbeViewModel()
        val second = ProbeViewModel()
        first.increment()
        assertEquals(1, first.clicks.value)
        assertEquals(0, second.clicks.value)
    }
}
