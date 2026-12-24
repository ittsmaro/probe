package maro.probe.core;

import java.util.List;

/** The result screen as data: tiles, the track timeline and the numbered sections. */
public final class Report {

    private Report() {
    }

    /** One row of the report: a label, a value, and the raw API field behind it when there is one. */
    public static final class Row {
        public final String label;
        public final String value;
        public final String rawKey;

        public Row(String label, String value, String rawKey) {
            this.label = label;
            this.value = value;
            this.rawKey = rawKey;
        }
    }

    /** A numbered block: the rows shown first, and the rest behind the "all fields" disclosure. */
    public static final class Section {
        public final String id;
        public final int number;
        public final String title;
        public final String note;
        public final List<Row> curated;
        public final List<Row> extra;

        public Section(String id, int number, String title, String note, List<Row> curated, List<Row> extra) {
            this.id = id;
            this.number = number;
            this.title = title;
            this.note = note;
            this.curated = curated;
            this.extra = extra;
        }
    }

    public static final class TrackBar {
        public final String label;
        public final String codec;
        public final double endSec;
        public final boolean isVideo;

        public TrackBar(String label, String codec, double endSec, boolean isVideo) {
            this.label = label;
            this.codec = codec;
            this.endSec = endSec;
            this.isVideo = isVideo;
        }
    }

    public static final class Tile {
        public final String label;
        public final String value;
        public final String unit;
        public final String detail;

        public Tile(String label, String value, String unit, String detail) {
            this.label = label;
            this.value = value;
            this.unit = unit;
            this.detail = detail;
        }
    }

    public static final class Page {
        public final String fileName;
        public final String link;
        public final List<Tile> tiles;
        public final List<TrackBar> tracks;
        public final String trackNote;
        public final double totalSec;
        public final List<Section> sections;
        public final String rawJson;
        public final boolean hasAudio;

        public Page(
                String fileName,
                String link,
                List<Tile> tiles,
                List<TrackBar> tracks,
                String trackNote,
                double totalSec,
                List<Section> sections,
                String rawJson,
                boolean hasAudio) {
            this.fileName = fileName;
            this.link = link;
            this.tiles = tiles;
            this.tracks = tracks;
            this.trackNote = trackNote;
            this.totalSec = totalSec;
            this.sections = sections;
            this.rawJson = rawJson;
            this.hasAudio = hasAudio;
        }
    }
}
