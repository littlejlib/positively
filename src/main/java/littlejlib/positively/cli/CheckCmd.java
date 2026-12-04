package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.ops.Check;
import picocli.CommandLine.*;

@Command(name = "check", description = "scan for negative framing and blockers",
        footer = { "", "Exit code bits: 1 framing, 2 blockers, 4 cautions (destructive intent); 0 is clean." })
public final class CheckCmd implements Callable<Integer> {

    @Parameters(arity = "0..*", paramLabel = "paths", description = "files or dirs to scan")
    List<String> paths = new ArrayList<>();

    @Option(names = "--all", description = "scan the whole repo")
    boolean all;

    @Option(names = { "--quiet", "-q" }, description = "only print summary")
    boolean quiet;

    @Option(names = "--since", paramLabel = "REF", description = "report only blockers/cautions added since git REF")
    String since;

    @Override
    public Integer call() {
        return Check.run(paths, all, quiet, since);
    }
}
