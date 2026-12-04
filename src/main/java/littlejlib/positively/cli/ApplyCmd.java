package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.ops.Apply;
import picocli.CommandLine.*;

@Command(name = "apply", description = "auto-reverse negative framing")
public final class ApplyCmd implements Callable<Integer> {

    @Parameters(arity = "0..*", paramLabel = "paths", description = "files or dirs to process")
    List<String> paths = new ArrayList<>();

    @Option(names = "--all", description = "process the whole repo")
    boolean all;

    @Option(names = "--apply", description = "actually write files (default is dry-run)")
    boolean apply;

    @Override
    public Integer call() {
        return Apply.run(paths, all, apply);
    }
}
