import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tab «Λίστες»: προσωπικές κατατάξεις («Top 10 μου») και tier lists (S/A/B/C/D),
 * με αναδιάταξη μέσω drag & drop. Τα δεδομένα αποθηκεύονται στο ListStore.
 */
public class ListsPanel extends JPanel {

    private static final Color[] TIER_COLORS = {
            new Color(239, 68, 68), new Color(249, 115, 22), new Color(234, 179, 8), new Color(34, 197, 94), new Color(59, 130, 246)};

    private final Main app;
    private final ListStore store;
    private final DefaultListModel<ListStore.UserList> listsModel = new DefaultListModel<>();
    private final JList<ListStore.UserList> listsView = new JList<>(listsModel);
    private final JPanel editor = new JPanel(new BorderLayout());
    private Map<String, MediaItem> byId = new HashMap<>();

    public ListsPanel(Main app, ListStore store) {
        super(new BorderLayout());
        this.app = app; this.store = store;
        setBackground(Theme.bg());

        // ── Αριστερα: οι λιστες ──
        JPanel left = new JPanel(new BorderLayout(0, 8));
        left.setBackground(Theme.surface());
        left.setBorder(new CompoundBorder(new MatteBorder(0, 0, 0, 1, Theme.border()), new EmptyBorder(14, 12, 12, 12)));
        left.setPreferredSize(new Dimension(230, 0));
        JLabel h = new JLabel("Οι λίστες μου"); h.setFont(Fonts.ui(Font.BOLD, 14)); h.setForeground(Theme.txt());
        left.add(h, BorderLayout.NORTH);
        listsView.setBackground(Theme.surface());
        listsView.setFixedCellHeight(46);
        listsView.setCellRenderer((l, v, idx, sel, foc) -> {
            JPanel p = new JPanel(new BorderLayout(8, 0));
            p.setBorder(new EmptyBorder(6, 10, 6, 10));
            p.setBackground(sel ? Theme.accentSoft() : Theme.surface());
            JLabel n = new JLabel(v.name); n.setFont(sel ? Theme.FONT_CARD : Theme.FONT_BODY); n.setForeground(sel ? Theme.accent() : Theme.txt());
            JLabel k = new JLabel((v.isTier() ? "Tier list" : "Κατάταξη") + " · " + v.size());
            k.setFont(Theme.FONT_SMALL); k.setForeground(Theme.txtMuted());
            JPanel t = new JPanel(new GridLayout(2, 1)); t.setOpaque(false); t.add(n); t.add(k);
            p.add(t, BorderLayout.CENTER);
            return p;
        });
        listsView.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) showEditor(); });
        listsView.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isRightMouseButton(e)) return;
                int i = listsView.locationToIndex(e.getPoint());
                if (i < 0) return;
                listsView.setSelectedIndex(i);
                JPopupMenu m = new JPopupMenu();
                m.add(Ui.menuItem("Μετονομασία…", null, () -> rename(listsView.getSelectedValue())));
                m.add(Ui.menuItem("Διαγραφή λίστας", null, () -> delete(listsView.getSelectedValue())));
                m.show(listsView, e.getX(), e.getY());
            }
        });
        JScrollPane lsp = new JScrollPane(listsView); lsp.setBorder(BorderFactory.createEmptyBorder());
        left.add(lsp, BorderLayout.CENTER);
        JPanel newBtns = new JPanel(new GridLayout(2, 1, 0, 6)); newBtns.setOpaque(false);
        JButton nr = Ui.smallBtn("+ Νέα κατάταξη"); nr.addActionListener(e -> createList(false));
        JButton nt = Ui.smallBtn("+ Νέα tier list"); nt.addActionListener(e -> createList(true));
        newBtns.add(nr); newBtns.add(nt);
        left.add(newBtns, BorderLayout.SOUTH);

        editor.setBackground(Theme.bg());
        add(left, BorderLayout.WEST);
        add(editor, BorderLayout.CENTER);
        refresh();
    }

    /** Ξαναδιαβάζει τη συλλογή (π.χ. μετά από αλλαγές) και ξαναχτίζει την εμφάνιση. */
    public void refresh() {
        byId = app.items().stream().collect(Collectors.toMap(MediaItem::getId, i -> i, (a, b) -> a));
        ListStore.UserList sel = listsView.getSelectedValue();
        listsModel.clear();
        for (ListStore.UserList l : store.all()) listsModel.addElement(l);
        if (sel != null && store.all().contains(sel)) listsView.setSelectedValue(sel, true);
        else if (!listsModel.isEmpty()) listsView.setSelectedIndex(0);
        showEditor();
    }

    void selectList(ListStore.UserList l) { listsView.setSelectedValue(l, true); }

    private void createList(boolean tier) {
        String name = (String) JOptionPane.showInputDialog(this, "Όνομα λίστας:", tier ? "Νέα tier list" : "Νέα κατάταξη",
                JOptionPane.PLAIN_MESSAGE, null, null, tier ? "Tier list ταινιών" : "Top 10 μου");
        if (name == null || name.isBlank()) return;
        ListStore.UserList l = store.create(name.trim(), tier);
        refresh(); listsView.setSelectedValue(l, true);
        addItems(l);
    }
    private void rename(ListStore.UserList l) {
        if (l == null) return;
        String n = (String) JOptionPane.showInputDialog(this, "Νέο όνομα:", "Μετονομασία", JOptionPane.PLAIN_MESSAGE, null, null, l.name);
        if (n != null && !n.isBlank()) { l.name = n.trim(); store.save(); refresh(); }
    }
    private void delete(ListStore.UserList l) {
        if (l == null) return;
        int c = JOptionPane.showConfirmDialog(this, "Να διαγραφεί η λίστα «" + l.name + "»;\n(Οι καταχωρήσεις μένουν στη συλλογή.)",
                "Διαγραφή λίστας", JOptionPane.OK_CANCEL_OPTION);
        if (c == JOptionPane.OK_OPTION) { store.delete(l); refresh(); }
    }

    // ── Επεξεργαστης της επιλεγμενης λιστας ───────────────────────────────────
    private void showEditor() {
        editor.removeAll();
        ListStore.UserList l = listsView.getSelectedValue();
        if (l == null) { editor.add(emptyState(), BorderLayout.CENTER); editor.revalidate(); editor.repaint(); return; }

        JPanel head = new JPanel(new BorderLayout(10, 0)); head.setBackground(Theme.surface());
        head.setBorder(new CompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.border()), new EmptyBorder(12, 18, 12, 18)));
        JLabel title = new JLabel(l.name); title.setFont(Fonts.ui(Font.BOLD, 18)); title.setForeground(Theme.txt());
        JLabel sub = new JLabel(l.isTier() ? "Σύρε τα εξώφυλλα ανάμεσα στις βαθμίδες · διπλό κλικ για προβολή · δεξί κλικ για αφαίρεση"
                : "Σύρε για να αλλάξεις σειρά · Alt+↑/↓ μετακίνηση · Delete αφαίρεση · διπλό κλικ για προβολή");
        sub.setFont(Theme.FONT_SMALL); sub.setForeground(Theme.txtMuted());
        JPanel tt = new JPanel(new GridLayout(2, 1)); tt.setOpaque(false); tt.add(title); tt.add(sub);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); btns.setOpaque(false);
        JButton add = Ui.primaryBtn("+ Προσθήκη"); add.setFont(Fonts.ui(Font.BOLD, 12)); add.setBorder(new EmptyBorder(6, 14, 6, 14));
        add.addActionListener(e -> addItems(l));
        JButton copy = Ui.smallBtn("Αντιγραφή ως κείμενο"); copy.addActionListener(e -> copyAsText(l));
        JButton ren = Ui.smallBtn("Μετονομασία"); ren.addActionListener(e -> rename(l));
        JButton del = Ui.smallBtn("Διαγραφή"); del.setForeground(Theme.danger()); del.addActionListener(e -> delete(l));
        btns.add(del); btns.add(ren); btns.add(copy); btns.add(add);
        head.add(tt, BorderLayout.CENTER); head.add(btns, BorderLayout.EAST);
        editor.add(head, BorderLayout.NORTH);
        editor.add(l.isTier() ? tierEditor(l) : rankEditor(l), BorderLayout.CENTER);
        editor.revalidate(); editor.repaint();
    }

    private JComponent emptyState() {
        JPanel p = new JPanel(new GridBagLayout()); p.setBackground(Theme.bg());
        JPanel in = new JPanel(); in.setOpaque(false); in.setLayout(new BoxLayout(in, BoxLayout.Y_AXIS));
        JLabel a = new JLabel("Φτιάξε την πρώτη σου λίστα"); a.setFont(Fonts.ui(Font.BOLD, 16)); a.setForeground(Theme.txt());
        JLabel b = new JLabel("Μια κατάταξη («Top 10 ταινίες μου») ή μια tier list S/A/B/C/D."); b.setFont(Theme.FONT_BODY); b.setForeground(Theme.txtMuted());
        a.setAlignmentX(CENTER_ALIGNMENT); b.setAlignmentX(CENTER_ALIGNMENT);
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0)); bt.setOpaque(false);
        JButton r = Ui.primaryBtn("+ Νέα κατάταξη"); r.addActionListener(e -> createList(false));
        JButton t = Ui.smallBtn("+ Νέα tier list"); t.addActionListener(e -> createList(true));
        bt.add(r); bt.add(t);
        in.add(a); in.add(Box.createVerticalStrut(6)); in.add(b); in.add(Box.createVerticalStrut(16)); in.add(bt);
        p.add(in);
        return p;
    }

    // ── Καταταξη: JList με drag & drop αναδιαταξη ─────────────────────────────
    private JComponent rankEditor(ListStore.UserList l) {
        DefaultListModel<MediaItem> model = new DefaultListModel<>();
        for (String id : l.items) { MediaItem i = byId.get(id); if (i != null) model.addElement(i); }
        JList<MediaItem> list = new JList<>(model);
        list.setBackground(Theme.bg());
        list.setFixedCellHeight(74);
        list.setCellRenderer((jl, item, idx, sel, foc) -> rankRow(item, idx + 1, sel));
        list.setDragEnabled(true);
        list.setDropMode(DropMode.INSERT);
        Runnable persist = () -> {
            l.items.removeIf(id -> byId.containsKey(id));   // κρατα μονο οσα δεν φαινονται (π.χ. διαγραμμενα — για αναιρεση)
            List<String> ordered = new ArrayList<>();
            for (int k = 0; k < model.size(); k++) ordered.add(model.get(k).getId());
            l.items.addAll(0, ordered);
            store.save();
            listsView.repaint();
        };
        list.setTransferHandler(new TransferHandler() {
            int from = -1;
            @Override public int getSourceActions(JComponent c) { return MOVE; }
            @Override protected Transferable createTransferable(JComponent c) { from = list.getSelectedIndex(); return new StringSelection(String.valueOf(from)); }
            @Override public boolean canImport(TransferSupport s) { return s.isDrop() && s.isDataFlavorSupported(DataFlavor.stringFlavor) && from >= 0; }
            @Override public boolean importData(TransferSupport s) {
                if (!canImport(s)) return false;
                int to = ((JList.DropLocation) s.getDropLocation()).getIndex();
                if (to < 0 || from < 0 || to == from || to == from + 1) { from = -1; return false; }
                MediaItem it = model.remove(from);
                if (to > from) to--;
                model.add(to, it);
                list.setSelectedIndex(to);
                from = -1;
                persist.run();
                return true;
            }
        });
        // Πληκτρολογιο: Alt+βελακια μετακινηση, Delete αφαιρεση, Enter προβολη
        InputMap im = list.getInputMap(); ActionMap am = list.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, InputEvent.ALT_DOWN_MASK), "moveUp");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, InputEvent.ALT_DOWN_MASK), "moveDown");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "removeItem");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openItem");
        am.put("moveUp", act(() -> move(list, model, -1, persist)));
        am.put("moveDown", act(() -> move(list, model, 1, persist)));
        am.put("removeItem", act(() -> { int i = list.getSelectedIndex(); if (i >= 0) { model.remove(i); persist.run(); } }));
        am.put("openItem", act(() -> { MediaItem i = list.getSelectedValue(); if (i != null) app.openViewDialog(i); }));
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int i = list.locationToIndex(e.getPoint());
                if (i < 0) return;
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) app.openViewDialog(model.get(i));
            }
            @Override public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isRightMouseButton(e)) return;
                int i = list.locationToIndex(e.getPoint()); if (i < 0) return;
                list.setSelectedIndex(i);
                JPopupMenu m = new JPopupMenu();
                m.add(Ui.menuItem("Προβολή", "Enter", () -> app.openViewDialog(model.get(i))));
                m.add(Ui.menuItem("Μετακίνηση στην κορυφή", null, () -> { MediaItem it = model.remove(i); model.add(0, it); persist.run(); }));
                m.add(Ui.menuItem("Αφαίρεση από τη λίστα", "Delete", () -> { model.remove(i); persist.run(); }));
                m.show(list, e.getX(), e.getY());
            }
        });
        JScrollPane sp = new JScrollPane(list);
        sp.setBorder(new EmptyBorder(8, 12, 8, 12)); sp.getViewport().setBackground(Theme.bg());
        sp.getVerticalScrollBar().setUnitIncrement(32);
        if (model.isEmpty()) return hint("Η λίστα είναι άδεια — πάτα «+ Προσθήκη» για να διαλέξεις από τη συλλογή σου.");
        return sp;
    }

    private void move(JList<MediaItem> list, DefaultListModel<MediaItem> model, int d, Runnable persist) {
        int i = list.getSelectedIndex(), j = i + d;
        if (i < 0 || j < 0 || j >= model.size()) return;
        MediaItem it = model.remove(i); model.add(j, it); list.setSelectedIndex(j); list.ensureIndexIsVisible(j);
        persist.run();
    }

    private JComponent rankRow(MediaItem item, int pos, boolean sel) {
        JPanel row = new JPanel(new BorderLayout(14, 0));
        row.setBackground(sel ? Theme.accentSoft() : Theme.surface());
        row.setBorder(new CompoundBorder(new EmptyBorder(3, 0, 3, 0),
                new CompoundBorder(new LineBorder(sel ? Theme.accent() : Theme.border(), 1, true), new EmptyBorder(6, 12, 6, 14))));
        JLabel num = new JLabel(String.valueOf(pos), SwingConstants.CENTER);
        num.setFont(Fonts.ui(Font.BOLD, pos <= 3 ? 26 : 20));
        num.setForeground(pos == 1 ? new Color(234, 179, 8) : pos == 2 ? new Color(148, 163, 184) : pos == 3 ? new Color(205, 127, 50) : Theme.txtMuted());
        num.setPreferredSize(new Dimension(40, 50));
        JPanel left = new JPanel(new BorderLayout(10, 0)); left.setOpaque(false);
        left.add(num, BorderLayout.WEST); left.add(cover(item, 36, 52), BorderLayout.CENTER);
        row.add(left, BorderLayout.WEST);
        JLabel t = new JLabel("<html><b>" + esc(item.getTitle()) + "</b>" + (item.getYear() > 0 ? " &nbsp;<span style='color:" + hex(Theme.txtMuted()) + "'>" + item.getYear() + "</span>" : "")
                + "<br><span style='color:" + hex(Theme.typeCol(item)) + "'>" + esc(Fmt.typeLabel(item)) + "</span>"
                + (item.getGenre().isEmpty() ? "" : "<span style='color:" + hex(Theme.txtMuted()) + "'> · " + esc(item.getGenre()) + "</span>") + "</html>");
        t.setFont(Theme.FONT_BODY); t.setForeground(Theme.txt());
        row.add(t, BorderLayout.CENTER);
        JLabel st = new JLabel(item.getRating() > 0 ? Fmt.starsStr(item.getRating()) : "");
        st.setFont(Theme.FONT_SYM); st.setForeground(Theme.starOn());
        row.add(st, BorderLayout.EAST);
        return row;
    }

    // ── Tier list: γραμμες S..D + «χωρις βαθμιδα» με drag & drop εξωφυλλων ────
    private JComponent tierEditor(ListStore.UserList l) {
        JPanel col = new ViewPane(); col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBackground(Theme.bg()); col.setBorder(new EmptyBorder(12, 16, 16, 16));
        TransferHandler th = tierTransfer(l);
        for (int k = 0; k < ListStore.TIERS.length; k++) {
            col.add(tierRow(l, ListStore.TIERS[k], TIER_COLORS[k], l.tiers.get(ListStore.TIERS[k]), th));
            col.add(Box.createVerticalStrut(6));
        }
        col.add(Box.createVerticalStrut(10));
        JLabel pool = new JLabel("ΧΩΡΙΣ ΒΑΘΜΙΔΑ — σύρε από εδώ"); pool.setFont(Theme.FONT_LABEL); pool.setForeground(Theme.txtMuted());
        pool.setAlignmentX(LEFT_ALIGNMENT);
        col.add(pool); col.add(Box.createVerticalStrut(6));
        col.add(tierRow(l, "", Theme.surface2(), l.items, th));
        JScrollPane sp = new JScrollPane(col); sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Theme.bg()); sp.getVerticalScrollBar().setUnitIncrement(32);
        return sp;
    }

    private JComponent tierRow(ListStore.UserList l, String tier, Color color, List<String> ids, TransferHandler th) {
        JPanel row = new JPanel(new BorderLayout()) {
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setBackground(Theme.surface());
        row.setBorder(new LineBorder(Theme.border(), 1, true));
        if (!tier.isEmpty()) {
            JLabel lab = new JLabel(tier, SwingConstants.CENTER);
            lab.setOpaque(true); lab.setBackground(color); lab.setForeground(Color.WHITE);
            lab.setFont(Fonts.ui(Font.BOLD, 26)); lab.setPreferredSize(new Dimension(70, 100));
            row.add(lab, BorderLayout.WEST);
        }
        JPanel tiles = new JPanel(new WrapLayout(FlowLayout.LEFT, 6, 6));
        tiles.setOpaque(false);
        tiles.putClientProperty("tier", tier);
        tiles.setTransferHandler(th);
        tiles.setMinimumSize(new Dimension(100, 104));
        for (String id : ids) {
            MediaItem it = byId.get(id);
            if (it == null) continue;
            JComponent tile = cover(it, 62, 90);
            tile.putClientProperty("itemId", id);
            tile.setToolTipText("<html><b>" + esc(it.getTitle()) + "</b>" + (it.getYear() > 0 ? " (" + it.getYear() + ")" : "") + "</html>");
            tile.setTransferHandler(th);
            tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter ma = new MouseAdapter() {
                Point press;
                @Override public void mousePressed(MouseEvent e) {
                    press = e.getPoint();
                    if (SwingUtilities.isRightMouseButton(e)) {
                        JPopupMenu m = new JPopupMenu();
                        m.add(Ui.menuItem("Προβολή", null, () -> app.openViewDialog(it)));
                        for (String t : ListStore.TIERS) if (!t.equals(tier)) m.add(Ui.menuItem("Μετακίνηση στο " + t, null, () -> moveTo(l, id, t, -1)));
                        if (!tier.isEmpty()) m.add(Ui.menuItem("Χωρίς βαθμίδα", null, () -> moveTo(l, id, "", -1)));
                        m.addSeparator();
                        m.add(Ui.menuItem("Αφαίρεση από τη λίστα", null, () -> { l.remove(id); store.save(); showEditor(); listsView.repaint(); }));
                        m.show(tile, e.getX(), e.getY());
                    }
                }
                @Override public void mouseDragged(MouseEvent e) {
                    if (press != null && SwingUtilities.isLeftMouseButton(e) && press.distance(e.getPoint()) > 4) {
                        th.exportAsDrag(tile, e, TransferHandler.MOVE); press = null;
                    }
                }
                @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) app.openViewDialog(it); }
            };
            tile.addMouseListener(ma); tile.addMouseMotionListener(ma);
            tiles.add(tile);
        }
        if (ids.stream().noneMatch(byId::containsKey)) {
            JLabel empty = new JLabel(tier.isEmpty() ? "Όλα έχουν μπει σε βαθμίδα — ή πάτα «+ Προσθήκη»" : "Σύρε εδώ");
            empty.setFont(Theme.FONT_SMALL); empty.setForeground(Theme.txtMuted());
            empty.setPreferredSize(new Dimension(320, 90));
            tiles.add(empty);
        }
        row.add(tiles, BorderLayout.CENTER);
        return row;
    }

    private TransferHandler tierTransfer(ListStore.UserList l) {
        return new TransferHandler() {
            @Override public int getSourceActions(JComponent c) { return MOVE; }
            @Override protected Transferable createTransferable(JComponent c) {
                Object id = c.getClientProperty("itemId");
                return id == null ? null : new StringSelection(id.toString());
            }
            @Override public boolean canImport(TransferSupport s) { return s.isDataFlavorSupported(DataFlavor.stringFlavor); }
            @Override public boolean importData(TransferSupport s) {
                try {
                    String id = (String) s.getTransferable().getTransferData(DataFlavor.stringFlavor);
                    if (!l.contains(id)) return false;
                    Component target = s.getComponent();
                    JComponent panel = (JComponent) (((JComponent) target).getClientProperty("tier") != null ? target : target.getParent());
                    String tier = (String) panel.getClientProperty("tier");
                    if (tier == null) return false;
                    // θεση μεσα στη γραμμη: πριν απο το πρωτο πλακιδιο που ειναι «μετα» το σημειο αποθεσης
                    Point p = SwingUtilities.convertPoint(target, s.getDropLocation().getDropPoint(), panel);
                    int index = 0;
                    for (Component c : panel.getComponents()) {
                        if (!(c instanceof JComponent jc) || jc.getClientProperty("itemId") == null) continue;
                        Rectangle r = c.getBounds();
                        boolean before = p.y < r.y || (p.y < r.y + r.height && p.x < r.x + r.width / 2);
                        if (before) break;
                        if (!id.equals(jc.getClientProperty("itemId"))) index++;
                    }
                    moveTo(l, id, tier, index);
                    return true;
                } catch (Exception ex) { return false; }
            }
        };
    }

    private void moveTo(ListStore.UserList l, String id, String tier, int index) {
        l.remove(id);
        List<String> target = tier.isEmpty() ? l.items : l.tiers.get(tier);
        if (index < 0 || index > target.size()) target.add(id); else target.add(index, id);
        store.save();
        SwingUtilities.invokeLater(this::showEditor);
    }

    // ── Επιλογη καταχωρησεων απο τη συλλογη ───────────────────────────────────
    private void addItems(ListStore.UserList l) {
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "Προσθήκη στη λίστα «" + l.name + "»", Dialog.ModalityType.APPLICATION_MODAL);
        List<MediaItem> all = app.items().stream().filter(i -> !l.contains(i.getId()))
                .sorted(Comparator.comparingInt(MediaItem::getRating).reversed().thenComparing(i -> i.getTitle().toLowerCase()))
                .collect(Collectors.toList());
        DefaultListModel<MediaItem> model = new DefaultListModel<>();
        Set<MediaItem> picked = Collections.newSetFromMap(new IdentityHashMap<>());
        JList<MediaItem> list = new JList<>(model);
        list.setFixedCellHeight(52); list.setBackground(Theme.surface());
        list.setCellRenderer((jl, it, idx, sel, foc) -> {
            JPanel r = new JPanel(new BorderLayout(10, 0));
            r.setBorder(new EmptyBorder(4, 10, 4, 10));
            r.setBackground(picked.contains(it) ? Theme.accentSoft() : sel ? Theme.surface2() : Theme.surface());
            JLabel cb = new JLabel(picked.contains(it) ? "☑" : "☐"); cb.setFont(Fonts.symbol(Font.PLAIN, 18));
            cb.setForeground(picked.contains(it) ? Theme.accent() : Theme.txtMuted());
            JLabel t = new JLabel("<html><b>" + esc(it.getTitle()) + "</b>" + (it.getYear() > 0 ? " (" + it.getYear() + ")" : "")
                    + "<br><span style='color:" + hex(Theme.txtMuted()) + "'>" + esc(Fmt.typeLabel(it))
                    + (it.getRating() > 0 ? " · " + Fmt.starsStr(it.getRating()) : "") + "</span></html>");
            t.setFont(Theme.FONT_BODY); t.setForeground(Theme.txt());
            r.add(cb, BorderLayout.WEST); r.add(t, BorderLayout.CENTER);
            return r;
        });
        JTextField search = Ui.styledField("");
        JComboBox<String> type = Ui.styledCombo(new String[]{"Όλοι οι τύποι", "Ταινίες", "Σειρές", "Βιβλία", "Games"});
        JButton ok = Ui.primaryBtn("Προσθήκη");
        Runnable filter = () -> {
            model.clear();
            String q = Main.norm(search.getText());
            int t = type.getSelectedIndex();
            for (MediaItem i : all) {
                if (t > 0 && Fmt.typeIndex(i) != t - 1) continue;
                if (!q.isEmpty() && !Main.norm(i.getTitle()).contains(q)) continue;
                model.addElement(i);
            }
            ok.setText(picked.isEmpty() ? "Προσθήκη" : "Προσθήκη (" + picked.size() + ")");
        };
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int i = list.locationToIndex(e.getPoint()); if (i < 0) return;
                MediaItem it = model.get(i);
                if (!picked.remove(it)) picked.add(it);
                list.repaint(); ok.setText(picked.isEmpty() ? "Προσθήκη" : "Προσθήκη (" + picked.size() + ")");
            }
        });
        list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "toggle");
        list.getActionMap().put("toggle", act(() -> {
            for (MediaItem it : list.getSelectedValuesList()) if (!picked.remove(it)) picked.add(it);
            list.repaint(); ok.setText(picked.isEmpty() ? "Προσθήκη" : "Προσθήκη (" + picked.size() + ")");
        }));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { filter.run(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { filter.run(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) {}
        });
        type.addActionListener(e -> filter.run());
        filter.run();
        ok.addActionListener(e -> {
            // με τη σειρα που εμφανιζονται (καλυτερη βαθμολογια πρωτα)
            for (MediaItem i : all) if (picked.contains(i)) l.items.add(i.getId());
            store.save(); d.dispose(); refresh();
        });
        JButton cancel = Ui.smallBtn("Ακύρωση"); cancel.addActionListener(e -> d.dispose());
        JPanel top = new JPanel(new BorderLayout(8, 0)); top.setOpaque(false); top.setBorder(new EmptyBorder(0, 0, 8, 0));
        search.setToolTipText("Αναζήτηση τίτλου");
        top.add(search, BorderLayout.CENTER); type.setPreferredSize(new Dimension(150, 32)); top.add(type, BorderLayout.EAST);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8)); south.setOpaque(false);
        JLabel info = new JLabel("Κλικ ή Space για επιλογή"); info.setFont(Theme.FONT_SMALL); info.setForeground(Theme.txtMuted());
        south.add(info); south.add(cancel); south.add(ok);
        JPanel c = new JPanel(new BorderLayout()); c.setBackground(Theme.surface()); c.setBorder(new EmptyBorder(12, 12, 4, 12));
        JScrollPane sp = new JScrollPane(list); sp.setBorder(new LineBorder(Theme.border(), 1));
        c.add(top, BorderLayout.NORTH); c.add(sp, BorderLayout.CENTER); c.add(south, BorderLayout.SOUTH);
        d.setContentPane(c);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setSize(520, 560); d.setLocationRelativeTo(this);
        SwingUtilities.invokeLater(search::requestFocusInWindow);
        d.setVisible(true);
    }

    private void copyAsText(ListStore.UserList l) {
        StringBuilder b = new StringBuilder(l.name).append("\n\n");
        if (l.isTier()) {
            for (String t : ListStore.TIERS) {
                List<String> names = l.tiers.get(t).stream().map(byId::get).filter(Objects::nonNull).map(MediaItem::getTitle).collect(Collectors.toList());
                if (!names.isEmpty()) b.append(t).append(": ").append(String.join(", ", names)).append("\n");
            }
        } else {
            int n = 1;
            for (String id : l.items) {
                MediaItem i = byId.get(id); if (i == null) continue;
                b.append(n++).append(". ").append(i.getTitle()).append(i.getYear() > 0 ? " (" + i.getYear() + ")" : "")
                 .append(i.getRating() > 0 ? "  " + Fmt.starsStr(i.getRating()) : "").append("\n");
            }
        }
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(b.toString().trim()), null);
        app.showToast("Η λίστα αντιγράφηκε στο πρόχειρο", true);
    }

    // ── Βοηθητικα ────────────────────────────────────────────────────────────
    private JComponent cover(MediaItem item, int w, int h) {
        ImageIcon ic = app.imageStore.loadThumb(item.getImagePath(), w, h);
        Color col = Theme.typeCol(item), bg = Theme.typeBg(item);
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                RoundRectangle2D r = new RoundRectangle2D.Float(0, 0, w, h, 8, 8);
                g2.clip(r);
                if (ic != null) g2.drawImage(ic.getImage(), 0, 0, null);
                else {
                    g2.setColor(bg); g2.fill(r);
                    g2.setColor(col); g2.setFont(Fonts.ui(Font.BOLD, Math.max(11, w / 3)));
                    String ini = item.getTitle().isEmpty() ? "?" : item.getTitle().substring(0, 1).toUpperCase();
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(ini, (w - fm.stringWidth(ini)) / 2, h / 2 + fm.getAscent() / 3);
                }
                g2.dispose();
            }
        };
        Dimension d = new Dimension(w, h);
        c.setPreferredSize(d); c.setMinimumSize(d); c.setMaximumSize(d);
        return c;
    }

    private JComponent hint(String text) {
        JPanel p = new JPanel(new GridBagLayout()); p.setBackground(Theme.bg());
        JLabel l = new JLabel(text); l.setFont(Theme.FONT_BODY); l.setForeground(Theme.txtMuted());
        p.add(l);
        return p;
    }

    private static AbstractAction act(Runnable r) { return new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } }; }
    private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    private static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }
}
