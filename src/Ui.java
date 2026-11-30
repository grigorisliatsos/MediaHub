import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/**
 * Κοινά στοιχεία διεπαφής (κουμπιά, πεδία, ετικέτες, διαχωριστικά) με την εμφάνιση της εφαρμογής.
 *
 * Όλα είναι στατικά «εργοστάσια»: φτιάχνουν ένα έτοιμο component στα χρώματα του {@link Theme},
 * ώστε κάθε διάλογος να έχει την ίδια όψη χωρίς να επαναλαμβάνει κώδικα.
 */
final class Ui {

    private Ui() {}

    static JLabel sectionLabel(String t) {
        JLabel l = new JLabel(t); l.setFont(Theme.FONT_LABEL); l.setForeground(Theme.txtMuted());
        l.setBorder(new EmptyBorder(0,8,0,0)); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l;
    }
    static JMenuItem menuItem(String text, String accel, Runnable action) {
        JMenuItem it = new JMenuItem(accel == null ? text : text + "      " + accel);
        it.setFont(Theme.FONT_BODY);
        it.addActionListener(e -> action.run());
        return it;
    }

    static JButton primaryBtn(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? Theme.accentHov() : Theme.accent());
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(Fonts.ui(Font.BOLD, 13)); b.setForeground(Color.WHITE);
        b.setContentAreaFilled(false); b.setOpaque(false); b.setFocusPainted(false); b.setBorderPainted(false);
        b.setBorder(new EmptyBorder(8,16,8,16));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
    static JButton iconBtn(Icon icon, String tooltip) {
        JButton b = smallBtn("");
        b.setIcon(icon); b.setToolTipText(tooltip);
        b.setBorder(new EmptyBorder(6,8,6,8));
        return b;
    }
    static JButton linkBtn(String text) {
        JButton b = new JButton(text);
        b.setFont(Theme.FONT_SMALL); b.setForeground(Theme.accent());
        b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false); b.setOpaque(false);
        b.setBorder(new EmptyBorder(6,10,6,10)); b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    // Κειμενο που αναδιπλωνεται στο διαθεσιμο πλατος (αντι για <html> με σταθερο πλατος σε pixels)
    static JTextArea wrapText(String text, Font font, Color color) {
        JTextArea a = new JTextArea(text == null ? "" : text) {
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        a.setEditable(false); a.setFocusable(false); a.setOpaque(false);
        a.setLineWrap(true); a.setWrapStyleWord(true);
        a.setFont(font); a.setForeground(color); a.setBorder(null);
        a.setAlignmentX(Component.LEFT_ALIGNMENT);
        a.setCursor(Cursor.getDefaultCursor());
        return a;
    }

    // Κειμενο που μπορει να επιλεγει ο χρηστης με το ποντικι (Ctrl+C), με δεξι κλικ «Αντιγραφή»
    static JTextArea selectable(JTextArea a) {
        a.setFocusable(true);
        a.setCursor(Cursor.getPredefinedCursor(Cursor.TEXT_CURSOR));
        a.setSelectionColor(Theme.accentSoft());
        a.setSelectedTextColor(Theme.txt());
        a.setCaretColor(Theme.txt());
        addCopyMenu(a, () -> a.getSelectedText() != null ? a.getSelectedText() : a.getText());
        return a;
    }

    // Δεξι κλικ -> «Αντιγραφή» του κειμενου που δινει το text (π.χ. ονομα σε συνδεσμο)
    static void addCopyMenu(JComponent c, java.util.function.Supplier<String> text) {
        c.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mousePressed(java.awt.event.MouseEvent e)  { popup(e); }
            @Override public void mouseReleased(java.awt.event.MouseEvent e) { popup(e); }
            private void popup(java.awt.event.MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                JPopupMenu m = new JPopupMenu();
                m.add(menuItem("Αντιγραφή", null, () -> copyToClipboard(text.get())));
                m.show(c, e.getX(), e.getY());
            }
        });
    }

    static void copyToClipboard(String s) {
        if (s == null) return;
        Toolkit.getDefaultToolkit().getSystemClipboard()
               .setContents(new java.awt.datatransfer.StringSelection(s.trim()), null);
    }

    static JComponent viewDivider() {
        JPanel d = new JPanel(); d.setBackground(Theme.border());
        d.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        d.setPreferredSize(new Dimension(10,1)); d.setAlignmentX(Component.LEFT_ALIGNMENT);
        return d;
    }
    static JPanel infoLine(String label, String value) {
        if (value == null || value.trim().isEmpty()) {
            JPanel e = new JPanel(); e.setOpaque(false);
            e.setMaximumSize(new Dimension(0,0)); e.setPreferredSize(new Dimension(0,0));
            return e;
        }
        JPanel p = new RowPanel(new BorderLayout(12,0)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setBorder(new EmptyBorder(0,0,11,0));
        JLabel l = new JLabel(label); l.setFont(Theme.FONT_SMALL); l.setForeground(Theme.txtMuted());
        l.setPreferredSize(new Dimension(120, 20)); l.setVerticalAlignment(SwingConstants.TOP);
        p.add(l, BorderLayout.WEST); p.add(wrapText(value, Theme.FONT_BODY, Theme.txt()), BorderLayout.CENTER);
        return p;
    }

    static JLabel sectionTitle(String t) {
        JLabel l = new JLabel(t); l.setFont(Fonts.ui(Font.BOLD, 14)); l.setForeground(Theme.txt()); l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    // Combo στο οποιο μπορεις και να γραψεις (με προτασεις), στο χρωμα του θεματος
    static JComboBox<String> editableCombo(String[] items) {
        String[] all = new String[items.length + 1];
        all[0] = ""; System.arraycopy(items, 0, all, 1, items.length);
        JComboBox<String> cb = styledCombo(all);
        cb.setEditable(true);
        Component ed = cb.getEditor().getEditorComponent();
        if (ed instanceof JTextField tf) {
            tf.setBackground(Theme.surface2()); tf.setForeground(Theme.txt()); tf.setCaretColor(Theme.txt());
            tf.setFont(Theme.FONT_BODY); tf.setBorder(new EmptyBorder(4,6,4,6));
        }
        return cb;
    }

    // Ετικετα πανω απο ενα component (label στη θεση 0 -> μπορει να αλλαξει κειμενο αργοτερα)
    static JPanel labeled(String label, JComponent comp) {
        JPanel p = new JPanel(new BorderLayout(0,4)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(formLabel(label), BorderLayout.NORTH); p.add(comp, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        return p;
    }

    static JPanel dialogRow(String label, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(0,4)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        p.add(formLabel(label), BorderLayout.NORTH); p.add(field, BorderLayout.CENTER);
        return p;
    }
    static JTextField dialogField(String val) {
        JTextField f = new JTextField(val); f.setFont(Theme.FONT_BODY);
        f.setBackground(Theme.surface2()); f.setForeground(Theme.txt()); f.setCaretColor(Theme.txt());
        f.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true), new EmptyBorder(5,8,5,8)));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE,34)); f.setAlignmentX(Component.LEFT_ALIGNMENT); return f;
    }
    static void addFieldLabel(JPanel row, String text) {
        JLabel l = new JLabel(text); l.setFont(Theme.FONT_SMALL); l.setForeground(Theme.txtMuted()); row.add(l);
    }
    static void addSep(JPanel row) {
        JLabel l = new JLabel("  |  "); l.setFont(Theme.FONT_SMALL); l.setForeground(Theme.txtMuted()); row.add(l);
    }

    static void fixSize(JComponent c) {
        Dimension d = c.getPreferredSize();
        c.setMinimumSize(d); c.setMaximumSize(d);
    }

    // Σπαει κειμενο σε εως maxLines γραμμες, με «…» στο τελος αν δεν χωραει
    static List<String> wrapText(String text, FontMetrics fm, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        String[] words = text.split("\\s+");
        StringBuilder cur = new StringBuilder();
        int i = 0;
        for (; i < words.length; i++) {
            String tryLine = cur.length() == 0 ? words[i] : cur + " " + words[i];
            if (fm.stringWidth(tryLine) <= width) { cur = new StringBuilder(tryLine); continue; }
            if (cur.length() == 0) { cur = new StringBuilder(words[i]); i++; }
            lines.add(cur.toString()); cur = new StringBuilder();
            if (lines.size() == maxLines) break;
            i--;   // ξαναδοκιμασε την ιδια λεξη στη νεα γραμμη
        }
        if (lines.size() < maxLines && cur.length() > 0) { lines.add(cur.toString()); i = words.length; }
        if (i < words.length && !lines.isEmpty()) {   // περισσεψε κειμενο -> «…» στην τελευταια γραμμη
            String last = lines.get(lines.size() - 1);
            while (!last.isEmpty() && fm.stringWidth(last + "…") > width) last = last.substring(0, last.length() - 1);
            lines.set(lines.size() - 1, last.trim() + "…");
        }
        for (int k = 0; k < lines.size(); k++) {   // πολυ μεγαλη μοναδικη λεξη
            String l = lines.get(k);
            if (fm.stringWidth(l) > width) {
                while (l.length() > 1 && fm.stringWidth(l + "…") > width) l = l.substring(0, l.length() - 1);
                lines.set(k, l + "…");
            }
        }
        return lines;
    }

    static JLabel formLabel(String t) {
        JLabel l=new JLabel(t); l.setFont(Theme.FONT_LABEL); l.setForeground(Theme.txtMuted()); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l;
    }
    static JTextField styledField(String ph) {
        JTextField f=new JTextField(); f.setFont(Theme.FONT_BODY); f.setBackground(Theme.surface2()); f.setForeground(Theme.txt()); f.setCaretColor(Theme.txt());
        f.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true),new EmptyBorder(5,8,5,8)));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE,34)); f.setAlignmentX(Component.LEFT_ALIGNMENT); return f;
    }
    static JComboBox<String> styledCombo(String[] items) {
        JComboBox<String> cb=new JComboBox<>(items); cb.setFont(Theme.FONT_BODY);
        cb.setBackground(Theme.surface2()); cb.setForeground(Theme.txt());
        cb.setMaximumSize(new Dimension(Integer.MAX_VALUE,34)); cb.setAlignmentX(Component.LEFT_ALIGNMENT);
        cb.setBorder(new LineBorder(Theme.border(),1,true));
        // Renderer που ελεγχει το χρωμα τοσο της επιλεγμενης τιμης οσο και της λιστας
        cb.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean isSelected, boolean cellHasFocus) {
                JLabel l=(JLabel)super.getListCellRendererComponent(list,value,index,isSelected,cellHasFocus);
                l.setBorder(new EmptyBorder(4,8,4,8));
                l.setOpaque(true);
                l.setBackground(isSelected ? Theme.accent()   : Theme.surface2());
                l.setForeground(isSelected ? Color.WHITE : Theme.txt());
                return l;
            }
        });
        // Σκουρο βελακι (το default UI του συστηματος μενει ανοιχτοχρωμο)
        cb.setUI(new BasicComboBoxUI(){
            @Override protected JButton createArrowButton(){
                JButton b=new BasicArrowButton(BasicArrowButton.SOUTH,
                        Theme.surface2(), Theme.surface2(), Theme.txtMuted(), Theme.surface2());
                b.setBorder(new EmptyBorder(0,0,0,0));
                return b;
            }
            // Το BasicComboBoxUI γεμιζει την περιοχη τιμης με το λευκο default του
            // συστηματος· το αντικαθιστουμε με το χρωμα του θεματος.
            @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus){
                g.setColor(Theme.surface2());
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        });
        cb.setBackground(Theme.surface2()); cb.setForeground(Theme.txt());
        cb.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true), new EmptyBorder(0,4,0,0)));
        return cb;
    }
    static JButton smallBtn(String text) {
        JButton b=new JButton(text){
            @Override protected void paintComponent(Graphics g){
                Graphics2D g2=(Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),8,8));
                g2.setColor(Theme.border());
                g2.draw(new RoundRectangle2D.Float(0.5f,0.5f,getWidth()-1.5f,getHeight()-1.5f,8,8));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(Theme.FONT_SMALL); b.setBackground(Theme.surface2()); b.setForeground(Theme.txt());
        b.setBorder(new EmptyBorder(5,10,5,10));
        b.setContentAreaFilled(false); b.setOpaque(false); b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addChangeListener(e -> b.setBackground(b.getModel().isRollover() ? Theme.border() : Theme.surface2()));
        return b;
    }
    static JSeparator separator() {
        JSeparator s=new JSeparator(); s.setForeground(Theme.border()); s.setMaximumSize(new Dimension(Integer.MAX_VALUE,1)); s.setAlignmentX(Component.LEFT_ALIGNMENT); return s;
    }
    static Component vgap(int h) { return Box.createRigidArea(new Dimension(0,h)); }
}
