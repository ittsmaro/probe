package maro.probe.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import maro.probe.core.Models.FieldRow;
import maro.probe.core.Models.StreamKind;
import maro.probe.core.Models.StreamSection;
import maro.probe.text.Strings;

/**
 * Lays the probe result out the way probe.video does: six summary tiles, a track timeline, then a
 * short curated list per section with the remaining fields behind a disclosure.
 */
public final class ReportBuilder {

    private final Strings strings;

    public ReportBuilder(Strings strings) {
        this.strings = strings;
    }

    public Report.Page build(String link, Models.ProbeResult result) {
        List<FieldRow> container = result.container;
        List<StreamSection> videos = new ArrayList<>();
        List<StreamSection> audios = new ArrayList<>();
        for (StreamSection stream : result.streams) {
            if (stream.kind == StreamKind.VIDEO) {
                videos.add(stream);
            } else if (stream.kind == StreamKind.AUDIO) {
                audios.add(stream);
            }
        }
        StreamSection video = videos.isEmpty() ? null : videos.get(0);
        StreamSection audio = audios.isEmpty() ? null : audios.get(0);
        Double fps = result.summary.video.isEmpty() ? null : result.summary.video.get(0).fps;
        double totalSec = result.summary.durationSec == null ? 0.0 : result.summary.durationSec;

        String fileName = null;
        String rawName = value(container, "filename");
        if (rawName != null) {
            String candidate = rawName;
            int query = candidate.indexOf('?');
            if (query >= 0) {
                candidate = candidate.substring(0, query);
            }
            int slash = candidate.lastIndexOf('/');
            if (slash >= 0) {
                candidate = candidate.substring(slash + 1);
            }
            if (!candidate.trim().isEmpty()) {
                fileName = candidate;
            }
        }
        if (fileName == null) {
            String candidate = link;
            int query = candidate.indexOf('?');
            if (query >= 0) {
                candidate = candidate.substring(0, query);
            }
            int slash = candidate.lastIndexOf('/');
            fileName = slash >= 0 ? candidate.substring(slash + 1) : candidate;
        }

        String[] bitRate = splitUnit(Humanize.bitRate(result.summary.bitRateBps));
        String[] size = splitUnit(Humanize.size(result.summary.sizeBytes));

        List<Report.Tile> tiles = new ArrayList<>();
        tiles.add(new Report.Tile(
                strings.get("tile.resolution"),
                orDash(Humanize.resolution(
                        toInteger(value(video, "width")),
                        toInteger(value(video, "height")))),
                null,
                join(value(video, "display_aspect_ratio"), upper(value(video, "codec_name")))));
        tiles.add(new Report.Tile(
                strings.get("tile.frameRate"),
                fps == null ? "\u2014" : trimNumber(fps),
                "fps",
                join(fieldOrder(value(video, "field_order")),
                        value(video, "nb_frames") == null
                                ? null
                                : value(video, "nb_frames") + " " + strings.get("unit.frames"))));
        tiles.add(new Report.Tile(
                strings.get("tile.duration"),
                totalSec > 0 ? String.format(Locale.US, "%.2f", totalSec) : "\u2014",
                "s",
                Timecode.of(totalSec, fps)));
        tiles.add(new Report.Tile(
                strings.get("tile.bitrate"),
                bitRate == null ? "\u2014" : bitRate[0],
                bitRate == null ? null : bitRate[1],
                strings.get("tile.overall")));
        String audioValue;
        String audioDetail;
        if (audio == null) {
            audioValue = strings.get("tile.none");
            audioDetail = strings.get("tile.noAudio");
        } else {
            String channels = Humanize.channels(
                    toInteger(value(audio, "channels")), value(audio, "channel_layout"));
            int separator = channels == null ? -1 : channels.indexOf(" \u00b7 ");
            audioValue = channels == null
                    ? "\u2014"
                    : (separator >= 0 ? channels.substring(separator + 3) : channels);
            audioDetail = join(upper(value(audio, "codec_name")),
                    Humanize.sampleRate(toInteger(value(audio, "sample_rate"))));
        }
        tiles.add(new Report.Tile(strings.get("tile.audio"), audioValue, null, audioDetail));
        String containerFormat = result.summary.containerFormat;
        tiles.add(new Report.Tile(
                strings.get("tile.fileSize"),
                size == null ? "\u2014" : size[0],
                size == null ? null : size[1],
                containerFormat == null ? null : upper(beforeComma(containerFormat))));

        List<Report.TrackBar> tracks = new ArrayList<>();
        for (StreamSection stream : result.streams) {
            Double duration = toDouble(value(stream, "duration"));
            tracks.add(new Report.TrackBar(
                    kindLabel(stream) + " #" + (stream.ordinal - 1),
                    upper(value(stream, "codec_name")),
                    duration == null ? totalSec : duration,
                    stream.kind == StreamKind.VIDEO));
        }

        List<Report.Section> sections = new ArrayList<>();
        int number = 2;
        for (StreamSection stream : videos) {
            sections.add(videoSection(stream, number++, fps));
        }
        for (StreamSection stream : audios) {
            sections.add(audioSection(stream, number++, fps));
        }
        sections.add(containerSection(container, number));

        return new Report.Page(
                fileName,
                link,
                tiles,
                tracks,
                strings.format("section.tracks.note", result.streams.size()),
                totalSec,
                sections,
                result.rawJson,
                !audios.isEmpty());
    }

