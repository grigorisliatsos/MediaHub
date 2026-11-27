import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

/**
 * Συντομεύσεις πληκτρολογίου, η παλέτα εντολών (Ctrl+K) και η «γρήγορη προσθήκη» από αυτήν.
 */
final class Shortcuts {

    private final Main app;

    Shortcuts(Main app) { this.app = app; }

    // ── Command palette ───────────────────────────────────────────────────────
    void openPalette() { CommandPalette.open(app, paletteCommands()); }

    List<CommandPalette.Command> paletteCommands() {
        List<CommandPalette.Command> c = new ArrayList<>();
        c.add(new CommandPalette.Command("Νέα καταχώρηση", "Ctrl+N", "προσθηκη new", () -> app.openItemDialog(null)));
        c.add(new CommandPalette.Command("Αναζήτηση στη συλλογή", "Ctrl+F", "find search", () -> { app.tabs.setSelectedIndex(0); app.searchField.requestFocusInWindow(); }));
        c.add(new CommandPalette.Command("Συλλογή", "Ctrl+1", "collection", () -> app.tabs.setSelectedIndex(0)));
        c.add(new CommandPalette.Command("Στατιστικά", "Ctrl+2", "stats", () -> app.tabs.setSelectedIndex(1)));
        c.add(new CommandPalette.Command("Λίστες & κατατάξεις", "Ctrl+3", "lists tier top", () -> app.tabs.setSelectedIndex(2)));
        c.add(new CommandPalette.Command("Wrapped της χρονιάς", "Ctrl+W", "wrapped χρονια", app::openWrappedDialog));
        c.add(new CommandPalette.Command("Μεγαλύτερες κάρτες", "Ctrl++", "zoom μεγεθος καρτες πλεγμα", () -> app.changeTileScale(0.1)));
        c.add(new CommandPalette.Command("Μικρότερες κάρτες", "Ctrl+−", "zoom μεγεθος καρτες πλεγμα", () -> app.changeTileScale(-0.1)));
        c.add(new CommandPalette.Command("Γράφος συνεργασιών", null, "graph ηθοποιοι σκηνοθετες", app::openCollabGraph));
        c.add(new CommandPalette.Command("Αλλαγή χρήστη", null, "user χρηστης προφιλ switch", app::openUserSwitcher));
        c.add(new CommandPalette.Command("Διαχείριση χρηστών", null, "users χρηστες κωδικος password", app::openUsersDialog));
        c.add(new CommandPalette.Command("Επόμενα (σε εξέλιξη + εκκρεμή)", null, "next up", () -> app.applySpec(Main.specOf("all", "next", false, 0, ""))));
        c.add(new CommandPalette.Command("Δανεισμένα", null, "lent δανεισμος", () -> app.applySpec(Main.specOf("all", "lent", false, 0, ""))));
        c.add(new CommandPalette.Command("Αγαπημένα", null, "favorites", () -> app.applySpec(Main.specOf("all", "", true, 0, ""))));
        c.add(new CommandPalette.Command(Main.gridView ? "Προβολή λίστας" : "Προβολή με εξώφυλλα", Main.gridView ? "Ctrl+L" : "Ctrl+G", "view grid list", () -> app.setGridView(!Main.gridView)));
        c.add(new CommandPalette.Command(Theme.darkMode ? "Ανοιχτό θέμα" : "Σκούρο θέμα", null, "theme dark light", () -> { Theme.themeMode = Theme.darkMode ? "light" : "dark"; Theme.darkMode = !Theme.darkMode; app.refreshTheme(); app.savePrefs(); }));
        c.add(new CommandPalette.Command("Έλεγχος για νέες σεζόν", null, "tmdb seasons ειδοποιησεις", () -> app.checkNewSeasons(true)));
        c.add(new CommandPalette.Command("Εισαγωγή από Letterboxd…", null, "import", app::importLetterboxd));
        c.add(new CommandPalette.Command("Εισαγωγή από Goodreads…", null, "import", app::importGoodreads));
        c.add(new CommandPalette.Command("Εξαγωγή αναφοράς HTML…", "Ctrl+E", "export report", app::exportReport));
        c.add(new CommandPalette.Command("Αντίγραφα ασφαλείας…", null, "backup restore", app::openBackupsDialog));
        c.add(new CommandPalette.Command("Ρυθμίσεις…", "Ctrl+,", "settings", app::openSettingsDialog));
        c.add(new CommandPalette.Command("Συντομεύσεις πληκτρολογίου", "F1", "help shortcuts", this::showShortcutsHelp));
        c.add(new CommandPalette.Command("Αναίρεση", "Ctrl+Z", "undo", app::undo));
        c.add(new CommandPalette.Command("Επανάληψη", "Ctrl+Y", "redo", app::redo));
        return c;
    }

