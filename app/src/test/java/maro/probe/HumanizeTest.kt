package maro.probe

import maro.probe.data.Humanize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HumanizeTest {

    @Test
    fun durationUnderAnHour() {
        assertEquals("0:05.76", Humanize.duration(5.758549))
        assertEquals("1:00.00", Humanize.duration(60.0))
        assertEquals("12:34.50", Humanize.duration(754.5))
    }

    @Test
    fun durationOverAnHour() {
        assertEquals("1:02:03", Humanize.duration(3723.0))
    }

    @Test
    fun sizes() {
        assertEquals("2.7 MB", Humanize.size(2848208))
        assertEquals("512 B", Humanize.size(512))
        assertEquals("1.0 GB", Humanize.size(1073741824))
    }

    @Test
    fun bitRates() {
        assertEquals("3.96 Mbps", Humanize.bitRate(3956841))
        assertEquals("128 kbps", Humanize.bitRate(128000))
    }

    @Test
    fun frameRates() {
        assertEquals("23.976 fps", Humanize.fps(24000.0 / 1001.0))
        assertEquals("25 fps", Humanize.fps(25.0))
    }

    @Test
    fun audioFigures() {
        assertEquals("44.1 kHz", Humanize.sampleRate(44100))
        assertEquals("48 kHz", Humanize.sampleRate(48000))
        assertEquals("2 · stereo", Humanize.channels(2, "stereo"))
        assertEquals("1 · mono", Humanize.channels(1, "mono"))
    }

    @Test
    fun missingValuesStayMissing() {
        assertNull(Humanize.duration(null))
        assertNull(Humanize.size(null))
        assertNull(Humanize.bitRate(0))
        assertNull(Humanize.fps(0.0))
        assertNull(Humanize.resolution(null, 10))
    }
}
