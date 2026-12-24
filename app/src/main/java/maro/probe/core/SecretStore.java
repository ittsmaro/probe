package maro.probe.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * The user's own key, encrypted with a key held by the Android keystore. The plain key never
 * touches disk and is never logged.
 */
public final class SecretStore {

    private static final String FILE = "probe_secrets";
    private static final String SLOT = "user_key";
    private static final String ALIAS = "probe_user_key_v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private SecretStore() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean has(Context context) {
        return prefs(context).contains(SLOT);
    }

    public static boolean save(Context context, String secret) {
        if (secret == null || secret.trim().isEmpty()) {
            return false;
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey());
            byte[] encrypted = cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8));
            byte[] iv = cipher.getIV();
            byte[] packed = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, packed, 0, iv.length);
            System.arraycopy(encrypted, 0, packed, iv.length, encrypted.length);
            prefs(context).edit()
                    .putString(SLOT, Base64.encodeToString(packed, Base64.NO_WRAP))
                    .apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String load(Context context) {
        String packed = prefs(context).getString(SLOT, null);
        if (packed == null) {
            return null;
        }
        try {
            byte[] bytes = Base64.decode(packed, Base64.NO_WRAP);
            if (bytes.length <= IV_BYTES) {
                return null;
            }
            byte[] iv = new byte[IV_BYTES];
            System.arraycopy(bytes, 0, iv, 0, IV_BYTES);
            byte[] body = new byte[bytes.length - IV_BYTES];
            System.arraycopy(bytes, IV_BYTES, body, 0, body.length);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(TAG_BITS, iv));
            String value = new String(cipher.doFinal(body), StandardCharsets.UTF_8);
            return value.trim().isEmpty() ? null : value;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void clear(Context context) {
        prefs(context).edit().remove(SLOT).apply();
        try {
            keyStore().deleteEntry(ALIAS);
        } catch (Throwable ignored) {
            // Nothing to remove.
        }
    }

    private static KeyStore keyStore() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        return store;
    }

    private static SecretKey secretKey() throws Exception {
        KeyStore store = keyStore();
        KeyStore.Entry entry = store.getEntry(ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        generator.init(spec);
        return generator.generateKey();
    }
}
