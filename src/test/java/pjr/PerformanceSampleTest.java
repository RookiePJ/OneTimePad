package pjr;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;

class PerformanceSampleTest {
    @TempDir
    Path folder;

    /** Verifies the results checker accepts one sample for each operation. */
    @Test
    @DisplayName("Accepts complete performance sample results")
    void acceptsCompleteResults() throws Exception {
        Path results = folder.resolve("results.csv");
        Files.writeString(results, """
                timeStamp,elapsed,label,responseCode
                1,20,Encrypt 4 KiB,0
                2,20,Decrypt 4 KiB,0
                """);
        PerformanceSample.main(new String[] {"--verify-results", results.toString(), "1", "1"});
    }

    /** Verifies missing, incomplete, and malformed results are rejected. */
    @Test
    @DisplayName("Rejects missing, incomplete, and malformed performance results")
    void rejectsIncompleteResults() throws Exception {
        Path results = folder.resolve("results.csv");
        String[] args = {"--verify-results", results.toString(), "1", "1"};
        assertThrows(IOException.class, () -> PerformanceSample.main(args));
        Files.writeString(results, """
                timeStamp,elapsed,label,responseCode
                """);
        assertThrows(IOException.class, () -> PerformanceSample.main(args));
        Files.writeString(results, """
                timeStamp,elapsed,label,responseCode
                1,20,Encrypt 4 KiB,0
                """);
        assertThrows(IOException.class, () -> PerformanceSample.main(args));
        Files.writeString(results, """
                timeStamp,elapsed,label,responseCode
                malformed
                """);
        assertThrows(IOException.class, () -> PerformanceSample.main(args));
    }

    /** Verifies nonpositive concurrency and iteration counts are rejected. */
    @Test
    @DisplayName("Rejects nonpositive performance load parameters")
    void rejectsNonpositiveLoad() {
        Path results = folder.resolve("results.csv");
        assertThrows(IllegalArgumentException.class,
                () -> PerformanceSample.main(new String[] {"--verify-results", results.toString(), "0", "1"}));
        assertThrows(IllegalArgumentException.class,
                () -> PerformanceSample.main(new String[] {"--verify-results", results.toString(), "1", "-1"}));
    }
}
