package com.samherbst.weighttracker.security;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Hashes and verifies passwords with salted PBKDF2-HMAC-SHA256.
 *
 * <p>Why this design: the original app stored passwords in plain text, so anyone who
 * could read the SQLite file could read every password. A slow, salted hash means the
 * database never holds the password itself, and a random salt per user means two users
 * with the same password get different hashes, which defeats precomputed lookup tables.
 *
 * <p>Each stored value records its own algorithm, iteration count, and salt:
 * {@code pbkdf2_sha256$<iterations>$<base64 salt>$<base64 hash>}. Storing the iteration
 * count lets the app raise the work factor later without breaking existing accounts.
 *
 * <p>This class has no Android dependencies, so it is covered by plain JVM unit tests.
 */
public final class PasswordHasher {

    /** Prefix that identifies the format of a stored hash. */
    static final String ALGORITHM_ID = "pbkdf2_sha256";

    /**
     * Default work factor. OWASP's Password Storage Cheat Sheet recommends 600,000
     * iterations for PBKDF2-HMAC-SHA256. Hashing runs on a background thread, so the
     * cost does not freeze the UI.
     */
    public static final int DEFAULT_ITERATIONS = 600_000;

    private static final String JCA_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int SALT_BYTES = 16;   // 128-bit salt
    private static final int HASH_BITS = 256;   // matches SHA-256 output size

    private final int iterations;
    private final SecureRandom random;

    /** Production constructor: OWASP-recommended iteration count. */
    public PasswordHasher() {
        this(DEFAULT_ITERATIONS, new SecureRandom());
    }

    /**
     * Lets tests use a lower iteration count so the suite stays fast. The stored format
     * still records the count, so verification works for any value.
     */
    public PasswordHasher(int iterations, SecureRandom random) {
        if (iterations < 1) {
            throw new IllegalArgumentException("iterations must be positive");
        }
        this.iterations = iterations;
        this.random = random;
    }

    /** Returns a new salted hash of {@code password} in the stored-string format. */
    public String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("password must not be null");
        }
        byte[] salt = new byte[SALT_BYTES];
        random.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt, iterations);
        Base64.Encoder encoder = Base64.getEncoder();
        return ALGORITHM_ID + "$" + iterations + "$"
                + encoder.encodeToString(salt) + "$" + encoder.encodeToString(hash);
    }

    /**
     * Returns true if {@code password} matches {@code storedHash}. Returns false (never
     * throws) for null input or a malformed stored value, so a corrupt row cannot crash
     * the login screen or be treated as a match.
     */
    public boolean verify(String password, String storedHash) {
        if (password == null || storedHash == null) {
            return false;
        }
        String[] parts = storedHash.split("\\$");
        if (parts.length != 4 || !ALGORITHM_ID.equals(parts[0])) {
            return false;
        }
        try {
            int storedIterations = Integer.parseInt(parts[1]);
            if (storedIterations < 1) {
                return false;
            }
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[2]);
            byte[] expected = decoder.decode(parts[3]);
            byte[] actual = pbkdf2(password.toCharArray(), salt, storedIterations);
            return constantTimeEquals(expected, actual);
        } catch (IllegalArgumentException e) {
            // Bad number or bad Base64 in the stored value.
            return false;
        }
    }

    /**
     * Compares two arrays in time that depends only on their length, not on where the
     * first difference is. A normal early-exit comparison leaks, through timing, how many
     * leading bytes of a guess were correct.
     */
    static boolean constantTimeEquals(byte[] a, byte[] b) {
        if (a == null || b == null || a.length != b.length) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length; i++) {
            diff |= a[i] ^ b[i];
        }
        return diff == 0;
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(JCA_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            // PBKDF2WithHmacSHA256 is guaranteed on API 26+ (the app's minSdk).
            throw new IllegalStateException("PBKDF2 is unavailable on this device", e);
        } finally {
            spec.clearPassword();
            Arrays.fill(password, '\0');
        }
    }
}
