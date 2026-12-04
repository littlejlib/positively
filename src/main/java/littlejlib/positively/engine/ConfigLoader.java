package littlejlib.positively.engine;

import module java.base;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.dataformat.toml.TomlFactory;
import littlejlib.positively.py.PyIO;
import littlejlib.positively.py.PyRegex;
import littlejlib.positively.py.Tree;

import static littlejlib.positively.py.PyStr.lowerAll;

/** Finds the project root and its .positively.toml, and merges the file into the built-ins (upstream config.py). */
public final class ConfigLoader {

    static final Set<String> KNOWN_KEYS = Set.of("phrases", "words", "exclusions", "string_exclusions", "technical_terms",
            "skip", "prose_exts", "source_exts", "blockers", "cautions");

    private ConfigLoader() { }

    public static String template() {
        return PyIO.resource("config-template.toml");
    }

    public static Path findRoot() {
        var env = System.getenv("POSITIVELY_ROOT");
        if (env != null && !env.isEmpty()) return Path.of(env);
        var cwd = Path.of("").toAbsolutePath();
        for (var c = cwd; c != null; c = c.getParent())
            if (Files.exists(c.resolve(".positively.toml")) || Files.exists(c.resolve("positively.toml")) || Files.exists(c.resolve(".git")))
                return c;
        return cwd;
    }

    static Path findConfig(Path root) {
        var env = System.getenv("POSITIVELY_CONFIG");
        if (env != null && !env.isEmpty()) return Files.isRegularFile(Path.of(env)) ? Path.of(env) : null;
        for (var name : List.of(".positively.toml", "positively.toml"))
            if (Files.isRegularFile(root.resolve(name))) return root.resolve(name);
        return null;
    }

    public static Config load() {
        return loadAt(findRoot());
    }

    public static Config loadAt(Path root) {
        var cfg = Config.at(root);
        var path = findConfig(root);
        if (path == null) return cfg;
        cfg.configPath(path);
        Map<String, Object> data;
        try (var p = new TomlFactory().createParser(Files.readAllBytes(path))) {
            p.nextToken();
            data = asMap(Tree.read(p));
        } catch (IOException | RuntimeException e) {
            cfg.warnings().add("could not parse " + path + ": " + parseError(e) + "; using defaults");
            return cfg;
        }
        merge(cfg, data);
        return cfg;
    }

    static String parseError(Exception e) {
        if (!(e instanceof JsonProcessingException j)) return String.valueOf(e.getMessage());
        var loc = j.getLocation();
        return j.getOriginalMessage().strip() + (loc == null ? "" : " (at line " + loc.getLineNr() + ", column " + loc.getColumnNr() + ")");
    }

    static void merge(Config cfg, Map<String, Object> data) {
        var w = cfg.warnings();
        for (var key : data.keySet()) if (!KNOWN_KEYS.contains(key)) w.add("unknown config key '" + key + "' (ignored)");
        if (data.get("phrases") instanceof Map<?, ?> m) {
            var map = new ArrayList<>(Patterns.PHRASE_MAP);
            m.forEach((k, v) -> {
                var neg = String.valueOf(k);
                if (accept(w, "phrase", neg, v)) {
                    map.removeIf(p -> lowerAll(p.neg()).equals(lowerAll(neg)));
                    map.add(Patterns.phrase(neg, (String) v));
                }
            });
            cfg.phraseMap(map);
        }
        if (data.get("words") instanceof Map<?, ?> m) {
            var map = new LinkedHashMap<>(Patterns.WORD_MAP);
            m.forEach((k, v) -> {
                if (accept(w, "word", String.valueOf(k), v)) map.put(String.valueOf(k), (String) v);
            });
            cfg.wordMap(map);
        }
        if (data.get("exclusions") instanceof List<?> l) cfg.identifierExclusions(union(Patterns.IDENTIFIER_EXCLUSIONS, l));
        if (data.get("string_exclusions") instanceof List<?> l) cfg.stringExclusions(union(Patterns.STRING_EXCLUSIONS, l));
        if (data.get("technical_terms") instanceof List<?> l) cfg.technicalTerms(union(Patterns.TECHNICAL_TERMS, l));
        if (data.get("skip") instanceof List<?> l) cfg.skipParts(union(Patterns.SKIP_PARTS, l));
        if (data.get("prose_exts") instanceof List<?> l) cfg.proseExts(union(Patterns.PROSE_EXTS, l));
        if (data.get("source_exts") instanceof List<?> l) cfg.sourceExts(union(Patterns.SOURCE_EXTS, l));
        if (data.get("blockers") instanceof List<?> l) cfg.blockerPatterns(concat(Patterns.BLOCKER_PATTERNS, parseRules(l, "blocker", w)));
        if (data.get("cautions") instanceof List<?> l) cfg.cautionPatterns(concat(Patterns.CAUTION_PATTERNS, parseRules(l, "caution", w)));
        w.addAll(Patterns.validateMaps(cfg.phraseMap(), cfg.wordMap()));
    }

    static boolean accept(List<String> w, String kind, String neg, Object v) {
        var problem = !(v instanceof String pos) ? "replacement must be a string"
                : Patterns.SECRET_TERMS.contains(lowerAll(neg)) || Patterns.SECRET_TERMS.contains(lowerAll(pos)) ? "secret term may not be rewritten"
                : lowerAll(neg).equals(lowerAll(pos)) ? "maps to itself" : null;
        if (problem != null) w.add("ignored " + kind + " '" + neg + "': " + problem);
        return problem == null;
    }

    static List<Rule> parseRules(List<?> raw, String kind, List<String> w) {
        var out = new ArrayList<Rule>();
        for (var entry : raw) {
            if (!(entry instanceof Map<?, ?> m) || !m.containsKey("pattern")) {
                w.add("ignored " + kind + ": missing 'pattern' key");
                continue;
            }
            var pattern = String.valueOf(m.get("pattern"));
            try {
                out.add(new Rule().pattern(PyRegex.compile(pattern)).label(str(m, "label", ""))
                        .severity(str(m, "severity", "medium")).suggestion(str(m, "suggestion", "")));
            } catch (PatternSyntaxException e) {
                w.add("ignored " + kind + ": invalid regex '" + pattern + "': " + e.getDescription());
            }
        }
        return out;
    }

    static String str(Map<?, ?> m, String key, String dflt) {
        return m.containsKey(key) ? String.valueOf(m.get(key)) : dflt;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object o) throws IOException {
        if (o instanceof Map<?, ?> m) return (Map<String, Object>) m;
        throw new IOException("expected a table of keys");
    }

    static Set<String> union(Set<String> base, List<?> extra) {
        var out = new LinkedHashSet<>(base);
        for (var e : extra) if (e instanceof String s) out.add(s);
        return out;
    }

    static <T> List<T> concat(List<T> a, List<T> b) {
        var out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }
}
