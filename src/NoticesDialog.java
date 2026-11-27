import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.util.*;

/**
 * Ειδοποιήσεις (π.χ. νέες σεζόν σε σειρές που παρακολουθείς) με ενημέρωση σε ένα κλικ.
 */
final class NoticesDialog {

    private final Main app;

    NoticesDialog(Main app) { this.app = app; }

    void openNoticesDialog() {
        JDialog dlg = new JDialog(app, "Ειδοποιήσεις", true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(Theme.surface()); root.setBorder(new EmptyBorder(16,18,12,18));
        Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            root.removeAll();
            if (app.notices.isEmpty()) {
                JLabel none = new JLabel("Καμία ειδοποίηση."); none.setFont(Theme.FONT_BODY); none.setForeground(Theme.txtMuted());
                root.add(none);
            }
            for (Main.Notice n : new ArrayList<>(app.notices)) {
                JPanel row = new RowPanel(new BorderLayout(10, 0)); row.setOpaque(true); row.setBackground(Theme.surface2());
                row.setAlignmentX(Component.LEFT_ALIGNMENT);
                row.setBorder(new CompoundBorder(new LineBorder(Theme.border(), 1, true), new EmptyBorder(10, 12, 10, 10)));
                JPanel txtP = new JPanel(); txtP.setOpaque(false); txtP.setLayout(new BoxLayout(txtP, BoxLayout.Y_AXIS));
                JLabel t = new JLabel(n.item().getTitle()); t.setFont(Theme.FONT_CARD); t.setForeground(Theme.txt());
                JLabel d = new JLabel(n.text()); d.setFont(Theme.FONT_SMALL); d.setForeground(Theme.txtMuted());
                txtP.add(t); txtP.add(Ui.vgap(3)); txtP.add(d);
                JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); b.setOpaque(false);
                if (n.newSeasons() > 0) {
                    JButton upd = Ui.smallBtn("Ενημέρωση σε " + n.newSeasons() + " σεζόν");
                    upd.addActionListener(e -> {
                        app.pushUndo();
                        if (n.item() instanceof Series sr) sr.setSeasons(n.newSeasons());
                        app.notices.remove(n); Main.dismissedNotices.add(n.key()); app.savePrefs();
                        app.refreshList(); rebuild[0].run();
                    });
                    b.add(upd);
                }
                JButton open = Ui.smallBtn("Άνοιγμα"); open.addActionListener(e -> { dlg.dispose(); app.openViewDialog(n.item()); });
                JButton dis = Ui.iconBtn(null, "Απόρριψη"); dis.setText("✕"); dis.setFont(Theme.FONT_SYM);
                dis.addActionListener(e -> { app.notices.remove(n); Main.dismissedNotices.add(n.key()); app.savePrefs(); app.refreshNav(); rebuild[0].run(); });
                b.add(open); b.add(dis);
                row.add(txtP, BorderLayout.CENTER); row.add(b, BorderLayout.EAST);
                root.add(row); root.add(Ui.vgap(8));
            }
            root.revalidate(); root.repaint();
        };
        rebuild[0].run();
        JScrollPane sp = new JScrollPane(root); sp.setBorder(BorderFactory.createEmptyBorder()); sp.getViewport().setBackground(Theme.surface());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8)); south.setBackground(Theme.surface());
        JButton check = Ui.smallBtn("Έλεγχος τώρα"); check.addActionListener(e -> { dlg.dispose(); app.checkNewSeasons(true); });
        JButton close = Ui.smallBtn("Κλείσιμο"); close.addActionListener(e -> dlg.dispose());
        south.add(check); south.add(close);
        JPanel c = new JPanel(new BorderLayout()); c.add(sp, BorderLayout.CENTER); c.add(south, BorderLayout.SOUTH);
        dlg.setContentPane(c); app.bindEscape(dlg);
        dlg.setSize(680, 420); dlg.setLocationRelativeTo(app); dlg.setVisible(true);
        app.refreshNav();
    }
}
