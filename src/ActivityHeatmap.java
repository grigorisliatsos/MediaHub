import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.List;

/**
 * Ημερολόγιο δραστηριότητας τύπου GitHub: ένα κελί ανά ημέρα για τις
 * τελευταίες 53 εβδομάδες, πιο έντονο όσο περισσότερες καταχωρήσεις ξεκίνησαν
 * ή ολοκληρώθηκαν εκείνη τη μέρα. Το tooltip δείχνει τι έγινε.
 */
public class ActivityHeatmap extends JComponent {

    private static final int CELL = 12, GAP = 3, WEEKS = 53, LEFT = 26, TOP = 18;
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] MONTHS = {"Ιαν","Φεβ","Μάρ","Απρ","Μάι","Ιούν","Ιούλ","Αύγ","Σεπ","Οκτ","Νοέ","Δεκ"};

    private final Map<LocalDate, List<String>> events;
    private final LocalDate end;
    private final LocalDate start;

    public ActivityHeatmap(Map<LocalDate, List<String>> events) { this(events, LocalDate.now()); }

    /** Οι τελευταιες 53 εβδομαδες ως και την end (π.χ. 31/12 μιας χρονιας για την αναδρομη της). */
    public ActivityHeatmap(Map<LocalDate, List<String>> events, LocalDate end) {
        this.events = events;
        this.end = end;
        // Ξεκινάμε από Δευτέρα, ώστε κάθε στήλη να είναι μία εβδομάδα Δευτέρα → Κυριακή.
        LocalDate s = end.minusWeeks(WEEKS - 1);
        this.start = s.minusDays(s.getDayOfWeek().getValue() - 1);
        setToolTipText("");   // ενεργοποιεί τα tooltips ανά κελί
        setOpaque(false);
    }

    @Override public Dimension getPreferredSize() {
        return new Dimension(LEFT + WEEKS * (CELL + GAP), TOP + 7 * (CELL + GAP) + 22);
    }
    @Override public Dimension getMaximumSize() { return getPreferredSize(); }

    private int level(int n) { return n <= 0 ? 0 : n == 1 ? 1 : n == 2 ? 2 : n <= 4 ? 3 : 4; }

    private Color colorFor(int lvl) {
        Color base = Theme.surface2(), acc = Theme.accent();
        if (lvl == 0) return base;
        float t = new float[]{0, .35f, .55f, .78f, 1f}[lvl];
        return new Color(
                (int) (base.getRed()   + (acc.getRed()   - base.getRed())   * t),
                (int) (base.getGreen() + (acc.getGreen() - base.getGreen()) * t),
                (int) (base.getBlue()  + (acc.getBlue()  - base.getBlue())  * t));
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setFont(Fonts.ui(Font.PLAIN, 10));
        g2.setColor(Theme.txtMuted());
        g2.drawString("Δε", 0, TOP + CELL - 2);
        g2.drawString("Τε", 0, TOP + 2 * (CELL + GAP) + CELL - 2);
        g2.drawString("Πα", 0, TOP + 4 * (CELL + GAP) + CELL - 2);
        g2.drawString("Κυ", 0, TOP + 6 * (CELL + GAP) + CELL - 2);

        int lastMonth = -1;
        for (int w = 0; w < WEEKS; w++) {
            LocalDate weekStart = start.plusWeeks(w);
            int x = LEFT + w * (CELL + GAP);
            if (weekStart.getMonthValue() != lastMonth && weekStart.getDayOfMonth() <= 7) {
                g2.setColor(Theme.txtMuted());
                g2.drawString(MONTHS[weekStart.getMonthValue() - 1], x, TOP - 6);
                lastMonth = weekStart.getMonthValue();
            }
            for (int d = 0; d < 7; d++) {
                LocalDate day = weekStart.plusDays(d);
                if (day.isAfter(end)) continue;
                int n = events.getOrDefault(day, List.of()).size();
                g2.setColor(colorFor(level(n)));
                g2.fill(new RoundRectangle2D.Float(x, TOP + d * (CELL + GAP), CELL, CELL, 3, 3));
            }
        }
        // Υπόμνημα
        int ly = TOP + 7 * (CELL + GAP) + 10;
        int lx = getPreferredSize().width - 5 * (CELL + GAP) - 80;
        g2.setColor(Theme.txtMuted());
        g2.drawString("Λιγότερη", lx - 48, ly + CELL - 2);
        for (int i = 0; i <= 4; i++) {
            g2.setColor(colorFor(i));
            g2.fill(new RoundRectangle2D.Float(lx + i * (CELL + GAP), ly, CELL, CELL, 3, 3));
        }
        g2.setColor(Theme.txtMuted());
        g2.drawString("Περισσότερη", lx + 5 * (CELL + GAP) + 4, ly + CELL - 2);
        g2.dispose();
    }

    @Override public String getToolTipText(MouseEvent e) {
        int w = (e.getX() - LEFT) / (CELL + GAP), d = (e.getY() - TOP) / (CELL + GAP);
        if (e.getX() < LEFT || e.getY() < TOP || w < 0 || w >= WEEKS || d < 0 || d > 6) return null;
        LocalDate day = start.plusWeeks(w).plusDays(d);
        if (day.isAfter(end)) return null;
        List<String> ev = events.getOrDefault(day, List.of());
        String date = day.format(DF);
        if (ev.isEmpty()) return date + " — καμία δραστηριότητα";
        StringBuilder b = new StringBuilder("<html><b>").append(date).append("</b>");
        for (String s : ev.subList(0, Math.min(8, ev.size())))
            b.append("<br>").append(s.replace("&", "&amp;").replace("<", "&lt;"));
        if (ev.size() > 8) b.append("<br>… και ").append(ev.size() - 8).append(" ακόμη");
        return b.append("</html>").toString();
    }
}
