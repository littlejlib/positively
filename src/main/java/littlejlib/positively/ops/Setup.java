package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.cli.Out;
import littlejlib.positively.engine.*;
import littlejlib.positively.py.PyIO;

/** init, self-test, install-hook, install-agent, install and new (upstream cli.py). */
public final class Setup {

    private Setup() { }

    public static int init(Config cfg) throws IOException {
        var target = cfg.root().resolve(".positively.toml");
        if (Files.exists(target)) {
            Out.eprintln(target + " already exists (keeping it)");
            return 0;
        }
        PyIO.writeText(target, ConfigLoader.template());
        Out.println("Wrote " + target);
        return 0;
    }

    public static List<String> mapProblems(Config cfg) {
        return Patterns.validateMaps(cfg.phraseMap(), cfg.wordMap());
    }

    /** Applying the maps twice to every negative term changes nothing. */
    public static boolean idempotent(Config cfg) {
        var sample = String.join(" ", cfg.phraseMap().stream().map(Phrase::neg).toList()) + " " + String.join(" ", cfg.wordMap().keySet());
        var engine = new Engine(cfg);
        var once = engine.reverse(sample).text();
        return once.equals(engine.reverse(once).text());
    }

    public static int selfTest() {
        return selfTest(ConfigLoader.load());
    }

    public static int selfTest(Config cfg) {
        var problems = mapProblems(cfg);
        var idempotent = idempotent(cfg);
        problems.forEach(p -> Out.println("FAIL map: " + p));
        if (!idempotent) Out.println("FAIL idempotence: applying the map twice changed the output");
        if (!problems.isEmpty() || !idempotent) return 1;
        Out.println("OK: maps valid and idempotent");
        return 0;
    }

    public static String bundledHook() {
        return PyIO.resource("pre-commit-hook.sh");
    }

    public static int installHook(Config cfg, boolean force) throws IOException {
        var hooks = cfg.root().resolve(".git").resolve("hooks");
        if (!Files.isDirectory(hooks)) {
            Out.eprintln("warning: not a git repository (no .git/hooks) — hook not installed");
            return 0;
        }
        var dst = hooks.resolve("pre-commit");
        if (Files.exists(dst) && !force) {
            Out.eprintln("pre-commit hook already exists — pass --force to overwrite.");
            return 0;
        }
        Files.writeString(dst, bundledHook(), StandardCharsets.UTF_8);
        try {
            Files.setPosixFilePermissions(dst, PosixFilePermissions.fromString("rwxr-xr-x"));
        } catch (UnsupportedOperationException e) {
            // Windows: git for Windows runs hooks without a mode bit
        }
        Out.println("Installed: " + dst);
        return 0;
    }

    public static int installAgents(Path root, String spec) throws IOException {
        Set<Harness> targets;
        try {
            targets = Agents.resolve(root, spec);
        } catch (IllegalArgumentException e) {
            Out.eprintln("error: " + e.getMessage());
            return 1;
        }
        var detected = Agents.detect(root);
        Out.println(detected.isEmpty() ? "No existing harnesses detected" : "Detected harnesses: " + Agents.keys(detected));
        var changed = Agents.install(root, targets);
        if (changed.isEmpty()) {
            Out.println("Agent instructions already up to date for: " + Agents.keys(targets));
            return 0;
        }
        changed.forEach(p -> Out.println("Wrote " + p));
        Out.println("Agent instructions installed for: " + Agents.keys(targets));
        Out.println("Tip: commit the positively files (AGENTS.md, CLAUDE.md, …) so every agent and CI run gets them.");
        return 0;
    }

    public static int install(Config cfg, boolean force, String spec) throws IOException {
        init(cfg);
        installHook(cfg, force);
        installAgents(cfg.root(), spec);
        Out.println("Verify anytime with: positively doctor");
        return 0;
    }

    public static int newProject(String path, String spec, boolean force) throws IOException {
        var target = Path.of(path).toAbsolutePath().normalize();
        Files.createDirectories(target);
        target = target.toRealPath();
        if (!Files.exists(target.resolve(".git"))) {
            if (Git.run(target, 10, "init") != null) Out.println("Initialized git repository in " + target);
            else Out.eprintln("warning: could not run `git init` — continuing without it");
        }
        var cfg = Config.at(target);
        init(cfg);
        installHook(cfg, force);
        var rc = installAgents(target, spec);
        Out.println("\nFresh project ready in " + target);
        Out.println("Next: add files, then run `positively check --all` before committing.");
        return rc;
    }
}
