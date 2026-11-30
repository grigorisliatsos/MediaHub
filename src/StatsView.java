import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.geom.*;
import javax.imageio.*;
import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Η καρτέλα «Στατιστικά»: σύνοψη ανά τύπο, χρόνος θέασης/ανάγνωσης, στόχος χρονιάς, μηνιαίο
 * γράφημα και heatmap δραστηριότητας, καθώς και το «Wrapped» της χρονιάς.
 *
 * Διαβάζει τη συλλογή από το {@link Main} και γεμίζει το statsPanel του· δεν αλλάζει δεδομένα.
 */
final class StatsView {

    private final Main app;

    StatsView(Main app) { this.app = app; }

    // Περιοδος που δειχνει η καρτελα: 0 = συνολικα, αλλιως μια χρονια (αναδρομη)
    int year = 0;

    void refreshStats() {
        app.statsPanel.removeAll();
        int wrappedYear = year > 0 ? year : LocalDate.now().getYear();

        // Κεφαλιδα + κουμπι εξαγωγης αναφορας
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
        head.setAlignmentX(Component.LEFT_ALIGNMENT); head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        JLabel htitle = new JLabel(year > 0 ? "Η χρονιά σου: " + year : "Στατιστικά συλλογής");
        htitle.setFont(Fonts.ui(Font.BOLD,16)); htitle.setForeground(Theme.txt());
        JButton exportBtn = Ui.smallBtn(year > 0 ? "Αναφορά " + year + " (HTML)" : "Εξαγωγή αναφοράς (HTML)");
        exportBtn.addActionListener(e -> app.reportExporter.exportReport(year));
        JButton wrappedBtn = Ui.primaryBtn("Wrapped " + wrappedYear);
        wrappedBtn.setFont(Fonts.ui(Font.BOLD, 12)); wrappedBtn.setBorder(new EmptyBorder(6,14,6,14));
        wrappedBtn.setToolTipText("Η χρονιά σου σε μία εικόνα (Ctrl+W)");
        wrappedBtn.addActionListener(e -> openWrappedDialog(wrappedYear));
        JButton graphBtn = Ui.smallBtn("Γράφος συνεργασιών");
        graphBtn.addActionListener(e -> app.openCollabGraph());
        JPanel hr = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); hr.setOpaque(false);
        hr.add(graphBtn); hr.add(exportBtn); hr.add(wrappedBtn);
        head.add(htitle, BorderLayout.WEST); head.add(hr, BorderLayout.EAST);
        app.statsPanel.add(head); app.statsPanel.add(Ui.vgap(10));
        app.statsPanel.add(periodChips()); app.statsPanel.add(Ui.vgap(16));
        if (year > 0) { buildYearView(year); return; }

        long movies = app.collection.stream().filter(i->i instanceof Movie).count();
        long series = app.collection.stream().filter(i->i instanceof Series).count();
        long books  = app.collection.stream().filter(i->i instanceof Book).count();
        long games  = app.collection.stream().filter(i->i instanceof VideoGame).count();
        double avg  = app.collection.stream().mapToInt(i->i.getRating()).filter(r->r>0).average().orElse(0);
        long platinums = app.collection.stream().filter(i -> i instanceof VideoGame && ((VideoGame) i).hasPlatinum()).count();
        long favs   = app.collection.stream().filter(i->i.isFavorite()).count();
        long completed = app.collection.stream().filter(i->"completed".equals(i.getStatusKey())).count();
        long inProgress = app.collection.stream().filter(i->"in_progress".equals(i.getStatusKey())).count();
        int completedThisYear = (int) app.collection.stream()
                .filter(i->"completed".equals(i.getStatusKey()))
                .filter(i->endYearOf(i)==LocalDate.now().getYear()).count();

