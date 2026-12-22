package com.equbconnect.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Helper class for computing SHA-256 cryptographic hashes (fingerprints)
 * for text strings and server-side JSON files.
 */
public final class HashUtil {

    private static final String SHA_256 = "SHA-256";

    private HashUtil() {
        // Utility class — prevent instantiation.
    }

    /**
     * Returns the lowercase hexadecimal SHA-256 hash of a UTF-8 string.
     */
    public static String sha256Hex(String input) {
        if (input == null) {
            input = "";
        }
        return sha256Bytes(input.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Returns the lowercase hexadecimal SHA-256 checksum of a file on disk.
     */
    public static String sha256FileHex(Path filePath) throws IOException {
        byte[] fileBytes = Files.readAllBytes(filePath);
        return sha256Bytes(fileBytes);
    }

    private static String sha256Bytes(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance(SHA_256);
            byte[] hashBytes = digest.digest(data);
            StringBuilder hex = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available.", ex);
        }
    }
}
