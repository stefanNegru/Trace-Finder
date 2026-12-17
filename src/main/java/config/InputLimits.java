package config;

public final class InputLimits {

    public static final long MAX_LOG_FILE_SIZE = 10L * 1024 * 1024;
    public static final long MAX_RULE_FILE_SIZE = 1L * 1024 * 1024;

    public static final int MAX_LOG_LINE_LENGTH = 4096;
    public static final int LOG_LINE_PREFIX_LENGTH = 256;

    private InputLimits() {
    }
}