    private String kindLabel(StreamSection stream) {
        return stream.kind == StreamKind.AUDIO ? strings.get("section.audio") : strings.get("section.video");
    }

    private Report.Section videoSection(StreamSection stream, int number, Double fps) {
        Set<String> consumed = new HashSet<>(Arrays.asList(
                "codec_long_name", "codec_name", "profile", "level", "width", "height",
                "display_aspect_ratio", "sample_aspect_ratio", "avg_frame_rate", "r_frame_rate",
                "nb_frames", "field_order", "pix_fmt", "bits_per_raw_sample", "bit_rate", "duration"));
        List<Report.Row> curated = new ArrayList<>();
        String codec = value(stream, "codec_long_name");
        if (codec == null) {
            codec = value(stream, "codec_name");
        }
        add(curated, "f.codec", codec, "codec_long_name");
        add(curated, "f.profile", profileAtLevel(stream), "profile");
        add(curated, "f.width", Humanize.resolution(
                toInteger(value(stream, "width")), toInteger(value(stream, "height"))), "width");
        add(curated, "f.aspect", value(stream, "display_aspect_ratio"), "display_aspect_ratio");
        add(curated, "f.sample_aspect_ratio", value(stream, "sample_aspect_ratio"), "sample_aspect_ratio");
        add(curated, "f.avg_frame_rate", Humanize.fps(ProbeParser.fraction(value(stream, "avg_frame_rate"))),
                "avg_frame_rate");
        add(curated, "f.nb_frames", value(stream, "nb_frames"), "nb_frames");
        add(curated, "f.scan", value(stream, "field_order"), "field_order");
        add(curated, "f.pix_fmt", value(stream, "pix_fmt"), "pix_fmt");
        add(curated, "f.bitDepth", Humanize.bitDepth(
                value(stream, "bits_per_raw_sample"), value(stream, "pix_fmt")), "bits_per_raw_sample");
        add(curated, "f.bit_rate", Humanize.bitRate(toLong(value(stream, "bit_rate"))), "bit_rate");
        add(curated, "f.duration", Timecode.of(toDouble(value(stream, "duration")), fps), "duration");
        return new Report.Section(
                "video" + stream.ordinal,
                number,
                strings.get("section.video"),
                strings.format("section.streamNote", "\u2066#" + (stream.ordinal - 1) + "\u2069", orEmpty(value(stream, "codec_name"))),
                curated,
                extraRows(stream.fields, consumed));
    }

    private Report.Section audioSection(StreamSection stream, int number, Double fps) {
        Set<String> consumed = new HashSet<>(Arrays.asList(
                "codec_long_name", "codec_name", "profile", "sample_rate", "channels",
                "channel_layout", "sample_fmt", "bit_rate", "duration", "tags.language"));
        List<Report.Row> curated = new ArrayList<>();
        String codec = value(stream, "codec_long_name");
        if (codec == null) {
            codec = value(stream, "codec_name");
        }
        add(curated, "f.codec", codec, "codec_long_name");
        add(curated, "f.profile", value(stream, "profile"), "profile");
        add(curated, "f.sample_rate", Humanize.sampleRate(toInteger(value(stream, "sample_rate"))), "sample_rate");
        add(curated, "f.channels", Humanize.channels(
                toInteger(value(stream, "channels")), value(stream, "channel_layout")), "channels");
        add(curated, "f.sample_fmt", value(stream, "sample_fmt"), "sample_fmt");
        add(curated, "f.bit_rate", Humanize.bitRate(toLong(value(stream, "bit_rate"))), "bit_rate");
        add(curated, "f.duration", Timecode.of(toDouble(value(stream, "duration")), fps), "duration");
        add(curated, "f.language", value(stream, "tags.language"), "tags.language");
        return new Report.Section(
                "audio" + stream.ordinal,
                number,
                strings.get("section.audio"),
                strings.format("section.streamNote", "\u2066#" + (stream.ordinal - 1) + "\u2069", orEmpty(value(stream, "codec_name"))),
                curated,
                extraRows(stream.fields, consumed));
    }

