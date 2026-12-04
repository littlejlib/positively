package littlejlib.positively.cli;

import module java.base;
import jarrunner.jr.apputils.Install;
import jarrunner.jr.apputils.JrApp;
import picocli.CommandLine.*;

@Command(name = "self-install", description = "Install this positively.exe for this user (on PATH, no administrator rights).",
        footer = {
            "",
            "  curl.exe -fLo positively.exe https://github.com/littlejlib/positively/releases/latest/download/positively.exe",
            "  .\\positively.exe self-install",
            "",
            "Copies the exe to %LOCALAPPDATA%\\Programs\\positively and puts that folder first on your user PATH",
            "(a new terminal sees it). Running it again repairs the install. Update later with: positively update"
        })
public final class SelfInstallCmd implements Callable<Integer> {

    @Option(names = "--no-path", description = "Do not touch the user PATH.")
    boolean noPath;

    @Option(names = "--dir", paramLabel = "<folder>", description = "Install into this folder instead of the standard one.")
    Path dir;

    @Override
    public Integer call() {
        if (JrApp.exe().isEmpty()) {
            Out.eprintln("positively: self-install runs from positively.exe, not from a jar. Download it: "
                    + "https://github.com/littlejlib/positively/releases/latest/download/positively.exe");
            return 1;
        }
        var install = Install.app("positively").displayName("positively")
                .description("positive-framing enforcement for prose and comments").menuShortcut(false).onPath(!noPath);
        var r = (dir == null ? install : install.installDir(dir.toAbsolutePath())).run();
        r.problems().forEach(p -> Out.eprintln("positively: " + p));
        if (!r.ok() || r.command() == null) return 1;
        Out.println("positively is installed in " + r.command().getParent() + (noPath ? "" : ". Open a new terminal to use it."));
        return 0;
    }
}
