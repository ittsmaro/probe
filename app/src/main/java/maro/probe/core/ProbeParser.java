package maro.probe.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import maro.probe.core.Models.AudioBrief;
import maro.probe.core.Models.Chapter;
import maro.probe.core.Models.FieldRow;
import maro.probe.core.Models.ProbeResult;
import maro.probe.core.Models.StreamKind;
import maro.probe.core.Models.StreamSection;
import maro.probe.core.Models.Summary;
import maro.probe.core.Models.VideoBrief;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Turns the probe response into ordered rows. Nothing the API returns is dropped: every field in a
 * known list is present even when the API omitted it (value null), and any field we do not know is
 * appended so a newer API cannot hide data.
 */
public final class ProbeParser {

    public static final List<String> CONTAINER_KEYS = Collections.unmodifiableList(Arrays.asList(
            "format_name", "format_long_name", "filename",
            "nb_streams", "nb_programs", "nb_stream_groups",
            "start_time", "duration", "size", "bit_rate", "probe_score"));

    public static final List<String> VIDEO_KEYS = Collections.unmodifiableList(Arrays.asList(
            "index", "codec_name", "codec_long_name", "profile", "level", "codec_type",
            "codec_tag_string", "codec_tag",
            "width", "height", "coded_width", "coded_height",
            "display_aspect_ratio", "sample_aspect_ratio", "pix_fmt",
            "color_range", "color_space", "color_transfer", "color_primaries",
            "chroma_location", "field_order", "refs", "is_avc", "nal_length_size",
            "id", "r_frame_rate", "avg_frame_rate", "time_base",
            "start_pts", "start_time", "duration_ts", "duration",
            "bit_rate", "bits_per_raw_sample", "nb_frames", "extradata_size",
            "closed_captions", "film_grain", "has_b_frames"));

    public static final List<String> AUDIO_KEYS = Collections.unmodifiableList(Arrays.asList(
            "index", "codec_name", "codec_long_name", "profile", "codec_type",
            "codec_tag_string", "codec_tag",
            "sample_fmt", "sample_rate", "channels", "channel_layout", "bits_per_sample",
            "initial_padding", "id", "r_frame_rate", "avg_frame_rate", "time_base",
            "start_pts", "start_time", "duration_ts", "duration",
            "bit_rate", "nb_frames", "extradata_size"));

    public static final List<String> DATA_KEYS = Collections.unmodifiableList(Arrays.asList(
            "index", "codec_name", "codec_long_name", "codec_type",
            "codec_tag_string", "codec_tag", "id",
            "time_base", "start_pts", "start_time", "duration_ts", "duration",
            "bit_rate", "nb_frames", "extradata_size"));

    public static final List<String> DISPOSITION_KEYS = Collections.unmodifiableList(Arrays.asList(
            "default", "dub", "original", "comment", "lyrics", "karaoke", "forced",
            "hearing_impaired", "visual_impaired", "clean_effects", "attached_pic",
            "timed_thumbnails", "captions", "descriptions", "metadata", "dependent", "still_image"));

    public static final List<String> CHAPTER_KEYS = Collections.unmodifiableList(Arrays.asList(
            "id", "time_base", "start", "start_time", "end", "end_time"));

    private ProbeParser() {
    }

    public static final class ParseException extends RuntimeException {
        public ParseException(String message) {
            super(message);
        }
    }

    public static ProbeResult parse(String raw) {
        JSONObject root;
        try {
            root = new JSONObject(raw);
        } catch (JSONException e) {
            throw new ParseException("response is not JSON");
        }
        JSONObject response = root.optJSONObject("response");
        JSONObject metadata = response == null ? null : response.optJSONObject("metadata");
        if (metadata == null) {
            throw new ParseException("no metadata in the response");
        }
        JSONObject format = metadata.optJSONObject("format");
        JSONArray streamsJson = metadata.optJSONArray("streams");
        JSONArray chaptersJson = metadata.optJSONArray("chapters");
        if (streamsJson == null) {
            streamsJson = new JSONArray();
        }
        if (chaptersJson == null) {
            chaptersJson = new JSONArray();
        }

        List<FieldRow> container = rowsFor(format, CONTAINER_KEYS, false);

        int video = 0;
        int audio = 0;
        int data = 0;
        List<StreamSection> streams = new ArrayList<>();
        for (int i = 0; i < streamsJson.length(); i++) {
            JSONObject stream = streamsJson.optJSONObject(i);
            if (stream == null) {
                continue;
            }
            String type = strOf(stream, "codec_type");
            type = type == null ? null : type.toLowerCase(Locale.US);
            if ("video".equals(type)) {
                video++;
                streams.add(new StreamSection(StreamKind.VIDEO, video, rowsFor(stream, VIDEO_KEYS, true)));
            } else if ("audio".equals(type)) {
                audio++;
                streams.add(new StreamSection(StreamKind.AUDIO, audio, rowsFor(stream, AUDIO_KEYS, true)));
            } else {
                data++;
                streams.add(new StreamSection(StreamKind.DATA, data, rowsFor(stream, DATA_KEYS, true)));
            }
        }

        List<Chapter> chapters = new ArrayList<>();
        for (int i = 0; i < chaptersJson.length(); i++) {
            JSONObject chapter = chaptersJson.optJSONObject(i);
            if (chapter == null) {
                continue;
            }
            chapters.add(new Chapter(rowsFor(chapter, CHAPTER_KEYS, false)));
        }

        return new ProbeResult(summaryOf(format, streamsJson), container, streams, chapters, raw);
    }

