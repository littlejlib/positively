package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.engine.*;
import littlejlib.positively.py.PyIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/** Upstream CliSelfTest, InstallTest, NewProjectTest, DoctorTest, NewHarnessTest, AuditLogTest, IterPathsTest, AtomicWriteTest, CheckHintTest. */
class SetupTest {

    @TempDir Path root;

    boolean exists(String rel) { return Files.exists(root.resolve(rel)); }
    String read(String rel) throws IOException { return PyIO.readText(root.resolve(rel)); }

    @Test void selfTestOk() {
        try (var c = new Capture()) {
            assertEquals(0, Setup.selfTest(Config.at(root)));
            assertTrue(c.out().startsWith("OK: maps valid and idempotent"));
        }
    }

    @Test void installAgentAll() throws IOException {
        try (var c = new Capture()) { assertEquals(0, Setup.installAgents(root, "all")); }
        for (var rel : List.of("AGENTS.md", "CLAUDE.md", ".claude/commands/positively.md", "GEMINI.md", ".cursor/rules/positively.mdc",
                ".kilo/command/enforce-positive-framing.md", ".windsurf/rules/positively.md", ".clinerules/positively.md"))
            assertTrue(exists(rel), rel);
        for (var rel : List.of("AGENTS.md", "CLAUDE.md", "GEMINI.md")) assertTrue(read(rel).contains("Keep work moving forward"));
        assertTrue(read(".claude/commands/positively.md").contains("positively check"));
    }

    @Test void installAgentAutoOnlyDetected() throws IOException {
        Files.createDirectory(root.resolve(".claude"));
        try (var c = new Capture()) { assertEquals(0, Setup.installAgents(root, "auto")); }
        assertTrue(exists("AGENTS.md") && exists("CLAUDE.md"));
        assertFalse(exists("GEMINI.md") || exists(".kilo"));
    }

    @Test void installAgentListAndErrors() throws IOException {
        try (var c = new Capture()) {
            assertEquals(0, Setup.installAgents(root, "gemini,codex"));
            assertEquals(1, Setup.installAgents(root, "bogus"));
            assertTrue(c.err().contains("unknown harness 'bogus' (choose from: agents, claude, gemini, cursor, kilo, windsurf, cline)"));
        }
        assertTrue(exists("GEMINI.md") && exists("AGENTS.md"));
        assertFalse(exists("CLAUDE.md"));
    }

    @Test void installAgentIdempotentAndRefreshes() throws IOException {
        try (var c = new Capture()) {
            Setup.installAgents(root, "all");
            Setup.installAgents(root, "all");
            assertTrue(c.out().contains("Agent instructions already up to date for: agents, claude, cline, cursor, gemini, kilo, windsurf"));
        }
        for (var rel : List.of("AGENTS.md", "CLAUDE.md", "GEMINI.md")) assertEquals(1, read(rel).split("positively:start", -1).length - 1);
        Files.writeString(root.resolve("AGENTS.md"), Agents.MARKER_START + "\nold text\n" + Agents.MARKER_END + "\n");
        Agents.install(root, EnumSet.of(Harness.AGENTS));
        assertFalse(read("AGENTS.md").contains("old text"));
        assertTrue(Agents.sectionIsCurrent(root.resolve("AGENTS.md")));
    }

    @Test void detect() throws IOException {
        assertTrue(Agents.detect(root).isEmpty());
        Files.createDirectory(root.resolve(".claude"));
        Files.createDirectory(root.resolve(".cursor"));
        Files.writeString(root.resolve("AGENTS.md"), "x");
        assertEquals(EnumSet.of(Harness.CLAUDE, Harness.CURSOR, Harness.AGENTS), Agents.detect(root));
    }

    @Test void installHook() throws IOException {
        try (var c = new Capture()) {
            assertEquals(0, Setup.installHook(Config.at(root), false));
            assertFalse(exists(".git/hooks/pre-commit"));
            Files.createDirectories(root.resolve(".git/hooks"));
            assertEquals(0, Setup.installHook(Config.at(root), false));
        }
        assertTrue(read(".git/hooks/pre-commit").contains("command -v positively"));
        assertTrue(Files.isExecutable(root.resolve(".git/hooks/pre-commit")));
    }

    @Test void installFull() throws IOException {
        Files.createDirectories(root.resolve(".git/hooks"));
        Files.createDirectory(root.resolve(".kilo"));
        try (var c = new Capture()) { assertEquals(0, Setup.install(Config.at(root), false, "all")); }
        assertTrue(exists(".positively.toml") && exists(".git/hooks/pre-commit") && exists(".kilo/command/enforce-positive-framing.md"));
        assertEquals(ConfigLoader.template(), read(".positively.toml"));
    }

