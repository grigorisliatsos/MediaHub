import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Οθόνες χρηστών: επιλογή χρήστη στην εκκίνηση («Ποιος χρησιμοποιεί το MediaHub;»)
 * και διαχείριση (νέος, μετονομασία, κωδικός, χρώμα, διαγραφή).
 *
 * Χρησιμοποιεί μόνο τα στατικά χρώματα/γραμματοσειρές του {@link Theme}, γιατί η οθόνη
 * εισόδου ανοίγει πριν υπάρξει το κυρίως παράθυρο.
 */
public final class UserDialogs {

    private UserDialogs() {}

    // ── Avatar: αρχικα πανω σε κυκλο στο χρωμα του χρηστη ────────────────────
    public static Icon avatar(UserStore.User u, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(colorOf(u));
        g2.fill(new Ellipse2D.Float(0, 0, size, size));
        String[] w = u.getName().trim().split("\\s+");
        String ini = (w.length == 0 || w[0].isEmpty() ? "?" : w[0].substring(0, 1))
                + (w.length > 1 ? w[w.length - 1].substring(0, 1) : "");
        ini = ini.toUpperCase();
        g2.setColor(Color.WHITE);
        g2.setFont(Fonts.ui(Font.BOLD, Math.max(8, (int) (size * 0.38))));
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(ini, (size - fm.stringWidth(ini)) / 2, (size - fm.getHeight()) / 2 + fm.getAscent());
        g2.dispose();
        return new ImageIcon(img);
    }

    /** Μικρο λουκετο (ζωγραφιστο — το emoji λουκετου δεν υπαρχει σε ολες τις γραμματοσειρες). */
    public static Icon lockIcon(Color c, int size) {
        return new Icon() {
            public int getIconWidth()  { return size; }
            public int getIconHeight() { return size; }
            public void paintIcon(Component comp, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(c);
                float w = size, bodyTop = y + w * 0.45f;
                g2.setStroke(new BasicStroke(Math.max(1.2f, w / 9f)));
                g2.draw(new Arc2D.Float(x + w * 0.25f, y + w * 0.08f, w * 0.5f, w * 0.65f, 0, 180, Arc2D.OPEN));
                g2.draw(new Line2D.Float(x + w * 0.25f, y + w * 0.4f, x + w * 0.25f, bodyTop));
                g2.draw(new Line2D.Float(x + w * 0.75f, y + w * 0.4f, x + w * 0.75f, bodyTop));
                g2.fill(new RoundRectangle2D.Float(x + w * 0.12f, bodyTop, w * 0.76f, w * 0.52f, w * 0.18f, w * 0.18f));
                g2.dispose();
            }
        };
    }

    static Color colorOf(UserStore.User u) {
        return Theme.ACCENTS[Math.floorMod(u.getColor(), Theme.ACCENTS.length)];
    }

    // ── Οθονη επιλογης χρηστη ─────────────────────────────────────────────────

