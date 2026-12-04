package littlejlib.positively.engine;

import module java.base;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** Upstream CautionTest. */
class CautionTest {

    @TempDir Path dir;

    static Scanner scanner() { return new Scanner(new Engine(EngineTest.cfg())); }

    static List<String> labels(String shell) {
        return scanner().scanCautions(Path.of("x.sh"), shell).stream().map(Finding::label).toList();
    }

    List<Finding> scanFile(String name, String text) throws IOException {
        var p = dir.resolve(name);
        Files.writeString(p, text);
        return scanner().scanPath(p).cautions();
    }

    @Test void detectsShellCommands() {
        assertEquals("destructive-remove", labels("rm -rf /tmp/build").getFirst());
        assertTrue(labels("git push --force origin main").contains("force-push"));
        assertTrue(labels("git reset --hard HEAD~1").contains("hard-reset"));
        assertTrue(labels("DROP TABLE users").contains("drop-table"));
        assertTrue(labels("DELETE FROM customers WHERE id = 1").contains("delete-from"));
        assertTrue(labels("git archive --format=tar HEAD").isEmpty());
    }

    @Test void markdownBacktickedCommandStaysClean() throws IOException {
        assertTrue(scanFile("x.md", "Run `rm -rf build` only after review.\n\n```sh\nrm -rf build\n```\n").isEmpty());
    }

    @Test void markdownRawCommandFlagged() throws IOException {
        assertFalse(scanFile("x.md", "Run rm -rf build only after review.\n").isEmpty());
    }

    @Test void pythonDocstringBacktickedCommandStaysClean() throws IOException {
        assertTrue(scanFile("x.py", "def f():\n    \"\"\"Avoid `rm -rf` and `DROP TABLE`.\"\"\"\n    return 1\n").isEmpty());
    }

    @Test void pythonStringLiteralFlagged() throws IOException {
        assertTrue(scanFile("x.py", "def reset():\n    con.execute(\"DELETE FROM expenses\")\n").stream().anyMatch(f -> f.label().equals("delete-from")));
        assertTrue(scanFile("y.py", "import subprocess\nsubprocess.run(\"rm -rf build\", shell=True)\n").stream().anyMatch(f -> f.label().equals("destructive-remove")));
    }

    @Test void shellWholeTextFlagged() throws IOException {
        assertFalse(scanFile("x.sh", "rm -rf build\n").isEmpty());
    }
}
