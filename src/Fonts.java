import javax.swing.*;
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

    // ── Μεγεθος γραμματων (Ρυθμισεις -> «Μέγεθος γραμμάτων») ──────────────────
    // Ολες οι γραμματοσειρες της εφαρμογης φτιαχνονται απο τις ui()/symbol(), οποτε
    // μια κλιμακα εδω μεγαλωνει/μικραινει ολο το κειμενο με μια αλλαγη.
    public static final float[] SCALES = {0.9f, 1f, 1.15f, 1.3f};
    public static final String[] SCALE_NAMES = {"Μικρά", "Κανονικά", "Μεγάλα", "Πολύ μεγάλα"};
    private static float scale = 1f;
    private static Map<Object, Font> swingBase;      // οι αρχικες γραμματοσειρες του Look&Feel

    public static float scale() { return scale; }

    public static void setScale(float s) {
        float clamped = Math.max(0.8f, Math.min(1.5f, s));
        if (clamped == scale && swingBase == null) return;
        scale = clamped;
        applyToSwingDefaults();
    }

    public static Font ui(int style, int size)     { return new Font(UI, style, scaled(size)); }
    public static Font symbol(int style, int size) { return new Font(SYMBOL, style, scaled(size)); }
    public static int scaled(int size) { return Math.round(size * scale); }

    // Και τα «ετοιμα» του Swing (JOptionPane, tooltips, λιστες επιλογης) ακολουθουν την κλιμακα
    private static void applyToSwingDefaults() {
        UIDefaults d = UIManager.getDefaults();
        if (swingBase == null) {
            swingBase = new HashMap<>();
            for (Object k : Collections.list(d.keys()))
                if (d.get(k) instanceof Font f) swingBase.put(k, f);
        }
        for (Map.Entry<Object, Font> e : swingBase.entrySet()) {
            Font f = e.getValue();
            d.put(e.getKey(), new javax.swing.plaf.FontUIResource(f.deriveFont(f.getSize2D() * scale)));
        }
    }

    private static String pick(String... families) {
        for (String f : families) if (AVAILABLE.contains(f)) return f;
        return Font.SANS_SERIF;
    }
}
