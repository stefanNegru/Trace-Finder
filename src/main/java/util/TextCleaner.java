package util;

public final class TextCleaner {

    private TextCleaner() {
    }

    public static String clean(String value) {
        StringBuilder result = new StringBuilder();

        value.codePoints().forEach(codePoint -> {
            int type = Character.getType(codePoint);

            if (type != Character.FORMAT
                    && type != Character.CONTROL) {
                result.appendCodePoint(codePoint);
            }
        });

        int start = 0;
        int end = result.length();

        while (start < end) {
            int codePoint = result.codePointAt(start);

            if (!isWhitespace(codePoint)) {
                break;
            }

            start += Character.charCount(codePoint);
        }

        while (start < end) {
            int codePoint = result.codePointBefore(end);

            if (!isWhitespace(codePoint)) {
                break;
            }

            end -= Character.charCount(codePoint);
        }

        return result.substring(start, end);
    }

    private static boolean isWhitespace(int codePoint) {
        return Character.isWhitespace(codePoint)
            || Character.isSpaceChar(codePoint);
    }
}
