package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.py.PyIO;

/** git run as a child process, its stdout captured (UTF-8, universal newlines), its stderr discarded. */
public final class Git {

    private Git() { }

    /** The output, or null when git could not run, timed out or exited non-zero. */
    public static String run(Path cwd, long timeoutSeconds, String... args) {
        var cmd = new ArrayList<String>();
        cmd.add("git");
        cmd.addAll(List.of(args));
        try {
            var p = new ProcessBuilder(cmd).directory(cwd.toString().isEmpty() ? null : cwd.toFile())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectInput(ProcessBuilder.Redirect.from(new File(File.separatorChar == '\\' ? "NUL" : "/dev/null"))).start();
            var out = CompletableFuture.supplyAsync(() -> {
                try {
                    return p.getInputStream().readAllBytes();
                } catch (IOException e) {
                    return new byte[0];
                }
            });
            if (!p.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return null;
            }
            var text = PyIO.universal(PyIO.decode(out.join()));
            return p.exitValue() == 0 ? text : null;
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** The output even when git exits non-zero (empty when it could not run). */
    public static String stdout(Path cwd, long timeoutSeconds, String... args) {
        var s = run(cwd, timeoutSeconds, args);
        return s == null ? "" : s;
    }
}
