package littlejlib.positively.cli;

import module java.base;
import littlejlib.positively.py.PyIO;

/** Python's print to stdout and stderr: UTF-8, every "\n" written as the platform line separator. */
public final class Out {

    static PrintStream out = utf8(FileDescriptor.out), err = utf8(FileDescriptor.err);

    private Out() { }

    static PrintStream utf8(FileDescriptor fd) {
        return new PrintStream(new FileOutputStream(fd), false, StandardCharsets.UTF_8);
    }

    public static void install() {
        System.setOut(out);
        System.setErr(err);
    }

    public static void println(String s) {
        print(s + "\n");
    }

    public static void print(String s) {
        out.print(PyIO.toLinesep(s));
        out.flush();
    }

    public static void eprintln(String s) {
        err.print(PyIO.toLinesep(s + "\n"));
        err.flush();
    }

    /** For tests: capture what a command prints. */
    public static void redirect(PrintStream o, PrintStream e) {
        out = o;
        err = e;
    }

    public static void reset() {
        out = System.out;
        err = System.err;
    }
}
