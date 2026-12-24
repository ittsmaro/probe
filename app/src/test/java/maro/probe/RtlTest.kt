package maro.probe

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.Density
import com.android.resources.LayoutDirection
import maro.probe.data.Lang
import maro.probe.data.ProbeParser
import maro.probe.ui.ReportBuilder
import maro.probe.ui.ResultBinder
import maro.probe.ui.Strings
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Measures the Arabic layout and states where the number and the label actually start. */
class RtlTest {

    private val config = DeviceConfig.NEXUS_5.copy(
        screenWidth = 1080,
        screenHeight = 2160,
        xdpi = 420,
        ydpi = 420,
        density = Density.XXHIGH,
        layoutDirection = LayoutDirection.RTL,
    )

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = config, theme = "Theme.Probe")

    private val sample = ProbeParser.parse(
        javaClass.classLoader!!.getResourceAsStream("probe_sample.json")!!.readBytes().decodeToString(),
    )

    private fun laidOut(view: View, width: Int, height: Int): View {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        return view
    }

    @Test
    fun summaryCardStartsOnTheRight() {
        val s = Strings.of(Lang.AR)
        val root = paparazzi.inflate<View>(R.layout.activity_main)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val content = root.findViewById<ViewGroup>(R.id.content)
        val result = paparazzi.layoutInflater.inflate(R.layout.view_result, content, false)
        content.addView(
            result,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        ResultBinder(paparazzi.context, s, rtl = true) { }
            .bind(result, ReportBuilder(s).build(LINK, sample), animate = false, onShowJson = {}, onDownload = {})
        laidOut(root, 1080, 2160)

        val tiles = result.findViewById<LinearLayout>(R.id.tiles)
        val card = tiles.getChildAt(0) as ViewGroup
        val first = card.getChildAt(0) as ViewGroup
        val label = first.findViewById<TextView>(R.id.tile_label)
        val value = first.findViewById<TextView>(R.id.tile_value)
        val detail = first.findViewById<TextView>(R.id.tile_detail)
        val cardRight = absLeft(card) + card.width

        val labelRight = absLeft(label) + label.layout.getLineRight(0)
        val valueRight = absLeft(value) + value.layout.getLineRight(0)
        val detailRight = absLeft(detail) + detail.layout.getLineRight(0)
        println("CARD cardRight=$cardRight labelTextRight=$labelRight valueTextRight=$valueRight detailTextRight=$detailRight")
        println("CARD gravity label=${label.gravity} value=${value.gravity} detail=${detail.gravity}")

        assertTrue("label and number end on the same vertical line", kotlin.math.abs(labelRight - valueRight) <= 2)
        assertTrue("detail ends on the same vertical line", kotlin.math.abs(labelRight - detailRight) <= 2)
        assertTrue("the label is pinned to the right edge", label.gravity and Gravity.RIGHT == Gravity.RIGHT)
        assertTrue("the number is pinned to the right edge", value.gravity and Gravity.RIGHT == Gravity.RIGHT)
        assertTrue("the card is not empty", cardRight > 0)
    }

    private fun absLeft(view: View): Int {
        var x = 0
        var current: View? = view
        while (current != null) {
            x += current.left
            val parent = current.parent
            current = if (parent is View) parent else null
        }
        return x
    }

    @Test
    fun languageSegmentPutsArabicFirst() {
        val s = Strings.of(Lang.AR)
        val sheet = paparazzi.layoutInflater.inflate(R.layout.dialog_settings, null, false)
        sheet.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val english = sheet.findViewById<TextView>(R.id.lang_en)
        val arabic = sheet.findViewById<TextView>(R.id.lang_ar)
        laidOut(sheet, 1080, 2400)
        println("SEGMENT english=[${english.left},${english.right}] arabic=[${arabic.left},${arabic.right}]")
        assertTrue("Arabic sits to the right of English", arabic.left > english.left)
    }

    private companion object {
        const val LINK = "https://download.samplelib.com/mp4/sample-5s.mp4"
    }
}
