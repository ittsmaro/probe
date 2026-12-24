package maro.probe.core;

import java.util.List;

/** The shapes the parser produces: one row per API field, one section per stream. */
public final class Models {

    private Models() {
    }

    /** One row of the inspector: a field name from the API and its value, or null when the API left it out. */
    public static final class FieldRow {
        public final String key;
        public final String value;

        public FieldRow(String key, String value) {
            this.key = key;
            this.value = value;
        }
    }

    public enum StreamKind { VIDEO, AUDIO, DATA }

    public static final class StreamSection {
        public final StreamKind kind;
        public final int ordinal;
        public final List<FieldRow> fields;

        public StreamSection(StreamKind kind, int ordinal, List<FieldRow> fields) {
            this.kind = kind;
            this.ordinal = ordinal;
            this.fields = fields;
        }
    }

    public static final class Chapter {
        public final List<FieldRow> fields;

        public Chapter(List<FieldRow> fields) {
            this.fields = fields;
        }
    }

    public static final class VideoBrief {
        public final String codec;
        public final Integer width;
        public final Integer height;
        public final Double fps;

        public VideoBrief(String codec, Integer width, Integer height, Double fps) {
            this.codec = codec;
            this.width = width;
            this.height = height;
            this.fps = fps;
        }
    }

    public static final class AudioBrief {
        public final String codec;
        public final Integer sampleRate;
        public final Integer channels;
        public final String layout;

        public AudioBrief(String codec, Integer sampleRate, Integer channels, String layout) {
            this.codec = codec;
            this.sampleRate = sampleRate;
            this.channels = channels;
            this.layout = layout;
        }
    }

    public static final class Summary {
        public final String containerName;
        public final String containerFormat;
        public final Double durationSec;
        public final Long sizeBytes;
        public final Long bitRateBps;
        public final Integer streamCount;
        public final List<VideoBrief> video;
        public final List<AudioBrief> audio;

        public Summary(
                String containerName,
                String containerFormat,
                Double durationSec,
                Long sizeBytes,
                Long bitRateBps,
                Integer streamCount,
                List<VideoBrief> video,
                List<AudioBrief> audio) {
            this.containerName = containerName;
            this.containerFormat = containerFormat;
            this.durationSec = durationSec;
            this.sizeBytes = sizeBytes;
            this.bitRateBps = bitRateBps;
            this.streamCount = streamCount;
            this.video = video;
            this.audio = audio;
        }
    }

    public static final class ProbeResult {
        public final Summary summary;
        public final List<FieldRow> container;
        public final List<StreamSection> streams;
        public final List<Chapter> chapters;
        public final String rawJson;

        public ProbeResult(
                Summary summary,
                List<FieldRow> container,
                List<StreamSection> streams,
                List<Chapter> chapters,
                String rawJson) {
            this.summary = summary;
            this.container = container;
            this.streams = streams;
            this.chapters = chapters;
            this.rawJson = rawJson;
        }
    }

    public enum ErrorKind {
        NoKey, BadUrl, PageLink, Unauthorized, Forbidden, NotFound, RateLimited,
        Unreadable, Server, Timeout, Network, Unexpected
    }

    public static final class ProbeError {
        public final ErrorKind kind;
        public final String detail;
        public final Integer statusCode;

        public ProbeError(ErrorKind kind) {
            this(kind, null, null);
        }

        public ProbeError(ErrorKind kind, String detail) {
            this(kind, detail, null);
        }

        public ProbeError(ErrorKind kind, String detail, Integer statusCode) {
            this.kind = kind;
            this.detail = detail;
            this.statusCode = statusCode;
        }
    }
}
