package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.Version;
import littlejlib.positively.cli.Out;
import littlejlib.positively.engine.*;
import littlejlib.positively.py.PyIO;

/** {@code positively doctor [--fix]}: config, maps, hook and agent files, healed where it can (upstream cli._doctor). */
public final class Doctor {

    private Doctor() { }

    public static int run(boolean fix) throws IOException {
        return run(ConfigLoader.load(), fix);
    }

    public static int run(Config cfg, boolean fix) throws IOException {
        var root = cfg.root();
        var cli = which("positively");
        Out.println("positively " + Version.number() + " · " + Version.runtime() + " · root " + root);
        Out.println("config: " + (cfg.configPath() != null ? cfg.configPath() : "none (built-in defaults)"));
        Out.println("cli: " + (cli != null ? cli : "positively not on PATH"));
        var issues = new ArrayList<String>();
        var healed = new ArrayList<String>();
        cfg.warnings().forEach(w -> issues.add("config: " + w));
        var problems = Setup.mapProblems(cfg);
        var idempotent = Setup.idempotent(cfg);
        if (!problems.isEmpty()) issues.add("self-test: map problems: " + String.join("; ", problems));
        if (!idempotent) issues.add("self-test: map is not idempotent");

        var hooks = root.resolve(".git").resolve("hooks");
        if (Files.isDirectory(hooks)) {
            var hook = hooks.resolve("pre-commit");
            var issue = !Files.exists(hook) ? "hook: .git/hooks/pre-commit missing"
                    : !Files.isExecutable(hook) ? "hook: .git/hooks/pre-commit not executable"
                    : !PyIO.readText(hook).equals(Setup.bundledHook()) ? "hook: content differs from this positively version (stale)" : null;
            if (issue != null) {
                issues.add(issue);
                if (fix) {
                    Setup.installHook(cfg, true);
                    healed.add("hook reinstalled");
                }
            }
        } else Out.println("hook: not a git repository — skipped");

        var agentStatus = Agents.status(root);
        agentStatus.forEach((name, list) -> list.forEach(fi -> issues.add("agents[" + name + "]: " + fi)));
        if (!agentStatus.isEmpty() && fix) {
            var targets = EnumSet.noneOf(Harness.class);
            agentStatus.keySet().forEach(k -> targets.add(Harness.named(k).orElseThrow()));
            Agents.install(root, targets);
            healed.add("agent files refreshed for: " + String.join(", ", agentStatus.keySet()));
        }

        if (fix && !healed.isEmpty()) return reverify(cfg, healed, problems.isEmpty() && idempotent);
        if (!issues.isEmpty()) {
            Out.println("");
            issues.forEach(i -> Out.println("ISSUE: " + i));
            Out.println("\nRun `positively doctor --fix` to auto-heal hook and agent-file issues.");
            return 1;
        }
        Out.println("\nOK: config, maps, hook, and agent files are healthy and current.");
        return 0;
    }

    static int reverify(Config cfg, List<String> healed, boolean mapsOk) throws IOException {
        var root = cfg.root();
        Out.println("");
        healed.forEach(h -> Out.println("FIXED: " + h));
        var remaining = new ArrayList<String>();
        cfg.warnings().forEach(w -> remaining.add("config: " + w));
        Agents.status(root).forEach((name, list) -> list.forEach(fi -> remaining.add("agents[" + name + "]: " + fi)));
        var hook = root.resolve(".git").resolve("hooks").resolve("pre-commit");
        if (Files.isDirectory(hook.getParent()) && (!Files.exists(hook) || !PyIO.readText(hook).equals(Setup.bundledHook())))
            remaining.add("hook: still not current after fix");
        if (!mapsOk) remaining.add("self-test: still failing after fix");
        if (remaining.isEmpty()) {
            Out.println("\nAll auto-healable issues resolved.");
            return 0;
        }
        Out.println("\nIssues needing manual attention:");
        remaining.forEach(r -> Out.println("  - " + r));
        Out.println("\nRecommendations:");
        Out.println("  - config: edit .positively.toml (see positively init for a template)");
        Out.println("  - self-test: check custom [phrases]/[words] maps for circular entries");
        return 1;
    }

    /** shutil.which: the first match on PATH, with PATHEXT on Windows. */
    static Path which(String name) {
        var windows = File.separatorChar == '\\';
        var exts = windows ? List.of(Objects.requireNonNullElse(System.getenv("PATHEXT"), ".COM;.EXE;.BAT;.CMD").split(";")) : List.of("");
        for (var dir : Objects.requireNonNullElse(System.getenv("PATH"), "").split(File.pathSeparator)) {
            if (dir.isEmpty()) continue;
            for (var ext : exts) {
                try {
                    var p = Path.of(dir, name + ext);
                    if (Files.isRegularFile(p) && (windows || Files.isExecutable(p))) return p;
                } catch (InvalidPathException e) {
                    // a malformed PATH entry
                }
            }
        }
        return null;
    }
}
