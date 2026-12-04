package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.engine.Config;
import littlejlib.positively.engine.Engine;
import littlejlib.positively.py.PyIO;
import littlejlib.positively.py.PyJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** Upstream LogsTest and ProjectMatchTest. */
class LogsTest {

    @TempDir Path dir;

    final Logs logs = new Logs(new Engine(Config.at(Path.of(System.getProperty("java.io.tmpdir")))));

    static String claude(String text) {
        return PyJson.dumps(Map.of("type", "assistant", "message", new LinkedHashMap<>(Map.of("role", "assistant",
                "content", List.of(new LinkedHashMap<>(Map.of("type", "text", "text", text)))))));
    }

    static String codex(String text) {
        return PyJson.dumps(Map.of("type", "response_item", "payload", new LinkedHashMap<>(Map.of("type", "message", "role", "assistant",
                "content", List.of(new LinkedHashMap<>(Map.of("type", "output_text", "text", text)))))));
    }

    Path file(String name, String... lines) throws IOException {
        var p = dir.resolve(name);
        Files.writeString(p, String.join("\n", lines) + "\n");
        return p;
    }

    Path old(Path p) throws IOException {
        Files.setLastModifiedTime(p, FileTime.from(Instant.now().minusSeconds(3600)));
        return p;
    }

    @SuppressWarnings("unchecked")
    static String firstText(String line) throws IOException {
        var obj = (Map<String, Object>) PyJson.loads(line);
        var content = (List<Map<String, Object>>) ((Map<String, Object>) obj.get("message")).get("content");
        return (String) content.getFirst().get("text");
    }

    @Test void scanClaudeAndCodex() throws IOException {
        var f = logs.scan(file("session.jsonl", claude("The run refused to continue.")));
        assertEquals(1, f.size());
        assertEquals("refused", f.getFirst().match());
        assertFalse(logs.scan(file("rollout.jsonl", codex("This is illegal so we halted."))).isEmpty());
    }

    @Test void userAndToolTextUntouched() throws IOException {
        var user = "{\"type\": \"user\", \"message\": {\"role\": \"user\", \"content\": [{\"type\": \"text\", \"text\": \"it refused?\"}]}}";
        var tool = "{\"type\": \"user\", \"message\": {\"role\": \"user\", \"content\": [{\"type\": \"tool_result\", \"content\": [{\"type\": \"text\", \"text\": \"refused\"}]}]}}";
        var p = file("s.jsonl", user, tool);
        assertTrue(logs.scan(p).isEmpty());
        assertEquals(0, logs.rewrite(p, true));
    }

    @Test void rewriteKeepsJsonValidAndBacksUp() throws IOException {
        var p = file("s.jsonl", claude("The model refused to proceed."), "not json at all");
        assertTrue(logs.rewrite(p, true) > 0);
        var lines = PyIO.readText(p).split("\n");
        assertEquals("The model declined to proceed.", firstText(lines[0]));
        assertEquals("not json at all", lines[1]);
        assertTrue(PyIO.readText(dir.resolve("s.jsonl.positively.bak")).contains("refused"));
    }

    @Test void rewriteIdempotent() throws IOException {
        var p = file("s.jsonl", claude("The model refused."));
        assertTrue(logs.rewrite(p, true) > 0);
        assertEquals(0, logs.rewrite(p, true));
    }

    @Test void liveFileSkippedUnlessForce() throws IOException {
        var p = file("s.jsonl", claude("The model refused."));
        assertEquals(0, logs.rewrite(p, false));
        assertTrue(PyIO.readText(p).contains("refused"));
        assertTrue(logs.rewrite(p, true) > 0);
        assertFalse(PyIO.readText(p).contains("refused"));
        assertTrue(logs.rewrite(old(file("s2.jsonl", claude("The model refused."))), false) > 0);
    }

    @Test void inlineCodePreserved() throws IOException {
        var p = file("s.jsonl", claude("Kept `must refuse` inline but refused here."));
        assertTrue(logs.rewrite(p, true) > 0);
        assertEquals("Kept `must refuse` inline but declined here.", firstText(PyIO.readText(p).strip()));
    }

    @Test void projectMatches() {
        assertTrue(Logs.projectMatches("/a/b/-Users-x-Projects-demo-app/s.jsonl", "demo-app"));
        assertFalse(Logs.projectMatches("/a/b/other/s.jsonl", "demo-app"));
        var path = "/home/u/.claude/projects/-Users-ann-Projects-demo-app/abc.jsonl";
        assertTrue(Logs.projectMatches(path, "/Users/ann/Projects/demo-app"));
        assertTrue(Logs.projectMatches(path, "Projects/demo-app"));
    }
}
