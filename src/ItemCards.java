import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/**
 * Σχεδίαση μιας καταχώρησης στη λίστα: κάρτα (προβολή λίστας) ή πλακίδιο με εξώφυλλο
 * (προβολή πλέγματος), με αστέρια, κατάσταση, πρόοδο και ενέργειες.
 */
final class ItemCards {

    private final Main app;

    ItemCards(Main app) { this.app = app; }

    // Χτιζει τη γραμμη λεπτομερειων της καρτας (Σκηνοθετης/Ηθοποιοι/Συγγραφεας/Developer κλπ),
    // με τα ονοματα ατομων ως clickable links (βλ. personLink / searchForPerson).
    JPanel buildDetailRow(MediaItem item) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0)); row.setOpaque(false);
        if (item instanceof Movie m) {
            Ui.addFieldLabel(row, "Σκηνοθέτης:");
            addPersonNames(row, m.getDirector());
            Ui.addSep(row);
            Ui.addFieldLabel(row, "Ηθοποιοί:");
            addPersonNames(row, m.getActors());
        } else if (item instanceof Series s) {
            Ui.addFieldLabel(row, "Σεζόν: " + s.getSeasons());
            Ui.addSep(row);
            Ui.addFieldLabel(row, "Ηθοποιοί:");
            addPersonNames(row, s.getActors());
        } else if (item instanceof Book b) {
            Ui.addFieldLabel(row, "Συγγραφέας:");
            addPersonNames(row, b.getAuthor());
            Ui.addSep(row);
            Ui.addFieldLabel(row, "Σελίδες: " + b.getPages());
        } else if (item instanceof VideoGame g) {
            Ui.addFieldLabel(row, "Developer:");
            addPersonNames(row, g.getDeveloper());
            Ui.addSep(row);
            Ui.addFieldLabel(row, "Platform: " + g.getPlatform());
            if (g.hasPlatinum()) {
                Ui.addSep(row);
                Ui.addFieldLabel(row, "🏆 Platinum: Ναι (" + g.getPlatinumDate() + ")");
            }
        }
        return row;
    }
    // Στην καρτα δειχνουμε εως 3 ονοματα (+N), ωστε μια μεγαλη λιστα ηθοποιων να μην «κοβεται» αορατα.
    void addPersonNames(JPanel row, String csv) {
        List<String> names = Main.splitNames(csv);
        int max = 3;
        for (int i = 0; i < names.size() && i < max; i++) {
            row.add(app.personLink(names.get(i), null, Theme.FONT_SMALL));
            if (i < Math.min(names.size(), max) - 1) {
                JLabel comma = new JLabel(", "); comma.setFont(Theme.FONT_SMALL); comma.setForeground(Theme.txtMuted()); row.add(comma);
            }
        }
        if (names.size() > max) {
            JLabel more = new JLabel(" +" + (names.size() - max)); more.setFont(Theme.FONT_SMALL); more.setForeground(Theme.txtMuted());
            more.setToolTipText(String.join(", ", names.subList(max, names.size())));
            row.add(more);
        }
    }

    JPanel makeCard(MediaItem item) {
        Color col   = Theme.typeCol(item); Color colBg = Theme.typeBg(item); String tStr = Fmt.typeLabel(item);
        boolean selected = app.selection.contains(item);
        String dateInfo="";
        if (item instanceof Movie m) {
            if (!m.getWatchDate().isEmpty()) dateInfo="Παρακολ.: "+m.getWatchDate();
        } else if (item instanceof Series s) {
            if (!s.getStartDate().isEmpty()||!s.getEndDate().isEmpty())
                dateInfo="Παρακολ.: "+(s.getStartDate().isEmpty()?"-":s.getStartDate())+" → "+(s.getEndDate().isEmpty()?"σε εξέλιξη":s.getEndDate());
        } else if (item instanceof Book b) {
            if (!b.getStartDate().isEmpty()||!b.getEndDate().isEmpty())
                dateInfo="Ανάγνωση: "+(b.getStartDate().isEmpty()?"-":b.getStartDate())+" → "+(b.getEndDate().isEmpty()?"σε εξέλιξη":b.getEndDate());
        } else if (item instanceof VideoGame g) {
            if (!g.getStartDate().isEmpty()||!g.getEndDate().isEmpty())
                dateInfo="Παίξιμο: "+(g.getStartDate().isEmpty()?"-":g.getStartDate())+" → "+(g.getEndDate().isEmpty()?"σε εξέλιξη":g.getEndDate());
        }
        double progress = item.getProgressFraction();
        boolean showProgress = progress >= 0 && !"completed".equals(item.getStatusKey());

        HoverCard card = new HoverCard(selected); card.setAlignmentX(Component.LEFT_ALIGNMENT); card.setLayout(new BorderLayout(12,0));
        card.setBorder(new CompoundBorder(new LineBorder(selected ? Theme.accent() : Theme.border(), selected ? 2 : 1, true),
                new EmptyBorder(selected ? 13 : 14, selected ? 15 : 16, selected ? 13 : 14, selected ? 15 : 16)));
        boolean hasMeta = !dateInfo.isEmpty() || !item.getStatusKey().isEmpty() || showProgress || item.isLent();
        boolean hasTags = item.getTags() != null && !item.getTags().isEmpty();
        // υψος αναλογο του μεγεθους γραμματων (Ρυθμισεις) — αλλιως στα «Μεγάλα» κοβεται η τελευταια γραμμη
        int cardH = Fonts.scaled(88 + (hasMeta?20:0) + (hasTags?18:0));
        if (!item.getImagePath().isEmpty()) cardH = Math.max(cardH, 96);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, cardH));

        JPanel stripe = new JPanel() {
            protected void paintComponent(Graphics g) {
                super.paintComponent(g); Graphics2D g2=(Graphics2D)g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(col); g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),6,6));
            }
        };
        stripe.setOpaque(false); stripe.setPreferredSize(new Dimension(5,0)); card.add(stripe, BorderLayout.WEST);

        ImageIcon thumb = app.imageStore.loadThumb(item.getImagePath(), 42, 56);
        JLabel icLbl;
        if (thumb != null) {
            icLbl = new JLabel(thumb);
            icLbl.setPreferredSize(new Dimension(46, 60));
            icLbl.setBorder(new EmptyBorder(0,4,0,8));
        } else {
            icLbl = new JLabel(tStr.substring(0,1), SwingConstants.CENTER);
            icLbl.setFont(Fonts.ui(Font.BOLD,13)); icLbl.setForeground(col);
            icLbl.setOpaque(true); icLbl.setBackground(colBg);
            icLbl.setPreferredSize(new Dimension(36,36)); icLbl.setBorder(new EmptyBorder(0,4,0,8));
        }
        card.add(icLbl, BorderLayout.LINE_START);

        JPanel info = new JPanel(); info.setOpaque(false); info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        // Γραμμη 1: μονο ο τιτλος «μαζευει» (με …) οταν δεν χωρανε ολα — τα υπολοιπα κρατουν το μεγεθος τους
        JPanel row1 = new JPanel(); row1.setOpaque(false); row1.setLayout(new BoxLayout(row1, BoxLayout.X_AXIS));
        row1.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel badge=new JLabel(tStr); badge.setFont(Theme.FONT_LABEL); badge.setForeground(col); badge.setBackground(colBg); badge.setOpaque(true); badge.setBorder(new EmptyBorder(2,6,2,6));
        JLabel tl=new JLabel(item.getTitle()); tl.setFont(Theme.FONT_CARD); tl.setForeground(Theme.txt());
        tl.setMinimumSize(new Dimension(40, tl.getPreferredSize().height));
        tl.setToolTipText(item.getTitle());
        String yg = (item.getYear() > 0 ? "  ·  " + item.getYear() : "") + (item.getGenre().isEmpty() ? "" : "  ·  " + item.getGenre());
        JLabel yl=new JLabel(yg); yl.setFont(Theme.FONT_BODY); yl.setForeground(Theme.txtMuted());
        Ui.fixSize(badge); Ui.fixSize(yl);
        row1.add(badge); row1.add(Box.createHorizontalStrut(8)); row1.add(tl); row1.add(yl);
        if (!item.getFranchise().isEmpty()) {
            JLabel fr = new JLabel(item.getFranchise() + (item.getFranchiseOrder() > 0 ? " #" + Fmt.fmtOrder(item.getFranchiseOrder()) : ""));
            fr.setFont(Theme.FONT_LABEL); fr.setForeground(Theme.txtMuted()); fr.setOpaque(true); fr.setBackground(Theme.surface2());
            fr.setBorder(new EmptyBorder(2,6,2,6)); fr.setToolTipText("Σειρά: " + item.getFranchise());
            row1.add(Box.createHorizontalStrut(8)); Ui.fixSize(fr); row1.add(fr);
        }
        if (item.isFavorite()) {
            JLabel heart = new JLabel(new GlyphIcon(GlyphIcon.Kind.HEART, new Color(229,73,109), 14, 14));
            heart.setToolTipText("Αγαπημένο"); heart.setBorder(new EmptyBorder(0,6,0,0)); Ui.fixSize(heart); row1.add(heart);
        }
        row1.add(Box.createHorizontalGlue());
        row1.setMaximumSize(new Dimension(Integer.MAX_VALUE, row1.getPreferredSize().height + 2));
        info.add(row1);

        JPanel detail = buildDetailRow(item);   // Σκηνοθετης/Ηθοποιοι/Συγγραφεας/Developer -- ονοματα clickable
        detail.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(detail);

        if (hasMeta) {
            JPanel row3=new JPanel(new FlowLayout(FlowLayout.LEFT,6,1)); row3.setOpaque(false); row3.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (!item.getStatusKey().isEmpty()) {
                JLabel pill = new JLabel(Main.statusLabel(item.getStatusKey()));
                pill.setFont(Theme.FONT_LABEL); pill.setOpaque(true);
                pill.setForeground(Color.WHITE); pill.setBackground(Theme.statusColor(item.getStatusKey()));
                pill.setBorder(new EmptyBorder(2,8,2,8));
                row3.add(pill);
            }
            if (showProgress) {
                ProgressBar pb = new ProgressBar(progress, col); pb.setPreferredSize(new Dimension(90, 6));
                row3.add(pb);
                JLabel pl = new JLabel(item.getProgressLabel()); pl.setFont(Theme.FONT_SMALL); pl.setForeground(Theme.txtMuted()); row3.add(pl);
            }
            if (item.isLent()) {
                JLabel lent = new JLabel("Δανεισμένο: " + item.getLentTo());
                lent.setFont(Theme.FONT_LABEL); lent.setOpaque(true); lent.setForeground(Color.WHITE);
                lent.setBackground(new Color(217,119,6)); lent.setBorder(new EmptyBorder(2,8,2,8));
                lent.setToolTipText(item.getLentDate().isEmpty() ? null : "Από " + item.getLentDate());
                row3.add(lent);
            }
            if (!dateInfo.isEmpty()) {
                JLabel dtl=new JLabel(dateInfo, new GlyphIcon(GlyphIcon.Kind.CALENDAR, col, 13, 13), SwingConstants.LEFT);
                dtl.setFont(Theme.FONT_SMALL); dtl.setForeground(col); dtl.setIconTextGap(4); row3.add(dtl);
            }
            info.add(row3);
        }

        JPanel row4=new JPanel(new FlowLayout(FlowLayout.LEFT,2,1)); row4.setOpaque(false); row4.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (int s=1;s<=5;s++) {
            JLabel star=new JLabel(s<=item.getRating()?"★":"☆");
            star.setFont(Theme.FONT_SYM); star.setForeground(s<=item.getRating()?Theme.starOn():Theme.starOff()); row4.add(star);
        }
        if (item.getTimesCompleted() > 1) {
            JLabel times = new JLabel("  ×" + item.getTimesCompleted());
            times.setFont(Theme.FONT_SMALL); times.setForeground(Theme.txtMuted());
            times.setToolTipText("Ολοκληρώθηκε " + item.getTimesCompleted() + " φορές");
            row4.add(times);
        }
        if (!item.getQuotes().isEmpty()) {
            JLabel q = new JLabel("  ❝ " + item.getQuotes().size()); q.setFont(Theme.FONT_SYM); q.setForeground(Theme.txtMuted());
            q.setToolTipText(notesTooltip("«" + item.getQuotes().get(0) + "»"));
            row4.add(q);
        }
        if (item.getNotes() != null && !item.getNotes().isEmpty()) {
            JLabel noteLbl = new JLabel(new GlyphIcon(GlyphIcon.Kind.NOTE, Theme.accent(), 15, 15));
            noteLbl.setBorder(new EmptyBorder(0,8,0,0));
            noteLbl.setToolTipText(notesTooltip(item.getNotes()));
            row4.add(noteLbl);
        }
        info.add(row4);

        if (hasTags) {
            JPanel row5=new JPanel(new FlowLayout(FlowLayout.LEFT,4,1)); row5.setOpaque(false); row5.setAlignmentX(Component.LEFT_ALIGNMENT);
            int shown=0;
            for (String tag : item.getTags()) {
                if (shown++ >= 4) { JLabel more=new JLabel("…"); more.setFont(Theme.FONT_SMALL); more.setForeground(Theme.txtMuted()); row5.add(more); break; }
                JLabel chip=new JLabel("#"+tag);
                chip.setFont(Theme.FONT_SMALL); chip.setForeground(Theme.accent());
                chip.setOpaque(true); chip.setBackground(Theme.surface2());
                chip.setBorder(new EmptyBorder(1,6,1,6));
                row5.add(chip);
            }
            info.add(row5);
        }
        card.add(info, BorderLayout.CENTER);

        JPanel btnCol = new JPanel(); btnCol.setOpaque(false); btnCol.setLayout(new BoxLayout(btnCol, BoxLayout.Y_AXIS));
        JButton editBtn = new JButton(new GlyphIcon(GlyphIcon.Kind.PENCIL, Theme.editCol(), 16, 16));
        editBtn.setBackground(Theme.editBg()); editBtn.setToolTipText("Επεξεργασία");
        editBtn.setBorderPainted(false); editBtn.setFocusPainted(false); editBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        editBtn.setPreferredSize(new Dimension(34,28)); editBtn.setMaximumSize(new Dimension(34,28));
        editBtn.addActionListener(e -> app.openItemDialog(item));

        JButton delBtn = new JButton(new GlyphIcon(GlyphIcon.Kind.TRASH, Theme.danger(), 16, 16));
        delBtn.setBackground(Theme.surface()); delBtn.setToolTipText("Διαγραφή (Delete)");
        delBtn.setBorderPainted(false); delBtn.setFocusPainted(false); delBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        delBtn.setPreferredSize(new Dimension(34,28)); delBtn.setMaximumSize(new Dimension(34,28));
        delBtn.addMouseListener(new MouseAdapter(){
            public void mouseEntered(MouseEvent e){ delBtn.setBackground(Theme.dangerBg()); }
            public void mouseExited(MouseEvent e) { delBtn.setBackground(Theme.surface()); }
        });
        delBtn.addActionListener(e -> app.deleteItems(List.of(item)));
        btnCol.add(editBtn); btnCol.add(Box.createVerticalStrut(4)); btnCol.add(delBtn); card.add(btnCol, BorderLayout.EAST);

        // Κλικ: προβολη · Ctrl+κλικ / Shift+κλικ: επιλογη · δεξι κλικ: μενου
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.addMouseListener(new MouseAdapter(){
            @Override public void mouseClicked(MouseEvent e){ app.handleItemClick(e, item); }
        });
        ImageDrop.install(app, card, path -> app.setCoverFromDrop(item, path));   // σερνεις εικονα -> νεο εξωφυλλο
        return card;
    }

    JComponent makeTile(MediaItem item) {
        ImageIcon cover = app.imageStore.loadThumb(item.getImagePath(), Main.TILE_W, Main.COVER_H);
        Color col = Theme.typeCol(item), colBg = Theme.typeBg(item);
        boolean selected = app.selection.contains(item);
        double progress = item.getProgressFraction();
        boolean showProgress = progress >= 0 && !"completed".equals(item.getStatusKey());
        JComponent tile = new JComponent() {
            boolean hover;
            { addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
                public void mouseClicked(MouseEvent e) { app.handleItemClick(e, item); }
            }); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int y0 = hover ? 0 : 2;   // ελαφρυ «σηκωμα» στο hover
                RoundRectangle2D shape = new RoundRectangle2D.Float(2, y0 + 2, Main.TILE_W, Main.COVER_H, 12, 12);
                // σκια
                g2.setColor(new Color(0, 0, 0, hover ? 40 : 22));
                g2.fill(new RoundRectangle2D.Float(3, y0 + 5, Main.TILE_W, Main.COVER_H, 12, 12));
                Shape oldClip = g2.getClip();
                g2.clip(shape);
                if (cover != null) {
                    g2.drawImage(cover.getImage(), 2, y0 + 2, null);
                } else {
                    g2.setPaint(new GradientPaint(0, y0, colBg, 0, y0 + Main.COVER_H, Theme.mix(colBg, col, 0.35f)));
                    g2.fill(shape);
                    g2.setColor(col);
                    g2.setFont(Fonts.ui(Font.BOLD, 44));
                    String ini = Fmt.initials(item.getTitle());
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(ini, 2 + (Main.TILE_W - fm.stringWidth(ini)) / 2, y0 + 2 + Main.COVER_H / 2 + fm.getAscent() / 3);
                    g2.setFont(Theme.FONT_LABEL);
                    String t = Fmt.typeLabel(item).toUpperCase(Locale.of("el"));
                    t = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
                    fm = g2.getFontMetrics();
                    g2.drawString(t, 2 + (Main.TILE_W - fm.stringWidth(t)) / 2, y0 + Main.COVER_H - 18);
                }
                if (showProgress) {
                    g2.setColor(new Color(0, 0, 0, 110));
                    g2.fillRect(2, y0 + 2 + Main.COVER_H - 6, Main.TILE_W, 6);
                    g2.setColor(Theme.accent());
                    g2.fillRect(2, y0 + 2 + Main.COVER_H - 6, (int) Math.round(Main.TILE_W * progress), 6);
                }
                g2.setClip(oldClip);
                // Τυπος (χρωματιστη κουκιδα) + αγαπημενο πανω δεξια
                if (item.isFavorite()) {
                    g2.setColor(new Color(0, 0, 0, 90));
                    g2.fill(new Ellipse2D.Float(Main.TILE_W - 26, y0 + 8, 22, 22));
                    new GlyphIcon(GlyphIcon.Kind.HEART, new Color(255, 92, 128), 14, 14).paintIcon(this, g2, Main.TILE_W - 22, y0 + 12);
                }
                if (!item.getStatusKey().isEmpty()) {
                    g2.setColor(Theme.statusColor(item.getStatusKey()));
                    g2.fill(new Ellipse2D.Float(10, y0 + 10, 10, 10));
                    g2.setColor(Color.WHITE); g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(new Ellipse2D.Float(10, y0 + 10, 10, 10));
                }
                if (selected || hover) {
                    g2.setColor(selected ? Theme.accent() : Theme.border());
                    g2.setStroke(new BasicStroke(selected ? 3f : 1.5f));
                    g2.draw(shape);
                }
                // Τιτλος (εως 2 γραμμες) + ετος · αστερια
                g2.setFont(Theme.FONT_CARD); g2.setColor(Theme.txt());
                List<String> lines = Ui.wrapText(item.getTitle(), g2.getFontMetrics(), Main.TILE_W - 4, 2);
                int ty = Main.COVER_H + Fonts.scaled(22);
                for (String ln : lines) { g2.drawString(ln, 3, ty); ty += Fonts.scaled(16); }
                g2.setFont(Theme.FONT_SMALL); g2.setColor(Theme.txtMuted());
                String meta = item.getYear() > 0 ? String.valueOf(item.getYear()) : "";
                g2.drawString(meta, 3, ty + 1);
                if (item.getRating() > 0) {
                    g2.setFont(Theme.FONT_SYM); g2.setColor(Theme.starOn());
                    String st = "★".repeat(item.getRating());
                    g2.drawString(st, Main.TILE_W - g2.getFontMetrics().stringWidth(st), ty + 1);
                }
                g2.dispose();
                ImageDrop.paintHint(g, this, 2, 2, Main.TILE_W, Main.COVER_H, "Εξώφυλλο");
            }
        };
        tile.setPreferredSize(new Dimension(Main.TILE_W + 6, Main.COVER_H + Fonts.scaled(62)));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        String tip = "<html><b>" + Fmt.htmlEsc(item.getTitle()) + "</b>" + (item.getYear() > 0 ? " (" + item.getYear() + ")" : "")
                + "<br>" + Fmt.htmlEsc(Fmt.typeLabel(item)) + (item.getGenre().isEmpty() ? "" : " · " + Fmt.htmlEsc(item.getGenre()))
                + (item.getStatusKey().isEmpty() ? "" : "<br>" + Fmt.htmlEsc(Main.statusLabel(item.getStatusKey())))
                + (item.getProgressLabel().isEmpty() ? "" : " · " + Fmt.htmlEsc(item.getProgressLabel())) + "</html>";
        tile.setToolTipText(tip);
        ImageDrop.install(app, tile, path -> app.setCoverFromDrop(item, path));
        return tile;
    }

    // Tooltip προεπισκοπησης σημειωσεων (HTML, με αναδιπλωση & περικοπη)
    static String notesTooltip(String notes) {
        String t = notes.length() > 400 ? notes.substring(0,400) + "..." : notes;
        t = t.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>");
        return "<html><div style='width:280px;padding:2px'>" + t + "</div></html>";
    }
}
