import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Το εικονίδιο της εφαρμογής («Στοίβα»): τρεις κάρτες σε στοίβα με ένα play,
 * σε στρογγυλεμένο πετρόλ τετράγωνο. Ζωγραφίζεται διανυσματικά σε κάθε μέγεθος,
 * ώστε να είναι καθαρό από τα 16px της μπάρας εργασιών ως τα 256px.
 * Οι συντεταγμένες είναι σε καμβά 100×100 (ίδιες με το SVG του σχεδίου).
 */
public final class AppIcon {
    private AppIcon() {}

    public static final Color TEAL = new Color(11, 130, 134);

    public static BufferedImage render(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        paint(g, size);
        g.dispose();
        return img;
    }

    /** Ζωγραφίζει το εικονίδιο στο (0,0) με πλευρά size. */
    public static void paint(Graphics2D g0, double size) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.scale(size / 100.0, size / 100.0);
        // Στα πολυ μικρα μεγεθη λιγοτερο περιθωριο, για να φαινεται πιο «γεματο»
        g.setColor(TEAL);
        g.fill(new RoundRectangle2D.Double(0, 0, 100, 100, 44, 44));
        card(g, 30, 20, new Color(127, 211, 209), 12, 53, 49);
        card(g, 27, 22, new Color(191, 237, 236), -6, 50, 51);
        card(g, 27, 24, Color.WHITE, 0, 0, 0);
        Path2D play = new Path2D.Double();
        play.moveTo(43, 41); play.lineTo(61, 53); play.lineTo(43, 65); play.closePath();
        g.setColor(TEAL);
        g.fill(play);
        g.dispose();
    }

    private static void card(Graphics2D g, double x, double y, Color c, double deg, double cx, double cy) {
        AffineTransform old = g.getTransform();
        if (deg != 0) g.rotate(Math.toRadians(deg), cx, cy);
        g.setColor(c);
        g.fill(new RoundRectangle2D.Double(x, y, 46, 58, 12, 12));
        g.setTransform(old);
    }

    /** Όλα τα μεγέθη για το παράθυρο / τη μπάρα εργασιών (η Java διαλέγει το καταλληλότερο). */
    public static List<Image> all() {
        List<Image> l = new ArrayList<>();
        for (int s : new int[]{16, 20, 24, 32, 40, 48, 64, 128, 256}) l.add(render(s));
        return l;
    }

    /** Βοηθητικό: γράφει PNG σε κάθε μέγεθος (χρησιμοποιείται για το .ico του exe). */
    public static void main(String[] args) throws Exception {
        java.io.File dir = new java.io.File(args.length > 0 ? args[0] : "icons");
        dir.mkdirs();
        for (int s : new int[]{16, 20, 24, 32, 40, 48, 64, 128, 256})
            javax.imageio.ImageIO.write(render(s), "png", new java.io.File(dir, "icon_" + s + ".png"));
    }
}
