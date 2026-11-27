import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Η κάρτα «Wrapped» μιας χρονιάς: ζωγραφίζεται σε σταθερό καμβά 1080×1350 (αναλογία 4:5,
 * κατάλληλη για κοινοποίηση) και κλιμακώνεται για την προβολή στην οθόνη. Η ίδια μέθοδος
 * paintCard χρησιμοποιείται και για την εξαγωγή σε PNG, ώστε ό,τι βλέπεις να είναι ό,τι αποθηκεύεις.
 */
public class WrappedCard extends JComponent {

    public static final int W = 1080, H = 1350;

    /** Όλα όσα δείχνει η κάρτα — υπολογίζονται στο StatsView. */
    public record Data(int year, int completed, int[] byType, int minutes, int[] minutesByType,
                       List<String> topTitles, List<Integer> topRatings, List<Image> topCovers, List<Color> topColors,
                       String personName, String personRole, int personCount,
                       String topGenre, String busiestMonth, int busiestCount,
                       String first, String last, int platinums, int rewatches, int longestStreak,
                       String quote, String quoteSource, Color accent) {}

    private static final String[] TYPE_NAMES = {"Ταινίες", "Σειρές", "Βιβλία", "Games"};
    private static final Color[] TYPE_COLORS = {
            new Color(77, 154, 236), new Color(150, 110, 245), new Color(52, 211, 153), new Color(251, 176, 59)};

    private final Data d;

    public WrappedCard(Data d) { this.d = d; }

