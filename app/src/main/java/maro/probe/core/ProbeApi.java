package maro.probe.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import maro.probe.core.Models.ErrorKind;
import maro.probe.core.Models.ProbeError;
import maro.probe.core.Models.ProbeResult;

import org.json.JSONArray;
import org.json.JSONObject;

/** Blocking on purpose: the caller runs it on a worker thread, so the app needs no coroutines. */
public final class ProbeApi {

    /** What a probe call produced: a result or a typed failure. */
    public static final class Outcome {
        public final ProbeResult result;
        public final ProbeError error;

        private Outcome(ProbeResult result, ProbeError error) {
            this.result = result;
            this.error = error;
        }

        public static Outcome success(ProbeResult result) {
            return new Outcome(result, null);
        }

        public static Outcome failure(ProbeError error) {
            return new Outcome(null, error);
        }

        public boolean isSuccess() {
            return result != null;
        }
    }

    public Outcome probe(String link, String key) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(UrlRules.endpoint(link)).openConnection();
            connection.setRequestMethod("GET");
            connection.setRequestProperty("x-api-key", key);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Accept-Encoding", "identity");
            connection.setConnectTimeout(20_000);
            connection.setReadTimeout(90_000);
            connection.setUseCaches(false);
            int code = connection.getResponseCode();
            return interpret(code, readBody(connection, code));
        } catch (SocketTimeoutException e) {
            return Outcome.failure(new ProbeError(ErrorKind.Timeout));
        } catch (IOException e) {
            return Outcome.failure(new ProbeError(ErrorKind.Network, e.getMessage()));
        } catch (RuntimeException e) {
            return Outcome.failure(new ProbeError(ErrorKind.Unexpected, e.getMessage()));
        } finally {
            if (connection != null) {
                try {
                    connection.disconnect();
                } catch (RuntimeException ignored) {
                    // Nothing useful to do while closing.
                }
            }
        }
    }

    /** Turns a status code and body into the app's own outcome. Pure, so every branch is tested. */
    public static Outcome interpret(int code, String body) {
        if (code >= 200 && code <= 299) {
            try {
                return Outcome.success(ProbeParser.parse(body));
            } catch (RuntimeException e) {
                return Outcome.failure(new ProbeError(ErrorKind.Unexpected, e.getMessage(), code));
            }
        }
        String message = messageFrom(body);
        switch (code) {
            case 400:
                return Outcome.failure(new ProbeError(ErrorKind.Unreadable, message, code));
            case 401:
                return Outcome.failure(new ProbeError(ErrorKind.Unauthorized, message, code));
            case 403:
                return Outcome.failure(new ProbeError(ErrorKind.Forbidden, message, code));
            case 404:
                return Outcome.failure(new ProbeError(ErrorKind.NotFound, message, code));
            case 429:
                return Outcome.failure(new ProbeError(ErrorKind.RateLimited, message, code));
            default:
                if (code >= 500 && code <= 599) {
                    return Outcome.failure(new ProbeError(ErrorKind.Server, message, code));
                }
                return Outcome.failure(new ProbeError(ErrorKind.Unexpected, message, code));
        }
    }

    /** The API puts its own sentence in "response" (a string) or in errors[0].detail. */
    public static String messageFrom(String body) {
        if (body == null || body.trim().isEmpty()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(body);
            Object response = root.opt("response");
            if (response instanceof String && !((String) response).trim().isEmpty()) {
                return (String) response;
            }
            JSONArray errors = root.optJSONArray("errors");
            if (errors != null && errors.length() > 0) {
                JSONObject first = errors.optJSONObject(0);
                if (first != null) {
                    String detail = first.optString("detail", "");
                    if (!detail.trim().isEmpty()) {
                        return detail;
                    }
                    String title = first.optString("title", "");
                    if (!title.trim().isEmpty()) {
                        return title;
                    }
                }
            }
            String message = root.optString("message", "");
            if (!message.trim().isEmpty() && !"ok".equals(message)) {
                return message;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String readBody(HttpURLConnection connection, int code) {
        InputStream stream;
        try {
            stream = (code >= 200 && code <= 299) ? connection.getInputStream() : connection.getErrorStream();
        } catch (IOException e) {
            stream = null;
        }
        if (stream == null) {
            return "";
        }
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                body.append(buffer, 0, read);
            }
        } catch (IOException e) {
            return body.toString();
        }
        return body.toString();
    }
}
