package pjr;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;

public final class OneTimePad implements AutoCloseable {

    private final byte[] key;
    private boolean used;

    /**
     * Creates a OneTimePad with a new random key.
     */
    public static OneTimePad generate(int keyLength) {
        byte[] key = new byte[keyLength];
        new SecureRandom().nextBytes(key);
        return new OneTimePad(key);
    }

    /**
     * Creates a OneTimePad from an existing key.
     * Useful when the receiver already possesses the same key.
     */
    public OneTimePad(byte[] key) {
        if (key == null || key.length == 0) {
            throw new IllegalArgumentException("Key must not be null or empty.");
        }

        this.key = Arrays.copyOf(key, key.length);
        this.used = false;
    }

    /**
     * Encrypts plaintext.
     * The pad may be used only once.
     */
    public byte[] encrypt(String plaintext) {

        ensureNotUsed();

        byte[] data = plaintext.getBytes(StandardCharsets.UTF_8);

        if (data.length > key.length) {
            throw new IllegalArgumentException(
                    "Key length must be at least as long as plaintext.");
        }

        used = true;
        return xor(data);
    }

    /**
     * Decrypts ciphertext.
     * The pad may be used only once.
     */
    public String decrypt(byte[] cipherText) {

        ensureNotUsed();

        if (cipherText.length > key.length) {
            throw new IllegalArgumentException(
                    "Key length must be at least as long as ciphertext.");
        }

        used = true;

        byte[] plaintext = xor(cipherText);

        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(plaintext)).toString();
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Decrypted data is not valid UTF-8.", e);
        }
    }

    private byte[] xor(byte[] input) {

        byte[] output = new byte[input.length];

        for (int i = 0; i < input.length; i++) {
            output[i] = (byte) (input[i] ^ key[i]);
        }

        return output;
    }

    private void ensureNotUsed() {
        if (used) {
            throw new IllegalStateException(
                    "This OneTimePad has already been used and cannot be reused.");
        }
    }

    /**
     * Securely clears key material.
     */
    @Override
    public void close() {
        Arrays.fill(key, (byte) 0);
    }
}