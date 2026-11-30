import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.YearMonth;

/**
 * Ραβδόγραμμα «ολοκληρωμένα ανά μήνα» για τους τελευταίους 12 μήνες,
 * με στοίβαξη ανά τύπο (ταινίες / σειρές / βιβλία / games).
 */
public class MonthlyChart extends JComponent {

    private static final String[] MONTHS = {"Ιαν","Φεβ","Μάρ","Απρ","Μάι","Ιούν","Ιούλ","Αύγ","Σεπ","Οκτ","Νοέ","Δεκ"};
    private static final String[] TYPE_NAMES = {"Ταινίες", "Σειρές", "Βιβλία", "Games"};

    private final int[][] counts;          // [μήνας 0..11][τύπος 0..3], ο 11 είναι ο τρέχων
    private final YearMonth last;          // ο τελευταιος (δεξιοτερος) μηνας του γραφηματος

    public MonthlyChart(int[][] counts) { this(counts, YearMonth.now()); }

    /** Για μια συγκεκριμενη χρονια: last = Δεκεμβριος της, οποτε οι στηλες ειναι Ιαν..Δεκ. */
    public MonthlyChart(int[][] counts, YearMonth last) {
        this.counts = counts;
        this.last = last;
        setToolTipText("");
        setOpaque(false);
    }

    private Color typeColor(int t) {
        return switch (t) { case 0 -> Theme.movieCol(); case 1 -> Theme.seriesCol(); case 2 -> Theme.bookCol(); default -> Theme.gameCol(); };
    }

    @Override public Dimension getPreferredSize() { return new Dimension(560, 190); }
    @Override public Dimension getMaximumSize()   { return new Dimension(Integer.MAX_VALUE, 190); }

    private int total(int m) { int s = 0; for (int v : counts[m]) s += v; return s; }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        int top = 14, bottom = 26, left = 28;
        int plotH = h - top - bottom;
        int max = 1;
        for (int m = 0; m < 12; m++) max = Math.max(max, total(m));
        int step = max <= 5 ? 1 : max <= 10 ? 2 : (int) Math.ceil(max / 5.0);
        int axisMax = ((max + step - 1) / step) * step;

        g2.setFont(Fonts.ui(Font.PLAIN, 10));
        FontMetrics fm = g2.getFontMetrics();
        for (int v = 0; v <= axisMax; v += step) {
            int y = top + plotH - (int) Math.round((double) v / axisMax * plotH);
            g2.setColor(Theme.border());
            g2.drawLine(left, y, w - 4, y);
            g2.setColor(Theme.txtMuted());
            String s = String.valueOf(v);
            g2.drawString(s, left - 6 - fm.stringWidth(s), y + 4);
        }

        double slot = (double) (w - left - 4) / 12;
        int barW = (int) Math.max(8, Math.min(34, slot * 0.6));
        for (int m = 0; m < 12; m++) {
            int x = (int) (left + m * slot + (slot - barW) / 2);
            int y = top + plotH;
            for (int t = 0; t < 4; t++) {
                int c = counts[m][t];
                if (c == 0) continue;
                int bh = (int) Math.round((double) c / axisMax * plotH);
                g2.setColor(typeColor(t));
                g2.fill(new RoundRectangle2D.Float(x, y - bh, barW, bh, 4, 4));
                y -= bh;
            }
            YearMonth ym = last.minusMonths(11 - m);
            String lbl = MONTHS[ym.getMonthValue() - 1];
            g2.setColor(ym.equals(YearMonth.now()) ? Theme.txt() : Theme.txtMuted());   // ο τρεχων μηνας τονιζεται
            g2.drawString(lbl, (int) (left + m * slot + slot / 2 - fm.stringWidth(lbl) / 2.0), h - 8);
        }
        g2.dispose();
    }

    @Override public String getToolTipText(MouseEvent e) {
        int left = 28;
        double slot = (double) (getWidth() - left - 4) / 12;
        int m = (int) ((e.getX() - left) / slot);
        if (e.getX() < left || m < 0 || m > 11) return null;
        YearMonth ym = last.minusMonths(11 - m);
        StringBuilder b = new StringBuilder("<html><b>").append(MONTHS[ym.getMonthValue() - 1]).append(" ").append(ym.getYear())
                .append("</b> — ").append(total(m)).append(" ολοκληρωμένα");
        for (int t = 0; t < 4; t++) if (counts[m][t] > 0) b.append("<br>").append(TYPE_NAMES[t]).append(": ").append(counts[m][t]);
        return b.append("</html>").toString();
    }
}
