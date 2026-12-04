package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.ops.Logs;
import picocli.CommandLine.*;

@Command(name = "logs", description = "scan/rewrite AI CLI session transcripts (Claude Code, Codex)")
public final class LogsCmd implements Callable<Integer> {

    @Option(names = "--apply", description = "rewrite assistant text JSON-safely (originals archived)")
    boolean apply;

    @Option(names = "--force", description = "also rewrite transcripts modified in the last 10 minutes")
    boolean force;

    @Option(names = "--project", defaultValue = "", description = "only transcripts whose path contains this substring")
    String project;

    @Option(names = "--claude-dir", defaultValue = "", description = "override Claude Code projects dir")
    String claudeDir;

    @Option(names = "--codex-dir", defaultValue = "", description = "override Codex sessions dir")
    String codexDir;

    @Override
    public Integer call() {
        return Logs.run(apply, force, project, claudeDir, codexDir);
    }
}
