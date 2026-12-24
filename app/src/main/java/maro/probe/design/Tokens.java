package maro.probe.design;

import android.graphics.Color;

/**
 * The whole visual language in one place: colours, type and geometry.
 *
 * <p>The palette is derived from a single accent rather than hand-tuned per colour: any colour
 * within 30 degrees of the accent's hue is rotated by the same delta and has its saturation and
 * value scaled by a ratio, then pushed back inside a brightness band so text stays readable and
 * surfaces stay light in the light theme and dark in the dark theme.
 */
public final class Tokens {

    /** Telegram's base text size; every secondary size is computed from it. */
    public static final float TYPE_BASE = 16f;

    /** List rows, on an 8dp grid. */
    public static final int ROW_HEIGHT_DP = 70;

    public static final int GRID_DP = 8;
    public static final int RADIUS_DP = 12;
    public static final int RADIUS_SMALL_DP = 8;
    public static final int TOUCH_DP = 48;

    /** How far from the accent's hue a colour may sit and still be treated as part of it. */
    private static final float HUE_BAND = 30f;

    /** Brightness guard: nothing text-like may fall outside this perceived lightness band. */
    private static final float DARK_MIN_LIGHTNESS = 0.16f;
    private static final float LIGHT_MAX_LIGHTNESS = 0.94f;

    public final boolean dark;
    public final int accent;
    /** The accent as a filled control: same hue, a little less saturation and lightness. */
    public final int primary;
    public final int accentText;
    public final int window;
    public final int surface;
    public final int surfaceRaised;
    public final int surfaceSunken;
    public final int header;
    public final int divider;
    public final int text;
    public final int textSecondary;
    public final int textMuted;
    public final int link;
    public final int error;
    public final int errorSurface;
    public final int scrim;

    public static Tokens light(int accent) {
        return new Tokens(false, accent);
    }

    public static Tokens dark(int accent) {
        return new Tokens(true, accent);
    }

    private Tokens(boolean dark, int accent) {
        this.dark = dark;
        this.accent = accent;
        // One accent, one fill, in both themes. Deriving a separate fill per theme gave the light
        // theme a dark green button and the dark theme a bright teal one: two brands, not one.
        this.primary = accent;
        this.accentText = readableOn(primary);

        if (dark) {
            // A hand-written dark palette, not an inversion: pure black behind the list,
            // surfaces only slightly lifted, and the accent kept quiet so it never glows.
            this.window = Color.BLACK;
            this.surface = 0xFF121212;
            this.surfaceRaised = 0xFF1C1C1D;
            this.surfaceSunken = 0xFF0A0A0A;
            this.header = 0xF2000000;
            this.divider = 0x1FFFFFFF;
            this.text = 0xFFF2F2F2;
            this.textSecondary = 0xFFA8A8A8;
            this.textMuted = 0xFF767676;
            this.link = shift(accent, dark, 1.0f, 1.18f);
            this.error = 0xFFFF7A6E;
            this.errorSurface = 0xFF2A1412;
            this.scrim = 0x99000000;
        } else {
            this.window = 0xFFFFFFFF;
            this.surface = 0xFFFFFFFF;
            this.surfaceRaised = 0xFFF4F4F5;
            this.surfaceSunken = 0xFFFAFAFA;
            this.header = 0xF2FFFFFF;
            this.divider = 0x14000000;
            this.text = 0xFF0F0F0F;
            this.textSecondary = 0xFF6D6D6D;
            this.textMuted = 0xFF9A9A9A;
            this.link = accent;
            this.error = 0xFFD2453B;
            this.errorSurface = 0xFFFDECEA;
            this.scrim = 0x66000000;
        }
    }

    /** Set before the scale below is built: statics run in source order, so this comes first. */
    private static float textScale = 1f;

    /** The Telegram type scale: one base size, every smaller size computed from it. */
    public static float type(int stepsDown) {
        float size = TYPE_BASE;
        for (int i = 0; i < stepsDown; i++) {
            size = (2f * size + 10f) / 3f;
        }
        return size * textScale;
    }

    /** 16, 14, 12.7, 11.8, 11.2 - a single descending scale, never a hand-picked size. */
    public static float TYPE_LARGE = type(0);
    public static float TYPE_BODY = type(1);
    public static float TYPE_SECONDARY = type(2);
    public static float TYPE_CAPTION = type(3);
    public static float TYPE_MICRO = type(4);

    /** The text size setting, applied to the whole scale at once. Views read these at construction. */
    public static void setTextScale(float scale) {
        textScale = clamp(scale, 0.85f, 1.25f);
        TYPE_LARGE = type(0);
        TYPE_BODY = type(1);
        TYPE_SECONDARY = type(2);
        TYPE_CAPTION = type(3);
        TYPE_MICRO = type(4);
    }

