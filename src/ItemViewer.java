import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.time.format.*;
import java.util.*;
import java.util.List;

/**
 * Παράθυρο προβολής μιας καταχώρησης (μόνο ανάγνωση): εξώφυλλο, στοιχεία, πρόσωπα ως
 * συνδέσμους προς το προφίλ τους, σημειώσεις και ετικέτες.
 */
final class ItemViewer {

    private final Main app;

    ItemViewer(Main app) { this.app = app; }

    // Read-only παραθυρο προβολης μιας καταχωρησης
    void openViewDialog(MediaItem item) {
        JDialog dlg = new JDialog(app, "Προβολή", true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        // Απαλη αποχρωση απο το κυριαρχο χρωμα του εξωφυλλου (αν υπαρχει)
        Color dom = app.imageStore.dominantColor(item.getImagePath());
        Color viewBg = dom == null ? Theme.surface() : Theme.mix(Theme.surface(), dom, Theme.darkMode ? 0.16f : 0.10f);
        root.setBackground(viewBg); root.setBorder(new EmptyBorder(24,28,24,28));

        // ── Κεφαλιδα: εικονα + τιτλος ──
        JPanel header = new RowPanel(new BorderLayout(16,0)); header.setOpaque(false); header.setAlignmentX(Component.LEFT_ALIGNMENT);
        ImageIcon thumb = app.imageStore.loadThumb(item.getImagePath(), 92, 130);
        if (thumb != null) {
            JLabel img=new JLabel(thumb); img.setVerticalAlignment(SwingConstants.TOP);
            img.setBorder(new LineBorder(Theme.border(),1,true)); header.add(img, BorderLayout.WEST);
            img.setToolTipText("Κλικ για μεγέθυνση");
            img.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            img.addMouseListener(new MouseAdapter(){
                @Override public void mouseClicked(MouseEvent e){ showImageFull(item.getImagePath(), item.getTitle()); }
            });
        }
        JPanel tb = new JPanel(); tb.setOpaque(false); tb.setLayout(new BoxLayout(tb, BoxLayout.Y_AXIS));
        JLabel badge = new JLabel(Fmt.typeLabel(item)); badge.setFont(Theme.FONT_LABEL); badge.setOpaque(true);
        badge.setForeground(Color.WHITE); badge.setBackground(Theme.typeCol(item)); badge.setBorder(new EmptyBorder(2,8,2,8));
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextArea title = Ui.wrapText(item.getTitle(), Fonts.ui(Font.BOLD,18), Theme.txt());
        JLabel sub = new JLabel((item.getYear() > 0 ? item.getYear() + (item.getGenre().isEmpty() ? "" : "   ·   ") : "") + item.getGenre()); sub.setFont(Theme.FONT_BODY); sub.setForeground(Theme.txtMuted()); sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel stars = new JLabel(Fmt.starsStr(item.getRating())); stars.setFont(Theme.FONT_SYM); stars.setForeground(Theme.starOn()); stars.setAlignmentX(Component.LEFT_ALIGNMENT);
        tb.add(badge); tb.add(Ui.vgap(8)); tb.add(title); tb.add(Ui.vgap(5)); tb.add(sub); tb.add(Ui.vgap(9)); tb.add(stars);
        JPanel sf = new JPanel(new FlowLayout(FlowLayout.LEFT,6,0)); sf.setOpaque(false); sf.setAlignmentX(Component.LEFT_ALIGNMENT);
        sf.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        if (!item.getStatusKey().isEmpty()) {
            JLabel pill=new JLabel(Main.statusLabel(item.getStatusKey())); pill.setFont(Theme.FONT_LABEL); pill.setOpaque(true);
            pill.setForeground(Color.WHITE); pill.setBackground(Theme.statusColor(item.getStatusKey())); pill.setBorder(new EmptyBorder(2,8,2,8));
            sf.add(pill);
        }
        if (item.isFavorite()) {
            JLabel hv=new JLabel("Αγαπημένο", new GlyphIcon(GlyphIcon.Kind.HEART,new Color(229,73,109),14,14), SwingConstants.LEFT);
            hv.setFont(Theme.FONT_SMALL); hv.setForeground(new Color(229,73,109)); hv.setIconTextGap(4); sf.add(hv);
        }
        tb.add(Ui.vgap(9)); tb.add(sf);
        header.add(tb, BorderLayout.CENTER);
        root.add(header); root.add(Ui.vgap(20)); root.add(Ui.viewDivider()); root.add(Ui.vgap(16));
        if (!item.getProgressLabel().isEmpty())
            root.add(Ui.infoLine("Πρόοδος", item.getProgressLabel()
                    + (item.getProgressFraction() >= 0 && !item.getProgressLabel().endsWith("%")
                       ? "   (" + Math.round(item.getProgressFraction() * 100) + "%)" : "")));

        // ── Λεπτομερειες ανα τυπο (στοιχισμενες γραμμες) ──
        if (item instanceof Movie m) {
            root.add(infoLinePeople("Σκηνοθέτης", m.getDirector(), dlg));
            root.add(infoLinePeople("Ηθοποιοί", m.getActors(), dlg));
            root.add(Ui.infoLine("Παρακολούθηση", m.getWatchDate()));
        } else if (item instanceof Series s) {
            root.add(Ui.infoLine("Σεζόν", String.valueOf(s.getSeasons())));
            root.add(infoLinePeople("Ηθοποιοί", s.getActors(), dlg));
            root.add(Ui.infoLine("Παρακολούθηση", Fmt.dateRange(s.getStartDate(), s.getEndDate())));
        } else if (item instanceof Book b) {
            root.add(infoLinePeople("Συγγραφέας", b.getAuthor(), dlg));
            root.add(Ui.infoLine("Εκδότης", b.getPublisher()));
            root.add(Ui.infoLine("Σελίδες", String.valueOf(b.getPages())));
            root.add(Ui.infoLine("Ανάγνωση", Fmt.dateRange(b.getStartDate(), b.getEndDate())));
        } else if (item instanceof VideoGame g) {
            root.add(infoLinePeople("Developer", g.getDeveloper(), dlg));
            root.add(Ui.infoLine("Platform", g.getPlatform()));
            root.add(Ui.infoLine("Παίξιμο", Fmt.dateRange(g.getStartDate(), g.getEndDate())));
            if (g.hasPlatinum()) root.add(Ui.infoLine("Platinum", "Ναι" + (g.getPlatinumDate().isEmpty()?"":"  ("+g.getPlatinumDate()+")")));
        }
        if (item.getTags() != null && !item.getTags().isEmpty())
            root.add(Ui.infoLine("Ετικέτες", "#" + String.join("   #", item.getTags())));
        String dur = Fmt.durationText(item);
        if (!dur.isEmpty()) root.add(Ui.infoLine("Διάρκεια", dur));
        String own = Fmt.formatLabel(item.getFormat());
        if (!item.getWhereToGet().isEmpty()) own = own.isEmpty() ? item.getWhereToGet() : own + " · " + item.getWhereToGet();
        if (!own.isEmpty()) root.add(Ui.infoLine("Το έχω ως", own));
        if (item.isLent()) root.add(Ui.infoLine("Δανεισμένο", item.getLentTo() + (item.getLentDate().isEmpty() ? "" : "  (από " + item.getLentDate() + ")")));

        // ── Σειρα / franchise: θεση, επομενο, ολα τα μελη ──
        if (!item.getFranchise().isEmpty()) {
            List<MediaItem> fam = app.franchiseMembers(item.getFranchise());
            int pos = fam.indexOf(item) + 1;
            root.add(Ui.infoLine("Σειρά", item.getFranchise() + "   ·   " + pos + " από " + fam.size()));
            MediaItem next = app.nextInFranchise(item);
            if (next != null) root.add(Ui.infoLine("Επόμενο", next.getTitle() + (next.getYear() > 0 ? " (" + next.getYear() + ")" : "")
                    + (next.getStatusKey().isEmpty() ? "" : "  ·  " + Main.statusLabel(next.getStatusKey()))));
            if (fam.size() > 1) {
                root.add(Ui.vgap(4));
                for (MediaItem m : fam) {
                    if (m == item) continue;
                    String role = m.getFranchiseOrder() > 0 ? "#" + Fmt.fmtOrder(m.getFranchiseOrder()) : "στη σειρά";
                    root.add(app.personWorkRow(m, role, () -> { dlg.dispose(); SwingUtilities.invokeLater(() -> openViewDialog(m)); }));
                    root.add(Ui.vgap(6));
                }
                root.add(Ui.vgap(6));
            }
        }

        // ── Επαναληψεις ──
        List<MediaItem.LogEntry> log = item.getWatchLog();
        if (!log.isEmpty()) {
            root.add(Ui.vgap(4)); root.add(Ui.viewDivider()); root.add(Ui.vgap(12));
            String verb = item instanceof Book ? "Διαβάστηκε" : item instanceof VideoGame ? "Ολοκληρώθηκε" : "Το είδες";
            JLabel lh = new JLabel((verb + " " + item.getTimesCompleted() + " φορές").toUpperCase(Locale.of("el"))
                    .replace("Ά","Α").replace("Έ","Ε").replace("Ί","Ι").replace("Ό","Ο").replace("Ή","Η").replace("Ύ","Υ").replace("Ώ","Ω"));
            lh.setFont(Theme.FONT_LABEL); lh.setForeground(Theme.txtMuted()); lh.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(lh); root.add(Ui.vgap(8));
            String first = item instanceof Movie mv ? mv.getWatchDate() : Fmt.completionDate(item) == null ? "" : Fmt.completionDate(item).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            if ("completed".equals(item.getStatusKey()))
                root.add(Ui.infoLine(first.isEmpty() ? "1η φορά" : first, Fmt.starsStr(item.getRating()) + "   (αρχική βαθμολογία)"));
            for (MediaItem.LogEntry le : log)
                root.add(Ui.infoLine(le.getDate().isEmpty() ? "—" : le.getDate(),
                        Fmt.starsStr(le.getRating()) + (le.getNote().isEmpty() ? "" : "   " + le.getNote())));
        }

        // ── Σημειωσεις ──
        if (item.getNotes() != null && !item.getNotes().isEmpty()) {
            root.add(Ui.vgap(4)); root.add(Ui.viewDivider()); root.add(Ui.vgap(12));
            JLabel nh = new JLabel("ΣΗΜΕΙΩΣΕΙΣ / ΣΧΟΛΙΑ"); nh.setFont(Theme.FONT_LABEL); nh.setForeground(Theme.txtMuted()); nh.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(nh); root.add(Ui.vgap(8));
            JTextArea na = new JTextArea(item.getNotes()); na.setEditable(false); na.setLineWrap(true); na.setWrapStyleWord(true);
            na.setFocusable(false);   // αλλιως παιρνει το focus και το παραθυρο ανοιγει κυλισμενο προς τα κατω
            na.setFont(Theme.FONT_BODY); na.setBackground(Theme.surface2()); na.setForeground(Theme.txt()); na.setBorder(new EmptyBorder(10,12,10,12));
            JScrollPane nsp = new JScrollPane(na); nsp.setBorder(new LineBorder(Theme.border(),1,true));
            nsp.setAlignmentX(Component.LEFT_ALIGNMENT); nsp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
            nsp.setPreferredSize(new Dimension(500, 120)); nsp.getViewport().setBackground(Theme.surface2());
            nsp.getVerticalScrollBar().setUnitIncrement(48);
            root.add(nsp);
        }
        // ── Αποσπασματα ──
        if (!item.getQuotes().isEmpty()) {
            root.add(Ui.vgap(16));
            JLabel qh = new JLabel("ΑΠΟΣΠΑΣΜΑΤΑ"); qh.setFont(Theme.FONT_LABEL); qh.setForeground(Theme.txtMuted()); qh.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(qh); root.add(Ui.vgap(8));
            for (String q : item.getQuotes()) {
                JPanel qp = new RowPanel(new BorderLayout()); qp.setOpaque(false); qp.setAlignmentX(Component.LEFT_ALIGNMENT);
                qp.setBorder(new CompoundBorder(new MatteBorder(0,3,0,0, Theme.typeCol(item)), new EmptyBorder(4,12,4,4)));
                qp.add(Ui.wrapText("«" + q + "»", Fonts.ui(Font.ITALIC, 13), Theme.txt()), BorderLayout.CENTER);
                root.add(qp); root.add(Ui.vgap(10));
            }
        }
        root.add(Ui.vgap(24));

        // ── Κουμπια ──
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); btnRow.setOpaque(false); btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        JButton editB = new JButton("Επεξεργασία"); editB.setFont(Fonts.ui(Font.BOLD,12));
        editB.setBackground(Theme.accent()); editB.setForeground(Color.WHITE); editB.setBorderPainted(false); editB.setFocusPainted(false);
        editB.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        editB.addActionListener(e -> { dlg.dispose(); app.openEditDialog(item); });
        JButton closeB = Ui.smallBtn("Κλείσιμο"); closeB.addActionListener(e -> dlg.dispose());
        JButton delB = Ui.smallBtn("Διαγραφή"); delB.setForeground(Theme.danger());
        delB.addActionListener(e -> { dlg.dispose(); app.deleteItems(List.of(item)); });
        btnRow.add(delB); btnRow.add(closeB); btnRow.add(editB);
        root.add(btnRow);

        JScrollPane sp = new JScrollPane(root,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.setBackground(viewBg);
        sp.getViewport().setBackground(viewBg);
        sp.getVerticalScrollBar().setUnitIncrement(48);
        sp.getVerticalScrollBar().setBlockIncrement(200);
        dlg.setContentPane(sp);
        app.bindEscape(dlg);
        dlg.getRootPane().registerKeyboardAction(e -> { dlg.dispose(); app.openItemDialog(item); },
                KeyStroke.getKeyStroke(KeyEvent.VK_E, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        editB.setToolTipText("Επεξεργασία (E)");
        dlg.setSize(620, 660); dlg.setMinimumSize(new Dimension(460, 400));
        reflowOnResize(dlg, root);
        dlg.addComponentListener(new ComponentAdapter() {
            @Override public void componentShown(ComponentEvent e) { SwingUtilities.invokeLater(() -> sp.getViewport().setViewPosition(new Point(0, 0))); }
        });
        dlg.setLocationRelativeTo(app); dlg.setVisible(true);
    }
    // Μετα απο αλλαγη μεγεθους (και στο πρωτο ανοιγμα) ξαναϋπολογιζονται τα υψη των κειμενων
    void reflowOnResize(JDialog dlg, JComponent root) {
        dlg.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { SwingUtilities.invokeLater(() -> { root.revalidate(); root.repaint(); }); }
            @Override public void componentShown(ComponentEvent e)   { SwingUtilities.invokeLater(() -> { root.revalidate(); root.repaint(); }); }
        });
    }

    // Σαν infoLine, αλλα η τιμη μπορει να περιεχει ενα ή περισσοτερα ονοματα
    // (χωρισμενα με κομμα -- π.χ. ηθοποιοι), και καθε ονομα γινεται clickable
    // link: κλικ -> searchForPerson (βλ. παρακατω) -- δειχνει ολες τις καταχωρησεις
    // οπου εμφανιζεται αυτο το ονομα (σκηνοθετης, ηθοποιος, συγγραφεας, developer...).
    // dlgToClose: το παραθυρο προβολης που πρεπει να κλεισει πριν εμφανιστει η αναζητηση (ή null).
    JPanel infoLinePeople(String label, String value, JDialog dlgToClose) {
        if (value == null || value.trim().isEmpty()) {
            JPanel e = new JPanel(); e.setOpaque(false);
            e.setMaximumSize(new Dimension(0,0)); e.setPreferredSize(new Dimension(0,0));
            return e;
        }
        JPanel p = new RowPanel(new BorderLayout(12,0)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(new EmptyBorder(0,0,11,0));
        JLabel l = new JLabel(label); l.setFont(Theme.FONT_SMALL); l.setForeground(Theme.txtMuted());
        l.setPreferredSize(new Dimension(120, 20)); l.setVerticalAlignment(SwingConstants.TOP);
        JPanel names = new JPanel(new WrapLayout(FlowLayout.LEFT, 0, 2)); names.setOpaque(false);
        String[] parts = value.split(",");
        for (int i = 0; i < parts.length; i++) {
            String name = parts[i].trim();
            if (name.isEmpty()) continue;
            names.add(personLink(name, dlgToClose, Theme.FONT_BODY));
            if (i < parts.length - 1) {
                JLabel comma = new JLabel(",\u00A0\u00A0"); comma.setFont(Theme.FONT_BODY); comma.setForeground(Theme.txt());
                names.add(comma);
            }
        }
        p.add(l, BorderLayout.WEST); p.add(names, BorderLayout.CENTER);
        return p;
    }

    // Ενα «κλικαρισμενο» ονομα (σκηνοθετης/ηθοποιος/συγγραφεας/developer κλπ):
    // υπογραμμιζεται στο hover, και στο κλικ ανοιγει αναζητηση για ολες τις
    // καταχωρησεις οπου εμφανιζεται αυτο το ονομα.
    JLabel personLink(String name, JDialog dlgToClose, Font font) {
        JLabel lbl = new JLabel(name);
        lbl.setFont(font); lbl.setForeground(Theme.accent());
        lbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lbl.setToolTipText("Προφίλ: " + name + "  (δεξί κλικ: αντιγραφή ονόματος)");
        if (app.people.hasPhoto(name)) {                       // μικρο avatar διπλα στο ονομα
            lbl.setIcon(app.avatarIcon(name, font.getSize() + 5));
            lbl.setIconTextGap(4);
        }
        lbl.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;   // το δεξι κλικ ανοιγει το μενου αντιγραφης
                if (dlgToClose != null) dlgToClose.dispose();
                app.openPersonDialog(name);
            }
            @Override public void mouseEntered(MouseEvent e) { lbl.setText("<html><u>" + Fmt.htmlEsc(name) + "</u></html>"); }
            @Override public void mouseExited(MouseEvent e)  { lbl.setText(name); }
        });
        Ui.addCopyMenu(lbl, () -> name);
        return lbl;
    }

    // Παραθυρο μεγεθυνσης εικονας (κλικ ή Κλεισιμο για να κλεισει)
    void showImageFull(String path, String titleText) {
        Dimension scr = Toolkit.getDefaultToolkit().getScreenSize();
        int mw = (int)(scr.width * 0.72), mh = (int)(scr.height * 0.82);
        ImageIcon big = app.imageStore.loadFitted(path, mw, mh);
        if (big == null) { app.showToast("Δεν φορτώθηκε η εικόνα", false); return; }
        JDialog dlg = new JDialog(app, titleText == null ? "Εικόνα" : titleText, true);
        JLabel pic = new JLabel(big); pic.setHorizontalAlignment(SwingConstants.CENTER);
        pic.setBackground(new Color(20,20,24)); pic.setOpaque(true);
        pic.setBorder(new EmptyBorder(12,12,12,12));
        pic.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        pic.setToolTipText("Κλικ για κλείσιμο");
        pic.addMouseListener(new MouseAdapter(){ @Override public void mouseClicked(MouseEvent e){ dlg.dispose(); } });
        dlg.setContentPane(pic);
        app.bindEscape(dlg);
        dlg.pack();
        dlg.setLocationRelativeTo(app);
        dlg.setVisible(true);
    }
}
