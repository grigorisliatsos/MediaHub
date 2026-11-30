import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Ρυθμίσεις (θέμα, χρώμα, στόχος, κλειδιά online αναζήτησης, φάκελος δεδομένων) και
 * διάλογος επαναφοράς από αντίγραφο ασφαλείας.
 */
final class SettingsDialog {

    private final Main app;

    SettingsDialog(Main app) { this.app = app; }

    // ── Αντιγραφα ασφαλειας ───────────────────────────────────────────────────
    void openBackupsDialog() {
        if (app.dirty) app.quickSave();
        List<File> files = app.backups.list();
        JDialog dlg = new JDialog(app, "Αντίγραφα ασφαλείας", true);
        JPanel root = new JPanel(new BorderLayout(0,10)); root.setBackground(Theme.surface()); root.setBorder(new EmptyBorder(18,20,14,20));
        JLabel info = new JLabel("<html>Σε κάθε εκκίνηση κρατιέται αντίγραφο της συλλογής (τα 5 πιο πρόσφατα).<br>"
                + "Η επαναφορά μπορεί να αναιρεθεί με Ctrl+Z.</html>");
        info.setFont(Theme.FONT_SMALL); info.setForeground(Theme.txtMuted());
        root.add(info, BorderLayout.NORTH);
        DefaultListModel<String> model = new DefaultListModel<>();
        Map<String, Integer> counts = new HashMap<>();
        for (File f : files) {
            int n;
            try { n = JsonCodec.fromJson(Files.readString(f.toPath(), StandardCharsets.UTF_8)).size(); } catch (Exception ex) { n = -1; }
            model.addElement(Backups.label(f) + "   —   " + (n < 0 ? "μη αναγνώσιμο" : n + " καταχωρήσεις"));
            counts.put(f.getName(), n);
        }
        JList<String> list = new JList<>(model);
        list.setFont(Theme.FONT_BODY); list.setBackground(Theme.surface2()); list.setForeground(Theme.txt());
        list.setSelectionBackground(Theme.accent()); list.setSelectionForeground(Color.WHITE);
        list.setFixedCellHeight(30);
        if (!files.isEmpty()) list.setSelectedIndex(0);
        JScrollPane sp = new JScrollPane(list); sp.setBorder(new LineBorder(Theme.border(),1,true));
        sp.setPreferredSize(new Dimension(420, 190));
        if (files.isEmpty()) {
            JLabel none = new JLabel("Δεν υπάρχουν ακόμη αντίγραφα — θα δημιουργηθεί στην επόμενη εκκίνηση.", SwingConstants.CENTER);
            none.setFont(Theme.FONT_BODY); none.setForeground(Theme.txtMuted());
            root.add(none, BorderLayout.CENTER);
        } else root.add(sp, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setOpaque(false);
        JButton openFolder = Ui.smallBtn("Άνοιγμα φακέλου");
        openFolder.addActionListener(e -> {
            try { app.backups.getDir().mkdirs(); Desktop.getDesktop().open(app.backups.getDir()); }
            catch (Exception ex) { app.showToast("Ο φάκελος είναι: " + app.backups.getDir().getAbsolutePath(), false); }
        });
        JButton close = Ui.smallBtn("Κλείσιμο"); close.addActionListener(e -> dlg.dispose());
        JButton restore = Ui.primaryBtn("Επαναφορά");
        restore.setEnabled(!files.isEmpty());
        restore.addActionListener(e -> {
            int idx = list.getSelectedIndex(); if (idx < 0) return;
            File f = files.get(idx);
            int c = JOptionPane.showConfirmDialog(dlg, "Η τρέχουσα συλλογή (" + app.collection.size() + " καταχωρήσεις) θα αντικατασταθεί από το αντίγραφο της "
                    + Backups.label(f) + " (" + counts.get(f.getName()) + " καταχωρήσεις).\nΣυνέχεια;", "Επαναφορά", JOptionPane.OK_CANCEL_OPTION);
            if (c != JOptionPane.OK_OPTION) return;
            try {
                List<MediaItem> items = JsonCodec.fromJson(Files.readString(f.toPath(), StandardCharsets.UTF_8));
                app.pushUndo();
                app.collection.clear(); app.collection.addAll(items);
                app.selection.clear(); app.refreshList();
                dlg.dispose();
                app.showToast("Έγινε επαναφορά από " + Backups.label(f) + " — Ctrl+Z για αναίρεση", true);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, "Το αντίγραφο δεν διαβάζεται: " + ex.getMessage(), "Επαναφορά", JOptionPane.ERROR_MESSAGE);
            }
        });
        btns.add(openFolder); btns.add(close); btns.add(restore);
        root.add(btns, BorderLayout.SOUTH);
        dlg.setContentPane(root); app.bindEscape(dlg);
        dlg.pack(); dlg.setLocationRelativeTo(app); dlg.setVisible(true);
    }

