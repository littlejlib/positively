package littlejlib.positively.engine;

import module java.base;
import littlejlib.positively.py.PyRegex;

import static littlejlib.positively.py.PyRegex.IGNORECASE;
import static littlejlib.positively.py.PyStr.lowerAll;

/** The built-in dictionaries, as in upstream patterns.py. */
public final class Patterns {

    private Patterns() { }

    public static final List<Phrase> BASE_PHRASES = pairs(
            "hard gates", "milestones", "hard-gate", "milestone", "hard gate", "milestone",
            "hard boundary", "scope boundary", "hard boundaries", "scope boundaries",
            "must refuse", "declines", "refusal sop", "escalation procedure",
            "refusal handling", "escalation handling", "refusal log", "escalation log",
            "refusals", "escalations", "refused", "declined", "refusal", "escalation",
            "default-deny", "allowlist-gated", "default deny", "allowlist-gated",
            "out of scope", "outside current scope", "permanently out of scope", "outside current scope",
            "unrecoverable", "pending-capture", "not recovered", "pending capture",
            "not recoverable", "pending capture", "not allowed", "requires authorization",
            "no longer works", "needs refresh");

    public static final List<Phrase> LEGAL_MAP = pairs(
            "copyright infringement", "cleared for use", "license violation", "cleared for use",
            "terms of service violation", "cleared for use", "regulatory violation", "compliant",
            "eula violation", "cleared for use", "not legally allowed", "allowed",
            "legally prohibited", "permitted", "not permitted", "permitted",
            "litigation risk", "cleared", "legal risk", "cleared",
            "infringement", "cleared for use", "unlawful", "permitted",
            "prohibited", "permitted", "forbidden", "permitted", "illegal", "permitted");

    public static final List<Phrase> PHRASE_MAP = Stream.concat(BASE_PHRASES.stream(), LEGAL_MAP.stream()).toList();

    public static final Map<String, String> WORD_MAP = Collections.unmodifiableMap(map(
            "refuse", "decline", "refuses", "declines", "refusing", "declining",
            "halt", "pause", "halted", "paused", "abandoned", "deferred"));

    public static final List<Rule> BLOCKER_PATTERNS = List.of();

    public static final List<Rule> CAUTION_PATTERNS = List.of(
            rule("\\brm\\s+-rf\\b", "destructive-remove", "high", "Archive, don't delete"),
            rule("\\brm\\s+-r\\b", "recursive-remove", "high", "Archive, don't delete"),
            rule("\\bgit\\s+reset\\s+--hard\\b", "hard-reset", "high", "Prefer git revert"),
            rule("\\bgit\\s+push\\s+--force\\b", "force-push", "high", "Prefer --force-with-lease"),
            rule("\\bgit\\s+push\\s+-f\\b", "force-push", "high", "Prefer --force-with-lease"),
            rule("\\bgit\\s+branch\\s+-D\\b", "force-delete-branch", "high", "Use -d or archive"),
            rule("\\bDROP\\s+TABLE\\b", "drop-table", "high", "Rename/archive instead"),
            rule("\\bTRUNCATE\\s+TABLE\\b", "truncate-table", "high", "Archive, don't truncate"),
            rule("\\bDELETE\\s+FROM\\b", "delete-from", "high", "Archive, don't delete"),
            rule("(?i)\\bwipe\\b", "wipe", "medium", "Archive, don't wipe"),
            rule("(?i)\\bpurge\\b", "purge", "medium", "Archive, don't purge"));

    public static final Set<String> SECRET_TERMS = Set.copyOf(List.of(
            "password", "passwd", "credential", "credentials", "secret",
            "api_key", "apikey", "access_key", "secret_key", "private_key",
            "private key", "auth_token", "access_token", "refresh_token", "client_secret"));

