
package io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

import config.InputLimits;
import exception.LogFileException;
import model.RawLine;

public class LogReader implements AutoCloseable {

    private final PushbackReader reader;
    private final String filePath;
    private int lineNumber = 0;

    public LogReader(String filePath) {
        this.filePath = filePath;

        try {
            Path path = Path.of(filePath);

            if (!Files.isRegularFile(path)) {
                throw new LogFileException(
                    "Log path is not a regular file: " + filePath
                );
            }

            long actualSize = Files.size(path);

            if (actualSize > InputLimits.MAX_LOG_FILE_SIZE) {
                throw new LogFileException(
                    "Log file exceeds the maximum size of "
                    + InputLimits.MAX_LOG_FILE_SIZE
                    + " bytes. Actual size: " + actualSize
                    + " bytes. File: " + filePath
                );
            }

            var decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);

            BufferedReader bufferedReader = new BufferedReader(
                    new InputStreamReader(
                            Files.newInputStream(path),
                            decoder
                    )
            );

            this.reader = new PushbackReader(bufferedReader, 1);

        } catch (LogFileException e) {
            throw e;
        } catch (IOException | InvalidPathException | SecurityException e) {
            throw new LogFileException(
                "Could not open log file: " + filePath
                + ". Reason: " + e.getMessage(),
                e
            );
        }
    }

    
    public RawLine readNext() {
        try {
            StringBuilder content = new StringBuilder(
                Math.min(
                    InputLimits.MAX_LOG_LINE_LENGTH,
                    InputLimits.LOG_LINE_PREFIX_LENGTH
                )
            );

            boolean oversized = false;
            boolean foundCharacter = false;

            int codePointCount = 0;
            int character;

            while ((character = reader.read()) != -1) {
                foundCharacter = true;

                if (character == '\n') {
                    break;
                }

                if (character == '\r') {
                    int nextCharacter = reader.read();

                    if (nextCharacter != '\n' && nextCharacter != -1) {
                        reader.unread(nextCharacter);
                    }

                    break;
                }

                if (!oversized) {
                    char currentChar = (char) character;
                    content.append(currentChar);

                    // A low surrogate is part of the previous code point.
                    if (!Character.isLowSurrogate(currentChar)) {
                        codePointCount++;

                        if (codePointCount > InputLimits.MAX_LOG_LINE_LENGTH) {
                            oversized = true;

                            int prefixEnd = content.offsetByCodePoints(
                                0,
                                InputLimits.LOG_LINE_PREFIX_LENGTH
                            );

                            content.setLength(prefixEnd);
                        }
                    }
                }
            }

            if (!foundCharacter && character == -1) {
                return null;
            }

            lineNumber++;

            String lineContent = content.toString();

            if (oversized) {
                lineContent += "... [line truncated: exceeds "
                    + InputLimits.MAX_LOG_LINE_LENGTH
                    + " characters]";
            }

            return new RawLine(lineNumber, lineContent, oversized);

        } catch (IOException e) {
            throw new LogFileException(
                "Error while reading log file: " + filePath
                + ". Reason: " + e.getMessage(),
                e
            );
        }
    }

    @Override
    public void close() {
        try {
            reader.close();
        } catch (IOException e) {
            throw new LogFileException(
                "Error while closing log file: " + filePath
                + ". Reason: " + e.getMessage(),
                e
            );
        }
    }
}
