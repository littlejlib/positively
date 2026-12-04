package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.cli.Out;
import littlejlib.positively.engine.*;
import littlejlib.positively.py.PyIO;
import littlejlib.positively.py.PyPath;
import littlejlib.positively.py.PyStr;

/** {@code positively check}: exit bits 1 framing, 2 blockers, 4 cautions (upstream check.py). */
public final class Check {

    private Check() { }

    public static int run(List<String> args, boolean all, boolean quiet, String since) {
        var cfg = ConfigLoader.load();
        var engine = new Engine(cfg);
        var scanner = new Scanner(engine);
        cfg.warnings().forEach(w -> Out.eprintln("WARN config: " + w));
        var paths = Walk.paths(engine, cfg.root(), all, args);
        Walk.hint(paths.size(), "scanning");
        int framing = 0, blockers = 0, cautions = 0;
        for (var p : PyPath.sorted(paths)) {
            var rep = scanner.scanPath(p);
            if (!rep.any()) continue;
            if (since != null && !since.isEmpty()) dropPreexisting(scanner, rep, p, since);
            for (var v : rep.framing()) {
                framing++;
                if (!quiet) Out.println("FRAMING " + PyPath.str(p) + ":" + v.line() + ": '" + v.match() + "' -> '" + v.replacement() + "'");
            }
            blockers += report("BLOCKER", rep.blockers(), p, quiet);
            cautions += report("CAUTION", rep.cautions(), p, quiet);
        }
        Out.println("\nScanned " + paths.size() + " file(s): " + framing + " framing, " + blockers + " blocker(s), " + cautions + " caution(s)");
        return (framing > 0 ? 1 : 0) | (blockers > 0 ? 2 : 0) | (cautions > 0 ? 4 : 0);
    }

    static int report(String kind, List<Finding> findings, Path p, boolean quiet) {
        if (!quiet)
            for (var b : findings) {
                Out.println(kind + "[" + b.severity() + "] " + PyPath.str(p) + ":" + b.line() + ": " + b.label() + ": " + PyStr.strip(b.match()));
                Out.println("    -> " + b.suggestion());
            }
        return findings.size();
    }

    /** Keeps only the blockers and cautions the change adds: a finding on a byte-identical line at {@code ref} is dropped once. */
    static void dropPreexisting(Scanner scanner, Report rep, Path p, String ref) {
        var parent = p.getParent() == null ? Path.of("") : p.getParent();
        var base = Git.run(parent, 3600, "show", ref + ":./" + PyPath.name(p));
        if (base == null) return;
        List<String> newLines;
        try {
            newLines = PyStr.splitlines(PyIO.readText(p), false);
        } catch (IOException e) {
            return;
        }
        var baseLines = PyStr.splitlines(base, false);
        var old = scanner.scanText(p, base);
        rep.blockers(keepNew(old.blockers(), baseLines, rep.blockers(), newLines));
        rep.cautions(keepNew(old.cautions(), baseLines, rep.cautions(), newLines));
    }

    static List<Finding> keepNew(List<Finding> old, List<String> baseLines, List<Finding> now, List<String> newLines) {
        var seen = new HashMap<List<String>, Integer>();
        for (var f : old) seen.merge(key(f, baseLines), 1, Integer::sum);
        var kept = new ArrayList<Finding>();
        for (var f : now) {
            var k = key(f, newLines);
            if (seen.getOrDefault(k, 0) > 0) seen.merge(k, -1, Integer::sum);
            else kept.add(f);
        }
        return kept;
    }

    static List<String> key(Finding f, List<String> lines) {
        var src = f.line() > 0 && f.line() <= lines.size() ? lines.get(f.line() - 1) : "";
        return List.of(f.label(), f.match(), src);
    }
}
