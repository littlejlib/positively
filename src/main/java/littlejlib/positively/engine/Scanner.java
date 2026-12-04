package littlejlib.positively.engine;

import module java.base;
import littlejlib.positively.py.PyIO;
import littlejlib.positively.py.PyPath;
import littlejlib.positively.py.PyRegex;
import littlejlib.positively.py.PyStr;

import static littlejlib.positively.engine.Engine.INLINE_CODE;

/** The scan side of upstream engine.py: prose units, framing, blockers and cautions. */
public final class Scanner {

    static final Pattern STRING_LIT = PyRegex.compile("\"[^\"\\n]*\"|'[^'\\n]*'");
    static final Set<String> TRIVIAL = Set.of("", "#", "//", "/*", "*/");

    final Engine engine;

    public Scanner(Engine engine) {
        this.engine = engine;
    }

    public List<Segment> proseUnits(Path p, String text) {
        if (engine.isProse(p)) return markdownProse(text);
        if (engine.isSource(p)) return sourceComments(p, text);
        return List.of();
    }

    static Segment seg(int s, int e, String t) {
        return new Segment().start(s).end(e).text(t);
    }

    static List<Segment> markdownProse(String text) {
        var out = new ArrayList<Segment>();
        var fence = new Fence();
        var buf = new StringBuilder();
        int start = 0, pos = 0;
        for (var line : PyStr.splitlines(text, true)) {
            var wasIn = fence.in;
            if (fence.toggles(line)) {
                if (!wasIn && !buf.isEmpty()) {
                    out.add(seg(start, pos, buf.toString()));
                    buf.setLength(0);
                }
                if (wasIn && !fence.in) start = pos + line.length();
            } else if (!fence.in) {
                if (buf.isEmpty()) start = pos;
                buf.append(line);
            }
            pos += line.length();
        }
        if (!buf.isEmpty()) out.add(seg(start, pos, buf.toString()));
        return out;
    }

    static List<Segment> sourceComments(Path p, String text) {
        var out = new ArrayList<Segment>();
        for (var pat : Comments.of(p))
            pat.matcher(text).results().filter(m -> !TRIVIAL.contains(PyStr.strip(m.group())))
                    .forEach(m -> out.add(seg(m.start(), m.end(), m.group())));
        return out;
    }

    static String maskInlineCode(String s) {
        return INLINE_CODE.matcher(s).replaceAll(m -> PyStr.rep(' ', m.group().length()));
    }

    static int lineAt(String text, int offset) {
        return PyStr.count(text.substring(0, offset), '\n') + 1;
    }

    public List<Framing> scanFraming(Path p, String text) {
        var out = new ArrayList<Framing>();
        for (var u : proseUnits(p, text))
            for (var h : engine.findMatches(maskInlineCode(u.text())))
                out.add(new Framing().path(PyPath.str(p)).line(lineAt(text, u.start() + h.start()))
                        .match(h.match()).replacement(h.replacement()).label(h.label()));
        return out;
    }

    List<Finding> find(List<Rule> rules, Path p, String text, int offset, String scan) {
        var out = new ArrayList<Finding>();
        for (var r : rules)
            r.pattern().matcher(scan).results().forEach(m -> out.add(new Finding().path(PyPath.str(p))
                    .line(lineAt(text, offset + m.start())).match(m.group()).label(r.label())
                    .severity(r.severity()).suggestion(r.suggestion())));
        return out;
    }

    public List<Finding> scanBlockers(Path p, String text) {
        return find(engine.cfg.blockerPatterns(), p, text, 0, text);
    }

    public List<Finding> scanCautions(Path p, String text) {
        var rules = engine.cfg.cautionPatterns();
        if (engine.isScript(p)) return find(rules, p, text, 0, text);
        var out = new ArrayList<Finding>();
        var covered = new ArrayList<Segment>();
        for (var u : proseUnits(p, text)) {
            covered.add(u);
            out.addAll(find(rules, p, text, u.start(), maskInlineCode(u.text())));
        }
        if (engine.isSource(p) && !engine.isProse(p)) {
            var m = STRING_LIT.matcher(text);
            while (m.find()) {
                var s = m.start();
                if (covered.stream().anyMatch(c -> c.start() <= s && s < c.end())) continue;
                out.addAll(find(rules, p, text, s, m.group()));
            }
        }
        return out;
    }

    public Report scanPath(Path p) {
        if (engine.shouldSkip(p) || !Files.isRegularFile(p)) return new Report();
        try {
            return scanText(p, PyIO.readText(p));
        } catch (IOException e) {
            return new Report();
        }
    }

    public Report scanText(Path p, String text) {
        var rep = new Report();
        var processed = false;
        if (engine.isProse(p) || engine.isSource(p)) {
            rep.framing(scanFraming(p, text));
            processed = true;
        }
        if (engine.isSource(p)) {
            rep.blockers(scanBlockers(p, text));
            processed = true;
        }
        if (processed) rep.cautions(scanCautions(p, text));
        return rep;
    }
}
