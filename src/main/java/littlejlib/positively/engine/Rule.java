package littlejlib.positively.engine;

import java.util.regex.Pattern;

import lombok.Data;
import lombok.experimental.Accessors;

/** A detection-only pattern: a blocker or a caution. */
@Data
@Accessors(fluent = true)
public final class Rule {
    Pattern pattern;
    String label;
    String severity;
    String suggestion;
}
