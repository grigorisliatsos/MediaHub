import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * Σύντομη οθόνη εκκίνησης (JWindow) με το λογότυπο της εφαρμογής.
 * Εμφανίζεται πριν φτιαχτεί το κυρίως παράθυρο και κλείνει μόνη της μετά από
 * λίγα δευτερόλεπτα, με ένα απλό fade-in (Timer-driven). Δεν έχει καμία
 * εξάρτηση από το Main — μπορεί να αφαιρεθεί χωρίς να πειράξει τίποτα άλλο.
 */
public class SplashScreen extends JWindow {

    private float alpha = 0f;
    private Timer fadeTimer;   // δεν ειναι final: το lambda του Timer αναφερεται στον εαυτο του (fadeTimer.stop())

    public SplashScreen() {
        setSize(420, 260);
        setLocationRelativeTo(null);

        JPanel content = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int w = getWidth(), h = getHeight();
                g2.setColor(Color.WHITE);
                g2.fill(new RoundRectangle2D.Float(0, 0, w, h, 28, 28));
                g2.setColor(new Color(225, 224, 219));   // λεπτο περιγραμμα, ωστε να ξεχωριζει σε ανοιχτοχρωμο desktop
                g2.setStroke(new BasicStroke(1f));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, 28, 28));

                Composite prevComposite = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

                // Λογοτυπο: κυκλος + "M" (MediaHub)
                int cx = w / 2, cy = h / 2 - 24, r = 42;
                g2.setColor(new Color(11, 130, 134));
                g2.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2f, r * 2f));
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 40));
                FontMetrics fm = g2.getFontMetrics();
                String glyph = "M";
                int tw = fm.stringWidth(glyph);
                g2.drawString(glyph, cx - tw / 2, cy + fm.getAscent() / 2 - 4);

                g2.setColor(new Color(22, 22, 20));
                g2.setFont(new Font("Segoe UI", Font.BOLD, 22));
                fm = g2.getFontMetrics();
                String title = "MediaHub";
                tw = fm.stringWidth(title);
                g2.drawString(title, cx - tw / 2, cy + r + 40);

                g2.setColor(new Color(115, 113, 108));
                g2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                fm = g2.getFontMetrics();
                String sub = "Ταινιες  ·  Σειρες  ·  Βιβλια  ·  Games";
                tw = fm.stringWidth(sub);
                g2.drawString(sub, cx - tw / 2, cy + r + 62);

                g2.setComposite(prevComposite);
                g2.dispose();
            }
        };
        content.setOpaque(false);
        setContentPane(content);

        fadeTimer = new Timer(16, e -> {
            alpha = Math.min(1f, alpha + 0.07f);
            content.repaint();
            if (alpha >= 1f) fadeTimer.stop();
        });
    }

    /** Δειχνει το splash, ξεκινα το fade-in, και το κλεινει μονο του μετα απο durationMs — τοτε τρεχει το onDone. */
    public void showFor(int durationMs, Runnable onDone) {
        setVisible(true);
        fadeTimer.start();
        Timer closeTimer = new Timer(durationMs, e -> {
            dispose();
            if (onDone != null) onDone.run();
        });
        closeTimer.setRepeats(false);
        closeTimer.start();
    }
}
