package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.ops.Setup;
import picocli.CommandLine.Command;

@Command(name = "self-test", description = "validate maps + idempotence")
public final class SelfTestCmd implements Callable<Integer> {

    @Override
    public Integer call() {
        return Setup.selfTest();
    }
}
