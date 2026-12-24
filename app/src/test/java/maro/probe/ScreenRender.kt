package maro.probe

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import maro.probe.design.Tokens
import org.junit.Rule
import org.junit.Test

/** Renders the assembled result screen at phone height through the real drawing code. */
class ScreenRender {

    private val ACCENT = 0xFF2AABEE.toInt()

    private val tall = DeviceConfig.NEXUS_5.copy(
        screenWidth = 1080,
        screenHeight = 2160,
        xdpi = 420,
        ydpi = 420,
        density = Density.XXHIGH,
    )

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = tall, theme = "Theme.Probe")

    private fun screen(dark: Boolean, rtl: Boolean): View {
        val context: Context = paparazzi.context
        val tokens = if (dark) Tokens.dark(ACCENT) else Tokens.light(ACCENT)
        val strings = maro.probe.text.Strings.of(rtl)
        val json = javaClass.classLoader!!.getResourceAsStream("probe_sample.json")!!.readBytes().decodeToString()
        val page = maro.probe.core.ReportBuilder(strings).build(
            "https://download.samplelib.com/mp4/sample-5s.mp4",
            maro.probe.core.ProbeParser.parse(json),
        )
        val frame = FrameLayout(context)
        frame.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        frame.setBackgroundColor(tokens.window)
        val view = maro.probe.view.ResultScreen(context)
        view.setTokens(tokens)
        view.setRtl(rtl)
        view.bind(page, strings)
        frame.addView(view, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ))
        return frame
    }

    @Test
    fun screenDarkArabic() = paparazzi.snapshot(screen(true, true), "screen-dark-ar")

    @Test
    fun screenLightEnglish() = paparazzi.snapshot(screen(false, false), "screen-light-en")
}