    private static List<FieldRow> rowsFor(JSONObject object, List<String> keys, boolean nestedDisposition) {
        if (object == null) {
            List<FieldRow> empty = new ArrayList<>(keys.size());
            for (String key : keys) {
                empty.add(new FieldRow(key, null));
            }
            return empty;
        }
        List<FieldRow> rows = new ArrayList<>();
        for (String key : keys) {
            rows.add(new FieldRow(key, strOf(object, key)));
        }

        if (nestedDisposition) {
            JSONObject disposition = object.optJSONObject("disposition");
            for (String key : DISPOSITION_KEYS) {
                rows.add(new FieldRow("disposition." + key, disposition == null ? null : strOf(disposition, key)));
            }
        }

        JSONObject tags = object.optJSONObject("tags");
        Set<String> tagKeys = sortedKeys(tags);
        if (tagKeys.isEmpty()) {
            rows.add(new FieldRow("tags", null));
        } else {
            for (String key : tagKeys) {
                rows.add(new FieldRow("tags." + key, tags == null ? null : strOf(tags, key)));
            }
        }

        Set<String> known = new HashSet<>(keys);
        known.add("disposition");
        known.add("tags");
        Set<String> extras = sortedKeys(object);
        extras.removeAll(known);
        for (String key : extras) {
            Object value = object.opt(key);
            if (value instanceof JSONObject) {
                Set<String> sub = sortedKeys((JSONObject) value);
                if (sub.isEmpty()) {
                    rows.add(new FieldRow(key, null));
                } else {
                    for (String subKey : sub) {
                        rows.add(new FieldRow(key + "." + subKey, strOf((JSONObject) value, subKey)));
                    }
                }
            } else {
                rows.add(new FieldRow(key, strOf(object, key)));
            }
        }
        return rows;
    }

    private static Set<String> sortedKeys(JSONObject object) {
        if (object == null) {
            return new TreeSet<>();
        }
        TreeSet<String> keys = new TreeSet<>();
        Iterator<String> iterator = object.keys();
        while (iterator.hasNext()) {
            keys.add(iterator.next());
        }
        return keys;
    }

    private static Summary summaryOf(JSONObject format, JSONArray streams) {
        List<VideoBrief> video = new ArrayList<>();
        List<AudioBrief> audio = new ArrayList<>();
        for (int i = 0; i < streams.length(); i++) {
            JSONObject stream = streams.optJSONObject(i);
            if (stream == null) {
                continue;
            }
            String type = strOf(stream, "codec_type");
            type = type == null ? null : type.toLowerCase(Locale.US);
            if ("video".equals(type)) {
                Double fps = fraction(strOf(stream, "avg_frame_rate"));
                if (fps == null) {
                    fps = fraction(strOf(stream, "r_frame_rate"));
                }
                video.add(new VideoBrief(
                        strOf(stream, "codec_name"),
                        intOf(stream, "width"),
                        intOf(stream, "height"),
                        fps));
            } else if ("audio".equals(type)) {
                audio.add(new AudioBrief(
                        strOf(stream, "codec_name"),
                        intOf(stream, "sample_rate"),
                        intOf(stream, "channels"),
                        strOf(stream, "channel_layout")));
            }
        }
        String longName = strOf(format, "format_long_name");
        String formatName = strOf(format, "format_name");
        Integer streamCount = intOf(format, "nb_streams");
        return new Summary(
                longName != null ? longName : formatName,
                formatName,
                dblOf(format, "duration"),
                longOf(format, "size"),
                longOf(format, "bit_rate"),
                streamCount != null ? streamCount : streams.length(),
                video,
                audio);
    }

    public static String strOf(JSONObject object, String key) {
        if (object == null || !object.has(key) || object.isNull(key)) {
            return null;
        }
        Object value = object.opt(key);
        if (value instanceof String) {
            String text = (String) value;
            return text.trim().isEmpty() ? null : text;
        }
        if (value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Number) {
            return numberToString((Number) value);
        }
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.trim().isEmpty() ? null : text;
    }

    private static String numberToString(Number number) {
        if (number instanceof Integer || number instanceof Long
                || number instanceof Short || number instanceof Byte) {
            return Long.toString(number.longValue());
        }
        double value = number.doubleValue();
        if (!Double.isNaN(value) && !Double.isInfinite(value)
                && value == Math.floor(value) && Math.abs(value) < 1e15) {
            return Long.toString((long) value);
        }
        return number.toString();
    }

    public static Integer intOf(JSONObject object, String key) {
        Double value = dblOf(object, key);
        return value == null ? null : (int) value.doubleValue();
    }

    public static Long longOf(JSONObject object, String key) {
        Double value = dblOf(object, key);
        return value == null ? null : (long) value.doubleValue();
    }

    public static Double dblOf(JSONObject object, String key) {
        String text = strOf(object, key);
        if (text == null) {
            return null;
        }
        try {
            return Double.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** "24000/1001" to 23.976, "25/1" to 25.0, "0/0" to null. */
    public static Double fraction(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String[] parts = raw.split("/");
        if (parts.length == 2) {
            try {
                double numerator = Double.parseDouble(parts[0]);
                double denominator = Double.parseDouble(parts[1]);
                if (denominator == 0.0 || numerator == 0.0) {
                    return null;
                }
                return numerator / denominator;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        try {
            double value = Double.parseDouble(raw);
            return value > 0.0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
