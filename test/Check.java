import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Βοηθητικές assertions για τα tests (ελάχιστο υποσύνολο του JUnit Assertions). */
final class Check {

    private Check() {}

    static void eq(Object expected, Object actual) { eq(expected, actual, ""); }

    static void eq(Object expected, Object actual, String what) {
        if (!Objects.equals(expected, actual))
            throw new AssertionError((what.isEmpty() ? "" : what + ": ") + "αναμενόταν <" + expected + "> αλλά ήταν <" + actual + ">");
    }

    static void yes(boolean cond, String what) { if (!cond) throw new AssertionError(what); }

    static void no(boolean cond, String what) { yes(!cond, what); }

    /** Αναμένει ότι το r πετάει exception τύπου type· επιστρέφει το exception για επιπλέον ελέγχους. */
    static <T extends Throwable> T throwsEx(Class<T> type, ThrowingRunnable r) {
        try { r.run(); }
        catch (Throwable t) {
            if (type.isInstance(t)) return type.cast(t);
            throw new AssertionError("αναμενόταν " + type.getSimpleName() + " αλλά πετάχτηκε " + t);
        }
        throw new AssertionError("αναμενόταν " + type.getSimpleName() + " αλλά δεν πετάχτηκε τίποτα");
    }

    interface ThrowingRunnable { void run() throws Exception; }

    /** Νέος προσωρινός φάκελος (σβήνεται στο τέλος της JVM). */
    static File tempDir() {
        try {
            File d = Files.createTempDirectory("mediahub-test").toFile();
            d.deleteOnExit();
            return d;
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    static String read(File f) {
        try { return Files.readString(f.toPath()); } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    static void write(File f, String s) {
        try { Files.writeString(f.toPath(), s); } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
