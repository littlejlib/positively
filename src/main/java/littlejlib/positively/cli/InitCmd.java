package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.engine.ConfigLoader;
import littlejlib.positively.ops.Setup;
import picocli.CommandLine.Command;

@Command(name = "init", description = "write a .positively.toml template to the current repo")
public final class InitCmd implements Callable<Integer> {

    @Override
    public Integer call() throws IOException {
        return Setup.init(ConfigLoader.load());
    }
}
