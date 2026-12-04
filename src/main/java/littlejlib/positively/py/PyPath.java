package littlejlib.positively.py;

import module java.base;

/** pathlib semantics: suffix, parts, the "." components a PurePath drops, its sort order, and expanduser. */
public final class PyPath {

    static final boolean WINDOWS = File.separatorChar == '\\';

    private PyPath() { }

    public static String name(Path p) {
        var f = p.getFileName();
        return f == null ? "" : f.toString();
    }

    public static String suffix(Path p) {
        var name = name(p);
        var i = name.lastIndexOf('.');
        return i > 0 && i < name.length() - 1 ? name.substring(i) : "";
    }

    public static List<String> parts(Path p) {
        var out = new ArrayList<String>();
        if (p.getRoot() != null) out.add(p.getRoot().toString());
        for (var n : p) if (!n.toString().isEmpty()) out.add(n.toString());
        return out;
    }

    /** {@code Path(s)}: the "." components dropped; an empty path stands for ".". */
    public static Path of(String s) {
        return clean(Path.of(s));
    }

    public static Path clean(Path p) {
        var out = p.getRoot() == null ? Path.of("") : p.getRoot();
        for (var n : p) if (!n.toString().equals(".") && !n.toString().isEmpty()) out = out.resolve(n.toString());
        return out;
    }

    public static String str(Path p) {
        var s = p.toString();
        return s.isEmpty() ? "." : s;
    }

    public static final Comparator<Path> ORDER = (a, b) -> {
        var x = normParts(a);
        var y = normParts(b);
        for (var i = 0; i < Math.min(x.length, y.length); i++) {
            var c = PyStr.compare(x[i], y[i]);
            if (c != 0) return c;
        }
        return Integer.compare(x.length, y.length);
    };

    static String[] normParts(Path p) {
        var s = str(p);
        return WINDOWS ? s.toLowerCase(Locale.ROOT).split("\\\\", -1) : s.split("/", -1);
    }

    public static List<Path> sorted(Collection<Path> paths) {
        var out = new ArrayList<>(paths);
        out.sort(ORDER);
        return out;
    }

    public static String expanduser(String s) {
        if (!s.startsWith("~")) return s;
        var i = 1;
        while (i < s.length() && s.charAt(i) != '/' && (!WINDOWS || s.charAt(i) != '\\')) i++;
        if (i != 1) return s;
        return System.getProperty("user.home") + s.substring(1);
    }

    public static Path home() {
        return Path.of(System.getProperty("user.home"));
    }

    public static boolean globMatches(String name, String suffix) {
        return WINDOWS ? name.toLowerCase(Locale.ROOT).endsWith(suffix) : name.endsWith(suffix);
    }
}
