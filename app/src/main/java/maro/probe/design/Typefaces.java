package maro.probe.design;

import android.content.Context;
import android.graphics.Typeface;

/** The one family the app draws with: IBM Plex Sans Arabic, in the two weights the app ships. */
public final class Typefaces {

    private static Typeface regular;
    private static Typeface medium;
    private static Typeface bold;

    private Typefaces() {
    }

    public static Typeface regular(Context context) {
        if (regular == null) {
            regular = context.getResources().getFont(maro.probe.R.font.plex_regular);
        }
        return regular;
    }

    public static Typeface medium(Context context) {
        if (medium == null) {
            medium = context.getResources().getFont(maro.probe.R.font.plex_medium);
        }
        return medium;
    }

    public static Typeface bold(Context context) {
        if (bold == null) {
            bold = context.getResources().getFont(maro.probe.R.font.plex_medium);
        }
        return bold;
    }
}
