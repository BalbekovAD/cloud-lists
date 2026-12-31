package app.lists

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import kotlinx.coroutines.runBlocking
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertFailsWith

class NetworkTest {
    @Test
    fun connectedPeerWithoutResponseTimesOut() {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { peer ->
            HttpClient {
                install(HttpTimeout) { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
            }.use { client ->
                assertFailsWith<HttpRequestTimeoutException> {
                    runBlocking { client.get("http://127.0.0.1:${peer.localPort}/") }
                }
            }
        }
    }

    private companion object {
        const val REQUEST_TIMEOUT_MS = 1000L
    }
}
