import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;

/**
 * Μικρός test runner χωρίς εξωτερικές βιβλιοθήκες (στο πνεύμα του JUnit).
 *
 * Κάθε κλάση *Test έχει μεθόδους {@code void testXxx()}. Για κάθε μέθοδο φτιάχνεται νέο
 * αντικείμενο (ώστε τα tests να μην επηρεάζουν το ένα το άλλο), και ό,τι exception πεταχτεί
 * μετράει ως αποτυχία. Ο κωδικός εξόδου είναι 1 αν αποτύχει έστω ένα — έτσι το GitHub Actions
 * σταματά το build.
 *
 * Εκτέλεση:  java -cp out TestRunner            (όλα)
 *            java -cp out TestRunner JsonCodecTest (μία κλάση)
 */
public final class TestRunner {

    static final String[] ALL = {
            "JsonCodecTest", "UserStoreTest", "MediaItemFactoryTest", "PersonStoreTest", "FmtTest", "MetadataLookupTest", "PersonNamesTest"
    };

    public static void main(String[] args) throws Exception {
        String[] classes = args.length > 0 ? args : ALL;
        int passed = 0, failed = 0;
        List<String> failures = new ArrayList<>();
        long t0 = System.nanoTime();
        for (String cn : classes) {
            Class<?> c = Class.forName(cn);
            List<Method> tests = new ArrayList<>();
            for (Method m : c.getDeclaredMethods())
                if (m.getName().startsWith("test") && m.getParameterCount() == 0 && !Modifier.isStatic(m.getModifiers())) tests.add(m);
            tests.sort(Comparator.comparing(Method::getName));
            System.out.println(cn);
            for (Method m : tests) {
                m.setAccessible(true);
                Constructor<?> ctor = c.getDeclaredConstructor(); ctor.setAccessible(true);
                Object inst = ctor.newInstance();
                try {
                    m.invoke(inst);
                    passed++;
                    System.out.println("  ✓ " + m.getName());
                } catch (InvocationTargetException ite) {
                    failed++;
                    Throwable t = ite.getCause();
                    System.out.println("  ✗ " + m.getName() + "  —  " + t);
                    failures.add(cn + "." + m.getName() + ": " + t);
                } finally {
                    if (inst instanceof AutoCloseable ac) ac.close();
                }
            }
        }
        System.out.printf("%n%d passed, %d failed  (%.1fs)%n", passed, failed, (System.nanoTime() - t0) / 1e9);
        if (failed > 0) {
            System.out.println("\nΑποτυχίες:");
            failures.forEach(f -> System.out.println("  " + f));
            System.exit(1);
        }
    }
}
