package maro.probe.data

import org.json.JSONArray
import org.json.JSONObject

class ProbeParseException(message: String) : Exception(message)

/**
 * Turns the probe response into ordered rows. Nothing the API returns is dropped: every field in a
 * known list is present even when the API omitted it (value null), and any field we do not know is
 * appended so a newer API cannot hide data.
 */
object ProbeParser {

    val CONTAINER_KEYS = listOf(
        "format_name", "format_long_name", "filename",
        "nb_streams", "nb_programs", "nb_stream_groups",
        "start_time", "duration", "size", "bit_rate", "probe_score",
    )

    val VIDEO_KEYS = listOf(
        "index", "codec_name", "codec_long_name", "profile", "level", "codec_type",
        "codec_tag_string", "codec_tag",
        "width", "height", "coded_width", "coded_height",
        "display_aspect_ratio", "sample_aspect_ratio", "pix_fmt",
        "color_range", "color_space", "color_transfer", "color_primaries",
        "chroma_location", "field_order", "refs", "is_avc", "nal_length_size",
        "id", "r_frame_rate", "avg_frame_rate", "time_base",
        "start_pts", "start_time", "duration_ts", "duration",
        "bit_rate", "bits_per_raw_sample", "nb_frames", "extradata_size",
        "closed_captions", "film_grain", "has_b_frames",
    )

    val AUDIO_KEYS = listOf(
        "index", "codec_name", "codec_long_name", "profile", "codec_type",
        "codec_tag_string", "codec_tag",
        "sample_fmt", "sample_rate", "channels", "channel_layout", "bits_per_sample",
        "initial_padding", "id", "r_frame_rate", "avg_frame_rate", "time_base",
        "start_pts", "start_time", "duration_ts", "duration",
        "bit_rate", "nb_frames", "extradata_size",
    )

    val DATA_KEYS = listOf(
        "index", "codec_name", "codec_long_name", "codec_type",
        "codec_tag_string", "codec_tag", "id",
        "time_base", "start_pts", "start_time", "duration_ts", "duration",
        "bit_rate", "nb_frames", "extradata_size",
    )

    val DISPOSITION_KEYS = listOf(
        "default", "dub", "original", "comment", "lyrics", "karaoke", "forced",
        "hearing_impaired", "visual_impaired", "clean_effects", "attached_pic",
        "timed_thumbnails", "captions", "descriptions", "metadata", "dependent", "still_image",
    )

    val CHAPTER_KEYS = listOf("id", "time_base", "start", "start_time", "end", "end_time")

    fun parse(raw: String): ProbeResult {
        val root = try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw ProbeParseException("response is not JSON")
        }
        val metadata = root.optJSONObject("response")?.optJSONObject("metadata")
            ?: throw ProbeParseException("no metadata in the response")
        val format = metadata.optJSONObject("format")
        val streamsJson = metadata.optJSONArray("streams") ?: JSONArray()
        val chaptersJson = metadata.optJSONArray("chapters") ?: JSONArray()

        val container = rowsFor(format, CONTAINER_KEYS, nestedDisposition = false)

        var video = 0
        var audio = 0
        var data = 0
        val streams = ArrayList<StreamSection>()
        for (i in 0 until streamsJson.length()) {
            val s = streamsJson.optJSONObject(i) ?: continue
            val type = strOf(s, "codec_type")?.lowercase()
            when (type) {
                "video" -> {
                    video++
                    streams += StreamSection(StreamKind.VIDEO, video, rowsFor(s, VIDEO_KEYS, nestedDisposition = true))
                }
                "audio" -> {
                    audio++
                    streams += StreamSection(StreamKind.AUDIO, audio, rowsFor(s, AUDIO_KEYS, nestedDisposition = true))
                }
                else -> {
                    data++
                    streams += StreamSection(StreamKind.DATA, data, rowsFor(s, DATA_KEYS, nestedDisposition = true))
                }
            }
        }

        val chapters = ArrayList<Chapter>()
        for (i in 0 until chaptersJson.length()) {
            val c = chaptersJson.optJSONObject(i) ?: continue
            chapters += Chapter(rowsFor(c, CHAPTER_KEYS, nestedDisposition = false))
        }

