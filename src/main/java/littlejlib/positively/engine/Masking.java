package littlejlib.positively.engine;

import module java.base;

/** Terms that must never be rewritten: identifiers, technical and secret terms as bare words, string exclusions only when quoted. */
final class Masking {

    final Map<String, String> mask = new LinkedHashMap<>();
    String text;

    private Masking() { }

    static List<String> bareTerms(Config cfg) {
        var all = new LinkedHashSet<String>(cfg.identifierExclusions());
        all.addAll(cfg.technicalTerms());
        all.addAll(cfg.secretTerms());
        return byLengthDesc(all);
    }

    static List<String> byLengthDesc(Collection<String> terms) {
        var out = new ArrayList<>(terms);
        out.sort(Comparator.comparingInt((String s) -> -s.codePointCount(0, s.length())));
        return out;
    }

    static Pattern bare(String term) {
        return Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(term) + "(?![A-Za-z0-9_])");
    }

    static Pattern quoted(String term) {
        return Pattern.compile("([\"'])" + Pattern.quote(term) + "(\\1)");
    }

    static List<int[]> spans(String text, Config cfg) {
        var spans = new ArrayList<int[]>();
        for (var t : bareTerms(cfg)) bare(t).matcher(text).results().forEach(m -> spans.add(new int[]{m.start(), m.end()}));
        for (var t : byLengthDesc(cfg.stringExclusions()))
            quoted(t).matcher(text).results().forEach(m -> spans.add(new int[]{m.start(), m.end()}));
        return spans;
    }

    static Masking apply(String text, Config cfg) {
        var m = new Masking();
        var terms = bareTerms(cfg);
        for (var i = 0; i < terms.size(); i++) {
            var ph = "\u0000EXCL" + i + "\u0000";
            var mt = bare(terms.get(i)).matcher(text);
            if (mt.find()) {
                text = mt.replaceAll(Matcher.quoteReplacement(ph));
                m.mask.put(ph, terms.get(i));
            }
        }
        var strings = byLengthDesc(cfg.stringExclusions());
        for (var i = 0; i < strings.size(); i++) {
            var ph = "\u0000EXCL" + (10000 + i) + "\u0000";
            var mt = quoted(strings.get(i)).matcher(text);
            if (mt.find()) {
                text = mt.replaceAll(r -> Matcher.quoteReplacement(r.group(1) + ph + r.group(2)));
                m.mask.put(ph, strings.get(i));
            }
        }
        m.text = text;
        return m;
    }

    String unmask(String s) {
        for (var e : mask.entrySet()) s = s.replace(e.getKey(), e.getValue());
        return s;
    }
}
