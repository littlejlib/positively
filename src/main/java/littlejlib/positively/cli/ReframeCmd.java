package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.engine.ConfigLoader;
import littlejlib.positively.engine.Engine;
import littlejlib.positively.py.PyIO;
import picocli.CommandLine.*;

@Command(name = "reframe", description = "rewrite text into positive framing (prompt hygiene)")
public final class ReframeCmd implements Callable<Integer> {

    @Parameters(arity = "0..*", paramLabel = "text", description = "text to reframe (reads stdin when piped)")
    List<String> text = new ArrayList<>();

    @Option(names = "--stdin", description = "read text from stdin even when it is a tty")
    boolean stdin;

    @Override
    public Integer call() throws IOException {
        var engine = new Engine(ConfigLoader.load());
        String in;
        if (!text.isEmpty()) in = String.join(" ", text);
        else if (stdin || !stdinIsTty()) in = PyIO.universal(PyIO.decode(System.in.readAllBytes()));
        else {
            Out.eprintln("usage: positively reframe <text>  (or pipe text via stdin)");
            return 1;
        }
        var out = new ArrayList<String>();
        for (var line : in.split("\n", -1)) out.add(engine.reverseOutsideInlineCode(line).text());
        Out.print(String.join("\n", out) + (in.endsWith("\n") ? "" : "\n"));
        return 0;
    }

    static boolean stdinIsTty() {
        var c = System.console();
        return c != null && c.isTerminal();
    }
}
