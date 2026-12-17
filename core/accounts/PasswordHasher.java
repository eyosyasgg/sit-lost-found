package core.accounts;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Hashes and verifies passwords with PBKDF2-HMAC-SHA256 using only the Java
 * standard library.
 *
 * <p>A stored hash has the form
 * {@code v1$<iterations>$<base64 salt>$<base64 derived key>}, so the version,
 * iteration count and salt travel with the hash and the parameters can change
 * in the future without breaking existing accounts.</p>
 *
 * <p>This class never modifies or clears the caller's password array; the
 * caller owns it and should wipe it when finished.</p>
 */
public final class PasswordHasher {

    /** Format version written at the start of every hash. */
    private static final String VERSION = "v1";

    /** Separator between the parts of a stored hash. */
    private static final String SEPARATOR = "$";

    /** PBKDF2 algorithm name. */
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";

    /** Iteration count used for new hashes. */
    private static final int ITERATIONS = 600_000;

    /** Lowest iteration count accepted when verifying. */
    private static final int MIN_ITERATIONS = 100_000;

    /** Highest iteration count accepted when verifying (prevents abuse of crafted hashes). */
    private static final int MAX_ITERATIONS = 2_000_000;

    /** Salt length in bytes. */
    private static final int SALT_BYTES = 16;

    /** Derived key length in bytes. */
    private static final int KEY_BYTES = 32;

    /** Source of random salts. */
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
        // Utility class: no instances.
    }

    /**
     * Hashes a password with a new random salt.
     *
     * @param password the password characters (not modified)
     * @return the versioned hash string to store
     * @throws IllegalArgumentException if {@code password} is null or empty
     * @throws IllegalStateException    if PBKDF2 is unavailable on this JVM
     */
    public static String hash(char[] password) {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Password is required.");
        }
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        try {
            byte[] key = derive(password, salt, ITERATIONS, KEY_BYTES);
            Base64.Encoder encoder = Base64.getEncoder();
            return VERSION + SEPARATOR + ITERATIONS
                    + SEPARATOR + encoder.encodeToString(salt)
                    + SEPARATOR + encoder.encodeToString(key);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is unavailable.", e);
        }
    }

    /**
     * Checks a password against a stored hash. Any problem, including a
     * null or malformed stored hash, simply returns {@code false}.
     *
     * @param password   the password characters to check (not modified)
     * @param storedHash the hash produced by {@link #hash(char[])}
     * @return {@code true} only if the password matches
     */
    public static boolean verify(char[] password, String storedHash) {
        if (password == null || storedHash == null) {
            return false;
        }
        try {
            String[] parts = storedHash.split("\\" + SEPARATOR, -1);
            if (parts.length != 4 || !VERSION.equals(parts[0])) {
                return false;
            }
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
                return false;
            }
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[2]);
            byte[] expected = decoder.decode(parts[3]);
            if (salt.length != SALT_BYTES || expected.length != KEY_BYTES) {
                return false;
            }
            byte[] actual = derive(password, salt, iterations, expected.length);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            return false;
        }
    }

    /**
     * Derives a key with PBKDF2, always clearing the temporary key spec.
     *
     * @param password   the password characters
     * @param salt       the salt bytes
     * @param iterations the iteration count
     * @param keyBytes   the derived key length in bytes
     * @return the derived key
     * @throws GeneralSecurityException if the algorithm or spec is invalid
     */
    private static byte[] derive(char[] password, byte[] salt, int iterations, int keyBytes)
            throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyBytes * 8);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
