package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.engine.Engine;
import littlejlib.positively.engine.Rewrite;

/** The assistant text inside one parsed transcript record: Claude Code and Codex formats (upstream logs._assistant_text_fields and _rewrite_record). */
final class Transcript {

    private Transcript() { }

    /** The container whose "content" holds assistant text, or null when the record is not assistant output. */
    @SuppressWarnings("unchecked")
    static Map<String, Object> holder(Object obj) {
        if (!(obj instanceof Map<?, ?> m)) return null;
        var rec = (Map<String, Object>) m;
        if ("assistant".equals(rec.get("type"))) return rec.get("message") instanceof Map<?, ?> msg ? (Map<String, Object>) msg : null;
        if ("response_item".equals(rec.get("type")) && rec.get("payload") instanceof Map<?, ?> p)
            return "message".equals(p.get("type")) && "assistant".equals(p.get("role")) ? (Map<String, Object>) p : null;
        if ("message".equals(rec.get("type")) && "assistant".equals(rec.get("role"))) return rec;
        return null;
    }

    static boolean isTextItem(Object item) {
        return item instanceof Map<?, ?> m && ("text".equals(m.get("type")) || "output_text".equals(m.get("type"))) && m.get("text") instanceof String;
    }

    static List<String> texts(Object obj) {
        var h = holder(obj);
        if (h == null) return List.of();
        return switch (h.get("content")) {
            case String s -> List.of(s);
            case List<?> l -> l.stream().filter(Transcript::isTextItem).map(i -> (String) ((Map<?, ?>) i).get("text")).toList();
            case null, default -> List.of();
        };
    }

    /** Rewrites the assistant text in place; the number of substitutions. */
    @SuppressWarnings("unchecked")
    static int rewrite(Object obj, Engine engine) {
        var h = holder(obj);
        if (h == null) return 0;
        var n = 0;
        if (h.get("content") instanceof String s) {
            var r = rewriteText(s, engine);
            if (r.count() > 0) h.put("content", r.text());
            n += r.count();
        } else if (h.get("content") instanceof List<?> l)
            for (var item : l)
                if (isTextItem(item)) {
                    var m = (Map<String, Object>) item;
                    var r = rewriteText((String) m.get("text"), engine);
                    if (r.count() > 0) m.put("text", r.text());
                    n += r.count();
                }
        return n;
    }

    static Rewrite rewriteText(String text, Engine engine) {
        var out = new ArrayList<String>();
        var count = 0;
        for (var line : text.split("\n", -1)) {
            var r = engine.reverseOutsideInlineCode(line);
            out.add(r.text());
            count += r.count();
        }
        return new Rewrite().text(String.join("\n", out)).count(count);
    }
}
