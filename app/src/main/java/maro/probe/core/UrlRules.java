package maro.probe.core;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Rules for the link the user pastes.
 *
 * <p>Shotstack reads the file behind a link, it never opens a page, so links that point at a player
 * are reported as a page rather than sent off and failed.
 */
public final class UrlRules {

    /** Hosts that serve a player page rather than the video file itself. */
    private static final List<String> PAGE_HOSTS = Arrays.asList(
            "youtube.com", "youtu.be", "youtube-nocookie.com",
            "vimeo.com", "dailymotion.com", "twitch.tv",
            "facebook.com", "fb.watch", "instagram.com", "tiktok.com",
            "twitter.com", "x.com",
            "drive.google.com", "docs.google.com", "dropbox.com", "1drv.ms", "onedrive.live.com");

    private UrlRules() {
    }

    public enum Kind { OK, EMPTY, INVALID, PAGE }

    public static final class Check {
        public final Kind kind;
        public final String url;
        public final String host;

        private Check(Kind kind, String url, String host) {
            this.kind = kind;
            this.url = url;
            this.host = host;
        }

        public boolean isOk() {
            return kind == Kind.OK;
        }
    }

    public static Check check(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) {
            return new Check(Kind.EMPTY, text, null);
        }
        URI uri;
        try {
            uri = new URI(text);
        } catch (Exception e) {
            return new Check(Kind.INVALID, text, null);
        }
        String scheme = uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.US);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            return new Check(Kind.INVALID, text, null);
        }
        String host = uri.getHost() == null ? null : uri.getHost().toLowerCase(Locale.US);
        if (host == null || host.isEmpty() || !host.contains(".")) {
            return new Check(Kind.INVALID, text, null);
        }
        for (String page : PAGE_HOSTS) {
            if (host.equals(page) || host.endsWith("." + page)) {
                return new Check(Kind.PAGE, text, host);
            }
        }
        return new Check(Kind.OK, text, host);
    }

    /** Percent-encodes the whole link; the API path takes it encoded and a raw link returns 404. */
    public static String encode(String raw) {
        try {
            return URLEncoder.encode(raw, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return raw;
        }
    }

    public static String endpoint(String raw) {
        return "https://api.shotstack.io/edit/v1/probe/" + encode(raw);
    }
}
