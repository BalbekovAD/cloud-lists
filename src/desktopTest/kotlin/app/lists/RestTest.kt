package app.lists

import kotlinx.coroutines.runBlocking
import kotlin.test.Test

class RestTest {
    @Test
    fun permissionsAndConcurrentWrites() = runBlocking {
        Emulator().verify()
    }
}
