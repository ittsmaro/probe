package maro.probe.ui

import maro.probe.data.FieldRow
import maro.probe.data.Humanize
import maro.probe.data.ProbeParser
import maro.probe.data.ProbeResult
import maro.probe.data.Report
import maro.probe.data.ReportRow
import maro.probe.data.ReportSection
import maro.probe.data.StreamKind
import maro.probe.data.StreamSection
import maro.probe.data.SummaryTile
import maro.probe.data.Timecode
import maro.probe.data.TrackBar
import java.util.Locale

/**
 * Lays the probe result out the way probe.video does: six summary tiles, a track timeline, then a
 * short curated list per section with the remaining fields behind a disclosure.
 */
class ReportBuilder(private val s: Strings) {

    fun build(link: String, result: ProbeResult): Report {
        val container = result.container
        val videos = result.streams.filter { it.kind == StreamKind.VIDEO }
        val audios = result.streams.filter { it.kind == StreamKind.AUDIO }
        val video = videos.firstOrNull()
        val audio = audios.firstOrNull()
        val fps = result.summary.video.firstOrNull()?.fps
        val totalSec = result.summary.durationSec ?: 0.0

        val fileName = container.v("filename")?.let { raw ->
            raw.substringBefore('?').substringAfterLast('/').takeIf { it.isNotBlank() }
        } ?: link.substringBefore('?').substringAfterLast('/')

        val bitRate = splitUnit(Humanize.bitRate(result.summary.bitRateBps))
        val size = splitUnit(Humanize.size(result.summary.sizeBytes))

        val tiles = listOf(
            SummaryTile(
                label = s["tile.resolution"],
                value = Humanize.resolution(
                    video?.v("width")?.toIntOrNull(),
                    video?.v("height")?.toIntOrNull(),
                ) ?: "—",
                unit = null,
                detail = joinNotNull(
                    video?.v("display_aspect_ratio"),
                    video?.v("codec_name")?.uppercase(Locale.US),
                ),
            ),
            SummaryTile(
                label = s["tile.frameRate"],
                value = fps?.let { trimNumber(it) } ?: "—",
                unit = "fps",
                detail = joinNotNull(
                    video?.v("field_order"),
                    video?.v("nb_frames")?.let { "$it " + s["unit.frames"] },
                ),
            ),
            SummaryTile(
                label = s["tile.duration"],
                value = if (totalSec > 0) String.format(Locale.US, "%.2f", totalSec) else "—",
                unit = "s",
                detail = Timecode.of(totalSec, fps),
            ),
            SummaryTile(
                label = s["tile.bitrate"],
                value = bitRate?.first ?: "—",
                unit = bitRate?.second,
                detail = s["tile.overall"],
            ),
            SummaryTile(
                label = s["tile.audio"],
                value = if (audio == null) {
                    s["tile.none"]
                } else {
                    Humanize.channels(
                        audio.v("channels")?.toIntOrNull(),
                        audio.v("channel_layout"),
                    )?.substringAfter("· ") ?: "—"
                },
                unit = null,
                detail = if (audio == null) {
                    s["tile.noAudio"]
                } else {
                    joinNotNull(
                        audio.v("codec_name")?.uppercase(Locale.US),
                        Humanize.sampleRate(audio.v("sample_rate")?.toIntOrNull()),
                    )
                },
            ),
            SummaryTile(
                label = s["tile.fileSize"],
                value = size?.first ?: "—",
                unit = size?.second,
                detail = result.summary.containerFormat?.substringBefore(',')?.uppercase(Locale.US),
            ),
        )

        val tracks = result.streams.map { stream ->
            TrackBar(
                label = kindLabel(stream) + " #" + (stream.ordinal - 1),
                codec = stream.v("codec_name")?.uppercase(Locale.US) ?: "",
                endSec = stream.v("duration")?.toDoubleOrNull() ?: totalSec,
                isVideo = stream.kind == StreamKind.VIDEO,
            )
        }

        val sections = ArrayList<ReportSection>()
        var number = 2
        videos.forEach { sections += videoSection(it, number++, fps) }
        audios.forEach { sections += audioSection(it, number++, fps) }
        sections += containerSection(container, number)

        return Report(
            fileName = fileName,
            link = link,
            tiles = tiles,
            tracks = tracks,
            trackNote = s.format("section.tracks.note", result.streams.size),
            totalSec = totalSec,
            sections = sections,
            rawJson = result.rawJson,
            hasAudio = audios.isNotEmpty(),
        )
    }

