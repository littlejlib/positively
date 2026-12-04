package littlejlib.positively.cli;

import module java.base;
import jarrunner.jr.apputils.UpdateResult;
import jarrunner.jr.apputils.Updater;
import picocli.CommandLine.*;

@Command(name = "update", description = "Move positively.exe to the newest release.",
        footer = { "", "--check only says whether a newer release exists: exit 0 current, 10 newer, 1 error." })
public final class UpdateCmd implements Callable<Integer> {

    @Option(names = "--check", description = "Only say whether a newer release exists; install nothing.")
    boolean check;

    @Override
    public Integer call() {
        var r = check ? Updater.check() : Updater.update();
        Out.println(r.message());
        if (r.status() == UpdateResult.Status.NEWER) return check ? 10 : 1;
        return r.ok() ? 0 : 1;
    }
}
