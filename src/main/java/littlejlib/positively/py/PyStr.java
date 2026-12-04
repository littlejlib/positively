package littlejlib.positively.py;

import module java.base;

/** Python's str semantics where they differ from Java's: whitespace, splitlines, and the case predicates. */
public final class PyStr {

    private PyStr() { }

    public static boolean isSpace(int c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c) || c == 0x85;
    }

    static boolean isLineBreak(char c) {
        return c == '\n' || c == '\r' || c == 0x0b || c == 0x0c || c == 0x1c || c == 0x1d || c == 0x1e
                || c == 0x85 || c == 0x2028 || c == 0x2029;
    }

    public static String strip(String s) {
        return rstrip(lstrip(s));
    }

    public static String lstrip(String s) {
        var i = 0;
        while (i < s.length() && isSpace(s.charAt(i))) i++;
        return s.substring(i);
    }

    public static String rstrip(String s) {
        var i = s.length();
        while (i > 0 && isSpace(s.charAt(i - 1))) i--;
        return s.substring(0, i);
    }

    public static List<String> splitlines(String s, boolean keepEnds) {
        var out = new ArrayList<String>();
        int i = 0, start = 0, n = s.length();
        while (i < n) {
            var c = s.charAt(i);
            if (!isLineBreak(c)) { i++; continue; }
            var eol = c == '\r' && i + 1 < n && s.charAt(i + 1) == '\n' ? i + 2 : i + 1;
            out.add(s.substring(start, keepEnds ? eol : i));
            start = i = eol;
        }
        if (start < n) out.add(s.substring(start));
        return out;
    }

    public static int count(String s, char c) {
        var n = 0;
        for (var i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    static boolean upper(int c) { return Character.isUpperCase(c); }
    static boolean lower(int c) { return Character.isLowerCase(c); }
    static boolean title(int c) { return Character.isTitleCase(c); }
    static boolean cased(int c) { return upper(c) || lower(c) || title(c); }

    public static boolean isUpper(String s) {
        var cased = false;
        for (var c : s.codePoints().toArray()) {
            if (lower(c) || title(c)) return false;
            if (upper(c)) cased = true;
        }
        return cased;
    }

    public static boolean isTitle(String s) {
        boolean cased = false, prevCased = false;
        for (var c : s.codePoints().toArray()) {
            if (upper(c) || title(c)) {
                if (prevCased) return false;
                prevCased = cased = true;
            } else if (lower(c)) {
                if (!prevCased) return false;
                prevCased = cased = true;
            } else prevCased = false;
        }
        return cased;
    }

    public static String toTitle(String s) {
        var out = new StringBuilder();
        var prevCased = false;
        for (var c : s.codePoints().toArray()) {
            if (prevCased) out.append(Character.toString(c).toLowerCase(Locale.ROOT));
            else out.appendCodePoint(Character.toTitleCase(c));
            prevCased = cased(c);
        }
        return out.toString();
    }

    public static String toUpper(String s) {
        return s.toUpperCase(Locale.ROOT);
    }

    public static String lowerAll(String s) {
        return s.toLowerCase(Locale.ROOT);
    }

    public static boolean firstIsUpper(String s) {
        return !s.isEmpty() && isUpper(Character.toString(s.codePointAt(0)));
    }

    public static String capFirst(String s) {
        if (s.isEmpty()) return s;
        var first = Character.charCount(s.codePointAt(0));
        return toUpper(s.substring(0, first)) + s.substring(first);
    }

    public static int compare(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            int ca = a.codePointAt(i), cb = b.codePointAt(j);
            if (ca != cb) return Integer.compare(ca, cb);
            i += Character.charCount(ca);
            j += Character.charCount(cb);
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }

    public static String rep(char c, int n) {
        return String.valueOf(c).repeat(n);
    }
}
