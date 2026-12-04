package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.cli.Out;
import littlejlib.positively.engine.Engine;
import littlejlib.positively.py.PyPath;

/** The files a check or apply run covers: the whole repo, or the given files and directories (upstream _iter_paths). */
public final class Walk {

    public static final int HINT_THRESHOLD = 5000;

    private Walk() { }

    public static List<Path> paths(Engine e, Path repo, boolean all, List<String> args) {
        var out = new ArrayList<Path>();
        if (all) return tree(e, repo);
        for (var a : args) {
            var p = PyPath.of(a);
            var real = p.toString().isEmpty() ? Path.of(".") : p;
            if (Files.isDirectory(real)) out.addAll(tree(e, p));
            else if (Files.isRegularFile(real)) out.add(p);
        }
        return out;
    }

    static List<Path> tree(Engine e, Path dir) {
        var out = new ArrayList<Path>();
        var start = dir.toString().isEmpty() ? Path.of(".") : dir;
        try {
            Files.walkFileTree(start, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    var p = PyPath.clean(f);
                    if (Files.isRegularFile(f) && !e.shouldSkip(p) && e.isProcessable(p)) out.add(p);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path f, IOException x) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException x) {
            // an unreadable tree yields what was found so far, as rglob does
        }
        return out;
    }

    public static void hint(int n, String verb) {
        if (n > HINT_THRESHOLD)
            Out.eprintln("HINT: " + verb + " " + n + " files. Add heavy directories "
                    + "(vendored code, sample corpora, build output) to `skip` in .positively.toml to make `--all` runs much faster.");
    }
}
