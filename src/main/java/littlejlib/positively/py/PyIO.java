package littlejlib.positively.py;

import module java.base;

/** Python text-mode file I/O: UTF-8 with replacement, universal newlines on read, os.linesep on write. */
public final class PyIO {

    private PyIO() { }

    public static String decode(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }

    public static String universal(String s) {
        return s.replace("\r\n", "\n").replace('\r', '\n');
    }

    /** {@code read_text(encoding="utf-8", errors="replace")}. */
    public static String readText(Path p) throws IOException {
        return universal(decode(Files.readAllBytes(p)));
    }

    /** {@code open(newline="")}: no newline translation. */
    public static String readRaw(Path p) throws IOException {
        return decode(Files.readAllBytes(p));
    }

    public static String toLinesep(String s) {
        return s.replace("\n", System.lineSeparator());
    }

    /** {@code write_text(text, encoding="utf-8")}: "\n" written as os.linesep. */
    public static void writeText(Path p, String s) throws IOException {
        Files.writeString(p, toLinesep(s), StandardCharsets.UTF_8);
    }

    public static void appendText(Path p, String s) throws IOException {
        Files.writeString(p, toLinesep(s), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    public static String resource(String name) {
        try (var in = PyIO.class.getResourceAsStream("/littlejlib/positively/" + name)) {
            if (in == null) throw new IllegalStateException("missing resource " + name);
            return universal(decode(in.readAllBytes()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
