package littlejlib.positively.engine;

import littlejlib.positively.py.PyStr;

/** Markdown fenced-code state across lines: a ``` or ~~~ line opens a fence, the same three characters close it. */
final class Fence {

    boolean in;
    String chars = "";

    /** True when the line is a fence line (it opened or closed a fence, or is a fence line inside another fence). */
    boolean toggles(String line) {
        var s = PyStr.lstrip(line);
        if (!s.startsWith("```") && !s.startsWith("~~~")) return false;
        if (!in) {
            in = true;
            chars = s.substring(0, 3);
        } else if (s.substring(0, 3).equals(chars)) in = false;
        return true;
    }
}
