import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;

// Καρτα με ομαλο (animated) hover fade αντι για στιγμιαια αλλαγη χρωματος.
class HoverCard extends JPanel {
    private float alpha = 0f;         // τρεχουσα ενταση hover (0..1)
    private float targetAlpha = 0f;   // προς τα που κινειται (0 ή 1)
    private javax.swing.Timer hoverTimer;

    private final boolean selected;
    HoverCard() { this(false); }
    HoverCard(boolean selected) {
        this.selected = selected;
        setOpaque(true);
        addMouseListener(new MouseAdapter(){
            public void mouseEntered(MouseEvent e){ animateTo(1f); }
            public void mouseExited(MouseEvent e) { animateTo(0f); }
        });
    }

    private void animateTo(float target) {
        targetAlpha = target;
        if (hoverTimer != null && hoverTimer.isRunning()) return;   // ηδη τρεχει -- θα προσαρμοστει μονο του
        hoverTimer = new javax.swing.Timer(12, e -> {
            float step = 0.18f;
            if (alpha < targetAlpha) alpha = Math.min(targetAlpha, alpha + step);
            else if (alpha > targetAlpha) alpha = Math.max(targetAlpha, alpha - step);
            repaint();
            if (alpha == targetAlpha) ((javax.swing.Timer) e.getSource()).stop();
        });
        hoverTimer.start();
    }

    private static Color lerp(Color a, Color b, float t) {
        int r  = (int) (a.getRed()   + (b.getRed()   - a.getRed())   * t);
        int g2 = (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t);
        int b2 = (int) (a.getBlue()  + (b.getBlue()  - a.getBlue())  * t);
        return new Color(r, g2, b2);
    }

    protected void paintComponent(Graphics g) {
        Color rest  = selected ? Theme.accentSoft() : Theme.darkMode ? new Color(28, 28, 36)  : Color.WHITE;
        Color hover = Theme.darkMode ? new Color(42, 42, 54)  : new Color(245, 244, 241);
        setBackground(lerp(rest, hover, alpha));
        super.paintComponent(g);
    }

    // Πανω απο τα παιδια: ενδειξη οταν σερνεται εικονα πανω στην καρτα (βλ. ImageDrop)
    @Override public void paint(Graphics g) {
        super.paint(g);
        ImageDrop.paintHint(g, this, 0, 0, getWidth(), getHeight(), "Άφησε για νέο εξώφυλλο");
    }
}
