package littlejlib.positively.engine;

import datapotter.datahelper.Data;

/** A prose unit: absolute start and end offsets into the text, and the text itself. */
@Data
public final class Segment extends Segment_A {
    int start;
    int end;
    String text;
}
