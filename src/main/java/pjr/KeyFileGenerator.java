package pjr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.SecureRandom;

public final class KeyFileGenerator {
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Prevents instantiation of this utility class. */
    private KeyFileGenerator() {
    }

    /**
     * Generates a random ASCII key and writes it as UTF-8 without a trailing newline.
     * The destination must not already exist so an existing key is never overwritten.
     * The text key is not uniformly random over all byte values.
     *
     * @param destination path of the new key file
     * @param length number of random characters to generate
     * @throws IOException if the file cannot be created or written
     * @throws IllegalArgumentException if the destination is null or the length is not positive
     */
    public static void generateAndSave(Path destination, int length) throws IOException {
        if (destination == null) {
            throw new IllegalArgumentException("Destination must not be null.");
        }
        if (length <= 0) {
            throw new IllegalArgumentException("Key length must be greater than zero.");
        }

        StringBuilder key = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            key.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }

        Files.writeString(destination, key, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    }
}
