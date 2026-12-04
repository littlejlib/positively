package littlejlib.positively.py;

import module java.base;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The Python semantics the port depends on, with values checked against CPython 3.13. */
class PyTest {

    @Test void floatRepr() {
        var cases = Map.of(1e-05, "1e-05", 0.0001, "0.0001", 1.5, "1.5", 1.0, "1.0", 1e16, "1e+16", 1234567890123456.0, "1234567890123456.0",
                1.2345678901234568e+17, "1.2345678901234568e+17", -0.0, "-0.0", 0.1, "0.1", 1e-7, "1e-07");
        cases.forEach((d, s) -> assertEquals(s, PyFloat.repr(d), String.valueOf(d)));
        assertEquals("Infinity", PyFloat.repr(Double.POSITIVE_INFINITY));
        assertEquals("NaN", PyFloat.repr(Double.NaN));
    }

    @Test void jsonRoundTrip() throws IOException {
        var line = "{\"a\":1,\"b\":[true,null,1.50,\"x\\u0001\\\"\\\\/\"],\"c\":{},\"d\":[],\"a\":2,\"e\":12345678901234567890}";
        assertEquals("{\"a\": 2, \"b\": [true, null, 1.5, \"x\\u0001\\\"\\\\/\"], \"c\": {}, \"d\": [], \"e\": 12345678901234567890}",
                PyJson.dumps(PyJson.loads(line)));
        assertThrows(IOException.class, () -> PyJson.loads(""));
        assertThrows(IOException.class, () -> PyJson.loads("{} {}"));
        assertEquals("café  ", PyJson.loads("\"café  \""));
    }

    @Test void caseRules() {
        assertTrue(PyStr.isUpper("HARD GATE"));
        assertFalse(PyStr.isUpper("Hard"));
        assertTrue(PyStr.isTitle("Hard Gate"));
        assertTrue(PyStr.isTitle("Default-Deny"));
        assertFalse(PyStr.isTitle("Default-deny"));
        assertEquals("Pending-Capture", PyStr.toTitle("pending-capture"));
        assertEquals("They'Re", PyStr.toTitle("they're"));
    }

    @Test void splitlines() {
        assertEquals(List.of("a\r\n", "b ", "c"), PyStr.splitlines("a\r\nb c", true));
        assertEquals(List.of("a", ""), PyStr.splitlines("a\n\n", false));
        assertEquals(List.of(), PyStr.splitlines("", false));
    }

    @Test void escapeAndRegex() {
        assertEquals("hard\\-gate\\ x", PyRegex.escape("hard-gate x"));
        assertTrue(PyRegex.compile("\\bcafé\\b", PyRegex.IGNORECASE).matcher("le CAFÉ noir").find());
        assertFalse(PyRegex.compile("\\bcaf\\b").matcher("café").find());
        assertTrue(PyRegex.compile("(?P<w>ab)(?P=w)").matcher("abab").matches());
    }

    @Test void paths() {
        assertEquals(".gz", PyPath.suffix(Path.of("a.tar.gz")));
        assertEquals("", PyPath.suffix(Path.of(".bashrc")));
        assertEquals("", PyPath.suffix(Path.of("foo.")));
        assertEquals(Path.of("docs", "a.md"), PyPath.of("./docs/./a.md"));
        var sorted = PyPath.sorted(List.of(Path.of("a-b"), Path.of("a", "b"), Path.of("A", "a")));
        assertEquals(Path.of("a", "b"), sorted.get(1));
    }
}
