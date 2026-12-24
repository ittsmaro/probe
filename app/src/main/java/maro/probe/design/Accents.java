package maro.probe.design;

/**
 * The accent choices. All four are dark enough to carry white text on a filled button and quiet
 * enough not to shout on a white surface; the palette around each one is derived, never hand-set.
 */
public final class Accents {

    public static final int TEAL = 0xFF0B7A69;
    public static final int PINE = 0xFF2F6B4F;
    public static final int PLUM = 0xFF6B3F6B;
    public static final int CLAY = 0xFF8A4B2F;

    public static final int[] ALL = {TEAL, PINE, PLUM, CLAY};

    private Accents() {
    }

    public static int of(int index) {
        if (index < 0 || index >= ALL.length) {
            return TEAL;
        }
        return ALL[index];
    }

    public static int indexOf(int color) {
        for (int i = 0; i < ALL.length; i++) {
            if (ALL[i] == color) {
                return i;
            }
        }
        return 0;
    }
}
