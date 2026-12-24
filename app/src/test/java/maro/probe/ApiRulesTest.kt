package maro.probe

import maro.probe.data.ApiResult
import maro.probe.data.ApiRules
import maro.probe.data.ErrorKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiRulesTest {

    private val real: String by lazy {
        javaClass.classLoader!!.getResourceAsStream("probe_sample.json")!!.bufferedReader().readText()
    }

    private fun errorFor(code: Int, body: String) = (ApiRules.interpret(code, body) as ApiResult.Failure).error

    @Test
    fun readsAProbeResult() {
        val outcome = ApiRules.interpret(200, real)
        assertTrue(outcome is ApiResult.Success)
        assertEquals(2, (outcome as ApiResult.Success).result.streams.size)
    }

    @Test
    fun keepsTheApisOwnSentenceForAFileItCannotOpen() {
        val body = """{"success":true,"message":"bad request","response":"Media file could not be found or was invalid."}"""
        val error = errorFor(400, body)
        assertEquals(ErrorKind.Unreadable, error.kind)
        assertEquals("Media file could not be found or was invalid.", error.detail)
    }

    @Test
    fun readsTheErrorsArrayForARejectedKey() {
        val body = """{"errors":[{"status":"401","title":"Unauthorized","detail":"Missing API key."}]}"""
        val error = errorFor(401, body)
        assertEquals(ErrorKind.Unauthorized, error.kind)
        assertEquals("Missing API key.", error.detail)
    }

    @Test
    fun eachStatusHasItsOwnKind() {
        assertEquals(ErrorKind.Unauthorized, errorFor(401, "").kind)
        assertEquals(ErrorKind.Forbidden, errorFor(403, "").kind)
        assertEquals(ErrorKind.NotFound, errorFor(404, "").kind)
        assertEquals(ErrorKind.RateLimited, errorFor(429, "").kind)
        assertEquals(ErrorKind.Server, errorFor(500, "").kind)
        assertEquals(ErrorKind.Server, errorFor(503, "").kind)
        assertEquals(ErrorKind.Unexpected, errorFor(418, "").kind)
    }

    @Test
    fun aBodyThatIsNotJsonIsNotFatal() {
        val error = errorFor(400, "<html>bad gateway</html>")
        assertEquals(ErrorKind.Unreadable, error.kind)
        assertEquals(null, error.detail)
    }

    @Test
    fun aBrokenProbeResultIsUnexpectedNotACrash() {
        val error = errorFor(200, """{"success":true,"response":"something else"}""")
        assertEquals(ErrorKind.Unexpected, error.kind)
    }
}
