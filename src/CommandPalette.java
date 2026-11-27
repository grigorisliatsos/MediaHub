import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.regex.*;

/**
 * Command palette (Ctrl+K): ένα πεδίο για όλα.
 *   - εντολές της εφαρμογής (θέμα, προβολή, Wrapped, ρυθμίσεις …)
 *   - αναζήτηση καταχώρησης και άνοιγμά της
 *   - γρήγορη προσθήκη με σύνταξη:  β: Ζορμπάς, Καζαντζάκης, 1946 ★5 #κλασικά
 *     (τ: ταινία · σ: σειρά · β: βιβλίο · π: παιχνίδι — ή m: s: b: g:)
 */
public class CommandPalette {

    /** Μια εντολή της εφαρμογής. */
    public record Command(String label, String shortcut, String keywords, Runnable action) {}

    /** Αποτέλεσμα ανάλυσης της σύνταξης γρήγορης προσθήκης. */
    public record QuickAdd(String type, String title, String person, int year, int rating, List<String> tags) {
        String typeName() {
            return switch (type) { case "movie" -> "ταινίας"; case "series" -> "σειράς"; case "book" -> "βιβλίου"; default -> "παιχνιδιού"; };
        }
    }

    private static final Pattern PREFIX = Pattern.compile("^\\s*([^:\\s]{1,9})\\s*:\\s*(.*)$");

