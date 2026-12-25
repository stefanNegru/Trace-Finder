package analysis;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import exception.MalformedLineException;
import model.AnalysisResult;
import model.FlaggedEntry;
import model.MalformedLine;
import model.RawLine;
import model.SuspiciousIp;
import model.UnknownPattern;
import util.TextCleaner;

public class Analyzer {

    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
                    .withResolverStyle(ResolverStyle.STRICT);

    private final Map<String, Integer> rules;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    private final Map<String, Integer> activitySummary = new LinkedHashMap<>();
    private final List<FlaggedEntry> flaggedEntries = new ArrayList<>();
    private final List<UnknownPattern> unknownPatterns = new ArrayList<>();
    private final List<MalformedLine> malformedLines = new ArrayList<>();
    private final Map<String, Integer> entriesByIp = new HashMap<>();
    private final Set<String> suspiciousIpSet = new HashSet<>();

    public Analyzer(
            Map<String, Integer> rules,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        this.rules = rules;
        this.startTime = startTime;
        this.endTime = endTime;

        for (String ruleLevel : rules.keySet()) {
            activitySummary.put(ruleLevel, 0);
        }
    }

    public void processLine(RawLine rawLine) {

        if (rawLine.oversized()) {
            throw new MalformedLineException(
                rawLine.lineNumber(),
                rawLine.content()
            );
        }

        String[] fields = rawLine.content().split("\\|", -1);

        if (fields.length != 5) {
            throw new MalformedLineException(
                rawLine.lineNumber(),
                rawLine.content()
            );
        }

        String timestamp = TextCleaner.clean(fields[0]);
        String level = TextCleaner.clean(fields[1]);
        String sourceIp = TextCleaner.clean(fields[2]);

        LocalDateTime parsedTimestamp;

        try {
            parsedTimestamp = LocalDateTime.parse(
                    timestamp,
                    TIMESTAMP_FORMATTER
            );
        } catch (DateTimeParseException e) {
            throw new MalformedLineException(
                    rawLine.lineNumber(),
                    rawLine.content(),
                    e
            );
        }

        if (startTime != null && parsedTimestamp.isBefore(startTime)) {
            return;
        }

        if (endTime != null && !parsedTimestamp.isBefore(endTime)) {
            return;
        }

        entriesByIp.put(
                sourceIp,
                entriesByIp.getOrDefault(sourceIp, 0) + 1
        );

        if (!rules.containsKey(level)) {
            unknownPatterns.add(
                    new UnknownPattern(
                            rawLine.lineNumber(),
                            rawLine.content()
                    )
            );
            return;
        }

        int count = activitySummary.getOrDefault(level, 0);
        activitySummary.put(level, count + 1);

        int severityScore = rules.get(level);

        if (severityScore >= 3) {
            flaggedEntries.add(
                    new FlaggedEntry(
                            rawLine.content(),
                            severityScore
                    )
            );

            suspiciousIpSet.add(sourceIp);
        }
    }

    public void recordMalformedLine(MalformedLineException e) {
        malformedLines.add(
            new MalformedLine(
                e.getLineNumber(),
                e.getOriginalContent()
            )
        );
    }

    public AnalysisResult finish() {

        flaggedEntries.sort(
                Comparator.comparingInt(
                        FlaggedEntry::severityScore
                ).reversed()
        );

        List<SuspiciousIp> suspiciousIps = new ArrayList<>();

        for (String ip : suspiciousIpSet) {
            suspiciousIps.add(
                    new SuspiciousIp(
                            ip,
                            entriesByIp.get(ip)
                    )
            );
        }

        suspiciousIps.sort(
                Comparator.comparingInt(
                        SuspiciousIp::entryCount
                ).reversed()
        );

        return new AnalysisResult(
                activitySummary,
                flaggedEntries,
                suspiciousIps,
                unknownPatterns,
                malformedLines
        );
    }
}