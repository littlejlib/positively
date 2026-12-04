package littlejlib.positively.py;

import module java.base;
import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.core.json.JsonReadFeature;

/** {@code json.loads} into Map / List / String / Long / BigInteger / Double / Boolean / null, and {@code json.dumps(ensure_ascii=False)}. */
public final class PyJson {

    static final JsonFactory FACTORY = JsonFactory.builder().enable(JsonReadFeature.ALLOW_NON_NUMERIC_NUMBERS).build();

    private PyJson() { }

    public static Object loads(String s) throws IOException {
        try (var p = FACTORY.createParser(s)) {
            if (p.nextToken() == null) throw new JsonParseException(p, "no value");
            var v = Tree.read(p);
            if (p.nextToken() != null) throw new JsonParseException(p, "extra data");
            return v;
        }
    }

    public static String dumps(Object v) {
        var out = new StringBuilder();
        write(out, v);
        return out.toString();
    }

    static void write(StringBuilder out, Object v) {
        switch (v) {
            case null -> out.append("null");
            case Boolean b -> out.append(b ? "true" : "false");
            case String s -> string(out, s);
            case Double d -> out.append(PyFloat.repr(d));
            case Number n -> out.append(n.toString());
            case Map<?, ?> m -> {
                out.append('{');
                var first = true;
                for (var e : m.entrySet()) {
                    if (!first) out.append(", ");
                    first = false;
                    string(out, String.valueOf(e.getKey()));
                    out.append(": ");
                    write(out, e.getValue());
                }
                out.append('}');
            }
            case List<?> l -> {
                out.append('[');
                for (var i = 0; i < l.size(); i++) {
                    if (i > 0) out.append(", ");
                    write(out, l.get(i));
                }
                out.append(']');
            }
            default -> string(out, v.toString());
        }
    }

    static void string(StringBuilder out, String s) {
        out.append('"');
        for (var c : s.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        out.append('"');
    }
}