    /** Αναλύει «β: Τίτλος, Πρόσωπο, Έτος ★4 #tag». null αν το κείμενο δεν είναι γρήγορη προσθήκη. */
    public static QuickAdd parse(String text) {
        Matcher m = PREFIX.matcher(text == null ? "" : text);
        if (!m.matches()) return null;
        String type = switch (Main.norm(m.group(1))) {
            case "τ", "ταινια", "m", "movie", "film" -> "movie";
            case "σ", "σειρα", "s", "series", "tv" -> "series";
            case "β", "βιβλιο", "b", "book" -> "book";
            case "π", "παιχνιδι", "g", "game" -> "game";
            default -> null;
        };
        if (type == null) return null;
        String rest = m.group(2);
        int rating = 0;
        Matcher rm = Pattern.compile("(?:★|\\*)\\s*([1-5])|(★{1,5})").matcher(rest);
        if (rm.find()) {
            rating = rm.group(1) != null ? Integer.parseInt(rm.group(1)) : rm.group(2).length();
            rest = rest.substring(0, rm.start()) + rest.substring(rm.end());
        }
        List<String> tags = new ArrayList<>();
        Matcher tm = Pattern.compile("#([\\p{L}\\p{N}_-]+)").matcher(rest);
        while (tm.find()) tags.add(tm.group(1));
        rest = rest.replaceAll("#[\\p{L}\\p{N}_-]+", "").trim();
        String[] parts = rest.split(",");
        String title = parts[0].trim(), person = "";
        int year = 0;
        List<String> others = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.matches("\\d{4}")) year = Integer.parseInt(p); else if (!p.isEmpty()) others.add(p);
        }
        if (year == 0) {   // «Ζορμπάς 1946» χωρις κομμα: το ετος στο τελος του τιτλου
            Matcher ym = Pattern.compile("^(.*?)\\s+(\\d{4})$").matcher(title);
            if (ym.matches()) { title = ym.group(1).trim(); year = Integer.parseInt(ym.group(2)); }
        }
        person = String.join(", ", others);
        return new QuickAdd(type, title, person, year, rating, tags);
    }

    // ── Παραθυρο ─────────────────────────────────────────────────────────────
    static void open(Main app, List<Command> commands) {
        JDialog d = new JDialog(app, "Γρήγορες εντολές", true);
        d.setUndecorated(true);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.surface());
        root.setBorder(new LineBorder(Theme.border(), 1, true));

        JTextField field = new JTextField();
        field.setFont(Fonts.ui(Font.PLAIN, 17));
        field.setBackground(Theme.surface()); field.setForeground(Theme.txt()); field.setCaretColor(Theme.txt());
        field.setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.border()), new EmptyBorder(14, 16, 14, 16)));

        DefaultListModel<Object> model = new DefaultListModel<>();
        JList<Object> list = new JList<>(model);
        list.setBackground(Theme.surface());
        list.setFocusable(false);
        list.setCellRenderer((l, v, idx, sel, foc) -> {
            JPanel r = new JPanel(new BorderLayout(10, 0));
            r.setBorder(new EmptyBorder(8, 16, 8, 16));
            r.setBackground(sel ? Theme.accentSoft() : Theme.surface());
            JLabel main = new JLabel(), side = new JLabel();
            main.setFont(Theme.FONT_BODY); main.setForeground(sel ? Theme.accent() : Theme.txt());
            side.setFont(Theme.FONT_SMALL); side.setForeground(Theme.txtMuted());
            if (v instanceof Command c) {
                main.setText(c.label()); side.setText(c.shortcut() == null ? "" : c.shortcut());
            } else if (v instanceof MediaItem it) {
                main.setText("<html>" + esc(it.getTitle()) + (it.getYear() > 0 ? " <span style='color:" + hex(Theme.txtMuted()) + "'>(" + it.getYear() + ")</span>" : "") + "</html>");
                side.setText(Fmt.typeLabel(it) + "  ·  άνοιγμα");
            } else if (v instanceof QuickAdd q) {
                StringBuilder b = new StringBuilder("<html><b>+ Προσθήκη " + q.typeName() + ":</b> «" + esc(q.title()) + "»");
                if (!q.person().isEmpty()) b.append(" · ").append(esc(q.person()));
                if (q.year() > 0) b.append(" · ").append(q.year());
                if (q.rating() > 0) b.append(" · ").append("★".repeat(q.rating()));
                for (String t : q.tags()) b.append(" #").append(esc(t));
                main.setText(b.append("</html>").toString());
                side.setText("Enter");
                r.setToolTipText("Enter: προσθήκη · Shift+Enter: προσθήκη και επεξεργασία");
            } else {
                main.setText(String.valueOf(v)); main.setFont(Theme.FONT_SMALL); main.setForeground(Theme.txtMuted());
                r.setBackground(Theme.surface());
            }
            r.add(main, BorderLayout.CENTER); r.add(side, BorderLayout.EAST);
            return r;
        });

        String hint = "Συμβουλή: «β: Ζορμπάς, Καζαντζάκης, 1946 ★5 #κλασικά» — τ: ταινία · σ: σειρά · β: βιβλίο · π: παιχνίδι";
        Runnable update = () -> {
            model.clear();
            String text = field.getText();
            QuickAdd qa = parse(text);
            if (qa != null) {
                if (!qa.title().isEmpty()) model.addElement(qa);
                else model.addElement("Γράψε τον τίτλο μετά την άνω-κάτω τελεία…");
            } else {
                String q = Main.norm(text);
                for (Command c : commands)
                    if (q.isEmpty() || Main.norm(c.label() + " " + c.keywords()).contains(q)) model.addElement(c);
                if (!q.isEmpty()) {
                    int n = 0;
                    for (MediaItem it : app.items())
                        if (Main.norm(it.getTitle()).contains(q) && n++ < 8) model.addElement(it);
                }
                if (model.isEmpty()) model.addElement("Δεν βρέθηκε κάτι — για νέα καταχώρηση γράψε π.χ. «τ: " + text.trim() + "»");
                if (q.isEmpty()) model.addElement(hint);
            }
            for (int i = 0; i < model.size(); i++) if (!(model.get(i) instanceof String)) { list.setSelectedIndex(i); break; }
        };
        java.util.function.BiConsumer<Object, Boolean> run = (v, shift) -> {
            if (v == null || v instanceof String) return;
            d.dispose();
            SwingUtilities.invokeLater(() -> {
                if (v instanceof Command c) c.action().run();
                else if (v instanceof MediaItem it) app.openViewDialog(it);
                else if (v instanceof QuickAdd q) app.quickAdd(q, shift);
            });
        };
        field.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { update.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { update.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) {}
        });
        InputMap im = field.getInputMap(); ActionMap am = field.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "down");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "up");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "go");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.SHIFT_DOWN_MASK), "goShift");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        am.put("down", act(() -> moveSel(list, model, 1)));
        am.put("up", act(() -> moveSel(list, model, -1)));
        am.put("go", act(() -> run.accept(list.getSelectedValue(), false)));
        am.put("goShift", act(() -> run.accept(list.getSelectedValue(), true)));
        am.put("close", act(d::dispose));
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int i = list.locationToIndex(e.getPoint());
                if (i >= 0) run.accept(model.get(i), e.isShiftDown());
            }
        });
        d.addWindowFocusListener(new WindowAdapter() { @Override public void windowLostFocus(WindowEvent e) { d.dispose(); } });

        JScrollPane sp = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setPreferredSize(new Dimension(660, 360));
        root.add(field, BorderLayout.NORTH); root.add(sp, BorderLayout.CENTER);
        d.setContentPane(root);
        d.pack();
        Point p = app.getLocationOnScreen();
        d.setLocation(p.x + (app.getWidth() - d.getWidth()) / 2, p.y + 90);
        update.run();
        d.setVisible(true);
    }

    private static void moveSel(JList<Object> list, DefaultListModel<Object> model, int dir) {
        int i = list.getSelectedIndex();
        for (int k = 0; k < model.size(); k++) {
            i = (i + dir + model.size()) % model.size();
            if (!(model.get(i) instanceof String)) { list.setSelectedIndex(i); list.ensureIndexIsVisible(i); return; }
        }
    }
    private static AbstractAction act(Runnable r) { return new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } }; }
    private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    private static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }
}
