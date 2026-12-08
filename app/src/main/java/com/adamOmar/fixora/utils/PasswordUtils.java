package com.adamOmar.fixora.utils;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Hachage PBKDF2-HMAC-SHA256 avec sel aléatoire et versionnement des paramètres.
 */
public final class PasswordUtils {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256; // 32 octets
    private static final int CURRENT_ITERATIONS = 150_000;
    private static final int LEGACY_ITERATIONS = 600_000;
    private static final String PREFIX = "pbkdf2-sha256$";

    private PasswordUtils() { }

    public static final class HashedPassword {
        public final String hashBase64;
        public final String saltBase64;

        public HashedPassword(String hashBase64, String saltBase64) {
            this.hashBase64 = hashBase64;
            this.saltBase64 = saltBase64;
        }
    }

    public static HashedPassword hashPassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Le mot de passe ne peut pas être vide.");
        }
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        byte[] hash = deriveKey(password.toCharArray(), salt, CURRENT_ITERATIONS);
        return new HashedPassword(
                PREFIX + CURRENT_ITERATIONS + "$" + Base64.getEncoder().encodeToString(hash),
                Base64.getEncoder().encodeToString(salt)
        );
    }

    public static boolean verifyPassword(String password, String expectedHashBase64, String saltBase64) {
        if (password == null || expectedHashBase64 == null || saltBase64 == null) {
            return false;
        }
        try {
            byte[] salt = Base64.getDecoder().decode(saltBase64);
            int iterations = LEGACY_ITERATIONS;
            String encodedHash = expectedHashBase64;
            if (expectedHashBase64.startsWith(PREFIX)) {
                int separator = expectedHashBase64.indexOf('$', PREFIX.length());
                if (separator < 0) return false;
                iterations = Integer.parseInt(expectedHashBase64.substring(PREFIX.length(), separator));
                encodedHash = expectedHashBase64.substring(separator + 1);
            }
            byte[] expectedHash = Base64.getDecoder().decode(encodedHash);
            byte[] actualHash = deriveKey(password.toCharArray(), salt, iterations);
            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static boolean isLegacyHash(String encodedHash) {
        return encodedHash != null && !encodedHash.startsWith(PREFIX);
    }

    private static byte[] deriveKey(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Erreur de hachage PBKDF2WithHmacSHA256.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
