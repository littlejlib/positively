package littlejlib.positively.engine;

import datapotter.datahelper.Data;

/** One framing rewrite the engine would make. */
@Data
public final class Framing extends Framing_A {
    String path;
    int line;
    String match;
    String replacement;
    String label;
}