    // Γρηγορη προσθηκη απο το palette («β: Ζορμπάς, Καζαντζάκης, 1946 ★5 #κλασικά»)
    void quickAdd(CommandPalette.QuickAdd q, boolean thenEdit) {
        MediaItem item = switch (q.type()) {
            case "movie"  -> new Movie(q.title(), q.year(), "", q.person(), "");
            case "series" -> new Series(q.title(), q.year(), "", 0, q.person());
            case "book"   -> new Book(q.title(), q.year(), "", q.person(), 0);
            default       -> new VideoGame(q.title(), q.year(), "", q.person(), "");
        };
        item.setRating(q.rating());
        item.setTags(q.tags());
        if (q.rating() > 0) item.setStatusKey("completed");
        app.pushUndo();
        if (!app.currentSpec().equals(Main.DEFAULT_SPEC) || !app.filterPerson.isEmpty()) app.applySpec(Main.DEFAULT_SPEC);   // ωστε να φαινεται η νεα καταχωρηση
        item.setAdded(System.currentTimeMillis());
        app.collection.add(item);
        app.selection.clear(); app.selection.add(item); app.selectionAnchor = item;
        if (app.tabs != null) app.tabs.setSelectedIndex(0);
        app.refreshList();
        app.showToast("«" + item.getTitle() + "» προστέθηκε" + (thenEdit ? "" : " — Ctrl+Enter για επεξεργασία"), true);
        if (thenEdit) app.openItemDialog(item);
    }

