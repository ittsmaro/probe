package maro.probe.core;

import java.util.Locale;

/** Human figures for the summary only. The rows keep the API's exact values. */
public final class Humanize {

    private static final String[] SIZE_UNITS = {"KB", "MB", "GB", "TB"};

    private Humanize() {
    }

    public static String duration(Double seconds) {
        if (seconds == null || seconds < 0 || seconds.isNaN()) {
            return null;
        }
        int h = (int) (seconds / 3600);
        int m = (int) ((seconds % 3600) / 60);
        double s = seconds % 60;
        if (h > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", h, m, (int) s);
        }
        return String.format(Locale.US, "%d:%05.2f", m, s);
    }

    public static String size(Long bytes) {
        if (bytes == null || bytes < 0) {
            return null;
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double value = bytes / 1024.0;
        int unit = 0;
        while (value >= 1024.0 && unit < SIZE_UNITS.length - 1) {
            value /= 1024.0;
            unit++;
        }
        int decimals = value >= 100 ? 0 : 1;
        return String.format(Locale.US, "%." + decimals + "f %s", value, SIZE_UNITS[unit]);
    }

    public static String bitRate(Long bps) {
        if (bps == null || bps <= 0) {
            return null;
        }
        if (bps >= 1_000_000L) {
            return String.format(Locale.US, "%.2f Mbps", bps / 1_000_000.0);
        }
        if (bps >= 1_000L) {
            return String.format(Locale.US, "%.0f kbps", bps / 1_000.0);
        }
        return bps + " bps";
    }

    public static String seconds(Double value) {
        if (value == null || value < 0 || value.isNaN()) {
            return null;
        }
        return String.format(Locale.US, "%.3f s", value);
    }

    /** "40" as ffprobe writes a level becomes "4.0". */
    public static String level(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            double value = Double.parseDouble(raw.trim());
            return String.format(Locale.US, "%.1f", value / 10.0);
        } catch (NumberFormatException e) {
            return raw.isEmpty() ? null : raw;
        }
    }

    /** Bit depth, which most containers do not carry: derive it from the pixel format when missing. */
    public static String bitDepth(String bitsPerRawSample, String pixFmt) {
        Integer bits = toInt(bitsPerRawSample);
        if (bits != null && bits > 0) {
            return bits + "-bit";
        }
        if (pixFmt == null) {
            return null;
        }
        String fmt = pixFmt.toLowerCase(Locale.US);
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(9|10|12|14|16)le").matcher(fmt);
        if (matcher.find()) {
            return matcher.group(1) + "-bit";
        }
        if (fmt.startsWith("yuv") || fmt.startsWith("rgb") || fmt.startsWith("gray") || fmt.startsWith("nv")) {
            return "8-bit";
        }
        return null;
    }

    public static String fps(Double value) {
        if (value == null || value <= 0 || value.isNaN()) {
            return null;
        }
        double rounded = Math.round(value * 1000.0) / 1000.0;
        if (rounded == Math.floor(rounded)) {
            return String.format(Locale.US, "%.0f fps", rounded);
        }
        return String.format(Locale.US, "%.3f", rounded) + " fps";
    }

    public static String resolution(Integer width, Integer height) {
        if (width == null || height == null || width <= 0 || height <= 0) {
            return null;
        }
        return width + " \u00d7 " + height;
    }

    public static String sampleRate(Integer hz) {
        if (hz == null || hz <= 0) {
            return null;
        }
        if (hz % 1000 == 0) {
            return (hz / 1000) + " kHz";
        }
        return String.format(Locale.US, "%.1f kHz", hz / 1000.0);
    }

    public static String channels(Integer count, String layout) {
        if (count == null && layout == null) {
            return null;
        }
        String name = null;
        if (count != null) {
            if (count == 1) {
                name = "mono";
            } else if (count == 2) {
                name = "stereo";
            }
        }
        if (count != null && name != null) {
            return count + " \u00b7 " + name;
        }
        if (count != null) {
            return count + " ch";
        }
        return layout;
    }

    public static Integer toInt(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
