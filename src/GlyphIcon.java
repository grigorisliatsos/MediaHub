import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

// Διανυσματικα εικονιδια — εμφανιζονται παντα, ανεξαρτητα απο τη γραμματοσειρα.
class GlyphIcon implements Icon {
    enum Kind { PENCIL, TRASH, NOTE, HEART, CALENDAR, FLAME, TROPHY, CHECK,
                UNDO, REDO, SUN, MOON, MENU, LIST, GRID, SEARCH, GLOBE, LAYERS, CLOCK, BOOKMARK, BELL }
    private final Kind kind; private final Color color; private final int w, h;
    GlyphIcon(Kind kind, Color color, int w, int h) { this.kind=kind; this.color=color; this.w=w; this.h=h; }
    public int getIconWidth()  { return w; }
    public int getIconHeight() { return h; }
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        // κανονικοποιηση σε καμβα 16x16, κεντραρισμενο
        g2.translate(x + (w - 16) / 2.0, y + (h - 16) / 2.0);
        g2.setColor(color);
        switch (kind) {
            case PENCIL   -> paintPencil(g2);
            case TRASH    -> paintTrash(g2);
            case NOTE     -> paintNote(g2);
            case HEART    -> paintHeart(g2);
            case CALENDAR -> paintCalendar(g2);
            case FLAME    -> paintFlame(g2);
            case TROPHY   -> paintTrophy(g2);
            case CHECK    -> paintCheck(g2);
            case UNDO     -> paintUndo(g2, false);
            case REDO     -> paintUndo(g2, true);
            case SUN      -> paintSun(g2);
            case MOON     -> paintMoon(g2);
            case MENU     -> { for (int k = 0; k < 3; k++) g2.fill(new Ellipse2D.Double(2.2 + k * 4.6, 6.6, 2.8, 2.8)); }
            case LIST     -> paintList(g2);
            case GRID     -> paintGrid(g2);
            case SEARCH   -> paintSearch(g2);
            case GLOBE    -> paintGlobe(g2);
            case LAYERS   -> paintLayers(g2);
            case CLOCK    -> paintClock(g2);
            case BOOKMARK -> paintBookmark(g2);
            case BELL     -> paintBell(g2);
        }
        g2.dispose();
    }
    private static BasicStroke line(float w) { return new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); }
    private void paintUndo(Graphics2D g2, boolean mirror) {
        if (mirror) { g2.translate(16, 0); g2.scale(-1, 1); }
        g2.setStroke(line(1.6f));
        Path2D p = new Path2D.Double();
        p.moveTo(4.0, 6.0); p.lineTo(10.0, 6.0);
        p.curveTo(13.2, 6.0, 14.0, 8.4, 14.0, 9.8);
        p.curveTo(14.0, 11.6, 12.6, 13.4, 10.0, 13.4); p.lineTo(6.5, 13.4);
        g2.draw(p);
        Path2D a = new Path2D.Double();
        a.moveTo(6.6, 3.2); a.lineTo(3.6, 6.0); a.lineTo(6.6, 8.8);
        g2.draw(a);
    }
    private void paintSun(Graphics2D g2) {
        g2.fill(new Ellipse2D.Double(5.0, 5.0, 6.0, 6.0));
        g2.setStroke(line(1.5f));
        for (int k = 0; k < 8; k++) {
            double ang = Math.PI / 4 * k, c = Math.cos(ang), sn = Math.sin(ang);
            g2.draw(new Line2D.Double(8 + c * 5.0, 8 + sn * 5.0, 8 + c * 7.0, 8 + sn * 7.0));
        }
    }
    private void paintMoon(Graphics2D g2) {
        Area a = new Area(new Ellipse2D.Double(2.0, 2.0, 12.0, 12.0));
        a.subtract(new Area(new Ellipse2D.Double(6.0, -0.5, 11.0, 11.0)));
        g2.fill(a);
    }
    private void paintList(Graphics2D g2) {
        g2.setStroke(line(1.6f));
        for (int k = 0; k < 3; k++) {
            double y = 3.5 + k * 4.5;
            g2.fill(new Ellipse2D.Double(1.6, y - 1.1, 2.2, 2.2));
            g2.draw(new Line2D.Double(6.0, y, 14.4, y));
        }
    }
    private void paintGrid(Graphics2D g2) {
        for (int r = 0; r < 2; r++) for (int c = 0; c < 2; c++)
            g2.fill(new RoundRectangle2D.Double(2.0 + c * 6.6, 2.0 + r * 6.6, 5.4, 5.4, 1.6, 1.6));
    }
    private void paintSearch(Graphics2D g2) {
        g2.setStroke(line(1.7f));
        g2.draw(new Ellipse2D.Double(2.2, 2.2, 8.4, 8.4));
        g2.draw(new Line2D.Double(9.4, 9.4, 13.8, 13.8));
    }
    private void paintGlobe(Graphics2D g2) {
        g2.setStroke(line(1.3f));
        g2.draw(new Ellipse2D.Double(2.0, 2.0, 12.0, 12.0));
        g2.draw(new Ellipse2D.Double(5.2, 2.0, 5.6, 12.0));
        g2.draw(new Line2D.Double(2.2, 8.0, 13.8, 8.0));
    }
    private void paintLayers(Graphics2D g2) {
        g2.setStroke(line(1.4f));
        Path2D top = new Path2D.Double();
        top.moveTo(8, 2); top.lineTo(14.5, 5.5); top.lineTo(8, 9); top.lineTo(1.5, 5.5); top.closePath();
        g2.fill(top);
        Path2D mid = new Path2D.Double();
        mid.moveTo(1.5, 8.5); mid.lineTo(8, 12); mid.lineTo(14.5, 8.5);
        g2.draw(mid);
        Path2D bot = new Path2D.Double();
        bot.moveTo(1.5, 11.5); bot.lineTo(8, 15); bot.lineTo(14.5, 11.5);
        g2.draw(bot);
    }
    private void paintClock(Graphics2D g2) {
        g2.setStroke(line(1.5f));
        g2.draw(new Ellipse2D.Double(2.0, 2.0, 12.0, 12.0));
        g2.draw(new Line2D.Double(8.0, 4.8, 8.0, 8.2));
        g2.draw(new Line2D.Double(8.0, 8.2, 10.6, 9.8));
    }
    private void paintBell(Graphics2D g2) {
        g2.setStroke(line(1.5f));
        Path2D b = new Path2D.Double();
        b.moveTo(3.0, 12.0); b.curveTo(4.5, 10.5, 4.5, 9.0, 4.5, 7.0);
        b.curveTo(4.5, 4.2, 6.0, 2.6, 8.0, 2.6); b.curveTo(10.0, 2.6, 11.5, 4.2, 11.5, 7.0);
        b.curveTo(11.5, 9.0, 11.5, 10.5, 13.0, 12.0); b.closePath();
        g2.draw(b);
        g2.draw(new Line2D.Double(6.6, 14.2, 9.4, 14.2));
    }
    private void paintBookmark(Graphics2D g2) {
        g2.setStroke(line(1.5f));
        Path2D b = new Path2D.Double();
        b.moveTo(4.0, 2.0); b.lineTo(12.0, 2.0); b.lineTo(12.0, 14.0); b.lineTo(8.0, 10.8); b.lineTo(4.0, 14.0); b.closePath();
        g2.draw(b);
    }
    private void paintFlame(Graphics2D g2) {
        Path2D f = new Path2D.Double();
        f.moveTo(8.0, 15.0);
        f.curveTo(3.5, 13.5, 3.0, 9.5, 6.0, 6.5);
        f.curveTo(7.0, 5.5, 7.2, 3.5, 6.4, 1.6);
        f.curveTo(9.2, 3.0, 11.2, 5.2, 11.6, 8.2);
        f.curveTo(12.8, 11.2, 11.0, 14.0, 8.0, 15.0);
        f.closePath();
        g2.fill(f);
        g2.setColor(new Color(255,255,255,150));
        Path2D inner = new Path2D.Double();
        inner.moveTo(8.0, 14.0);
        inner.curveTo(6.0, 13.0, 6.0, 10.8, 7.6, 9.2);
        inner.curveTo(8.2, 10.4, 9.6, 10.6, 9.4, 12.2);
        inner.curveTo(9.2, 13.4, 8.6, 13.8, 8.0, 14.0);
        inner.closePath();
        g2.fill(inner);
    }
    private void paintTrophy(Graphics2D g2) {
        g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D cup = new Path2D.Double();
        cup.moveTo(4.5,2.0); cup.lineTo(11.5,2.0); cup.lineTo(11.0,6.0);
        cup.curveTo(11.0,8.5, 9.6,9.6, 8.0,9.6);
        cup.curveTo(6.4,9.6, 5.0,8.5, 5.0,6.0);
        cup.closePath();
        g2.draw(cup);
        g2.draw(new Arc2D.Double(2.0,2.2,3.4,4.2,90,180,Arc2D.OPEN));
        g2.draw(new Arc2D.Double(10.6,2.2,3.4,4.2,270,180,Arc2D.OPEN));
        g2.draw(new Line2D.Double(8.0,9.6,8.0,11.8));
        g2.draw(new Line2D.Double(6.5,11.8,9.5,11.8));
        g2.draw(new Line2D.Double(6.5,11.8,5.5,13.6));
        g2.draw(new Line2D.Double(9.5,11.8,10.5,13.6));
        g2.draw(new Line2D.Double(5.5,13.6,10.5,13.6));
    }
    private void paintCheck(Graphics2D g2) {
        g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D ck = new Path2D.Double();
        ck.moveTo(3.0,8.5); ck.lineTo(6.6,12.0); ck.lineTo(13.0,4.0);
        g2.draw(ck);
    }
    private void paintHeart(Graphics2D g2) {
        Path2D h = new Path2D.Double();
        h.moveTo(8.0, 14.0);
        h.curveTo(2.0, 9.8, 1.4, 6.0, 3.8, 4.0);
        h.curveTo(5.6, 2.5, 7.4, 3.4, 8.0, 5.0);
        h.curveTo(8.6, 3.4, 10.4, 2.5, 12.2, 4.0);
        h.curveTo(14.6, 6.0, 14.0, 9.8, 8.0, 14.0);
        h.closePath();
        g2.fill(h);
    }
    private void paintCalendar(Graphics2D g2) {
        g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new RoundRectangle2D.Double(2.0,3.0,12.0,11.0,2.0,2.0));   // σωμα
        g2.draw(new Line2D.Double(2.0,6.5,14.0,6.5));                      // γραμμη κεφαλιδας
        g2.draw(new Line2D.Double(5.0,1.6,5.0,4.0));                       // κρικος αριστερα
        g2.draw(new Line2D.Double(11.0,1.6,11.0,4.0));                     // κρικος δεξια
        g2.setStroke(new BasicStroke(1.1f));
        g2.fill(new Rectangle2D.Double(4.3,8.4,1.6,1.6));                  // κουκιδες ημερων
        g2.fill(new Rectangle2D.Double(7.2,8.4,1.6,1.6));
        g2.fill(new Rectangle2D.Double(10.1,8.4,1.6,1.6));
        g2.fill(new Rectangle2D.Double(4.3,11.0,1.6,1.6));
        g2.fill(new Rectangle2D.Double(7.2,11.0,1.6,1.6));
    }
    private void paintNote(Graphics2D g2) {
        // σελιδα με τσακισμενη γωνια + γραμμες κειμενου
        Path2D page = new Path2D.Double();
        page.moveTo(3.0,2.0); page.lineTo(10.0,2.0); page.lineTo(13.5,5.5);
        page.lineTo(13.5,14.0); page.lineTo(3.0,14.0); page.closePath();
        g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(page);
        // τσακισμενη γωνια
        g2.draw(new Line2D.Double(10.0,2.0,10.0,5.5));
        g2.draw(new Line2D.Double(10.0,5.5,13.5,5.5));
        // γραμμες κειμενου
        g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(5.0,8.0,11.5,8.0));
        g2.draw(new Line2D.Double(5.0,10.3,11.5,10.3));
        g2.draw(new Line2D.Double(5.0,12.6,9.0,12.6));
    }
    private void paintPencil(Graphics2D g2) {
        // σωμα μολυβιου (παραλληλογραμμο) κατα μηκος της διαγωνιου
        Path2D body = new Path2D.Double();
        body.moveTo(4.8,13.8); body.lineTo(13.8,4.8); body.lineTo(11.2,2.2); body.lineTo(2.2,11.2); body.closePath();
        g2.fill(body);
        // μυτη (γραφιτης)
        Path2D tip = new Path2D.Double();
        tip.moveTo(2.2,11.2); tip.lineTo(4.8,13.8); tip.lineTo(1.6,14.4); tip.closePath();
        g2.fill(tip);
        // γραμμη που χωριζει το σωμα απο τη μυτη
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(new Color(255,255,255,150));
        g2.draw(new Line2D.Double(3.3,12.0,3.9,11.4));
    }
    private void paintTrash(Graphics2D g2) {
        g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        // χερουλι καπακιου
        g2.draw(new RoundRectangle2D.Double(6.0,1.6,4.0,1.8,1.4,1.4));
        // χειλος (καπακι)
        g2.draw(new Line2D.Double(2.6,4.3,13.4,4.3));
        // σωμα καδου (trapezoid)
        Path2D bodyT = new Path2D.Double();
        bodyT.moveTo(4.0,4.3); bodyT.lineTo(4.9,14.4); bodyT.lineTo(11.1,14.4); bodyT.lineTo(12.0,4.3);
        g2.draw(bodyT);
        // ραβδωσεις
        g2.draw(new Line2D.Double(6.4,6.4,6.7,12.4));
        g2.draw(new Line2D.Double(8.0,6.4,8.0,12.4));
        g2.draw(new Line2D.Double(9.6,6.4,9.3,12.4));
    }
}
