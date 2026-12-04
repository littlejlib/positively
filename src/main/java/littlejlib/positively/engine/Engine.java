package littlejlib.positively.engine;

import module java.base;
import littlejlib.positively.py.PyPath;
import littlejlib.positively.py.PyRegex;
import littlejlib.positively.py.PyStr;

/** The rewrite side of upstream engine.py: file classification, framing reversal, and the in-place rewrite of prose and comments. */
public final class Engine {

    public static final Pattern INLINE_CODE = PyRegex.compile("(`+).+?\\1");

    final Config cfg;

    public Engine(Config cfg) {
        this.cfg = cfg;
    }

    public Config config() {
        return cfg;
    }

    public boolean isProse(Path p) {
        return cfg.proseExts().contains(PyPath.suffix(p).toLowerCase(Locale.ROOT));
    }

    public boolean isSource(Path p) {
        return cfg.sourceExts().contains(PyPath.suffix(p).toLowerCase(Locale.ROOT)) || Patterns.FILENAMES.contains(PyPath.name(p));
    }

    public boolean isScript(Path p) {
        return Set.of(".sh", ".m4", ".sql").contains(PyPath.suffix(p).toLowerCase(Locale.ROOT)) || Patterns.FILENAMES.contains(PyPath.name(p));
    }

    public boolean isProcessable(Path p) {
        var s = PyPath.suffix(p).toLowerCase(Locale.ROOT);
        return cfg.proseExts().contains(s) || cfg.sourceExts().contains(s) || Patterns.FILENAMES.contains(PyPath.name(p));
    }

    public boolean shouldSkip(Path p) {
        if (Patterns.SKIP_FILENAMES.contains(PyPath.name(p))) return true;
        return PyPath.parts(p).stream().anyMatch(cfg.skipParts()::contains);
    }

    static String casePreserve(String repl, String match) {
        if (PyStr.isUpper(match)) return PyStr.toUpper(repl);
        if (PyStr.isTitle(match)) return PyStr.toTitle(repl);
        if (PyStr.firstIsUpper(match)) return PyStr.capFirst(repl);
        return repl;
    }

    static Rewrite subPreserve(Pattern pat, String repl, String text) {
        var n = new int[1];
        var out = pat.matcher(text).replaceAll(m -> {
            n[0]++;
            return Matcher.quoteReplacement(casePreserve(repl, m.group()));
        });
        return new Rewrite().text(out).count(n[0]);
    }

    public Rewrite reverse(String text) {
        var total = 0;
        var m = Masking.apply(text, cfg);
        text = m.text;
        for (var list : List.of(cfg.compiledPhrases(), cfg.compiledWords()))
            for (var p : list) {
                var r = subPreserve(p.pattern(), p.pos(), text);
                text = r.text();
                total += r.count();
            }
        return new Rewrite().text(m.unmask(text)).count(total);
    }

    /** Every rewrite reverse() would make, without overlaps: longest phrase first, then words; excluded spans skipped. */
    public List<Hit> findMatches(String text) {
        var excluded = Masking.spans(text, cfg);
        var consumed = new boolean[text.length()];
        var hits = new ArrayList<Hit>();
        var all = new ArrayList<>(cfg.compiledPhrases());
        all.addAll(cfg.compiledWords());
        for (var p : all) {
            var m = p.pattern().matcher(text);
            while (m.find()) {
                int s = m.start(), e = m.end();
                if (anyTrue(consumed, s, e) || excluded.stream().anyMatch(x -> !(e <= x[0] || s >= x[1]))) continue;
                hits.add(new Hit().start(s).end(e).match(m.group()).replacement(casePreserve(p.pos(), m.group())).label(p.label()));
                Arrays.fill(consumed, s, e, true);
            }
        }
        return hits;
    }

    static boolean anyTrue(boolean[] a, int s, int e) {
        for (var i = s; i < e; i++) if (a[i]) return true;
        return false;
    }

    public Rewrite reverseOutsideInlineCode(String line) {
        var out = new StringBuilder();
        int pos = 0, count = 0;
        var m = INLINE_CODE.matcher(line);
        while (m.find()) {
            var r = reverse(line.substring(pos, m.start()));
            out.append(r.text()).append(m.group());
            count += r.count();
            pos = m.end();
        }
        var r = reverse(line.substring(pos));
        return new Rewrite().text(out.append(r.text()).toString()).count(count + r.count());
    }

    public Rewrite apply(Path p, String text) {
        if (shouldSkip(p)) return new Rewrite().text(text).count(0);
        if (isProse(p)) return applyMarkdown(text);
        if (isSource(p)) return applySource(p, text);
        return new Rewrite().text(text).count(0);
    }

    Rewrite applyMarkdown(String text) {
        var out = new StringBuilder();
        var changes = 0;
        var fence = new Fence();
        for (var line : PyStr.splitlines(text, true)) {
            if (fence.toggles(line) || fence.in) {
                out.append(line);
                continue;
            }
            var r = reverseOutsideInlineCode(line);
            changes += r.count();
            out.append(r.text());
        }
        return new Rewrite().text(out.toString()).count(changes);
    }

    Rewrite applySource(Path p, String text) {
        var changes = new int[1];
        for (var pat : Comments.of(p))
            text = pat.matcher(text).replaceAll(m -> {
                var r = reverseOutsideInlineCode(m.group());
                changes[0] += r.count();
                return Matcher.quoteReplacement(r.text());
            });
        return new Rewrite().text(text).count(changes[0]);
    }
}
