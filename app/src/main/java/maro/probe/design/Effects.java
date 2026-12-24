package maro.probe.design;

/**
 * The effects switch: one bitmask, so any effect can be turned off on its own and the whole set can
 * be dropped in one move on a slow or low-battery phone.
 */
public final class Effects {

    public static final int BLUR = 1;
    public static final int TRANSITIONS = 1 << 1;
    public static final int PARTICLES = 1 << 2;
    public static final int AUTOPLAY = 1 << 3;

    public static final int ALL = BLUR | TRANSITIONS | PARTICLES | AUTOPLAY;

    /** Presets the settings screen offers, from everything on to everything off. */
    public enum Preset {
        /** Every effect the device can run. */
        FULL(ALL),
        /** No blur, no particles: what a mid-range phone gets. */
        BALANCED(TRANSITIONS | AUTOPLAY),
        /** Nothing animated, nothing blurred: the battery saver. */
        BATTERY(0);

        public final int mask;

        Preset(int mask) {
            this.mask = mask;
        }
    }

    private int mask;

    public Effects(int mask) {
        this.mask = mask & ALL;
    }

    public static Effects of(Preset preset) {
        return new Effects(preset.mask);
    }

    public int mask() {
        return mask;
    }

    public boolean has(int effect) {
        return (mask & effect) != 0;
    }

    public boolean blur() {
        return has(BLUR);
    }

    public boolean transitions() {
        return has(TRANSITIONS);
    }

    public boolean particles() {
        return has(PARTICLES);
    }

    public boolean autoplay() {
        return has(AUTOPLAY);
    }

    /** Flips one effect and returns the new mask; the settings switch calls this per row. */
    public int toggle(int effect) {
        mask = (mask ^ effect) & ALL;
        return mask;
    }

    public void set(int effect, boolean enabled) {
        mask = enabled ? (mask | effect) : (mask & ~effect);
    }

    /** The preset that matches the current mask exactly, or null when the user mixed effects. */
    public Preset matchingPreset() {
        for (Preset preset : Preset.values()) {
            if (preset.mask == mask) {
                return preset;
            }
        }
        return null;
    }
}
