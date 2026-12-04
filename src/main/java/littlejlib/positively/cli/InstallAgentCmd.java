package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.engine.ConfigLoader;
import littlejlib.positively.ops.Setup;
import picocli.CommandLine.*;

@Command(name = "install-agent", description = "register agent instructions (AI harnesses)")
public final class InstallAgentCmd implements Callable<Integer> {

    static final String AGENTS_HELP = "'auto' (default): write files only for harnesses already in this project, plus AGENTS.md (Codex CLI, opencode, …); 'all': every known harness; or a comma list: agents, claude, gemini, cursor, kilo, windsurf, cline";

    @Option(names = "--agents", defaultValue = "auto", description = AGENTS_HELP)
    String agents;

    @Override
    public Integer call() throws IOException {
        return Setup.installAgents(ConfigLoader.load().root(), agents);
    }
}
