import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.List;

/**
 * Απλο, αυτοσχεδιο donut chart (χωρις εξωτερικη βιβλιοθηκη γραφηματων) για
 * το tab στατιστικων. Δεχεται μια λιστα απο Slice (ετικετα/τιμη/χρωμα) και
 * ζωγραφιζει αναλογικα τοξα γυρω απο εναν κυκλο, με ενα ηπιο "sweep-in"
 * animation οταν αλλαζουν τα δεδομενα (setData) — ωστε το tab να μη μοιαζει
 * στατικο οταν το ανοιγεις.
 */
public class DonutChart extends JComponent {

    public static final class Slice {
        final String label; final double value; final Color color;
        public Slice(String label, double value, Color color) {
            this.label = label; this.value = value; this.color = color;
        }
    }

    private List<Slice> slices = List.of();
    private float progress = 1f;      // 0..1, τρεχουσα προοδος του animation
    private Timer animTimer;
    private Color centerTextColor = Color.WHITE;
    private final Color trackColor = new Color(255, 255, 255, 30);

    public void setCenterTextColor(Color c) { centerTextColor = c; repaint(); }

    public void setData(List<Slice> newSlices) {
        this.slices = newSlices;
        animateIn();
    }

    private void animateIn() {
        if (animTimer != null && animTimer.isRunning()) animTimer.stop();
        progress = 0f;
        animTimer = new Timer(12, e -> {
            progress = Math.min(1f, progress + 0.045f);
            repaint();
            if (progress >= 1f) ((Timer) e.getSource()).stop();
        });
        animTimer.start();
    }

    @Override
    public Dimension getPreferredSize() { return new Dimension(170, 170); }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int size = Math.min(getWidth(), getHeight());
        int x = (getWidth() - size) / 2, y = (getHeight() - size) / 2;
        int thickness = Math.max(10, size / 8);
        Rectangle2D.Float bounds = new Rectangle2D.Float(x + thickness / 2f, y + thickness / 2f,
                size - thickness, size - thickness);

        double total = 0;
        for (Slice s : slices) total += s.value;

        g2.setStroke(new BasicStroke(thickness, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));

        if (total <= 0) {
            g2.setColor(trackColor);
            g2.draw(new Ellipse2D.Float(bounds.x, bounds.y, bounds.width, bounds.height));
        } else {
            double start = 90; // ξεκινα απο πανω (12 η ωρα)
            for (Slice s : slices) {
                double sweep = -(s.value / total) * 360.0 * progress;
                g2.setColor(s.color);
                g2.draw(new Arc2D.Float(bounds.x, bounds.y, bounds.width, bounds.height,
                        (float) start, (float) sweep, Arc2D.OPEN));
                start += sweep;
            }
        }

        // Κεντρικος αριθμος: το συνολο
        String totalStr = String.valueOf((int) total);
        g2.setFont(new Font("Segoe UI", Font.BOLD, Math.max(14, size / 6)));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(totalStr);
        g2.setColor(centerTextColor);
        g2.drawString(totalStr, x + size / 2 - tw / 2, y + size / 2 + fm.getAscent() / 2 - 4);

        g2.dispose();
    }
}
