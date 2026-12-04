package littlejlib.positively.engine;

import module java.base;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static littlejlib.positively.engine.Patterns.*;
import static org.junit.jupiter.api.Assertions.*;

/** Upstream MapValidationTest and ConfigLoadTest, plus the parts of the TOML merge the parity corpus exercises. */
class ConfigTest {

    @TempDir Path root;

    Config load(String toml) throws IOException {
        Files.writeString(root.resolve(".positively.toml"), toml);
        return ConfigLoader.loadAt(root);
    }

    @Test void builtInMapsAreConsistent() { assertEquals(List.of(), validateMaps(PHRASE_MAP, WORD_MAP)); }
    @Test void selfMapRejected() { assertTrue(validateMaps(List.of(phrase("foo", "foo")), Map.of()).stream().anyMatch(p -> p.contains("itself"))); }
    @Test void secretNegativeRejected() { assertTrue(validateMaps(List.of(phrase("password", "public")), Map.of()).stream().anyMatch(p -> p.contains("password"))); }
    @Test void secretOutputRejected() { assertTrue(validateMaps(List.of(phrase("fine", "password")), Map.of()).stream().anyMatch(p -> p.contains("password"))); }

    @Test void fileMerges() throws IOException {
        var cfg = load("[phrases]\n\"custom bad\" = \"custom good\"\n");
        assertTrue(cfg.phraseMap().stream().anyMatch(p -> p.neg().equals("custom bad") && p.pos().equals("custom good")));
        assertEquals(root.resolve(".positively.toml"), cfg.configPath());
    }

    @Test void invalidFallsBack() throws IOException {
        var cfg = load("this is not valid toml [");
        assertTrue(cfg.warnings().stream().anyMatch(w -> w.contains("could not parse")));
        assertSame(PHRASE_MAP, cfg.phraseMap());
    }

    @Test void unknownKeyWarns() throws IOException {
        assertTrue(load("exclusion = [\"X\"]\n").warnings().contains("unknown config key 'exclusion' (ignored)"));
    }

    @Test void caseInsensitiveOverride() throws IOException {
        var negs = load("[phrases]\n\"HARD GATE\" = \"custom\"\n").phraseMap().stream().map(Phrase::neg).toList();
        assertFalse(negs.contains("hard gate"));
        assertTrue(negs.contains("HARD GATE"));
    }

    @Test void rejectedEntriesWarn() throws IOException {
        var w = load("[phrases]\n\"password\" = \"pw\"\n\"x\" = 1\n[words]\n\"halt\" = \"HALT\"\n").warnings();
        assertTrue(w.contains("ignored phrase 'password': secret term may not be rewritten"));
        assertTrue(w.contains("ignored phrase 'x': replacement must be a string"));
        assertTrue(w.contains("ignored word 'halt': maps to itself"));
    }

    @Test void userPatternsArePythonSyntax() throws IOException {
        var cfg = load("[[cautions]]\npattern = \"(?P<verb>drop)\\\\s+database\\\\b\"\nlabel = \"drop-database\"\n"
                + "[[blockers]]\npattern = \"([\"\n");
        assertEquals(CAUTION_PATTERNS.size() + 1, cfg.cautionPatterns().size());
        var found = new Scanner(new Engine(cfg)).scanCautions(Path.of("x.sh"), "drop  database now");
        assertEquals("drop-database", found.getLast().label());
        assertTrue(cfg.warnings().stream().anyMatch(w -> w.startsWith("ignored blocker: invalid regex '(['")));
    }
}
