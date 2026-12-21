
package io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import config.InputLimits;
import exception.RuleFileException;

class RuleReaderTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldReadValidRules() throws IOException {
        Path file = tempDir.resolve("rules.csv");

        Files.writeString(
            file,
            "level,severity_score\n"
                + "HIGH,10\n"
                + "MEDIUM,5\n"
                + "LOW,1\n",
            StandardCharsets.UTF_8
        );

        Map<String, Integer> rules = RuleReader.readRules(file.toString());

        assertEquals(3, rules.size());
        assertEquals(10, rules.get("HIGH"));
        assertEquals(5, rules.get("MEDIUM"));
        assertEquals(1, rules.get("LOW"));

        assertEquals(
            java.util.List.of("HIGH", "MEDIUM", "LOW"),
            java.util.List.copyOf(rules.keySet())
        );
    }

    @Test
    void shouldReturnEmptyMapWhenRulebookContainsOnlyHeader()
            throws IOException {
        Path file = tempDir.resolve("empty-rules.csv");

        Files.writeString(
            file,
            "level,severity_score\n",
            StandardCharsets.UTF_8
        );

        Map<String, Integer> rules = RuleReader.readRules(file.toString());

        assertTrue(rules.isEmpty());
    }

    @Test
    void shouldRejectNonexistentFile() {
        Path file = tempDir.resolve("missing.csv");

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("not a regular file"));
    }

    @Test
    void shouldRejectDirectoryInsteadOfFile() {
        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(tempDir.toString())
        );

        assertTrue(exception.getMessage().contains("not a regular file"));
    }

    @Test
    void shouldAcceptFileExactlyAtMaximumSize() throws IOException {
        Path file = tempDir.resolve("exact-size.csv");

        String header = "level,severity_score\n";
        int targetSize = (int) InputLimits.MAX_RULE_FILE_SIZE;

        StringBuilder content = new StringBuilder(header);

        int remainingBytes = targetSize
            - header.getBytes(StandardCharsets.UTF_8).length;

        int index = 0;

        while (remainingBytes > 0) {
            String level = "L" + index++;
            String row = level + ",1\n";

            int rowSize = row.getBytes(StandardCharsets.UTF_8).length;

            if (rowSize <= remainingBytes) {
                content.append(row);
                remainingBytes -= rowSize;
            } else {
                // Use a final valid row without a trailing newline.
                int levelLength = remainingBytes - 2;

                if (levelLength < 1) {
                    throw new IllegalStateException(
                        "Cannot construct a valid final CSV row"
                    );
                }

                content.append("L".repeat(levelLength)).append(",1");
                remainingBytes = 0;
            }
        }

        Files.writeString(file, content, StandardCharsets.UTF_8);

        assertEquals(targetSize, Files.size(file));

        assertDoesNotThrow(
            () -> RuleReader.readRules(file.toString())
        );
    }

    @Test
    void shouldRejectFileExceedingMaximumSize() throws IOException {
        Path file = tempDir.resolve("oversized-rules.csv");

        int actualSize = (int) InputLimits.MAX_RULE_FILE_SIZE + 1;

        Files.write(file, new byte[actualSize]);

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("maximum size"));
        assertTrue(exception.getMessage().contains(
            "Actual size: " + actualSize + " bytes"
        ));
    }

    @Test
    void shouldRejectInvalidUtf8() throws IOException {
        Path file = tempDir.resolve("invalid-utf8.csv");

        Files.write(
            file,
            new byte[] {
                'l', 'e', 'v', 'e', 'l', ',', 's',
                'e', 'v', 'e', 'r', 'i', 't', 'y',
                '_', 's', 'c', 'o', 'r', 'e', '\n',
                'H', 'I', 'G', 'H', ',', '1', '\n',
                (byte) 0xC3, (byte) 0x28
            }
        );

        assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );
    }

    @Test
    void shouldRejectInvalidHeader() throws IOException {
        Path file = tempDir.resolve("invalid-header.csv");

        Files.writeString(
            file,
            "severity_score,level\nHIGH,10\n",
            StandardCharsets.UTF_8
        );

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("Invalid CSV header"));
    }

    @Test
    void shouldRejectMissingRequiredColumn() throws IOException {
        Path file = tempDir.resolve("missing-column.csv");

        Files.writeString(
            file,
            "level\nHIGH\n",
            StandardCharsets.UTF_8
        );

        assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );
    }

    @Test
    void shouldRejectExtraColumn() throws IOException {
        Path file = tempDir.resolve("extra-column.csv");

        Files.writeString(
            file,
            "level,severity_score\nHIGH,10,extra\n",
            StandardCharsets.UTF_8
        );

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("Invalid CSV row"));
    }

    @Test
    void shouldRejectNegativeSeverityScore() throws IOException {
        Path file = tempDir.resolve("negative-score.csv");

        Files.writeString(
            file,
            "level,severity_score\nHIGH,-10\n",
            StandardCharsets.UTF_8
        );

        assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );
    }

    @Test
    void shouldRejectDecimalSeverityScore() throws IOException {
        Path file = tempDir.resolve("decimal-score.csv");

        Files.writeString(
            file,
            "level,severity_score\nHIGH,10.5\n",
            StandardCharsets.UTF_8
        );

        assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );
    }

    @Test
    void shouldRejectNonNumericSeverityScore() throws IOException {
        Path file = tempDir.resolve("nonnumeric-score.csv");

        Files.writeString(
            file,
            "level,severity_score\nHIGH,abc\n",
            StandardCharsets.UTF_8
        );

        assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );
    }

    @Test
    void shouldRejectSeverityScoreOutsideIntegerRange()
            throws IOException {
        Path file = tempDir.resolve("overflow-score.csv");

        Files.writeString(
            file,
            "level,severity_score\nHIGH,2147483648\n",
            StandardCharsets.UTF_8
        );

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("out of range"));
    }

    @Test
    void shouldAcceptZeroSeverityScore() throws IOException {
        Path file = tempDir.resolve("zero-score.csv");

        Files.writeString(
            file,
            "level,severity_score\nHIGH,0\n",
            StandardCharsets.UTF_8
        );

        Map<String, Integer> rules = RuleReader.readRules(file.toString());

        assertEquals(0, rules.get("HIGH"));
    }

    @Test
    void shouldRejectEmptyLevel() throws IOException {
        Path file = tempDir.resolve("empty-level.csv");

        Files.writeString(
            file,
            "level,severity_score\n,10\n",
            StandardCharsets.UTF_8
        );

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("Empty level"));
    }

    @Test
    void shouldRejectDuplicateLevelsAfterCleaning()
            throws IOException {
        Path file = tempDir.resolve("duplicate-level.csv");

        Files.writeString(
            file,
            "level,severity_score\n"
                + "HIGH,10\n"
                + " H\u200BIGH ,5\n",
            StandardCharsets.UTF_8
        );

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("Duplicate level"));
    }

    @Test
    void shouldCleanLevelsAndScoresBeforeStoring()
            throws IOException {
        Path file = tempDir.resolve("cleaned-values.csv");

        Files.writeString(
            file,
            "level,severity_score\n"
                + " HIGH , 10 \n"
                + "MEDIUM\u200B, 5\n",
            StandardCharsets.UTF_8
        );

        Map<String, Integer> rules = RuleReader.readRules(file.toString());

        assertEquals(2, rules.size());
        assertTrue(rules.containsKey("HIGH"));
        assertTrue(rules.containsKey("MEDIUM"));
        assertEquals(10, rules.get("HIGH"));
        assertEquals(5, rules.get("MEDIUM"));
    }

    @Test
    void shouldRejectEmptyCsvRow() throws IOException {
        Path file = tempDir.resolve("empty-row.csv");

        Files.writeString(
            file,
            "level,severity_score\nHIGH,10\n\n",
            StandardCharsets.UTF_8
        );

        RuleFileException exception = assertThrows(
            RuleFileException.class,
            () -> RuleReader.readRules(file.toString())
        );

        assertTrue(exception.getMessage().contains("Invalid CSV row"));
    }
}
