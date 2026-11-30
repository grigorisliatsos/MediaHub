import java.awt.*;
import java.util.*;

/**
 * Επιλογή γραμματοσειράς με εναλλακτικές.
 *
 * Η «Segoe UI» υπάρχει μόνο στα Windows. Σε Linux / macOS η Java θα έπεφτε
 * σιωπηλά στη «Dialog», που δεν έχει πάντα σωστά ελληνικά και αστεράκια.
 * Εδώ διαλέγουμε την πρώτη διαθέσιμη από μια λίστα προτιμήσεων.
 */
public final class Fonts {
    private Fonts() {}

    private static final Set<String> AVAILABLE = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

    /** Κύρια γραμματοσειρά της διεπαφής. */
    public static final String UI = pick("Segoe UI", "Inter", "Noto Sans", "Open Sans",
            "Helvetica Neue", "DejaVu Sans", "Arial", Font.SANS_SERIF);

    /** Γραμματοσειρά για σύμβολα (★ ♥ ✕ κ.λπ.). */
    public static final String SYMBOL = pick("Segoe UI Symbol", "Noto Sans Symbols 2",
            "DejaVu Sans", "Apple Symbols", UI);

    public static Font ui(int style, int size)     { return new Font(UI, style, size); }
    public static Font symbol(int style, int size) { return new Font(SYMBOL, style, size); }

    private static String pick(String... families) {
        for (String f : families) if (AVAILABLE.contains(f)) return f;
        return Font.SANS_SERIF;
    }
}
