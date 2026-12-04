package littlejlib.positively;

import littlejlib.positively.py.PyIO;

/** The version from the build, and what this copy runs on (a JVM or a native image). */
public final class Version {

    private Version() { }

    public static String number() {
        return PyIO.resource("version.txt").strip();
    }

    public static boolean nativeImage() {
        return System.getProperty("org.graalvm.nativeimage.imagecode") != null;
    }

    public static String runtime() {
        return nativeImage() ? "native" : "java " + Runtime.version();
    }
}
