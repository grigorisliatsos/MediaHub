import javax.swing.*;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import javax.imageio.*;
import java.util.*;

/**
 * Αποθήκευση, κλιμάκωση (scaling) και caching εικόνων εξωφύλλου.
 * Αγνοεί εντελώς τα Swing components της φόρμας — δουλεύει μόνο με αρχεία/ImageIcon,
 * ώστε να μπορεί να ελεγχθεί (unit test) χωρίς να χρειάζεται να στηθεί όλο το UI.
 */
public class ImageStore {

    private final File imageDir;
    private final File baseDir;          // φακελος δεδομενων: οι σχετικες διαδρομες λυνονται ως προς αυτον
    private final boolean relative;      // true: οι νεες εικονες αποθηκευονται με σχετικη διαδρομη (για συγχρονισμο)
    private final Map<String, ImageIcon> thumbCache = new HashMap<>();

    public ImageStore(File imageDir) { this(imageDir, null, false); }

    public ImageStore(File imageDir, File baseDir, boolean relative) {
        this.imageDir = imageDir;
        this.baseDir = baseDir;
        this.relative = relative && baseDir != null;
    }

    public File getImageDir() { return imageDir; }

    /** Το πραγματικό αρχείο μιας αποθηκευμένης διαδρομής (απόλυτης ή σχετικής ως προς τον φάκελο δεδομένων). */
    public File resolve(String path) {
        if (path == null || path.isEmpty()) return null;
        File f = new File(path);
        if (!f.isAbsolute() && baseDir != null) f = new File(baseDir, path);
        return f;
    }

    /** Η διαδρομή που γράφεται στο JSON για ένα αρχείο μέσα στον φάκελο εικόνων. */
    private String stored(File f) {
        if (relative) {
            try { return baseDir.getAbsoluteFile().toPath().relativize(f.getAbsoluteFile().toPath()).toString().replace('\\', '/'); }
            catch (IllegalArgumentException ignored) {}
        }
        return f.getAbsolutePath();
    }

    // Αντιγραφει μια εξωτερικη εικονα στον φακελο της εφαρμογης, ωστε να μην
    // εξαρταται απο το πρωτοτυπο αρχειο. Επιστρεφει τη μονιμη διαδρομη.
    // Αν ειναι ηδη δικο μας αντιγραφο ή κενη, την επιστρεφει ως εχει.
    public String persist(String path) {
        if (path == null || path.isEmpty()) return "";
        try {
            File src = resolve(path);
            if (!src.exists()) return path;   // δεν υπαρχει πια — κρατα ο,τι ειχαμε
            File dirAbs = imageDir.getAbsoluteFile();
            File parent = src.getAbsoluteFile().getParentFile();
            if (dirAbs.equals(parent)) return stored(src);   // ηδη δικο μας αντιγραφο
            if (!imageDir.exists()) imageDir.mkdirs();
            String name = src.getName();
            int dot = name.lastIndexOf('.');
            String ext = dot >= 0 ? name.substring(dot) : "";
            String unique = "img_" + System.currentTimeMillis() + "_"
                    + Math.abs(new Random().nextInt(100000)) + ext;
            File dst = new File(imageDir, unique);
            Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return stored(dst);
        } catch (Exception ex) {
            return path;   // σε σφαλμα, κρατα την αρχικη διαδρομη
        }
    }

    // Φορτωνει εικονα σε «contain» μεγεθος (ολοκληρη ορατη, κρατα αναλογιες),
    // με υψηλη ποιοτητα κλιμακωσης, για το παραθυρο μεγεθυνσης.
    public ImageIcon loadFitted(String path, int maxW, int maxH) {
        if (path == null || path.isEmpty()) return null;
        try {
            File f = resolve(path);
            if (!f.exists()) return null;
            BufferedImage src = ImageIO.read(f);
            if (src == null) return null;
            double sc = Math.min((double) maxW / src.getWidth(), (double) maxH / src.getHeight());
            if (sc > 1.6) sc = 1.6;   // ηπιο οριο μεγεθυνσης (αποφυγη pixelation)
            int w = Math.max(1, (int) Math.round(src.getWidth()  * sc));
            int h = Math.max(1, (int) Math.round(src.getHeight() * sc));
            return new ImageIcon(highQualityScale(src, w, h));
        } catch (Exception ex) { return null; }
    }

    // Φορτωνει & κανει cache μια μικρογραφια (cover-fit, κρατα αναλογιες).
    // Επιστρεφει null αν δεν υπαρχει/δεν διαβαζεται το αρχειο.
    public ImageIcon loadThumb(String path, int w, int h) {
        if (path == null || path.isEmpty()) return null;
        String key = path + "@" + w + "x" + h;
        if (thumbCache.containsKey(key)) return thumbCache.get(key);
        ImageIcon result = null;
        try {
            File f = resolve(path);
            if (f.exists()) {
                BufferedImage src = ImageIO.read(f);
                if (src != null) {
                    BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2 = dst.createGraphics();
                    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    double sc = Math.max((double) w / src.getWidth(), (double) h / src.getHeight());
                    int sw = (int) Math.round(src.getWidth() * sc), sh = (int) Math.round(src.getHeight() * sc);
                    g2.drawImage(src, (w - sw) / 2, (h - sh) / 2, sw, sh, null);
                    g2.dispose();
                    result = new ImageIcon(dst);
                }
            }
        } catch (Exception ignored) {}
        thumbCache.put(key, result);
        return result;
    }

    // Κλιμακωση υψηλης ποιοτητας: προοδευτικη υποδιπλασιαση οταν σμικρυνουμε πολυ,
    // με bicubic interpolation — δινει πιο ευκρινες αποτελεσμα απο μονη bilinear.
    private final Map<String, Color> dominantCache = new HashMap<>();

    /**
     * Κυρίαρχο χρώμα μιας εικόνας: μέσος όρος των pixel, με μεγαλύτερο βάρος στα
     * πιο «ζωντανά» (κορεσμένα) ώστε ένα γκρι φόντο να μην «πνίγει» το χρώμα.
     * null αν δεν υπάρχει εικόνα.
     */
    public Color dominantColor(String path) {
        if (path == null || path.isEmpty()) return null;
        if (dominantCache.containsKey(path)) return dominantCache.get(path);
        Color result = null;
        ImageIcon ic = loadThumb(path, 24, 32);
        if (ic != null && ic.getImage() instanceof BufferedImage bi) {
            double r = 0, g = 0, b = 0, w = 0;
            float[] hsb = new float[3];
            for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) {
                int p = bi.getRGB(x, y);
                int pr = (p >> 16) & 255, pg = (p >> 8) & 255, pb = p & 255;
                Color.RGBtoHSB(pr, pg, pb, hsb);
                double wt = 0.15 + hsb[1] * hsb[2];
                r += pr * wt; g += pg * wt; b += pb * wt; w += wt;
            }
            if (w > 0) result = new Color((int) (r / w), (int) (g / w), (int) (b / w));
        }
        dominantCache.put(path, result);
        return result;
    }

    private BufferedImage highQualityScale(BufferedImage src, int tw, int th) {
        int w = src.getWidth(), h = src.getHeight();
        BufferedImage cur = src;
        while (w > tw * 2 && h > th * 2) {
            w = Math.max(tw, w / 2); h = Math.max(th, h / 2);
            cur = scaleStep(cur, w, h);
        }
        return scaleStep(cur, tw, th);
    }

    private BufferedImage scaleStep(BufferedImage src, int w, int h) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = dst.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.drawImage(src, 0, 0, w, h, null);
        g2.dispose();
        return dst;
    }
}
