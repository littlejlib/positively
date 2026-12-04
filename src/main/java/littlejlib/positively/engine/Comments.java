package littlejlib.positively.engine;

import module java.base;
import littlejlib.positively.py.PyPath;
import littlejlib.positively.py.PyRegex;

import static littlejlib.positively.py.PyRegex.MULTILINE;

/** Comment and docstring patterns per file type (upstream engine._COMMENT_RE). */
final class Comments {

    private Comments() { }

    static final Pattern
            HASH = PyRegex.compile("#.*$", MULTILINE),
            SLASHES = PyRegex.compile("//.*$", MULTILINE),
            BLOCK = PyRegex.compile("/\\*[\\s\\S]*?\\*/"),
            DOC3 = PyRegex.compile("\"\"\"[\\s\\S]*?\"\"\""),
            DOC1 = PyRegex.compile("'''[\\s\\S]*?'''"),
            DNL = PyRegex.compile("\\bdnl\\b.*$", MULTILINE),
            HTML = PyRegex.compile("<!--[\\s\\S]*?-->"),
            DASHES = PyRegex.compile("--.*$", MULTILINE),
            LUA_BLOCK = PyRegex.compile("--\\[\\[[\\s\\S]*?\\]\\]"),
            VIM = PyRegex.compile("^\\s*\".*$", MULTILINE);

    static final Map<String, List<Pattern>> BY_KEY = table();

    static Map<String, List<Pattern>> table() {
        var t = new HashMap<String, List<Pattern>>();
        var cLike = List.of(SLASHES, BLOCK);
        for (var k : List.of(".c", ".h", ".js", ".java", ".rs", ".go", ".ts", ".tsx", ".jsx", ".swift", ".kt", ".scss")) t.put(k, cLike);
        for (var k : List.of(".sh", ".rb", ".yaml", ".yml", ".toml", ".r", "Makefile", "Dockerfile", "Gemfile", "Justfile")) t.put(k, List.of(HASH));
        t.put(".py", List.of(HASH, DOC3, DOC1));
        t.put(".m4", List.of(HASH, DNL));
        t.put(".php", List.of(SLASHES, HASH, BLOCK));
        t.put(".css", List.of(BLOCK));
        t.put(".html", List.of(HTML));
        t.put(".htm", List.of(HTML));
        t.put(".sql", List.of(DASHES, BLOCK));
        t.put(".lua", List.of(DASHES, LUA_BLOCK));
        t.put(".vim", List.of(VIM));
        return Map.copyOf(t);
    }

    static List<Pattern> of(Path p) {
        var byName = BY_KEY.get(PyPath.name(p));
        if (byName != null) return byName;
        return BY_KEY.getOrDefault(PyPath.suffix(p).toLowerCase(Locale.ROOT), List.of());
    }
}
