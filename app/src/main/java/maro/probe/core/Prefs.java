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

    /** 0 follows the system, 1 is light, 2 is dark. */
    public int themeMode() {
        return prefs.getInt("theme", 0);
    }

    public void setThemeMode(int mode) {
        prefs.edit().putInt("theme", mode).apply();
    }

    public int accentIndex() {
        return prefs.getInt("accent", 0);
    }

    public void setAccentIndex(int index) {
        prefs.edit().putInt("accent", index).apply();
    }

    /** 0 small, 1 normal, 2 large. */
    public int textSize() {
        return prefs.getInt("text", 1);
    }

    public void setTextSize(int size) {
        prefs.edit().putInt("text", size).apply();
    }

    public float textScale() {
        switch (textSize()) {
            case 0:
                return 0.9f;
            case 2:
                return 1.12f;
            default:
                return 1f;
        }
    }

    public boolean haptics() {
        return prefs.getBoolean("haptics", true);
    }

    public void setHaptics(boolean on) {
        prefs.edit().putBoolean("haptics", on).apply();
    }

    /** 0 summary, 1 link, 2 JSON: which action the result screen treats as the primary one. */
    public int defaultCopy() {
        return prefs.getInt("copy", 0);
    }

    public void setDefaultCopy(int which) {
        prefs.edit().putInt("copy", which).apply();
    }

    /** The last inspections, newest first, as "time\nlink" lines. */
    public String historyRaw() {
        return prefs.getString("history", "");
    }

    public void pushHistory(String fileName, String link) {
        String stamp = String.valueOf(System.currentTimeMillis());
        String entry = stamp + "\t" + fileName.replace("\t", " ") + "\t" + link.replace("\t", " ");
        String existing = historyRaw();
        StringBuilder next = new StringBuilder(entry);
        int kept = 1;
        if (!existing.isEmpty()) {
            for (String line : existing.split("\n")) {
                if (line.isEmpty() || kept >= 12) {
                    continue;
                }
                next.append('\n').append(line);
                kept++;
            }
        }
        prefs.edit().putString("history", next.toString()).apply();
    }

    public void clearHistory() {
        prefs.edit().remove("history").apply();
    }
}