    private Report.Section containerSection(List<FieldRow> fields, int number) {
        Set<String> consumed = new HashSet<>(Arrays.asList(
                "format_long_name", "format_name", "duration", "size", "bit_rate", "nb_streams",
                "start_time", "tags.encoder", "tags.major_brand", "tags.creation_time"));
        Double durationSec = toDouble(value(fields, "duration"));
        Long sizeBytes = toLong(value(fields, "size"));
        String formatName = value(fields, "format_name");
        String formatLong = value(fields, "format_long_name");
        List<Report.Row> curated = new ArrayList<>();
        String format = formatLong;
        if (formatLong != null && formatName != null) {
            format = formatLong + " (" + formatName + ")";
        } else if (formatLong == null) {
            format = formatName;
        }
        add(curated, "f.format_name", format, "format_long_name");
        add(curated, "f.duration", join(Timecode.of(durationSec, null), Humanize.seconds(durationSec)), "duration");
        add(curated, "f.size", sizeBytes == null ? null
                : Humanize.size(sizeBytes) + " \u00b7 " + String.format(Locale.US, "%,d", sizeBytes) + " bytes", "size");
        add(curated, "f.overallBitrate", Humanize.bitRate(toLong(value(fields, "bit_rate"))), "bit_rate");
        add(curated, "f.nb_streams", value(fields, "nb_streams"), "nb_streams");
        String startTime = value(fields, "start_time");
        add(curated, "f.start_time", startTime == null ? null : startTime + " s", "start_time");
        add(curated, "f.encoder", value(fields, "tags.encoder"), "tags.encoder");
        add(curated, "f.brand", value(fields, "tags.major_brand"), "tags.major_brand");
        add(curated, "f.created", value(fields, "tags.creation_time"), "tags.creation_time");
        return new Report.Section(
                "container",
                number,
                strings.get("section.container"),
                formatName == null ? null : beforeComma(formatName),
                curated,
                extraRows(fields, consumed));
    }

    private void add(List<Report.Row> rows, String labelKey, String value, String rawKey) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }
        rows.add(new Report.Row(strings.get(labelKey), value, rawKey));
    }

    private List<Report.Row> extraRows(List<FieldRow> fields, Set<String> consumed) {
        List<Report.Row> rows = new ArrayList<>();
        for (FieldRow field : fields) {
            if (!consumed.contains(field.key)) {
                rows.add(new Report.Row(strings.label(field.key), field.value, field.key));
            }
        }
        return rows;
    }

    private String profileAtLevel(StreamSection stream) {
        String profile = value(stream, "profile");
        String level = Humanize.level(value(stream, "level"));
        if (profile != null && level != null) {
            return profile + " @ " + level;
        }
        return profile;
    }

    private static String value(List<FieldRow> fields, String key) {
        for (FieldRow field : fields) {
            if (field.key.equals(key)) {
                return field.value;
            }
        }
        return null;
    }

    private static String value(StreamSection stream, String key) {
        return value(stream.fields, key);
    }

    private static String join(String... parts) {
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part == null || part.trim().isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(" \u00b7 ");
            }
            builder.append(part);
        }
        return builder.length() == 0 ? null : builder.toString();
    }

    /** A scan order as a word in the report's language, so a tile's detail line stays one script. */
    private String fieldOrder(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String label = strings.opt("value.fieldOrder." + raw.trim().toLowerCase(Locale.US));
        return label != null ? label : upper(raw);
    }

    private static String orDash(String value) {
        return value == null ? "\u2014" : value;
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String upper(String value) {
        return value == null ? null : value.toUpperCase(Locale.US);
    }

    private static String beforeComma(String value) {
        int comma = value.indexOf(',');
        return comma >= 0 ? value.substring(0, comma) : value;
    }

    private static String trimNumber(double value) {
        String text = String.format(Locale.US, "%.3f", value);
        int end = text.length();
        while (end > 0 && text.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && text.charAt(end - 1) == '.') {
            end--;
        }
        return text.substring(0, end);
    }

    private static String[] splitUnit(String humanized) {
        if (humanized == null) {
            return null;
        }
        String trimmed = humanized.trim();
        int space = trimmed.indexOf(' ');
        if (space < 0) {
            return new String[]{trimmed, null};
        }
        return new String[]{trimmed.substring(0, space), trimmed.substring(space + 1)};
    }

    private static Integer toInteger(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            try {
                return (int) Double.parseDouble(value.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }

    private static Long toLong(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            try {
                return (long) Double.parseDouble(value.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }

    private static Double toDouble(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Double.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
