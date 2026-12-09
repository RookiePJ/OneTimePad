package pjr;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class OneTimePadTest {
    /** Verifies UTF-8 encryption and decryption preserve a leading BOM. */
    @Test
    @DisplayName("Uses UTF-8 and preserves a leading BOM character")
    public void usesUtf8ForCiphertextAndPreservesLeadingBomCharacter() {
        String message = "\uFEFF🚀é";
        byte[] key = "123456789".getBytes(StandardCharsets.UTF_8);
        byte[] expected = {
                (byte) 0xde, (byte) 0x89, (byte) 0x8c,
                (byte) 0xc4, (byte) 0xaa, (byte) 0xac, (byte) 0xb7,
                (byte) 0xfb, (byte) 0x90
        };
        try (OneTimePad pad = new OneTimePad(key)) {
            assertArrayEquals(expected, pad.encrypt(message));
        }
        try (OneTimePad pad = new OneTimePad(key)) {
            assertEquals(message, pad.decrypt(expected));
        }
    }

    /** Verifies key length is compared with encoded UTF-8 byte length. */
    @Test
    @DisplayName("Checks key length in UTF-8 bytes")
    public void checksKeyLengthInUtf8Bytes() {
        byte[] key = "é".getBytes(StandardCharsets.UTF_8);
        try (OneTimePad pad = new OneTimePad(key)) {
            assertEquals(2, pad.encrypt("aa").length);
        }
        try (OneTimePad pad = new OneTimePad(key)) {
            assertThrows(IllegalArgumentException.class, () -> pad.encrypt("🚀"));
        }
    }

    /** Verifies decryption rejects malformed UTF-8 byte sequences. */
    @Test
    @DisplayName("Rejects malformed decrypted UTF-8")
    public void rejectsMalformedDecryptedUtf8() {
        try (OneTimePad pad = new OneTimePad(new byte[4])) {
            assertThrows(IllegalArgumentException.class, () -> pad.decrypt(new byte[] {(byte) 0xc3}));
        }
        try (OneTimePad pad = new OneTimePad(new byte[4])) {
            assertThrows(IllegalArgumentException.class, () -> pad.decrypt(new byte[] {(byte) 0xed, (byte) 0xa0, (byte) 0x80}));
        }
    }
}
