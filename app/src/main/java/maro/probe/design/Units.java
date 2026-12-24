package maro.probe.design;

import android.content.Context;
import android.util.DisplayMetrics;

/**
 * Distances in physical centimetres, so a gesture commits at the same place under the thumb on a
 * dense phone and on a tablet instead of at the same pixel count.
 */
public final class Units {

    /** A swipe commits after 0.4cm of travel. */
    public static final float SWIPE_COMMIT_CM = 0.4f;

    /** The haptic fires this far before the commit point, so the commit never surprises. */
    public static final float HAPTIC_LEAD_CM = 0.12f;

    /** Drag-to-dismiss needs a sixth of the surface's height. */
    public static final float DISMISS_HEIGHT_FRACTION = 1f / 6f;

    private Units() {
    }

    public static float dp(Context context, float value) {
        return value * context.getResources().getDisplayMetrics().density;
    }

    public static int dpi(Context context, float value) {
        return Math.round(dp(context, value));
    }

    /** Centimetres to pixels, using the screen's real x-dpi. */
    public static float cm(Context context, float centimetres) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return centimetres * metrics.xdpi / 2.54f;
    }
}
