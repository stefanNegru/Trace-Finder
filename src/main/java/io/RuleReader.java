package io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import config.InputLimits;
import exception.RuleFileException;
import util.TextCleaner;

public class RuleReader {

    public static Map<String, Integer> readRules(String filePath) {

        Map<String, Integer> rules = new LinkedHashMap<>();

        try {
            Path path = Path.of(filePath);

            if (!Files.isRegularFile(path)) {
                throw new RuleFileException(
                    "Rules path is not a regular file: " + filePath
                );
            }

            long actualSize = Files.size(path);

            if (actualSize > InputLimits.MAX_RULE_FILE_SIZE) {
                throw new RuleFileException(
                    "Rules file exceeds the maximum size of "
                    + InputLimits.MAX_RULE_FILE_SIZE
                    + " bytes. Actual size: " + actualSize
                    + " bytes. File: " + filePath
                );
            }

            var decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            Files.newInputStream(path),
                            decoder
                    ))) {

                String header = reader.readLine();

                if (!"level,severity_score".equals(header)) {
                    throw new RuleFileException(
                        "Invalid CSV header in rules file: " + filePath
                    );
                }

                String line;
                int lineNumber = 1;

                while ((line = reader.readLine()) != null) {
                    lineNumber++;

                    String[] fields = line.split(",", -1);

                    if (fields.length != 2) {
                        throw new RuleFileException(
                            "Invalid CSV row at line " + lineNumber
                            + " in rules file: " + filePath
                        );
                    }

                    String level = TextCleaner.clean(fields[0]);
                    String scoreText = TextCleaner.clean(fields[1]);

                    if (level.isEmpty()) {
                        throw new RuleFileException(
                            "Empty level at line " + lineNumber
                            + " in rules file: " + filePath
                        );
                    }

                    if (!scoreText.matches("\\d+")) {
                        throw new RuleFileException(
                            "Invalid severity score '" + scoreText
                            + "' at line " + lineNumber
                            + " in rules file: " + filePath
                            + ". Expected a non-negative integer."
                        );
                    }

                    int score;

                    try {
                        score = Integer.parseInt(scoreText);
                    } catch (NumberFormatException e) {
                        throw new RuleFileException(
                            "Severity score is out of range at line "
                            + lineNumber + " in rules file: " + filePath
                            + ". Value: " + scoreText,
                            e
                        );
                    }

                    if (rules.containsKey(level)) {
                        throw new RuleFileException(
                            "Duplicate level '" + level
                            + "' in rules file: " + filePath
                        );
                    }

                    rules.put(level, score);
                }
            }

        } catch (RuleFileException e) {
            throw e;
        } catch (IOException | InvalidPathException | SecurityException e) {
            throw new RuleFileException(
                "Error while reading rules file: " + filePath
                + ". Reason: " + e.getMessage(),
                e
            );
        }

        return rules;
    }
}