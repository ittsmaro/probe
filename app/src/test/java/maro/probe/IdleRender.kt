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

/** The idle screen: header, link card, idle line. Rendered from the real drawing code. */
class IdleRender {

    private val ACCENT = 0xFF2AABEE.toInt()

    private val phone = DeviceConfig.NEXUS_5.copy(
        screenWidth = 1080,
        screenHeight = 2160,
        xdpi = 420,
        ydpi = 420,
        density = Density.XXHIGH,
    )

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone, theme = "Theme.Probe")

    private fun idle(dark: Boolean, rtl: Boolean): View {
        val context: Context = paparazzi.context
        val tokens = if (dark) Tokens.dark(ACCENT) else Tokens.light(ACCENT)
        val strings = maro.probe.text.Strings.of(rtl)
        val frame = FrameLayout(context)
        frame.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        val view = maro.probe.view.IdleScreen(context)
        view.setTokens(tokens)
        view.setRtl(rtl)
        view.setStrings(strings)
        frame.addView(view, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ))
        return frame
    }

    @Test
    fun idleDarkArabic() = paparazzi.snapshot(idle(true, true), "idle-dark-ar")

    @Test
    fun idleLightEnglish() = paparazzi.snapshot(idle(false, false), "idle-light-en")
}
