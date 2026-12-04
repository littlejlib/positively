package littlejlib.positively.ops;

import module java.base;
import littlejlib.positively.engine.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Upstream HookEndToEndTest: the real pre-commit hook in a temp git repo, with a {@code positively} on PATH that runs this build. */
class HookTest {

    @TempDir Path tmp;
    Path root, bin;
    String bash;

    @BeforeEach
    void setUp() throws IOException {
        bash = findBash();
        assumeTrue(bash != null, "no bash to run the hook with");
        root = Files.createDirectory(tmp.resolve("repo"));
        bin = Files.createDirectory(tmp.resolve("bin"));
        var java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Files.writeString(bin.resolve("positively"), "#!/usr/bin/env bash\nexec \"" + slash(java) + "\" -cp \""
                + System.getProperty("java.class.path") + "\" littlejlib.positively.Main \"$@\"\n");
        git("init", "-q");
        git("config", "user.email", "t@t");
        git("config", "user.name", "t");
        try (var c = new Capture()) { Setup.installHook(Config.at(root), true); }
    }

    static String slash(String p) { return p.replace('\\', '/'); }

    static String findBash() {
        if (File.separatorChar == '/') return "bash";
        var exec = Git.run(Path.of(""), 10, "--exec-path");
        if (exec == null) return null;
        for (var p = Path.of(exec.strip()); p != null; p = p.getParent())
            for (var c : List.of(p.resolve("bin/bash.exe"), p.resolve("usr/bin/bash.exe")))
                if (Files.isRegularFile(c)) return c.toString();
        return null;
    }

    void git(String... args) throws IOException {
        assertNotNull(Git.run(root, 30, args), "git " + String.join(" ", args));
    }

    void write(String name, String text) throws IOException {
        Files.writeString(root.resolve(name), text);
    }

    String[] hook() throws IOException, InterruptedException {
        var pb = new ProcessBuilder(bash, ".git/hooks/pre-commit").directory(root.toFile());
        pb.environment().put("PATH", bin + File.pathSeparator + System.getenv("PATH"));
        var p = pb.start();
        var out = CompletableFuture.supplyAsync(() -> read(p.getInputStream()));
        var err = read(p.getErrorStream());
        assertTrue(p.waitFor(120, TimeUnit.SECONDS));
        return new String[] { String.valueOf(p.exitValue()), out.join(), err };
    }

    static String read(InputStream in) {
        try {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    @Test void rewritesStagedFraming() throws Exception {
        write("README.md", "This step is illegal so it must refuse.\n");
        git("add", "README.md");
        var r = hook();
        assertEquals("0", r[0], r[1] + r[2]);
        assertTrue(Files.readString(root.resolve("README.md")).contains("permitted"));
        assertTrue(Git.stdout(root, 10, "diff", "--cached", "--name-only").contains("README.md"));
    }

    @Test void keepsUnstagedChangesOut() throws Exception {
        write("README.md", "This step is illegal so it must refuse.\n");
        git("add", "README.md");
        write("README.md", "This step is illegal so it must refuse.\nUNSTAGED WIP\n");
        var r = hook();
        assertFalse(Git.stdout(root, 10, "show", ":README.md").contains("UNSTAGED WIP"));
        assertTrue(Files.readString(root.resolve("README.md")).contains("UNSTAGED WIP"));
        assertNotEquals("0", r[0]);
        assertTrue(r[2].contains("partly staged"));
    }

    @Test void existingCautionDoesNotBlockEditing() throws Exception {
        write("cleanup.sh", "#!/bin/sh\nrm -rf build\n");
        git("add", "cleanup.sh");
        git("commit", "-qm", "base", "--no-verify");
        write("cleanup.sh", "#!/bin/sh\nrm -rf build\necho done\n");
        git("add", "cleanup.sh");
        var r = hook();
        assertEquals("0", r[0], r[1] + r[2]);
        write("cleanup.sh", "#!/bin/sh\nrm -rf build\necho done\ngit reset --hard\n");
        git("add", "cleanup.sh");
        assertEquals(4, Integer.parseInt(hook()[0]) & 4);
        write("cleanup.sh", "#!/bin/sh\nrm -rf /\necho done\n");
        git("add", "cleanup.sh");
        assertEquals(4, Integer.parseInt(hook()[0]) & 4);
    }

    @Test void blocksDestructiveCautions() throws Exception {
        write("cleanup.sh", "#!/bin/sh\nrm -rf build\n");
        git("add", "cleanup.sh");
        var r = hook();
        assertEquals(4, Integer.parseInt(r[0]) & 4, r[2]);
        assertTrue(r[1].contains("1 caution(s)"));
    }
}
