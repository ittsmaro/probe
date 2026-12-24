package maro.probe.data

/** One row of the inspector: a field name from the API and its value, or null when the API left it out. */
data class FieldRow(val key: String, val value: String?)

enum class StreamKind { VIDEO, AUDIO, DATA }

data class StreamSection(val kind: StreamKind, val ordinal: Int, val fields: List<FieldRow>)

data class Chapter(val fields: List<FieldRow>)

data class VideoBrief(val codec: String?, val width: Int?, val height: Int?, val fps: Double?)

data class AudioBrief(val codec: String?, val sampleRate: Int?, val channels: Int?, val layout: String?)

data class Summary(
    val containerName: String?,
    val containerFormat: String?,
    val durationSec: Double?,
    val sizeBytes: Long?,
    val bitRateBps: Long?,
    val streamCount: Int?,
    val video: List<VideoBrief>,
    val audio: List<AudioBrief>,
)

data class ProbeResult(
    val summary: Summary,
    val container: List<FieldRow>,
    val streams: List<StreamSection>,
    val chapters: List<Chapter>,
    val rawJson: String,
)

enum class ErrorKind {
    NoKey, BadUrl, PageLink, Unauthorized, Forbidden, NotFound, RateLimited,
    Unreadable, Server, Timeout, Network, Unexpected,
}

data class ProbeError(val kind: ErrorKind, val detail: String? = null, val statusCode: Int? = null)