    @Override public Dimension getPreferredSize() { return new Dimension(W * 2 / 3, H * 2 / 3); }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        double sc = Math.min(getWidth() / (double) W, getHeight() / (double) H);
        g2.translate((getWidth() - W * sc) / 2, (getHeight() - H * sc) / 2);
        g2.scale(sc, sc);
        paintCard(g2);
        g2.dispose();
    }

    /** Εικόνα σε πλήρη ανάλυση για αποθήκευση / αντιγραφή. */
    public BufferedImage render() {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        paintCard(g2);
        g2.dispose();
        return img;
    }

    private void paintCard(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

        // Φοντο: βαθυ μπλε προς το χρωμα εμφασης, με δυο απαλους κυκλους για βαθος
        Color deep = new Color(14, 17, 34);
        g.setPaint(new GradientPaint(0, 0, deep, W, H, Theme.mix(d.accent(), deep, 0.45f)));
        g.fillRect(0, 0, W, H);
        g.setColor(new Color(255, 255, 255, 14));
        g.fill(new Ellipse2D.Double(W - 420, -220, 700, 700));
        g.fill(new Ellipse2D.Double(-260, H - 420, 620, 620));

        int x = 80;
        // Κεφαλιδα
        g.setColor(new Color(255, 255, 255, 170));
        g.setFont(Fonts.ui(Font.BOLD, 30));
        g.drawString("MEDIAHUB WRAPPED", x, 120);
        g.setColor(Color.WHITE);
        g.setFont(Fonts.ui(Font.BOLD, 150));
        g.drawString(String.valueOf(d.year()), x - 8, 270);

        // Μεγαλος αριθμος + ωρες
        g.setFont(Fonts.ui(Font.BOLD, 92));
        g.drawString(String.valueOf(d.completed()), x, 420);
        int nw = g.getFontMetrics().stringWidth(String.valueOf(d.completed()));
        g.setFont(Fonts.ui(Font.PLAIN, 34));
        g.setColor(new Color(255, 255, 255, 210));
        g.drawString(d.completed() == 1 ? "ολοκληρωμένο" : "ολοκληρωμένα", x + nw + 22, 385);
        String time = d.minutes() > 0 ? hours(d.minutes()) + " συνολικά" : "";
        g.drawString(time, x + nw + 22, 425);

        // Μπαρα ανα τυπο (με βαση τις ωρες αν υπαρχουν, αλλιως το πληθος)
        int[] basis = d.minutes() > 0 ? d.minutesByType() : d.byType();
        int sum = 0; for (int v : basis) sum += v;
        int by = 470, bw = W - 2 * x, bh = 22;
        g.setColor(new Color(255, 255, 255, 30));
        g.fill(new RoundRectangle2D.Double(x, by, bw, bh, bh, bh));
        if (sum > 0) {
            Shape clip = g.getClip();
            g.clip(new RoundRectangle2D.Double(x, by, bw, bh, bh, bh));
            double cx = x;
            for (int t = 0; t < 4; t++) {
                double w = bw * basis[t] / (double) sum;
                g.setColor(TYPE_COLORS[t]); g.fill(new Rectangle2D.Double(cx, by, w + 1, bh));
                cx += w;
            }
            g.setClip(clip);
        }
        g.setFont(Fonts.ui(Font.PLAIN, 24));
        int lx = x;
        for (int t = 0; t < 4; t++) {
            if (d.byType()[t] == 0) continue;
            String lbl = TYPE_NAMES[t] + " " + d.byType()[t] + (sum > 0 && d.minutes() > 0 ? " · " + Math.round(100.0 * basis[t] / sum) + "%" : "");
            g.setColor(TYPE_COLORS[t]); g.fill(new Ellipse2D.Double(lx, by + 44, 14, 14));
            g.setColor(new Color(255, 255, 255, 200)); g.drawString(lbl, lx + 22, by + 58);
            lx += g.getFontMetrics().stringWidth(lbl) + 56;
        }

        // Κορυφαια της χρονιας: εξωφυλλα
        int ty = 590;
        g.setColor(new Color(255, 255, 255, 170));
        g.setFont(Fonts.ui(Font.BOLD, 26));
        g.drawString("ΤΑ ΚΟΡΥΦΑΙΑ ΣΟΥ", x, ty);
        int cw = 168, ch = 240, gap = (W - 2 * x - 5 * cw) / 4;
        for (int k = 0; k < Math.min(5, d.topTitles().size()); k++) {
            int cx = x + k * (cw + gap), cy = ty + 24;
            RoundRectangle2D r = new RoundRectangle2D.Double(cx, cy, cw, ch, 18, 18);
            g.setColor(new Color(0, 0, 0, 70)); g.fill(new RoundRectangle2D.Double(cx + 4, cy + 8, cw, ch, 18, 18));
            Shape clip = g.getClip(); g.clip(r);
            Image cover = d.topCovers().get(k);
            if (cover != null) g.drawImage(cover, cx, cy, cw, ch, null);
            else {
                g.setColor(d.topColors().get(k)); g.fill(r);
                g.setColor(new Color(255, 255, 255, 230)); g.setFont(Fonts.ui(Font.BOLD, 22));
                drawWrapped(g, d.topTitles().get(k), cx + 14, cy + 40, cw - 28, 4, 27);
            }
            g.setClip(clip);
            g.setColor(new Color(255, 255, 255, 40)); g.setStroke(new BasicStroke(2)); g.draw(r);
            g.setFont(Fonts.ui(Font.BOLD, 40)); g.setColor(Color.WHITE);
            g.drawString(String.valueOf(k + 1), cx + 10, cy + ch + 46);
            g.setFont(Fonts.symbol(Font.PLAIN, 22)); g.setColor(new Color(251, 191, 36));
            g.drawString("★".repeat(Math.max(0, d.topRatings().get(k))), cx + 44, cy + ch + 40);
            g.setFont(Fonts.ui(Font.PLAIN, 20)); g.setColor(new Color(255, 255, 255, 210));
            drawWrapped(g, d.topTitles().get(k), cx, cy + ch + 72, cw, 2, 24);
        }
        if (d.topTitles().isEmpty()) {
            g.setFont(Fonts.ui(Font.PLAIN, 26)); g.setColor(new Color(255, 255, 255, 160));
            g.drawString("Βαθμολόγησε όσα τελείωσες για να εμφανιστούν εδώ.", x, ty + 70);
        }

        // Πλεγμα γεγονοτων 2×3
        int gy = 1000, colW = (W - 2 * x) / 3;
        String[][] facts = {
                {d.personName().isEmpty() ? "—" : d.personName(), d.personName().isEmpty() ? "Πρόσωπο της χρονιάς" : d.personRole() + " της χρονιάς · " + d.personCount()},
                {d.topGenre().isEmpty() ? "—" : d.topGenre(), "Αγαπημένο είδος"},
                {d.busiestMonth().isEmpty() ? "—" : d.busiestMonth(), d.busiestMonth().isEmpty() ? "Πιο γεμάτος μήνας" : "Πιο γεμάτος μήνας · " + d.busiestCount()},
                {d.longestStreak() > 1 ? d.longestStreak() + " μέρες" : "—", "Μεγαλύτερο σερί"},
                {String.valueOf(d.rewatches()), "Ξαναείδες / ξαναδιάβασες"},
                {String.valueOf(d.platinums()), "Platinum τρόπαια"}};
        for (int k = 0; k < 6; k++) {
            int fx = x + (k % 3) * colW, fy = gy + (k / 3) * 120;
            // μεγαλα ονοματα: μικροτερη γραμματοσειρα πριν καταφυγουμε σε «…»
            int fs = 36;
            g.setFont(Fonts.ui(Font.BOLD, fs));
            while (fs > 24 && g.getFontMetrics().stringWidth(facts[k][0]) > colW - 30) g.setFont(Fonts.ui(Font.BOLD, --fs));
            g.setColor(Color.WHITE);
            drawFit(g, facts[k][0], fx, fy, colW - 30);
            g.setFont(Fonts.ui(Font.PLAIN, 21)); g.setColor(new Color(255, 255, 255, 165));
            drawFit(g, facts[k][1], fx, fy + 34, colW - 24);
        }

        // Αποσπασμα (αν υπαρχει) ή πρωτο/τελευταιο
        g.setFont(Fonts.ui(Font.ITALIC, 24)); g.setColor(new Color(255, 255, 255, 200));
        String foot = !d.quote().isEmpty() ? "«" + d.quote() + "» — " + d.quoteSource()
                : (!d.first().isEmpty() ? "Ξεκίνησες με «" + d.first() + "» και έκλεισες με «" + d.last() + "»" : "");
        drawWrapped(g, foot, x, 1275, W - 2 * x, 2, 30);
    }

    private static String hours(int minutes) {
        int h = Math.round(minutes / 60f);
        return h == 1 ? "1 ώρα" : h + " ώρες";
    }

    private static void drawFit(Graphics2D g, String s, int x, int y, int maxW) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(s) <= maxW) { g.drawString(s, x, y); return; }
        String t = s;
        while (t.length() > 1 && fm.stringWidth(t + "…") > maxW) t = t.substring(0, t.length() - 1);
        g.drawString(t.trim() + "…", x, y);
    }

    private static void drawWrapped(Graphics2D g, String s, int x, int y, int maxW, int maxLines, int lineH) {
        if (s == null || s.isEmpty()) return;
        FontMetrics fm = g.getFontMetrics();
        String[] words = s.split("\\s+");
        StringBuilder line = new StringBuilder();
        int lines = 0;
        for (int i = 0; i < words.length; i++) {
            String tryL = line.length() == 0 ? words[i] : line + " " + words[i];
            if (fm.stringWidth(tryL) <= maxW) { line = new StringBuilder(tryL); continue; }
            if (lines == maxLines - 1) { drawFit(g, line + " " + words[i] + "…", x, y + lines * lineH, maxW); return; }
            g.drawString(line.toString(), x, y + lines * lineH); lines++;
            line = new StringBuilder(words[i]);
        }
        if (line.length() > 0) drawFit(g, line.toString(), x, y + lines * lineH, maxW);
    }
}
