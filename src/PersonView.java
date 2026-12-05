import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Προφίλ ατόμου (σκηνοθέτης, ηθοποιός, συγγραφέας, developer): φωτογραφία, ρόλοι, στατιστικά,
 * σημειώσεις και όλες οι καταχωρήσεις του. Τα στοιχεία του ατόμου ζουν στο {@link PersonStore}.
 */
final class PersonView {

    private final Main app;

    PersonView(Main app) { this.app = app; }

    // ── Προφιλ ατομου ─────────────────────────────────────────────────────────

    String canonicalName(String n) {
        PersonStore.Person p = app.people.get(n);
        if (p != null) return p.getName();
        String k = PersonStore.key(n);
        for (MediaItem i : app.collection) {
            List<String> all = new ArrayList<>();
            if (i instanceof Movie m) { all.addAll(Main.splitNames(m.getDirector())); all.addAll(Main.splitNames(m.getActors())); }
            else if (i instanceof Series s) all.addAll(Main.splitNames(s.getActors()));
            else if (i instanceof Book b) all.addAll(Main.splitNames(b.getAuthor()));
            else if (i instanceof VideoGame g) all.addAll(Main.splitNames(g.getDeveloper()));
            for (String a : all) if (PersonStore.key(a).equals(k)) return a;
        }
        return n;
    }

