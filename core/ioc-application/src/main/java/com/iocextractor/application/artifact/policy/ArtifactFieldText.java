package com.iocextractor.application.artifact.policy;

/** Classifies text for artifact policies that distinguish empty from populated values. */
public final class ArtifactFieldText {

    private ArtifactFieldText() {
    }

    /**
     * Treats null, the empty string and strings consisting entirely of Unicode whitespace
     * as empty. Java's four legacy information separators also count as whitespace.
     * Other code points, including zero-width space, count as content.
     *
     * @param value nullable field value in its original spelling
     * @return whether the value supplies no content under an empty-field policy
     */
    public static boolean isEmpty(String value) {
        if (value == null) {
            return true;
        }
        for (int offset = 0; offset < value.length();) {
            int codePoint = value.codePointAt(offset);
            if (!isWhitespace(codePoint)) {
                return false;
            }
            offset += Character.charCount(codePoint);
        }
        return true;
    }

    private static boolean isWhitespace(int codePoint) {
        // Keep the field policy stable across JDK Unicode data updates.
        return switch (codePoint) {
            case 0x0009, 0x000A, 0x000B, 0x000C, 0x000D,
                 0x001C, 0x001D, 0x001E, 0x001F, 0x0020, 0x0085, 0x00A0,
                 0x1680, 0x2028, 0x2029, 0x202F, 0x205F, 0x3000 -> true;
            default -> codePoint >= 0x2000 && codePoint <= 0x200A;
        };
    }
}
