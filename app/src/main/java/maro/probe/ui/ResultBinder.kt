package maro.probe.ui

import android.content.Context
import android.view.Gravity
import android.graphics.Typeface
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import maro.probe.R
import maro.probe.data.Report
import maro.probe.data.ReportRow
import maro.probe.data.SummaryTile
import maro.probe.data.ReportSection
import maro.probe.data.Timecode

/**
 * Fills the report screen: tiles, the track timeline, then each section with its curated rows and
 * the remaining fields behind one disclosure.
 */
class ResultBinder(
    private val context: Context,
    private val s: Strings,
    private val rtl: Boolean = false,
    private val onCopy: (String) -> Unit,
) {

    private val inflater = LayoutInflater.from(context)
    private val density = context.resources.displayMetrics.density

    private fun dp(value: Float): Float = value * density

    fun bind(root: View, report: Report, animate: Boolean, onShowJson: () -> Unit, onDownload: () -> Unit) {
        val fileName = root.findViewById<TextView>(R.id.file_name)
        val fileLink = root.findViewById<TextView>(R.id.file_link)
        fileName.text = report.fileName
        fileLink.text = report.link

        root.findViewById<Button>(R.id.copy_summary).text = s["action.copySummary"]
        root.findViewById<Button>(R.id.copy_link).text = s["action.copyLink"]
        root.findViewById<Button>(R.id.download_json).text = s["action.downloadJson"]
        root.findViewById<TextView>(R.id.tracks_title).text = s["section.tracks"]
        root.findViewById<TextView>(R.id.tracks_note).text = report.trackNote
        root.findViewById<TextView>(R.id.raw_title).text = s["section.raw"]
        root.findViewById<TextView>(R.id.raw_note).text = s["section.raw.note"]
        root.findViewById<Button>(R.id.show_json).text = s["action.showJson"]
        root.findViewById<Button>(R.id.copy_json).text = s["action.copy"]
        root.findViewById<Button>(R.id.show_json).setOnClickListener { onShowJson() }
        root.findViewById<Button>(R.id.download_json).setOnClickListener { onDownload() }

        val timeline = root.findViewById<TrackTimelineView>(R.id.timeline)
        timeline.totalSec = report.totalSec
        timeline.fps = report.tiles.getOrNull(1)?.value?.toDoubleOrNull()
        timeline.bars = report.tracks

        val tiles = root.findViewById<LinearLayout>(R.id.tiles)
        tiles.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        tiles.removeAllViews()
        report.tiles.chunked(2).forEachIndexed { rowIndex, pair ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = if (rowIndex == 0) 0 else dp(8f).toInt() }
            }
            pair.forEachIndexed { index, tile ->
                val cell = inflater.inflate(R.layout.item_tile, row, false)
                val label = cell.findViewById<TextView>(R.id.tile_label)
                label.text = tile.label
                val value = cell.findViewById<TextView>(R.id.tile_value)
                value.text = tileText(tile)
                val detail = cell.findViewById<TextView>(R.id.tile_detail)
                align(label, value, detail)
                detail.text = tile.detail ?: ""
                detail.visibility = if (tile.detail == null) View.GONE else View.VISIBLE
                val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                if (index == 0) params.marginEnd = dp(8f).toInt()
                row.addView(cell, params)
            }
            tiles.addView(row)
        }

        val sections = root.findViewById<LinearLayout>(R.id.sections)
        sections.removeAllViews()
        report.sections.forEach { section ->
            sections.addView(buildSection(section, animate))
        }

        if (animate) {
            var index = 0
            fun reveal(view: View) {
                view.alpha = 0f
                view.translationY = dp(10f)
                view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay((index++ * 26L).coerceAtMost(420L))
                    .setDuration(300)
                    .start()
            }
            reveal(fileName)
            reveal(fileLink)
            reveal(root.findViewById<View>(R.id.copy_summary).parent as View)
            reveal(timeline)
            for (i in 0 until tiles.childCount) reveal(tiles.getChildAt(i))
            for (i in 0 until sections.childCount) reveal(sections.getChildAt(i))
        }
    }

    private fun buildSection(section: ReportSection, animate: Boolean): View {
        val view = inflater.inflate(R.layout.item_section, null, false)
        view.findViewById<TextView>(R.id.section_number).text = String.format("%02d", section.number)
        view.findViewById<TextView>(R.id.section_title).text = section.title
        val note = view.findViewById<TextView>(R.id.section_note)
        if (section.note.isNullOrBlank()) {
            note.visibility = View.GONE
        } else {
            note.text = section.note
        }

        val rows = view.findViewById<LinearLayout>(R.id.section_rows)
        section.curated.forEach { addRow(rows, it, animate) }

        val more = view.findViewById<TextView>(R.id.section_more)
        if (section.extra.isEmpty()) {
            more.visibility = View.GONE
        } else {
            var expanded = false
            more.text = s.format("row.all", section.curated.size + section.extra.size) + "  +"
            more.setOnClickListener {
                TransitionManager.beginDelayedTransition(rows, AutoTransition().setDuration(220))
                expanded = !expanded
                if (expanded) {
                    section.extra.forEachIndexed { index, row ->
                        val rowView = addRow(rows, row, false)
                        rowView.alpha = 0f
                        rowView.animate()
                            .alpha(1f)
                            .setStartDelay((index * 12L).coerceAtMost(240L))
                            .setDuration(200)
                            .start()
                    }
                    more.text = s["row.less"]
                } else {
                    while (rows.childCount > section.curated.size) {
                        rows.removeViewAt(rows.childCount - 1)
                    }
                    more.text = s.format("row.all", section.curated.size + section.extra.size) + "  +"
                }
            }
        }
        return view
    }

    private fun addRow(container: LinearLayout, row: ReportRow, animate: Boolean): View {
        val view = inflater.inflate(R.layout.item_row, container, false)
        view.findViewById<TextView>(R.id.row_label).text = row.label
        val value = view.findViewById<TextView>(R.id.row_value)
        val present = row.value != null
        value.text = row.value ?: s["value.absent"]
        value.setTextColor(if (present) context.getColor(R.color.text) else context.getColor(R.color.absent))
        value.typeface = Typeface.MONOSPACE

        val detail = view.findViewById<LinearLayout>(R.id.row_detail)
        val key = view.findViewById<TextView>(R.id.row_key)
        key.text = row.rawKey ?: ""
        view.findViewById<ImageButton>(R.id.row_copy).setOnClickListener {
            row.value?.let { onCopy(it) }
        }
        var open = false
        view.findViewById<View>(R.id.row_main).setOnClickListener {
            TransitionManager.beginDelayedTransition(container, AutoTransition().setDuration(180))
            open = !open
            detail.visibility = if (open) View.VISIBLE else View.GONE
            value.maxLines = if (open) 12 else 1
        }
        container.addView(view)
        if (animate) {
            view.alpha = 0f
            view.translationY = dp(8f)
            view.animate().alpha(1f).translationY(0f).setDuration(240).start()
        }
        return view
    }

    /** Absolute edges, so the number and the label always start from the same side in either language. */
    private fun align(vararg views: TextView) {
        val edge = if (rtl) Gravity.RIGHT else Gravity.LEFT
        views.forEach { view ->
            view.gravity = edge
            view.textAlignment = View.TEXT_ALIGNMENT_GRAVITY
        }
    }

    /** The number with its unit on one line, so it stays on the number's baseline in either direction. */
    private fun tileText(tile: SummaryTile): CharSequence {
        val unit = tile.unit
        val text = if (unit.isNullOrBlank()) tile.value else "${tile.value} $unit"
        val isolated = "\u2066$text\u2069"
        if (unit.isNullOrBlank()) return isolated
        val span = android.text.SpannableString(isolated)
        val start = isolated.length - unit.length - 1
        span.setSpan(
            android.text.style.RelativeSizeSpan(0.44f),
            start,
            isolated.length - 1,
            android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        span.setSpan(
            android.text.style.ForegroundColorSpan(context.getColor(R.color.text_muted)),
            start,
            isolated.length - 1,
            android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        return span
    }

    fun summaryText(report: Report): String {
        val builder = StringBuilder()
        builder.append(report.fileName).append('\n').append(report.link).append("\n\n")
        report.tiles.forEach { tile ->
            builder.append(tile.label).append(": ").append(tile.value)
            tile.unit?.let { builder.append(' ').append(it) }
            tile.detail?.let { builder.append(" (").append(it).append(')') }
            builder.append('\n')
        }
        report.sections.forEach { section ->
            builder.append('\n').append(section.title)
            section.note?.let { builder.append(" · ").append(it) }
            builder.append('\n')
            section.curated.forEach { row ->
                builder.append(row.label).append(": ").append(row.value ?: "-").append('\n')
            }
        }
        return builder.toString().trim()
    }

    fun endTime(seconds: Double, fps: Double?): String? = Timecode.of(seconds, fps)
}
