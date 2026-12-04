package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.py.PyIO;
import littlejlib.positively.py.PyStr;

/** Writing and checking each harness's positively instructions (upstream agents.py). */
public final class Agents {

    public static final String MARKER_START = "<!-- positively:start -->", MARKER_END = "<!-- positively:end -->";
    static final Pattern SECTION = Pattern.compile(Pattern.quote(MARKER_START) + "[\\s\\S]*?" + Pattern.quote(MARKER_END));

    private Agents() { }

    public static String instruction() {
        return PyIO.resource("agent-instruction.md");
    }

    public static String section() {
        return PyIO.resource("agent-section.md");
    }

    static void write(Path p, String text) throws IOException {
        Files.createDirectories(p.toAbsolutePath().getParent());
        PyIO.writeText(p, text);
    }

    /** Adds or refreshes the marker section; true when the file changed. A missing file is made only when {@code create}. */
    public static boolean upsertSection(Path p, String section, boolean create) throws IOException {
        var body = PyStr.strip(section);
        String next;
        if (Files.exists(p)) {
            var existing = PyIO.readText(p);
            next = existing.contains(MARKER_START) && existing.contains(MARKER_END)
                    ? SECTION.matcher(existing).replaceFirst(Matcher.quoteReplacement(body))
                    : PyStr.rstrip(existing) + "\n\n" + body + "\n";
            if (next.equals(existing)) return false;
        } else if (!create) return false;
        else next = body + "\n";
        write(p, next);
        return true;
    }

    static boolean writeManaged(Path p, String text) throws IOException {
        if (Files.exists(p) && PyIO.readText(p).equals(text)) return false;
        write(p, text);
        return true;
    }

    public static Set<Harness> detect(Path root) {
        var out = EnumSet.noneOf(Harness.class);
        for (var h : Harness.values()) if (h.detected(root)) out.add(h);
        return out;
    }

    /** {@code auto}: the detected ones plus agents; {@code all}; or a comma list (aliases allowed). */
    public static Set<Harness> resolve(Path root, String spec) {
        spec = spec.strip().toLowerCase(Locale.ROOT);
        var detected = detect(root);
        if (spec.equals("auto")) {
            var out = EnumSet.copyOf(detected);
            out.add(Harness.AGENTS);
            return out;
        }
        if (spec.equals("all")) return EnumSet.allOf(Harness.class);
        var out = EnumSet.noneOf(Harness.class);
        for (var raw : spec.split(",", -1)) {
            var name = Harness.ALIASES.getOrDefault(raw.strip(), raw.strip());
            if (name.isEmpty()) continue;
            out.add(Harness.named(name).orElseThrow(() -> new IllegalArgumentException(
                    "unknown harness '" + raw.strip() + "' (choose from: " + Harness.keys() + ")")));
        }
        return out;
    }

    public static List<Path> install(Path root, Set<Harness> targets) throws IOException {
        var changed = new ArrayList<Path>();
        for (var h : Harness.values()) {
            if (!targets.contains(h)) continue;
            for (var s : h.sections) if (upsertSection(root.resolve(s), section(), true)) changed.add(root.resolve(s));
            for (var m : h.managed) if (writeManaged(root.resolve(m), h.managedText(m))) changed.add(root.resolve(m));
        }
        return changed;
    }

    public static boolean sectionIsCurrent(Path p) throws IOException {
        if (!Files.exists(p)) return false;
        var m = SECTION.matcher(PyIO.readText(p));
        return m.find() && m.group().equals(PyStr.strip(section()));
    }

    /** Issues per detected harness whose files are missing or stale; current harnesses are left out. */
    public static Map<String, List<String>> status(Path root) throws IOException {
        var out = new TreeMap<String, List<String>>();
        for (var h : detect(root)) {
            var issues = new ArrayList<String>();
            for (var s : h.sections) if (!sectionIsCurrent(root.resolve(s))) issues.add(s + " section missing or stale");
            for (var m : h.managed) {
                var p = root.resolve(m);
                if (!Files.exists(p) || !PyIO.readText(p).equals(h.managedText(m))) issues.add(m + " missing or stale");
            }
            if (!issues.isEmpty()) out.put(h.key, issues);
        }
        return out;
    }

    public static String keys(Set<Harness> hs) {
        return String.join(", ", hs.stream().map(h -> h.key).sorted().toList());
    }
}
