import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.*;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Η κεντρική περιοχή του παραθύρου: γραμμή αναζήτησης και ταξινόμησης, καρτέλες
 * (Συλλογή / Στατιστικά / Λίστες) με το κινούμενο υπογράμμισμα, φίλτρα και μπάρα «σήμερα».
 */
final class MainArea {

    private final Main app;

    MainArea(Main app) { this.app = app; }

    JPanel buildMainArea() {
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.bg());

        JPanel topBar = new JPanel(new BorderLayout(12,0));
        topBar.setBackground(Theme.surface());
        topBar.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,Theme.border()), new EmptyBorder(12,20,12,20)));

        JPanel searchWrap = new JPanel(new BorderLayout(6,0));
        searchWrap.setBackground(Theme.surface2());
        searchWrap.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true), new EmptyBorder(0,10,0,10)));
        searchWrap.setPreferredSize(new Dimension(Fonts.scaled(280), Fonts.scaled(34)));
        JLabel si = new JLabel(new GlyphIcon(GlyphIcon.Kind.SEARCH, Theme.txtMuted(), 16, 16));
        app.searchField = new JTextField() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty() && !isFocusOwner()) {   // placeholder
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setColor(Theme.txtMuted()); g2.setFont(Theme.FONT_SMALL);
                    Insets in = getInsets();
                    g2.drawString("Αναζήτηση… (Ctrl+F)   ·   Ctrl+K για εντολές", in.left + 2,
                            (getHeight() + g2.getFontMetrics().getAscent()) / 2 - 2);
                    g2.dispose();
                }
            }
        };
        app.searchField.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) { app.searchField.repaint(); }
            public void focusLost(FocusEvent e)   { app.searchField.repaint(); }
        });
        app.searchField.setText(app.searchQuery);
        app.searchField.setFont(Theme.FONT_BODY); app.searchField.setBackground(Theme.surface2());
        app.searchField.setForeground(Theme.txt()); app.searchField.setCaretColor(Theme.txt());
        app.searchField.setBorder(BorderFactory.createEmptyBorder()); app.searchField.setOpaque(false);
        JLabel clearSearchBtn = new JLabel("\u2715");   // ✕ -- καθαρισμος αναζητησης με ενα κλικ
        clearSearchBtn.setFont(Theme.FONT_SMALL); clearSearchBtn.setForeground(Theme.txtMuted());
        clearSearchBtn.setBorder(new EmptyBorder(0,6,0,0));
        clearSearchBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearSearchBtn.setToolTipText("Καθαρισμός αναζήτησης");
        clearSearchBtn.setVisible(false);
        clearSearchBtn.addMouseListener(new MouseAdapter(){
            @Override public void mouseClicked(MouseEvent e){ app.searchField.setText(""); app.searchField.requestFocusInWindow(); }
            @Override public void mouseEntered(MouseEvent e){ clearSearchBtn.setForeground(Theme.txt()); }
            @Override public void mouseExited(MouseEvent e) { clearSearchBtn.setForeground(Theme.txtMuted()); }
        });
        searchWrap.add(si, BorderLayout.WEST); searchWrap.add(app.searchField, BorderLayout.CENTER);
        searchWrap.add(clearSearchBtn, BorderLayout.EAST);
        clearSearchBtn.setVisible(!app.searchQuery.isEmpty());
        app.searchField.getDocument().addDocumentListener(new DocumentListener(){
            private void changed() {
                clearSearchBtn.setVisible(!app.searchField.getText().isEmpty());
                if (app.suppressSearchEvents) return;
                app.searchQuery = app.searchField.getText(); app.selection.clear(); app.refreshList();
            }
            public void insertUpdate(DocumentEvent e)  { changed(); }
            public void removeUpdate(DocumentEvent e)  { changed(); }
            public void changedUpdate(DocumentEvent e) {}
        });
        // Esc μεσα στην αναζητηση: καθαρισμα
        app.searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clearSearch");
        app.searchField.getActionMap().put("clearSearch", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { app.searchField.setText(""); app.listPanel.requestFocusInWindow(); }
        });
        // ↓ ή Enter στην αναζητηση: περνα στα αποτελεσματα και επιλεγει το πρωτο
        AbstractAction toResults = new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                app.listPanel.requestFocusInWindow();
                app.selectionAnchor = null; app.moveSelection(0);
            }
        };
        app.searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "toResults");
        app.searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "toResults");
        app.searchField.getActionMap().put("toResults", toResults);

        JPanel sortWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));
        sortWrap.setOpaque(false);
        // Εναλλαγη προβολης: λιστα / πλεγμα με εξωφυλλα
        JButton listViewBtn = Ui.iconBtn(new GlyphIcon(GlyphIcon.Kind.LIST, Main.gridView ? Theme.txtMuted() : Theme.accent(), 16, 16), "Προβολή λίστας (Ctrl+L)");
        JButton gridViewBtn = Ui.iconBtn(new GlyphIcon(GlyphIcon.Kind.GRID, Main.gridView ? Theme.accent() : Theme.txtMuted(), 16, 16), "Προβολή με εξώφυλλα (Ctrl+G)");
        listViewBtn.addActionListener(e -> app.setGridView(false));
        gridViewBtn.addActionListener(e -> app.setGridView(true));
        sortWrap.add(listViewBtn); sortWrap.add(gridViewBtn); sortWrap.add(Box.createHorizontalStrut(10));
        JLabel sl = new JLabel("Ταξινόμηση:");
        sl.setFont(Theme.FONT_SMALL); sl.setForeground(Theme.txtMuted());
        app.sortBox = Ui.styledCombo(new String[]{
                "Τίτλος A-Z","Τίτλος Z-A","Βαθμολογία ↓","Βαθμολογία ↑",
                "Έτος (νέο)","Έτος (παλαιό)","Πρόσφατα","Αγαπημένα πρώτα"});
        app.sortBox.setPreferredSize(new Dimension(170,30));
        if (app.prefSortIndex >= 0 && app.prefSortIndex < app.sortBox.getItemCount()) app.sortBox.setSelectedIndex(app.prefSortIndex);
        app.sortBox.addActionListener(e -> { app.refreshList(); app.savePrefs(); });
        sortWrap.add(sl); sortWrap.add(app.sortBox);
        topBar.add(searchWrap, BorderLayout.WEST);
        topBar.add(sortWrap,   BorderLayout.EAST);
        main.add(topBar, BorderLayout.NORTH);

        app.tabs = new JTabbedPane();
        app.tabs.setBackground(Theme.bg()); app.tabs.setForeground(Theme.txt());
        app.tabs.setBorder(BorderFactory.createEmptyBorder());
        app.tabs.setFont(Theme.FONT_BODY);
        // Καθαρα tabs εναρμονισμενα με το θεμα (το system L&F δεν τα χρωματιζει σωστα)
        app.tabs.setUI(new BasicTabbedPaneUI(){
            @Override protected void installDefaults(){
                super.installDefaults();
                tabInsets = new Insets(8,16,8,16);
                selectedTabPadInsets = new Insets(0,0,0,0);
                tabAreaInsets = new Insets(4,8,0,0);
                contentBorderInsets = new Insets(0,0,0,0);
            }
            @Override protected void paintTabBackground(Graphics g,int p,int i,int x,int y,int w,int h,boolean sel){
                g.setColor(sel ? Theme.surface() : Theme.bg()); g.fillRect(x,y,w,h);
                g.setColor(Theme.accent());
                if (app.tabUnderlineW > 0) {
                    // Κοινος, κινουμενος δεικτης -- ζωγραφιζεται σε καθε tab με τις ιδιες global συντεταγμενες
                    // (βλ. animateTabUnderline). Ασφαλες γιατι τα tabs ζωγραφιζονται σειριακα απο αριστερα προς τα δεξια.
                    g.fillRect(Math.round(app.tabUnderlineX), y+h-3, Math.round(app.tabUnderlineW), 3);
                } else if (sel) {
                    g.fillRect(x, y+h-3, w, 3);   // εφεδρικο, πριν προλαβει να αρχικοποιηθει το animation state
                }
            }
            @Override protected void paintTabBorder(Graphics g,int p,int i,int x,int y,int w,int h,boolean sel){}
            @Override protected void paintContentBorder(Graphics g,int p,int sel){}
            @Override protected void paintFocusIndicator(Graphics g,int p,Rectangle[] r,int i,Rectangle ir,Rectangle tr,boolean sel){}
            @Override protected int calculateTabAreaHeight(int p,int rc,int mh){ return super.calculateTabAreaHeight(p,rc,mh); }
        });
        app.tabs.setForeground(Theme.txt());

        JPanel collTab = new JPanel(new BorderLayout());
        collTab.setBackground(Theme.bg());

        app.filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT,6,10));
        app.filterBar.setBackground(Theme.bg()); app.filterBar.setBorder(new EmptyBorder(0,12,0,12));
        String[] filters = {"Όλα","Ταινίες","Σειρές","Βιβλία","Games"};
        String[] fKeys   = {"all","movie","series","book","game"};
        for (int i=0;i<filters.length;i++) {
            final String key=fKeys[i];
            ChipButton chip = new ChipButton(filters[i], key, key.equals(app.filterType));
            chip.addActionListener(e -> {
                app.filterType=key; app.selection.clear();
                for (Component c : app.filterBar.getComponents())
                    if (c instanceof ChipButton cb && cb!=app.favChip && cb!=app.ratingChip)
                        cb.setChipSelected(cb.key.equals(key));
                app.filterBar.repaint(); app.refreshList(); app.savePrefs();
            });
            app.filterBar.add(chip);
        }

        // Διαχωριστικο + quick filters
        JLabel sep = new JLabel("  |  "); sep.setForeground(Theme.border()); app.filterBar.add(sep);

        app.favChip = new ChipButton("♥ Αγαπημένα", "fav", app.filterFavorite);
        app.favChip.setFont(Theme.FONT_SYM);
        app.favChip.addActionListener(e -> {
            app.filterFavorite = !app.filterFavorite; app.selection.clear();
            app.favChip.setChipSelected(app.filterFavorite);
            app.refreshList();
        });
        app.filterBar.add(app.favChip);

        app.ratingChip = new ChipButton("4★+", "rating", app.filterMinRating>0);
        app.ratingChip.setFont(Theme.FONT_SYM);
        app.ratingChip.addActionListener(e -> {
            app.filterMinRating = (app.filterMinRating==0) ? 4 : 0; app.selection.clear();
            app.ratingChip.setChipSelected(app.filterMinRating>0);
            app.refreshList();
        });
        app.filterBar.add(app.ratingChip);

        app.statusFilterBox = Ui.styledCombo(new String[]{
                "Όλες οι καταστάσεις","Εκκρεμεί","Σε εξέλιξη","Ολοκληρωμένο","Εγκαταλείφθηκε",
                "Επόμενα (σε εξέλιξη + εκκρεμή)","Ολοκληρώθηκαν φέτος"});
        app.statusFilterBox.setPreferredSize(new Dimension(Fonts.scaled(205), Fonts.scaled(28)));
        app.statusFilterBox.setMaximumSize(new Dimension(205,28));
        app.statusFilterBox.addActionListener(e -> {
            if (app.suppressStatusEvents) return;
            int sIdx = app.statusFilterBox.getSelectedIndex();
            app.filterStatus = sIdx<=0 ? "" : sIdx < Main.STATUS_KEYS.length ? Main.STATUS_KEYS[sIdx]
                    : sIdx == Main.STATUS_KEYS.length ? "next" : "completed_year";
            app.selection.clear();
            app.refreshList();
        });
        app.filterBar.add(app.statusFilterBox);

        app.countLabel = new JLabel("0 αποτελέσματα");
        app.countLabel.setFont(Theme.FONT_SMALL); app.countLabel.setForeground(Theme.txtMuted());
        JPanel filterRow = new JPanel(new BorderLayout()); filterRow.setOpaque(false);
        JPanel filterRight = new JPanel(new FlowLayout(FlowLayout.RIGHT,12,10));
        filterRight.setOpaque(false); filterRight.add(app.countLabel);
        filterRow.add(app.filterBar, BorderLayout.WEST); filterRow.add(filterRight, BorderLayout.EAST);
        app.personBar = new JPanel(new BorderLayout(10,0));
        app.personBar.setBackground(Theme.accentSoft());
        app.personBar.setBorder(new CompoundBorder(new MatteBorder(0,3,0,0,Theme.accent()), new EmptyBorder(8,14,8,14)));
        app.personBar.setVisible(false);
        JPanel personWrap = new JPanel(new BorderLayout()); personWrap.setOpaque(false);
        personWrap.setBorder(new EmptyBorder(0,16,6,16)); personWrap.add(app.personBar, BorderLayout.CENTER);
        JPanel collNorth = new JPanel(new BorderLayout()); collNorth.setOpaque(false);
        // «Σαν σημερα» + αποσπασμα: πανω απο τα φιλτρα, μονο στην πληρη συλλογη
        app.todayBar = new JPanel(new BorderLayout(10,0));
        app.todayBar.setBackground(Theme.accentSoft());
        app.todayBar.setBorder(new CompoundBorder(new MatteBorder(0,3,0,0,Theme.accent()), new EmptyBorder(10,14,10,8)));
        JPanel todayWrap = new JPanel(new BorderLayout()); todayWrap.setOpaque(false);
        todayWrap.setBorder(new EmptyBorder(10,16,0,16)); todayWrap.add(app.todayBar, BorderLayout.CENTER);
        JPanel northTop = new JPanel(new BorderLayout()); northTop.setOpaque(false);
        northTop.add(todayWrap, BorderLayout.NORTH); northTop.add(filterRow, BorderLayout.SOUTH);
        collNorth.add(northTop, BorderLayout.NORTH); collNorth.add(personWrap, BorderLayout.SOUTH);
        // Μπαρα μαζικων ενεργειων (εμφανιζεται οταν εχουν επιλεγει καρτες με Ctrl/Shift+κλικ)
        app.bulkBar = new JPanel(new BorderLayout(10,0));
        app.bulkBar.setBackground(Theme.accentSoft());
        app.bulkBar.setBorder(new CompoundBorder(new MatteBorder(0,3,0,0,Theme.accent()), new EmptyBorder(6,14,6,8)));
        app.bulkBar.setVisible(false);
        JPanel bulkWrap = new JPanel(new BorderLayout()); bulkWrap.setOpaque(false);
        bulkWrap.setBorder(new EmptyBorder(0,16,6,16)); bulkWrap.add(app.bulkBar, BorderLayout.CENTER);
        collNorth.add(bulkWrap, BorderLayout.CENTER);
        collTab.add(collNorth, BorderLayout.NORTH);

        app.listPanel = new ViewPane();
        app.listPanel.setFocusable(true);
        app.listPanel.addMouseListener(new MouseAdapter() {   // κλικ στο κενο: καθαρισμα επιλογης
            @Override public void mousePressed(MouseEvent e) { app.listPanel.requestFocusInWindow(); if (!app.selection.isEmpty()) { app.selection.clear(); app.refreshList(); } }
        });
        app.listPanel.setBackground(Theme.bg()); app.listPanel.setBorder(new EmptyBorder(4,16,16,16));
        JScrollPane scroll = new JScrollPane(app.listPanel);
        // Τα βελακια μετακινουν την επιλογη (βλ. installKeyBindings), οχι το scroll
        InputMap sim = scroll.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        for (int k : new int[]{KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT})
            sim.put(KeyStroke.getKeyStroke(k, 0), "none");
        scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.setBackground(Theme.bg());
        scroll.getViewport().setBackground(Theme.bg());
        // Στο πλεγμα, η αλλαγη πλατους αλλαζει και τον αριθμο στηλων
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { if (Main.gridView) { app.listPanel.revalidate(); } }
        });
        scroll.getVerticalScrollBar().setUnitIncrement(48);
        scroll.getVerticalScrollBar().setBlockIncrement(200);
        // Ctrl + ροδελα: μεγεθος πλακιδιων στο πλεγμα. Χωρις Ctrl, το event πηγαινει στο scroll ως συνηθως
        // (ο listener στη λιστα «κραταει» τα events της ροδελας, οποτε τα ξαναστελνουμε εμεις στο scroll pane).
        app.listPanel.addMouseWheelListener(e -> {
            if (e.isControlDown() && Main.gridView) {
                app.changeTileScale(e.getWheelRotation() < 0 ? 0.1 : -0.1);
                e.consume();
            } else {
                scroll.dispatchEvent(SwingUtilities.convertMouseEvent(app.listPanel, e, scroll));
            }
        });
        collTab.add(scroll, BorderLayout.CENTER);
        app.tabs.addTab("Συλλογή", collTab);

        app.statsPanel = new JPanel();
        app.statsPanel.setLayout(new BoxLayout(app.statsPanel, BoxLayout.Y_AXIS));
        app.statsPanel.setBackground(Theme.bg()); app.statsPanel.setBorder(new EmptyBorder(20,20,20,20));
        JScrollPane statsScroll = new JScrollPane(app.statsPanel);
        statsScroll.setBorder(BorderFactory.createEmptyBorder()); statsScroll.setBackground(Theme.bg());
        statsScroll.getVerticalScrollBar().setUnitIncrement(40);
        statsScroll.getVerticalScrollBar().setBlockIncrement(200);
        app.tabs.addTab("Στατιστικά", statsScroll);

        app.listsPanel = new ListsPanel(app, app.listStore);
        app.tabs.addTab("Λίστες", app.listsPanel);
        app.tabs.addChangeListener(e -> { if (app.tabs.getSelectedIndex()==1) app.refreshStats(); });
        app.tabs.addChangeListener(e -> { if (app.tabs.getSelectedIndex()==2) app.listsPanel.refresh(); });
        app.tabs.addChangeListener(e -> animateTabUnderline());
        main.add(app.tabs, BorderLayout.CENTER);
        app.refreshList();
        // Συγχρονισμος της θεσης του δεικτη tab μολις η διαταξη (layout) εχει ολοκληρωθει.
        SwingUtilities.invokeLater(this::animateTabUnderline);
        return main;
    }

    // Ενημερωνει (ομαλα, με animation) τη θεση/πλατος του κινουμενου δεικτη κατω απο το επιλεγμενο tab.
    void animateTabUnderline() {
        if (app.tabs == null || app.tabs.getTabCount() == 0) return;
        Rectangle r = app.tabs.getBoundsAt(app.tabs.getSelectedIndex());
        if (r == null || r.width <= 0) return;
        app.tabUnderlineTargetX = r.x;
        app.tabUnderlineTargetW = r.width;
        if (app.tabUnderlineX < 0) {   // πρωτη φορα -- χωρις animation, πηγαινε κατευθειαν εκει
            app.tabUnderlineX = app.tabUnderlineTargetX;
            app.tabUnderlineW = app.tabUnderlineTargetW;
            app.tabs.repaint();
            return;
        }
        if (app.tabUnderlineTimer != null && app.tabUnderlineTimer.isRunning()) return;   // ηδη κινειται -- ο στοχος μολις ενημερωθηκε
        app.tabUnderlineTimer = new javax.swing.Timer(10, e2 -> {
            float t = 0.22f;
            app.tabUnderlineX += (app.tabUnderlineTargetX - app.tabUnderlineX) * t;
            app.tabUnderlineW += (app.tabUnderlineTargetW - app.tabUnderlineW) * t;
            if (Math.abs(app.tabUnderlineTargetX - app.tabUnderlineX) < 0.6f && Math.abs(app.tabUnderlineTargetW - app.tabUnderlineW) < 0.6f) {
                app.tabUnderlineX = app.tabUnderlineTargetX; app.tabUnderlineW = app.tabUnderlineTargetW;
                ((javax.swing.Timer) e2.getSource()).stop();
            }
            app.tabs.repaint();
        });
        app.tabUnderlineTimer.start();
    }

    void updateTodayBar() {
        if (app.todayBar == null) return;
        app.todayBar.removeAll();
        boolean home = app.currentSpec().equals(Main.DEFAULT_SPEC) && app.filterPerson.isEmpty();
        LocalDate today = LocalDate.now();
        List<Main.Event> onThisDay = app.allEvents().stream()
                .filter(ev -> ev.date().getMonthValue() == today.getMonthValue() && ev.date().getDayOfMonth() == today.getDayOfMonth()
                        && ev.date().getYear() < today.getYear())
                .sorted(Comparator.comparing(Main.Event::date).reversed()).limit(3).collect(Collectors.toList());
        if (app.quoteOfSession == null) {
            List<String[]> all = new ArrayList<>();
            for (MediaItem i : app.collection) for (String q : i.getQuotes()) all.add(new String[]{q, i.getTitle()});
            app.quoteOfSession = all.isEmpty() ? new String[0] : all.get(new Random().nextInt(all.size()));
        }
        boolean hasQuote = app.quoteOfSession.length == 2;
        if (!home || app.todayDismissed || (onThisDay.isEmpty() && !hasQuote)) { app.todayBar.getParent().setVisible(false); return; }
        app.todayBar.getParent().setVisible(true);

        JPanel content = new JPanel(); content.setOpaque(false); content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        if (!onThisDay.isEmpty()) {
            JLabel h = new JLabel("Σαν σήμερα", new GlyphIcon(GlyphIcon.Kind.CLOCK, Theme.accent(), 15, 15), SwingConstants.LEFT);
            h.setFont(Theme.FONT_CARD); h.setForeground(Theme.accent()); h.setIconTextGap(6); h.setAlignmentX(Component.LEFT_ALIGNMENT);
            content.add(h); content.add(Ui.vgap(4));
            for (Main.Event ev : onThisDay) {
                int yrs = today.getYear() - ev.date().getYear();
                String ago = yrs == 1 ? "Πριν από 1 χρόνο" : "Πριν από " + yrs + " χρόνια";
                JLabel l = new JLabel("<html>" + ago + " " + Fmt.htmlEsc(ev.what()) + " <b>" + Fmt.htmlEsc(ev.item().getTitle()) + "</b></html>");
                l.setFont(Theme.FONT_BODY); l.setForeground(Theme.txt()); l.setAlignmentX(Component.LEFT_ALIGNMENT);
                l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                l.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { app.openViewDialog(ev.item()); } });
                content.add(l);
            }
        }
        if (hasQuote) {
            if (!onThisDay.isEmpty()) content.add(Ui.vgap(8));
            JTextArea q = Ui.wrapText("«" + app.quoteOfSession[0] + "»", Fonts.ui(Font.ITALIC, 13), Theme.txt());
            content.add(q);
            JLabel src = new JLabel("— " + app.quoteOfSession[1]); src.setFont(Theme.FONT_SMALL); src.setForeground(Theme.txtMuted());
            src.setAlignmentX(Component.LEFT_ALIGNMENT); content.add(Ui.vgap(2)); content.add(src);
        }
        JButton close = Ui.iconBtn(null, "Απόκρυψη μέχρι την επόμενη εκκίνηση"); close.setText("✕"); close.setFont(Theme.FONT_SYM);
        close.addActionListener(e -> { app.todayDismissed = true; updateTodayBar(); app.todayBar.getParent().revalidate(); });
        JPanel east = new JPanel(new BorderLayout()); east.setOpaque(false); east.add(close, BorderLayout.NORTH);
        app.todayBar.add(content, BorderLayout.CENTER); app.todayBar.add(east, BorderLayout.EAST);
        app.todayBar.revalidate(); app.todayBar.repaint();
    }
}