    private fun kindLabel(stream: StreamSection): String = when (stream.kind) {
        StreamKind.AUDIO -> s["section.audio"]
        else -> s["section.video"]
    }

    private fun videoSection(stream: StreamSection, number: Int, fps: Double?): ReportSection {
        val consumed = mutableSetOf(
            "codec_long_name", "codec_name", "profile", "level", "width", "height",
            "display_aspect_ratio", "sample_aspect_ratio", "avg_frame_rate", "r_frame_rate",
            "nb_frames", "field_order", "pix_fmt", "bits_per_raw_sample", "bit_rate", "duration",
        )
        val curated = listOfNotNull(
            row("f.codec", stream.v("codec_long_name") ?: stream.v("codec_name"), "codec_long_name"),
            row("f.profile", profileAtLevel(stream), "profile"),
            row(
                "f.width",
                Humanize.resolution(stream.v("width")?.toIntOrNull(), stream.v("height")?.toIntOrNull()),
                "width",
            ),
            row("f.aspect", aspect(stream), "display_aspect_ratio"),
            row("f.avg_frame_rate", Humanize.fps(ProbeParser.fraction(stream.v("avg_frame_rate"))), "avg_frame_rate"),
            row("f.nb_frames", stream.v("nb_frames"), "nb_frames"),
            row("f.scan", stream.v("field_order"), "field_order"),
            row("f.pix_fmt", stream.v("pix_fmt"), "pix_fmt"),
            row(
                "f.bitDepth",
                Humanize.bitDepth(stream.v("bits_per_raw_sample"), stream.v("pix_fmt")),
                "bits_per_raw_sample",
            ),
            row("f.bit_rate", Humanize.bitRate(stream.v("bit_rate")?.toLongOrNull()), "bit_rate"),
            row("f.duration", Timecode.of(stream.v("duration")?.toDoubleOrNull(), fps), "duration"),
        )
        return ReportSection(
            id = "video" + stream.ordinal,
            number = number,
            title = s["section.video"],
            note = s.format("section.streamNote", stream.ordinal - 1, stream.v("codec_name") ?: ""),
            curated = curated,
            extra = extraRows(stream.fields, consumed),
        )
    }

    private fun audioSection(stream: StreamSection, number: Int, fps: Double?): ReportSection {
        val consumed = mutableSetOf(
            "codec_long_name", "codec_name", "profile", "sample_rate", "channels",
            "channel_layout", "sample_fmt", "bit_rate", "duration", "tags.language",
        )
        val curated = listOfNotNull(
            row("f.codec", stream.v("codec_long_name") ?: stream.v("codec_name"), "codec_long_name"),
            row("f.profile", stream.v("profile"), "profile"),
            row("f.sample_rate", Humanize.sampleRate(stream.v("sample_rate")?.toIntOrNull()), "sample_rate"),
            row(
                "f.channels",
                Humanize.channels(stream.v("channels")?.toIntOrNull(), stream.v("channel_layout")),
                "channels",
            ),
            row("f.sample_fmt", stream.v("sample_fmt"), "sample_fmt"),
            row("f.bit_rate", Humanize.bitRate(stream.v("bit_rate")?.toLongOrNull()), "bit_rate"),
            row("f.duration", Timecode.of(stream.v("duration")?.toDoubleOrNull(), fps), "duration"),
            row("f.language", stream.v("tags.language"), "tags.language"),
        )
        return ReportSection(
            id = "audio" + stream.ordinal,
            number = number,
            title = s["section.audio"],
            note = s.format("section.streamNote", stream.ordinal - 1, stream.v("codec_name") ?: ""),
            curated = curated,
            extra = extraRows(stream.fields, consumed),
        )
    }

