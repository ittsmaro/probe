package maro.probe

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.LayoutDirection
import com.android.resources.NightMode
import maro.probe.design.Tokens
import maro.probe.view.RowView
import org.junit.Rule
import org.junit.Test

/** Renders the custom-drawn row through the real code, so the palette and the drawing can be judged. */
class DesignSystemRender {

    private val phone = DeviceConfig.NEXUS_5.copy(
        screenWidth = 1080,
        screenHeight = 1200,
        xdpi = 420,
        ydpi = 420,
        density = Density.XXHIGH,
    )

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = phone, theme = "Theme.Probe")

    private fun column(dark: Boolean, rtl: Boolean, accent: Int): View {
        val context: Context = paparazzi.context
        val root = FrameLayout(context)
        root.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        val tokens = if (dark) Tokens.dark(accent) else Tokens.light(accent)
        root.setBackgroundColor(tokens.window)
        val rows = listOf(
            "Codec" to "H.264 / AVC / MPEG-4 AVC",
            "Profile" to "High @ 4.0",
            "Resolution" to "1920 × 1080",
            "Bit depth" to "8-bit",
            "Bit rate" to "3.86 Mbps",
            "Duration" to "00:00:05:21",
        )
        rows.forEachIndexed { index, (label, value) ->
            val row = RowView(context)
            row.setTokens(tokens)
            row.setRtl(rtl)
            row.setContent(label, value)
            val params = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            params.topMargin = index * context.resources.displayMetrics.density.toInt() * 70
            root.addView(row, params)
        }
        return root
    }

    @Test
    fun lightEnglish() = paparazzi.snapshot(column(false, false, 0xFF2AABEE.toInt()), "row-light-en")

    @Test
    fun darkEnglish() = paparazzi.snapshot(column(true, false, 0xFF2AABEE.toInt()), "row-dark-en")

    @Test
    fun darkArabic() = paparazzi.snapshot(column(true, true, 0xFF2AABEE.toInt()), "row-dark-ar")
}
