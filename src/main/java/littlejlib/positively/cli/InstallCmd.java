package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.engine.ConfigLoader;
import littlejlib.positively.ops.Setup;
import picocli.CommandLine.*;

@Command(name = "install", description = "init + install-hook + install-agent (this project; to install the program itself: self-install)")
public final class InstallCmd implements Callable<Integer> {

    @Option(names = "--force", description = "overwrite existing files")
    boolean force;

    @Option(names = "--agents", defaultValue = "auto", description = InstallAgentCmd.AGENTS_HELP)
    String agents;

    @Override
    public Integer call() throws IOException {
        return Setup.install(ConfigLoader.load(), force, agents);
    }
}
