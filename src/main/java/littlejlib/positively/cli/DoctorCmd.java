package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.ops.Doctor;
import picocli.CommandLine.*;

@Command(name = "doctor", description = "health check: config, hook, agent files")
public final class DoctorCmd implements Callable<Integer> {

    @Option(names = "--fix", description = "auto-heal stale/missing hooks and agent files")
    boolean fix;

    @Override
    public Integer call() throws IOException {
        return Doctor.run(fix);
    }
}
