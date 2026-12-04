package littlejlib.positively.nativeimage;

import module java.base;
import littlejlib.positively.Main;
import org.graalvm.nativeimage.IsolateThread;
import org.graalvm.nativeimage.c.function.CEntryPoint;
import org.graalvm.nativeimage.c.type.CCharPointer;
import org.graalvm.nativeimage.c.type.CCharPointerPointer;
import org.graalvm.nativeimage.c.type.CTypeConversion;
import org.graalvm.word.WordFactory;

/**
 * The entry points jr calls in the {@code --shared} library: {@code jr_set_property} (once per {@code io.github.jarrunner.jr.*}
 * property, before {@code jr_main}), {@code jr_main(thread, argc, argv)} and {@code jr_set_exit_callback}.
 * <p>
 * jr 1.5.0 and earlier call no {@code jr_set_property}, and without those properties jr-apputils would say the app is not
 * running under jr. For them {@link #fallbackProperties} sets the exe's own path and the id, version and update address
 * baked in at build time, each only when jr did not pass it. Remove the fallback once the exe is built with a jr that
 * passes properties (jarrunner PRP 001Z).
 */
public final class JrEntry {

    static final String PREFIX = "io.github.jarrunner.jr.";

    private JrEntry() { }

    @CEntryPoint(name = "jr_main")
    static int jrMain(IsolateThread thread, int argc, CCharPointerPointer argv) {
        var args = new String[argc];
        for (var i = 0; i < argc; i++) args[i] = utf8(argv.read(i));
        try {
            fallbackProperties();
            var code = Main.run(args);
            joinNonDaemonThreads();
            return code;
        } catch (Throwable t) {
            t.printStackTrace();
            return 1;
        }
    }

    static String utf8(CCharPointer p) {
        var n = 0;
        while (p.read(n) != 0) n++;
        return CTypeConversion.toJavaString(p, WordFactory.unsigned(n), StandardCharsets.UTF_8);
    }

    @CEntryPoint(name = "jr_set_exit_callback")
    static void setExitCallback(IsolateThread thread, ExitCallback cb) {
        Runtime.getRuntime().addShutdownHook(new ExitHookThread(cb));
    }

    @CEntryPoint(name = "jr_set_property")
    static void setProperty(IsolateThread thread, CCharPointer key, CCharPointer value) {
        System.setProperty(utf8(key), utf8(value));
    }

    static void fallbackProperties() throws IOException {
        if (System.getProperty(PREFIX + "exe") == null)
            ProcessHandle.current().info().command().ifPresent(exe -> System.setProperty(PREFIX + "exe", exe));
        var p = new Properties();
        try (var in = JrEntry.class.getResourceAsStream("/littlejlib/positively/native-app.properties")) {
            if (in != null) p.load(in);
        }
        for (var key : p.stringPropertyNames())
            if (System.getProperty(PREFIX + key) == null) System.setProperty(PREFIX + key, p.getProperty(key));
    }

    static void joinNonDaemonThreads() throws InterruptedException {
        for (var t : Thread.getAllStackTraces().keySet())
            if (t != Thread.currentThread() && !t.isDaemon() && t.isAlive()) t.join();
    }
}
