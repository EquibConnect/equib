package com.equbconnect.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Hashes and verifies passwords using PBKDF2WithHmacSHA256 with a random salt.
 *
 * Security Concept:
 * - Never store plain-text passwords.
 * - Every account gets a unique 16-byte random salt so identical passwords
 *   produce completely different stored hashes.
 * - Verification uses MessageDigest.isEqual() for constant-time comparison.
 */
public final class PasswordHasher {

    public static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    public static final int DEFAULT_ITERATIONS = 65536;
    private static final int SALT_LENGTH_BYTES = 16;
    private static final int KEY_LENGTH_BITS = 256;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PasswordHasher() {
        // Utility class — prevent instantiation.
    }

    /**
     * Generates a fresh random salt encoded as Base64.
     */
    public static String generateSalt() {
        byte[] salt = new byte[SALT_LENGTH_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /**
     * Computes a Base64-encoded PBKDF2WithHmacSHA256 hash for the supplied password and salt.
     */
    public static String hashPassword(String plainPassword, String base64Salt, int iterations) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("Password cannot be empty.");
        }
        byte[] salt = Base64.getDecoder().decode(base64Salt);
        PBEKeySpec spec = new PBEKeySpec(plainPassword.toCharArray(), salt, iterations, KEY_LENGTH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            byte[] hash = factory.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("Password hashing failed: " + ex.getMessage(), ex);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * Verifies a candidate plain-text password against the stored Base64 hash and salt.
     */
    public static boolean verifyPassword(String candidatePassword, String storedBase64Hash,
                                         String storedBase64Salt, int iterations) {
        if (candidatePassword == null || storedBase64Hash == null || storedBase64Salt == null) {
            return false;
        }
        String computedHash = hashPassword(candidatePassword, storedBase64Salt, iterations);
        byte[] expectedBytes = Base64.getDecoder().decode(storedBase64Hash);
        byte[] computedBytes = Base64.getDecoder().decode(computedHash);
        return MessageDigest.isEqual(expectedBytes, computedBytes);
    }

    /**
     * Simple container returned when creating a new hashed password credential.
     */
    public static final class HashedCredential {
        public final String hash;
        public final String salt;
        public final int iterations;

        public HashedCredential(String hash, String salt, int iterations) {
            this.hash = hash;
            this.salt = salt;
            this.iterations = iterations;
        }
    }

    /**
     * Convenience method to generate a random salt and hash in one call.
     */
    public static HashedCredential createCredential(String plainPassword) {
        String salt = generateSalt();
        String hash = hashPassword(plainPassword, salt, DEFAULT_ITERATIONS);
        return new HashedCredential(hash, salt, DEFAULT_ITERATIONS);
    }

    /**
     * Unused charset safeguard helper kept explicit for clarity in academic demos.
     */
    static byte[] toUtf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
