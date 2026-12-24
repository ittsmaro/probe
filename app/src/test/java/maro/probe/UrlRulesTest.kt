package maro.probe

import maro.probe.data.UrlCheck
import maro.probe.data.UrlRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlRulesTest {

    @Test
    fun acceptsAPublicFileLink() {
        assertTrue(UrlRules.check("https://download.samplelib.com/mp4/sample-5s.mp4") is UrlCheck.Ok)
    }

    @Test
    fun rejectsAnEmptyLink() {
        assertEquals(UrlCheck.Empty, UrlRules.check("   "))
    }

    @Test
    fun rejectsSomethingThatIsNotALink() {
        assertEquals(UrlCheck.Invalid, UrlRules.check("hello world"))
        assertEquals(UrlCheck.Invalid, UrlRules.check("ftp://example.com/a.mp4"))
        assertEquals(UrlCheck.Invalid, UrlRules.check("https://localhost/a.mp4"))
    }

    @Test
    fun spotsAPlayerPage() {
        val youtube = UrlRules.check("https://www.youtube.com/watch?v=abc123")
        assertTrue(youtube is UrlCheck.Page)
        assertEquals("www.youtube.com", (youtube as UrlCheck.Page).host)
        assertTrue(UrlRules.check("https://youtu.be/abc123") is UrlCheck.Page)
        assertTrue(UrlRules.check("https://vimeo.com/123456") is UrlCheck.Page)
        assertTrue(UrlRules.check("https://www.instagram.com/reel/xyz") is UrlCheck.Page)
    }

    @Test
    fun doesNotTreatALookalikeDomainAsYouTube() {
        assertTrue(UrlRules.check("https://notyoutube.com/a.mp4") is UrlCheck.Ok)
        assertTrue(UrlRules.check("https://youtube.com.evil.example/a.mp4") is UrlCheck.Ok)
    }

    @Test
    fun encodesTheWholeLink() {
        assertEquals(
            "https%3A%2F%2Fexample.com%2Fa%20b.mp4%3Fx%3D1%26y%3D2",
            UrlRules.encode("https://example.com/a b.mp4?x=1&y=2"),
        )
    }

    @Test
    fun buildsTheDocumentedEndpoint() {
        assertEquals(
            "https://api.shotstack.io/edit/v1/probe/https%3A%2F%2Fexample.com%2Fa.mp4",
            UrlRules.endpoint("https://example.com/a.mp4"),
        )
    }
}
