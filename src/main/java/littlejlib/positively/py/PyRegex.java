package littlejlib.positively.py;

import module java.base;

/** Compiles a Python {@code re} pattern (str, Unicode) with Java's engine: word, space and boundary classes follow Python's definitions. */
public final class PyRegex {

    public static final int IGNORECASE = 1, MULTILINE = 2;

    static final String WC = "\\p{L}\\p{N}_", W = "[" + WC + "]", SC = "\\s\\x1c-\\x1f";
    static final String B = "(?:(?<=" + W + ")(?!" + W + ")|(?<!" + W + ")(?=" + W + "))";
    static final String NB = "(?:(?<=" + W + ")(?=" + W + ")|(?<!" + W + ")(?!" + W + "))";

    private PyRegex() { }

    public static Pattern compile(String py) {
        return compile(py, 0);
    }

    public static Pattern compile(String py, int flags) {
        var f = Pattern.UNIX_LINES;
        if ((flags & IGNORECASE) != 0) f |= Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
        if ((flags & MULTILINE) != 0) f |= Pattern.MULTILINE;
        return Pattern.compile(translate(py), f);
    }

    /** Python's re.escape: the characters it escapes, each with one backslash. */
    public static String escape(String s) {
        var out = new StringBuilder();
        for (var c : s.toCharArray()) {
            if ("()[]{}?*+-|^$\\.&~# \t\n\r\u000b\f".indexOf(c) >= 0) out.append('\\');
            out.append(c);
        }
        return out.toString();
    }

    static String translate(String p) {
        var out = new StringBuilder();
        var inClass = false;
        for (var i = 0; i < p.length(); i++) {
            var c = p.charAt(i);
            if (c == '\\' && i + 1 < p.length()) {
                var e = p.charAt(++i);
                out.append(inClass ? inClassEscape(e) : escapeOutside(e));
            } else if (inClass) {
                if (c == ']') inClass = false;
                out.append(c == '[' || c == '&' ? "\\" + c : String.valueOf(c));
            } else if (c == '[') {
                inClass = true;
                out.append(c);
                if (i + 1 < p.length() && p.charAt(i + 1) == '^') out.append(p.charAt(++i));
                if (i + 1 < p.length() && p.charAt(i + 1) == ']') { out.append("\\]"); i++; }
            } else if (p.startsWith("(?P<", i)) {
                out.append("(?<");
                i += 3;
            } else if (p.startsWith("(?P=", i)) {
                var end = p.indexOf(')', i);
                out.append("\\k<").append(p, i + 4, end).append('>');
                i = end;
            } else out.append(c);
        }
        return out.toString();
    }

    static String escapeOutside(char e) {
        return switch (e) {
            case 'b' -> B;
            case 'B' -> NB;
            case 'w' -> W;
            case 'W' -> "[^" + WC + "]";
            case 's' -> "[" + SC + "]";
            case 'S' -> "[^" + SC + "]";
            case 'Z' -> "\\z";
            default -> "\\" + e;
        };
    }

    static String inClassEscape(char e) {
        return switch (e) {
            case 'w' -> WC;
            case 's' -> SC;
            case 'b' -> "\\x08";
            default -> "\\" + e;
        };
    }
}
