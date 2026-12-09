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
     * Creates a pad with a new cryptographically random key.
     *
     * @param keyLength number of key bytes; must be positive
     * @return a new single-use pad
     * @throws IllegalArgumentException if the key length is zero
     * @throws NegativeArraySizeException if the key length is negative
     */
    public static OneTimePad generate(int keyLength) {
        byte[] key = new byte[keyLength];
        new SecureRandom().nextBytes(key);
        return new OneTimePad(key);
    }

    /**
     * Creates a pad from a defensive copy of an existing key.
     *
     * @param key nonempty key bytes
     * @throws IllegalArgumentException if the key is null or empty
     */
    public OneTimePad(byte[] key) {
        if (key == null || key.length == 0) {
            throw new IllegalArgumentException("Key must not be null or empty.");
        }

        this.key = Arrays.copyOf(key, key.length);
        this.used = false;
    }

    /**
     * Encrypts plaintext encoded as UTF-8 using this pad once.
     *
     * @param plaintext text to encrypt
     * @return raw ciphertext bytes
     * @throws NullPointerException if plaintext is null
     * @throws IllegalArgumentException if the UTF-8 plaintext is longer than the key
     * @throws IllegalStateException if the pad has already been used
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
     * Decrypts ciphertext to UTF-8 text using this pad once. Invalid UTF-8
     * consumes the pad even though decryption fails.
     *
     * @param cipherText raw ciphertext bytes
     * @return decrypted text
     * @throws NullPointerException if ciphertext is null
     * @throws IllegalArgumentException if ciphertext is longer than the key or the result is invalid UTF-8
     * @throws IllegalStateException if the pad has already been used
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

    /**
     * XORs input bytes with the corresponding key bytes.
     *
     * @param input bytes no longer than the key
     * @return the resulting bytes
     */
    private byte[] xor(byte[] input) {

        byte[] output = new byte[input.length];

        for (int i = 0; i < input.length; i++) {
            output[i] = (byte) (input[i] ^ key[i]);
        }

        return output;
    }

    /**
     * Rejects reuse of a pad after encryption or decryption.
     *
     * @throws IllegalStateException if the pad has already been used
     */
    private void ensureNotUsed() {
        if (used) {
            throw new IllegalStateException(
                    "This OneTimePad has already been used and cannot be reused.");
        }
    }

    /**
     * Overwrites this instance's key bytes with zeros. This does not clear
     * copies held elsewhere or prevent subsequent use of this instance.
     */
    @Override
    public void close() {
        Arrays.fill(key, (byte) 0);
    }
}