package model;

public record RawLine(
    int lineNumber,
    String content,
    boolean oversized
) {
    public RawLine(int lineNumber, String content) {
        this(lineNumber, content, false);
    }
}