    // Στρογγυλο avatar: η φωτογραφια του ατομου (κομμενη σε κυκλο, με ομαλη ακρη)
    // ή, αν δεν εχει, τα αρχικα του πανω σε κυκλο στο χρωμα της εφαρμογης.
    ImageIcon avatarIcon(String name, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Ellipse2D circle = new Ellipse2D.Float(0, 0, size, size);
        PersonStore.Person p = app.people.get(name);
        ImageIcon photo = p == null ? null : app.imageStore.loadThumb(p.getPhotoPath(), size * 2, size * 2);
        if (photo != null) {
            // μασκα: πρωτα ο κυκλος (antialiased), μετα η εικονα μονο μεσα του (SrcIn)
            g2.setColor(Color.WHITE); g2.fill(circle);
            g2.setComposite(AlphaComposite.SrcIn);
            g2.drawImage(photo.getImage(), 0, 0, size, size, null);
        } else {
            g2.setColor(Theme.accent()); g2.fill(circle);
            String[] w = name.trim().split("\\s+");
            String ini = (w[0].isEmpty() ? "?" : w[0].substring(0, 1))
                    + (w.length > 1 ? w[w.length - 1].substring(0, 1) : "");
            ini = ini.toUpperCase();
            g2.setColor(Color.WHITE);
            g2.setFont(Fonts.ui(Font.BOLD, Math.max(8, (int) (size * 0.38))));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(ini, (size - fm.stringWidth(ini)) / 2, (size - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
        return new ImageIcon(img);
    }

    // Παραθυρο προφιλ: φωτογραφια (κλικ για αλλαγη), ρολοι, στατιστικα, σημειωσεις
    // και ολες οι καταχωρησεις του ατομου (κλικ σε μια -> προβολη της).
    void openPersonDialog(String rawName) {
        if (rawName == null || rawName.trim().isEmpty()) return;
        // «Κανονικο» ονομα για εμφανιση: οπως εχει αποθηκευτει στο προφιλ, αλλιως οπως γραφτηκε στις καταχωρησεις
        final String name = canonicalName(rawName.trim());
        List<MediaItem> works = app.collection.stream()
                .filter(i -> Main.roleOf(i, name) != null)
                .sorted(Comparator.comparingInt(MediaItem::getYear).reversed()
                        .thenComparing(i -> i.getTitle().toLowerCase()))
                .collect(Collectors.toList());

        JDialog dlg = new JDialog(app, name, true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(Theme.surface()); root.setBorder(new EmptyBorder(24,28,24,28));

        // ── Κεφαλιδα: avatar + ονομα + ρολοι + στατιστικα ──
        JPanel header = new RowPanel(new BorderLayout(20,0)); header.setOpaque(false);
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel avatar = new JLabel(avatarIcon(name, 112));
        avatar.setVerticalAlignment(SwingConstants.TOP);
        avatar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        avatar.setToolTipText("Κλικ για αλλαγή φωτογραφίας");
        header.add(avatar, BorderLayout.WEST);

        JPanel tb = new JPanel(); tb.setOpaque(false); tb.setLayout(new BoxLayout(tb, BoxLayout.Y_AXIS));
        JTextArea nameLbl = Ui.selectable(Ui.wrapText(name, Fonts.ui(Font.BOLD, 20), Theme.txt()));
        tb.add(nameLbl); tb.add(Ui.vgap(8));

        // Ρολοι ως χρωματιστα pills (π.χ. «Σκηνοθετης · 3»)
        Map<String,Long> roles = new LinkedHashMap<>();
        for (MediaItem i : works) roles.merge(Main.roleOf(i, name), 1L, Long::sum);
        JPanel rolesRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); rolesRow.setOpaque(false);
        rolesRow.setAlignmentX(Component.LEFT_ALIGNMENT); rolesRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        roles.forEach((r, c) -> {
            JLabel pill = new JLabel(r + "  ·  " + c); pill.setFont(Theme.FONT_LABEL); pill.setOpaque(true);
            pill.setForeground(Theme.accent()); pill.setBackground(Theme.surface2()); pill.setBorder(new EmptyBorder(3,9,3,9));
            rolesRow.add(pill);
        });
        tb.add(rolesRow); tb.add(Ui.vgap(10));

        // Μικρα στατιστικα
        double avg = works.stream().mapToInt(MediaItem::getRating).filter(r -> r > 0).average().orElse(0);
        long favs = works.stream().filter(MediaItem::isFavorite).count();
        long done = works.stream().filter(i -> "completed".equals(i.getStatusKey())).count();
        IntSummaryStatistics yrs = works.stream().mapToInt(MediaItem::getYear).filter(y -> y > 0).summaryStatistics();
        List<String> st = new ArrayList<>();
        st.add(works.size() + (works.size() == 1 ? " καταχώρηση" : " καταχωρήσεις"));
        if (avg > 0) st.add("Μ.Ο. " + String.format("%.1f", avg) + " ★");
        if (favs > 0) st.add(favs + (favs == 1 ? " αγαπημένο" : " αγαπημένα"));
        if (done > 0) st.add(done + (done == 1 ? " ολοκληρωμένο" : " ολοκληρωμένα"));
        if (yrs.getCount() > 0) st.add(yrs.getMin() == yrs.getMax() ? String.valueOf(yrs.getMin()) : yrs.getMin() + "–" + yrs.getMax());
        JTextArea statsLbl = Ui.wrapText(String.join("  ·  ", st), Theme.FONT_SYM, Theme.txtMuted());
        tb.add(statsLbl); tb.add(Ui.vgap(12));

        // Κουμπια φωτογραφιας
        JPanel photoBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); photoBtns.setOpaque(false);
        photoBtns.setAlignmentX(Component.LEFT_ALIGNMENT); photoBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JButton pickPhoto = Ui.smallBtn(app.people.hasPhoto(name) ? "Αλλαγή φωτογραφίας..." : "Προσθήκη φωτογραφίας...");
        JButton removePhoto = Ui.smallBtn("Αφαίρεση");
        removePhoto.setVisible(app.people.hasPhoto(name));
        Runnable afterPhotoChange = () -> {
            app.people.save();
            avatar.setIcon(avatarIcon(name, 112));
            pickPhoto.setText(app.people.hasPhoto(name) ? "Αλλαγή φωτογραφίας..." : "Προσθήκη φωτογραφίας...");
            removePhoto.setVisible(app.people.hasPhoto(name));
            app.refreshList();   // ωστε να φανουν τα μικρα avatars στις καρτες
        };
        Runnable choosePhoto = () -> {
            String path = app.chooseImageFile();
            if (path == null) return;
            app.people.getOrCreate(name).setPhotoPath(app.imageStore.persist(path));
            afterPhotoChange.run();
        };
        pickPhoto.addActionListener(e -> choosePhoto.run());
        removePhoto.addActionListener(e -> { PersonStore.Person p = app.people.get(name); if (p != null) p.setPhotoPath(""); afterPhotoChange.run(); });
        avatar.addMouseListener(new MouseAdapter(){ @Override public void mouseClicked(MouseEvent e){ choosePhoto.run(); } });
        avatar.setToolTipText("Κλικ ή σύρε εδώ μια εικόνα για αλλαγή φωτογραφίας");
        ImageDrop.install(app, avatar, path -> {            // σερνεις φωτογραφια πανω στο avatar
            app.people.getOrCreate(name).setPhotoPath(app.imageStore.persist(path));
            afterPhotoChange.run();
        });
        JButton mergeB = Ui.smallBtn("Συγχώνευση...");
        mergeB.setToolTipText("Το ίδιο άτομο υπάρχει και με άλλη γραφή; Ένωσέ τα σε ένα.");
        mergeB.addActionListener(e -> chooseMerge(dlg, name, null));
        JButton copyName = Ui.smallBtn("Αντιγραφή ονόματος");
        copyName.addActionListener(e -> { Ui.copyToClipboard(name); app.showToast("Αντιγράφηκε: " + name, true); });
        photoBtns.add(pickPhoto); photoBtns.add(removePhoto); photoBtns.add(copyName); photoBtns.add(mergeB);
        tb.add(photoBtns);

        // Πιθανα διπλα: ιδιο ατομο με αλλη γραφη (π.χ. «Tolkien» / «J.R.R. Tolkien»)
        Map<String, Integer> known = PersonNames.known(app.collection, null);
        List<String> similar = known.keySet().stream()
                .filter(k -> !Main.norm(k).equals(Main.norm(name)) && PersonNames.similar(name, k))
                .collect(Collectors.toList());
        for (String other : similar) {
            int n = known.get(other);
            JPanel warn = new JPanel(new BorderLayout(10, 0)); warn.setOpaque(true); warn.setBackground(Theme.surface2());
            warn.setBorder(new CompoundBorder(new LineBorder(Theme.border(), 1, true), new EmptyBorder(6, 10, 6, 8)));
            warn.setAlignmentX(Component.LEFT_ALIGNMENT); warn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            JLabel wl = new JLabel("<html>Μήπως είναι το ίδιο άτομο με <b>«" + Fmt.htmlEsc(other) + "»</b> ("
                    + n + (n == 1 ? " καταχώρηση" : " καταχωρήσεις") + ");</html>");
            wl.setFont(Theme.FONT_SMALL); wl.setForeground(Theme.txt());
            JButton mb = Ui.smallBtn("Συγχώνευση");
            mb.addActionListener(e -> chooseMerge(dlg, name, other));
            warn.add(wl, BorderLayout.CENTER); warn.add(mb, BorderLayout.EAST);
            tb.add(Ui.vgap(8)); tb.add(warn);
        }
        header.add(tb, BorderLayout.CENTER);
        root.add(header); root.add(Ui.vgap(20)); root.add(Ui.viewDivider()); root.add(Ui.vgap(14));

        // ── Σημειωσεις / βιογραφικο (αποθηκευονται στο κλεισιμο) ──
        JLabel bh = new JLabel("ΣΗΜΕΙΩΣΕΙΣ / ΒΙΟΓΡΑΦΙΚΟ"); bh.setFont(Theme.FONT_LABEL); bh.setForeground(Theme.txtMuted()); bh.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(bh); root.add(Ui.vgap(6));
        PersonStore.Person existing = app.people.get(name);
        JTextArea bio = new JTextArea(existing == null ? "" : existing.getBio(), 3, 20);
        bio.setLineWrap(true); bio.setWrapStyleWord(true); bio.setFont(Theme.FONT_BODY);
        bio.setBackground(Theme.surface2()); bio.setForeground(Theme.txt()); bio.setCaretColor(Theme.txt()); bio.setBorder(new EmptyBorder(8,10,8,10));
        JScrollPane bioSp = new JScrollPane(bio); bioSp.setBorder(new LineBorder(Theme.border(),1,true));
        bioSp.setAlignmentX(Component.LEFT_ALIGNMENT); bioSp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        bioSp.setPreferredSize(new Dimension(520, 80)); bioSp.getViewport().setBackground(Theme.surface2());
        root.add(bioSp); root.add(Ui.vgap(20));
        Runnable saveBio = () -> {
            String b = bio.getText().trim();
            PersonStore.Person p = app.people.get(name);
            String old = p == null ? "" : p.getBio();
            if (!b.equals(old)) { app.people.getOrCreate(name).setBio(b); app.people.save(); }
        };

        // ── Καταχωρησεις ──
        JLabel wh = new JLabel("ΚΑΤΑΧΩΡΗΣΕΙΣ (" + works.size() + ")"); wh.setFont(Theme.FONT_LABEL); wh.setForeground(Theme.txtMuted()); wh.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(wh); root.add(Ui.vgap(8));
        if (works.isEmpty()) {
            JLabel none = new JLabel("Δεν υπάρχουν καταχωρήσεις με αυτό το όνομα.");
            none.setFont(Theme.FONT_BODY); none.setForeground(Theme.txtMuted()); none.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(none);
        }
        for (MediaItem it : works) {
            root.add(personWorkRow(it, Main.roleOf(it, name), () -> { saveBio.run(); dlg.dispose(); app.openViewDialog(it); }));
            root.add(Ui.vgap(8));
        }
        root.add(Ui.vgap(16));

        // ── Κουμπια ──
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); btnRow.setOpaque(false);
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT); btnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        JButton closeB = Ui.smallBtn("Κλείσιμο");
        closeB.addActionListener(e -> { saveBio.run(); dlg.dispose(); });
        JButton showB = new JButton("Εμφάνιση στη συλλογή"); showB.setFont(Fonts.ui(Font.BOLD,12));
        showB.setBackground(Theme.accent()); showB.setForeground(Color.WHITE); showB.setBorderPainted(false); showB.setFocusPainted(false);
        showB.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        showB.addActionListener(e -> { saveBio.run(); dlg.dispose(); app.searchForPerson(name); });
        btnRow.add(closeB); btnRow.add(showB);
        root.add(btnRow);

        dlg.addWindowListener(new WindowAdapter(){ @Override public void windowClosing(WindowEvent e){ saveBio.run(); } });
        JScrollPane sp = new JScrollPane(root, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.setBackground(Theme.surface());
        sp.getVerticalScrollBar().setUnitIncrement(48);
        sp.getViewport().setBackground(Theme.surface());
        dlg.setContentPane(sp);
        app.bindEscape(dlg);
        dlg.setSize(640, Math.min(760, 430 + works.size() * 74));
        dlg.setMinimumSize(new Dimension(480, 400));
        app.reflowOnResize(dlg, root);
        dlg.setLocationRelativeTo(app); dlg.setVisible(true);
    }

    // Συγχωνευση δυο γραφων του ιδιου ατομου. Αν δεν δοθει other, ο χρηστης διαλεγει απο λιστα
    // (πρωτα τα ονοματα που μοιαζουν). Μετα ρωταμε ποια γραφη να μεινει.
    void chooseMerge(JDialog owner, String name, String other) {
        if (other == null) {
            Map<String, Integer> known = PersonNames.known(app.collection, null);
            List<String> opts = known.keySet().stream().filter(k -> !Main.norm(k).equals(Main.norm(name)))
                    .sorted(Comparator.comparing((String k) -> !PersonNames.similar(name, k)).thenComparing(k -> k.toLowerCase()))
                    .collect(Collectors.toList());
            if (opts.isEmpty()) { app.showToast("Δεν υπάρχουν άλλα άτομα στη συλλογή", false); return; }
            JComboBox<String> box = new JComboBox<>(opts.toArray(new String[0]));
            box.setEditable(true);
            JPanel p = new JPanel(new BorderLayout(0, 8)); p.setOpaque(false);
            p.add(new JLabel("Ποιο άτομο είναι το ίδιο με «" + name + "»;"), BorderLayout.NORTH);
            p.add(box, BorderLayout.CENTER);
            int c = JOptionPane.showConfirmDialog(owner, p, "Συγχώνευση ατόμων", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (c != JOptionPane.OK_OPTION) return;
            Object sel = box.getEditor().getItem();
            String typed = sel == null ? "" : sel.toString().trim();
            other = opts.stream().filter(k -> Main.norm(k).equals(Main.norm(typed))).findFirst().orElse(null);
            if (other == null) { app.showToast("Δεν βρέθηκε το «" + typed + "» στη συλλογή", false); return; }
        }
        Object[] keep = {"Κράτα «" + name + "»", "Κράτα «" + other + "»", "Ακύρωση"};
        int c = JOptionPane.showOptionDialog(owner,
                "Όλες οι καταχωρήσεις των «" + name + "» και «" + other + "» θα γραφτούν με το ίδιο όνομα.\nΠοια γραφή να μείνει;",
                "Συγχώνευση ατόμων", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, keep, keep[0]);
        if (c != 0 && c != 1) return;
        String to = c == 0 ? name : other, from = c == 0 ? other : name;
        int changed = mergePeople(from, to);
        owner.dispose();
        app.showToast("Συγχωνεύτηκαν σε «" + to + "» (" + changed + (changed == 1 ? " καταχώρηση" : " καταχωρήσεις") + ")", true);
        openPersonDialog(to);
    }

    // Γραφει το from ως to σε ολη τη συλλογη και ενωνει τα προφιλ. Επιστρεφει ποσες καταχωρησεις αλλαξαν.
    int mergePeople(String from, String to) {
        app.pushUndo();
        int changed = 0;
        for (MediaItem i : app.collection) if (PersonNames.rename(i, from, to)) changed++;
        app.people.merge(from, to);
        app.people.save();
        app.refreshList();
        return changed;
    }

    // Μια γραμμη στη λιστα του προφιλ: εξωφυλλο, τιτλος · ετος, τυπος · ρολος · κατασταση, αστερια.
    JPanel personWorkRow(MediaItem item, String role, Runnable onClick) {
        Color col = Theme.typeCol(item);
        HoverCard row = new HoverCard(); row.setLayout(new BorderLayout(12,0)); row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(new CompoundBorder(new LineBorder(Theme.border(),1,true), new EmptyBorder(8,10,8,12)));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

        ImageIcon thumb = app.imageStore.loadThumb(item.getImagePath(), 36, 50);
        JLabel ic;
        if (thumb != null) ic = new JLabel(thumb);
        else {
            ic = new JLabel(Fmt.typeLabel(item).substring(0,1), SwingConstants.CENTER);
            ic.setFont(Fonts.ui(Font.BOLD,14)); ic.setForeground(col);
            ic.setOpaque(true); ic.setBackground(Theme.typeBg(item));
        }
        ic.setPreferredSize(new Dimension(36, 50));
        row.add(ic, BorderLayout.WEST);

        JPanel mid = new JPanel(); mid.setOpaque(false); mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel t = new JLabel("<html><b>" + Fmt.htmlEsc(item.getTitle()) + "</b>&nbsp;&nbsp;<span style='color:"
                + Fmt.hex(Theme.txtMuted()) + "'>" + item.getYear() + "</span></html>");
        t.setFont(Theme.FONT_CARD); t.setForeground(Theme.txt());
        StringBuilder sub = new StringBuilder("<html><span style='color:" + Fmt.hex(col) + "'>" + Fmt.htmlEsc(Fmt.typeLabel(item)) + "</span>");
        sub.append("&nbsp;&nbsp;·&nbsp;&nbsp;").append(Fmt.htmlEsc(role));
        if (!item.getGenre().isEmpty()) sub.append("&nbsp;&nbsp;·&nbsp;&nbsp;").append(Fmt.htmlEsc(item.getGenre()));
        if (!item.getStatusKey().isEmpty())
            sub.append("&nbsp;&nbsp;·&nbsp;&nbsp;<span style='color:").append(Fmt.hex(Theme.statusColor(item.getStatusKey())))
                    .append("'>").append(Fmt.htmlEsc(Main.statusLabel(item.getStatusKey()))).append("</span>");
        sub.append("</html>");
        JLabel s2 = new JLabel(sub.toString()); s2.setFont(Theme.FONT_SMALL); s2.setForeground(Theme.txtMuted());
        mid.add(Box.createVerticalGlue()); mid.add(t); mid.add(Ui.vgap(4)); mid.add(s2); mid.add(Box.createVerticalGlue());
        row.add(mid, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 14)); right.setOpaque(false);
        if (item.isFavorite()) right.add(new JLabel(new GlyphIcon(GlyphIcon.Kind.HEART, new Color(229,73,109), 14, 14)));
        if (item.getRating() > 0) {
            JLabel stars = new JLabel(Fmt.starsStr(item.getRating())); stars.setFont(Theme.FONT_SYM); stars.setForeground(Theme.starOn());
            right.add(stars);
        }
        row.add(right, BorderLayout.EAST);

        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setToolTipText("Κλικ για προβολή");
        row.addMouseListener(new MouseAdapter(){ @Override public void mouseClicked(MouseEvent e){ onClick.run(); } });
        return row;
    }
}
