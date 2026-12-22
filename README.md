# TraceFinder

TraceFinder is a Java command-line application that analyses log files using configurable severity rules and generates a structured report. It supports both full-file analysis and filtering by a specified time window.

The project also includes input validation, resource limits, strict UTF-8 decoding, and structured exception handling to improve reliability when processing untrusted input.

## Requirements

- Java 17 or later.
- Apache Maven.

## Building the project

Build the application using Maven:

```bash
mvn clean package
```

The executable JAR is generated at:

```text
target/tracefinder.jar
```

## Running the application

TraceFinder accepts either three or five command-line arguments.

### Analyse the entire log file

```bash
java -jar target/tracefinder.jar logs.txt rules.csv report.txt
```

### Analyse a specific time window

```bash
java -jar target/tracefinder.jar logs.txt rules.csv report.txt "2024-03-15 02:00:00" "2024-03-15 03:30:00"
```

| Argument     | Description                              |
| ------------ | ---------------------------------------- |
| `logs.txt`   | Path to the log file.                    |
| `rules.csv`  | Path to the severity rules file.         |
| `report.txt` | Destination of the generated report.     |
| `start`      | Beginning of the time window (optional). |
| `end`        | End of the time window (optional).       |

Timestamps must follow this format:

```text
uuuu-MM-dd HH:mm:ss
```

Both timestamps must be valid, and the start timestamp must not be later than the end timestamp.

The time window uses the **start-inclusive, end-exclusive** convention:

- Entries at the start timestamp are included.
- Entries at the end timestamp are excluded.
- Entries between the two timestamps are included.

Mathematically, the interval is represented as `[start, end)`.

When no time window is provided, the entire log file is analysed.

Providing an unsupported number of arguments or an invalid time window causes the application to terminate with an explanatory error.

## Log file format

Each log entry must contain five fields separated by the `|` character:

```text
date and time | level | source IP | target | action
```

Example:

```text
2024-03-15 02:14:08|INFO|192.168.1.45|/login|success
2024-03-15 02:30:12|WARN|192.168.1.50|/admin|failed_login
2024-03-15 03:10:45|ERROR|192.168.1.60|/database|connection_failed
```

A blank line, an incorrect number of fields, or an invalid date and time makes a log entry malformed.

Malformed lines are recorded in the report, and processing continues with subsequent lines.

## Rules file format

The rules file must be a CSV file with the following header:

```csv
level,severity_score
```

Each subsequent row defines a log level and its corresponding severity score.

Example:

```csv
level,severity_score
INFO,1
WARN,3
ERROR,5
ALERT,9
```

Log levels are case-sensitive. For example, `INFO` and `info` are treated as different levels.

## Analysis and reporting

TraceFinder generates a report containing five sections:

1. **Activity Summary** — the number of occurrences of each known log level.
2. **Flagged Entries** — original log entries with a severity score of 3 or higher, ordered from highest to lowest severity.
3. **Suspicious Activity by IP** — IP addresses associated with at least one flagged entry, together with the number of valid entries associated with each IP.
4. **Unknown Patterns** — valid log entries containing a level that is not defined in the rules file.
5. **Malformed Lines** — log entries that could not be parsed correctly.

All five sections are included in the report. Empty sections display `None found`.

When a time window is specified, analysis results are calculated using entries inside that window. Malformed lines are recorded regardless of the selected time window.

Original file line numbers are preserved for malformed lines and unknown patterns.

A valid time window containing no entries still produces a complete report.

## Input validation and security

TraceFinder validates input files before and during processing to prevent malformed or excessively large input from being processed without limits.

### File validation

- Input paths must refer to regular files.
- Log and rules files are subject to maximum size limits.
- Input files are decoded using strict UTF-8 validation.
- Invalid UTF-8 sequences cause an input reading error instead of being silently replaced.

### Resource limits

The application defines the following input limits:

| Limit           |          Maximum |
| --------------- | ---------------: |
| Log file size   |           10 MiB |
| Rules file size |            1 MiB |
| Log line length | 4,096 characters |

These limits are defined in `config.InputLimits`.

### Error handling

The application uses a structured exception hierarchy to distinguish between recoverable and unrecoverable errors.

Input-related errors, malformed log entries, and output-related errors are handled explicitly.

Invalid input encoding and exceeded input limits are treated as errors rather than being silently accepted.

When an unrecoverable input error occurs, processing is stopped and an incomplete report is not generated.

## Testing

The project uses JUnit 6 for automated testing.

Run the complete test suite with:

```bash
mvn test
```

The test suite covers:

- Log parsing and analysis.
- Severity rule matching.
- Activity counting and grouping.
- Flagged entries and unknown patterns.
- Malformed log entries.
- Time-window filtering and boundary conditions.
- Command-line argument validation.
- Input file validation and error handling.
- UTF-8 decoding and invalid input.
- Input size and line-length restrictions.
- Report generation and output handling.

The current test suite contains **79 automated tests**.

### Code coverage

Code coverage is measured using JaCoCo.

Generate the coverage report with:

```bash
mvn clean verify
```

The HTML report is generated at:

```text
target/site/jacoco/index.html
```

Open this file in a browser to inspect instruction, branch, and line coverage.

Coverage measures which parts of the code were executed during testing; it does not guarantee that every possible behaviour or edge case has been verified.

## Project structure

The application is organized into packages with separate responsibilities:

- `Main.java` — application entry point and coordination of the processing workflow.
- `analysis/` — log analysis and time-window filtering.
- `config/` — application configuration and input limits.
- `exception/` — application exception hierarchy.
- `io/` — log and rules file reading, and report writing.
- `model/` — data structures used during processing.
- `src/test/` — automated tests.

## Technologies

- Java 17
- Apache Maven
- JUnit 6
- JaCoCo
