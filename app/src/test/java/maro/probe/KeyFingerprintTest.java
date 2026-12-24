package maro.probe;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Writes the length and SHA-256 of the baked-in Shotstack key, and nothing else, so a build can be
 * checked without the key value ever leaving the build. It asserts nothing: a build without a key
 * is still a valid build, it just cannot probe.
 */
public final class KeyFingerprintTest {

    @Test
    public void writeKeyFingerprint() throws Exception {
        String key = BuildConfig.SHOTSTACK_KEY == null ? "" : BuildConfig.SHOTSTACK_KEY.trim();
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            hex.append(String.format("%02x", b));
        }
        String line = "variant=" + BuildConfig.BUILD_TYPE
                + " versionName=" + BuildConfig.VERSION_NAME
                + " versionCode=" + BuildConfig.VERSION_CODE
                + " keyLength=" + key.length()
                + " keySha256=" + hex
                + System.lineSeparator();
        try (FileOutputStream out = new FileOutputStream(new File("build/key-fingerprint.txt"))) {
            out.write(line.getBytes(StandardCharsets.UTF_8));
        }
    }
}