    // ── Συντομευσεις πληκτρολογιου ────────────────────────────────────────────
    void installKeyBindings() {
        JRootPane rp = app.getRootPane();
        int ctrl = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();   // Ctrl σε Windows/Linux, ⌘ σε Mac
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_N, ctrl), "new",    () -> app.openItemDialog(null));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_F, ctrl), "find",   () -> { app.tabs.setSelectedIndex(0); app.searchField.requestFocusInWindow(); app.searchField.selectAll(); });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_Z, ctrl), "undo",   app::undo);
        // Μεγεθος καρτων στο πλεγμα (και με Ctrl + ροδελα)
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, ctrl),   "zoomIn",   () -> app.changeTileScale(0.1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_PLUS, ctrl),     "zoomIn2",  () -> app.changeTileScale(0.1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ADD, ctrl),      "zoomIn3",  () -> app.changeTileScale(0.1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, ctrl),    "zoomOut",  () -> app.changeTileScale(-0.1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_SUBTRACT, ctrl), "zoomOut2", () -> app.changeTileScale(-0.1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_0, ctrl),        "zoomReset",() -> app.changeTileScale(0));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_NUMPAD0, ctrl),  "zoomReset2",() -> app.changeTileScale(0));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_Y, ctrl), "redo",   app::redo);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_Z, ctrl | InputEvent.SHIFT_DOWN_MASK), "redo2", app::redo);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_S, ctrl), "save",   () -> { if (app.saveTimer != null) app.saveTimer.stop(); if (app.quickSave()) app.showToast("Η συλλογή αποθηκεύτηκε", true); });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_E, ctrl), "export", app::exportReport);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_W, ctrl), "wrapped", app::openWrappedDialog);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_K, ctrl), "palette", this::openPalette);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_P, ctrl | InputEvent.SHIFT_DOWN_MASK), "palette2", this::openPalette);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, ctrl), "settings", app::openSettingsDialog);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_G, ctrl), "grid",   () -> app.setGridView(true));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_L, ctrl), "list",   () -> app.setGridView(false));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_1, ctrl), "tab1",   () -> app.tabs.setSelectedIndex(0));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_2, ctrl), "tab2",   () -> app.tabs.setSelectedIndex(1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_3, ctrl), "tab3",   () -> app.tabs.setSelectedIndex(2));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0),   "help",   this::showShortcutsHelp);
        // Τα παρακατω ισχυουν μονο οταν δεν γραφεις σε πεδιο κειμενου
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_A, ctrl), "selectAll", () -> {
            if (typingInTextField()) { ((javax.swing.text.JTextComponent) app.getFocusOwner()).selectAll(); return; }
            app.selection.addAll(app.visibleItems); app.refreshList();
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete", () -> {
            if (typingInTextField() || app.selection.isEmpty() || app.tabs.getSelectedIndex() != 0) return;
            app.deleteItems(app.selectedInOrder());
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open", () -> {
            if (typingInTextField() || app.tabs.getSelectedIndex() != 0) return;
            List<MediaItem> sel = app.selectedInOrder();
            if (sel.size() == 1) app.openViewDialog(sel.get(0));
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, ctrl), "edit", () -> {
            List<MediaItem> sel = app.selectedInOrder();
            if (sel.size() == 1) app.openItemDialog(sel.get(0));
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "escape", () -> {
            if (!app.selection.isEmpty()) { app.selection.clear(); app.refreshList(); }
            else if (!app.filterPerson.isEmpty()) app.clearPersonFilter();
        });
        // Βελακια: μετακινηση επιλογης στη λιστα
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "down", () -> app.moveSelection(Main.gridView ? app.gridColumns() : 1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0),   "up",   () -> app.moveSelection(Main.gridView ? -app.gridColumns() : -1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "right", () -> { if (Main.gridView) app.moveSelection(1); });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0),  "left",  () -> { if (Main.gridView) app.moveSelection(-1); });
    }

    void bind(JRootPane rp, KeyStroke ks, String name, Runnable r) {
        rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, name);
        rp.getActionMap().put(name, new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } });
    }

    boolean typingInTextField() {
        return app.getFocusOwner() instanceof javax.swing.text.JTextComponent;
    }

    void showShortcutsHelp() {
        String[][] rows = {
                {"Ctrl+N", "Νέα καταχώρηση"}, {"Ctrl+F", "Αναζήτηση"}, {"Ctrl+Z", "Αναίρεση"},
                {"Ctrl+Y  ή  Ctrl+Shift+Z", "Επανάληψη"}, {"Ctrl+S", "Αποθήκευση τώρα (γίνεται και αυτόματα)"},
                {"Ctrl+E", "Εξαγωγή αναφοράς HTML"}, {"Ctrl+G  /  Ctrl+L", "Προβολή πλέγματος / λίστας"},
                {"Ctrl+1 / 2 / 3", "Συλλογή / Στατιστικά / Λίστες"}, {"Ctrl+K", "Γρήγορες εντολές και προσθήκη"},
                {"Ctrl+W", "Wrapped της χρονιάς"}, {"Ctrl+,", "Ρυθμίσεις"},
                {"Ctrl + ροδέλα / Ctrl+± / Ctrl+0", "Μέγεθος καρτών στο πλέγμα"},
                {"↑ ↓ (← →)", "Μετακίνηση επιλογής"}, {"Enter", "Προβολή επιλεγμένης"}, {"Ctrl+Enter", "Επεξεργασία επιλεγμένης"},
                {"Delete", "Διαγραφή επιλεγμένων"}, {"Ctrl+A", "Επιλογή όλων"}, {"Ctrl+κλικ / Shift+κλικ", "Πολλαπλή επιλογή"},
                {"Δεξί κλικ σε κάρτα", "Γρήγορες ενέργειες"}, {"Esc", "Καθαρισμός επιλογής / κλείσιμο παραθύρου"}};
        StringBuilder h = new StringBuilder("<html><table cellpadding='4'>");
        for (String[] r : rows)
            h.append("<tr><td><b>").append(Fmt.htmlEsc(r[0])).append("</b></td><td>").append(Fmt.htmlEsc(r[1])).append("</td></tr>");
        h.append("</table></html>");
        JLabel l = new JLabel(h.toString()); l.setFont(Theme.FONT_BODY);
        JOptionPane.showMessageDialog(app, l, "Συντομεύσεις πληκτρολογίου", JOptionPane.PLAIN_MESSAGE);
    }
}
