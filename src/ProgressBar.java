import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

// Λεπτη μπαρα προοδου (καρτες / προβολη)
class ProgressBar extends JComponent {
    private final double value; private final Color color;
    ProgressBar(double value, Color color) { this.value = value; this.color = color; setOpaque(false); }
    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int h = Math.min(getHeight(), 6), y = (getHeight() - h) / 2;
        g2.setColor(Theme.surface2()); g2.fill(new RoundRectangle2D.Float(0, y, getWidth(), h, h, h));
        g2.setColor(color); g2.fill(new RoundRectangle2D.Float(0, y, (float) (getWidth() * value), h, h, h));
        g2.dispose();
    }
}
