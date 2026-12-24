package maro.probe.data

import android.content.Context

/** Only the chosen language lives in plain preferences; the key lives in [SecretStore]. */
class AppPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("probe_prefs", Context.MODE_PRIVATE)

    var lang: Lang
        get() = when (prefs.getString(KEY_LANG, null)) {
            "ar" -> Lang.AR
            "en" -> Lang.EN
            else -> systemLang()
        }
        set(value) {
            prefs.edit().putString(KEY_LANG, if (value == Lang.AR) "ar" else "en").apply()
        }

    private fun systemLang(): Lang {
        val tag = java.util.Locale.getDefault().language
        return if (tag == "ar") Lang.AR else Lang.EN
    }

    private companion object {
        const val KEY_LANG = "lang"
    }
}
