package pjr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class PerformanceSample {
    /** Prevents instantiation of this command-line helper. */
    private PerformanceSample() {
    }

    /**
     * Executes a performance sample or checks the expected Taurus sample counts.
     *
     * @param args operation and JAR path, or results path, thread count, and iteration count
     * @throws Exception if the command is invalid or the operation fails
     */
    public static void main(String[] args) throws Exception {
        if (args.length == 4 && args[0].equals("--verify-results")) {
            verifyResults(Path.of(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]));
        } else if (args.length == 2 && (args[0].equals("--encrypt") || args[0].equals("--decrypt"))) {
            runSample(args[0], Path.of(args[1]));
        } else {
            throw new IllegalArgumentException("Expected --encrypt or --decrypt and a JAR path, or --verify-results and result parameters");
        }
    }

    /**
     * Runs the packaged CLI against isolated 4 KiB fixtures and checks its output.
     *
     * @param mode encryption or decryption option
     * @param jar packaged application JAR
     * @throws Exception if the process, file operations, or result validation fails
     */
    private static void runSample(String mode, Path jar) throws Exception {
        byte[] plaintext = "A".repeat(4096).getBytes(StandardCharsets.UTF_8);
        byte[] key = "B".repeat(4096).getBytes(StandardCharsets.UTF_8);
        byte[] xored = new byte[plaintext.length];
        for (int i = 0; i < plaintext.length; i++) {
            xored[i] = (byte) (plaintext[i] ^ key[i]);
        }
        byte[] ciphertext = Base64.getEncoder().encode(xored);
        Path directory = Files.createTempDirectory("otp-performance-");
        Path message = directory.resolve("message.txt");
        Path keyFile = directory.resolve("key.txt");
        Path output = directory.resolve("process.log");
        try {
            Files.write(message, mode.equals("--encrypt") ? plaintext : ciphertext);
            Files.write(keyFile, key);
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            Process process = new ProcessBuilder(java, "-jar", jar.toString(), mode, message.toString(), keyFile.toString())
                    .redirectErrorStream(true)
                    .redirectOutput(output.toFile())
                    .start();
            if (!process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor();
                throw new IOException("Timed out running " + mode);
            }
            String processOutput = Files.readString(output, StandardCharsets.UTF_8);
            if (process.exitValue() != 0 || !processOutput.isEmpty()) {
                throw new IOException(mode + " exited " + process.exitValue() + ": " + processOutput);
            }
            byte[] expected = mode.equals("--encrypt") ? ciphertext : plaintext;
            if (!Arrays.equals(expected, Files.readAllBytes(message))) {
                throw new IOException(mode + " produced unexpected output");
            }
            if (!Arrays.equals(key, Files.readAllBytes(keyFile))) {
                throw new IOException(mode + " changed the key");
            }
        } finally {
            Files.deleteIfExists(output);
            Files.deleteIfExists(message);
            Files.deleteIfExists(keyFile);
            Files.delete(directory);
        }
    }

    /**
     * Checks that Taurus recorded the expected number of samples for both operations.
     *
     * @param results path to the Taurus sample CSV
     * @param threads number of concurrent workers
     * @param iterations number of iterations per worker
     * @throws IOException if the results cannot be read, are malformed, or are incomplete
     * @throws IllegalArgumentException if either load parameter is not positive
     */
    private static void verifyResults(Path results, int threads, int iterations) throws IOException {
        if (threads <= 0 || iterations <= 0) {
            throw new IllegalArgumentException("Performance threads and iterations must be positive");
        }
        List<String> lines = Files.readAllLines(results, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !lines.getFirst().startsWith("timeStamp,elapsed,label,")) {
            throw new IOException("Missing Taurus sample CSV header in " + results);
        }
        long encryption = 0;
        long decryption = 0;
        for (String line : lines.subList(1, lines.size())) {
            String[] fields = line.split(",", 4);
            if (fields.length < 4) {
                throw new IOException("Malformed Taurus sample result: " + line);
            }
            if (fields[2].equals("Encrypt 4 KiB")) {
                encryption++;
            } else if (fields[2].equals("Decrypt 4 KiB")) {
                decryption++;
            }
        }
        long expected = (long) threads * iterations;
        if (encryption != expected || decryption != expected || lines.size() - 1L != 2 * expected) {
            throw new IOException("Incomplete Taurus results: expected " + expected + " samples per operation, got "
                    + encryption + " encryption and " + decryption);
        }
    }
}
