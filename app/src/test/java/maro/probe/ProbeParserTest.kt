package maro.probe

import maro.probe.data.ProbeParser
import maro.probe.data.StreamKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProbeParserTest {

    private val real: String by lazy {
        javaClass.classLoader!!.getResourceAsStream("probe_sample.json")!!.bufferedReader().readText()
    }

    @Test
    fun readsTheContainerFromARealResponse() {
        val result = ProbeParser.parse(real)
        assertEquals("mov,mp4,m4a,3gp,3g2,mj2", result.summary.containerFormat)
        assertEquals("QuickTime / MOV", result.summary.containerName)
        assertEquals(5.758549, result.summary.durationSec!!, 0.000001)
        assertEquals(2848208L, result.summary.sizeBytes)
        assertEquals(3956841L, result.summary.bitRateBps)
        assertEquals(2, result.summary.streamCount)
    }

    @Test
    fun keepsNumbersAsTextWithoutADecimalTail() {
        val result = ProbeParser.parse(real)
        val video = result.streams.first { it.kind == StreamKind.VIDEO }
        assertEquals("1920", video.fields.first { it.key == "width" }.value)
        assertEquals("1080", video.fields.first { it.key == "height" }.value)
    }

    @Test
    fun splitsStreamsByKindAndNumbersThem() {
        val result = ProbeParser.parse(real)
        assertEquals(2, result.streams.size)
        assertEquals(StreamKind.VIDEO, result.streams[0].kind)
        assertEquals(1, result.streams[0].ordinal)
        assertEquals(StreamKind.AUDIO, result.streams[1].kind)
        assertEquals(1, result.streams[1].ordinal)
        assertEquals("h264", result.summary.video.first().codec)
        assertEquals(30.0, result.summary.video.first().fps!!, 0.001)
        assertEquals(44100, result.summary.audio.first().sampleRate)
    }

    @Test
    fun listsEveryKnownFieldEvenWhenTheApiLeftItOut() {
        val json = """
            {"success":true,"message":"ok","response":{"metadata":{
              "format":{"format_name":"mp4","duration":"3.0"},
              "streams":[{"index":0,"codec_type":"video","codec_name":"h264","width":640}],
              "chapters":[]}}}
        """.trimIndent()
        val result = ProbeParser.parse(json)
        assertEquals("mp4", result.container.first { it.key == "format_name" }.value)
        assertNull(result.container.first { it.key == "bit_rate" }.value)
        val video = result.streams.first()
        assertNull(video.fields.first { it.key == "profile" }.value)
        assertEquals("640", video.fields.first { it.key == "width" }.value)
        assertEquals(17, video.fields.count { it.key.startsWith("disposition.") })
        assertNull(video.fields.first { it.key == "disposition.default" }.value)
        assertNull(video.fields.first { it.key == "tags" }.value)
    }

    @Test
    fun keepsFieldsTheApiAddsLater() {
        val json = """
            {"success":true,"response":{"metadata":{
              "format":{"format_name":"mp4","brand_new":"42"},
              "streams":[{"codec_type":"video","codec_name":"h264","future_field":"yes"}],
              "chapters":[{"id":0,"start_time":"0.000000","tags":{"title":"Opening"}}]}}}
        """.trimIndent()
        val result = ProbeParser.parse(json)
        assertEquals("42", result.container.first { it.key == "brand_new" }.value)
        assertEquals("yes", result.streams.first().fields.first { it.key == "future_field" }.value)
        assertEquals(1, result.chapters.size)
        assertEquals("Opening", result.chapters.first().fields.first { it.key == "tags.title" }.value)
        assertEquals("0.000000", result.chapters.first().fields.first { it.key == "start_time" }.value)
    }

    @Test
    fun readsNestedTagsAndDisposition() {
        val result = ProbeParser.parse(real)
        val video = result.streams.first { it.kind == StreamKind.VIDEO }
        assertEquals("1", video.fields.first { it.key == "disposition.default" }.value)
        val brand = result.container.firstOrNull { it.key == "tags.major_brand" }
        assertNotNull(brand)
        assertEquals("isom", brand!!.value)
    }

    @Test
    fun reportsAFileWithoutStreams() {
        val json = """{"success":true,"response":{"metadata":{"format":{"format_name":"mp3"},"streams":[],"chapters":[]}}}"""
        val result = ProbeParser.parse(json)
        assertTrue(result.streams.isEmpty())
        assertTrue(result.chapters.isEmpty())
        assertEquals(0, result.summary.streamCount)
        assertEquals("mp3", result.summary.containerFormat)
    }
}
