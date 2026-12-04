package littlejlib.positively.engine;

import datapotter.datahelper.Data;

/** A rewrite found at absolute offsets in a text. */
@Data
public final class Hit extends Hit_A {
    int start;
    int end;
    String match;
    String replacement;
    String label;
}