    public static float textScale() {
        return textScale;
    }

    /**
     * Brings {@code color} into the accent's family: hue rotated by the same delta, saturation and
     * value scaled, then clamped so it stays readable on the surface it will sit on.
     */
    public int family(int color) {
        float[] accentHsl = hsl(accent);
        float[] target = hsl(color);
        float delta = accentHsl[0] - target[0];
        if (Math.abs(delta) > 180f) {
            delta += delta > 0 ? -360f : 360f;
        }
        if (Math.abs(delta) > HUE_BAND) {
            return guard(color);
        }
        float hue = (target[0] + delta + 360f) % 360f;
        float saturation = clamp(target[1] * ratio(color), 0f, 1f);
        float lightness = clamp(target[2] * ratio(color), 0f, 1f);
        return guard(hslToColor(hue, saturation, lightness));
    }

    /** A tint of the accent over a surface: how the app paints selected rows and chips. */
    public int tint(float alpha) {
        int a = Math.round(255 * clamp(alpha, 0f, 1f));
        return (a << 24) | (accent & 0x00FFFFFF);
    }

    private float ratio(int color) {
        float[] accentHsl = hsl(accent);
        float[] target = hsl(color);
        if (target[2] <= 0.001f || accentHsl[2] <= 0.001f) {
            return 1f;
        }
        return clamp(accentHsl[2] / target[2], 0.55f, 1.6f);
    }

    private int shift(int color, boolean darkMode, float saturationScale, float lightnessScale) {
        float[] hsl = hsl(color);
        float lightness = clamp(hsl[2] * lightnessScale, darkMode ? 0.45f : 0.22f, darkMode ? 0.78f : 0.55f);
        return hslToColor(hsl[0], clamp(hsl[1] * saturationScale, 0f, 1f), lightness);
    }

    /** Keeps a derived colour inside the readability band for the current theme. */
    private int guard(int color) {
        float[] hsl = hsl(color);
        if (dark) {
            hsl[2] = Math.max(hsl[2], DARK_MIN_LIGHTNESS);
        } else {
            hsl[2] = Math.min(hsl[2], LIGHT_MAX_LIGHTNESS);
        }
        return hslToColor(hsl[0], hsl[1], hsl[2]);
    }

    /** Black or white, whichever reads on top of {@code background}. */
    public static int readableOn(int background) {
        double luminance = relativeLuminance(background);
        return luminance > 0.45 ? 0xFF101010 : 0xFFFFFFFF;
    }

    public static double relativeLuminance(int color) {
        double r = channel(Color.red(color));
        double g = channel(Color.green(color));
        double b = channel(Color.blue(color));
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    public static float[] hsl(int color) {
        float r = Color.red(color) / 255f;
        float g = Color.green(color) / 255f;
        float b = Color.blue(color) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float lightness = (max + min) / 2f;
        float hue;
        float saturation;
        if (max == min) {
            hue = 0f;
            saturation = 0f;
        } else {
            float d = max - min;
            saturation = lightness > 0.5f ? d / (2f - max - min) : d / (max + min);
            if (max == r) {
                hue = (g - b) / d + (g < b ? 6f : 0f);
            } else if (max == g) {
                hue = (b - r) / d + 2f;
            } else {
                hue = (r - g) / d + 4f;
            }
            hue *= 60f;
        }
        return new float[]{hue, saturation, lightness};
    }

    public static int hslToColor(float hue, float saturation, float lightness) {
        float h = ((hue % 360f) + 360f) % 360f / 360f;
        float s = clamp(saturation, 0f, 1f);
        float l = clamp(lightness, 0f, 1f);
        float q = l < 0.5f ? l * (1f + s) : l + s - l * s;
        float p = 2f * l - q;
        float r = hueToRgb(p, q, h + 1f / 3f);
        float g = hueToRgb(p, q, h);
        float b = hueToRgb(p, q, h - 1f / 3f);
        return Color.rgb(Math.round(r * 255f), Math.round(g * 255f), Math.round(b * 255f));
    }

    private static float hueToRgb(float p, float q, float t) {
        float tt = t;
        if (tt < 0f) tt += 1f;
        if (tt > 1f) tt -= 1f;
        if (tt < 1f / 6f) return p + (q - p) * 6f * tt;
        if (tt < 1f / 2f) return q;
        if (tt < 2f / 3f) return p + (q - p) * (2f / 3f - tt) * 6f;
        return p;
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : (value > max ? max : value);
    }
}
