package pjr;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PackagedJarIT {
    private static final String USAGE = "Usage: java pjr.Main";

    @TempDir
    Path folder;

    /** Verifies the packaged CLI encrypts and decrypts in place without changing the key. */
    @Test
    @DisplayName("Encrypts and decrypts a file in place")
    public void encryptsAndDecryptsInPlace() throws Exception {
        Path message = Files.createFile(folder.resolve("message with spaces.txt"));
        Path key = Files.createFile(folder.resolve("key with spaces.txt"));
        Files.writeString(message, "Hello", StandardCharsets.UTF_8);
        Files.writeString(key, "abcde", StandardCharsets.UTF_8);
        byte[] keyBytes = Files.readAllBytes(key);

        Result encrypted = run("--encrypt", message.toString(), key.toString());
        assertSuccess(encrypted);
        assertArrayEquals("KQcPCAo=".getBytes(StandardCharsets.UTF_8), Files.readAllBytes(message));
        assertArrayEquals(keyBytes, Files.readAllBytes(key));

        Result decrypted = run("--decrypt", message.toString(), key.toString());
        assertSuccess(decrypted);
        assertEquals("Hello", Files.readString(message, StandardCharsets.UTF_8));
        assertArrayEquals(keyBytes, Files.readAllBytes(key));
    }

    /** Verifies the packaged CLI accepts dash-prefixed paths after the end-of-options marker. */
    @Test
    @DisplayName("Supports end-of-options marker for paths starting with a dash")
    public void supportsEndOfOptionsForPathsStartingWithDash() throws Exception {
        Path message = Files.createFile(folder.resolve("-message.txt"));
        Path key = Files.createFile(folder.resolve("-key.txt"));
        Files.writeString(message, "hello", StandardCharsets.UTF_8);
        Files.writeString(key, "-key!", StandardCharsets.UTF_8);

        assertSuccess(run("--encrypt", "--", "-message.txt", "-key.txt"));
        assertEquals("RQ4JFU4=", Files.readString(message, StandardCharsets.UTF_8));
        assertSuccess(run("--decrypt", "--", "-message.txt", "-key.txt"));
        assertEquals("hello", Files.readString(message, StandardCharsets.UTF_8));
    }

    /** Verifies the packaged CLI preserves Unicode and newlines in a round trip. */
    @Test
    @DisplayName("Preserves Unicode and newlines in UTF-8 files")
    public void preservesUnicodeAndNewlinesInUtf8Files() throws Exception {
        Path message = Files.createFile(folder.resolve("unicode.txt"));
        Path key = Files.createFile(folder.resolve("unicode-key.txt"));
        String text = "café 🚀\n";
        String keyText = "é key🔑 \n";
        byte[] original = text.getBytes(StandardCharsets.UTF_8);
        Files.write(message, original);
        Files.writeString(key, keyText, StandardCharsets.UTF_8);

        assertSuccess(run("--encrypt", message.toString(), key.toString()));
        assertSuccess(run("--decrypt", message.toString(), key.toString()));
        assertArrayEquals(original, Files.readAllBytes(message));
        assertEquals(keyText, Files.readString(key, StandardCharsets.UTF_8));
    }

    /** Verifies the packaged CLI rejects invalid command-line arguments. */
    @Test
    @DisplayName("Rejects invalid command-line arguments")
    public void rejectsInvalidArguments() throws Exception {
        for (String[] args : new String[][] {
                {},
                {"--encrypt"},
                {"--unknown", "message", "key"},
                {"message", "key", "--encrypt"},
                {"--encrypt", "message", "key", "--decrypt"},
                {"--encrypt", "message", "key", "--encrypt"},
                {"--encrypt", "message", "key", "extra"}
        }) {
            Result result = run(args);
            assertNotEquals(0, result.exitCode, Arrays.toString(args));
            assertTrue(result.output.contains(USAGE), result.output);
        }
    }

    /** Verifies invalid files and ciphertext are rejected without unintended modifications. */
    @Test
    @DisplayName("Rejects bad inputs without changing files")
    public void rejectsBadInputsWithoutChangingFiles() throws Exception {
        Path message = Files.createFile(folder.resolve("message.txt"));
        Path key = Files.createFile(folder.resolve("key.txt"));
        Files.writeString(message, "Hello", StandardCharsets.UTF_8);

        assertFailure(run("--encrypt", message.toString(), key.resolveSibling("missing.txt").toString()),
                "NoSuchFileException");
        assertFailure(run("--encrypt", message.toString(), key.toString()), "Key must not be null or empty");
        Files.writeString(key, "a", StandardCharsets.UTF_8);
        assertFailure(run("--encrypt", message.toString(), key.toString()), "Key length must be at least as long");
        assertEquals("Hello", Files.readString(message, StandardCharsets.UTF_8));

        Files.writeString(message, "invalid!", StandardCharsets.UTF_8);
        Files.writeString(key, "long key", StandardCharsets.UTF_8);
        assertFailure(run("--decrypt", message.toString(), key.toString()), "IllegalArgumentException");
        assertEquals("invalid!", Files.readString(message, StandardCharsets.UTF_8));
        assertFailure(run("--encrypt", key.toString(), key.toString()), "must be different files");
        assertEquals("long key", Files.readString(key, StandardCharsets.UTF_8));
        byte[] invalidUtf8 = {(byte) 0xff};
        Files.write(key, invalidUtf8);
        assertFailure(run("--encrypt", message.toString(), key.toString()), "MalformedInputException");
        assertEquals("invalid!", Files.readString(message, StandardCharsets.UTF_8));
        assertArrayEquals(invalidUtf8, Files.readAllBytes(key));

        Files.writeString(message, "/w==", StandardCharsets.UTF_8);
        Files.writeString(key, "\0", StandardCharsets.UTF_8);
        assertFailure(run("--decrypt", message.toString(), key.toString()), "not valid UTF-8");
        assertEquals("/w==", Files.readString(message, StandardCharsets.UTF_8));
    }

    /**
     * Runs the packaged JAR in the temporary directory and captures combined output.
     *
     * @param args command-line arguments
     * @return process exit code and output
     * @throws Exception if the process cannot run, times out, or output cannot be read
     */
    private Result run(String... args) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Path jar = Path.of(System.getProperty("packagedJar")).toAbsolutePath();
        assertTrue(Files.isRegularFile(jar), "Packaged JAR not found: " + jar);
        Path output = Files.createTempFile(folder, "process-", ".log");
        List<String> command = new ArrayList<>(List.of(java, "-jar", jar.toString()));
        command.addAll(Arrays.asList(args));
        Process process = new ProcessBuilder(command)
                .directory(folder.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .start();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            process.waitFor();
            throw new IOException("JAR process timed out: " + command);
        }
        return new Result(process.exitValue(), Files.readString(output, StandardCharsets.UTF_8));
    }

    /**
     * Asserts that a process completed successfully without output.
     *
     * @param result process result to inspect
     */
    private void assertSuccess(Result result) {
        assertEquals(0, result.exitCode, result.output);
        assertEquals("", result.output);
    }

    /**
     * Asserts that a process failed and reported the expected text.
     *
     * @param result process result to inspect
     * @param expected text expected in the combined output
     */
    private void assertFailure(Result result, String expected) {
        assertNotEquals(0, result.exitCode, result.output);
        assertTrue(result.output.contains(expected), result.output);
    }

    private record Result(int exitCode, String output) {
    }
}
