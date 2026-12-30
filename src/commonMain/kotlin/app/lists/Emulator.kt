package app.lists

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val TIMEOUT_MS = 10000L
private const val PROJECT = "demo-shopping-lists"
private const val AUTH = "identitytoolkit.googleapis.com/v1/accounts"
private const val STORE = "v1/projects/$PROJECT/databases/(default)/documents/probes"

private fun JsonObject.field(name: String) = getValue(name).jsonPrimitive.content

class Emulator(androidAvd: Boolean = false) {
    private val host = if (androidAvd) "10.0.2.2" else "127.0.0.1"
    private val client = HttpClient {
        followRedirects = false
        install(HttpTimeout) { requestTimeoutMillis = TIMEOUT_MS }
    }

    private suspend fun call(
        path: String,
        method: HttpMethod,
        body: String? = null,
        token: String? = null,
        status: Int = HttpStatusCode.OK.value
    ): String {
        val response = client.request("http://$host:$path") {
            this.method = method
            token?.let { bearerAuth(it) }
            body?.let {
                contentType(ContentType.Application.Json)
                setBody(it)
            }
        }
        check(response.status.value == status) { "Expected $status, received ${response.status.value}" }
        return response.bodyAsText()
    }

    private suspend fun auth(action: String, data: JsonObject): JsonObject =
        Json.parseToJsonElement(call("9099/$action?key=demo", HttpMethod.Post, data.toString())).jsonObject

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun account(block: suspend (String, String) -> Unit) {
        val credentials = buildJsonObject {
            put("email", "${Uuid.random()}@example.invalid")
            put("password", Uuid.random().toString())
            put("returnSecureToken", true)
        }
        val created = auth("$AUTH:signUp", credentials)
        try {
            val session = auth("$AUTH:signInWithPassword", credentials)
            val fresh = auth("securetoken.googleapis.com/v1/token", buildJsonObject {
                put("grant_type", "refresh_token")
                put("refresh_token", session.field("refreshToken"))
            })
            check(fresh.field("user_id") == created.field("localId"))
            block(created.field("localId"), fresh.field("id_token"))
        } finally {
            auth("$AUTH:delete", buildJsonObject { put("idToken", created.field("idToken")) })
        }
    }

    private fun document(value: String) = """{"fields":{"value":{"stringValue":"$value"}}}"""

    private suspend fun records(uid: String, token: String, other: String) {
        val root = "8188/$STORE/$uid"
        val collection = "$root/records"
        val item = "$collection/probe"
        call("$collection?documentId=probe", HttpMethod.Post, document("a"), token)
        try {
            val first = call(item, HttpMethod.Get, token = token)
            val stamp = Json.parseToJsonElement(first).jsonObject.field("updateTime").encodeURLParameter()
            check(first.contains("stringValue"))
            forbidden(item, other)
            val guarded = "$item?currentDocument.updateTime=$stamp"
            call(guarded, HttpMethod.Patch, document("b"), token)
            val stale = call(guarded, HttpMethod.Patch, document("c"), token, HttpStatusCode.BadRequest.value)
            check("FAILED_PRECONDITION" in stale)
            val query = """{"structuredQuery":{"from":[{"collectionId":"records"}]}}"""
            val result = call("$root:runQuery", HttpMethod.Post, query, token)
            check(Regex(""""stringValue"\s*:\s*"b"""").containsMatchIn(result))
            call("$root:runQuery", HttpMethod.Post, query, other, HttpStatusCode.Forbidden.value)
        } finally {
            call(item, HttpMethod.Delete, token = token)
        }
        call(item, HttpMethod.Get, token = token, status = HttpStatusCode.NotFound.value)
    }

    private suspend fun forbidden(item: String, other: String) {
        call(item, HttpMethod.Get, status = HttpStatusCode.Forbidden.value)
        call(item, HttpMethod.Delete, status = HttpStatusCode.Forbidden.value)
        call(item, HttpMethod.Patch, document("x"), status = HttpStatusCode.Forbidden.value)
        call("${item}2", HttpMethod.Patch, document("x"), status = HttpStatusCode.Forbidden.value)
        call(item, HttpMethod.Get, token = other, status = HttpStatusCode.Forbidden.value)
        call(item, HttpMethod.Patch, document("x"), other, HttpStatusCode.Forbidden.value)
        call(item, HttpMethod.Delete, token = other, status = HttpStatusCode.Forbidden.value)
        call("${item}2", HttpMethod.Patch, document("x"), other, HttpStatusCode.Forbidden.value)
    }

    suspend fun verify(authOnly: Boolean = false) {
        try {
            account { uid, token ->
                account { otherUid, other ->
                    check(uid != otherUid)
                    if (!authOnly) records(uid, token, other)
                }
            }
        } finally {
            client.close()
        }
    }
}
