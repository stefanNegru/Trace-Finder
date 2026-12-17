package cli;

import java.time.LocalDateTime;

public record CommandLineArguments(
        String logFile,
        String rulesFile,
        String reportFile,
        LocalDateTime startTime,
        LocalDateTime endTime
) {}
