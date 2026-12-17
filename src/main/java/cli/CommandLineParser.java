
package cli;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

import exception.InvalidArgumentsException;

public class CommandLineParser {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
                    .withResolverStyle(ResolverStyle.STRICT);

    private CommandLineParser() {
    }

    public static CommandLineArguments parse(String[] args) {

        if (args.length != 3 && args.length != 5) {
            throw new InvalidArgumentsException(
                    "Expected either 3 arguments: " +
                    "<log-file> <rules-file> <report-file>, or 5 arguments: " +
                    "<log-file> <rules-file> <report-file> " +
                    "<start-timestamp> <end-timestamp>"
            );
        }
        
        if (args[0].isBlank()
                || args[1].isBlank()
                || args[2].isBlank()) {

            throw new InvalidArgumentsException(
                    "File paths cannot be empty."
            );
        }

        String logFile = args[0];
        String rulesFile = args[1];
        String reportFile = args[2];

        LocalDateTime startTime = null;
        LocalDateTime endTime = null;

        if (args.length == 5) {
            try {
                startTime = LocalDateTime.parse(args[3], FORMATTER);
                endTime = LocalDateTime.parse(args[4], FORMATTER);

            } catch (DateTimeParseException e) {
                throw new InvalidArgumentsException(
                        "Invalid timestamp. Expected format: uuuu-MM-dd HH:mm:ss",
                        e
                );
            }

            if (startTime.isAfter(endTime)) {
                throw new InvalidArgumentsException(
                        "Start timestamp cannot be later than end timestamp."
                );
            }
        }

        return new CommandLineArguments(
                logFile,
                rulesFile,
                reportFile,
                startTime,
                endTime
        );
    }
}
