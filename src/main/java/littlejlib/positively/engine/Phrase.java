package littlejlib.positively.engine;

import java.util.regex.Pattern;

import lombok.Data;
import lombok.experimental.Accessors;

/** A negative phrase or word, its positive replacement, and once compiled its pattern (label = the Python pattern text). */
@Data
@Accessors(fluent = true)
public final class Phrase {
    String neg;
    String pos;
    Pattern pattern;
    String label;
}