    // ── Ρυθμισεις ─────────────────────────────────────────────────────────────
    void openSettingsDialog() {
        JDialog dlg = new JDialog(app, "Ρυθμίσεις", true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(Theme.surface()); root.setBorder(new EmptyBorder(20,24,12,24));

        JLabel h1 = new JLabel("Εμφάνιση"); h1.setFont(Fonts.ui(Font.BOLD, 15)); h1.setForeground(Theme.txt()); h1.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(h1); root.add(Ui.vgap(10));
        JComboBox<String> theme = Ui.styledCombo(new String[]{"Ανοιχτό", "Σκούρο", "Όπως το σύστημα (Windows)"});
        theme.setSelectedIndex(Theme.themeMode.equals("dark") ? 1 : Theme.themeMode.equals("system") ? 2 : 0);
        root.add(Ui.labeled("ΘΕΜΑ", theme)); root.add(Ui.vgap(12));

        root.add(Ui.formLabel("ΧΡΩΜΑ ΕΜΦΑΣΗΣ")); root.add(Ui.vgap(6));
        final int[] accentPick = { Theme.accentIndex };
        JPanel sw = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); sw.setOpaque(false); sw.setAlignmentX(Component.LEFT_ALIGNMENT);
        List<JComponent> swatches = new ArrayList<>();
        for (int k = 0; k < Theme.ACCENTS.length; k++) {
            final int idx = k;
            JComponent c = new JComponent() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.ACCENTS[idx]); g2.fill(new Ellipse2D.Float(4, 4, 26, 26));
                    if (accentPick[0] == idx) {
                        g2.setColor(Theme.txt()); g2.setStroke(new BasicStroke(2f)); g2.draw(new Ellipse2D.Float(1, 1, 32, 32));
                        new GlyphIcon(GlyphIcon.Kind.CHECK, Color.WHITE, 16, 16).paintIcon(this, g2, 9, 9);
                    }
                    g2.dispose();
                }
            };
            c.setPreferredSize(new Dimension(34, 34)); c.setToolTipText(Theme.ACCENT_NAMES[k]);
            c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            c.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { accentPick[0] = idx; swatches.forEach(JComponent::repaint); } });
            swatches.add(c); sw.add(c);
        }
        sw.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        root.add(sw); root.add(Ui.vgap(14));
        JComboBox<String> fontSize = Ui.styledCombo(Fonts.SCALE_NAMES);
        int fsIdx = 1;
        for (int k = 0; k < Fonts.SCALES.length; k++) if (Math.abs(Fonts.SCALES[k] - Fonts.scale()) < 0.01f) fsIdx = k;
        fontSize.setSelectedIndex(fsIdx);
        root.add(Ui.labeled("ΜΕΓΕΘΟΣ ΓΡΑΜΜΑΤΩΝ", fontSize)); root.add(Ui.vgap(20));

        JLabel h2 = new JLabel("Στατιστικά"); h2.setFont(h1.getFont()); h2.setForeground(Theme.txt()); h2.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(h2); root.add(Ui.vgap(10));
        JSpinner goal = new JSpinner(new SpinnerNumberModel(Main.yearlyGoal, 0, 9999, 1));
        goal.setFont(Theme.FONT_BODY); goal.setMaximumSize(new Dimension(120, 32));
        goal.setPreferredSize(new Dimension(110, 30));
        JPanel goalWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); goalWrap.setOpaque(false); goalWrap.add(goal);
        JPanel goalRow = Ui.labeled("ΕΤΗΣΙΟΣ ΣΤΟΧΟΣ ΟΛΟΚΛΗΡΩΣΕΩΝ (0 = χωρίς στόχο)", goalWrap);
        root.add(goalRow); root.add(Ui.vgap(20));

        JLabel h3 = new JLabel("Αναζήτηση online"); h3.setFont(h1.getFont()); h3.setForeground(Theme.txt()); h3.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(h3); root.add(Ui.vgap(6));
        JLabel olInfo = new JLabel("<html>Τα βιβλία αναζητούνται στο Open Library χωρίς κλειδί· για ελληνικά βιβλία χρειάζεται δωρεάν κλειδί "
                + "<b>Google Books</b> (console.cloud.google.com). Για ταινίες/σειρές και games "
                + "χρειάζεται δωρεάν κλειδί από το <b>themoviedb.org</b> (Settings → API) και το <b>rawg.io/apidocs</b>.</html>");
        olInfo.setFont(Theme.FONT_SMALL); olInfo.setForeground(Theme.txtMuted()); olInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        olInfo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        root.add(olInfo); root.add(Ui.vgap(10));
        JTextField tmdbF = Ui.dialogField(Main.tmdbKey), rawgF = Ui.dialogField(Main.rawgKey), gbooksF = Ui.dialogField(Main.googleBooksKey);
        root.add(Ui.labeled("ΚΛΕΙΔΙ TMDB (API Key ή Read Access Token)", tmdbF)); root.add(Ui.vgap(10));
        JComboBox<String> lang = Ui.styledCombo(new String[]{"Ελληνικά (el-GR)", "English (en-US)"});
        lang.setSelectedIndex(Main.tmdbLang.startsWith("en") ? 1 : 0);
        root.add(Ui.labeled("ΓΛΩΣΣΑ ΤΙΤΛΩΝ TMDB (ονόματα και είδη μένουν στα αγγλικά)", lang)); root.add(Ui.vgap(10));
        String[] castNames = new String[MetadataLookup.CAST_LIMITS.length];
        int castIdx = 2;
        for (int k = 0; k < castNames.length; k++) {
            int n = MetadataLookup.CAST_LIMITS[k];
            castNames[k] = n == 0 ? "Όλοι" : String.valueOf(n);
            if (n == MetadataLookup.castLimit) castIdx = k;
        }
        JComboBox<String> castBox = Ui.styledCombo(castNames);
        castBox.setSelectedIndex(castIdx);
        root.add(Ui.labeled("ΗΘΟΠΟΙΟΙ ΑΠΟ ΤΗΝ ΑΝΑΖΗΤΗΣΗ (ταινίες & σειρές)", castBox)); root.add(Ui.vgap(10));
        root.add(Ui.labeled("ΚΛΕΙΔΙ RAWG", rawgF)); root.add(Ui.vgap(10));
        root.add(Ui.labeled("ΚΛΕΙΔΙ GOOGLE BOOKS (για ελληνικά βιβλία)", gbooksF)); root.add(Ui.vgap(20));

        JLabel h4 = new JLabel("Δεδομένα & συγχρονισμός"); h4.setFont(h1.getFont()); h4.setForeground(Theme.txt()); h4.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(h4); root.add(Ui.vgap(6));
        JLabel ddInfo = new JLabel("<html>Βάλε τον φάκελο δεδομένων μέσα στο <b>OneDrive</b> ή στο <b>Dropbox</b> για να έχεις την ίδια συλλογή "
                + "σε δύο υπολογιστές. Συλλογή, πρόσωπα, λίστες, εικόνες και όλοι οι χρήστες μεταφέρονται μαζί· οι ρυθμίσεις και τα αντίγραφα ασφαλείας μένουν τοπικά.</html>");
        ddInfo.setFont(Theme.FONT_SMALL); ddInfo.setForeground(Theme.txtMuted()); ddInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        ddInfo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        root.add(ddInfo); root.add(Ui.vgap(8));
        JTextField ddPath = Ui.dialogField(Main.BASE_DIR.getAbsolutePath() + (Main.isDefaultBaseDir() ? "   (προεπιλογή)" : ""));
        ddPath.setEditable(false);
        root.add(Ui.labeled("ΤΡΕΧΩΝ ΦΑΚΕΛΟΣ", ddPath)); root.add(Ui.vgap(8));
        JPanel ddBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); ddBtns.setOpaque(false); ddBtns.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton ddChange = Ui.smallBtn("Αλλαγή φακέλου…");
        ddChange.addActionListener(e -> { dlg.dispose(); app.changeDataDir(app); });
        JButton ddReset = Ui.smallBtn("Επιστροφή στον προεπιλεγμένο");
        ddReset.setEnabled(!Main.isDefaultBaseDir() && Main.isMainUser());
        ddChange.setEnabled(Main.isMainUser());
        if (!Main.isMainUser()) ddChange.setToolTipText("Ο φάκελος αλλάζει από τον κύριο χρήστη");
        ddReset.addActionListener(e -> { dlg.dispose(); app.moveDataTo(Main.HOME, app); });
        ddBtns.add(ddChange); ddBtns.add(Box.createHorizontalStrut(8)); ddBtns.add(ddReset);
        ddBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        root.add(ddBtns); root.add(Ui.vgap(8));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setBackground(Theme.surface());
        btns.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,Theme.border()), new EmptyBorder(10,24,12,24)));
        JButton cancel = Ui.smallBtn("Ακύρωση"); cancel.addActionListener(e -> dlg.dispose());
        JButton save = Ui.primaryBtn("Αποθήκευση");
        save.addActionListener(e -> {
            String newTheme = switch (theme.getSelectedIndex()) { case 1 -> "dark"; case 2 -> "system"; default -> "light"; };
            boolean newDark = newTheme.equals("system") ? SystemTheme.isDark() : newTheme.equals("dark");
            float newScale = Fonts.SCALES[Math.max(0, fontSize.getSelectedIndex())];
            boolean visualChange = newDark != Theme.darkMode || accentPick[0] != Theme.accentIndex || newScale != Fonts.scale();
            if (newScale != Fonts.scale()) { Fonts.setScale(newScale); Theme.reloadFonts(); }
            Theme.themeMode = newTheme; Theme.darkMode = newDark; Theme.accentIndex = accentPick[0];
            try { goal.commitEdit(); } catch (java.text.ParseException ignored) {}
            Main.yearlyGoal = (Integer) goal.getValue();
            Main.tmdbKey = tmdbF.getText().trim(); Main.rawgKey = rawgF.getText().trim(); Main.googleBooksKey = gbooksF.getText().trim();
            Main.tmdbLang = lang.getSelectedIndex() == 1 ? "en-US" : "el-GR";
            MetadataLookup.castLimit = MetadataLookup.CAST_LIMITS[Math.max(0, castBox.getSelectedIndex())];
            app.savePrefs();
            dlg.dispose();
            if (visualChange) { app.setIconImages(AppIcon.all()); app.refreshTheme(); }
            else if (app.tabs != null && app.tabs.getSelectedIndex() == 1) app.refreshStats();
            app.showToast("Οι ρυθμίσεις αποθηκεύτηκαν", true);
        });
        btns.add(cancel); btns.add(save);
        JScrollPane sp = new JScrollPane(root, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.getViewport().setBackground(Theme.surface());
        JPanel content = new JPanel(new BorderLayout()); content.add(sp, BorderLayout.CENTER); content.add(btns, BorderLayout.SOUTH);
        dlg.setContentPane(content); app.bindEscape(dlg);
        dlg.setSize(540, 720); dlg.setLocationRelativeTo(app); dlg.setVisible(true);
    }
}
