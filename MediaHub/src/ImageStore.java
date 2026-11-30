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
    private final Map<String, ImageIcon> thumbCache = new HashMap<>();

    public ImageStore(File imageDir) {
        this.imageDir = imageDir;
    }

    // Αντιγραφει μια εξωτερικη εικονα στον φακελο της εφαρμογης, ωστε να μην
    // εξαρταται απο το πρωτοτυπο αρχειο. Επιστρεφει τη μονιμη διαδρομη.
    // Αν ειναι ηδη δικο μας αντιγραφο ή κενη, την επιστρεφει ως εχει.
    public String persist(String path) {
        if (path == null || path.isEmpty()) return "";
        try {
            File src = new File(path);
            if (!src.exists()) return path;   // δεν υπαρχει πια — κρατα ο,τι ειχαμε
            File dirAbs = imageDir.getAbsoluteFile();
            File parent = src.getParentFile() == null ? null : src.getParentFile().getAbsoluteFile();
            if (dirAbs.equals(parent)) return src.getAbsolutePath();   // ηδη δικο μας αντιγραφο
            if (!imageDir.exists()) imageDir.mkdirs();
            String name = src.getName();
            int dot = name.lastIndexOf('.');
            String ext = dot >= 0 ? name.substring(dot) : "";
            String unique = "img_" + System.currentTimeMillis() + "_"
                    + Math.abs(new Random().nextInt(100000)) + ext;
            File dst = new File(imageDir, unique);
            Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return dst.getAbsolutePath();
        } catch (Exception ex) {
            return path;   // σε σφαλμα, κρατα την αρχικη διαδρομη
        }
    }

    // Φορτωνει εικονα σε «contain» μεγεθος (ολοκληρη ορατη, κρατα αναλογιες),
    // με υψηλη ποιοτητα κλιμακωσης, για το παραθυρο μεγεθυνσης.
    public ImageIcon loadFitted(String path, int maxW, int maxH) {
        if (path == null || path.isEmpty()) return null;
        try {
            File f = new File(path);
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
            File f = new File(path);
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