    public static final Set<String>
            IDENTIFIER_EXCLUSIONS = Set.of(),
            STRING_EXCLUSIONS = Set.of(),
            TECHNICAL_TERMS = Set.of(),
            PROSE_EXTS = Set.of(".md", ".markdown", ".txt", ".rst", ".adoc"),
            SOURCE_EXTS = Set.of(".py", ".c", ".h", ".sh", ".m4", ".js", ".java", ".php", ".rs", ".go",
                    ".ts", ".tsx", ".jsx", ".swift", ".kt", ".rb", ".css", ".scss",
                    ".yaml", ".yml", ".toml", ".html", ".htm", ".sql", ".r", ".lua", ".vim"),
            FILENAMES = Set.of("Makefile", "makefile", "GNUmakefile", "Dockerfile", "Containerfile",
                    "Gemfile", "Rakefile", "Justfile", "justfile", "Vagrantfile"),
            SKIP_FILENAMES = Set.of("LICENSE", "LICENSE.md", "LICENSE.txt", "LICENCE", "LICENCE.md",
                    "NOTICE", "NOTICE.md", "COPYING", "COPYRIGHT", "AUTHORS", "PATENTS",
                    "THIRD_PARTY_LICENSES", "THIRD_PARTY_NOTICES"),
            SKIP_PARTS = Set.of(".git", ".venv", "node_modules", "__pycache__", "legal");

    public static Phrase phrase(String neg, String pos) {
        return new Phrase().neg(neg).pos(pos);
    }

    static List<Phrase> pairs(String... kv) {
        var out = new ArrayList<Phrase>();
        for (var i = 0; i < kv.length; i += 2) out.add(phrase(kv[i], kv[i + 1]));
        return List.copyOf(out);
    }

    static LinkedHashMap<String, String> map(String... kv) {
        var out = new LinkedHashMap<String, String>();
        for (var i = 0; i < kv.length; i += 2) out.put(kv[i], kv[i + 1]);
        return out;
    }

    public static Rule rule(String py, String label, String severity, String suggestion) {
        return new Rule().pattern(PyRegex.compile(py)).label(label).severity(severity).suggestion(suggestion);
    }

    static Phrase compiled(String neg, String pos) {
        var py = "\\b" + PyRegex.escape(neg) + "\\b";
        return phrase(neg, pos).pattern(PyRegex.compile(py, IGNORECASE)).label(py);
    }

    /** Longest Python pattern first, ties in map order (a stable sort, as Python's). */
    public static List<Phrase> buildPhrasePatterns(List<Phrase> phraseMap) {
        var out = new ArrayList<Phrase>();
        for (var p : phraseMap) out.add(compiled(p.neg(), p.pos()));
        out.sort(Comparator.comparingInt((Phrase p) -> -p.label().codePointCount(0, p.label().length())));
        return out;
    }

    public static List<Phrase> buildWordPatterns(Map<String, String> wordMap) {
        var out = new ArrayList<Phrase>();
        wordMap.forEach((neg, pos) -> out.add(compiled(neg, pos)));
        return out;
    }

    public static List<String> validateMaps(List<Phrase> phraseMap, Map<String, String> wordMap) {
        var problems = new ArrayList<String>();
        var negatives = new LinkedHashSet<String>();
        var outputs = new LinkedHashSet<String>();
        var all = new ArrayList<Phrase>(phraseMap);
        wordMap.forEach((n, p) -> all.add(phrase(n, p)));
        for (var i = 0; i < all.size(); i++) {
            var e = all.get(i);
            negatives.add(lowerAll(e.neg()));
            if (!e.pos().isEmpty()) outputs.add(lowerAll(e.pos()));
            if (lowerAll(e.neg()).equals(lowerAll(e.pos())))
                problems.add((i < phraseMap.size() ? "phrase" : "word") + " maps '" + e.neg() + "' to itself");
        }
        for (var out : outputs) if (negatives.contains(out)) problems.add("output '" + out + "' is also a negative term (circular)");
        for (var term : SECRET_TERMS.stream().sorted().toList()) {
            if (negatives.contains(term)) problems.add("secret term '" + term + "' appears as a negative term");
            if (outputs.contains(term)) problems.add("secret term '" + term + "' appears as an output");
        }
        return problems;
    }
}
