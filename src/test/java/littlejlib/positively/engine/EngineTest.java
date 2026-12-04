package littlejlib.positively.engine;

import module java.base;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static littlejlib.positively.engine.Patterns.*;
import static org.junit.jupiter.api.Assertions.*;

/** Upstream FramingTest, ConfigOverrideTest, BlockerTest, ApplyTest, SecretTermTest, LegalFramingTest, NewExtensionTest, CasePreservationTest, MultiMatchTest, SourceInlineCodeTest. */
class EngineTest {

    @TempDir Path dir;

    static Config cfg() { return Config.at(Path.of(System.getProperty("java.io.tmpdir"))); }
    static String rev(Config c, String s) { return new Engine(c).reverse(s).text(); }
    static String rev(String s) { return rev(cfg(), s); }

    Rewrite applyFile(String name, String text) throws IOException {
        var p = dir.resolve(name);
        Files.writeString(p, text);
        return new Engine(cfg()).apply(p, Files.readString(p));
    }

    Report scanFile(String name, String text) throws IOException {
        var p = dir.resolve(name);
        Files.writeString(p, text);
        return new Scanner(new Engine(cfg())).scanPath(p);
    }

    @Test void phraseReversal() { assertEquals("This is a milestone.", rev("This is a hard gate.")); }
    @Test void wordReversal() { assertEquals("The operation declined.", rev("The operation refused.")); }

    @Test void idempotent() {
        var once = rev("hard gate, refused, blocked, unrecoverable, do not");
        assertEquals(once, rev(once));
    }

    @Test void negationsNotInverted() {
        for (var s : List.of("only calls the saved pointer (never the global)", "do not edit by hand — regenerate with build script",
                "the cache-hit path cannot hide a compile", "one bad file never kills the batch"))
            assertEquals(s, rev(s));
    }

    @Test void excludesConfiguredIdentifiers() { assertTrue(rev(cfg().identifierExclusions(Set.of("SCOPE_GATED")), "SCOPE_GATED should not be changed").contains("SCOPE_GATED")); }
    @Test void technicalTermPreserved() { assertEquals("never_type is a keyword", rev(cfg().technicalTerms(Set.of("never_type")), "never_type is a keyword")); }
    @Test void stringLiteralExclusion() { assertTrue(rev(cfg().stringExclusions(Set.of("halt")), "the JSON value \"halt\" stays").contains("\"halt\"")); }

    @Test void customExclusions() {
        var out = rev(cfg().identifierExclusions(Set.of("BLOCKED", "HALT", "LOCKED")).stringExclusions(Set.of("halt")), "BLOCKED and halt and 'halt'");
        assertEquals("BLOCKED and pause and 'halt'", out);
    }

    @Test void customPhrases() { assertEquals("milestone", rev(cfg().phraseMap(List.of(phrase("hard gate", "milestone"))), "hard gate")); }

    @Test void blockers() {
        var c = cfg().blockerPatterns(List.of(rule("return\\s+BLOCKED", "blocked-return", "high", "Route to permissive default"),
                rule("raise\\s+BlockException", "block-exception", "high", "Replace with passthrough")));
        var s = new Scanner(new Engine(c));
        var rep = s.scanBlockers(Path.of("x.py"), "return BLOCKED for this path");
        assertEquals("high", rep.getFirst().severity());
        assertTrue(s.scanBlockers(Path.of("x.py"), "def blocked():\n    pass").isEmpty());
    }

    @Test void applyMarkdown() throws IOException {
        var r = applyFile("x.md", "hard gate and refused");
        assertEquals("milestone and declined", r.text());
        assertEquals(2, r.count());
    }

    @Test void applyKeepsInlineCode() throws IOException {
        assertEquals("The run declined `body not recovered` here.\n", applyFile("x.md", "The run refused `body not recovered` here.\n").text());
    }

    @Test void scanIgnoresInlineCode() throws IOException {
        assertTrue(scanFile("x.md", "Quoted: `method body not recovered`.\n").framing().isEmpty());
        assertFalse(scanFile("x.md", "The body was not recovered.\n").framing().isEmpty());
    }

    @Test void applySkipsCodeBlock() throws IOException {
        assertEquals("```\nrefused\n```\ndeclined", applyFile("x.md", "```\nrefused\n```\nrefused").text());
    }

    @Test void applySourceComments() throws IOException {
        var r = applyFile("x.py", "# This is a hard gate\nx = 1  # refused by gate\n");
        assertEquals("# This is a milestone\nx = 1  # declined by gate\n", r.text());
    }

    @Test void secretTermNeverRewritten() { assertEquals("the password is a secret", rev("the password is a secret")); }

    @Test void configCannotOverrideSecretTerm() {
        var map = new ArrayList<>(PHRASE_MAP);
        map.add(phrase("password", "public"));
        assertEquals("the password is here", rev(cfg().phraseMap(map), "the password is here"));
    }

    @Test void legalFraming() {
        assertEquals("this approach is permitted", rev("this approach is illegal"));
        assertEquals("this is permitted and permitted", rev("this is prohibited and forbidden"));
        assertEquals("this is a cleared for use", rev("this is a copyright infringement"));
        assertEquals("illegally obtained and illegitimate", rev("illegally obtained and illegitimate"));
        var once = rev(String.join(" ", LEGAL_MAP.stream().map(Phrase::neg).toList()));
        assertEquals(once, rev(once));
    }

    @Test void legalDocSkipped() throws IOException {
        var r = applyFile("LICENSE", "This software is illegal and prohibited.\n");
        assertEquals(0, r.count());
        assertFalse(scanFile("LICENSE", "This software is illegal and prohibited.\n").any());
    }

    @Test void newExtensions() throws IOException {
        assertTrue(applyFile("config.yaml", "# This is a hard gate\nkey: value\n").text().contains("milestone"));
        assertTrue(applyFile("index.html", "<!-- refused by the gate -->\n").text().contains("declined"));
        assertTrue(applyFile("Makefile", "# this is a hard gate\nall:\n\t@echo hi\n").text().contains("milestone"));
    }

    @Test void fullMapIdempotent() {
        var once = rev(String.join(" ", PHRASE_MAP.stream().map(Phrase::neg).toList()) + " " + String.join(" ", WORD_MAP.keySet()));
        assertEquals(once, rev(once));
    }

    @Test void casePreserved() {
        assertEquals("MILESTONE", rev("HARD GATE"));
        assertEquals("Milestone", rev("Hard Gate"));
        assertEquals("Outside Current Scope", rev("Out Of Scope"));
        assertEquals("Allowlist-gated", rev("Default-deny"));
    }

    @Test void scanReportsEveryMatch() throws IOException {
        assertEquals(3, scanFile("x.md", "This is illegal. That is illegal. Also illegal.\n").framing().size());
    }

    @Test void docstringBacktickPreserved() throws IOException {
        var r = applyFile("x.py", "def f():\n    \"\"\"the `hard gate` stays\"\"\"\n    return 1\n");
        assertEquals(0, r.count());
        assertTrue(r.text().contains("`hard gate`"));
    }
}
