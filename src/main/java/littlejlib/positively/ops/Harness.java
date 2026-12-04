package littlejlib.positively.ops;

import module java.base;

/** The AI coding CLIs positively writes instructions for, in output order (upstream agents.HARNESSES). */
public enum Harness {
    AGENTS("agents", "AGENTS.md (Codex CLI, opencode, Kilo, Amp, Goose, …)",
            r -> exists(r, "AGENTS.md") || exists(r, "opencode.json") || exists(r, "opencode.jsonc"), List.of("AGENTS.md"), List.of()),
    CLAUDE("claude", "Claude Code (CLAUDE.md + .claude/commands/positively.md)",
            r -> exists(r, "CLAUDE.md") || dir(r, ".claude"), List.of("CLAUDE.md"), List.of(".claude/commands/positively.md")),
    GEMINI("gemini", "Gemini CLI (GEMINI.md)", r -> exists(r, "GEMINI.md") || dir(r, ".gemini"), List.of("GEMINI.md"), List.of()),
    CURSOR("cursor", "Cursor (.cursor/rules/positively.mdc)",
            r -> dir(r, ".cursor") || Files.isRegularFile(r.resolve(".cursorrules")), List.of(), List.of(".cursor/rules/positively.mdc")),
    KILO("kilo", "Kilo (.kilo/command/enforce-positive-framing.md)", r -> dir(r, ".kilo"), List.of(), List.of(".kilo/command/enforce-positive-framing.md")),
    WINDSURF("windsurf", "Windsurf (.windsurf/rules/positively.md)", r -> dir(r, ".windsurf"), List.of(), List.of(".windsurf/rules/positively.md")),
    CLINE("cline", "Cline (.clinerules/positively.md)", r -> dir(r, ".clinerules"), List.of(), List.of(".clinerules/positively.md"));

    static final Map<String, String> ALIASES = Map.of("codex", "agents", "opencode", "agents", "claude-code", "claude", "gemini-cli", "gemini");

    public final String key, label;
    final Predicate<Path> detector;
    /** Memory files that get the marker-delimited section; fully generated command or rule files. */
    final List<String> sections, managed;

    Harness(String key, String label, Predicate<Path> detector, List<String> sections, List<String> managed) {
        this.key = key;
        this.label = label;
        this.detector = detector;
        this.sections = sections;
        this.managed = managed;
    }

    static boolean exists(Path root, String name) {
        return Files.exists(root.resolve(name));
    }

    static boolean dir(Path root, String name) {
        return Files.isDirectory(root.resolve(name));
    }

    public static Optional<Harness> named(String key) {
        return Arrays.stream(values()).filter(h -> h.key.equals(key)).findFirst();
    }

    public static String keys() {
        return String.join(", ", Arrays.stream(values()).map(h -> h.key).toList());
    }

    public boolean detected(Path root) {
        return detector.test(root);
    }

    /** The text of a managed file: front matter for the Claude command and the Cursor rule, then the instruction. */
    String managedText(String rel) {
        var text = Agents.instruction();
        if (this == CLAUDE) return "---\ndescription: Keep work moving forward (positive framing)\n---\n\n" + text;
        if (this == CURSOR) return "---\ndescription: Keep work moving forward (positive framing)\nglobs: *\nalwaysApply: true\n---\n\n" + text;
        return text;
    }
}