    @Test void newScaffolds() throws IOException {
        var target = root.resolve("fresh");
        try (var c = new Capture()) { assertEquals(0, Setup.newProject(target.toString(), "all", false)); }
        for (var rel : List.of(".positively.toml", ".git", "AGENTS.md", "CLAUDE.md", ".git/hooks/pre-commit", ".claude/commands/positively.md"))
            assertTrue(Files.exists(target.resolve(rel)), rel);
    }

    @Test void newInExistingDirKeepsFiles() throws IOException {
        Files.writeString(root.resolve("custom.toml"), "x\n");
        try (var c = new Capture()) { assertEquals(0, Setup.newProject(root.toString(), "kilo", false)); }
        assertTrue(exists("custom.toml") && exists(".kilo/command/enforce-positive-framing.md"));
        assertFalse(exists("CLAUDE.md"));
    }

    @Test void doctorHealthyThenBrokenThenHealed() throws IOException {
        Files.createDirectories(root.resolve(".git/hooks"));
        try (var c = new Capture()) {
            Setup.installHook(Config.at(root), true);
            Agents.install(root, EnumSet.of(Harness.CLAUDE, Harness.KILO));
            assertEquals(0, Doctor.run(Config.at(root), false));
            assertTrue(c.out().contains("healthy"));
        }
        Files.writeString(root.resolve("CLAUDE.md"), Agents.MARKER_START + "\nold text\n" + Agents.MARKER_END + "\n");
        Files.writeString(root.resolve(".claude/commands/positively.md"), "old\n");
        Files.writeString(root.resolve(".git/hooks/pre-commit"), "#!/bin/sh\necho stale\n");
        try (var c = new Capture()) {
            assertEquals(1, Doctor.run(Config.at(root), false));
            assertTrue(c.out().contains("ISSUE: hook: content differs from this positively version (stale)"));
            assertEquals(0, Doctor.run(Config.at(root), true));
        }
        assertFalse(Agents.status(root).containsKey("claude"));
        assertTrue(read(".git/hooks/pre-commit").contains("command -v positively"));
    }

    @Test void windsurfAndClineStatus() throws IOException {
        assertFalse(Agents.install(root, EnumSet.of(Harness.WINDSURF, Harness.CLINE)).isEmpty());
        assertTrue(Agents.status(root).isEmpty());
        Files.writeString(root.resolve(".windsurf/rules/positively.md"), "old\n");
        assertEquals(List.of(".windsurf/rules/positively.md missing or stale"), Agents.status(root).get("windsurf"));
        Agents.install(root, EnumSet.of(Harness.WINDSURF));
        assertTrue(Agents.status(root).isEmpty());
    }

    @Test void auditLog() {
        var log = root.resolve("audit.md");
        assertFalse(Apply.logAudit(List.of(), log, Map.of()));
        assertFalse(Files.exists(log));
        assertTrue(Apply.logAudit(List.of("a.md: framing x1"), log, Map.of("author", "ann", "branch", "")));
        var text = assertDoesNotThrow(() -> PyIO.readText(log));
        assertEquals(1, text.split("\n## ", -1).length - 1);
        assertTrue(text.contains(" (author=ann)\n- a.md: framing x1\n"));
    }

    @Test void walkSkipsSkipParts() throws IOException {
        Files.createDirectory(root.resolve(".venv"));
        Files.writeString(root.resolve(".venv/x.py"), "# hard gate\n");
        Files.writeString(root.resolve("real.py"), "# hard gate\n");
        Files.createDirectory(root.resolve("legal"));
        Files.writeString(root.resolve("legal/a.md"), "hard gate\n");
        var engine = new Engine(Config.at(root));
        var all = Walk.paths(engine, root, true, List.of()).stream().map(p -> p.getFileName().toString()).toList();
        assertTrue(all.contains("real.py"));
        assertFalse(all.contains("x.py") || all.contains("a.md"));
        var dir = Walk.paths(engine, root, false, List.of(root.toString())).stream().map(p -> p.getFileName().toString()).toList();
        assertFalse(dir.contains("a.md"));
    }

    @Test void atomicWriteKeepsCrlfAndMode() throws IOException {
        var p = root.resolve("x.md");
        Files.writeString(p, "line1\r\nline2\r\n");
        var posix = Files.getFileStore(p).supportsFileAttributeView("posix");
        if (posix) Files.setPosixFilePermissions(p, PosixFilePermissions.fromString("rwxr-xr-x"));
        Apply.atomicWrite(p, "line1\r\nline2 changed\r\n");
        assertEquals("line1\r\nline2 changed\r\n", PyIO.readRaw(p));
        if (posix) assertTrue(Files.isExecutable(p));
        try (var s = Files.list(root)) { assertEquals(1, s.count()); }
    }

    @Test void hintOverThreshold() {
        try (var c = new Capture()) {
            Walk.hint(Walk.HINT_THRESHOLD + 1, "scanning");
            assertTrue(c.err().startsWith("HINT: scanning 5001 files."));
        }
        try (var c = new Capture()) {
            Walk.hint(1, "scanning");
            assertEquals("", c.err());
        }
    }
}
