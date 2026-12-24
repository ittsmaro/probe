package maro.probe.data

import java.util.Locale

/** Frame-accurate timecode, the way an editor reads a file: HH:MM:SS:FF. */
object Timecode {

    fun of(seconds: Double?, fps: Double?): String? {
        if (seconds == null || seconds < 0 || seconds.isNaN()) return null
        val rate = if (fps != null && fps > 0.5) fps else 25.0
        val totalFrames = Math.round(seconds * rate)
        val framesPerSecond = Math.round(rate).coerceAtLeast(1)
        val frames = (totalFrames % framesPerSecond).toInt()
        val totalSeconds = totalFrames / framesPerSecond
        val s = (totalSeconds % 60).toInt()
        val m = ((totalSeconds / 60) % 60).toInt()
        val h = (totalSeconds / 3600).toInt()
        return String.format(Locale.US, "%02d:%02d:%02d:%02d", h, m, s, frames)
    }
}
