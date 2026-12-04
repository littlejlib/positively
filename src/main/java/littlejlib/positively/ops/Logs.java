package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.cli.Out;
import littlejlib.positively.engine.*;
import littlejlib.positively.py.*;

import static littlejlib.positively.engine.Engine.INLINE_CODE;

/** {@code positively logs}: scan Claude Code and Codex transcripts, and with --apply rewrite their assistant text JSON-safely (upstream logs.py). */
public final class Logs {

    static final int FRESH_FILE_SECONDS = 600;

    final Engine engine;

    public Logs(Engine engine) {
        this.engine = engine;
    }

    public static int run(boolean apply, boolean force, String project, String claudeDir, String codexDir) {
        var cfg = ConfigLoader.load();
        var logs = new Logs(new Engine(cfg));
        var claude = claudeDir.isEmpty() ? defaultClaudeDir() : PyPath.of(claudeDir);
        var codex = codexDir.isEmpty() ? defaultCodexDir() : PyPath.of(codexDir);
        var files = transcripts(claude, codex, project);
        Out.println("Scanning " + files.size() + " transcript file(s) (claude: " + PyPath.str(claude) + ", codex: " + PyPath.str(codex) + ")");
        int total = 0, changed = 0, skipped = 0;
        for (var p : files) {
            var findings = logs.scan(p);
            if (findings.isEmpty()) continue;
            total += findings.size();
            findings.forEach(f -> Out.println("FRAMING " + f.path() + ":" + f.line() + ": '" + f.match() + "' -> '" + f.replacement() + "'"));
            if (!apply) continue;
            if (!force && live(p)) skipped++;
            else if (logs.rewrite(p, force) > 0) changed++;
        }
        if (!apply) {
            Out.println("\nFound " + total + " framing finding(s) across " + files.size() + " file(s). Pass --apply to rewrite (assistant text only; originals archived).");
            return 0;
        }
        var summary = "\nRewrote " + total + " finding(s) in " + changed + " file(s); originals archived as *.positively.bak";
        if (skipped > 0) summary += "; skipped " + skipped + " live file(s) modified in the last " + FRESH_FILE_SECONDS / 60
                + " minutes (close running CLIs or pass --force)";
        Out.println(summary);
        return 0;
    }

    public static Path defaultClaudeDir() { return PyPath.home().resolve(".claude").resolve("projects"); }

    public static Path defaultCodexDir() { return PyPath.home().resolve(".codex").resolve("sessions"); }

    public static boolean projectMatches(String path, String filter) {
        if (filter.isEmpty()) return true;
        var candidates = new ArrayList<String>(List.of(filter, PyPath.str(PyPath.of(PyPath.expanduser(filter)))));
        for (var c : List.copyOf(candidates)) candidates.add(c.replace("/", "-"));
        return candidates.stream().anyMatch(c -> !c.isEmpty() && path.contains(c));
    }

    public static List<Path> transcripts(Path claude, Path codex, String filter) {
        var out = new ArrayList<Path>();
        for (var base : Arrays.asList(claude, codex)) {
            if (base == null || !Files.isDirectory(base)) continue;
            var found = new ArrayList<Path>();
            try (var s = Files.walk(base)) {
                s.skip(1).filter(p -> PyPath.globMatches(PyPath.name(p), ".jsonl")).forEach(found::add);
            } catch (IOException | UncheckedIOException e) {
                // what was found so far
            }
            for (var p : PyPath.sorted(found)) if (projectMatches(p.toString(), filter)) out.add(p);
        }
        return out;
    }

    static List<String> lines(Path p) throws IOException {
        var text = PyIO.readText(p);
        var l = new ArrayList<>(List.of(text.split("\n", -1)));
        if (!l.isEmpty() && l.getLast().isEmpty()) l.removeLast();
        return l;
    }

    public List<Framing> scan(Path p) {
        var out = new ArrayList<Framing>();
        List<String> lines;
        try {
            lines = lines(p);
        } catch (IOException e) {
            return out;
        }
        for (var i = 0; i < lines.size(); i++) {
            Object obj;
            try {
                obj = PyJson.loads(lines.get(i));
            } catch (IOException e) {
                continue;
            }
            for (var text : Transcript.texts(obj))
                for (var seg : prose(text))
                    for (var h : engine.findMatches(INLINE_CODE.matcher(seg).replaceAll(m -> PyStr.rep(' ', m.group().length()))))
                        out.add(new Framing().path(PyPath.name(p)).line(i + 1).match(h.match()).replacement(h.replacement()));
        }
        return out;
    }

    static List<String> prose(String text) {
        var out = new ArrayList<String>();
        var pos = 0;
        var m = INLINE_CODE.matcher(text);
        while (m.find()) {
            if (m.start() > pos) out.add(text.substring(pos, m.start()));
            pos = m.end();
        }
        if (pos < text.length()) out.add(text.substring(pos));
        return out;
    }

    static boolean live(Path p) {
        try {
            return Instant.now().toEpochMilli() - Files.getLastModifiedTime(p).toMillis() < FRESH_FILE_SECONDS * 1000L;
        } catch (IOException e) {
            return false;
        }
    }

    /** Substitutions written (0 when skipped or unchanged); the original is kept once as {@code <name>.positively.bak}. */
    public int rewrite(Path p, boolean force) {
        List<String> raw;
        try {
            raw = lines(p);
            if (!force && live(p)) return 0;
        } catch (IOException e) {
            return 0;
        }
        var out = new ArrayList<String>();
        var total = 0;
        for (var line : raw) {
            try {
                var obj = PyJson.loads(line);
                total += Transcript.rewrite(obj, engine);
                out.add(PyJson.dumps(obj));
            } catch (IOException e) {
                out.add(line);
            }
        }
        if (total == 0) return 0;
        try {
            var backup = p.resolveSibling(PyPath.name(p) + ".positively.bak");
            if (!Files.exists(backup)) Files.copy(p, backup, StandardCopyOption.COPY_ATTRIBUTES);
            PyIO.writeText(p, String.join("\n", out) + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return total;
    }
}
