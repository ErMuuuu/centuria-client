package dev.freebuff.launcher.modrinth;

/**
 * Matcher for the version predicates Fabric mods declare in
 * {@code fabric.mod.json} ({@code depends}/{@code breaks}) — e.g.
 * {@code ">=1.20.1"}, {@code "~1.21.1"}, {@code "1.21.x"},
 * {@code ">=1.20 <1.21"} and {@code ">=1.20 || 1.19.4"}.
 *
 * <p>Only the numeric part of a version is compared (prerelease suffixes
 * such as {@code -rc1} are ignored), which is what mod compatibility
 * decisions need in practice.</p>
 */
public final class VersionRange {

    private VersionRange() {
    }

    /** @return true when {@code version} satisfies {@code spec}. */
    public static boolean matches(String spec, String version) {
        if (spec == null) {
            return true;
        }
        String trimmed = spec.trim();
        if (trimmed.isEmpty() || "*".equals(trimmed)) {
            return true;
        }
        // Statements are OR-joined with "||", conditions inside one are
        // AND-joined by whitespace or commas.
        for (String alternative : trimmed.split("\\|\\|")) {
            if (andMatches(alternative.trim(), version)) {
                return true;
            }
        }
        return false;
    }

    private static boolean andMatches(String statement, String version) {
        if (statement.isEmpty() || "*".equals(statement)) {
            return true;
        }
        for (String token : statement.split("[,\\s]+")) {
            if (token.isBlank()) {
                continue;
            }
            if (!single(token, version)) {
                return false;
            }
        }
        return true;
    }

    private static boolean single(String token, String version) {
        if (token.startsWith(">=")) {
            return cmp(version, token.substring(2)) >= 0;
        }
        if (token.startsWith("<=")) {
            return cmp(version, token.substring(2)) <= 0;
        }
        if (token.startsWith(">")) {
            return cmp(version, token.substring(1)) > 0;
        }
        if (token.startsWith("<")) {
            return cmp(version, token.substring(1)) < 0;
        }
        if (token.startsWith("=")) {
            return cmp(version, token.substring(1)) == 0;
        }
        if (token.startsWith("~")) {
            String base = token.substring(1);
            return cmp(version, base) >= 0 && cmp(version, bumpMinor(base)) < 0;
        }
        if (token.startsWith("^")) {
            String base = token.substring(1);
            return cmp(version, base) >= 0 && cmp(version, bumpMajor(base)) < 0;
        }
        // Wildcards: "1.21.x", "1.21.*", "1.20.x".
        String wildcard = token.endsWith(".*") ? token.substring(0, token.length() - 2)
                : token.endsWith(".x") ? token.substring(0, token.length() - 2) : null;
        if (wildcard != null) {
            String base = wildcard.replaceAll("\\.+$", "");
            return cmp(version, base) >= 0 && cmp(version, bumpLast(base)) < 0;
        }
        if (token.endsWith("x") && token.length() > 1 && token.charAt(token.length() - 2) == '.') {
            String base = token.substring(0, token.length() - 2);
            return cmp(version, base) >= 0 && cmp(version, bumpLast(base)) < 0;
        }
        // Bare version: an exact match (1.21 is a real Minecraft release).
        return cmp(version, token) == 0;
    }

    /** "1.21.1" → "1.22"; "1.21" → "1.22"; "1" → "2". */
    private static String bumpMinor(String base) {
        int[] parts = numeric(base);
        if (parts.length <= 1) {
            return String.valueOf((parts.length == 0 ? 0 : parts[0]) + 1);
        }
        return parts[0] + "." + (parts[1] + 1);
    }

    /** "1.21.1" → "2"; "0.5" → "0.6" (semver caret behaviour). */
    private static String bumpMajor(String base) {
        int[] parts = numeric(base);
        if (parts.length == 0) {
            return "1";
        }
        if (parts[0] > 0) {
            return String.valueOf(parts[0] + 1);
        }
        int minor = parts.length > 1 ? parts[1] : 0;
        return "0." + (minor + 1);
    }

    /** "1.21.1" → "1.21.2"; "1.21" → "1.22". */
    private static String bumpLast(String base) {
        int[] parts = numeric(base);
        if (parts.length == 0) {
            return "1";
        }
        if (parts.length == 1) {
            return String.valueOf(parts[0] + 1);
        }
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                result.append('.');
            }
            result.append(i == parts.length - 1 ? parts[i] + 1 : parts[i]);
        }
        return result.toString();
    }

    /** Numeric comparison of two versions (missing components count as 0). */
    public static int cmp(String left, String right) {
        int[] a = numeric(left);
        int[] b = numeric(right);
        int count = Math.max(a.length, b.length);
        for (int i = 0; i < count; i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) {
                return Integer.compare(x, y);
            }
        }
        return 0;
    }

    private static int[] numeric(String version) {
        if (version == null || version.isBlank()) {
            return new int[0];
        }
        String cleaned = version.trim();
        int cut = cleaned.indexOf('-');
        if (cut < 0) {
            cut = cleaned.indexOf('+');
        }
        if (cut > 0) {
            cleaned = cleaned.substring(0, cut);
        }
        String[] tokens = cleaned.split("\\.");
        int[] values = new int[tokens.length];
        int count = 0;
        for (String token : tokens) {
            String digits = token.replaceAll("[^0-9].*$", "");
            if (digits.isEmpty()) {
                continue;
            }
            try {
                values[count++] = Integer.parseInt(digits);
            } catch (NumberFormatException ignored) {
                break;
            }
        }
        return java.util.Arrays.copyOf(values, count);
    }
}
