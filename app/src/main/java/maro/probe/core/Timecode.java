package maro.probe.core;

import java.util.Locale;

/** Frame-accurate timecode, the way an editor reads a file: HH:MM:SS:FF. */
public final class Timecode {

    private Timecode() {
    }

    public static String of(Double seconds, Double fps) {
        if (seconds == null || seconds < 0 || seconds.isNaN()) {
            return null;
        }
        double rate = (fps != null && fps > 0.5) ? fps : 25.0;
        long totalFrames = Math.round(seconds * rate);
        long framesPerSecond = Math.max(1, Math.round(rate));
        long frames = totalFrames % framesPerSecond;
        long totalSeconds = totalFrames / framesPerSecond;
        long s = totalSeconds % 60;
        long m = (totalSeconds / 60) % 60;
        long h = totalSeconds / 3600;
        return String.format(Locale.US, "%02d:%02d:%02d:%02d", h, m, s, frames);
    }
}
