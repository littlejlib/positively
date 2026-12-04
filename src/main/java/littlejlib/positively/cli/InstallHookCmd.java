package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.engine.ConfigLoader;
import littlejlib.positively.ops.Setup;
import picocli.CommandLine.*;

@Command(name = "install-hook", description = "install pre-commit hook")
public final class InstallHookCmd implements Callable<Integer> {

    @Option(names = "--force", description = "overwrite an existing hook")
    boolean force;

    @Override
    public Integer call() throws IOException {
        return Setup.installHook(ConfigLoader.load(), force);
    }
}
