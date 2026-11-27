import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.time.*;
import java.util.*;
import java.util.List;

/**
 * Η αριστερή στήλη: χρήστης, «Νέα καταχώρηση», λίστες με μετρητές, αποθηκευμένα φίλτρα και
 * εργαλεία (αναίρεση, θέμα, μενού).
 */
final class Sidebar {

    private final Main app;

    Sidebar(Main app) { this.app = app; }

    void openUserSwitcher() {
        UserStore.User u = UserDialogs.login(app, Main.userStore, Main.currentUser, "Ακύρωση");
        if (u != null) app.switchUser(u);
    }

    void openUsersDialog() {
        UserDialogs.manage(app, Main.userStore, Main.currentUser, app::switchUser, () -> { app.updateTitle(); app.refreshTheme(); });
    }

    // Κουτακι χρηστη στην πλαινη στηλη: avatar + ονομα· κλικ -> μενου με τους αλλους χρηστες
    JComponent buildUserChip() {
        JPanel chip = new JPanel(new BorderLayout(8, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g2.dispose();
            }
        };
        chip.setOpaque(false); chip.setBackground(Theme.surface());
        chip.setBorder(new EmptyBorder(5, 6, 5, 8));
        chip.setAlignmentX(Component.LEFT_ALIGNMENT);
        chip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        JLabel av = new JLabel(UserDialogs.avatar(Main.currentUser, 26));
        JLabel nm = new JLabel(Main.currentUser.getName());
        nm.setFont(Theme.FONT_CARD); nm.setForeground(Theme.txt());
        JLabel arrow = new JLabel("\u25BE"); arrow.setFont(Theme.FONT_SYM); arrow.setForeground(Theme.txtMuted());
        chip.add(av, BorderLayout.WEST); chip.add(nm, BorderLayout.CENTER); chip.add(arrow, BorderLayout.EAST);
        chip.setToolTipText("Χρήστης: " + Main.currentUser.getName() + " — κλικ για αλλαγή");
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { chip.setBackground(Theme.surface2()); chip.repaint(); }
            @Override public void mouseExited(MouseEvent e)  { chip.setBackground(Theme.surface());  chip.repaint(); }
            @Override public void mouseClicked(MouseEvent e) {
                JPopupMenu m = new JPopupMenu();
                for (UserStore.User u : Main.userStore.all()) {
                    if (u == Main.currentUser) continue;
                    JMenuItem it = new JMenuItem(u.getName() + (u.hasPassword() ? "   · κωδικός" : ""), UserDialogs.avatar(u, 20));
                    it.setFont(Theme.FONT_BODY);
                    it.addActionListener(ev -> { if (UserDialogs.verify(app, Main.userStore, u, "Αλλαγή χρήστη")) app.switchUser(u); });
                    m.add(it);
                }
                if (m.getComponentCount() > 0) m.addSeparator();
                m.add(Ui.menuItem("Διαχείριση χρηστών…", null, () -> openUsersDialog()));
                if (Main.userStore.all().size() > 1) m.add(Ui.menuItem("Οθόνη επιλογής χρήστη…", null, () -> openUserSwitcher()));
                m.show(chip, 0, chip.getHeight() + 2);
            }
        });
        return chip;
    }

    JPanel buildSidebar() {
        JPanel side = new ScrollableForm();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(Theme.surface());
        side.setBorder(new EmptyBorder(20,16,16,16));

        JLabel title = new JLabel("MediaHub");
        title.setFont(Theme.FONT_TITLE); title.setForeground(Theme.txt());
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(title); side.add(Ui.vgap(2));
        JLabel sub = new JLabel("Η προσωπική σου συλλογή");
        sub.setFont(Theme.FONT_SMALL); sub.setForeground(Theme.txtMuted());
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(sub); side.add(Ui.vgap(12));
        side.add(buildUserChip()); side.add(Ui.vgap(12));

        JButton addBtn = Ui.primaryBtn("+  Νέα καταχώρηση");
        addBtn.setToolTipText("Νέα καταχώρηση (Ctrl+N)");
        addBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        addBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        addBtn.addActionListener(e -> app.openItemDialog(null));
        side.add(addBtn); side.add(Ui.vgap(18));

        app.navPanel = new JPanel(); app.navPanel.setOpaque(false);
        app.navPanel.setLayout(new BoxLayout(app.navPanel, BoxLayout.Y_AXIS));
        app.navPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        side.add(app.navPanel);
        side.add(Box.createVerticalGlue());

        JScrollPane sideScroll = new JScrollPane(side,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sideScroll.setBorder(BorderFactory.createEmptyBorder());
        sideScroll.getViewport().setBackground(Theme.surface());
        sideScroll.setBackground(Theme.surface());
        sideScroll.getVerticalScrollBar().setUnitIncrement(28);

        // Εργαλεια (καρφιτσωμενα κατω): αναιρεση, επαναληψη, θεμα, μενου + κατασταση αποθηκευσης
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); tools.setOpaque(false);
        app.undoBtn = Ui.iconBtn(new GlyphIcon(GlyphIcon.Kind.UNDO, Theme.txt(), 16, 16), "Αναίρεση (Ctrl+Z)");
        app.undoBtn.addActionListener(e -> app.undo());
        app.redoBtn = Ui.iconBtn(new GlyphIcon(GlyphIcon.Kind.REDO, Theme.txt(), 16, 16), "Επανάληψη (Ctrl+Y)");
        app.redoBtn.addActionListener(e -> app.redo());
        JButton themeBtn = Ui.iconBtn(new GlyphIcon(Theme.darkMode ? GlyphIcon.Kind.SUN : GlyphIcon.Kind.MOON, Theme.txt(), 16, 16),
                Theme.darkMode ? "Ανοιχτό θέμα" : "Σκούρο θέμα");
        themeBtn.addActionListener(e -> { Theme.themeMode = Theme.darkMode ? "light" : "dark"; Theme.darkMode = !Theme.darkMode; app.refreshTheme(); app.savePrefs(); });
        JButton menuBtn = Ui.iconBtn(new GlyphIcon(GlyphIcon.Kind.MENU, Theme.txt(), 16, 16), "Περισσότερα: εισαγωγή, εξαγωγή, ρυθμίσεις");
        menuBtn.addActionListener(e -> showMainMenu(menuBtn));
        tools.add(app.undoBtn); tools.add(app.redoBtn); tools.add(themeBtn); tools.add(menuBtn);
        app.updateUndoState();

        app.saveStatusLabel = new JLabel(); app.saveStatusLabel.setFont(Theme.FONT_SMALL);
        app.saveStatusLabel.setBorder(new EmptyBorder(8,2,0,0));
        app.updateSaveStatus();

        JPanel toolbarWrap = new JPanel(new BorderLayout());
        toolbarWrap.setBackground(Theme.surface());
        toolbarWrap.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,Theme.border()), new EmptyBorder(12,14,12,14)));
        toolbarWrap.add(tools, BorderLayout.CENTER);
        toolbarWrap.add(app.saveStatusLabel, BorderLayout.SOUTH);

        JPanel container = new JPanel(new BorderLayout());
        container.setBackground(Theme.surface());
        container.setBorder(new MatteBorder(0,0,0,1,Theme.border()));
        container.setPreferredSize(new Dimension(Fonts.scaled(256), 0));   // πλατυτερη στηλη με μεγαλα γραμματα
        container.add(sideScroll, BorderLayout.CENTER);
        container.add(toolbarWrap, BorderLayout.SOUTH);
        return container;
    }

    // Ξαναχτιζει τις λιστες της αριστερης στηλης (μετρητες + ποια ειναι ενεργη)
    void refreshNav() {
        if (app.navPanel == null) return;
        app.navPanel.removeAll();
        String cur = app.currentSpec();
        int year = LocalDate.now().getYear();
        if (!app.notices.isEmpty()) {
            app.navPanel.add(navRow(GlyphIcon.Kind.BELL, "Ειδοποιήσεις",
                    app.notices.size(), false, app::openNoticesDialog, null));
            app.navPanel.add(Ui.vgap(12));
        }
        app.navPanel.add(Ui.sectionLabel("ΛΙΣΤΕΣ")); app.navPanel.add(Ui.vgap(6));
        app.navPanel.add(navRow(GlyphIcon.Kind.LAYERS, "Όλη η συλλογή", app.collection.size(), cur.equals(Main.DEFAULT_SPEC) && app.filterPerson.isEmpty(),
                () -> app.applySpec(Main.DEFAULT_SPEC), null));
        long next = app.collection.stream().filter(i -> "in_progress".equals(i.getStatusKey()) || "pending".equals(i.getStatusKey())).count();
        String nextSpec = Main.specOf("all", "next", false, 0, "");
        app.navPanel.add(navRow(GlyphIcon.Kind.CLOCK, "Επόμενα", next, cur.equals(nextSpec),
                () -> app.applySpec(nextSpec), null));
        long favs = app.collection.stream().filter(MediaItem::isFavorite).count();
        String favSpec = Main.specOf("all", "", true, 0, "");
        app.navPanel.add(navRow(GlyphIcon.Kind.HEART, "Αγαπημένα", favs, cur.equals(favSpec),
                () -> app.applySpec(favSpec), null));
        long doneYear = app.collection.stream().filter(i -> "completed".equals(i.getStatusKey()) && app.endYearOf(i) == year).count();
        String doneSpec = Main.specOf("all", "completed_year", false, 0, "");
        app.navPanel.add(navRow(GlyphIcon.Kind.CHECK, "Ολοκληρώθηκαν " + year, doneYear, cur.equals(doneSpec),
                () -> app.applySpec(doneSpec), null));

        long lent = app.collection.stream().filter(MediaItem::isLent).count();
        String lentSpec = Main.specOf("all", "lent", false, 0, "");
        if (lent > 0 || cur.equals(lentSpec))
            app.navPanel.add(navRow(GlyphIcon.Kind.BOOKMARK, "Δανεισμένα", lent, cur.equals(lentSpec), () -> app.applySpec(lentSpec), null));

        app.navPanel.add(Ui.vgap(18));
        app.navPanel.add(Ui.sectionLabel("ΑΠΟΘΗΚΕΥΜΕΝΑ ΦΙΛΤΡΑ")); app.navPanel.add(Ui.vgap(6));
        for (String[] f : app.savedFilters) {
            final String[] sf = f;
            long n = app.collection.stream().filter(i -> app.matchesSpec(i, sf[1])).count();
            app.navPanel.add(navRow(GlyphIcon.Kind.BOOKMARK, sf[0], n, cur.equals(sf[1]),
                    () -> app.applySpec(sf[1]),
                    comp -> showSavedFilterMenu(comp, sf)));
        }
        boolean canSave = !cur.equals(Main.DEFAULT_SPEC) && app.savedFilters.stream().noneMatch(f -> f[1].equals(cur));
        JButton saveF = Ui.linkBtn(app.savedFilters.isEmpty() ? "+ Αποθήκευση τρέχοντος φίλτρου" : "+ Αποθήκευση φίλτρου");
        saveF.setEnabled(canSave);
        saveF.setToolTipText(canSave ? "Κράτα τα φίλτρα που έχεις τώρα σαν λίστα" : "Διάλεξε πρώτα φίλτρα (τύπο, κατάσταση, αναζήτηση…)");
        saveF.addActionListener(e -> saveCurrentFilter());
        app.navPanel.add(saveF);
        app.navPanel.revalidate(); app.navPanel.repaint();
    }

    // Μια γραμμη της αριστερης στηλης: εικονιδιο, κειμενο, μετρητης. Δεξι κλικ -> onMenu (αν υπαρχει).
    JComponent navRow(GlyphIcon.Kind icon, String text, long count, boolean selected,
                              Runnable onClick, java.util.function.Consumer<JComponent> onMenu) {
        JPanel row = new JPanel(new BorderLayout(10,0)) {
            boolean hover;
            { addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
            }); }
            @Override protected void paintComponent(Graphics g) {
                if (selected || hover) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(selected ? Theme.accentSoft() : Theme.surface2());
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                    g2.dispose();
                }
            }
        };
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(7,10,7,10));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        Color fg = selected ? Theme.accent() : Theme.txt();
        JLabel l = new JLabel(text, new GlyphIcon(icon, selected ? Theme.accent() : Theme.txtMuted(), 16, 16), SwingConstants.LEFT);
        l.setFont(selected ? Theme.FONT_CARD : Theme.FONT_BODY); l.setForeground(fg); l.setIconTextGap(10);
        l.setMinimumSize(new Dimension(20, 16));
        JLabel c = new JLabel(String.valueOf(count)); c.setFont(Theme.FONT_SMALL); c.setForeground(selected ? Theme.accent() : Theme.txtMuted());
        row.add(l, BorderLayout.CENTER); row.add(c, BorderLayout.EAST);
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setToolTipText(onMenu == null ? text : text + " — δεξί κλικ για μετονομασία / διαγραφή");
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) { if (onMenu != null) onMenu.accept(row); }
                else onClick.run();
            }
        });
        return row;
    }

    void saveCurrentFilter() {
        String suggested = describeCurrentFilter();
        String name = (String) JOptionPane.showInputDialog(app, "Όνομα για το φίλτρο:", "Αποθήκευση φίλτρου",
                JOptionPane.PLAIN_MESSAGE, null, null, suggested);
        if (name == null || name.trim().isEmpty()) return;
        app.savedFilters.add(new String[]{ name.trim(), app.currentSpec() });
        app.savePrefs(); refreshNav();
        app.showToast("Το φίλτρο «" + name.trim() + "» αποθηκεύτηκε", true);
    }

    // Προτεινομενο ονομα, π.χ. «Βιβλία · Ολοκληρωμένο · 4★+»
    String describeCurrentFilter() {
        List<String> parts = new ArrayList<>();
        switch (app.filterType) {
            case "movie" -> parts.add("Ταινίες"); case "series" -> parts.add("Σειρές");
            case "book" -> parts.add("Βιβλία");   case "game" -> parts.add("Games");
            default -> {}
        }
        if (app.filterStatus.equals("next")) parts.add("Επόμενα");
        else if (app.filterStatus.equals("completed_year")) parts.add("Φετινά");
        else if (app.filterStatus.equals("lent")) parts.add("Δανεισμένα");
        else if (!app.filterStatus.isEmpty()) parts.add(Main.statusLabel(app.filterStatus));
        if (app.filterFavorite) parts.add("Αγαπημένα");
        if (app.filterMinRating > 0) parts.add(app.filterMinRating + "★+");
        if (!app.searchQuery.isBlank()) parts.add("«" + app.searchQuery.trim() + "»");
        return parts.isEmpty() ? "Νέο φίλτρο" : String.join(" · ", parts);
    }

    void showSavedFilterMenu(JComponent anchor, String[] f) {
        JPopupMenu m = new JPopupMenu();
        JMenuItem rename = new JMenuItem("Μετονομασία…");
        rename.addActionListener(e -> {
            String n = (String) JOptionPane.showInputDialog(app, "Νέο όνομα:", "Μετονομασία φίλτρου",
                    JOptionPane.PLAIN_MESSAGE, null, null, f[0]);
            if (n != null && !n.trim().isEmpty()) { f[0] = n.trim(); app.savePrefs(); refreshNav(); }
        });
        JMenuItem del = new JMenuItem("Διαγραφή");
        del.addActionListener(e -> { app.savedFilters.remove(f); app.savePrefs(); refreshNav(); });
        m.add(rename); m.add(del);
        m.show(anchor, 20, anchor.getHeight());
    }

    // ── Μενου «⋯»: εισαγωγη / εξαγωγη / αντιγραφα / ρυθμισεις ──────────────────
    void showMainMenu(JComponent anchor) {
        JPopupMenu m = new JPopupMenu();
        m.add(Ui.menuItem("Γρήγορες εντολές…", "Ctrl+K", app::openPalette));
        m.addSeparator();
        m.add(Ui.menuItem("Εισαγωγή από αρχείο (JSON / CSV)…", null, app::loadFromFile));
        m.add(Ui.menuItem("Εισαγωγή από Letterboxd…", null, app::importLetterboxd));
        m.add(Ui.menuItem("Εισαγωγή από Goodreads…", null, app::importGoodreads));
        m.addSeparator();
        m.add(Ui.menuItem("Εξαγωγή συλλογής (JSON)…", null, app::saveToFile));
        m.add(Ui.menuItem("Εξαγωγή αναφοράς (HTML)…", "Ctrl+E", app::exportReport));
        m.add(Ui.menuItem("Wrapped της χρονιάς…", "Ctrl+W", app::openWrappedDialog));
        m.add(Ui.menuItem("Γράφος συνεργασιών…", null, app::openCollabGraph));
        m.addSeparator();
        m.add(Ui.menuItem("Αντίγραφα ασφαλείας…", null, app::openBackupsDialog));
        m.add(Ui.menuItem("Ρυθμίσεις…", "Ctrl+,", app::openSettingsDialog));
        m.add(Ui.menuItem("Συντομεύσεις πληκτρολογίου", "F1", app::showShortcutsHelp));
        m.show(anchor, 0, -m.getPreferredSize().height - 4);
    }
}
