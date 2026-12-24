package maro.probe.data

import java.util.Locale

/** Human figures for the summary only. The rows keep the API's exact values. */
object Humanize {

    fun duration(seconds: Double?): String? {
        if (seconds == null || seconds < 0 || seconds.isNaN()) return null
        val h = (seconds / 3600).toInt()
        val m = ((seconds % 3600) / 60).toInt()
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s.toInt())
        } else {
            String.format(Locale.US, "%d:%05.2f", m, s)
        }
    }

    fun size(bytes: Long?): String? {
        if (bytes == null || bytes < 0) return null
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024.0
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        val decimals = if (value >= 100) 0 else 1
        return String.format(Locale.US, "%.${decimals}f %s", value, units[unit])
    }

    fun bitRate(bps: Long?): String? {
        if (bps == null || bps <= 0) return null
        return when {
            bps >= 1_000_000 -> String.format(Locale.US, "%.2f Mbps", bps / 1_000_000.0)
            bps >= 1_000 -> String.format(Locale.US, "%.0f kbps", bps / 1_000.0)
            else -> "$bps bps"
        }
    }

    fun seconds(value: Double?): String? {
        if (value == null || value < 0 || value.isNaN()) return null
        return String.format(Locale.US, "%.3f s", value)
    }

    /** "40" as ffprobe writes a level becomes "4.0". */
    fun level(raw: String?): String? {
        val n = raw?.toDoubleOrNull() ?: return raw?.takeIf { it.isNotBlank() }
        return String.format(Locale.US, "%.1f", n / 10.0)
    }

    /** Bit depth, which most containers do not carry: derive it from the pixel format when missing. */
    fun bitDepth(bitsPerRawSample: String?, pixFmt: String?): String? {
        bitsPerRawSample?.toIntOrNull()?.let { if (it > 0) return "$it-bit" }
        val fmt = pixFmt?.lowercase() ?: return null
        val match = Regex("(9|10|12|14|16)le").find(fmt)
        if (match != null) return match.groupValues[1] + "-bit"
        if (fmt.startsWith("yuv") || fmt.startsWith("rgb") || fmt.startsWith("gray") || fmt.startsWith("nv")) return "8-bit"
        return null
    }

    fun fps(value: Double?): String? {
        if (value == null || value <= 0 || value.isNaN()) return null
        val rounded = Math.round(value * 1000.0) / 1000.0
        return if (rounded == Math.floor(rounded)) {
            String.format(Locale.US, "%.0f fps", rounded)
        } else {
            String.format(Locale.US, "%.3f", rounded) + " fps"
        }
    }

    fun resolution(width: Int?, height: Int?): String? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        return "$width × $height"
    }

    fun sampleRate(hz: Int?): String? {
        if (hz == null || hz <= 0) return null
        return if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(Locale.US, "%.1f kHz", hz / 1000.0)
    }

    fun channels(count: Int?, layout: String?): String? {
        if (count == null && layout == null) return null
        val name = when (count) {
            1 -> "mono"
            2 -> "stereo"
            else -> null
        }
        return when {
            count != null && name != null -> "$count · $name"
            count != null -> "$count ch"
            else -> layout
        }
    }
}