        String topGenre = "Κανένα";
        if (!app.collection.isEmpty()) {
            topGenre = app.collection.stream()
                    .collect(Collectors.groupingBy(MediaItem::getGenre, Collectors.counting()))
                    .entrySet().stream().max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey).orElse("Κανένα");
        }

        JPanel cards=new JPanel(new GridLayout(1,5,10,0));
        cards.setOpaque(false); cards.setAlignmentX(Component.LEFT_ALIGNMENT); cards.setMaximumSize(new Dimension(Integer.MAX_VALUE,100));
        cards.add(statCard("Σύνολο",  String.valueOf(app.collection.size()), Theme.accent()));
        cards.add(statCard("Ταινίες", String.valueOf(movies),  Theme.movieCol()));
        cards.add(statCard("Σειρές",  String.valueOf(series),  Theme.seriesCol()));
        cards.add(statCard("Βιβλία",  String.valueOf(books),   Theme.bookCol()));
        cards.add(statCard("Games",   String.valueOf(games),   Theme.gameCol()));
        app.statsPanel.add(cards); app.statsPanel.add(Ui.vgap(12));

        JPanel cards2=new JPanel(new GridLayout(1,4,10,0));
        cards2.setOpaque(false); cards2.setAlignmentX(Component.LEFT_ALIGNMENT); cards2.setMaximumSize(new Dimension(Integer.MAX_VALUE,100));
        cards2.add(statCard("Μ.Ο. βαθμ.", String.format("%.1f", avg), new Color(234,179,8)));
        cards2.add(statCard("Αγαπημένα", String.valueOf(favs), new Color(229,73,109)));
        cards2.add(statCard("Ολοκληρωμένα", String.valueOf(completed), Theme.statusColor("completed")));
        cards2.add(statCard("Σε εξέλιξη", String.valueOf(inProgress), Theme.statusColor("in_progress")));
        app.statsPanel.add(cards2); app.statsPanel.add(Ui.vgap(20));

        JPanel extraStats = new JPanel(new GridLayout(1, 3, 10, 0));
        extraStats.setOpaque(false); extraStats.setAlignmentX(Component.LEFT_ALIGNMENT);
        extraStats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel genreLbl=new JLabel("Δημοφιλέστερο είδος: " + topGenre,
                new GlyphIcon(GlyphIcon.Kind.FLAME, new Color(234,88,12), 16,16), SwingConstants.LEFT);
        genreLbl.setFont(Theme.FONT_BODY); genreLbl.setForeground(Theme.accent()); genreLbl.setIconTextGap(6);
        JLabel platLbl=new JLabel("Platinum: " + platinums,
                new GlyphIcon(GlyphIcon.Kind.TROPHY, Theme.gameCol(), 16,16), SwingConstants.LEFT);
        platLbl.setFont(Theme.FONT_BODY); platLbl.setForeground(Theme.gameCol()); platLbl.setIconTextGap(6);
        JLabel cyLbl=new JLabel("Ολοκληρώθηκαν φέτος: " + completedThisYear,
                new GlyphIcon(GlyphIcon.Kind.CHECK, Theme.statusColor("completed"), 16,16), SwingConstants.LEFT);
        cyLbl.setFont(Theme.FONT_BODY); cyLbl.setForeground(Theme.statusColor("completed")); cyLbl.setIconTextGap(6);
        extraStats.add(genreLbl); extraStats.add(platLbl); extraStats.add(cyLbl);
        app.statsPanel.add(extraStats); app.statsPanel.add(Ui.vgap(20));

        // ── Ετησιος στοχος ──
        app.statsPanel.add(goalPanel(completedThisYear)); app.statsPanel.add(Ui.vgap(22));

        // ── Χρονος ──
        app.statsPanel.add(statsHeading("Χρόνος")); app.statsPanel.add(Ui.vgap(8));
        app.statsPanel.add(timePanel()); app.statsPanel.add(Ui.vgap(22));

        // ── Ανα χρονια (κλικ -> αναδρομη της χρονιας) ──
        List<Integer> yrs = activeYears();
        if (yrs.size() > 1 || (yrs.size() == 1 && !completedIn(yrs.get(0)).isEmpty())) {
            app.statsPanel.add(statsHeading("Ανά χρονιά")); app.statsPanel.add(Ui.vgap(2));
            JLabel ys = new JLabel("Ολοκληρωμένα και ώρες κάθε χρονιάς. Κλικ σε μια χρονιά για την αναδρομή της.");
            ys.setFont(Theme.FONT_SMALL); ys.setForeground(Theme.txtMuted()); ys.setAlignmentX(Component.LEFT_ALIGNMENT);
            app.statsPanel.add(ys); app.statsPanel.add(Ui.vgap(10));
            app.statsPanel.add(yearsComparison(yrs)); app.statsPanel.add(Ui.vgap(22));
        }

        // ── Ολοκληρωμενα ανα μηνα (12 μηνες, στοιβαγμενα ανα τυπο) ──
        int[][] monthly = new int[12][4];
        YearMonth thisMonth = YearMonth.now();
        Map<LocalDate, List<String>> activity = new HashMap<>();
        for (MediaItem i : app.collection) {
            int t = i instanceof Movie ? 0 : i instanceof Series ? 1 : i instanceof Book ? 2 : 3;
            LocalDate done = Fmt.completionDate(i);
            if (done != null && "completed".equals(i.getStatusKey())) {
                long diff = Fmt.ChronoUnitMonths(YearMonth.from(done), thisMonth);
                if (diff >= 0 && diff < 12) monthly[(int) (11 - diff)][t]++;
            }
            if (done != null) activity.computeIfAbsent(done, d -> new ArrayList<>()).add("✓ " + i.getTitle() + " (ολοκλήρωση)");
            LocalDate start = Fmt.parseDate(Fmt.startDateOf(i));
            if (start != null && !start.equals(done)) activity.computeIfAbsent(start, d -> new ArrayList<>()).add("▶ " + i.getTitle() + " (έναρξη)");
            if (i instanceof VideoGame g && g.hasPlatinum()) {
                LocalDate pd = Fmt.parseDate(g.getPlatinumDate());
                if (pd != null) activity.computeIfAbsent(pd, d -> new ArrayList<>()).add("🏆 " + i.getTitle() + " (Platinum)");
            }
        }
        app.statsPanel.add(statsHeading("Ολοκληρωμένα ανά μήνα")); app.statsPanel.add(Ui.vgap(4));
        app.statsPanel.add(typeLegend()); app.statsPanel.add(Ui.vgap(6));
        MonthlyChart mc = new MonthlyChart(monthly); mc.setAlignmentX(Component.LEFT_ALIGNMENT);
        app.statsPanel.add(mc); app.statsPanel.add(Ui.vgap(22));

        app.statsPanel.add(statsHeading("Δραστηριότητα τελευταίου έτους")); app.statsPanel.add(Ui.vgap(2));
        JLabel actSub = new JLabel("Κάθε κουτάκι είναι μία μέρα — έναρξη ή ολοκλήρωση μιας καταχώρησης. Πέρνα το ποντίκι από πάνω για λεπτομέρειες.");
        actSub.setFont(Theme.FONT_SMALL); actSub.setForeground(Theme.txtMuted()); actSub.setAlignmentX(Component.LEFT_ALIGNMENT);
        app.statsPanel.add(actSub); app.statsPanel.add(Ui.vgap(10));
        ActivityHeatmap hm = new ActivityHeatmap(activity); hm.setAlignmentX(Component.LEFT_ALIGNMENT);
        app.statsPanel.add(hm); app.statsPanel.add(Ui.vgap(24));

        // Donut chart: οπτικη περιληψη της κατανομης ανα τυπο (με ζωντανο sweep-in animation)
        DonutChart donut = new DonutChart();
        donut.setCenterTextColor(Theme.txt());
        donut.setPreferredSize(new Dimension(150, 150));
        donut.setMaximumSize(new Dimension(150, 150));
        List<DonutChart.Slice> donutSlices = new ArrayList<>();
        if (movies > 0) donutSlices.add(new DonutChart.Slice("Ταινίες", movies, Theme.movieCol()));
        if (series > 0) donutSlices.add(new DonutChart.Slice("Σειρές", series, Theme.seriesCol()));
        if (books  > 0) donutSlices.add(new DonutChart.Slice("Βιβλία", books, Theme.bookCol()));
        if (games  > 0) donutSlices.add(new DonutChart.Slice("Games", games, Theme.gameCol()));
        donut.setData(donutSlices);

        JPanel donutLegend = new JPanel();
        donutLegend.setOpaque(false);
        donutLegend.setLayout(new BoxLayout(donutLegend, BoxLayout.Y_AXIS));
        for (DonutChart.Slice sl : donutSlices) {
            String hex = String.format("#%02x%02x%02x", sl.color.getRed(), sl.color.getGreen(), sl.color.getBlue());
            JLabel legLbl = new JLabel("<html><font color='" + hex + "'>&#9679;</font>&nbsp;&nbsp;" + sl.label + ": " + (int) sl.value + "</html>");
            legLbl.setFont(Theme.FONT_SMALL); legLbl.setForeground(Theme.txtMuted());
            legLbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            donutLegend.add(legLbl); donutLegend.add(Box.createRigidArea(new Dimension(0, 6)));
        }

        JPanel donutRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 24, 0));
        donutRow.setOpaque(false); donutRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        donutRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        donutRow.add(donut); donutRow.add(donutLegend);
        app.statsPanel.add(donutRow); app.statsPanel.add(Ui.vgap(20));

        // Κατανομη ανα τυπο
        JLabel ct=new JLabel("Κατανομή ανά τύπο");
        ct.setFont(Fonts.ui(Font.BOLD,14)); ct.setForeground(Theme.txt()); ct.setAlignmentX(Component.LEFT_ALIGNMENT);
        app.statsPanel.add(ct); app.statsPanel.add(Ui.vgap(10));
        int total=Math.max(app.collection.size(),1);
        app.statsPanel.add(barRow("Ταινίες",(int)movies,total,Theme.movieCol())); app.statsPanel.add(Ui.vgap(6));
        app.statsPanel.add(barRow("Σειρές", (int)series,total,Theme.seriesCol())); app.statsPanel.add(Ui.vgap(6));
        app.statsPanel.add(barRow("Βιβλία", (int)books, total,Theme.bookCol()));   app.statsPanel.add(Ui.vgap(6));
        app.statsPanel.add(barRow("Games",  (int)games, total,Theme.gameCol()));   app.statsPanel.add(Ui.vgap(20));

        // Ιστογραμμα βαθμολογιων
        JLabel rh=new JLabel("Κατανομή βαθμολογιών");
        rh.setFont(Fonts.ui(Font.BOLD,14)); rh.setForeground(Theme.txt()); rh.setAlignmentX(Component.LEFT_ALIGNMENT);
        app.statsPanel.add(rh); app.statsPanel.add(Ui.vgap(10));
        int[] rc = new int[6];
        for (MediaItem i : app.collection) if (i.getRating()>=1 && i.getRating()<=5) rc[i.getRating()]++;
        int maxRating = 1; for (int s=1;s<=5;s++) maxRating = Math.max(maxRating, rc[s]);
        for (int s=5;s>=1;s--) { app.statsPanel.add(barRow(Fmt.starsStr(s), rc[s], maxRating, new Color(234,179,8), Theme.FONT_SYM)); app.statsPanel.add(Ui.vgap(6)); }
        app.statsPanel.add(Ui.vgap(14));

        // Εγγραφες ανα ετος (top)
        Map<Integer,Long> byYear = app.collection.stream().collect(Collectors.groupingBy(MediaItem::getYear, Collectors.counting()));
        if (!byYear.isEmpty()) {
            JLabel yh=new JLabel("Έτη κυκλοφορίας (κορυφαία)");
            yh.setFont(Fonts.ui(Font.BOLD,14)); yh.setForeground(Theme.txt()); yh.setAlignmentX(Component.LEFT_ALIGNMENT);
            app.statsPanel.add(yh); app.statsPanel.add(Ui.vgap(10));
            long maxY = byYear.values().stream().mapToLong(Long::longValue).max().orElse(1);
            byYear.entrySet().stream()
                    .sorted(Map.Entry.<Integer,Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey(Comparator.reverseOrder())))
                    .limit(6)
                    .forEach(en -> { app.statsPanel.add(barRow(String.valueOf(en.getKey()), en.getValue().intValue(), (int)maxY, Theme.accent())); app.statsPanel.add(Ui.vgap(6)); });
            app.statsPanel.add(Ui.vgap(14));
        }

        if (!app.collection.isEmpty()) {
            JLabel topT=new JLabel("Top αξιολογήσεις");
            topT.setFont(Fonts.ui(Font.BOLD,14)); topT.setForeground(Theme.txt()); topT.setAlignmentX(Component.LEFT_ALIGNMENT);
            app.statsPanel.add(topT); app.statsPanel.add(Ui.vgap(8));
            app.collection.stream().filter(i->i.getRating()>0)
                    .sorted(Comparator.comparingInt((MediaItem i)->i.getRating()).reversed()).limit(5)
                    .forEach(i -> {
                        JLabel lbl=new JLabel(Fmt.starsStr(i.getRating())+"  "+i.getTitle()+"  ("+i.getYear()+")  ["+Fmt.typeLabel(i)+"]");
                        lbl.setFont(Theme.FONT_SYM); lbl.setForeground(Theme.txt()); lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
                        app.statsPanel.add(lbl); app.statsPanel.add(Ui.vgap(4));
                    });
        }
        app.statsPanel.add(Box.createVerticalGlue());
        app.statsPanel.revalidate(); app.statsPanel.repaint();
    }

    // ── Περιοδος: Συνολικα / 2026 / 2025 / ... ─────────────────────────────────

    // Χρονιες με δραστηριοτητα (ολοκληρωση, εναρξη, επαναληψη, platinum) + η τρεχουσα, νεοτερη πρωτη
    List<Integer> activeYears() {
        TreeSet<Integer> ys = new TreeSet<>(Comparator.reverseOrder());
        ys.add(LocalDate.now().getYear());
        for (MediaItem i : app.collection) {
            LocalDate d = Fmt.completionDate(i), s = Fmt.parseDate(Fmt.startDateOf(i));
            if (d != null) ys.add(d.getYear());
            if (s != null) ys.add(s.getYear());
            for (MediaItem.LogEntry le : i.getWatchLog()) { LocalDate l = Fmt.parseDate(le.getDate()); if (l != null) ys.add(l.getYear()); }
        }
        ys.removeIf(y -> y > LocalDate.now().getYear() || y < 1900);   // λαθος ημερομηνιες στο μελλον/αρχαια
        return new ArrayList<>(ys);
    }

    // Οσα ολοκληρωθηκαν μια χρονια, με τη σειρα ολοκληρωσης
    List<MediaItem> completedIn(int y) {
        return app.collection.stream().filter(i -> "completed".equals(i.getStatusKey()))
                .filter(i -> { LocalDate d = Fmt.completionDate(i); return d != null && d.getYear() == y; })
                .sorted(Comparator.comparing(Fmt::completionDate)).collect(Collectors.toList());
    }

    private JPanel periodChips() {
        JPanel row = new JPanel(new WrapLayout(FlowLayout.LEFT, 6, 4)); row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel("Περίοδος:"); l.setFont(Theme.FONT_SMALL); l.setForeground(Theme.txtMuted());
        row.add(l);
        List<Integer> ys = new ArrayList<>(); ys.add(0); ys.addAll(activeYears());
        for (int y : ys) {
            ChipButton c = new ChipButton(y == 0 ? "Συνολικά" : String.valueOf(y), String.valueOf(y), y == year);
            c.setToolTipText(y == 0 ? "Όλη η συλλογή" : "Αναδρομή " + y);
            c.addActionListener(e -> { year = y; refreshStats(); scrollStatsToTop(); });
            row.add(c);
        }
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height + 40));
        return row;
    }

    private void scrollStatsToTop() {
        JScrollPane sp = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, app.statsPanel);
        if (sp != null) SwingUtilities.invokeLater(() -> sp.getVerticalScrollBar().setValue(0));
    }

    // Γραμμη ανα χρονια: χρονια | στοιβαγμενη μπαρα ανα τυπο | αριθμοι. Κλικ -> αναδρομη.
    private JPanel yearsComparison(List<Integer> yrs) {
        JPanel box = new JPanel(); box.setOpaque(false); box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        Map<Integer, int[]> byType = new LinkedHashMap<>();
        int max = 1;
        for (int y : yrs) {
            int[] c = new int[4];
            for (MediaItem i : completedIn(y)) c[Fmt.typeIndex(i)]++;
            byType.put(y, c); max = Math.max(max, Arrays.stream(c).sum());
        }
        Color[] cols = {Theme.movieCol(), Theme.seriesCol(), Theme.bookCol(), Theme.gameCol()};
        final int maxF = max;
        for (int y : yrs) {
            int[] c = byType.get(y);
            int total = Arrays.stream(c).sum();
            int minutes = 0; for (MediaItem i : app.collection) minutes += minutesIn(i, y);
            double avg = completedIn(y).stream().mapToInt(MediaItem::getRating).filter(r -> r > 0).average().orElse(0);
            HoverCard row = new HoverCard(); row.setLayout(new BorderLayout(14, 0));
            row.setBorder(new CompoundBorder(new LineBorder(Theme.border(), 1, true), new EmptyBorder(8, 12, 8, 12)));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, Fonts.scaled(44)));
            JLabel yl = new JLabel(String.valueOf(y)); yl.setFont(Fonts.ui(Font.BOLD, 15)); yl.setForeground(Theme.accent());
            yl.setPreferredSize(new Dimension(Fonts.scaled(52), 10));
            row.add(yl, BorderLayout.WEST);
            JComponent bar = new JComponent() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int h = 12, yy = (getHeight() - h) / 2;
                    float full = getWidth() * total / (float) maxF, x = 0;
                    g2.setColor(Theme.surface2()); g2.fill(new RoundRectangle2D.Float(0, yy, getWidth(), h, h, h));
                    if (total > 0) {
                        g2.clip(new RoundRectangle2D.Float(0, yy, Math.max(h, full), h, h, h));
                        for (int t = 0; t < 4; t++) { float w = full * c[t] / total; g2.setColor(cols[t]); g2.fill(new Rectangle2D.Float(x, yy, w + 1, h)); x += w; }
                    }
                    g2.dispose();
                }
            };
            row.add(bar, BorderLayout.CENTER);
            String txt = total + (total == 1 ? " ολοκληρωμένο" : " ολοκληρωμένα") + "  ·  " + Math.round(minutes / 60f) + " ώρ."
                    + (avg > 0 ? "  ·  " + String.format("%.1f", avg) + " ★" : "");
            JLabel nl = new JLabel(txt); nl.setFont(Theme.FONT_SYM); nl.setForeground(Theme.txtMuted());
            nl.setPreferredSize(new Dimension(Fonts.scaled(250), 10)); nl.setHorizontalAlignment(SwingConstants.RIGHT);
            row.add(nl, BorderLayout.EAST);
            StringBuilder tip = new StringBuilder("<html><b>" + y + "</b>");
            String[] names = {"Ταινίες", "Σειρές", "Βιβλία", "Games"};
            for (int t = 0; t < 4; t++) if (c[t] > 0) tip.append("<br>").append(names[t]).append(": ").append(c[t]);
            row.setToolTipText(tip.append("<br><i>κλικ για αναδρομή</i></html>").toString());
            row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            row.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) { year = y; refreshStats(); scrollStatsToTop(); }
            });
            box.add(row); box.add(Ui.vgap(6));
        }
        return box;
    }

    // ── Αναδρομη μιας χρονιας ──────────────────────────────────────────────────
    private void buildYearView(int y) {
        JPanel sp = app.statsPanel;
        List<MediaItem> done = completedIn(y);
        int[] byType = new int[4];
        for (MediaItem i : done) byType[Fmt.typeIndex(i)]++;
        double avg = done.stream().mapToInt(MediaItem::getRating).filter(r -> r > 0).average().orElse(0);
        long favs = done.stream().filter(MediaItem::isFavorite).count();
        long started = app.collection.stream().filter(i -> { LocalDate s = Fmt.parseDate(Fmt.startDateOf(i)); return s != null && s.getYear() == y; }).count();
        long added = app.collection.stream().filter(i -> i.getAdded() > 0
                && Instant.ofEpochMilli(i.getAdded()).atZone(ZoneId.systemDefault()).getYear() == y).count();
        int rewatches = 0, plat = 0;
        for (MediaItem i : app.collection) {
            for (MediaItem.LogEntry le : i.getWatchLog()) { LocalDate d = Fmt.parseDate(le.getDate()); if (d != null && d.getYear() == y) rewatches++; }
            if (i instanceof VideoGame g && g.hasPlatinum()) { LocalDate d = Fmt.parseDate(g.getPlatinumDate()); if (d != null && d.getYear() == y) plat++; }
        }

        JPanel cards = new JPanel(new GridLayout(1, 5, 10, 0));
        cards.setOpaque(false); cards.setAlignmentX(Component.LEFT_ALIGNMENT); cards.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        cards.add(statCard("Ολοκληρώθηκαν", String.valueOf(done.size()), Theme.accent()));
        cards.add(statCard("Ταινίες", String.valueOf(byType[0]), Theme.movieCol()));
        cards.add(statCard("Σειρές",  String.valueOf(byType[1]), Theme.seriesCol()));
        cards.add(statCard("Βιβλία",  String.valueOf(byType[2]), Theme.bookCol()));
        cards.add(statCard("Games",   String.valueOf(byType[3]), Theme.gameCol()));
        sp.add(cards); sp.add(Ui.vgap(12));
        JPanel cards2 = new JPanel(new GridLayout(1, 4, 10, 0));
        cards2.setOpaque(false); cards2.setAlignmentX(Component.LEFT_ALIGNMENT); cards2.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        cards2.add(statCard("Μ.Ο. βαθμ.", avg > 0 ? String.format("%.1f", avg) : "—", new Color(234,179,8)));
        cards2.add(statCard("Αγαπημένα", String.valueOf(favs), new Color(229,73,109)));
        cards2.add(statCard("Ξεκίνησαν", String.valueOf(started), Theme.statusColor("in_progress")));
        cards2.add(statCard("Νέα στη συλλογή", String.valueOf(added), Theme.txtMuted()));
        sp.add(cards2); sp.add(Ui.vgap(16));

        // Συγκριση με την προηγουμενη χρονια + μικρα στοιχεια
        int prevDone = completedIn(y - 1).size();
        int minutes = 0, prevMinutes = 0;
        for (MediaItem i : app.collection) { minutes += minutesIn(i, y); prevMinutes += minutesIn(i, y - 1); }
        String topGenre = done.stream().filter(i -> !i.getGenre().isBlank())
                .collect(Collectors.groupingBy(MediaItem::getGenre, Collectors.counting()))
                .entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("—");
        JPanel extra = new JPanel(new GridLayout(1, 3, 10, 0));
        extra.setOpaque(false); extra.setAlignmentX(Component.LEFT_ALIGNMENT); extra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel g1 = new JLabel("Δημοφιλέστερο είδος: " + topGenre, new GlyphIcon(GlyphIcon.Kind.FLAME, new Color(234,88,12), 16,16), SwingConstants.LEFT);
        g1.setFont(Theme.FONT_BODY); g1.setForeground(Theme.accent()); g1.setIconTextGap(6);
        JLabel g2 = new JLabel("Platinum: " + plat + "   ·   Επαναλήψεις: " + rewatches, new GlyphIcon(GlyphIcon.Kind.TROPHY, Theme.gameCol(), 16,16), SwingConstants.LEFT);
        g2.setFont(Theme.FONT_BODY); g2.setForeground(Theme.gameCol()); g2.setIconTextGap(6);
        JLabel g3 = new JLabel();
        if (prevDone > 0 || prevMinutes > 0) {
            int dd = done.size() - prevDone, dh = Math.round(minutes / 60f) - Math.round(prevMinutes / 60f);
            g3.setText("vs " + (y - 1) + ":  " + (dd >= 0 ? "+" : "−") + Math.abs(dd) + " ολοκλ.  ·  " + (dh >= 0 ? "+" : "−") + Math.abs(dh) + " ώρες");
            g3.setToolTipText("Σε σχέση με το " + (y - 1) + ": " + prevDone + " ολοκληρωμένα, " + Math.round(prevMinutes / 60f) + " ώρες");
            g3.setForeground(dd >= 0 && dh >= 0 ? Theme.statusColor("completed") : Theme.txtMuted());
        } else { g3.setText("Πρώτη χρονιά με καταγραφές"); g3.setForeground(Theme.txtMuted()); }
        g3.setFont(Theme.FONT_BODY);
        extra.add(g1); extra.add(g2); extra.add(g3);
        sp.add(extra); sp.add(Ui.vgap(20));

        if (y == LocalDate.now().getYear()) { sp.add(goalPanel(done.size())); sp.add(Ui.vgap(22)); }

        sp.add(statsHeading("Χρόνος")); sp.add(Ui.vgap(8));
        sp.add(timePanel(y)); sp.add(Ui.vgap(22));

        // Μηνας-μηνας: γραφημα Ιαν..Δεκ
        int[][] monthly = new int[12][4];
        for (MediaItem i : done) monthly[Fmt.completionDate(i).getMonthValue() - 1][Fmt.typeIndex(i)]++;
        sp.add(statsHeading("Ολοκληρωμένα ανά μήνα")); sp.add(Ui.vgap(4));
        sp.add(typeLegend()); sp.add(Ui.vgap(6));
        MonthlyChart mc = new MonthlyChart(monthly, YearMonth.of(y, 12)); mc.setAlignmentX(Component.LEFT_ALIGNMENT);
        sp.add(mc); sp.add(Ui.vgap(22));

        // Δραστηριοτητα της χρονιας (μεχρι σημερα για την τρεχουσα)
        Map<LocalDate, List<String>> activity = activityEvents();
        activity.keySet().removeIf(d -> d.getYear() != y);
        sp.add(statsHeading("Δραστηριότητα " + y)); sp.add(Ui.vgap(10));
        LocalDate end = y == LocalDate.now().getYear() ? LocalDate.now() : LocalDate.of(y, 12, 31);
        ActivityHeatmap hm = new ActivityHeatmap(activity, end); hm.setAlignmentX(Component.LEFT_ALIGNMENT);
        sp.add(hm); sp.add(Ui.vgap(24));

        if (done.isEmpty()) {
            JLabel none = new JLabel("Δεν υπάρχουν καταχωρήσεις που ολοκληρώθηκαν το " + y + ".");
            none.setFont(Theme.FONT_BODY); none.setForeground(Theme.txtMuted()); none.setAlignmentX(Component.LEFT_ALIGNMENT);
            sp.add(none);
        } else {
            // Τα καλυτερα της χρονιας
            List<MediaItem> top = done.stream().filter(i -> i.getRating() > 0)
                    .sorted(Comparator.comparingInt(MediaItem::getRating).reversed().thenComparing(i -> !i.isFavorite()))
                    .limit(10).collect(Collectors.toList());
            if (!top.isEmpty()) {
                sp.add(statsHeading("Τα καλύτερα του " + y)); sp.add(Ui.vgap(8));
                for (MediaItem i : top) { sp.add(itemLine(i, Fmt.starsStr(i.getRating()) + "  ")); sp.add(Ui.vgap(4)); }
                sp.add(Ui.vgap(18));
            }
            // Βαθμολογιες της χρονιας
            int[] rc = new int[6];
            for (MediaItem i : done) if (i.getRating() >= 1 && i.getRating() <= 5) rc[i.getRating()]++;
            int maxR = 1; for (int s = 1; s <= 5; s++) maxR = Math.max(maxR, rc[s]);
            if (maxR > 0 && Arrays.stream(rc).sum() > 0) {
                sp.add(statsHeading("Κατανομή βαθμολογιών")); sp.add(Ui.vgap(10));
                for (int s = 5; s >= 1; s--) { sp.add(barRow(Fmt.starsStr(s), rc[s], maxR, new Color(234,179,8), Theme.FONT_SYM)); sp.add(Ui.vgap(6)); }
                sp.add(Ui.vgap(14));
            }
            // Μηνα-μηνα: τι ολοκληρωθηκε (κλικ σε τιτλο -> προβολη)
            sp.add(statsHeading("Μήνα-μήνα")); sp.add(Ui.vgap(8));
            Map<Integer, List<MediaItem>> byMonth = new TreeMap<>();
            for (MediaItem i : done) byMonth.computeIfAbsent(Fmt.completionDate(i).getMonthValue(), k -> new ArrayList<>()).add(i);
            for (Map.Entry<Integer, List<MediaItem>> en : byMonth.entrySet()) {
                JLabel mh = new JLabel(Main.MONTH_NAMES[en.getKey() - 1] + "  ·  " + en.getValue().size());
                mh.setFont(Theme.FONT_CARD); mh.setForeground(Theme.txt()); mh.setAlignmentX(Component.LEFT_ALIGNMENT);
                sp.add(mh); sp.add(Ui.vgap(4));
                for (MediaItem i : en.getValue()) { sp.add(itemLine(i, "")); sp.add(Ui.vgap(2)); }
                sp.add(Ui.vgap(10));
            }
        }
        sp.add(Box.createVerticalGlue());
        sp.revalidate(); sp.repaint();
    }

    // Μια γραμμη καταχωρησης στην αναδρομη: (προθεμα) τιτλος · ετος [τυπος] — κλικ για προβολη
    private JComponent itemLine(MediaItem i, String prefix) {
        String base = prefix + i.getTitle() + "  (" + i.getYear() + ")  [" + Fmt.typeLabel(i) + "]" + (i.isFavorite() ? "  ♥" : "");
        JLabel l = new JLabel(base);
        l.setFont(Theme.FONT_SYM); l.setForeground(Theme.txt()); l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(new EmptyBorder(0, 8, 0, 0));
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.setToolTipText("Κλικ για προβολή");
        l.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { app.openViewDialog(i); }
            @Override public void mouseEntered(java.awt.event.MouseEvent e) { l.setForeground(Theme.accent()); }
            @Override public void mouseExited(java.awt.event.MouseEvent e)  { l.setForeground(Theme.txt()); }
        });
        return l;
    }

    // Γεγονοτα για το heatmap: εναρξεις, ολοκληρωσεις, Platinum
    Map<LocalDate, List<String>> activityEvents() {
        Map<LocalDate, List<String>> activity = new HashMap<>();
        for (MediaItem i : app.collection) {
            LocalDate done = Fmt.completionDate(i);
            if (done != null) activity.computeIfAbsent(done, d -> new ArrayList<>()).add("✓ " + i.getTitle() + " (ολοκλήρωση)");
            LocalDate start = Fmt.parseDate(Fmt.startDateOf(i));
            if (start != null && !start.equals(done)) activity.computeIfAbsent(start, d -> new ArrayList<>()).add("▶ " + i.getTitle() + " (έναρξη)");
            if (i instanceof VideoGame g && g.hasPlatinum()) {
                LocalDate pd = Fmt.parseDate(g.getPlatinumDate());
                if (pd != null) activity.computeIfAbsent(pd, d -> new ArrayList<>()).add("🏆 " + i.getTitle() + " (Platinum)");
            }
        }
        return activity;
    }

    // ── Χρονος: ποσα λεπτα «ανηκουν» σε ενα ετος (year <= 0 → ολα) ───────────
    int minutesIn(MediaItem i, int year) {
        LocalDate done = Fmt.completionDate(i), start = Fmt.parseDate(Fmt.startDateOf(i));
        boolean any = year <= 0;
        if (i instanceof VideoGame g) {   // οι ωρες παιχνιδιου ειναι συνολικες: μετρανε μια φορα
            LocalDate ref = done != null ? done : start;
            return any || (ref != null && ref.getYear() == year) ? g.getHoursPlayed() * 60 : 0;
        }
        int m = 0, run = i.getMinutesPerRun();
        if ("completed".equals(i.getStatusKey()) && (any || (done != null && done.getYear() == year))) m += run;
        if ("in_progress".equals(i.getStatusKey()) && (any || (start != null && start.getYear() == year))) m += i.getMinutesInProgress();
        for (MediaItem.LogEntry le : i.getWatchLog()) {
            LocalDate d = Fmt.parseDate(le.getDate());
            if (any || (d != null && d.getYear() == year)) m += run;
        }
        return m;
    }

    JPanel timePanel() { return timePanel(LocalDate.now().getYear()); }

    JPanel timePanel(int year) {
        String when = year == LocalDate.now().getYear() ? "φέτος" : "το " + year;
        int[] yearBy = new int[4], allBy = new int[4];
        int missing = 0;
        for (MediaItem i : app.collection) {
            yearBy[Fmt.typeIndex(i)] += minutesIn(i, year);
            allBy[Fmt.typeIndex(i)] += minutesIn(i, 0);
            boolean relevant = "completed".equals(i.getStatusKey()) || "in_progress".equals(i.getStatusKey());
            if (relevant && i.getMinutesPerRun() == 0) missing++;
        }
        int yTot = Arrays.stream(yearBy).sum(), aTot = Arrays.stream(allBy).sum();
        JPanel p = new JPanel(new BorderLayout(18, 8)); p.setBackground(Theme.surface()); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true), new EmptyBorder(14,16,14,16)));
        JPanel nums = new JPanel(new GridLayout(2,1,0,4)); nums.setOpaque(false);
        JLabel big = new JLabel(Math.round(yTot / 60f) + " ώρες"); big.setFont(Fonts.ui(Font.BOLD, 26)); big.setForeground(Theme.accent());
        JLabel sub = new JLabel(when + "  ·  " + Math.round(aTot / 60f) + " συνολικά"); sub.setFont(Theme.FONT_SMALL); sub.setForeground(Theme.txtMuted());
        nums.add(big); nums.add(sub);
        p.add(nums, BorderLayout.WEST);
        // Στοιβαγμενη μπαρα ανα τυπο για φετος
        Color[] cols = {Theme.movieCol(), Theme.seriesCol(), Theme.bookCol(), Theme.gameCol()};
        String[] names = {"ταινίες", "σειρές", "βιβλία", "games"};
        JComponent bar = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int h = 12, y = 4;
                Shape clip = new RoundRectangle2D.Float(0, y, getWidth(), h, h, h);
                g2.setColor(Theme.surface2()); g2.fill(clip);
                if (yTot > 0) {
                    g2.clip(clip);
                    float x = 0;
                    for (int t = 0; t < 4; t++) { float w = getWidth() * yearBy[t] / (float) yTot; g2.setColor(cols[t]); g2.fill(new Rectangle2D.Float(x, y, w + 1, h)); x += w; }
                }
                g2.dispose();
            }
        };
        bar.setPreferredSize(new Dimension(300, 20));
        JPanel right = new JPanel(); right.setOpaque(false); right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        bar.setAlignmentX(Component.LEFT_ALIGNMENT); right.add(bar); right.add(Ui.vgap(6));
        StringBuilder leg = new StringBuilder("<html>");
        for (int t = 0; t < 4; t++) if (yearBy[t] > 0)
            leg.append("<font color='").append(Fmt.hex(cols[t])).append("'>&#9632;</font>&nbsp;")
               .append(Math.round(100.0 * yearBy[t] / yTot)).append("% σε ").append(names[t]).append(" (").append(Math.round(yearBy[t] / 60f)).append(" ώρ.)&nbsp;&nbsp;&nbsp;");
        if (yTot == 0) leg.append(when.equals("φέτος") ? "Δεν υπάρχει ακόμα χρόνος για φέτος." : "Δεν υπάρχει καταγεγραμμένος χρόνος για " + when + ".");
        leg.append("</html>");
        JLabel legL = new JLabel(leg.toString()); legL.setFont(Theme.FONT_SMALL); legL.setForeground(Theme.txtMuted()); legL.setAlignmentX(Component.LEFT_ALIGNMENT);
        right.add(legL); right.add(Ui.vgap(4));
        JLabel note = new JLabel("Βιβλία: εκτίμηση ~1,5 λεπτό/σελίδα" + (missing > 0 ? "  ·  " + missing + " καταχωρήσεις χωρίς διάρκεια (η αναζήτηση online τη συμπληρώνει)" : ""));
        note.setFont(Theme.FONT_SMALL); note.setForeground(Theme.txtMuted()); note.setAlignmentX(Component.LEFT_ALIGNMENT);
        right.add(note);
        p.add(right, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }

    WrappedCard.Data wrappedData(int year) {
        List<MediaItem> done = app.collection.stream().filter(i -> "completed".equals(i.getStatusKey()))
                .filter(i -> { LocalDate d = Fmt.completionDate(i); return d != null && d.getYear() == year; })
                .sorted(Comparator.comparing(Fmt::completionDate)).collect(Collectors.toList());
        int[] byType = new int[4], minBy = new int[4];
        for (MediaItem i : done) byType[Fmt.typeIndex(i)]++;
        for (MediaItem i : app.collection) minBy[Fmt.typeIndex(i)] += minutesIn(i, year);
        int minutes = Arrays.stream(minBy).sum();
        List<MediaItem> top = done.stream().filter(i -> i.getRating() > 0)
                .sorted(Comparator.comparingInt(MediaItem::getRating).reversed().thenComparing(i -> !i.isFavorite()))
                .limit(5).collect(Collectors.toList());
        List<String> tt = new ArrayList<>(); List<Integer> tr = new ArrayList<>(); List<Image> tc = new ArrayList<>(); List<Color> tcol = new ArrayList<>();
        for (MediaItem i : top) {
            tt.add(i.getTitle()); tr.add(i.getRating());
            ImageIcon ic = app.imageStore.loadThumb(i.getImagePath(), 336, 480);
            tc.add(ic == null ? null : ic.getImage()); tcol.add(Theme.typeCol(i));
        }
        // Προσωπο της χρονιας: σκηνοθετης / συγγραφεας / developer / ηθοποιος με τις περισσοτερες εμφανισεις
        Map<String, Integer> cnt = new HashMap<>(); Map<String, String> role = new HashMap<>(); Map<String, String> disp = new HashMap<>();
        for (MediaItem i : done) {
            List<String[]> ppl = new ArrayList<>();
            if (i instanceof Movie m) { Main.splitNames(m.getDirector()).forEach(n -> ppl.add(new String[]{n, "Σκηνοθέτης"})); Main.splitNames(m.getActors()).forEach(n -> ppl.add(new String[]{n, "Ηθοποιός"})); }
            else if (i instanceof Series sr) Main.splitNames(sr.getActors()).forEach(n -> ppl.add(new String[]{n, "Ηθοποιός"}));
            else if (i instanceof Book b) Main.splitNames(b.getAuthor()).forEach(n -> ppl.add(new String[]{n, "Συγγραφέας"}));
            else if (i instanceof VideoGame g) Main.splitNames(g.getDeveloper()).forEach(n -> ppl.add(new String[]{n, "Developer"}));
            for (String[] pr : ppl) { String k = Main.norm(pr[0]); cnt.merge(k, 1, Integer::sum); role.putIfAbsent(k, pr[1]); disp.putIfAbsent(k, pr[0]); }
        }
        String pk = cnt.entrySet().stream().filter(e -> e.getValue() > 1)
                .max(Map.Entry.<String,Integer>comparingByValue().thenComparing(e -> role.get(e.getKey()).equals("Ηθοποιός") ? 0 : 1))
                .map(Map.Entry::getKey).orElse("");
        String genre = done.stream().map(MediaItem::getGenre).filter(g -> !g.isEmpty())
                .collect(Collectors.groupingBy(g -> g, Collectors.counting())).entrySet().stream()
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
        int[] months = new int[12];
        for (MediaItem i : done) months[Fmt.completionDate(i).getMonthValue() - 1]++;
        int bm = 0; for (int k = 1; k < 12; k++) if (months[k] > months[bm]) bm = k;
        // Μεγαλυτερο σερι συνεχομενων ημερων με δραστηριοτητα
        TreeSet<LocalDate> days = app.allEvents().stream().map(Main.Event::date).filter(d -> d.getYear() == year).collect(Collectors.toCollection(TreeSet::new));
        int streak = 0, cur = 0; LocalDate prev = null;
        for (LocalDate d : days) { cur = prev != null && prev.plusDays(1).equals(d) ? cur + 1 : 1; streak = Math.max(streak, cur); prev = d; }
        int rew = 0;
        for (MediaItem i : app.collection) for (MediaItem.LogEntry le : i.getWatchLog()) { LocalDate d = Fmt.parseDate(le.getDate()); if (d != null && d.getYear() == year) rew++; }
        int plat = 0;
        for (MediaItem i : app.collection) if (i instanceof VideoGame g && g.hasPlatinum()) { LocalDate d = Fmt.parseDate(g.getPlatinumDate()); if (d != null && d.getYear() == year) plat++; }
        List<String[]> quotes = new ArrayList<>();
        for (MediaItem i : done) for (String q : i.getQuotes()) if (q.length() < 140) quotes.add(new String[]{q, i.getTitle()});
        String[] q = quotes.isEmpty() ? new String[]{"", ""} : quotes.get(new Random(year).nextInt(quotes.size()));
        return new WrappedCard.Data(year, done.size(), byType, minutes, minBy, tt, tr, tc, tcol,
                pk.isEmpty() ? "" : disp.get(pk), pk.isEmpty() ? "" : role.get(pk), pk.isEmpty() ? 0 : cnt.get(pk),
                genre, months[bm] > 0 ? Main.MONTH_NAMES[bm] : "", months[bm],
                done.isEmpty() ? "" : done.get(0).getTitle(), done.isEmpty() ? "" : done.get(done.size() - 1).getTitle(),
                plat, rew, streak, q[0], q[1], Theme.accent());
    }

    void openWrappedDialog() { openWrappedDialog(LocalDate.now().getYear()); }

    void openWrappedDialog(int initialYear) {
        TreeSet<Integer> years = new TreeSet<>(Comparator.reverseOrder());
        for (MediaItem i : app.collection) { LocalDate d = Fmt.completionDate(i); if (d != null && "completed".equals(i.getStatusKey())) years.add(d.getYear()); }
        years.add(LocalDate.now().getYear());
        JDialog dlg = new JDialog(app, "Wrapped", true);
        JPanel root = new JPanel(new BorderLayout(0, 10)); root.setBackground(Theme.surface()); root.setBorder(new EmptyBorder(14,16,12,16));
        JComboBox<Integer> yearBox = new JComboBox<>(years.toArray(new Integer[0]));
        yearBox.setFont(Theme.FONT_BODY);
        JPanel cardHolder = new JPanel(new BorderLayout()); cardHolder.setOpaque(false);
        WrappedCard[] card = new WrappedCard[1];
        Runnable rebuild = () -> {
            cardHolder.removeAll();
            card[0] = new WrappedCard(wrappedData((Integer) yearBox.getSelectedItem()));
            cardHolder.add(card[0], BorderLayout.CENTER);
            cardHolder.revalidate(); cardHolder.repaint();
        };
        years.add(initialYear);
        yearBox.setModel(new DefaultComboBoxModel<>(years.toArray(new Integer[0])));
        yearBox.setSelectedItem(initialYear);
        yearBox.addActionListener(e -> rebuild.run());
        rebuild.run();
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); top.setOpaque(false);
        JLabel yl = new JLabel("Χρονιά:"); yl.setFont(Theme.FONT_BODY); yl.setForeground(Theme.txt());
        top.add(yl); top.add(yearBox);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setOpaque(false);
        JButton copy = Ui.smallBtn("Αντιγραφή εικόνας");
        copy.addActionListener(e -> {
            Image img = card[0].render();
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.Transferable() {
                public java.awt.datatransfer.DataFlavor[] getTransferDataFlavors() { return new java.awt.datatransfer.DataFlavor[]{java.awt.datatransfer.DataFlavor.imageFlavor}; }
                public boolean isDataFlavorSupported(java.awt.datatransfer.DataFlavor f) { return java.awt.datatransfer.DataFlavor.imageFlavor.equals(f); }
                public Object getTransferData(java.awt.datatransfer.DataFlavor f) { return img; }
            }, null);
            app.showToast("Η εικόνα αντιγράφηκε — επικόλλησέ τη όπου θέλεις (Ctrl+V)", true);
        });
        JButton save = Ui.primaryBtn("Αποθήκευση PNG…");
        save.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(); fc.setDialogTitle("Αποθήκευση Wrapped");
            fc.setSelectedFile(new File("MediaHub_Wrapped_" + yearBox.getSelectedItem() + ".png"));
            if (fc.showSaveDialog(dlg) != JFileChooser.APPROVE_OPTION) return;
            File f = fc.getSelectedFile();
            if (!f.getName().toLowerCase().endsWith(".png")) f = new File(f.getParentFile(), f.getName() + ".png");
            try { ImageIO.write(card[0].render(), "png", f); app.showToast("Αποθηκεύτηκε: " + f.getName(), true); }
            catch (IOException ex) { app.showToast("Σφάλμα αποθήκευσης εικόνας", false); }
        });
        JButton close = Ui.smallBtn("Κλείσιμο"); close.addActionListener(e -> dlg.dispose());
        btns.add(close); btns.add(copy); btns.add(save);
        JPanel south = new JPanel(new BorderLayout()); south.setOpaque(false);
        south.add(top, BorderLayout.WEST); south.add(btns, BorderLayout.EAST);
        root.add(cardHolder, BorderLayout.CENTER); root.add(south, BorderLayout.SOUTH);
        dlg.setContentPane(root); app.bindEscape(dlg);
        int h = Math.min(Toolkit.getDefaultToolkit().getScreenSize().height - 80, 860);
        dlg.setSize((int) ((h - 70) * 0.8) + 32, h);
        dlg.setLocationRelativeTo(app); dlg.setVisible(true);
    }

    static JLabel statsHeading(String t) {
        JLabel l = new JLabel(t); l.setFont(Fonts.ui(Font.BOLD, 14)); l.setForeground(Theme.txt()); l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }
    static JPanel typeLegend() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        String[] n = {"Ταινίες", "Σειρές", "Βιβλία", "Games"};
        Color[] c = {Theme.movieCol(), Theme.seriesCol(), Theme.bookCol(), Theme.gameCol()};
        for (int k = 0; k < 4; k++) {
            JLabel l = new JLabel("<html><font color='" + Fmt.hex(c[k]) + "'>&#9632;</font>&nbsp;" + n[k] + "</html>");
            l.setFont(Theme.FONT_SMALL); l.setForeground(Theme.txtMuted()); p.add(l);
        }
        return p;
    }

    // Καρτα ετησιου στοχου: προοδος, ρυθμος, και αν «προλαβαινεις»
    JPanel goalPanel(int doneThisYear) {
        int year = LocalDate.now().getYear();
        JPanel p = new JPanel(new BorderLayout(16, 6)); p.setBackground(Theme.surface()); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true), new EmptyBorder(14,16,14,16)));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        if (Main.yearlyGoal <= 0) {
            JLabel l = new JLabel("Όρισε έναν ετήσιο στόχο (π.χ. «24 ολοκληρωμένα το " + year + "») για να βλέπεις την πρόοδό σου.");
            l.setFont(Theme.FONT_BODY); l.setForeground(Theme.txtMuted());
            JButton set = Ui.smallBtn("Ορισμός στόχου…"); set.addActionListener(e -> app.openSettingsDialog());
            p.add(l, BorderLayout.CENTER); p.add(set, BorderLayout.EAST);
            return p;
        }
        double pct = Math.min(1.0, (double) doneThisYear / Main.yearlyGoal);
        LocalDate today = LocalDate.now();
        double yearFrac = (double) today.getDayOfYear() / today.lengthOfYear();
        int expected = (int) Math.floor(Main.yearlyGoal * yearFrac);
        String pace;
        if (doneThisYear >= Main.yearlyGoal) pace = "Ο στόχος επιτεύχθηκε! 🎉";
        else if (doneThisYear >= expected) pace = "Είσαι μπροστά από τον ρυθμό (" + (doneThisYear - expected) + " παραπάνω από το αναμενόμενο)";
        else pace = "Χρειάζεσαι " + (expected - doneThisYear) + " ακόμη για να είσαι στον ρυθμό · απομένουν " + (Main.yearlyGoal - doneThisYear);
        JLabel big = new JLabel(doneThisYear + " / " + Main.yearlyGoal);
        big.setFont(Fonts.ui(Font.BOLD, 26)); big.setForeground(Theme.accent());
        JPanel mid = new JPanel(); mid.setOpaque(false); mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel t = new JLabel("Στόχος " + year + " — ολοκληρωμένα"); t.setFont(Theme.FONT_CARD); t.setForeground(Theme.txt());
        ProgressBar bar = new ProgressBar(pct, Theme.accent());
        bar.setPreferredSize(new Dimension(300, 10)); bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
        JLabel pl = new JLabel(pace); pl.setFont(Theme.FONT_SYM); pl.setForeground(Theme.txtMuted());
        t.setAlignmentX(Component.LEFT_ALIGNMENT); bar.setAlignmentX(Component.LEFT_ALIGNMENT); pl.setAlignmentX(Component.LEFT_ALIGNMENT);
        mid.add(t); mid.add(Ui.vgap(8)); mid.add(bar); mid.add(Ui.vgap(8)); mid.add(pl);
        p.add(big, BorderLayout.WEST); p.add(mid, BorderLayout.CENTER);
        return p;
    }

    // Ετος ολοκληρωσης (απο endDate/watchDate) — για στατιστικα "φετος"
    int endYearOf(MediaItem i) {
        String d = "";
        if (i instanceof Movie m) d = m.getWatchDate();
        else if (i instanceof Series s) d = s.getEndDate().isEmpty()?s.getStartDate():s.getEndDate();
        else if (i instanceof Book b) d = b.getEndDate().isEmpty()?b.getStartDate():b.getEndDate();
        else if (i instanceof VideoGame g) d = g.getEndDate().isEmpty()?g.getStartDate():g.getEndDate();
        try { return LocalDate.parse(d.trim(), DateTimeFormatter.ofPattern("dd/MM/uuuu")).getYear(); }
        catch (Exception e) { return -1; }
    }
    static JPanel statCard(String label, String value, Color col) {
        JPanel p=new JPanel(new BorderLayout(0,6)); p.setBackground(Theme.surface());
        p.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true),new EmptyBorder(14,16,14,16)));
        JLabel vl=new JLabel(value,SwingConstants.LEFT); vl.setFont(Fonts.ui(Font.BOLD,28)); vl.setForeground(col);
        JLabel nl=new JLabel(label); nl.setFont(Theme.FONT_SMALL); nl.setForeground(Theme.txtMuted());
        p.add(vl,BorderLayout.CENTER); p.add(nl,BorderLayout.SOUTH); return p;
    }
    static JPanel barRow(String label, int count, int total, Color col) {
        return barRow(label, count, total, col, Theme.FONT_BODY);
    }
    static JPanel barRow(String label, int count, int total, Color col, Font labelFont) {
        JPanel row=new JPanel(new BorderLayout(10,0)); row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE,28));
        JLabel lbl=new JLabel(label); lbl.setFont(labelFont); lbl.setForeground(Theme.txt()); lbl.setPreferredSize(new Dimension(80,20));
        float pct=(float)count/total;
        JPanel barBg=new JPanel(new BorderLayout()); barBg.setBackground(Theme.surface2()); barBg.setBorder(new LineBorder(Theme.border(),1,true));
        JPanel barFg=new JPanel(){
            protected void paintComponent(Graphics g){
                Graphics2D g2=(Graphics2D)g; g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(col); g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),4,4));
            }
        };
        barFg.setOpaque(false); barFg.setPreferredSize(new Dimension((int)(400*pct),20)); barBg.add(barFg,BorderLayout.WEST);
        JLabel cl=new JLabel(count+" ",SwingConstants.RIGHT); cl.setFont(Theme.FONT_SMALL); cl.setForeground(Theme.txtMuted()); cl.setPreferredSize(new Dimension(28,20));
        row.add(lbl,BorderLayout.WEST); row.add(barBg,BorderLayout.CENTER); row.add(cl,BorderLayout.EAST); return row;
    }
}
