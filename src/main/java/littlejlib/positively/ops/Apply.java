package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.cli.Out;
import littlejlib.positively.engine.ConfigLoader;
import littlejlib.positively.engine.Engine;
import littlejlib.positively.py.PyIO;
import littlejlib.positively.py.PyPath;

/** {@code positively apply}: rewrite framing, dry run unless --apply; every write is logged to positively-audit.md (upstream apply.py). */
public final class Apply {

    public static final String AUDIT_LOG = "positively-audit.md";

    private Apply() { }

    public static int run(List<String> args, boolean all, boolean write) {
        var cfg = ConfigLoader.load();
        var engine = new Engine(cfg);
        cfg.warnings().forEach(w -> Out.eprintln("WARN config: " + w));
        var paths = Walk.paths(engine, cfg.root(), all, args);
        Walk.hint(paths.size(), "processing");
        var total = 0;
        var audit = new ArrayList<String>();
        for (var p : PyPath.sorted(paths)) {
            String text;
            try {
                text = PyIO.readRaw(p);
            } catch (IOException e) {
                continue;
            }
            var r = engine.apply(p, text);
            if (r.count() == 0) continue;
            total += r.count();
            audit.add(PyPath.str(p) + ": framing x" + r.count());
            if (write) atomicWrite(p, r.text());
            else Out.println("[dry-run] would change " + PyPath.str(p) + " (framing x" + r.count() + ")");
        }
        if (write) {
            logAudit(audit, cfg.root().resolve(AUDIT_LOG), gitContext(cfg.root()));
            Out.println("\nApplied: " + total + " change(s) across files. Audit -> " + AUDIT_LOG);
        } else Out.println("\nDry-run: " + total + " change(s) across files. Pass --apply to write.");
        return 0;
    }

    public static Map<String, String> gitContext(Path root) {
        return Map.of("author", Git.stdout(root, 2, "config", "user.name").strip(),
                "branch", Git.stdout(root, 2, "branch", "--show-current").strip());
    }

    public static boolean logAudit(List<String> entries, Path log, Map<String, String> ctx) {
        if (entries.isEmpty()) return false;
        try {
            Files.createDirectories(log.toAbsolutePath().getParent());
            var meta = new ArrayList<String>();
            if (!ctx.getOrDefault("author", "").isEmpty()) meta.add("author=" + ctx.get("author"));
            if (!ctx.getOrDefault("branch", "").isEmpty()) meta.add("branch=" + ctx.get("branch"));
            var ts = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").format(ZonedDateTime.now(ZoneOffset.UTC));
            var text = new StringBuilder("\n## " + ts + (meta.isEmpty() ? "" : " (" + String.join(", ", meta) + ")") + "\n");
            for (var e : entries) text.append("- ").append(e).append('\n');
            PyIO.appendText(log, text.toString());
            return true;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Temp file in the same folder, then a replace: a crash mid-write leaves the original whole. POSIX mode bits are kept. */
    public static void atomicWrite(Path p, String text) {
        var dir = p.toAbsolutePath().getParent();
        Path tmp = null;
        try {
            tmp = Files.createTempFile(dir, ".positively-", ".tmp");
            Files.writeString(tmp, text, StandardCharsets.UTF_8);
            try {
                Files.setPosixFilePermissions(tmp, Files.getPosixFilePermissions(p));
            } catch (UnsupportedOperationException | IOException e) {
                // no POSIX modes here (Windows)
            }
            try {
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (tmp != null) try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
            throw new UncheckedIOException(e);
        }
    }
}