    private fun containerSection(fields: List<FieldRow>, number: Int): ReportSection {
        val consumed = mutableSetOf(
            "format_long_name", "format_name", "duration", "size", "bit_rate", "nb_streams",
            "start_time", "tags.encoder", "tags.major_brand", "tags.creation_time",
        )
        val durationSec = fields.v("duration")?.toDoubleOrNull()
        val sizeBytes = fields.v("size")?.toLongOrNull()
        val formatName = fields.v("format_name")
        val formatLong = fields.v("format_long_name")
        val curated = listOfNotNull(
            row(
                "f.format_name",
                if (formatLong != null && formatName != null) "$formatLong ($formatName)" else formatLong ?: formatName,
                "format_long_name",
            ),
            row(
                "f.duration",
                joinNotNull(Timecode.of(durationSec, null), Humanize.seconds(durationSec)),
                "duration",
            ),
            row(
                "f.size",
                sizeBytes?.let { Humanize.size(it) + " · " + String.format(Locale.US, "%,d", it) + " bytes" },
                "size",
            ),
            row("f.overallBitrate", Humanize.bitRate(fields.v("bit_rate")?.toLongOrNull()), "bit_rate"),
            row("f.nb_streams", fields.v("nb_streams"), "nb_streams"),
            row("f.start_time", fields.v("start_time")?.let { "$it s" }, "start_time"),
            row("f.encoder", fields.v("tags.encoder"), "tags.encoder"),
            row("f.brand", fields.v("tags.major_brand"), "tags.major_brand"),
            row("f.created", fields.v("tags.creation_time"), "tags.creation_time"),
        )
        return ReportSection(
            id = "container",
            number = number,
            title = s["section.container"],
            note = formatName?.substringBefore(','),
            curated = curated,
            extra = extraRows(fields, consumed),
        )
    }

    private fun row(labelKey: String, value: String?, rawKey: String): ReportRow? {
        val text = value?.takeIf { it.isNotBlank() } ?: return null
        return ReportRow(s[labelKey], text, rawKey)
    }

    private fun extraRows(fields: List<FieldRow>, consumed: Set<String>): List<ReportRow> =
        fields.filter { it.key !in consumed }.map { ReportRow(s.label(it.key), it.value, it.key) }

    private fun profileAtLevel(stream: StreamSection): String? {
        val profile = stream.v("profile")
        val level = Humanize.level(stream.v("level"))
        return when {
            profile != null && level != null -> "$profile @ $level"
            else -> profile
        }
    }

    private fun aspect(stream: StreamSection): String? {
        val display = stream.v("display_aspect_ratio")
        val sample = stream.v("sample_aspect_ratio")
        return joinNotNull(
            display?.let { "$it " + s["unit.display"] },
            sample?.let { "$it " + s["unit.sample"] },
        )
    }

    private fun joinNotNull(vararg parts: String?): String? =
        parts.filterNotNull().filter { it.isNotBlank() }.joinToString(" · ").ifBlank { null }

    private fun trimNumber(value: Double): String {
        val text = String.format(Locale.US, "%.3f", value)
        return text.trimEnd('0').trimEnd('.')
    }

    private fun splitUnit(humanized: String?): Pair<String, String?>? {
        if (humanized == null) return null
        val parts = humanized.trim().split(' ')
        return if (parts.size >= 2) parts[0] to parts.drop(1).joinToString(" ") else parts[0] to null
    }

    private fun List<FieldRow>.v(key: String): String? = firstOrNull { it.key == key }?.value

    private fun StreamSection.v(key: String): String? = fields.v(key)
}
