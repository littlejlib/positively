package littlejlib.positively.engine;

import datapotter.datahelper.Data;

/** One blocker or caution match. */
@Data
public final class Finding extends Finding_A {
    String path;
    int line;
    String match;
    String label;
    String severity;
    String suggestion;
}
