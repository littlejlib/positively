package littlejlib.positively;

import module java.base;
import littlejlib.positively.cli.*;
import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(name = "positively", versionProvider = Main.class, mixinStandardHelpOptions = true,
        description = "Positive-framing enforcement: scan and rewrite negative compliance/escalation framing in prose, comments and docstrings.",
        subcommands = { CheckCmd.class, ApplyCmd.class, InitCmd.class, SelfTestCmd.class, DoctorCmd.class, InstallHookCmd.class,
                InstallAgentCmd.class, InstallCmd.class, NewCmd.class, LogsCmd.class, ReframeCmd.class,
                SelfInstallCmd.class, UpdateCmd.class })
public final class Main implements Callable<Integer>, CommandLine.IVersionProvider {

    public static void main(String[] args) {
        System.exit(run(args));
    }

    public static int run(String[] args) {
        Out.install();
        return commandLine().execute(args);
    }

    public static CommandLine commandLine() {
        return new CommandLine(new Main()).setAbbreviatedOptionsAllowed(true)
                .setOut(new PrintWriter(System.out, true)).setErr(new PrintWriter(System.err, true));
    }

    @Override
    public Integer call() {
        commandLine().usage(System.out);
        return 0;
    }

    @Override
    public String[] getVersion() {
        return new String[] { "positively " + Version.number() };
    }
}
