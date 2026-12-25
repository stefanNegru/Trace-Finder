
import java.util.Map;

import analysis.Analyzer;
import cli.CommandLineArguments;
import cli.CommandLineParser;
import exception.MalformedLineException;
import exception.UnrecoverableException;
import io.LogReader;
import io.ReportWriter;
import io.RuleReader;
import model.AnalysisResult;
import model.RawLine;

public class Main {

    public static void main(String[] args) {

        try {
            CommandLineArguments arguments = CommandLineParser.parse(args);

            Map<String, Integer> rules = RuleReader.readRules(arguments.rulesFile());

            Analyzer analyzer = new Analyzer(
                    rules,
                    arguments.startTime(),
                    arguments.endTime()
            );

            try (LogReader reader = new LogReader(arguments.logFile())) {

                RawLine line;

                while ((line = reader.readNext()) != null) {
                    try {
                        analyzer.processLine(line);
                    } catch (MalformedLineException e) {
                        analyzer.recordMalformedLine(e);
                    }
                }
            }

            AnalysisResult result = analyzer.finish();

            ReportWriter.write(
                    arguments.reportFile(),
                    result,
                    arguments.startTime(),
                    arguments.endTime()
            );

        } catch (UnrecoverableException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }
}
