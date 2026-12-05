import javax.swing.*;
import javax.swing.border.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Διάλογος προσθήκης / επεξεργασίας καταχώρησης: φόρμα ανά τύπο, εξώφυλλο (με drag &amp; drop),
 * αναζήτηση στοιχείων online (TMDB / RAWG / Open Library / Google Books), ημερολόγιο επιλογής
 * ημερομηνίας και έλεγχοι εγκυρότητας πριν την αποθήκευση.
 */
final class ItemEditor {

    private final Main app;

    ItemEditor(Main app) { this.app = app; }

    // Αν υπαρχει ημερομηνια ολοκληρωσης (ταινια: παρακολουθηση), η κατασταση γινεται «Ολοκληρωμενο».
    void applyAutoComplete(MediaItem i) {
        String end = "";
        if (i instanceof Movie m)        end = m.getWatchDate();
        else if (i instanceof Series s)  end = s.getEndDate();
        else if (i instanceof Book b)    end = b.getEndDate();
        else if (i instanceof VideoGame g) end = g.getEndDate();
        if (end != null && !end.trim().isEmpty()) i.setStatusKey("completed");
    }

    // ── Παραθυρο καταχωρησης (νεα + επεξεργασια) ──────────────────────────────
    // Ενα παραθυρο για προσθηκη και επεξεργασια, με τα ιδια πεδια και τους ιδιους ελεγχους.
    // existing == null -> νεα καταχωρηση.
    void openEditDialog(MediaItem item) { openItemDialog(item); }

