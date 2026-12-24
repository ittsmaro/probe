package maro.probe.design;

import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

/**
 * The motion system: four curves and the handful of durations the app is allowed to use.
 *
 * <p>Every animator drives exactly one float; screens are pushed by moving two floats, never by
 * chaining animators.
 */
public final class Motion {

    /** The default curve for anything that changes state. */
    public static final Interpolator DEFAULT = new PathInterpolator(0.25f, 0.1f, 0.25f, 1f);

    /** Entrances: fast out, slow settle. */
    public static final Interpolator EASE_OUT_QUINT = new PathInterpolator(0.23f, 1f, 0.32f, 1f);

    /** Navigation: the platform's decelerate, tuned a touch sharper. */
    public static final Interpolator NAVIGATION = new DecelerateInterpolator(1.78f);

    /** List rows: the slow, even curve rows use when they appear or expand. */
    public static final Interpolator LIST_ITEM = new PathInterpolator(0.199f, 0.011f, 0.279f, 0.910f);

    public static final int DURATION_LIST_ITEM = 250;
    public static final int DURATION_SCREEN_PUSH = 200;
    public static final int DURATION_FAST = 150;

    /** How far an incoming screen travels while it fades in. */
    public static final int PUSH_DISTANCE_DP = 48;

    private Motion() {
    }
}
