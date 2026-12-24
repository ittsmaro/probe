package maro.probe.core;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** Only the chosen language lives in plain preferences; the key lives in {@link SecretStore}. */
public final class Prefs {

    private static final String FILE = "probe_prefs";
    private static final String KEY_LANGUAGE = "lang";

    private final SharedPreferences prefs;

    public Prefs(Context context) {
        this.prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** True when the app should speak Arabic. */
    public boolean isArabic() {
        String stored = prefs.getString(KEY_LANGUAGE, null);
        if ("ar".equals(stored)) {
            return true;
        }
        if ("en".equals(stored)) {
            return false;
        }
        return "ar".equals(Locale.getDefault().getLanguage());
    }

    /** The effect bitmask the user last chose; every effect on until they say otherwise. */
    public int effectsMask() {
        return prefs.getInt("effects", maro.probe.design.Effects.ALL);
    }

    public void setEffectsMask(int mask) {
        prefs.edit().putInt("effects", mask).apply();
    }

    public void setArabic(boolean arabic) {
        prefs.edit().putString(KEY_LANGUAGE, arabic ? "ar" : "en").apply();
    }
}
