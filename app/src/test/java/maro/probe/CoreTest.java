package maro.probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import maro.probe.core.Humanize;
import maro.probe.core.Models;
import maro.probe.core.ProbeApi;
import maro.probe.core.ProbeParser;
import maro.probe.core.UrlRules;

/** The JVM tests that guard the data path: parsing, humanising, link rules and the API's answers. */
public class CoreTest {

    private static String resource(String name) {
        try (InputStream stream = CoreTest.class.getClassLoader().getResourceAsStream(name)) {
            if (stream == null) {
                throw new IllegalStateException("missing test resource " + name);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Models.FieldRow field(List<Models.FieldRow> rows, String key) {
        for (Models.FieldRow row : rows) {
            if (key.equals(row.key)) {
                return row;
            }
        }
        return null;
    }

    /** The settings screen prints BuildConfig.VERSION_NAME; this keeps it equal to the build file. */
    @Test
    public void theVersionMatchesTheBuildFile() {
        String gradle = null;
        for (java.io.File candidate : new java.io.File[]{
                new java.io.File("build.gradle.kts"),
                new java.io.File("app/build.gradle.kts")}) {
            if (candidate.exists()) {
                try {
                    gradle = new String(java.nio.file.Files.readAllBytes(candidate.toPath()),
                            StandardCharsets.UTF_8);
                } catch (Exception e) {
                    gradle = null;
                }
                if (gradle != null) {
                    break;
                }
            }
        }
        assertTrue("build.gradle.kts not found", gradle != null);
        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile("versionName\\s*=\\s*\"([^\"]+)\"").matcher(gradle);
        assertTrue("no versionName in build.gradle.kts", matcher.find());
        assertEquals(matcher.group(1), maro.probe.BuildConfig.VERSION_NAME);
    }

    // ---------------------------------------------------------------- parser

    @Test
    public void readsTheContainerFromARealResponse() {
        Models.ProbeResult result = ProbeParser.parse(resource("probe_sample.json"));
        assertEquals("mov,mp4,m4a,3gp,3g2,mj2", result.summary.containerFormat);
        assertEquals("QuickTime / MOV", result.summary.containerName);
        assertEquals(5.758549, result.summary.durationSec, 0.000001);
        assertEquals(Long.valueOf(2848208L), result.summary.sizeBytes);
        assertEquals(Long.valueOf(3956841L), result.summary.bitRateBps);
        assertEquals(Integer.valueOf(2), result.summary.streamCount);
    }

    @Test
    public void keepsNumbersAsTextWithoutADecimalTail() {
        Models.ProbeResult result = ProbeParser.parse(resource("probe_sample.json"));
        Models.StreamSection video = result.streams.get(0);
        assertEquals("1920", field(video.fields, "width").value);
        assertEquals("1080", field(video.fields, "height").value);
    }

    @Test
    public void splitsStreamsByKindAndNumbersThem() {
        Models.ProbeResult result = ProbeParser.parse(resource("probe_sample.json"));
        assertEquals(2, result.streams.size());
        assertEquals(Models.StreamKind.VIDEO, result.streams.get(0).kind);
        assertEquals(1, result.streams.get(0).ordinal);
        assertEquals(Models.StreamKind.AUDIO, result.streams.get(1).kind);
        assertEquals("h264", result.summary.video.get(0).codec);
        assertEquals(30.0, result.summary.video.get(0).fps, 0.001);
        assertEquals(Integer.valueOf(44100), result.summary.audio.get(0).sampleRate);
    }

    @Test
    public void listsEveryKnownFieldEvenWhenTheApiLeftItOut() {
        String json = "{\"success\":true,\"message\":\"ok\",\"response\":{\"metadata\":{"
                + "\"format\":{\"format_name\":\"mp4\",\"duration\":\"3.0\"},"
                + "\"streams\":[{\"index\":0,\"codec_type\":\"video\",\"codec_name\":\"h264\",\"width\":640}],"
                + "\"chapters\":[]}}}";
        Models.ProbeResult result = ProbeParser.parse(json);
        assertEquals("mp4", field(result.container, "format_name").value);
        assertNull(field(result.container, "bit_rate").value);
        Models.StreamSection video = result.streams.get(0);
        assertNull(field(video.fields, "profile").value);
        assertEquals("640", field(video.fields, "width").value);
        int dispositions = 0;
        for (Models.FieldRow row : video.fields) {
            if (row.key.startsWith("disposition.")) {
                dispositions++;
            }
        }
        assertEquals(17, dispositions);
        assertNull(field(video.fields, "disposition.default").value);
        assertNull(field(video.fields, "tags").value);
    }

    @Test
    public void keepsFieldsTheApiAddsLater() {
        String json = "{\"success\":true,\"response\":{\"metadata\":{"
                + "\"format\":{\"format_name\":\"mp4\",\"brand_new\":\"42\"},"
                + "\"streams\":[{\"codec_type\":\"video\",\"codec_name\":\"h264\",\"future_field\":\"yes\"}],"
                + "\"chapters\":[{\"id\":0,\"start_time\":\"0.000000\",\"tags\":{\"title\":\"Opening\"}}]}}}";
        Models.ProbeResult result = ProbeParser.parse(json);
        assertEquals("42", field(result.container, "brand_new").value);
        assertEquals("yes", field(result.streams.get(0).fields, "future_field").value);
        assertEquals(1, result.chapters.size());
        assertEquals("Opening", field(result.chapters.get(0).fields, "tags.title").value);
        assertEquals("0.000000", field(result.chapters.get(0).fields, "start_time").value);
    }

    @Test
    public void readsNestedTagsAndDisposition() {
        Models.ProbeResult result = ProbeParser.parse(resource("probe_sample.json"));
        Models.StreamSection video = result.streams.get(0);
        assertEquals("1", field(video.fields, "disposition.default").value);
        assertEquals("isom", field(result.container, "tags.major_brand").value);
    }

    @Test
    public void reportsAFileWithoutStreams() {
        String json = "{\"success\":true,\"response\":{\"metadata\":{\"format\":{\"format_name\":\"mp3\"},"
                + "\"streams\":[],\"chapters\":[]}}}";
        Models.ProbeResult result = ProbeParser.parse(json);
        assertTrue(result.streams.isEmpty());
        assertTrue(result.chapters.isEmpty());
        assertEquals(Integer.valueOf(0), result.summary.streamCount);
        assertEquals("mp3", result.summary.containerFormat);
    }

    // -------------------------------------------------------------- humanise

    @Test
    public void durationUnderAnHour() {
        assertEquals("0:05.76", Humanize.duration(5.758549));
        assertEquals("1:00.00", Humanize.duration(60.0));
        assertEquals("12:34.50", Humanize.duration(754.5));
    }

    @Test
    public void durationOverAnHour() {
        assertEquals("1:02:03", Humanize.duration(3723.0));
    }

    @Test
    public void sizes() {
        assertEquals("2.7 MB", Humanize.size(2848208L));
        assertEquals("512 B", Humanize.size(512L));
        assertEquals("1.0 GB", Humanize.size(1073741824L));
    }

    @Test
    public void bitRates() {
        assertEquals("3.96 Mbps", Humanize.bitRate(3956841L));
        assertEquals("128 kbps", Humanize.bitRate(128000L));
    }

    @Test
    public void frameRates() {
        assertEquals("23.976 fps", Humanize.fps(24000.0 / 1001.0));
        assertEquals("25 fps", Humanize.fps(25.0));
    }

    @Test
    public void audioFigures() {
        assertEquals("44.1 kHz", Humanize.sampleRate(44100));
        assertEquals("48 kHz", Humanize.sampleRate(48000));
        assertEquals("2 · stereo", Humanize.channels(2, "stereo"));
        assertEquals("1 · mono", Humanize.channels(1, "mono"));
    }

    @Test
    public void missingValuesStayMissing() {
        assertNull(Humanize.duration(null));
        assertNull(Humanize.size(null));
        assertNull(Humanize.bitRate(0L));
        assertNull(Humanize.fps(0.0));
        assertNull(Humanize.resolution(null, 10));
    }

    // ------------------------------------------------------------------ links

    @Test
    public void acceptsAPublicFileLink() {
        assertEquals(UrlRules.Kind.OK, UrlRules.check("https://download.samplelib.com/mp4/sample-5s.mp4").kind);
    }

    @Test
    public void rejectsAnEmptyLink() {
        assertEquals(UrlRules.Kind.EMPTY, UrlRules.check("   ").kind);
    }

    @Test
    public void rejectsSomethingThatIsNotALink() {
        assertEquals(UrlRules.Kind.INVALID, UrlRules.check("hello world").kind);
        assertEquals(UrlRules.Kind.INVALID, UrlRules.check("ftp://example.com/a.mp4").kind);
        assertEquals(UrlRules.Kind.INVALID, UrlRules.check("https://localhost/a.mp4").kind);
    }

    @Test
    public void spotsAPlayerPage() {
        UrlRules.Check youtube = UrlRules.check("https://www.youtube.com/watch?v=abc123");
        assertEquals(UrlRules.Kind.PAGE, youtube.kind);
        assertEquals("www.youtube.com", youtube.host);
        assertEquals(UrlRules.Kind.PAGE, UrlRules.check("https://youtu.be/abc123").kind);
        assertEquals(UrlRules.Kind.PAGE, UrlRules.check("https://vimeo.com/123456").kind);
        assertEquals(UrlRules.Kind.PAGE, UrlRules.check("https://www.instagram.com/reel/xyz").kind);
    }

    @Test
    public void doesNotTreatALookalikeDomainAsYouTube() {
        assertEquals(UrlRules.Kind.OK, UrlRules.check("https://notyoutube.com/a.mp4").kind);
        assertEquals(UrlRules.Kind.OK, UrlRules.check("https://youtube.com.evil.example/a.mp4").kind);
    }

    @Test
    public void encodesTheWholeLink() {
        assertEquals("https%3A%2F%2Fexample.com%2Fa%20b.mp4%3Fx%3D1%26y%3D2",
                UrlRules.encode("https://example.com/a b.mp4?x=1&y=2"));
    }

    @Test
    public void buildsTheDocumentedEndpoint() {
        assertEquals("https://api.shotstack.io/edit/v1/probe/https%3A%2F%2Fexample.com%2Fa.mp4",
                UrlRules.endpoint("https://example.com/a.mp4"));
    }

    // -------------------------------------------------------------------- api

    private static Models.ProbeError errorFor(int code, String body) {
        ProbeApi.Outcome outcome = ProbeApi.interpret(code, body);
        assertTrue("expected a failure for " + code, !outcome.isSuccess());
        return outcome.error;
    }

    @Test
    public void readsAProbeResult() {
        ProbeApi.Outcome outcome = ProbeApi.interpret(200, resource("probe_sample.json"));
        assertTrue(outcome.isSuccess());
        assertEquals(2, outcome.result.streams.size());
    }

    @Test
    public void keepsTheApisOwnSentenceForAFileItCannotOpen() {
        String body = "{\"success\":true,\"message\":\"bad request\",\"response\":"
                + "\"Media file could not be found or was invalid.\"}";
        Models.ProbeError error = errorFor(400, body);
        assertEquals(Models.ErrorKind.Unreadable, error.kind);
        assertEquals("Media file could not be found or was invalid.", error.detail);
    }

    @Test
    public void readsTheErrorsArrayForARejectedKey() {
        String body = "{\"errors\":[{\"status\":\"401\",\"title\":\"Unauthorized\","
                + "\"detail\":\"Missing API key.\"}]}";
        Models.ProbeError error = errorFor(401, body);
        assertEquals(Models.ErrorKind.Unauthorized, error.kind);
        assertEquals("Missing API key.", error.detail);
    }

    @Test
    public void eachStatusHasItsOwnKind() {
        assertEquals(Models.ErrorKind.Unauthorized, errorFor(401, "").kind);
        assertEquals(Models.ErrorKind.Forbidden, errorFor(403, "").kind);
        assertEquals(Models.ErrorKind.NotFound, errorFor(404, "").kind);
        assertEquals(Models.ErrorKind.RateLimited, errorFor(429, "").kind);
        assertEquals(Models.ErrorKind.Server, errorFor(500, "").kind);
        assertEquals(Models.ErrorKind.Server, errorFor(503, "").kind);
        assertEquals(Models.ErrorKind.Unexpected, errorFor(418, "").kind);
    }

    @Test
    public void aBodyThatIsNotJsonIsNotFatal() {
        Models.ProbeError error = errorFor(400, "<html>bad gateway</html>");
        assertEquals(Models.ErrorKind.Unreadable, error.kind);
        assertNull(error.detail);
    }

    @Test
    public void aBrokenProbeResultIsUnexpectedNotACrash() {
        assertEquals(Models.ErrorKind.Unexpected,
                errorFor(200, "{\"success\":true,\"response\":\"something else\"}").kind);
    }
}
