package maro.probe.data

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

sealed interface ApiResult {
    data class Success(val result: ProbeResult) : ApiResult
    data class Failure(val error: ProbeError) : ApiResult
}

/** Turns a status code and body into the app's own outcome. Pure, so every branch is tested. */
object ApiRules {

    fun interpret(code: Int, body: String): ApiResult = when {
        code in 200..299 -> {
            try {
                ApiResult.Success(ProbeParser.parse(body))
            } catch (e: Exception) {
                ApiResult.Failure(ProbeError(ErrorKind.Unexpected, e.message, code))
            }
        }
        code == 400 -> ApiResult.Failure(ProbeError(ErrorKind.Unreadable, messageFrom(body), code))
        code == 401 -> ApiResult.Failure(ProbeError(ErrorKind.Unauthorized, messageFrom(body), code))
        code == 403 -> ApiResult.Failure(ProbeError(ErrorKind.Forbidden, messageFrom(body), code))
        code == 404 -> ApiResult.Failure(ProbeError(ErrorKind.NotFound, messageFrom(body), code))
        code == 429 -> ApiResult.Failure(ProbeError(ErrorKind.RateLimited, messageFrom(body), code))
        code in 500..599 -> ApiResult.Failure(ProbeError(ErrorKind.Server, messageFrom(body), code))
        else -> ApiResult.Failure(ProbeError(ErrorKind.Unexpected, messageFrom(body), code))
    }

    /** The API puts its own sentence in "response" (a string) or in errors[0].detail. */
    fun messageFrom(body: String): String? {
        if (body.isBlank()) return null
        return try {
            val root = JSONObject(body)
            val response = root.opt("response")
            if (response is String && response.isNotBlank()) return response
            val errors = root.optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                val first = errors.optJSONObject(0)
                val detail = first?.optString("detail")
                if (!detail.isNullOrBlank()) return detail
                val title = first?.optString("title")
                if (!title.isNullOrBlank()) return title
            }
            val message = root.optString("message")
            message.takeIf { it.isNotBlank() && it != "ok" }
        } catch (e: Exception) {
            null
        }
    }
}

/** Blocking on purpose: the caller runs it on a worker thread, so the app needs no coroutines. */
class ProbeApi {

    fun probe(link: String, key: String): ApiResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(UrlRules.endpoint(link)).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("x-api-key", key)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Accept-Encoding", "identity")
                connectTimeout = 20_000
                readTimeout = 90_000
                useCaches = false
            }
            val code = conn.responseCode
            ApiRules.interpret(code, readBody(conn, code))
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure(ProbeError(ErrorKind.Timeout))
        } catch (e: IOException) {
            ApiResult.Failure(ProbeError(ErrorKind.Network, e.message))
        } catch (e: Exception) {
            ApiResult.Failure(ProbeError(ErrorKind.Unexpected, e.message))
        } finally {
            try {
                conn?.disconnect()
            } catch (ignored: Exception) {
            }
        }
    }

    private fun readBody(conn: HttpURLConnection, code: Int): String {
        val stream = try {
            if (code in 200..299) conn.inputStream else conn.errorStream
        } catch (e: IOException) {
            null
        }
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
    }
}