    /**
     * Δείχνει την επιλογή χρήστη και επιστρέφει αυτόν που μπήκε, ή null αν πατήθηκε «Έξοδος»/«Ακύρωση».
     * @param cancelLabel κείμενο του κουμπιού ακύρωσης («Έξοδος» στην εκκίνηση, «Ακύρωση» μέσα στην εφαρμογή)
     */
    public static UserStore.User login(Window owner, UserStore store, UserStore.User preselect, String cancelLabel) {
        JDialog dlg = new JDialog(owner, "MediaHub — Είσοδος", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setIconImages(AppIcon.all());
        UserStore.User[] chosen = {null};
        UserStore.User[] selected = {preselect != null ? preselect : store.lastUser()};

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.surface());
        root.setBorder(new EmptyBorder(28, 32, 22, 32));

        JPanel head = new JPanel(); head.setOpaque(false); head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Ποιος χρησιμοποιεί το MediaHub;");
        title.setFont(Theme.FONT_TITLE); title.setForeground(Theme.txt()); title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel sub = new JLabel("Κάθε χρήστης έχει τη δική του συλλογή, λίστες και ρυθμίσεις");
        sub.setFont(Theme.FONT_SMALL); sub.setForeground(Theme.txtMuted()); sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        head.add(title); head.add(Box.createVerticalStrut(4)); head.add(sub); head.add(Box.createVerticalStrut(22));
        root.add(head, BorderLayout.NORTH);

        JPanel tiles = new JPanel(new WrapLayout(FlowLayout.CENTER, 12, 12)); tiles.setOpaque(false);

        JPasswordField pw = passwordField();
        JLabel pwLabel = label("ΚΩΔΙΚΟΣ ΓΙΑ ");
        JLabel err = new JLabel(" "); err.setFont(Theme.FONT_SMALL); err.setForeground(Theme.danger());
        JPanel pwBox = new JPanel(new BorderLayout(0, 4)); pwBox.setOpaque(false);
        pwBox.add(pwLabel, BorderLayout.NORTH); pwBox.add(pw, BorderLayout.CENTER); pwBox.add(err, BorderLayout.SOUTH);
        pwBox.setBorder(new EmptyBorder(6, 60, 0, 60));

        Runnable[] submit = new Runnable[1];
        Runnable updateSelection = () -> {
            for (Component c : tiles.getComponents()) c.repaint();
            boolean needPw = selected[0].hasPassword();
            pwBox.setVisible(needPw);
            pwLabel.setText("ΚΩΔΙΚΟΣ ΓΙΑ " + selected[0].getName().toUpperCase());
            pw.setText(""); err.setText(" ");
            if (needPw) SwingUtilities.invokeLater(pw::requestFocusInWindow);
            dlg.pack();
        };
        for (UserStore.User u : store.all()) {
            JComponent tile = userTile(u, () -> selected[0] == u);
            tile.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    boolean same = selected[0] == u;
                    selected[0] = u; updateSelection.run();
                    // διπλο κλικ (ή δευτερο κλικ) σε χρηστη χωρις κωδικο = εισοδος
                    if ((e.getClickCount() >= 2 || same) && !u.hasPassword()) submit[0].run();
                }
            });
            tiles.add(tile);
        }
        JPanel center = new JPanel(new BorderLayout()); center.setOpaque(false);
        center.add(tiles, BorderLayout.CENTER); center.add(pwBox, BorderLayout.SOUTH);
        root.add(center, BorderLayout.CENTER);

        JButton cancel = Ui.smallBtn(cancelLabel);
        JButton ok = Ui.primaryBtn("Είσοδος");
        submit[0] = () -> {
            UserStore.User u = selected[0];
            char[] p = pw.getPassword();
            try {
                if (!store.checkPassword(u, p)) {
                    err.setText("Λάθος κωδικός");
                    pw.selectAll(); pw.requestFocusInWindow();
                    shake(dlg);
                    return;
                }
            } finally { Arrays.fill(p, '\0'); }
            chosen[0] = u; dlg.dispose();
        };
        ok.addActionListener(e -> submit[0].run());
        pw.addActionListener(e -> submit[0].run());
        cancel.addActionListener(e -> dlg.dispose());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setOpaque(false);
        btns.setBorder(new EmptyBorder(18, 0, 0, 0));
        btns.add(cancel); btns.add(ok);
        root.add(btns, BorderLayout.SOUTH);

        dlg.getRootPane().setDefaultButton(ok);
        dlg.getRootPane().registerKeyboardAction(e -> dlg.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        // βελακια αριστερα/δεξια αλλαζουν χρηστη
        java.util.List<UserStore.User> list = store.all();
        dlg.getRootPane().registerKeyboardAction(e -> { int i = list.indexOf(selected[0]); selected[0] = list.get(Math.floorMod(i - 1, list.size())); updateSelection.run(); },
                KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dlg.getRootPane().registerKeyboardAction(e -> { int i = list.indexOf(selected[0]); selected[0] = list.get(Math.floorMod(i + 1, list.size())); updateSelection.run(); },
                KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        dlg.setContentPane(root);
        dlg.setResizable(false);
        updateSelection.run();
        dlg.setMinimumSize(new Dimension(460, 0));
        dlg.pack();
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
        return chosen[0];
    }

    // Κουτι χρηστη: μεγαλο avatar, ονομα, λουκετο αν εχει κωδικο. Το επιλεγμενο εχει περιγραμμα στο χρωμα του.
    private static JComponent userTile(UserStore.User u, java.util.function.BooleanSupplier isSelected) {
        JPanel t = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean sel = isSelected.getAsBoolean();
                g2.setColor(sel ? Theme.surface2() : Theme.surface());
                g2.fill(new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2, 16, 16));
                g2.setColor(sel ? colorOf(u) : Theme.border());
                g2.setStroke(new BasicStroke(sel ? 2f : 1f));
                g2.draw(new RoundRectangle2D.Float(1, 1, getWidth() - 3, getHeight() - 3, 16, 16));
                g2.dispose();
            }
        };
        t.setOpaque(false);
        t.setLayout(new BoxLayout(t, BoxLayout.Y_AXIS));
        t.setBorder(new EmptyBorder(14, 10, 12, 10));
        t.setPreferredSize(new Dimension(118, 132));
        JLabel av = new JLabel(avatar(u, 64)); av.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel nm = new JLabel("<html><div style='text-align:center;width:90px'>" + esc(u.getName()) + "</div></html>");
        nm.setFont(Theme.FONT_CARD); nm.setForeground(Theme.txt()); nm.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel lock = new JLabel(u.hasPassword() ? "με κωδικό" : " ");
        if (u.hasPassword()) { lock.setIcon(lockIcon(Theme.txtMuted(), 11)); lock.setIconTextGap(4); }
        lock.setFont(Theme.FONT_SMALL); lock.setForeground(Theme.txtMuted()); lock.setAlignmentX(Component.CENTER_ALIGNMENT);
        t.add(av); t.add(Box.createVerticalStrut(8)); t.add(nm); t.add(Box.createVerticalStrut(2)); t.add(lock);
        t.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return t;
    }

    // ── Διαχειριση χρηστων ───────────────────────────────────────────────────

    /**
     * @param current  ο χρήστης που είναι συνδεδεμένος τώρα (δεν μπορεί να διαγραφεί)
     * @param onSwitch καλείται όταν ο χρήστης ζητήσει «Μετάβαση» σε άλλο προφίλ (ο κωδικός έχει ήδη ελεγχθεί)
     * @param onChanged καλείται μετά από κάθε αλλαγή (π.χ. μετονομασία του τρέχοντα -> ανανέωση πλαϊνής στήλης)
     */
    public static void manage(Window owner, UserStore store, UserStore.User current,
                              Consumer<UserStore.User> onSwitch, Runnable onChanged) {
        JDialog dlg = new JDialog(owner, "Χρήστες", Dialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Theme.surface());
        root.setBorder(new EmptyBorder(22, 24, 16, 24));

        JPanel head = new JPanel(); head.setOpaque(false); head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Χρήστες"); title.setFont(Theme.FONT_TITLE); title.setForeground(Theme.txt());
        JLabel info = new JLabel("<html><div style='width:430px'>Κάθε χρήστης έχει δική του συλλογή, πρόσωπα, λίστες, εικόνες και ρυθμίσεις. "
                + "Ο κωδικός προστατεύει την είσοδο στην εφαρμογή — δεν κρυπτογραφεί τα αρχεία στον δίσκο.</div></html>");
        info.setFont(Theme.FONT_SMALL); info.setForeground(Theme.txtMuted());
        head.add(title); head.add(Box.createVerticalStrut(4)); head.add(info); head.add(Box.createVerticalStrut(14));
        root.add(head, BorderLayout.NORTH);

        JPanel rows = new JPanel(); rows.setOpaque(false); rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            rows.removeAll();
            for (UserStore.User u : store.all()) {
                rows.add(userRow(dlg, store, u, u == current, () -> { rebuild[0].run(); onChanged.run(); },
                        target -> { dlg.dispose(); onSwitch.accept(target); }));
                rows.add(Box.createVerticalStrut(8));
            }
            rows.revalidate(); rows.repaint();
            dlg.pack();
        };
        JScrollPane sp = new JScrollPane(rows, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.setOpaque(false); sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        root.add(sp, BorderLayout.CENTER);

        JButton add = Ui.primaryBtn("+  Νέος χρήστης");
        add.addActionListener(e -> {
            String[] np = askNewUser(dlg, store);
            if (np == null) return;
            try {
                char[] pass = np[1].toCharArray();
                store.add(np[0], pass);
                Arrays.fill(pass, '\0');
                rebuild[0].run(); onChanged.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, "Δεν δημιουργήθηκε ο χρήστης: " + ex.getMessage(), "Χρήστες", JOptionPane.ERROR_MESSAGE);
            }
        });
        JButton close = Ui.smallBtn("Κλείσιμο"); close.addActionListener(e -> dlg.dispose());
        JPanel btns = new JPanel(new BorderLayout()); btns.setOpaque(false); btns.setBorder(new EmptyBorder(14, 0, 0, 0));
        btns.add(add, BorderLayout.WEST); btns.add(close, BorderLayout.EAST);
        root.add(btns, BorderLayout.SOUTH);

        dlg.getRootPane().registerKeyboardAction(e -> dlg.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dlg.setContentPane(root);
        rebuild[0].run();
        dlg.setMinimumSize(new Dimension(560, 300));
        dlg.pack();
        if (dlg.getHeight() > 620) dlg.setSize(dlg.getWidth(), 620);
        dlg.setLocationRelativeTo(owner);
        dlg.setVisible(true);
    }

    private static JPanel userRow(JDialog dlg, UserStore store, UserStore.User u, boolean isCurrent,
                                  Runnable changed, Consumer<UserStore.User> switchTo) {
        JPanel row = new JPanel(new BorderLayout(12, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.border());
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1.5f, getHeight() - 1.5f, 12, 12));
                g2.dispose();
            }
        };
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(10, 12, 10, 12));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));

        // κλικ στο avatar = αλλαγη χρωματος
        JLabel av = new JLabel(avatar(u, 40));
        av.setToolTipText("Κλικ για αλλαγή χρώματος");
        av.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        av.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { store.setColor(u, u.getColor() + 1); changed.run(); }
        });
        row.add(av, BorderLayout.WEST);

        StringBuilder badges = new StringBuilder();
        if (isCurrent) badges.append("<span style='color:").append(Fmt.hex(colorOf(u))).append("'>τρέχων</span>");
        if (u.isMain()) badges.append(badges.length() > 0 ? " &nbsp;·&nbsp; " : "").append("κύριος");
        badges.append(badges.length() > 0 ? " &nbsp;·&nbsp; " : "").append(u.hasPassword() ? "με κωδικό" : "χωρίς κωδικό");
        JLabel txt = new JLabel("<html><b>" + esc(u.getName()) + "</b><br><span style='color:" + Fmt.hex(Theme.txtMuted())
                + "'>" + badges + "</span></html>");
        txt.setFont(Theme.FONT_BODY); txt.setForeground(Theme.txt());
        row.add(txt, BorderLayout.CENTER);

        JPanel acts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4)); acts.setOpaque(false);
        if (!isCurrent) {
            JButton go = Ui.smallBtn("Μετάβαση");
            go.addActionListener(e -> { if (verify(dlg, store, u, "Μετάβαση στον χρήστη")) switchTo.accept(u); });
            acts.add(go);
        }
        JButton ren = Ui.smallBtn("Μετονομασία");
        ren.addActionListener(e -> {
            String n = askName(dlg, "Μετονομασία χρήστη", u.getName(), store, u);
            if (n != null) { store.rename(u, n); changed.run(); }
        });
        acts.add(ren);
        JButton pwB = Ui.smallBtn(u.hasPassword() ? "Κωδικός…" : "Ορισμός κωδικού");
        pwB.addActionListener(e -> {
            if (u.hasPassword() && !verify(dlg, store, u, "Τρέχων κωδικός")) return;
            char[] np = askNewPassword(dlg, u);
            if (np == null) return;
            store.setPassword(u, np);
            Arrays.fill(np, '\0');
            changed.run();
        });
        acts.add(pwB);
        if (!u.isMain() && !isCurrent) {
            JButton del = Ui.smallBtn("Διαγραφή");
            del.setForeground(Theme.danger());
            del.addActionListener(e -> {
                int c = JOptionPane.showConfirmDialog(dlg,
                        "Να διαγραφεί ο χρήστης «" + u.getName() + "»;\n\n"
                        + "Ο φάκελός του δεν σβήνεται οριστικά: μετονομάζεται σε _deleted_…\n"
                        + "μέσα στο " + UserStore.USERS_DIR + ", ώστε να μπορεί να ανακτηθεί.",
                        "Διαγραφή χρήστη", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
                if (c != JOptionPane.OK_OPTION) return;
                if (!verify(dlg, store, u, "Κωδικός του χρήστη")) return;
                try { store.remove(u); changed.run(); }
                catch (Exception ex) { JOptionPane.showMessageDialog(dlg, "Η διαγραφή απέτυχε: " + ex.getMessage(), "Χρήστες", JOptionPane.ERROR_MESSAGE); }
            });
            acts.add(del);
        }
        row.add(acts, BorderLayout.EAST);
        return row;
    }

    /** Ζητά τον κωδικό του χρήστη (αν έχει) και επιστρέφει true αν είναι σωστός. */
    public static boolean verify(Component parent, UserStore store, UserStore.User u, String title) {
        if (!u.hasPassword()) return true;
        for (int attempt = 0; attempt < 3; attempt++) {
            JPasswordField pf = passwordField();
            JPanel p = new JPanel(new BorderLayout(0, 6));
            p.add(new JLabel(attempt == 0 ? "Κωδικός για «" + u.getName() + "»:" : "Λάθος κωδικός. Δοκίμασε ξανά:"), BorderLayout.NORTH);
            p.add(pf, BorderLayout.CENTER);
            if (!showFocused(parent, p, pf, title)) return false;
            char[] pw = pf.getPassword();
            try { if (store.checkPassword(u, pw)) return true; }
            finally { Arrays.fill(pw, '\0'); }
        }
        JOptionPane.showMessageDialog(parent, "Λάθος κωδικός.", title, JOptionPane.ERROR_MESSAGE);
        return false;
    }

    // Νεος κωδικος δυο φορες· κενα πεδια = αφαιρεση κωδικου (με επιβεβαιωση)
    private static char[] askNewPassword(Component parent, UserStore.User u) {
        while (true) {
            JPasswordField a = passwordField(), b = passwordField();
            JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
            p.add(new JLabel("Νέος κωδικός για «" + u.getName() + "»:")); p.add(a);
            p.add(new JLabel("Επανάληψη:")); p.add(b);
            JLabel hint = new JLabel(u.hasPassword() ? "Άφησε τα πεδία κενά για αφαίρεση του κωδικού." : " ");
            hint.setFont(Theme.FONT_SMALL); p.add(hint);
            if (!showFocused(parent, p, a, "Κωδικός")) return null;
            char[] x = a.getPassword(), y = b.getPassword();
            if (!Arrays.equals(x, y)) {
                JOptionPane.showMessageDialog(parent, "Οι δύο κωδικοί δεν ταιριάζουν.", "Κωδικός", JOptionPane.WARNING_MESSAGE);
                Arrays.fill(x, '\0'); Arrays.fill(y, '\0');
                continue;
            }
            Arrays.fill(y, '\0');
            if (x.length == 0) {
                if (!u.hasPassword()) return null;
                int c = JOptionPane.showConfirmDialog(parent, "Να αφαιρεθεί ο κωδικός;", "Κωδικός", JOptionPane.YES_NO_OPTION);
                return c == JOptionPane.YES_OPTION ? new char[0] : null;
            }
            return x;
        }
    }

    // {ονομα, κωδικος("" = χωρις)} ή null
    private static String[] askNewUser(Component parent, UserStore store) {
        while (true) {
            JTextField name = new JTextField(18);
            JPasswordField a = passwordField(), b = passwordField();
            JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
            p.add(new JLabel("Όνομα:")); p.add(name);
            p.add(new JLabel("Κωδικός (προαιρετικός):")); p.add(a);
            p.add(new JLabel("Επανάληψη κωδικού:")); p.add(b);
            if (!showFocused(parent, p, name, "Νέος χρήστης")) return null;
            String n = name.getText().trim();
            char[] x = a.getPassword(), y = b.getPassword();
            try {
                if (n.isEmpty()) { JOptionPane.showMessageDialog(parent, "Γράψε ένα όνομα.", "Νέος χρήστης", JOptionPane.WARNING_MESSAGE); continue; }
                if (store.nameTaken(n, null)) { JOptionPane.showMessageDialog(parent, "Υπάρχει ήδη χρήστης με αυτό το όνομα.", "Νέος χρήστης", JOptionPane.WARNING_MESSAGE); continue; }
                if (!Arrays.equals(x, y)) { JOptionPane.showMessageDialog(parent, "Οι δύο κωδικοί δεν ταιριάζουν.", "Νέος χρήστης", JOptionPane.WARNING_MESSAGE); continue; }
                return new String[]{n, new String(x)};
            } finally { Arrays.fill(x, '\0'); Arrays.fill(y, '\0'); }
        }
    }

    private static String askName(Component parent, String title, String initial, UserStore store, UserStore.User except) {
        while (true) {
            JTextField f = new JTextField(initial, 18);
            JPanel p = new JPanel(new BorderLayout(0, 6)); p.add(new JLabel("Όνομα:"), BorderLayout.NORTH); p.add(f, BorderLayout.CENTER);
            if (!showFocused(parent, p, f, title)) return null;
            String n = f.getText().trim();
            if (n.isEmpty() || n.equals(except == null ? null : except.getName())) return null;
            if (store.nameTaken(n, except)) { JOptionPane.showMessageDialog(parent, "Υπάρχει ήδη χρήστης με αυτό το όνομα.", title, JOptionPane.WARNING_MESSAGE); continue; }
            return n;
        }
    }

    // JOptionPane που δινει το focus στο πεδιο (αλλιως ο χρηστης πρεπει να κανει κλικ πριν γραψει)
    private static boolean showFocused(Component parent, JComponent content, JComponent focus, String title) {
        JOptionPane op = new JOptionPane(content, JOptionPane.PLAIN_MESSAGE, JOptionPane.OK_CANCEL_OPTION);
        JDialog d = op.createDialog(parent, title);
        d.addWindowFocusListener(new WindowAdapter() {
            @Override public void windowGainedFocus(WindowEvent e) { focus.requestFocusInWindow(); }
        });
        if (focus instanceof JTextField tf) tf.addActionListener(e -> op.setValue(JOptionPane.OK_OPTION));
        d.setVisible(true);
        d.dispose();
        return Integer.valueOf(JOptionPane.OK_OPTION).equals(op.getValue());
    }

    // ── Μικρα βοηθητικα ──────────────────────────────────────────────────────
    private static void shake(Window w) {
        Point o = w.getLocation();
        int[] step = {0};
        javax.swing.Timer t = new javax.swing.Timer(18, null);
        t.addActionListener(e -> {
            int dx = (int) (Math.sin(step[0] * 1.6) * 8 * (1 - step[0] / 12.0));
            w.setLocation(o.x + dx, o.y);
            if (++step[0] > 12) { t.stop(); w.setLocation(o); }
        });
        t.start();
    }

    private static JPasswordField passwordField() {
        JPasswordField f = new JPasswordField(18);
        f.setFont(Theme.FONT_BODY); f.setBackground(Theme.surface2()); f.setForeground(Theme.txt()); f.setCaretColor(Theme.txt());
        f.setBorder(new CompoundBorder(new LineBorder(Theme.border(), 1, true), new EmptyBorder(6, 8, 6, 8)));
        return f;
    }

    private static JLabel label(String t) {
        JLabel l = new JLabel(t); l.setFont(Theme.FONT_LABEL); l.setForeground(Theme.txtMuted()); return l;
    }

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
