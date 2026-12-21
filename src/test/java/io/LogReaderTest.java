package io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import config.InputLimits;
import exception.LogFileException;
import model.RawLine;

class LogReaderTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldReadMultipleLines() throws IOException {
        Path file = tempDir.resolve("valid.log");

        Files.writeString(
            file,
            "first line\nsecond line\nthird line\n",
            StandardCharsets.UTF_8
        );

        try (LogReader reader = new LogReader(file.toString())) {
            RawLine first = reader.readNext();
            RawLine second = reader.readNext();
            RawLine third = reader.readNext();

            assertEquals(1, first.lineNumber());
            assertEquals("first line", first.content());
            assertFalse(first.oversized());

            assertEquals(2, second.lineNumber());
            assertEquals("second line", second.content());
            assertFalse(second.oversized());

            assertEquals(3, third.lineNumber());
            assertEquals("third line", third.content());
            assertFalse(third.oversized());

            assertNull(reader.readNext());
        }
    }

    @Test
    void shouldHandleDifferentLineEndings() throws IOException {
        Path file = tempDir.resolve("line-endings.log");

        Files.writeString(
            file,
            "first\r\nsecond\nthird\rfourth",
            StandardCharsets.UTF_8
        );

        try (LogReader reader = new LogReader(file.toString())) {
            assertEquals("first", reader.readNext().content());
            assertEquals("second", reader.readNext().content());
            assertEquals("third", reader.readNext().content());
            assertEquals("fourth", reader.readNext().content());
            assertNull(reader.readNext());
        }
    }

    @Test
    void shouldReturnNullForEmptyFile() throws IOException {
        Path file = tempDir.resolve("empty.log");
        Files.createFile(file);

        try (LogReader reader = new LogReader(file.toString())) {
            assertNull(reader.readNext());
        }
    }

    @Test
    void shouldRejectNonexistentFile() {
        Path file = tempDir.resolve("missing.log");

        LogFileException exception = assertThrows(
            LogFileException.class,
            () -> new LogReader(file.toString())
        );

        assertTrue(exception.getMessage().contains("not a regular file"));
    }

    @Test
    void shouldRejectDirectoryInsteadOfFile() {
        LogFileException exception = assertThrows(
            LogFileException.class,
            () -> new LogReader(tempDir.toString())
        );

        assertTrue(exception.getMessage().contains("not a regular file"));
    }

    @Test
    void shouldAcceptFileExactlyAtMaximumSize() throws IOException {
        Path file = tempDir.resolve("exact-size.log");

        byte[] content = new byte[(int) InputLimits.MAX_LOG_FILE_SIZE];
        Files.write(file, content);

        assertEquals(
            InputLimits.MAX_LOG_FILE_SIZE,
            Files.size(file)
        );

        assertDoesNotThrow(() -> {
            try (LogReader reader = new LogReader(file.toString())) {
                // Constructor acceptance is what this test verifies.
            }
        });
    }

    @Test
    void shouldRejectFileExceedingMaximumSize() throws IOException {
        Path file = tempDir.resolve("oversized-file.log");

        int actualSize = (int) InputLimits.MAX_LOG_FILE_SIZE + 1;
        Files.write(file, new byte[actualSize]);

        LogFileException exception = assertThrows(
            LogFileException.class,
            () -> new LogReader(file.toString())
        );

        assertTrue(exception.getMessage().contains("maximum size"));
        assertTrue(exception.getMessage().contains(
            "Actual size: " + actualSize + " bytes"
        ));
    }

    @Test
    void shouldAcceptLineExactlyAtMaximumLength() throws IOException {
        Path file = tempDir.resolve("exact-line.log");

        String line = "a".repeat(InputLimits.MAX_LOG_LINE_LENGTH);
        Files.writeString(file, line + "\n", StandardCharsets.UTF_8);

        try (LogReader reader = new LogReader(file.toString())) {
            RawLine rawLine = reader.readNext();

            assertNotNull(rawLine);
            assertEquals(1, rawLine.lineNumber());
            assertEquals(line, rawLine.content());
            assertFalse(rawLine.oversized());
            assertNull(reader.readNext());
        }
    }

    @Test
    void shouldMarkLineExceedingMaximumLengthAsOversized()
            throws IOException {
        Path file = tempDir.resolve("oversized-line.log");

        String line = "a".repeat(InputLimits.MAX_LOG_LINE_LENGTH + 1);
        Files.writeString(file, line + "\n", StandardCharsets.UTF_8);

        try (LogReader reader = new LogReader(file.toString())) {
            RawLine rawLine = reader.readNext();

            assertNotNull(rawLine);
            assertEquals(1, rawLine.lineNumber());
            assertTrue(rawLine.oversized());

            assertTrue(rawLine.content().startsWith(
                "a".repeat(InputLimits.LOG_LINE_PREFIX_LENGTH)
            ));

            assertTrue(rawLine.content().endsWith(
                "... [line truncated: exceeds "
                + InputLimits.MAX_LOG_LINE_LENGTH
                + " characters]"
            ));

            String expectedSuffix = "... [line truncated: exceeds "
                + InputLimits.MAX_LOG_LINE_LENGTH
                + " characters]";

            assertEquals(
                InputLimits.LOG_LINE_PREFIX_LENGTH + expectedSuffix.length(),
                rawLine.content().length()
            );

            assertNull(reader.readNext());
        }
    }

    @Test
    void shouldCountUnicodeCodePointsInsteadOfUtf16Characters()
            throws IOException {
        Path file = tempDir.resolve("unicode-line.log");

        String line = "a".repeat(InputLimits.MAX_LOG_LINE_LENGTH - 1)
            + "\uD83D\uDE00";

        Files.writeString(file, line + "\n", StandardCharsets.UTF_8);

        try (LogReader reader = new LogReader(file.toString())) {
            RawLine rawLine = reader.readNext();

            assertEquals(line, rawLine.content());
            assertFalse(rawLine.oversized());
        }
    }

    @Test
    void shouldRejectInvalidUtf8() throws IOException {
        Path file = tempDir.resolve("invalid-utf8.log");

        Files.write(
            file,
            new byte[] {
                'v', 'a', 'l', 'i', 'd', '\n',
                (byte) 0xC3, (byte) 0x28
            }
        );

        try (LogReader reader = new LogReader(file.toString())) {
            assertThrows(
                LogFileException.class,
                () -> {
                    RawLine line;

                    while ((line = reader.readNext()) != null) {
                        // Read until the invalid UTF-8 sequence is encountered.
                    }
                }
            );
        }
    }

    @Test
    void shouldRejectInvalidUtf8AfterLineExceedsMaximumLength()
            throws IOException {
        Path file = tempDir.resolve("invalid-utf8-oversized.log");

        byte[] validPrefix = "a".repeat(
            InputLimits.MAX_LOG_LINE_LENGTH + 1
        ).getBytes(StandardCharsets.UTF_8);

        byte[] content = new byte[validPrefix.length + 2];

        System.arraycopy(
            validPrefix, 0,
            content, 0,
            validPrefix.length
        );

        // Invalid UTF-8 sequence.
        content[content.length - 2] = (byte) 0xC3;
        content[content.length - 1] = (byte) 0x28;

        Files.write(file, content);

        try (LogReader reader = new LogReader(file.toString())) {
            assertThrows(
                LogFileException.class,
                reader::readNext
            );
        }
    }
}