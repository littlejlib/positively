package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.cli.Out;

/** What a block of code printed through {@link Out}. */
final class Capture implements AutoCloseable {

    final ByteArrayOutputStream out = new ByteArrayOutputStream(), err = new ByteArrayOutputStream();

    Capture() {
        Out.redirect(new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    String out() { return out.toString(StandardCharsets.UTF_8); }

    String err() { return err.toString(StandardCharsets.UTF_8); }

    @Override
    public void close() {
        Out.reset();
    }
}
