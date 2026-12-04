package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.ops.Setup;
import picocli.CommandLine.*;

@Command(name = "new", description = "scaffold a fresh project with positively wired in")
public final class NewCmd implements Callable<Integer> {

    @Parameters(arity = "0..1", defaultValue = ".", paramLabel = "path", description = "directory to create (default: current)")
    String path;

    @Option(names = "--agents", defaultValue = "all", description = "harnesses to wire (default: all)")
    String agents;

    @Option(names = "--force", description = "overwrite an existing git hook")
    boolean force;

    @Override
    public Integer call() throws IOException {
        return Setup.newProject(path, agents, force);
    }
}
