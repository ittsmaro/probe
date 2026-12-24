package maro.probe

import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.LayoutDirection
import com.android.resources.NightMode
import com.android.resources.ScreenOrientation
import com.android.resources.ScreenRound
import maro.probe.data.Lang
import maro.probe.data.ProbeParser
import maro.probe.data.ProbeResult
import maro.probe.ui.ReportBuilder
import maro.probe.ui.ResultBinder
import maro.probe.ui.Strings
import org.junit.Rule
import org.junit.Test

/**
 * Renders the real layouts with the real binding code, on the JVM through layoutlib. These are the
 * screenshots the build ships with; nothing here is a mock-up.
 */
class Screenshots {

    private val phone = DeviceConfig.NEXUS_5.copy(
        screenWidth = 1080,
        screenHeight = 2160,
        xdpi = 420,
        ydpi = 420,
        density = Density.XXHIGH,
        screenRound = ScreenRound.NOTROUND,
        orientation = ScreenOrientation.PORTRAIT,
    )

    /** A tall page so a whole scrollable report lands in one image. */
    private fun tall(night: NightMode, direction: LayoutDirection) = phone.copy(
        screenHeight = 5400,
        nightMode = night,
        layoutDirection = direction,
    )

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone, theme = "Theme.Probe")

    private val sample: ProbeResult by lazy {
        ProbeParser.parse(javaClass.classLoader!!.getResourceAsStream("probe_sample.json")!!.readBytes().decodeToString())
    }

    private fun chrome(root: View, s: Strings, direction: Int) {
        root.layoutDirection = direction
        root.findViewById<TextView>(R.id.subtitle).text = s["app.subtitle"]
        root.findViewById<TextView>(R.id.input_label).text = s["input.label"]
        root.findViewById<EditText>(R.id.url).hint = s["input.placeholder"]
        root.findViewById<Button>(R.id.paste).text = s["action.paste"]
        root.findViewById<Button>(R.id.inspect).text = s["action.inspect"]
    }

    private fun page(s: Strings, direction: Int): View {
        val root = paparazzi.inflate<View>(R.layout.activity_main)
        chrome(root, s, direction)
        return root
    }

    private fun content(root: View): ViewGroup = root.findViewById(R.id.content)

    private fun add(root: View, layout: Int): View {
        val view = paparazzi.layoutInflater.inflate(layout, content(root), false)
        content(root).addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        return view
    }

    private fun idle(root: View, s: Strings) {
        val view = add(root, R.layout.view_idle)
        view.findViewById<TextView>(R.id.idle_title).text = s["idle.title"]
        view.findViewById<TextView>(R.id.idle_body).text = s["idle.body"]
        view.findViewById<TextView>(R.id.idle_note).text = s["idle.note"]
        view.findViewById<TextView>(R.id.example_label).text = s["action.example"]
        view.findViewById<TextView>(R.id.example_value).text = "https://download.samplelib.com/mp4/sample-5s.mp4"
    }

    private fun result(root: View, s: Strings, link: String, rtl: Boolean = false) {
        val view = add(root, R.layout.view_result)
        val report = ReportBuilder(s).build(link, sample)
        ResultBinder(paparazzi.context, s, rtl) { }.bind(view, report, animate = false, onShowJson = {}, onDownload = {})
    }

    @Test
    fun idleLightEnglish() {
        val s = Strings.of(Lang.EN)
        val root = page(s, View.LAYOUT_DIRECTION_LTR)
        idle(root, s)
        paparazzi.snapshot(root, "01-idle-light-en")
    }

    @Test
    fun idleDarkArabic() {
        paparazzi.unsafeUpdateConfig(phone.copy(nightMode = NightMode.NIGHT, layoutDirection = LayoutDirection.RTL))
        val s = Strings.of(Lang.AR)
        val root = page(s, View.LAYOUT_DIRECTION_RTL)
        idle(root, s)
        paparazzi.snapshot(root, "02-idle-dark-ar")
    }

    private fun slices(name: String, s: Strings, direction: Int, night: NightMode) {
        paparazzi.unsafeUpdateConfig(phone.copy(nightMode = night, layoutDirection = if (direction == View.LAYOUT_DIRECTION_RTL) LayoutDirection.RTL else LayoutDirection.LTR))
        val root = page(s, direction)
        result(root, s, LINK, direction == View.LAYOUT_DIRECTION_RTL)
        val scroll = content(root).getChildAt(0) as android.widget.ScrollView
        SLICES.forEachIndexed { index, offset ->
            scroll.scrollTo(0, offset)
            paparazzi.snapshot(root, "$name-${index + 1}")
        }
    }

    @Test
    fun resultLightEnglish() = slices("03-result-light-en", Strings.of(Lang.EN), View.LAYOUT_DIRECTION_LTR, NightMode.NOTNIGHT)

    @Test
    fun resultDarkEnglish() = slices("04-result-dark-en", Strings.of(Lang.EN), View.LAYOUT_DIRECTION_LTR, NightMode.NIGHT)

    @Test
    fun resultLightArabic() = slices("05-result-light-ar", Strings.of(Lang.AR), View.LAYOUT_DIRECTION_RTL, NightMode.NOTNIGHT)

    @Test
    fun resultDarkArabic() = slices("06-result-dark-ar", Strings.of(Lang.AR), View.LAYOUT_DIRECTION_RTL, NightMode.NIGHT)

    @Test
    fun loadingLightEnglish() {
        val s = Strings.of(Lang.EN)
        val root = page(s, View.LAYOUT_DIRECTION_LTR)
        val view = add(root, R.layout.view_loading)
        view.findViewById<TextView>(R.id.loading_title).text = s["loading.title"]
        view.findViewById<TextView>(R.id.loading_body).text = s["loading.body"]
        view.findViewById<TextView>(R.id.elapsed).text = "0.4 " + s["loading.seconds"]
        view.findViewById<TextView>(R.id.slow).text = s["loading.slow"]
        view.findViewById<TextView>(R.id.loading_url).text = LINK
        paparazzi.snapshot(root, "07-loading-light-en")
    }

    @Test
    fun errorDarkEnglish() {
        paparazzi.unsafeUpdateConfig(phone.copy(nightMode = NightMode.NIGHT))
        val s = Strings.of(Lang.EN)
        val root = page(s, View.LAYOUT_DIRECTION_LTR)
        val view = add(root, R.layout.view_error)
        view.findViewById<TextView>(R.id.err_title).text = s["err.unreadable.title"]
        view.findViewById<TextView>(R.id.err_body).text = s["err.unreadable.body"]
        view.findViewById<TextView>(R.id.err_detail).text = "Media file could not be found or was invalid."
        view.findViewById<Button>(R.id.retry).text = s["action.retry"]
        view.findViewById<Button>(R.id.open_settings).visibility = View.GONE
        paparazzi.snapshot(root, "08-error-dark-en")
    }

    @Test
    fun settingsLightArabic() {
        paparazzi.unsafeUpdateConfig(phone.copy(layoutDirection = LayoutDirection.RTL))
        val s = Strings.of(Lang.AR)
        paparazzi.snapshot(sheet(R.layout.dialog_settings, s, true, View.LAYOUT_DIRECTION_RTL), "09-settings-light-ar")
    }

    @Test
    fun keySheetDarkEnglish() {
        paparazzi.unsafeUpdateConfig(phone.copy(nightMode = NightMode.NIGHT))
        val s = Strings.of(Lang.EN)
        paparazzi.snapshot(sheet(R.layout.dialog_key, s, false, View.LAYOUT_DIRECTION_LTR), "10-key-dark-en")
    }

    private fun sheet(layout: Int, s: Strings, settings: Boolean, direction: Int): View {
        val scrim = FrameLayout(paparazzi.context)
        scrim.setBackgroundColor(0x73000000)
        scrim.layoutDirection = direction
        val view = paparazzi.layoutInflater.inflate(layout, scrim, false)
        val params = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        params.gravity = android.view.Gravity.BOTTOM
        scrim.addView(view, params)
        if (settings) {
            view.findViewById<TextView>(R.id.settings_title).text = s["settings.title"]
            view.findViewById<TextView>(R.id.lang_label).text = s["settings.language"]
            view.findViewById<TextView>(R.id.lang_en).text = s["lang.en"]
            view.findViewById<TextView>(R.id.lang_ar).text = s["lang.ar"]
            view.findViewById<TextView>(R.id.key_label).text = s["settings.key"]
            view.findViewById<TextView>(R.id.key_status).text = s["settings.key.builtin"]
            view.findViewById<TextView>(R.id.key_body).text = s["settings.key.body"]
            view.findViewById<TextView>(R.id.limits_label).text = s["settings.limits.title"]
            view.findViewById<TextView>(R.id.limits_body).text = s["settings.limits.body"]
            view.findViewById<TextView>(R.id.version).text = s.format("settings.version", "1.1.0")
            val langRow = view.findViewById<View>(R.id.lang_en).parent as View
            langRow.layoutDirection = View.LAYOUT_DIRECTION_LTR
            val chosen = if (direction == View.LAYOUT_DIRECTION_RTL) R.id.lang_ar else R.id.lang_en
            val other = if (direction == View.LAYOUT_DIRECTION_RTL) R.id.lang_en else R.id.lang_ar
            view.findViewById<TextView>(chosen).setBackgroundResource(R.drawable.bg_segment)
            view.findViewById<TextView>(chosen).setTextColor(paparazzi.context.getColor(R.color.text))
            view.findViewById<TextView>(other).setBackgroundResource(0)
            view.findViewById<TextView>(other).setTextColor(paparazzi.context.getColor(R.color.text_muted))
            view.findViewById<Button>(R.id.key_use).text = s["settings.key.use"]
            view.findViewById<Button>(R.id.key_remove).visibility = View.GONE
        } else {
            view.findViewById<TextView>(R.id.key_title).text = s["keysheet.title"]
            view.findViewById<TextView>(R.id.key_note).text = s["keysheet.note"]
            view.findViewById<EditText>(R.id.key_input).hint = s["keysheet.hint"]
            view.findViewById<Button>(R.id.key_save).text = s["action.save"]
        }
        return scrim
    }

    private companion object {
        const val LINK = "https://download.samplelib.com/mp4/sample-5s.mp4"
        val SLICES = listOf(0, 1600, 3200)
    }
}