    void openItemDialog(MediaItem existing) {
        final boolean isNew = existing == null;
        final String[] type = { isNew ? Main.lastNewType : Fmt.typeKey(existing) };
        final String[] img  = { isNew ? "" : existing.getImagePath() };

        JDialog dlg = new JDialog(app, isNew ? "Νέα καταχώρηση" : "Επεξεργασία", true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(Theme.surface()); root.setBorder(new EmptyBorder(20,24,12,24));

        JLabel header = new JLabel(isNew ? "Νέα καταχώρηση" : "Επεξεργασία");
        header.setFont(Fonts.ui(Font.BOLD, 17)); header.setForeground(Theme.txt()); header.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(header); root.add(Ui.vgap(14));

        // ── Πεδια ──
        JTextField titleF = Ui.dialogField(isNew ? "" : existing.getTitle());
        JTextField yearF  = Ui.dialogField(isNew ? "" : (existing.getYear() > 0 ? String.valueOf(existing.getYear()) : ""));
        JTextField genreF = Ui.dialogField(isNew ? "" : existing.getGenre());
        JTextField ex1F = Ui.dialogField(""), ex2F = Ui.dialogField(""), pubF = Ui.dialogField("");
        JTextField d1F = Ui.dialogField(""), d2F = Ui.dialogField(""), platDateF = Ui.dialogField("");
        JTextField prog1F = Ui.dialogField(""), prog2F = Ui.dialogField("");
        // Διαρκεια: λεπτα ταινιας · επεισοδια + λεπτα/επεισοδιο · ωρες παιχνιδιου
        JTextField dur1F = Ui.dialogField(""), dur2F = Ui.dialogField("");
        // Σειρα / franchise (με προτασεις απο οσα υπαρχουν ηδη)
        JComboBox<String> franchiseBox = Ui.editableCombo(app.collection.stream().map(MediaItem::getFranchise)
                .filter(f -> !f.isEmpty()).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toArray(String[]::new));
        JTextField franchiseOrderF = Ui.dialogField("");
        // Ιδιοκτησια / δανεισμος
        JComboBox<String> formatBox = Ui.styledCombo(Main.FORMAT_LABELS);
        JTextField whereF = Ui.dialogField(""), lentToF = Ui.dialogField(""), lentDateF = Ui.dialogField("");
        JTextArea quotesA = new JTextArea(4, 20);
        quotesA.setLineWrap(true); quotesA.setWrapStyleWord(true);
        quotesA.setFont(Theme.FONT_BODY); quotesA.setBackground(Theme.surface2()); quotesA.setForeground(Theme.txt());
        quotesA.setCaretColor(Theme.txt()); quotesA.setBorder(new EmptyBorder(6,8,6,8));
        final String[] extId = { isNew ? "" : existing.getExternalId() };
        List<Object[]> logRows = new ArrayList<>();   // {JTextField ημ/νια, JComboBox βαθμος, JTextField σχολιο}
        JPanel logPanel = new JPanel(); logPanel.setOpaque(false); logPanel.setLayout(new BoxLayout(logPanel, BoxLayout.Y_AXIS));
        logPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        JCheckBox platCheck = new JCheckBox("Platinum Trophy");
        platCheck.setFont(Theme.FONT_SMALL); platCheck.setForeground(Theme.txt()); platCheck.setOpaque(false);
        platCheck.addActionListener(e -> platDateF.setEnabled(platCheck.isSelected()));
        RatingPanel rating = new RatingPanel(); rating.setAlignmentX(Component.LEFT_ALIGNMENT);
        JComboBox<String> statusBox = Ui.styledCombo(Main.STATUS_LABELS);
        JCheckBox favCheck = new JCheckBox("♥  Αγαπημένο");
        favCheck.setFont(Theme.FONT_SYM); favCheck.setForeground(Theme.txt()); favCheck.setOpaque(false);
        JTextField tagsF = Ui.dialogField("");
        JTextArea notesA = new JTextArea(4, 20);
        notesA.setLineWrap(true); notesA.setWrapStyleWord(true);
        notesA.setFont(Theme.FONT_BODY); notesA.setBackground(Theme.surface2()); notesA.setForeground(Theme.txt());
        notesA.setCaretColor(Theme.txt()); notesA.setBorder(new EmptyBorder(6,8,6,8));

        if (!isNew) {
            MediaItem it = existing;
            if (it instanceof Movie m) { ex1F.setText(m.getDirector()); ex2F.setText(m.getActors()); d1F.setText(m.getWatchDate()); }
            else if (it instanceof Series sr) {
                ex1F.setText(sr.getSeasons() > 0 ? String.valueOf(sr.getSeasons()) : ""); ex2F.setText(sr.getActors());
                d1F.setText(sr.getStartDate()); d2F.setText(sr.getEndDate());
                prog1F.setText(sr.getCurrentSeason() > 0 ? String.valueOf(sr.getCurrentSeason()) : "");
                prog2F.setText(sr.getCurrentEpisode() > 0 ? String.valueOf(sr.getCurrentEpisode()) : "");
            } else if (it instanceof Book b) {
                ex1F.setText(b.getAuthor()); ex2F.setText(b.getPages() > 0 ? String.valueOf(b.getPages()) : ""); pubF.setText(b.getPublisher());
                d1F.setText(b.getStartDate()); d2F.setText(b.getEndDate());
                prog1F.setText(b.getCurrentPage() > 0 ? String.valueOf(b.getCurrentPage()) : "");
            } else if (it instanceof VideoGame g) {
                ex1F.setText(g.getDeveloper()); ex2F.setText(g.getPlatform());
                d1F.setText(g.getStartDate()); d2F.setText(g.getEndDate());
                platCheck.setSelected(g.hasPlatinum()); platDateF.setText(g.getPlatinumDate());
                prog1F.setText(g.getProgressPercent() > 0 ? String.valueOf(g.getProgressPercent()) : "");
                dur1F.setText(g.getHoursPlayed() > 0 ? String.valueOf(g.getHoursPlayed()) : "");
            }
            if (it instanceof Movie m && m.getRuntime() > 0) dur1F.setText(String.valueOf(m.getRuntime()));
            if (it instanceof Series sr) {
                if (sr.getEpisodeCount() > 0) dur1F.setText(String.valueOf(sr.getEpisodeCount()));
                if (sr.getEpisodeRuntime() > 0) dur2F.setText(String.valueOf(sr.getEpisodeRuntime()));
            }
            franchiseBox.setSelectedItem(it.getFranchise());
            if (it.getFranchiseOrder() > 0) franchiseOrderF.setText(Fmt.fmtOrder(it.getFranchiseOrder()));
            formatBox.setSelectedIndex(Math.max(0, Arrays.asList(Main.FORMAT_KEYS).indexOf(it.getFormat())));
            whereF.setText(it.getWhereToGet()); lentToF.setText(it.getLentTo()); lentDateF.setText(it.getLentDate());
            quotesA.setText(String.join("\n\n", it.getQuotes()));
            rating.setRating(it.getRating());
            statusBox.setSelectedItem(Main.statusLabel(it.getStatusKey()));
            favCheck.setSelected(it.isFavorite());
            tagsF.setText(ImportExport.tagsToString(it.getTags()));
            notesA.setText(it.getNotes());
        }
        platDateF.setEnabled(platCheck.isSelected());

        // ── Επιλογη τυπου (μονο σε νεα καταχωρηση) ──
        JPanel typeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); typeRow.setOpaque(false);
        typeRow.setAlignmentX(Component.LEFT_ALIGNMENT); typeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        String[] tKeys = {"movie","series","book","game"}, tNames = {"Ταινία","Σειρά","Βιβλίο","Video Game"};
        List<ChipButton> typeChips = new ArrayList<>();

        // ── Εξωφυλλο (κλικ για επιλογη, ή συρε εδω μια εικονα) ──
        JLabel cover = new JLabel("", SwingConstants.CENTER);
        cover.setPreferredSize(new Dimension(96, 136)); cover.setMinimumSize(new Dimension(96, 136)); cover.setMaximumSize(new Dimension(96, 136));
        cover.setOpaque(true); cover.setBackground(Theme.surface2());
        cover.setBorder(BorderFactory.createDashedBorder(Theme.border(), 1.5f, 5, 3, true));
        cover.setFont(Theme.FONT_SMALL); cover.setForeground(Theme.txtMuted());
        cover.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cover.setToolTipText("Κλικ για επιλογή εικόνας — ή σύρε εδώ ένα αρχείο εικόνας");
        Runnable refreshCover = () -> {
            ImageIcon ic = app.imageStore.loadThumb(img[0], 92, 132);
            if (ic != null) { cover.setIcon(ic); cover.setText(""); cover.setBorder(new LineBorder(Theme.border(), 1, true)); }
            else { cover.setIcon(null); cover.setText("<html><center>Εξώφυλλο<br><small>κλικ ή σύρε<br>εικόνα εδώ</small></center></html>");
                   cover.setBorder(BorderFactory.createDashedBorder(Theme.border(), 1.5f, 5, 3, true)); }
        };
        refreshCover.run();
        cover.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { String p = chooseImageFile(); if (p != null) { img[0] = p; refreshCover.run(); } }
        });
        JButton removeImg = Ui.linkBtn("Αφαίρεση");
        removeImg.addActionListener(e -> { img[0] = ""; refreshCover.run(); });
        ImageDrop.install(app, cover, path -> { img[0] = path; refreshCover.run(); });
        ImageDrop.install(app, root,  path -> { img[0] = path; refreshCover.run(); });

        JPanel coverCol = new JPanel(); coverCol.setOpaque(false); coverCol.setLayout(new BoxLayout(coverCol, BoxLayout.Y_AXIS));
        cover.setAlignmentX(Component.LEFT_ALIGNMENT); removeImg.setAlignmentX(Component.LEFT_ALIGNMENT);
        coverCol.add(cover); coverCol.add(removeImg);

        // ── Τιτλος + αναζητηση online, ετος, ειδος ──
        JButton lookupBtn = Ui.smallBtn("Αναζήτηση online");
        lookupBtn.setIcon(new GlyphIcon(GlyphIcon.Kind.GLOBE, Theme.accent(), 14, 14));
        JPanel titleRow = new JPanel(new BorderLayout(6,0)); titleRow.setOpaque(false);
        titleRow.add(titleF, BorderLayout.CENTER); titleRow.add(lookupBtn, BorderLayout.EAST);
        JPanel yg = new JPanel(new GridLayout(1,2,8,0)); yg.setOpaque(false);
        yg.add(Ui.labeled("ΕΤΟΣ", yearF)); yg.add(Ui.labeled("ΕΙΔΟΣ", genreF));
        JPanel basics = new JPanel(); basics.setOpaque(false); basics.setLayout(new BoxLayout(basics, BoxLayout.Y_AXIS));
        JPanel titleBlock = Ui.labeled("ΤΙΤΛΟΣ *", titleRow);
        yg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        basics.add(titleBlock); basics.add(Ui.vgap(10)); yg.setAlignmentX(Component.LEFT_ALIGNMENT); basics.add(yg);
        JLabel lookupHint = new JLabel(" "); lookupHint.setFont(Theme.FONT_SMALL); lookupHint.setForeground(Theme.txtMuted());
        lookupHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        basics.add(Ui.vgap(8)); basics.add(lookupHint); basics.add(Box.createVerticalGlue());

        JPanel top = new JPanel(new BorderLayout(16,0)); top.setOpaque(false); top.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(coverCol, BorderLayout.WEST); top.add(basics, BorderLayout.CENTER);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));

        // ── Ειδικα πεδια ανα τυπο ──
        JPanel ex1Row = Ui.labeled("", ex1F), ex2Row = Ui.labeled("", ex2F), pubRow = Ui.labeled("ΕΚΔΟΤΗΣ", pubF);
        JPanel d1Row = Ui.labeled("", dateWithPicker(d1F)), d2Row = Ui.labeled("", dateWithPicker(d2F));
        JPanel datesRow = new JPanel(new GridLayout(1,2,8,0)); datesRow.setOpaque(false);
        datesRow.add(d1Row); datesRow.add(d2Row);
        JPanel platRow = new JPanel(new GridLayout(1,2,8,0)); platRow.setOpaque(false);
        platRow.add(platCheck); platRow.add(Ui.labeled("ΗΜ. PLATINUM", dateWithPicker(platDateF)));
        JPanel p1Row = Ui.labeled("", prog1F), p2Row = Ui.labeled("ΕΠΕΙΣΟΔΙΟ", prog2F);
        JPanel progRow = new JPanel(new GridLayout(1,2,8,0)); progRow.setOpaque(false);
        progRow.add(p1Row); progRow.add(p2Row);
        JPanel d1Wrap = Ui.labeled("", dur1F), d2Wrap = Ui.labeled("", dur2F);
        JLabel logHeader = Ui.formLabel("");
        JPanel durRow = new JPanel(new GridLayout(1,2,8,0)); durRow.setOpaque(false);
        durRow.add(d1Wrap); durRow.add(d2Wrap);
        for (JComponent c : new JComponent[]{ex1Row, ex2Row, pubRow, datesRow, platRow, progRow, durRow}) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT); c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        }

        Runnable updateTypeUI = () -> {
            String t = type[0];
            boolean movie = t.equals("movie"), series = t.equals("series"), book = t.equals("book"), game = t.equals("game");
            ((JLabel) ex1Row.getComponent(0)).setText(movie ? "ΣΚΗΝΟΘΕΤΗΣ" : series ? "ΣΕΖΟΝ (πλήθος)" : book ? "ΣΥΓΓΡΑΦΕΑΣ" : "DEVELOPER");
            ((JLabel) ex2Row.getComponent(0)).setText(movie || series ? "ΗΘΟΠΟΙΟΙ (χωρισμένοι με κόμμα)" : book ? "ΣΕΛΙΔΕΣ" : "PLATFORM");
            ((JLabel) d1Row.getComponent(0)).setText(movie ? "ΗΜ. ΠΑΡΑΚΟΛΟΥΘΗΣΗΣ" : "ΗΜ. ΕΝΑΡΞΗΣ");
            ((JLabel) d2Row.getComponent(0)).setText("ΗΜ. ΟΛΟΚΛΗΡΩΣΗΣ");
            d2Row.setVisible(!movie);
            pubRow.setVisible(book);
            platRow.setVisible(game);
            progRow.setVisible(!movie);
            ((JLabel) p1Row.getComponent(0)).setText(series ? "ΤΡΕΧΟΥΣΑ ΣΕΖΟΝ" : book ? "ΤΡΕΧΟΥΣΑ ΣΕΛΙΔΑ" : "ΠΡΟΟΔΟΣ (%)");
            p2Row.setVisible(series);
            durRow.setVisible(!book);
            ((JLabel) d1Wrap.getComponent(0)).setText(movie ? "ΔΙΑΡΚΕΙΑ (λεπτά)" : series ? "ΕΠΕΙΣΟΔΙΑ (σύνολο)" : "ΩΡΕΣ ΠΑΙΧΝΙΔΙΟΥ");
            ((JLabel) d2Wrap.getComponent(0)).setText("ΛΕΠΤΑ / ΕΠΕΙΣΟΔΙΟ");
            d2Wrap.setVisible(series);
            logHeader.setText(movie || series ? "ΤΟ ΞΑΝΑΕΙΔΑ" : book ? "ΤΟ ΞΑΝΑΔΙΑΒΑΣΑ" : "ΤΟ ΞΑΝΑΕΠΑΙΞΑ");
            genreF.setToolTipText(movie || series ? "π.χ. Δράμα, Θρίλερ" : book ? "π.χ. Μυθιστόρημα" : "π.χ. RPG");
            lookupHint.setText(book ? (Main.googleBooksKey.isBlank() ? "Βιβλία: για ελληνικά χρειάζεται κλειδί Google Books (Ρυθμίσεις)" : "Βιβλία: Google Books + Open Library")
                    : game ? (Main.rawgKey.isBlank() ? "Games: χρειάζεται δωρεάν κλειδί RAWG (Ρυθμίσεις)" : "Games: RAWG")
                    : (Main.tmdbKey.isBlank() ? "Ταινίες/σειρές: χρειάζεται δωρεάν κλειδί TMDB (Ρυθμίσεις)" : "Ταινίες/σειρές: TMDB"));
            for (ChipButton cb : typeChips) cb.setChipSelected(cb.key.equals(t));
            root.revalidate(); root.repaint();
        };
        if (isNew) {
            for (int i = 0; i < tKeys.length; i++) {
                ChipButton chip = new ChipButton(tNames[i], tKeys[i], tKeys[i].equals(type[0]));
                final String k = tKeys[i];
                chip.addActionListener(e -> {
                    if (k.equals(type[0])) return;
                    type[0] = k; ex1F.setText(""); ex2F.setText(""); pubF.setText(""); prog1F.setText(""); prog2F.setText("");
                    dur1F.setText(""); dur2F.setText(""); extId[0] = "";
                    updateTypeUI.run();
                });
                typeChips.add(chip); typeRow.add(chip);
            }
            root.add(typeRow); root.add(Ui.vgap(14));
        }
        root.add(top); root.add(Ui.vgap(12));
        root.add(ex1Row); root.add(Ui.vgap(10));
        root.add(ex2Row); root.add(Ui.vgap(10));
        root.add(pubRow); root.add(Ui.vgap(10));
        datesRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        root.add(datesRow); root.add(Ui.vgap(10));
        root.add(platRow); root.add(Ui.vgap(10));
        root.add(progRow); root.add(Ui.vgap(10));
        root.add(durRow); root.add(Ui.vgap(14));

        root.add(Ui.formLabel("ΒΑΘΜΟΛΟΓΙΑ")); root.add(Ui.vgap(4));
        root.add(rating); root.add(Ui.vgap(12));
        JPanel stRow = new JPanel(new GridLayout(1,2,8,0)); stRow.setOpaque(false); stRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        stRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        stRow.add(Ui.labeled("ΚΑΤΑΣΤΑΣΗ", statusBox));
        JPanel favWrap = new JPanel(new BorderLayout()); favWrap.setOpaque(false);
        favWrap.setBorder(new EmptyBorder(16,4,0,0)); favWrap.add(favCheck, BorderLayout.CENTER);
        stRow.add(favWrap);
        root.add(stRow); root.add(Ui.vgap(12));
        JPanel tagsRow = Ui.labeled("ΕΤΙΚΕΤΕΣ (χωρισμένες με κόμμα)", tagsF);
        tagsRow.setAlignmentX(Component.LEFT_ALIGNMENT); tagsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        root.add(tagsRow); root.add(Ui.vgap(12));
        root.add(Ui.formLabel("ΣΗΜΕΙΩΣΕΙΣ / ΣΧΟΛΙΑ")); root.add(Ui.vgap(4));
        JScrollPane notesSp = new JScrollPane(notesA);
        notesSp.setBorder(new LineBorder(Theme.border(),1,true)); notesSp.setAlignmentX(Component.LEFT_ALIGNMENT);
        notesSp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120)); notesSp.setPreferredSize(new Dimension(400, 96));
        notesSp.getViewport().setBackground(Theme.surface2());
        root.add(notesSp); root.add(Ui.vgap(20));

        // ── Συλλογη & ιδιοκτησια ──
        root.add(Ui.sectionTitle("Σειρά, ιδιοκτησία & δανεισμός")); root.add(Ui.vgap(10));
        JPanel frRow = new JPanel(new BorderLayout(8,0)); frRow.setOpaque(false); frRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        frRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        frRow.add(Ui.labeled("ΣΕΙΡΑ / FRANCHISE (π.χ. Dune, The Witcher)", franchiseBox), BorderLayout.CENTER);
        JPanel ordWrap = Ui.labeled("Νο ΣΤΗ ΣΕΙΡΑ", franchiseOrderF); ordWrap.setPreferredSize(new Dimension(110, 56));
        frRow.add(ordWrap, BorderLayout.EAST);
        root.add(frRow); root.add(Ui.vgap(10));
        JPanel ownRow = new JPanel(new GridLayout(1,2,8,0)); ownRow.setOpaque(false); ownRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        ownRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        ownRow.add(Ui.labeled("ΜΟΡΦΗ", formatBox)); ownRow.add(Ui.labeled("ΠΟΥ (π.χ. Netflix, Kindle, ράφι)", whereF));
        root.add(ownRow); root.add(Ui.vgap(10));
        JPanel lentRow = new JPanel(new GridLayout(1,2,8,0)); lentRow.setOpaque(false); lentRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        lentRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        lentRow.add(Ui.labeled("ΔΑΝΕΙΣΜΕΝΟ ΣΕ", lentToF)); lentRow.add(Ui.labeled("ΗΜ. ΔΑΝΕΙΣΜΟΥ", dateWithPicker(lentDateF)));
        root.add(lentRow); root.add(Ui.vgap(20));

        // ── Επαναληψεις (ξαναειδα / ξαναδιαβασα / ξαναεπαιξα) ──
        root.add(logHeader); root.add(Ui.vgap(6));
        root.add(logPanel);
        Runnable[] relayoutLog = new Runnable[1];
        java.util.function.Consumer<MediaItem.LogEntry> addLogRow = le -> {
            JTextField df = Ui.dialogField(le.getDate());
            JComboBox<String> rc = Ui.styledCombo(new String[]{"—", "★", "★★", "★★★", "★★★★", "★★★★★"});
            rc.setFont(Theme.FONT_SYM); rc.setSelectedIndex(le.getRating());
            rc.setPreferredSize(new Dimension(110, 32));
            JTextField nf = Ui.dialogField(le.getNote()); nf.setToolTipText("Σχόλιο (προαιρετικό)");
            Object[] rowData = {df, rc, nf};
            JPanel row = new JPanel(new BorderLayout(6,0)); row.setOpaque(false); row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36)); row.setBorder(new EmptyBorder(0,0,4,0));
            JPanel left = new JPanel(new BorderLayout(6,0)); left.setOpaque(false);
            JPanel dp = dateWithPicker(df); dp.setPreferredSize(new Dimension(150, 32));
            left.add(dp, BorderLayout.WEST); left.add(rc, BorderLayout.CENTER);
            JButton rm = Ui.iconBtn(null, "Αφαίρεση"); rm.setText("✕"); rm.setFont(Theme.FONT_SYM);
            row.add(left, BorderLayout.WEST); row.add(nf, BorderLayout.CENTER); row.add(rm, BorderLayout.EAST);
            rm.addActionListener(ev -> { logRows.remove(rowData); logPanel.remove(row); relayoutLog[0].run(); });
            logRows.add(rowData); logPanel.add(row);
        };
        relayoutLog[0] = () -> { logPanel.revalidate(); logPanel.repaint(); root.revalidate(); };
        if (!isNew) for (MediaItem.LogEntry le : existing.getWatchLog()) addLogRow.accept(le);
        JButton addLog = Ui.linkBtn("+ Προσθήκη επανάληψης");
        addLog.addActionListener(e -> {
            addLogRow.accept(new MediaItem.LogEntry(LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), rating.getRating(), ""));
            relayoutLog[0].run();
        });
        root.add(addLog); root.add(Ui.vgap(16));

        // ── Αποσπασματα ──
        root.add(Ui.formLabel("ΑΠΟΣΠΑΣΜΑΤΑ (ένα κενό διάστημα γραμμής ανάμεσα σε κάθε απόσπασμα)")); root.add(Ui.vgap(4));
        JScrollPane quotesSp = new JScrollPane(quotesA);
        quotesSp.setBorder(new LineBorder(Theme.border(),1,true)); quotesSp.setAlignmentX(Component.LEFT_ALIGNMENT);
        quotesSp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130)); quotesSp.setPreferredSize(new Dimension(400, 100));
        quotesSp.getViewport().setBackground(Theme.surface2());
        root.add(quotesSp); root.add(Ui.vgap(8));
        updateTypeUI.run();

        // ── Αναζητηση online ──
        lookupBtn.addActionListener(e -> {
            String q = titleF.getText().trim();
            if (q.isEmpty()) { app.showToast("Γράψε πρώτα έναν τίτλο για αναζήτηση", false); titleF.requestFocusInWindow(); return; }
            runLookup(dlg, lookupBtn, type[0], q, r -> {
                if (!r.title.isEmpty()) titleF.setText(r.title);
                if (r.year > 0) yearF.setText(String.valueOf(r.year));
                if (!r.genre.isEmpty()) genreF.setText(r.genre);
                switch (type[0]) {
                    case "movie" -> { if (!r.person.isEmpty()) ex1F.setText(r.person); if (!r.cast.isEmpty()) ex2F.setText(r.cast);
                                      if (r.runtime > 0) dur1F.setText(String.valueOf(r.runtime)); }
                    case "series" -> { if (r.number > 0) ex1F.setText(String.valueOf(r.number)); if (!r.cast.isEmpty()) ex2F.setText(r.cast);
                                       if (r.episodes > 0) dur1F.setText(String.valueOf(r.episodes));
                                       if (r.episodeRuntime > 0) dur2F.setText(String.valueOf(r.episodeRuntime)); }
                    case "book" -> { if (!r.person.isEmpty()) ex1F.setText(r.person); if (r.number > 0) ex2F.setText(String.valueOf(r.number));
                                     if (!r.publisher.isEmpty()) pubF.setText(r.publisher); }
                    case "game" -> { if (!r.person.isEmpty()) ex1F.setText(r.person); if (!r.platform.isEmpty()) ex2F.setText(r.platform); }
                }
                if (!r.externalId.isEmpty()) extId[0] = r.externalId;
            }, coverPath -> { img[0] = coverPath; refreshCover.run(); });
        });

        // ── Κουμπια ──
        JPanel btnRow = new JPanel(new BorderLayout()); btnRow.setBackground(Theme.surface());
        btnRow.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,Theme.border()), new EmptyBorder(10,24,12,24)));
        JLabel hint = new JLabel("Enter: αποθήκευση  ·  Esc: κλείσιμο"); hint.setFont(Theme.FONT_SMALL); hint.setForeground(Theme.txtMuted());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setOpaque(false);
        JButton cancelBtn = Ui.smallBtn("Ακύρωση"); cancelBtn.addActionListener(e -> dlg.dispose());
        JButton saveBtn = Ui.primaryBtn(isNew ? "Προσθήκη" : "Αποθήκευση");
        btns.add(cancelBtn); btns.add(saveBtn);
        btnRow.add(hint, BorderLayout.WEST); btnRow.add(btns, BorderLayout.EAST);

        saveBtn.addActionListener(e -> {
            String t = type[0];
            String title = titleF.getText().trim();
            if (title.isEmpty()) { app.showToast("Ο τίτλος είναι υποχρεωτικός", false); titleF.requestFocusInWindow(); return; }
            int year, num2 = 0, p1, p2, du1, du2;
            double fOrder;
            try {
                year = Fmt.parseIntOrZero(yearF.getText());
                du1 = Fmt.parseIntOrZero(dur1F.getText());
                du2 = Fmt.parseIntOrZero(dur2F.getText());
                String fo = franchiseOrderF.getText().trim().replace(',', '.');
                fOrder = fo.isEmpty() ? 0 : Double.parseDouble(fo);
                if (t.equals("series")) Fmt.parseIntOrZero(ex1F.getText());
                if (t.equals("book"))   num2 = Fmt.parseIntOrZero(ex2F.getText());
                p1 = Fmt.parseIntOrZero(prog1F.getText());
                p2 = Fmt.parseIntOrZero(prog2F.getText());
            } catch (NumberFormatException ex) {
                app.showToast("Έτος, σεζόν, σελίδες, διάρκεια, πρόοδος και Νο σειράς δέχονται μόνο αριθμούς", false); return;
            }
            if (year != 0 && (year < 1800 || year > LocalDate.now().getYear() + 10)) {
                app.showToast("Το έτος δεν φαίνεται σωστό (" + year + ")", false); yearF.requestFocusInWindow(); return;
            }
            if (t.equals("book") && num2 > 0 && p1 > num2) { app.showToast("Η τρέχουσα σελίδα είναι μεγαλύτερη από τις σελίδες του βιβλίου", false); return; }
            List<String> allDates = new ArrayList<>(List.of(d1F.getText(), d2F.getText(), platDateF.getText(), lentDateF.getText()));
            for (Object[] lr : logRows) allDates.add(((JTextField) lr[0]).getText());
            String bad = Fmt.firstBadDate(allDates.toArray(new String[0]));
            if (bad != null) { app.showToast("Η ημερομηνία «" + bad + "» πρέπει να είναι της μορφής ηη/μμ/εεεε", false); return; }

            List<JTextField> personFields = switch (t) {
                case "movie" -> List.of(ex1F, ex2F);
                case "series" -> List.of(ex2F);
                default -> List.of(ex1F);
            };
            if (!confirmPersonNames(dlg, existing, personFields)) return;

            MediaItem item = existing;
            if (isNew) {
                final int fy = year;
                boolean dup = app.collection.stream().anyMatch(i -> Fmt.typeKey(i).equals(t) && Main.norm(i.getTitle()).equals(Main.norm(title)) && i.getYear() == fy);
                if (dup) {
                    int c = JOptionPane.showConfirmDialog(dlg, "Υπάρχει ήδη καταχώρηση «" + title + "»" + (year > 0 ? " (" + year + ")" : "")
                            + ". Να προστεθεί ξανά;", "Πιθανό διπλότυπο", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (c != JOptionPane.YES_OPTION) return;
                }
                String e1 = ex1F.getText().trim(), e2 = ex2F.getText().trim();
                if (t.equals("series")) e1 = String.valueOf(Fmt.parseIntOrZero(e1));
                if (t.equals("book"))   e2 = String.valueOf(num2);
                item = MediaItemFactory.create(t, title, year, genreF.getText().trim(), e1, e2);
                if (item == null) return;
            }
            app.pushUndo();
            item.setTitle(title); item.setYear(year); item.setGenre(genreF.getText().trim());
            String d1 = d1F.getText().trim(), d2 = d2F.getText().trim();
            if (item instanceof Movie m) { m.setDirector(ex1F.getText()); m.setActors(ex2F.getText()); m.setWatchDate(d1); }
            else if (item instanceof Series sr) {
                sr.setSeasons(Fmt.parseIntOrZero(ex1F.getText())); sr.setActors(ex2F.getText());
                sr.setStartDate(d1); sr.setEndDate(d2); sr.setCurrentSeason(p1); sr.setCurrentEpisode(p2);
            } else if (item instanceof Book b) {
                b.setAuthor(ex1F.getText()); b.setPages(num2); b.setPublisher(pubF.getText());
                b.setStartDate(d1); b.setEndDate(d2); b.setCurrentPage(p1);
            } else if (item instanceof VideoGame g) {
                g.setDeveloper(ex1F.getText()); g.setPlatform(ex2F.getText());
                g.setStartDate(d1); g.setEndDate(d2);
                g.setHasPlatinum(platCheck.isSelected()); g.setPlatinumDate(platCheck.isSelected() ? platDateF.getText().trim() : "");
                g.setProgressPercent(p1); g.setHoursPlayed(du1);
            }
            if (item instanceof Movie m) m.setRuntime(du1);
            if (item instanceof Series sr) { sr.setEpisodeCount(du1); sr.setEpisodeRuntime(du2); }
            Object fr = franchiseBox.isEditable() ? franchiseBox.getEditor().getItem() : franchiseBox.getSelectedItem();
            item.setFranchise(fr == null ? "" : fr.toString());
            item.setFranchiseOrder(fOrder);
            item.setFormat(Main.FORMAT_KEYS[Math.max(0, formatBox.getSelectedIndex())]);
            item.setWhereToGet(whereF.getText());
            item.setLentTo(lentToF.getText()); item.setLentDate(lentToF.getText().isBlank() ? "" : lentDateF.getText());
            item.setExternalId(extId[0]);
            List<MediaItem.LogEntry> log = new ArrayList<>();
            for (Object[] lr : logRows) {
                String ld = ((JTextField) lr[0]).getText().trim();
                @SuppressWarnings("unchecked") int lrt = ((JComboBox<String>) lr[1]).getSelectedIndex();
                String ln = ((JTextField) lr[2]).getText().trim();
                if (!ld.isEmpty() || lrt > 0 || !ln.isEmpty()) log.add(new MediaItem.LogEntry(ld, lrt, ln));
            }
            item.setWatchLog(log);
            item.setQuotes(Arrays.asList(quotesA.getText().split("\\n\\s*\\n")));
            item.setRating(rating.getRating());
            item.setImagePath(app.imageStore.persist(img[0]));
            item.setNotes(notesA.getText().trim());
            item.setStatusKey(Main.statusKeyFromLabel((String) statusBox.getSelectedItem()));
            item.setFavorite(favCheck.isSelected());
            item.setTags(ImportExport.parseTags(tagsF.getText()));
            applyAutoComplete(item);
            if (isNew) {
                item.setAdded(System.currentTimeMillis());
                app.collection.add(item);
                Main.lastNewType = t; app.savePrefs();
                app.selection.clear(); app.selection.add(item);
            }
            app.refreshList();
            app.showToast("«" + title + "» " + (isNew ? "προστέθηκε" : "ενημερώθηκε"), true);
            dlg.dispose();
        });

        JScrollPane sp = new JScrollPane(root, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.getViewport().setBackground(Theme.surface());
        sp.getVerticalScrollBar().setUnitIncrement(32);
        JPanel content = new JPanel(new BorderLayout()); content.setBackground(Theme.surface());
        content.add(sp, BorderLayout.CENTER); content.add(btnRow, BorderLayout.SOUTH);
        dlg.setContentPane(content);
        dlg.getRootPane().setDefaultButton(saveBtn);
        app.bindEscape(dlg);
        dlg.getRootPane().registerKeyboardAction(e -> saveBtn.doClick(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dlg.setSize(600, Math.min(800, Toolkit.getDefaultToolkit().getScreenSize().height - 80));
        dlg.setMinimumSize(new Dimension(520, 480));
        dlg.setLocationRelativeTo(app);
        SwingUtilities.invokeLater(titleF::requestFocusInWindow);
        dlg.setVisible(true);
    }
    // Αν ενα ονομα (σκηνοθετης, ηθοποιος, συγγραφεας, developer) μοιαζει με ατομο που υπαρχει ηδη
    // με αλλη γραφη (π.χ. «Tolkien» και «J.R.R. Tolkien»), ρωταμε αν εννοειται το ιδιο, ωστε να μη
    // δημιουργηθει διπλο προσωπο. Επιστρεφει false αν ο χρηστης πατησει «Πίσω».
    boolean confirmPersonNames(JDialog dlg, MediaItem editing, List<JTextField> fields) {
        Map<String, Integer> known = PersonNames.known(app.collection, editing);
        for (PersonStore.Person p : app.people.all()) {
            String pn = Main.norm(p.getName());
            if (known.keySet().stream().noneMatch(k -> Main.norm(k).equals(pn))) known.put(p.getName(), 0);
        }
        List<Object[]> found = new ArrayList<>();          // {πεδιο, οπως γραφτηκε, προταση, checkbox}
        Set<String> seen = new HashSet<>();
        for (JTextField f : fields)
            for (String typed : Main.splitNames(f.getText())) {
                if (!seen.add(Main.norm(typed))) continue;
                String sug = PersonNames.suggestion(typed, known);
                if (sug == null) continue;
                int n = known.getOrDefault(sug, 0);
                JCheckBox cb = new JCheckBox("<html>«" + Fmt.htmlEsc(typed) + "»  →  <b>«" + Fmt.htmlEsc(sug) + "»</b>"
                        + (n > 0 ? "  <span style='color:" + Fmt.hex(Theme.txtMuted()) + "'>(" + n + (n == 1 ? " καταχώρηση" : " καταχωρήσεις") + ")</span>" : "")
                        + "</html>", true);
                cb.setOpaque(false); cb.setFont(Theme.FONT_BODY); cb.setForeground(Theme.txt());
                found.add(new Object[]{f, typed, sug, cb});
            }
        if (found.isEmpty()) return true;

        JPanel p = new JPanel(); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); p.setOpaque(false);
        JTextArea msg = Ui.wrapText(found.size() == 1
                ? "Το όνομα μοιάζει με άτομο που υπάρχει ήδη στη συλλογή με άλλη γραφή. Να χρησιμοποιηθεί το υπάρχον, ώστε να μη γίνει διπλό;"
                : "Κάποια ονόματα μοιάζουν με άτομα που υπάρχουν ήδη στη συλλογή με άλλη γραφή. Να χρησιμοποιηθούν τα υπάρχοντα (τα επιλεγμένα), ώστε να μη γίνουν διπλά;",
                Theme.FONT_BODY, Theme.txt());
        msg.setAlignmentX(Component.LEFT_ALIGNMENT); msg.setColumns(34);
        p.add(msg); p.add(Ui.vgap(10));
        for (Object[] r : found) { JCheckBox cb = (JCheckBox) r[3]; cb.setAlignmentX(Component.LEFT_ALIGNMENT); p.add(cb); }
        Object[] opts = {"Συνέχεια", "Πίσω"};
        int c = JOptionPane.showOptionDialog(dlg, p, "Ίδιο πρόσωπο;", JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
        if (c != 0) return false;
        for (Object[] r : found) {
            if (!((JCheckBox) r[3]).isSelected()) continue;
            JTextField f = (JTextField) r[0];
            f.setText(PersonNames.replaceIn(f.getText(), (String) r[1], (String) r[2]));
        }
        return true;
    }

    // Ολα τα μελη μιας σειρας, ταξινομημενα κατα αριθμο και μετα κατα ετος
    List<MediaItem> franchiseMembers(String franchise) {
        String f = Main.norm(franchise);
        return app.collection.stream().filter(i -> !i.getFranchise().isEmpty() && Main.norm(i.getFranchise()).equals(f))
                .sorted(Comparator.comparingDouble((MediaItem i) -> i.getFranchiseOrder() <= 0 ? 9999 : i.getFranchiseOrder())
                        .thenComparingInt(MediaItem::getYear).thenComparing(i -> i.getTitle().toLowerCase()))
                .collect(Collectors.toList());
    }
    // Το πρωτο μετα απο αυτο που δεν εχει ολοκληρωθει (ή null)
    MediaItem nextInFranchise(MediaItem item) {
        List<MediaItem> fam = franchiseMembers(item.getFranchise());
        int idx = fam.indexOf(item);
        for (int k = idx + 1; k < fam.size(); k++) if (!"completed".equals(fam.get(k).getStatusKey())) return fam.get(k);
        return null;
    }

    // ── Αναζητηση online: αναζητηση -> επιλογη αποτελεσματος -> λεπτομερειες + εξωφυλλο ──
    void runLookup(JDialog owner, JButton btn, String type, String query,
                           java.util.function.Consumer<MetadataLookup.Result> onResult,
                           java.util.function.Consumer<String> onCover) {
        MetadataLookup.Keys keys = new MetadataLookup.Keys(Main.tmdbKey, Main.rawgKey, Main.tmdbLang, Main.googleBooksKey);
        String oldText = btn.getText();
        btn.setEnabled(false); btn.setText("Αναζήτηση…");
        owner.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        Runnable reset = () -> { btn.setEnabled(true); btn.setText(oldText); owner.setCursor(Cursor.getDefaultCursor()); };
        new SwingWorker<List<MetadataLookup.Result>, Void>() {
            @Override protected List<MetadataLookup.Result> doInBackground() throws Exception {
                return MetadataLookup.search(type, query, keys);
            }
            @Override protected void done() {
                List<MetadataLookup.Result> results;
                try { results = get(); }
                catch (java.util.concurrent.ExecutionException ex) {
                    reset.run();
                    Throwable c = ex.getCause();
                    String msg = c instanceof MetadataLookup.LookupException ? c.getMessage()
                            : "Δεν ήταν δυνατή η αναζήτηση. Έλεγξε τη σύνδεσή σου στο διαδίκτυο.";
                    JOptionPane.showMessageDialog(owner, msg, "Αναζήτηση online", JOptionPane.WARNING_MESSAGE);
                    return;
                } catch (InterruptedException ex) { reset.run(); return; }
                if (results.isEmpty()) { reset.run(); app.showToast("Δεν βρέθηκαν αποτελέσματα για «" + query + "»", false); return; }
                MetadataLookup.Result chosen = results.size() == 1 ? results.get(0) : chooseLookupResult(owner, results);
                if (chosen == null) { reset.run(); return; }
                btn.setText("Λήψη στοιχείων…");
                new SwingWorker<File, Void>() {
                    @Override protected File doInBackground() throws Exception {
                        MetadataLookup.details(chosen, keys);
                        try { return MetadataLookup.downloadCover(chosen.coverUrl); } catch (IOException ex) { return null; }
                    }
                    @Override protected void done() {
                        reset.run();
                        try {
                            File coverFile = get();
                            onResult.accept(chosen);
                            if (coverFile != null) onCover.accept(coverFile.getAbsolutePath());
                            app.showToast("Τα στοιχεία συμπληρώθηκαν από " + chosen.source + " — έλεγξέ τα πριν την αποθήκευση", true);
                        } catch (Exception ex) {
                            onResult.accept(chosen);   // τουλαχιστον τα βασικα της αναζητησης
                            app.showToast("Συμπληρώθηκαν μόνο τα βασικά στοιχεία", false);
                        }
                    }
                }.execute();
            }
        }.execute();
    }

    MetadataLookup.Result chooseLookupResult(JDialog owner, List<MetadataLookup.Result> results) {
        JDialog d = new JDialog(owner, "Διάλεξε αποτέλεσμα", true);
        DefaultListModel<MetadataLookup.Result> model = new DefaultListModel<>();
        results.forEach(model::addElement);
        JList<MetadataLookup.Result> list = new JList<>(model);
        list.setSelectedIndex(0);
        list.setBackground(Theme.surface()); list.setFixedCellHeight(-1);
        list.setCellRenderer((l, v, idx, sel, foc) -> {
            JLabel lab = new JLabel("<html><b>" + Fmt.htmlEsc(v.title) + "</b>" + (v.year > 0 ? " &nbsp;<span style='color:" + Fmt.hex(sel ? Color.WHITE : Theme.txtMuted()) + "'>" + v.year + "</span>" : "")
                    + (v.person.isEmpty() && v.platform.isEmpty() ? "" : "<br><span style='font-size:90%'>" + Fmt.htmlEsc(v.person.isEmpty() ? v.platform : v.person) + "</span>")
                    + "</html>");
            lab.setFont(Theme.FONT_BODY); lab.setOpaque(true);
            lab.setBorder(new EmptyBorder(7,12,7,12));
            lab.setBackground(sel ? Theme.accent() : Theme.surface()); lab.setForeground(sel ? Color.WHITE : Theme.txt());
            return lab;
        });
        final MetadataLookup.Result[] pick = { null };
        Runnable choose = () -> { pick[0] = list.getSelectedValue(); d.dispose(); };
        list.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) choose.run(); } });
        list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "choose");
        list.getActionMap().put("choose", new AbstractAction() { public void actionPerformed(ActionEvent e) { choose.run(); } });
        JScrollPane sp = new JScrollPane(list); sp.setBorder(new LineBorder(Theme.border(), 1));
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8)); south.setBackground(Theme.surface());
        JButton cancel = Ui.smallBtn("Ακύρωση"); cancel.addActionListener(e -> d.dispose());
        JButton ok = Ui.primaryBtn("Επιλογή"); ok.addActionListener(e -> choose.run());
        south.add(cancel); south.add(ok);
        JPanel c = new JPanel(new BorderLayout()); c.setBackground(Theme.surface()); c.setBorder(new EmptyBorder(10,10,0,10));
        JLabel info = new JLabel("Βρέθηκαν " + results.size() + " αποτελέσματα — διπλό κλικ ή Enter για επιλογή");
        info.setFont(Theme.FONT_SMALL); info.setForeground(Theme.txtMuted()); info.setBorder(new EmptyBorder(0,2,8,0));
        c.add(info, BorderLayout.NORTH); c.add(sp, BorderLayout.CENTER); c.add(south, BorderLayout.SOUTH);
        d.setContentPane(c); app.bindEscape(d);
        d.setSize(460, 420); d.setLocationRelativeTo(owner);
        d.setVisible(true);
        return pick[0];
    }
    JPanel dialogDateRow(String label, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(0,4)); p.setOpaque(false); p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        p.add(Ui.formLabel(label), BorderLayout.NORTH);
        p.add(dateWithPicker(field), BorderLayout.CENTER);
        return p;
    }

    // -- Εικονες ---------------------------------------------------------------
    // (η αποθηκευση, η κλιμακωση και το cache γινονται στο ImageStore)

    String chooseImageFile() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Επιλογή εικόνας");
        fc.setAcceptAllFileFilterUsed(false);
        fc.setFileFilter(new FileNameExtensionFilter("Εικόνες (jpg, png, gif, bmp)", "jpg","jpeg","png","gif","bmp"));
        if (fc.showOpenDialog(app) != JFileChooser.APPROVE_OPTION) return null;
        return fc.getSelectedFile().getAbsolutePath();
    }

    // ── Date picker ───────────────────────────────────────────────────────────
    JButton datePickerButton(JTextField target) {
        JButton b = new JButton(new GlyphIcon(GlyphIcon.Kind.CALENDAR, Theme.txtMuted(), 16, 16));
        b.setToolTipText("Επιλογή ημερομηνίας");
        b.setBackground(Theme.surface2()); b.setBorder(new LineBorder(Theme.border(),1,true));
        b.setFocusPainted(false); b.setContentAreaFilled(true);
        b.setPreferredSize(new Dimension(34, 30));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> showCalendar(b, target));
        return b;
    }
    // Τυλιγει ενα πεδιο ημερομηνιας μαζι με κουμπι ημερολογιου
    JPanel dateWithPicker(JTextField field) {
        JPanel p = new JPanel(new BorderLayout(4,0)); p.setOpaque(false);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        p.add(field, BorderLayout.CENTER);
        p.add(datePickerButton(field), BorderLayout.EAST);
        return p;
    }
    void showCalendar(JComponent anchor, JTextField target) {
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(new LineBorder(Theme.border(),1));
        popup.setBackground(Theme.surface());
        LocalDate init;
        try { init = LocalDate.parse(target.getText().trim(), DateTimeFormatter.ofPattern("dd/MM/uuuu")); }
        catch (Exception ex) { init = LocalDate.now(); }
        CalendarPanel cal = new CalendarPanel(init, d -> {
            target.setText(d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
            popup.setVisible(false);
        });
        popup.add(cal);
        popup.show(anchor, -180, anchor.getHeight());
    }

    // Συμπαγες ημερολογιο επιλογης ημερας
    class CalendarPanel extends JPanel {
        private YearMonth shown;
        private final java.util.function.Consumer<LocalDate> onPick;
        private final JLabel headerLbl = new JLabel("", SwingConstants.CENTER);
        private final JPanel grid = new JPanel(new GridLayout(0,7,2,2));
        CalendarPanel(LocalDate init, java.util.function.Consumer<LocalDate> onPick) {
            this.shown = YearMonth.from(init); this.onPick = onPick;
            setLayout(new BorderLayout(0,6)); setBackground(Theme.surface()); setBorder(new EmptyBorder(8,8,8,8));
            setPreferredSize(new Dimension(230, 230));

            JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
            JButton prev = navBtn("‹"); prev.addActionListener(e -> { shown=shown.minusMonths(1); rebuild(); });
            JButton next = navBtn("›"); next.addActionListener(e -> { shown=shown.plusMonths(1); rebuild(); });
            headerLbl.setFont(Fonts.ui(Font.BOLD,13)); headerLbl.setForeground(Theme.txt());
            head.add(prev, BorderLayout.WEST); head.add(headerLbl, BorderLayout.CENTER); head.add(next, BorderLayout.EAST);
            add(head, BorderLayout.NORTH);

            grid.setOpaque(false);
            add(grid, BorderLayout.CENTER);

            JButton today = navBtn("Σήμερα");
            today.addActionListener(e -> onPick.accept(LocalDate.now()));
            JPanel south = new JPanel(new FlowLayout(FlowLayout.CENTER,0,0)); south.setOpaque(false); south.add(today);
            add(south, BorderLayout.SOUTH);

            rebuild();
        }
        // Σημειωση: τα κουμπια εδω ζωγραφιζονται χειροκινητα (contentAreaFilled=false + δικο
        // μας paintComponent), οπως και το Ui.smallBtn() -- οχι με το προεπιλεγμενο "γεμισμα"
        // του Windows L&F (setContentAreaFilled(true)), το οποιο σε καποιες περιπτωσεις αγνοει το
        // custom background/foreground χρωμα ενος μικρου JButton και εμφανιζει το κουμπι κενο.
        private JButton navBtn(String t) {
            JButton b = new JButton(t){
                @Override protected void paintComponent(Graphics g){
                    Graphics2D g2=(Graphics2D)g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(getBackground());
                    g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),6,6));
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            b.setFont(Theme.FONT_SMALL); b.setForeground(Theme.txt());
            b.setBackground(Theme.surface2()); b.setBorder(new EmptyBorder(3,8,3,8));
            b.setFocusPainted(false); b.setContentAreaFilled(false); b.setOpaque(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            return b;
        }
        private void rebuild() {
            headerLbl.setText(shown.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.of("el")) + " " + shown.getYear());
            grid.removeAll();
            String[] dn = {"Δε","Τρ","Τε","Πε","Πα","Σα","Κυ"};
            for (String d : dn) { JLabel l=new JLabel(d,SwingConstants.CENTER); l.setFont(Theme.FONT_LABEL); l.setForeground(Theme.txtMuted()); grid.add(l); }
            LocalDate first = shown.atDay(1);
            int lead = first.getDayOfWeek().getValue() - 1; // Δευτερα=0
            for (int i=0;i<lead;i++) grid.add(new JLabel(""));
            int days = shown.lengthOfMonth();
            LocalDate todayD = LocalDate.now();
            for (int d=1; d<=days; d++) {
                final LocalDate date = shown.atDay(d);
                boolean isToday = date.equals(todayD);
                Color dayBg = isToday ? Theme.accent() : Theme.surface2();
                Color dayFg = isToday ? Color.WHITE : Theme.txt();
                JButton b = new JButton(String.valueOf(d)){
                    @Override protected void paintComponent(Graphics g){
                        Graphics2D g2=(Graphics2D)g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(getBackground());
                        g2.fill(new RoundRectangle2D.Float(1,1,getWidth()-2,getHeight()-2,8,8));
                        g2.dispose();
                        super.paintComponent(g);
                    }
                };
                b.setFont(Theme.FONT_SMALL);
                b.setBackground(dayBg);
                b.setForeground(dayFg);
                b.setBorder(new EmptyBorder(4,0,4,0)); b.setFocusPainted(false);
                b.setContentAreaFilled(false); b.setOpaque(false);
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                b.addActionListener(e -> onPick.accept(date));
                grid.add(b);
            }
            grid.revalidate(); grid.repaint();
        }
    }
}
