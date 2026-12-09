package pjr;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class KeyFileGeneratorTest {
    @TempDir
    Path folder;

    /** Verifies generated key format, length, and existing-file protection. */
    @Test
    @DisplayName("Writes a random ASCII key as UTF-8 without overwriting")
    public void writesRandomAsciiKeyAsUtf8WithoutOverwriting() throws IOException {
        Path keyFile = folder.resolve("generated-key.txt");

        KeyFileGenerator.generateAndSave(keyFile, 128);

        byte[] keyBytes = Files.readAllBytes(keyFile);
        String key = Files.readString(keyFile, StandardCharsets.UTF_8);
        assertEquals(128, key.length());
        assertEquals(128, keyBytes.length);
        assertTrue(key.matches("[A-Za-z0-9]+"));
        assertThrows(IOException.class, () -> KeyFileGenerator.generateAndSave(keyFile, 128));
        assertEquals(key, Files.readString(keyFile, StandardCharsets.UTF_8));
    }

    /** Verifies null destinations and nonpositive key lengths are rejected. */
    @Test
    @DisplayName("Rejects invalid key generator arguments")
    public void rejectsInvalidArguments() {
        Path keyFile = folder.resolve("generated-key.txt");

        assertThrows(IllegalArgumentException.class, () -> KeyFileGenerator.generateAndSave(null, 10));
        assertThrows(IllegalArgumentException.class, () -> KeyFileGenerator.generateAndSave(keyFile, 0));
        assertThrows(IllegalArgumentException.class, () -> KeyFileGenerator.generateAndSave(keyFile, -1));
    }
}
