package maro.probe.data

/** One row of the report: a label, a value, and the raw API field behind it when there is one. */
data class ReportRow(val label: String, val value: String?, val rawKey: String?)

/** A numbered block: the rows shown first, and the rest behind the "all fields" disclosure. */
data class ReportSection(
    val id: String,
    val number: Int,
    val title: String,
    val note: String?,
    val curated: List<ReportRow>,
    val extra: List<ReportRow>,
)

data class TrackBar(val label: String, val codec: String, val endSec: Double, val isVideo: Boolean)

data class SummaryTile(val label: String, val value: String, val unit: String?, val detail: String?)

data class Report(
    val fileName: String,
    val link: String,
    val tiles: List<SummaryTile>,
    val tracks: List<TrackBar>,
    val trackNote: String,
    val totalSec: Double,
    val sections: List<ReportSection>,
    val rawJson: String,
    val hasAudio: Boolean,
)