        return ProbeResult(
            summary = summaryOf(format, streamsJson),
            container = container,
            streams = streams,
            chapters = chapters,
            rawJson = raw,
        )
    }

    private fun rowsFor(o: JSONObject?, keys: List<String>, nestedDisposition: Boolean): List<FieldRow> {
        if (o == null) return keys.map { FieldRow(it, null) }
        val rows = ArrayList<FieldRow>()
        for (k in keys) rows += FieldRow(k, strOf(o, k))

        if (nestedDisposition) {
            val d = o.optJSONObject("disposition")
            for (k in DISPOSITION_KEYS) rows += FieldRow("disposition.$k", d?.let { strOf(it, k) })
        }

        val tags = o.optJSONObject("tags")
        val tagKeys = tags?.keys()?.asSequence()?.toList()?.sorted() ?: emptyList()
        if (tagKeys.isEmpty()) {
            rows += FieldRow("tags", null)
        } else {
            for (k in tagKeys) rows += FieldRow("tags.$k", tags?.let { strOf(it, k) })
        }

        val known = keys.toMutableSet()
        known += "disposition"
        known += "tags"
        val extras = o.keys().asSequence().filter { it !in known }.sorted().toList()
        for (k in extras) {
            val v = o.opt(k)
            if (v is JSONObject) {
                val sub = v.keys().asSequence().toList().sorted()
                if (sub.isEmpty()) rows += FieldRow(k, null)
                else for (sk in sub) rows += FieldRow("$k.$sk", strOf(v, sk))
            } else {
                rows += FieldRow(k, strOf(o, k))
            }
        }
        return rows
    }

    private fun summaryOf(format: JSONObject?, streams: JSONArray): Summary {
        val video = ArrayList<VideoBrief>()
        val audio = ArrayList<AudioBrief>()
        for (i in 0 until streams.length()) {
            val s = streams.optJSONObject(i) ?: continue
            when (strOf(s, "codec_type")?.lowercase()) {
                "video" -> video += VideoBrief(
                    codec = strOf(s, "codec_name"),
                    width = intOf(s, "width"),
                    height = intOf(s, "height"),
                    fps = fraction(strOf(s, "avg_frame_rate")) ?: fraction(strOf(s, "r_frame_rate")),
                )
                "audio" -> audio += AudioBrief(
                    codec = strOf(s, "codec_name"),
                    sampleRate = intOf(s, "sample_rate"),
                    channels = intOf(s, "channels"),
                    layout = strOf(s, "channel_layout"),
                )
            }
        }
        return Summary(
            containerName = strOf(format, "format_long_name") ?: strOf(format, "format_name"),
            containerFormat = strOf(format, "format_name"),
            durationSec = dblOf(format, "duration"),
            sizeBytes = longOf(format, "size"),
            bitRateBps = longOf(format, "bit_rate"),
            streamCount = intOf(format, "nb_streams") ?: streams.length(),
            video = video,
            audio = audio,
        )
    }

    fun strOf(o: JSONObject?, key: String): String? {
        if (o == null || !o.has(key) || o.isNull(key)) return null
        return when (val v = o.get(key)) {
            is String -> v.takeIf { it.isNotBlank() }
            is Boolean -> v.toString()
            is Number -> numberToString(v)
            else -> v.toString().takeIf { it.isNotBlank() }
        }
    }

    private fun numberToString(v: Number): String {
        if (v is Int || v is Long || v is Short || v is Byte) return v.toLong().toString()
        val d = v.toDouble()
        if (!d.isNaN() && !d.isInfinite() && d == Math.floor(d) && Math.abs(d) < 1e15) {
            return d.toLong().toString()
        }
        return v.toString()
    }

    fun intOf(o: JSONObject?, key: String): Int? = dblOf(o, key)?.toInt()

    fun longOf(o: JSONObject?, key: String): Long? = dblOf(o, key)?.toLong()

    fun dblOf(o: JSONObject?, key: String): Double? {
        val s = strOf(o, key) ?: return null
        return s.toDoubleOrNull()
    }

    /** "24000/1001" to 23.976, "25/1" to 25.0, "0/0" to null. */
    fun fraction(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('/')
        if (parts.size == 2) {
            val n = parts[0].toDoubleOrNull() ?: return null
            val d = parts[1].toDoubleOrNull() ?: return null
            if (d == 0.0 || n == 0.0) return null
            return n / d
        }
        return raw.toDoubleOrNull()?.takeIf { it > 0.0 }
    }
}
