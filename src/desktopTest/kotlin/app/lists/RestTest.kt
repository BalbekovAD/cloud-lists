package app.lists

import kotlinx.coroutines.runBlocking
import kotlin.test.Test

class RestTest {
    @Test
    fun twoSessions() = runBlocking {
        Emulator().verify(authOnly = true)
    }

    @Test
    fun permissionsAndConcurrentWrites() = runBlocking {
        Emulator().verify()
    }
}
