package pjr;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MainTest {
    private static final Charset FILE_CHARSET = StandardCharsets.UTF_8;

    @TempDir
    Path folder;

    /** Verifies UTF-8 file encryption and decryption against the expected XOR bytes. */
    @Test
    @DisplayName("Encrypts and decrypts file contents")
    public void encryptsAndDecryptsFileContents() throws IOException {
        String message = "Hello, café! 🚀\nSecond line\n";
        String key = "é key with spaces\nsecond line  ";
        byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
        Path plaintext = Files.createFile(folder.resolve("message with spaces.txt"));
        Path keyFile = Files.createFile(folder.resolve("key with spaces.txt"));
        Files.writeString(plaintext, message, FILE_CHARSET);
        Files.writeString(keyFile, key, FILE_CHARSET);

        assertEquals("", run("--encrypt", plaintext.toString(), keyFile.toString()));
        byte[] expected = message.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < expected.length; i++) {
            expected[i] ^= keyBytes[i];
        }
        String encoded = Base64.getEncoder().encodeToString(expected);
        assertEquals(encoded, Files.readString(plaintext, FILE_CHARSET));
        assertArrayEquals(encoded.getBytes(FILE_CHARSET), Files.readAllBytes(plaintext));

        assertEquals("", run("--decrypt", plaintext.toString(), keyFile.toString()));
        assertEquals(message, Files.readString(plaintext, FILE_CHARSET));
        assertEquals(key, Files.readString(keyFile, FILE_CHARSET));
    }

    /** Verifies key generation, its length and format, and overwrite protection. */
    @Test
    @DisplayName("Generates a key file using the separate command-line option")
    public void generatesKeyFileFromSeparateCommandLineOption() throws IOException {
        Path keyFile = folder.resolve("generated-key.txt");

        assertEquals("", run("--generate-key-file", keyFile.toString()));

        byte[] keyBytes = Files.readAllBytes(keyFile);
        String key = Files.readString(keyFile, FILE_CHARSET);
        assertEquals(256, key.length());
        assertEquals(256, keyBytes.length);
        assertTrue(key.matches("[A-Za-z0-9]+"));
        assertThrows(IOException.class, () -> run("--generate-key-file", keyFile.toString()));
    }

    /** Verifies invalid key-generation arguments produce usage errors. */
    @Test
    @DisplayName("Rejects invalid key generation arguments")
    public void rejectsInvalidKeyFileGenerationArguments() {
        for (String[] args : new String[][] {
                {"--generate-key-file"},
                {"--generate-key-file", "key.txt", "extra"},
                {"--generate-key-file", "key.txt", "--encrypt"}
        }) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> Main.main(args));
            assertTrue(error.getMessage().contains("Usage: java pjr.Main --generate-key-file <filename>"));
        }
    }

    /** Verifies invalid encryption and decryption arguments produce usage errors. */
    @Test
    @DisplayName("Rejects invalid encryption and decryption arguments")
    public void rejectsInvalidArguments() {
        for (String[] args : new String[][] {
                {},
                {"key", "file"},
                {"key", "file", "--unknown"},
                {"key", "file", "--enc"},
                {"key", "file", "--encrypt"},
                {"key", "--decrypt", "file"},
                {"--enc", "key", "file"},
                {"--encrypt", "key", "file", "--decrypt"},
                {"--encrypt", "key", "file", "--encrypt"},
                {"--encrypt", "key", "file", "extra"}
        }) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> Main.main(args));
            assertTrue(error.getMessage().contains("Usage: java pjr.Main <--encrypt|--decrypt> <input-file> <key-file>"));
        }
    }

    /** Verifies the end-of-options marker permits paths beginning with a dash. */
    @Test
    @DisplayName("Supports end-of-options marker before file paths")
    public void supportsEndOfOptionsBeforeFilePaths() throws IOException {
        Path file = Files.createFile(folder.resolve("-message.txt"));
        Path keyFile = Files.createFile(folder.resolve("-key.txt"));
        Files.writeString(file, "hello", FILE_CHARSET);
        Files.writeString(keyFile, "-key!", FILE_CHARSET);
        assertEquals("", run("--encrypt", "--", file.toString(), keyFile.toString()));
        assertEquals("RQ4JFU4=", Files.readString(file, FILE_CHARSET));
    }

    /** Verifies missing, empty, and short keys are rejected without changing input. */
    @Test
    @DisplayName("Rejects missing, empty, and short key files")
    public void rejectsMissingEmptyAndShortKeyFiles() throws IOException {
        Path file = Files.createFile(folder.resolve("message.txt"));
        Path keyFile = Files.createFile(folder.resolve("key.txt"));
        Files.writeString(file, "hello", FILE_CHARSET);

        assertThrows(NoSuchFileException.class,
                () -> run("--encrypt", file.toString(), keyFile.resolveSibling("missing-key").toString()));
        assertEquals("hello", Files.readString(file, FILE_CHARSET));
        assertThrows(IllegalArgumentException.class, () -> run("--encrypt", file.toString(), keyFile.toString()));
        Files.writeString(keyFile, "é", FILE_CHARSET);
        assertThrows(IllegalArgumentException.class, () -> run("--encrypt", file.toString(), keyFile.toString()));
        assertEquals("hello", Files.readString(file, FILE_CHARSET));
    }

    /** Verifies invalid ciphertext and keys do not alter the input file. */
    @Test
    @DisplayName("Preserves input when decryption fails")
    public void preservesInputWhenDecryptionFails() throws IOException {
        Path file = Files.createFile(folder.resolve("ciphertext.txt"));
        Path keyFile = Files.createFile(folder.resolve("key.txt"));
        Files.writeString(keyFile, "long key", FILE_CHARSET);
        Files.writeString(file, "invalid!", FILE_CHARSET);

        assertThrows(IllegalArgumentException.class, () -> run("--decrypt", file.toString(), keyFile.toString()));
        assertEquals("invalid!", Files.readString(file, FILE_CHARSET));
        Files.writeString(file, "YWJjZGVmZ2g=", FILE_CHARSET);
        Files.writeString(keyFile, "x", FILE_CHARSET);
        assertThrows(IllegalArgumentException.class, () -> run("--decrypt", file.toString(), keyFile.toString()));
        assertEquals("YWJjZGVmZ2g=", Files.readString(file, FILE_CHARSET));
        Files.writeString(file, "/w==", FILE_CHARSET);
        Files.writeString(keyFile, "\0", FILE_CHARSET);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> run("--decrypt", file.toString(), keyFile.toString()));
        assertTrue(error.getMessage().contains("not valid UTF-8"));
        assertEquals("/w==", Files.readString(file, FILE_CHARSET));
    }

    /** Verifies a file cannot be used as both input and key. */
    @Test
    @DisplayName("Rejects input and key referring to the same file")
    public void rejectsInputAndKeyReferringToSameFile() throws IOException {
        Path file = Files.createFile(folder.resolve("key.txt"));
        Files.writeString(file, "secret", FILE_CHARSET);
        Path sameFile = file.getParent().resolve(".").resolve(file.getFileName());

        assertThrows(IllegalArgumentException.class, () -> run("--encrypt", file.toString(), sameFile.toString()));
        assertEquals("secret", Files.readString(file, FILE_CHARSET));
    }

    /** Verifies empty input remains empty through encryption and decryption. */
    @Test
    @DisplayName("Handles empty input")
    public void handlesEmptyInput() throws IOException {
        Path file = Files.createFile(folder.resolve("empty.txt"));
        Path keyFile = Files.createFile(folder.resolve("key.txt"));
        Files.writeString(keyFile, "x", FILE_CHARSET);

        run("--encrypt", file.toString(), keyFile.toString());
        assertEquals("", Files.readString(file, FILE_CHARSET));
        run("--decrypt", file.toString(), keyFile.toString());
        assertEquals("", Files.readString(file, FILE_CHARSET));
    }

    /** Verifies malformed UTF-8 keys are rejected without modifying input. */
    @Test
    @DisplayName("Rejects invalid UTF-8 key without changing input")
    public void rejectsInvalidUtf8KeyWithoutChangingInput() throws IOException {
        Path file = Files.createFile(folder.resolve("message.txt"));
        Path keyFile = Files.createFile(folder.resolve("key.txt"));
        Files.writeString(file, "hello", FILE_CHARSET);
        Files.write(keyFile, new byte[] {(byte) 0xff});

        assertThrows(MalformedInputException.class, () -> run("--encrypt", file.toString(), keyFile.toString()));
        assertEquals("hello", Files.readString(file, FILE_CHARSET));
    }

    /** Verifies leading UTF-8 BOM characters are treated as text. */
    @Test
    @DisplayName("Preserves a leading BOM as text")
    public void preservesLeadingBomAsText() throws IOException {
        Path file = Files.createFile(folder.resolve("message.txt"));
        Path keyFile = Files.createFile(folder.resolve("key.txt"));
        Files.writeString(file, "\uFEFFhello", FILE_CHARSET);
        byte[] keyData = "\uFEFF-key!".getBytes(FILE_CHARSET);
        Files.write(keyFile, keyData);

        run("--encrypt", file.toString(), keyFile.toString());
        assertEquals("AAAARQ4JFU4=", Files.readString(file, FILE_CHARSET));
        run("--decrypt", file.toString(), keyFile.toString());
        assertEquals("\uFEFFhello", Files.readString(file, FILE_CHARSET));
        assertArrayEquals(keyData, Files.readAllBytes(keyFile));
    }

    /** Verifies malformed UTF-8 input is rejected without changing its bytes. */
    @Test
    @DisplayName("Rejects invalid UTF-8 input without changing it")
    public void rejectsInvalidUtf8InputWithoutChangingIt() throws IOException {
        Path file = Files.createFile(folder.resolve("message.txt"));
        Path keyFile = Files.createFile(folder.resolve("key.txt"));
        byte[] invalid = {(byte) 0xc3, 0x28};
        Files.write(file, invalid);
        Files.writeString(keyFile, "key", FILE_CHARSET);

        assertThrows(MalformedInputException.class, () -> run("--encrypt", file.toString(), keyFile.toString()));
        assertArrayEquals(invalid, Files.readAllBytes(file));
    }

    /**
     * Invokes the CLI in process and captures standard output.
     *
     * @param args command-line arguments
     * @return captured standard output
     * @throws IOException if the CLI cannot read or write a file
     */
    private String run(String... args) throws IOException {
        PrintStream original = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (PrintStream captured = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(captured);
            Main.main(args);
        } finally {
            System.setOut(original);
        }
        return output.toString(StandardCharsets.UTF_8);
    }
}
