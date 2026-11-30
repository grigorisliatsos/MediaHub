import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.plaf.basic.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.*;
import javax.imageio.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

public class Main extends JFrame {

    // ── Auto-save path ────────────────────────────────────────────────────────
    private static final File DEFAULT_SAVE_FILE =
            new File(System.getProperty("user.home"), "mediahub_collection.csv");

    // Κυριο αρχειο αποθηκευσης (JSON). Το CSV κρατιεται μονο ως παλιο αντιγραφο.
    private static final File DEFAULT_JSON_FILE =
            new File(System.getProperty("user.home"), "mediahub_collection.json");

    // ── Φακελος αποθηκευσης εικονων (δικα μας αντιγραφα, ανεξαρτητα απο τα πρωτοτυπα)
    private static final File IMAGE_DIR =
            new File(System.getProperty("user.home"), ".mediahub_images");

    // ── Palette ───────────────────────────────────────────────────────────────
    static boolean darkMode = false;
    static String  themeMode = "light";          // "light" | "dark" | "system"

    // Χρωματα εμφασης που μπορει να διαλεξει ο χρηστης (Ρυθμισεις)
    static final String[] ACCENT_NAMES = {"Πετρόλ", "Μπλε", "Μωβ", "Πράσινο", "Πορτοκαλί", "Ροζ"};
    static final Color[]  ACCENTS = {
            new Color(11,130,134), new Color(37,99,235), new Color(124,58,237),
            new Color(22,140,74),  new Color(217,105,12), new Color(214,51,108)};
    static int accentIndex = 0;

    static Color bg()       { return darkMode ? new Color(13,13,18)    : new Color(248,248,246); }
    static Color surface()  { return darkMode ? new Color(27,27,35)    : Color.WHITE; }
    static Color surface2() { return darkMode ? new Color(45,45,58)    : new Color(243,242,239); }
    static Color border()   { return darkMode ? new Color(76,76,94)    : new Color(218,216,210); }
    static Color txt()      { return darkMode ? new Color(245,245,250) : new Color(22,22,20); }
    static Color txtMuted() { return darkMode ? new Color(172,172,185) : new Color(115,113,108); }

    static Color accent()   { return ACCENTS[Math.max(0, Math.min(ACCENTS.length-1, accentIndex))]; }
    static Color accentHov(){ return mix(accent(), Color.BLACK, 0.2f); }
    // Απαλη αποχρωση του accent για φοντα (π.χ. μπαρα ατομου, επιλεγμενες καρτες)
    static Color accentSoft(){ return mix(accent(), darkMode ? new Color(13,13,18) : Color.WHITE, darkMode ? 0.72f : 0.86f); }
    static Color mix(Color a, Color b, float t) {
        return new Color((int)(a.getRed()+(b.getRed()-a.getRed())*t), (int)(a.getGreen()+(b.getGreen()-a.getGreen())*t),
                (int)(a.getBlue()+(b.getBlue()-a.getBlue())*t));
    }

    static Color movieCol()  { return darkMode ? new Color(37,99,235)   : new Color(55,138,221); }
    static Color movieBg()   { return darkMode ? new Color(23,37,84)    : new Color(230,241,251); }
    static Color seriesCol() { return darkMode ? new Color(124,58,237)  : new Color(99,60,210); }
    static Color seriesBg()  { return darkMode ? new Color(46,16,101)   : new Color(237,233,254); }
    static Color bookCol()   { return darkMode ? new Color(16,185,129)  : new Color(5,120,85); }
    static Color bookBg()    { return darkMode ? new Color(6,78,59)     : new Color(209,250,229); }
    static Color gameCol()   { return darkMode ? new Color(245,158,11)  : new Color(180,100,0); }
    static Color gameBg()    { return darkMode ? new Color(78,52,4)     : new Color(254,243,199); }

    static Color starOn()   { return new Color(251,191,36); }
    static Color starOff()  { return darkMode ? new Color(80,80,98)    : new Color(209,207,200); }
    static Color danger()   { return new Color(239,68,68); }
    static Color dangerBg() { return darkMode ? new Color(69,10,10)    : new Color(254,226,226); }
    static Color editCol()  { return new Color(16,185,129); }
    static Color editBg()   { return darkMode ? new Color(6,78,59)     : new Color(209,250,229); }

    static final Font FONT_TITLE = new Font(Fonts.UI, Font.BOLD,  20);
    static final Font FONT_CARD  = new Font(Fonts.UI, Font.BOLD,  13);
    static final Font FONT_BODY  = new Font(Fonts.UI, Font.PLAIN, 13);
    static final Font FONT_SMALL = new Font(Fonts.UI, Font.PLAIN, 11);
    static final Font FONT_LABEL = new Font(Fonts.UI, Font.BOLD,  10);
    static final Font FONT_SYM   = new Font(Fonts.SYMBOL, Font.PLAIN, 13);
    static final Font FONT_SYM_L = new Font(Fonts.SYMBOL, Font.PLAIN, 20);

    // ── Data ──────────────────────────────────────────────────────────────────
    private final List<MediaItem> collection = new ArrayList<>();
    private String filterType  = "all";
    private String searchQuery = "";
    private boolean filterFavorite = false;     // μονο αγαπημενα
    private boolean dirty = false;               // υπαρχουν μη-αποθηκευμενες αλλαγες;
    private int     filterMinRating = 0;         // 0 = ολες, 4 = 4+ αστερια
    private String  filterStatus = "";           // "" = ολες οι καταστασεις
    private String  filterPerson = "";           // "" = κανενα· αλλιως ακριβες ονομα (σκηνοθετης/ηθοποιος/συγγραφεας/developer)
    private JPanel  personBar;                   // μπαρα «Καταχωρησεις με: X» πανω απο τη λιστα

    // ── Ατομα (people) ────────────────────────────────────────────────────────
    // Κανονικοποιηση για συγκριση: πεζα + χωρις τονους, ωστε «Νόλαν» == «νολαν».
    static String norm(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }
    private static List<String> splitNames(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null) return out;
        for (String p : csv.split(",")) { String n = p.trim(); if (!n.isEmpty()) out.add(n); }
        return out;
    }
    // Ο ρολος του ατομου στην καταχωρηση (ή null αν δεν συμμετεχει). Ακριβες ταιριασμα ονοματος,
    // οχι substring — αλλιως ο «Ann» θα εβγαζε και τη «Joanna».
    private static String roleOf(MediaItem i, String person) {
        String p = norm(person);
        if (i instanceof Movie m) {
            if (splitNames(m.getDirector()).stream().anyMatch(n -> norm(n).equals(p))) return "Σκηνοθέτης";
            if (splitNames(m.getActors()).stream().anyMatch(n -> norm(n).equals(p)))   return "Ηθοποιός";
        } else if (i instanceof Series s) {
            if (splitNames(s.getActors()).stream().anyMatch(n -> norm(n).equals(p)))   return "Ηθοποιός";
        } else if (i instanceof Book b) {
            if (splitNames(b.getAuthor()).stream().anyMatch(n -> norm(n).equals(p)))   return "Συγγραφέας";
        } else if (i instanceof VideoGame g) {
            if (splitNames(g.getDeveloper()).stream().anyMatch(n -> norm(n).equals(p))) return "Developer";
        }
        return null;
    }

    // Κωδικα & ετικετες καταστασης
    static final String[] STATUS_KEYS   = {"", "pending", "in_progress", "completed", "abandoned"};
    static final String[] STATUS_LABELS = {"—", "Εκκρεμεί", "Σε εξέλιξη", "Ολοκληρωμένο", "Εγκαταλείφθηκε"};
    static String statusLabel(String key){
        for (int i=0;i<STATUS_KEYS.length;i++) if (STATUS_KEYS[i].equals(key)) return STATUS_LABELS[i];
        return "—";
    }
    static String statusKeyFromLabel(String label){
        for (int i=0;i<STATUS_LABELS.length;i++) if (STATUS_LABELS[i].equals(label)) return STATUS_KEYS[i];
        return "";
    }
    static Color statusColor(String key){
        return switch (key) {
            case "pending"     -> new Color(217,119,6);
            case "in_progress" -> new Color(37,99,235);
            case "completed"   -> new Color(16,185,129);
            case "abandoned"   -> new Color(120,120,130);
            default            -> new Color(150,150,160);
        };
    }

    // ── Undo (αναιρεση) ───────────────────────────────────────────────────────
    private final Deque<List<MediaItem>> undoStack = new ArrayDeque<>();
    private JButton undoBtn;                         // κουμπι στο toolbar

    // ── Εικονες ───────────────────────────────────────────────────────────────
    private final ImageStore imageStore = new ImageStore(IMAGE_DIR);

    // ── Προφιλ ατομων (φωτογραφια + σημειωσεις ανα σκηνοθετη/ηθοποιο/συγγραφεα/developer)
    private static final File PEOPLE_FILE =
            new File(System.getProperty("user.home"), "mediahub_people.json");
    private final PersonStore people = new PersonStore(PEOPLE_FILE);

    // ── UI refs ───────────────────────────────────────────────────────────────
    private JPanel      rootPanel, listPanel, statsPanel;
    private JTextField  searchField;
    private JComboBox<String> sortBox;
    private JLabel      countLabel;
    private JTabbedPane tabs;
    // -- Animation του κινουμενου (sliding) δεικτη κατω απο το επιλεγμενο tab --
    private float tabUnderlineX = -1f, tabUnderlineW = 0f;
    private float tabUnderlineTargetX = 0f, tabUnderlineTargetW = 0f;
    private javax.swing.Timer tabUnderlineTimer;
    private JPanel      filterBar;
    private JComboBox<String> statusFilterBox;  // φιλτρο καταστασης
    private ChipButton favChip, ratingChip;     // quick-filter chips

    // Προτιμησεις (διατηρουνται μεταξυ εκκινησεων)
    private static final File PREFS_FILE =
            new File(System.getProperty("user.home"), "mediahub_prefs.properties");
    private int prefSortIndex = 0;
    private static boolean gridView = false;        // προβολη: λιστα ή πλεγμα με εξωφυλλα
    private static int yearlyGoal = 0;              // ετησιος στοχος ολοκληρωσεων (0 = χωρις στοχο)
    private static String tmdbKey = "", rawgKey = "", tmdbLang = "el-GR";
    private static String lastNewType = "movie";    // τυπος που προεπιλεγεται στη «Νεα καταχωρηση»
    private final List<String[]> savedFilters = new ArrayList<>();   // {ονομα, spec}

    // ── Boot ──────────────────────────────────────────────────────────────────
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
            loadStaticPrefs();   // θεμα/χρωμα πριν το splash, ωστε να ταιριαζουν
            ToolTipManager.sharedInstance().setInitialDelay(350);
            new SplashScreen().showFor(1100, () -> new Main().setVisible(true));
        });
    }

    // Δημιουργει ενα εικονιδιο εφαρμογης (taskbar/παραθυρο) χωρις εξωτερικο αρχειο εικονας.
    private static Image createAppIcon() {
        int s = 64;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(accent());
        g2.fill(new RoundRectangle2D.Float(2, 2, s - 4, s - 4, 18, 18));
        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Fonts.UI, Font.BOLD, 34));
        FontMetrics fm = g2.getFontMetrics();
        String glyph = "M";
        int tw = fm.stringWidth(glyph);
        g2.drawString(glyph, (s - tw) / 2, (s + fm.getAscent()) / 2 - 6);
        g2.dispose();
        return img;
    }

    public Main() {
        setTitle("MediaHub");
        setIconImage(createAppIcon());
        setSize(1080, 780);
        setMinimumSize(new Dimension(880, 650));
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        loadPrefs();
        autoLoad();
        buildUI();
        installKeyBindings();
        // Στην εκκινηση το focus στη λιστα (οχι στην αναζητηση), ωστε να δουλευουν αμεσως τα βελακια
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent e) { listPanel.requestFocusInWindow(); }
        });
        if (!collection.isEmpty()) showToast("Φορτώθηκαν " + collection.size() + " εγγραφές", true);

        // Η συλλογη αποθηκευεται αυτοματα μετα απο καθε αλλαγη· στο κλεισιμο απλως
        // γραφουμε οτι εχει μεινει στην ουρα (αν υπαρχει) και βγαινουμε.
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (saveTimer != null) saveTimer.stop();
                if (dirty && !quickSave()) {
                    int c = JOptionPane.showConfirmDialog(Main.this,
                            "Η αποθήκευση της συλλογής απέτυχε. Να κλείσει η εφαρμογή χωρίς αποθήκευση;",
                            "Σφάλμα αποθήκευσης", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (c != JOptionPane.YES_OPTION) return;
                }
                savePrefs();
                System.exit(0);
            }
        });
    }

    private void autoLoad() {
        try {
            // 1) Αν υπαρχει JSON, ειναι η κυρια πηγη. Πριν απο οτιδηποτε, κραταμε αντιγραφο ασφαλειας.
            if (DEFAULT_JSON_FILE.exists()) {
                backups.snapshot(DEFAULT_JSON_FILE);
                String text = Files.readString(DEFAULT_JSON_FILE.toPath(), StandardCharsets.UTF_8);
                importJsonText(text);
                return;
            }
            // 2) Πρωτη φορα μετα την αναβαθμιση: μεταφορα απο το παλιο CSV
            if (DEFAULT_SAVE_FILE.exists()) {
                List<String> lines = Files.readAllLines(DEFAULT_SAVE_FILE.toPath(), StandardCharsets.UTF_8);
                int loaded = importCsvLines(lines);
                if (loaded > 0) {
                    quickSave();   // δημιουργια του JSON αρχειου
                    showToast("Μεταφέρθηκαν " + loaded + " εγγραφές σε JSON (το CSV κρατήθηκε ως αντίγραφο)", true);
                }
            }
        } catch (Exception ex) {
            System.err.println("AutoLoad failed: " + ex.getMessage());
        } finally {
            dirty = false;   // η φορτωση δεν θεωρειται «αλλαγη»
        }
    }

    // Αποθηκευση -> JSON (UTF-8). Γραφουμε πρωτα σε προσωρινο αρχειο και μετα το μετονομαζουμε,
    // ωστε μια διακοπη στη μεση (π.χ. κλεισιμο υπολογιστη) να μην αφησει μισο αρχειο.
    private boolean quickSave() {
        try {
            Path target = DEFAULT_JSON_FILE.toPath();
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.writeString(tmp, collectionToJson(), StandardCharsets.UTF_8);
            try { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING); }
            dirty = false;
            lastSavedAt = LocalTime.now();
            updateSaveStatus();
            return true;
        } catch (IOException ex) {
            System.err.println("QuickSave failed: " + ex.getMessage());
            if (saveStatusLabel != null) { saveStatusLabel.setText("Σφάλμα αποθήκευσης"); saveStatusLabel.setForeground(danger()); }
            return false;
        }
    }

    // ── Αυτοματη αποθηκευση ───────────────────────────────────────────────────
    // Καθε αλλαγη (μεσω pushUndo / undo / redo) σημαδευει τη συλλογη ως «βρωμικη» και
    // ξεκινα εναν μικρο χρονοδιακοπτη. Ετσι πολλες γρηγορες αλλαγες γινονται μια εγγραφη.
    private javax.swing.Timer saveTimer;
    private LocalTime lastSavedAt;
    private JLabel saveStatusLabel;
    private final Backups backups = new Backups(
            new File(System.getProperty("user.home"), ".mediahub_backups"), 5);

    private void scheduleSave() {
        dirty = true;
        if (saveStatusLabel != null) { saveStatusLabel.setText("Αποθήκευση…"); saveStatusLabel.setForeground(txtMuted()); }
        if (saveTimer == null) {
            saveTimer = new javax.swing.Timer(700, e -> quickSave());
            saveTimer.setRepeats(false);
        }
        saveTimer.restart();
    }

    private void updateSaveStatus() {
        if (saveStatusLabel == null) return;
        saveStatusLabel.setForeground(txtMuted());
        saveStatusLabel.setText(lastSavedAt == null ? "Αυτόματη αποθήκευση"
                : "Αποθηκεύτηκε " + lastSavedAt.format(DateTimeFormatter.ofPattern("HH:mm")));
    }

    // ── Προτιμησεις (dark mode, τελευταιο φιλτρο, ταξινομηση) ──────────────────
    private static Properties readPrefs() {
        Properties p = new Properties();
        if (!PREFS_FILE.exists()) return p;
        try (Reader r = Files.newBufferedReader(PREFS_FILE.toPath(), StandardCharsets.UTF_8)) { p.load(r); }
        catch (Exception ex) { System.err.println("readPrefs failed: " + ex.getMessage()); }
        return p;
    }
    // Ρυθμισεις που χρειαζονται πριν φτιαχτει το παραθυρο (θεμα, χρωμα, κλειδια)
    private static void loadStaticPrefs() {
        Properties p = readPrefs();
        // Παλια αρχεια ρυθμισεων ειχαν μονο το darkMode=true/false
        themeMode = p.getProperty("theme", Boolean.parseBoolean(p.getProperty("darkMode", "false")) ? "dark" : "light");
        darkMode  = themeMode.equals("system") ? SystemTheme.isDark() : themeMode.equals("dark");
        try { accentIndex = Integer.parseInt(p.getProperty("accent", "0")); } catch (NumberFormatException ignored) {}
        gridView   = "grid".equals(p.getProperty("view", "list"));
        try { yearlyGoal = Integer.parseInt(p.getProperty("yearlyGoal", "0")); } catch (NumberFormatException ignored) {}
        tmdbKey    = p.getProperty("tmdbKey", "");
        rawgKey    = p.getProperty("rawgKey", "");
        tmdbLang   = p.getProperty("tmdbLang", "el-GR");
        lastNewType = p.getProperty("lastNewType", "movie");
    }
    private void loadPrefs() {
        try {
            Properties p = readPrefs();
            filterType    = p.getProperty("filterType", filterType);
            prefSortIndex = Integer.parseInt(p.getProperty("sortIndex", "0"));
            savedFilters.clear();
            for (int i = 0; p.containsKey("filter." + i + ".name"); i++)
                savedFilters.add(new String[]{ p.getProperty("filter." + i + ".name"), p.getProperty("filter." + i + ".spec", "") });
        } catch (Exception ex) {
            System.err.println("loadPrefs failed: " + ex.getMessage());
        }
    }
    private void savePrefs() {
        try {
            Properties p = new Properties();
            p.setProperty("theme", themeMode);
            p.setProperty("darkMode", String.valueOf(darkMode));
            p.setProperty("accent", String.valueOf(accentIndex));
            p.setProperty("view", gridView ? "grid" : "list");
            p.setProperty("yearlyGoal", String.valueOf(yearlyGoal));
            p.setProperty("tmdbKey", tmdbKey);
            p.setProperty("rawgKey", rawgKey);
            p.setProperty("tmdbLang", tmdbLang);
            p.setProperty("lastNewType", lastNewType);
            for (int i = 0; i < savedFilters.size(); i++) {
                p.setProperty("filter." + i + ".name", savedFilters.get(i)[0]);
                p.setProperty("filter." + i + ".spec", savedFilters.get(i)[1]);
            }
            p.setProperty("filterType", filterType);
            p.setProperty("sortIndex", String.valueOf(sortBox==null ? prefSortIndex : sortBox.getSelectedIndex()));
            try (Writer w = Files.newBufferedWriter(PREFS_FILE.toPath(), StandardCharsets.UTF_8)) {
                p.store(w, "MediaHub preferences");
            }
        } catch (Exception ex) {
            System.err.println("savePrefs failed: " + ex.getMessage());
        }
    }

    private void buildUI() {
        rootPanel = new JPanel(new BorderLayout());
        rootPanel.setBackground(bg());
        setContentPane(rootPanel);
        rootPanel.add(buildSidebar(),  BorderLayout.WEST);
        rootPanel.add(buildMainArea(), BorderLayout.CENTER);
    }

    // ── Αριστερη στηλη: νεα καταχωρηση, λιστες, αποθηκευμενα φιλτρα, εργαλεια ──
    private JPanel navPanel;   // ξαναχτιζεται σε καθε refreshList (μετρητες / επιλογη)

    private JPanel buildSidebar() {
        JPanel side = new ScrollableForm();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(surface());
        side.setBorder(new EmptyBorder(20,16,16,16));

        JLabel title = new JLabel("MediaHub");
        title.setFont(FONT_TITLE); title.setForeground(txt());
        title.setAlignmentX(LEFT_ALIGNMENT);
        side.add(title); side.add(vgap(2));
        JLabel sub = new JLabel("Η προσωπική σου συλλογή");
        sub.setFont(FONT_SMALL); sub.setForeground(txtMuted());
        sub.setAlignmentX(LEFT_ALIGNMENT);
        side.add(sub); side.add(vgap(16));

        JButton addBtn = primaryBtn("+  Νέα καταχώρηση");
        addBtn.setToolTipText("Νέα καταχώρηση (Ctrl+N)");
        addBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        addBtn.setAlignmentX(LEFT_ALIGNMENT);
        addBtn.addActionListener(e -> openItemDialog(null));
        side.add(addBtn); side.add(vgap(18));

        navPanel = new JPanel(); navPanel.setOpaque(false);
        navPanel.setLayout(new BoxLayout(navPanel, BoxLayout.Y_AXIS));
        navPanel.setAlignmentX(LEFT_ALIGNMENT);
        side.add(navPanel);
        side.add(Box.createVerticalGlue());

        JScrollPane sideScroll = new JScrollPane(side,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sideScroll.setBorder(BorderFactory.createEmptyBorder());
        sideScroll.getViewport().setBackground(surface());
        sideScroll.setBackground(surface());
        sideScroll.getVerticalScrollBar().setUnitIncrement(28);

        // Εργαλεια (καρφιτσωμενα κατω): αναιρεση, επαναληψη, θεμα, μενου + κατασταση αποθηκευσης
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); tools.setOpaque(false);
        undoBtn = iconBtn(new GlyphIcon(GlyphIcon.Kind.UNDO, txt(), 16, 16), "Αναίρεση (Ctrl+Z)");
        undoBtn.addActionListener(e -> undo());
        redoBtn = iconBtn(new GlyphIcon(GlyphIcon.Kind.REDO, txt(), 16, 16), "Επανάληψη (Ctrl+Y)");
        redoBtn.addActionListener(e -> redo());
        JButton themeBtn = iconBtn(new GlyphIcon(darkMode ? GlyphIcon.Kind.SUN : GlyphIcon.Kind.MOON, txt(), 16, 16),
                darkMode ? "Ανοιχτό θέμα" : "Σκούρο θέμα");
        themeBtn.addActionListener(e -> { themeMode = darkMode ? "light" : "dark"; darkMode = !darkMode; refreshTheme(); savePrefs(); });
        JButton menuBtn = iconBtn(new GlyphIcon(GlyphIcon.Kind.MENU, txt(), 16, 16), "Περισσότερα: εισαγωγή, εξαγωγή, ρυθμίσεις");
        menuBtn.addActionListener(e -> showMainMenu(menuBtn));
        tools.add(undoBtn); tools.add(redoBtn); tools.add(themeBtn); tools.add(menuBtn);
        updateUndoState();

        saveStatusLabel = new JLabel(); saveStatusLabel.setFont(FONT_SMALL);
        saveStatusLabel.setBorder(new EmptyBorder(8,2,0,0));
        updateSaveStatus();

        JPanel toolbarWrap = new JPanel(new BorderLayout());
        toolbarWrap.setBackground(surface());
        toolbarWrap.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,border()), new EmptyBorder(12,14,12,14)));
        toolbarWrap.add(tools, BorderLayout.CENTER);
        toolbarWrap.add(saveStatusLabel, BorderLayout.SOUTH);

        JPanel container = new JPanel(new BorderLayout());
        container.setBackground(surface());
        container.setBorder(new MatteBorder(0,0,0,1,border()));
        container.setPreferredSize(new Dimension(256, 0));
        container.add(sideScroll, BorderLayout.CENTER);
        container.add(toolbarWrap, BorderLayout.SOUTH);
        return container;
    }

    // Ξαναχτιζει τις λιστες της αριστερης στηλης (μετρητες + ποια ειναι ενεργη)
    private void refreshNav() {
        if (navPanel == null) return;
        navPanel.removeAll();
        String cur = currentSpec();
        int year = LocalDate.now().getYear();
        navPanel.add(sectionLabel("ΛΙΣΤΕΣ")); navPanel.add(vgap(6));
        navPanel.add(navRow(GlyphIcon.Kind.LAYERS, "Όλη η συλλογή", collection.size(), cur.equals(DEFAULT_SPEC) && filterPerson.isEmpty(),
                () -> applySpec(DEFAULT_SPEC), null));
        long next = collection.stream().filter(i -> "in_progress".equals(i.getStatusKey()) || "pending".equals(i.getStatusKey())).count();
        String nextSpec = specOf("all", "next", false, 0, "");
        navPanel.add(navRow(GlyphIcon.Kind.CLOCK, "Επόμενα", next, cur.equals(nextSpec),
                () -> applySpec(nextSpec), null));
        long favs = collection.stream().filter(MediaItem::isFavorite).count();
        String favSpec = specOf("all", "", true, 0, "");
        navPanel.add(navRow(GlyphIcon.Kind.HEART, "Αγαπημένα", favs, cur.equals(favSpec),
                () -> applySpec(favSpec), null));
        long doneYear = collection.stream().filter(i -> "completed".equals(i.getStatusKey()) && endYearOf(i) == year).count();
        String doneSpec = specOf("all", "completed_year", false, 0, "");
        navPanel.add(navRow(GlyphIcon.Kind.CHECK, "Ολοκληρώθηκαν " + year, doneYear, cur.equals(doneSpec),
                () -> applySpec(doneSpec), null));

        navPanel.add(vgap(18));
        navPanel.add(sectionLabel("ΑΠΟΘΗΚΕΥΜΕΝΑ ΦΙΛΤΡΑ")); navPanel.add(vgap(6));
        for (String[] f : savedFilters) {
            final String[] sf = f;
            long n = collection.stream().filter(i -> matchesSpec(i, sf[1])).count();
            navPanel.add(navRow(GlyphIcon.Kind.BOOKMARK, sf[0], n, cur.equals(sf[1]),
                    () -> applySpec(sf[1]),
                    comp -> showSavedFilterMenu(comp, sf)));
        }
        boolean canSave = !cur.equals(DEFAULT_SPEC) && savedFilters.stream().noneMatch(f -> f[1].equals(cur));
        JButton saveF = linkBtn(savedFilters.isEmpty() ? "+ Αποθήκευση τρέχοντος φίλτρου" : "+ Αποθήκευση φίλτρου");
        saveF.setEnabled(canSave);
        saveF.setToolTipText(canSave ? "Κράτα τα φίλτρα που έχεις τώρα σαν λίστα" : "Διάλεξε πρώτα φίλτρα (τύπο, κατάσταση, αναζήτηση…)");
        saveF.addActionListener(e -> saveCurrentFilter());
        navPanel.add(saveF);
        navPanel.revalidate(); navPanel.repaint();
    }

    private JLabel sectionLabel(String t) {
        JLabel l = new JLabel(t); l.setFont(FONT_LABEL); l.setForeground(txtMuted());
        l.setBorder(new EmptyBorder(0,8,0,0)); l.setAlignmentX(LEFT_ALIGNMENT); return l;
    }

    // Μια γραμμη της αριστερης στηλης: εικονιδιο, κειμενο, μετρητης. Δεξι κλικ -> onMenu (αν υπαρχει).
    private JComponent navRow(GlyphIcon.Kind icon, String text, long count, boolean selected,
                              Runnable onClick, java.util.function.Consumer<JComponent> onMenu) {
        JPanel row = new JPanel(new BorderLayout(10,0)) {
            boolean hover;
            { addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
            }); }
            @Override protected void paintComponent(Graphics g) {
                if (selected || hover) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(selected ? accentSoft() : surface2());
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                    g2.dispose();
                }
            }
        };
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(7,10,7,10));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        Color fg = selected ? accent() : txt();
        JLabel l = new JLabel(text, new GlyphIcon(icon, selected ? accent() : txtMuted(), 16, 16), SwingConstants.LEFT);
        l.setFont(selected ? FONT_CARD : FONT_BODY); l.setForeground(fg); l.setIconTextGap(10);
        l.setMinimumSize(new Dimension(20, 16));
        JLabel c = new JLabel(String.valueOf(count)); c.setFont(FONT_SMALL); c.setForeground(selected ? accent() : txtMuted());
        row.add(l, BorderLayout.CENTER); row.add(c, BorderLayout.EAST);
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setToolTipText(onMenu == null ? text : text + " — δεξί κλικ για μετονομασία / διαγραφή");
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) { if (onMenu != null) onMenu.accept(row); }
                else onClick.run();
            }
        });
        return row;
    }

    // ── Φιλτρα ως κειμενο (για τις λιστες / τα αποθηκευμενα φιλτρα) ─────────────
    private static final String DEFAULT_SPEC = specOf("all", "", false, 0, "");

    private static String specOf(String type, String status, boolean fav, int minRating, String q) {
        return "type=" + type + ";status=" + status + ";fav=" + (fav ? 1 : 0) + ";rating=" + minRating
                + ";q=" + java.net.URLEncoder.encode(q == null ? "" : q, StandardCharsets.UTF_8);
    }
    private String currentSpec() { return specOf(filterType, filterStatus, filterFavorite, filterMinRating, searchQuery.trim()); }

    private static Map<String,String> parseSpec(String spec) {
        Map<String,String> m = new HashMap<>();
        for (String part : spec.split(";")) {
            int eq = part.indexOf('=');
            if (eq > 0) m.put(part.substring(0, eq), part.substring(eq + 1));
        }
        m.put("q", java.net.URLDecoder.decode(m.getOrDefault("q", ""), StandardCharsets.UTF_8));
        return m;
    }

    private void applySpec(String spec) {
        Map<String,String> m = parseSpec(spec);
        filterType = m.getOrDefault("type", "all");
        filterStatus = m.getOrDefault("status", "");
        filterFavorite = "1".equals(m.get("fav"));
        try { filterMinRating = Integer.parseInt(m.getOrDefault("rating", "0")); } catch (NumberFormatException e) { filterMinRating = 0; }
        filterPerson = "";
        selection.clear();
        suppressSearchEvents = true;
        if (searchField != null) searchField.setText(m.get("q"));
        suppressSearchEvents = false;
        searchQuery = m.get("q");
        syncFilterControls();
        if (tabs != null) tabs.setSelectedIndex(0);
        refreshList(); savePrefs();
    }

    // Συγχρονιζει τα chips / το combo καταστασης με την τρεχουσα κατασταση των φιλτρων
    private void syncFilterControls() {
        if (filterBar != null)
            for (Component c : filterBar.getComponents())
                if (c instanceof ChipButton cb && cb != favChip && cb != ratingChip)
                    cb.setChipSelected(cb.key.equals(filterType));
        if (favChip != null) favChip.setChipSelected(filterFavorite);
        if (ratingChip != null) ratingChip.setChipSelected(filterMinRating > 0);
        if (statusFilterBox != null) {
            suppressStatusEvents = true;
            int idx = 0;
            for (int j = 0; j < STATUS_KEYS.length; j++) if (STATUS_KEYS[j].equals(filterStatus)) idx = j;
            if (filterStatus.equals("next")) idx = STATUS_KEYS.length;
            if (filterStatus.equals("completed_year")) idx = STATUS_KEYS.length + 1;
            statusFilterBox.setSelectedIndex(Math.min(idx, statusFilterBox.getItemCount() - 1));
            suppressStatusEvents = false;
        }
    }
    private boolean suppressSearchEvents = false, suppressStatusEvents = false;

    private boolean matchesStatus(MediaItem i, String status) {
        return switch (status) {
            case "" -> true;
            case "next" -> "in_progress".equals(i.getStatusKey()) || "pending".equals(i.getStatusKey());
            case "completed_year" -> "completed".equals(i.getStatusKey()) && endYearOf(i) == LocalDate.now().getYear();
            default -> status.equals(i.getStatusKey());
        };
    }
    private boolean matchesType(MediaItem i, String type) {
        return switch (type) {
            case "movie"  -> i instanceof Movie;
            case "series" -> i instanceof Series;
            case "book"   -> i instanceof Book;
            case "game"   -> i instanceof VideoGame;
            default       -> true;
        };
    }
    private boolean matchesSpec(MediaItem i, String spec) {
        Map<String,String> m = parseSpec(spec);
        int r; try { r = Integer.parseInt(m.getOrDefault("rating", "0")); } catch (NumberFormatException e) { r = 0; }
        return matchesType(i, m.getOrDefault("type", "all"))
                && matchesStatus(i, m.getOrDefault("status", ""))
                && (!"1".equals(m.get("fav")) || i.isFavorite())
                && i.getRating() >= r
                && matchesQuery(i, m.get("q"));
    }

    private void saveCurrentFilter() {
        String suggested = describeCurrentFilter();
        String name = (String) JOptionPane.showInputDialog(this, "Όνομα για το φίλτρο:", "Αποθήκευση φίλτρου",
                JOptionPane.PLAIN_MESSAGE, null, null, suggested);
        if (name == null || name.trim().isEmpty()) return;
        savedFilters.add(new String[]{ name.trim(), currentSpec() });
        savePrefs(); refreshNav();
        showToast("Το φίλτρο «" + name.trim() + "» αποθηκεύτηκε", true);
    }

    // Προτεινομενο ονομα, π.χ. «Βιβλία · Ολοκληρωμένο · 4★+»
    private String describeCurrentFilter() {
        List<String> parts = new ArrayList<>();
        switch (filterType) {
            case "movie" -> parts.add("Ταινίες"); case "series" -> parts.add("Σειρές");
            case "book" -> parts.add("Βιβλία");   case "game" -> parts.add("Games");
            default -> {}
        }
        if (filterStatus.equals("next")) parts.add("Επόμενα");
        else if (filterStatus.equals("completed_year")) parts.add("Φετινά");
        else if (!filterStatus.isEmpty()) parts.add(statusLabel(filterStatus));
        if (filterFavorite) parts.add("Αγαπημένα");
        if (filterMinRating > 0) parts.add(filterMinRating + "★+");
        if (!searchQuery.isBlank()) parts.add("«" + searchQuery.trim() + "»");
        return parts.isEmpty() ? "Νέο φίλτρο" : String.join(" · ", parts);
    }

    private void showSavedFilterMenu(JComponent anchor, String[] f) {
        JPopupMenu m = new JPopupMenu();
        JMenuItem rename = new JMenuItem("Μετονομασία…");
        rename.addActionListener(e -> {
            String n = (String) JOptionPane.showInputDialog(this, "Νέο όνομα:", "Μετονομασία φίλτρου",
                    JOptionPane.PLAIN_MESSAGE, null, null, f[0]);
            if (n != null && !n.trim().isEmpty()) { f[0] = n.trim(); savePrefs(); refreshNav(); }
        });
        JMenuItem del = new JMenuItem("Διαγραφή");
        del.addActionListener(e -> { savedFilters.remove(f); savePrefs(); refreshNav(); });
        m.add(rename); m.add(del);
        m.show(anchor, 20, anchor.getHeight());
    }

    // ── Μενου «⋯»: εισαγωγη / εξαγωγη / αντιγραφα / ρυθμισεις ──────────────────
    private void showMainMenu(JComponent anchor) {
        JPopupMenu m = new JPopupMenu();
        m.add(menuItem("Εισαγωγή από αρχείο (JSON / CSV)…", null, this::loadFromFile));
        m.add(menuItem("Εισαγωγή από Letterboxd…", null, this::importLetterboxd));
        m.add(menuItem("Εισαγωγή από Goodreads…", null, this::importGoodreads));
        m.addSeparator();
        m.add(menuItem("Εξαγωγή συλλογής (JSON)…", null, this::saveToFile));
        m.add(menuItem("Εξαγωγή αναφοράς (HTML)…", "Ctrl+E", this::exportReport));
        m.addSeparator();
        m.add(menuItem("Αντίγραφα ασφαλείας…", null, this::openBackupsDialog));
        m.add(menuItem("Ρυθμίσεις…", "Ctrl+,", this::openSettingsDialog));
        m.add(menuItem("Συντομεύσεις πληκτρολογίου", "F1", this::showShortcutsHelp));
        m.show(anchor, 0, -m.getPreferredSize().height - 4);
    }
    private JMenuItem menuItem(String text, String accel, Runnable action) {
        JMenuItem it = new JMenuItem(accel == null ? text : text + "      " + accel);
        it.setFont(FONT_BODY);
        it.addActionListener(e -> action.run());
        return it;
    }

    private JButton primaryBtn(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getModel().isRollover() ? accentHov() : accent());
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(new Font(Fonts.UI, Font.BOLD, 13)); b.setForeground(Color.WHITE);
        b.setContentAreaFilled(false); b.setOpaque(false); b.setFocusPainted(false); b.setBorderPainted(false);
        b.setBorder(new EmptyBorder(8,16,8,16));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
    private JButton iconBtn(Icon icon, String tooltip) {
        JButton b = smallBtn("");
        b.setIcon(icon); b.setToolTipText(tooltip);
        b.setBorder(new EmptyBorder(6,8,6,8));
        return b;
    }
    private JButton linkBtn(String text) {
        JButton b = new JButton(text);
        b.setFont(FONT_SMALL); b.setForeground(accent());
        b.setContentAreaFilled(false); b.setBorderPainted(false); b.setFocusPainted(false); b.setOpaque(false);
        b.setBorder(new EmptyBorder(6,10,6,10)); b.setAlignmentX(LEFT_ALIGNMENT);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JPanel buildMainArea() {
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(bg());

        JPanel topBar = new JPanel(new BorderLayout(12,0));
        topBar.setBackground(surface());
        topBar.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,border()), new EmptyBorder(12,20,12,20)));

        JPanel searchWrap = new JPanel(new BorderLayout(6,0));
        searchWrap.setBackground(surface2());
        searchWrap.setBorder(new CompoundBorder(new LineBorder(border(),1,true), new EmptyBorder(0,10,0,10)));
        searchWrap.setPreferredSize(new Dimension(280,34));
        JLabel si = new JLabel(new GlyphIcon(GlyphIcon.Kind.SEARCH, txtMuted(), 16, 16));
        searchField = new JTextField() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty() && !isFocusOwner()) {   // placeholder
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setColor(txtMuted()); g2.setFont(FONT_SMALL);
                    Insets in = getInsets();
                    g2.drawString("Τίτλος, άτομο, ετικέτα…  (Ctrl+F)", in.left + 2,
                            (getHeight() + g2.getFontMetrics().getAscent()) / 2 - 2);
                    g2.dispose();
                }
            }
        };
        searchField.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) { searchField.repaint(); }
            public void focusLost(FocusEvent e)   { searchField.repaint(); }
        });
        searchField.setText(searchQuery);
        searchField.setFont(FONT_BODY); searchField.setBackground(surface2());
        searchField.setForeground(txt()); searchField.setCaretColor(txt());
        searchField.setBorder(BorderFactory.createEmptyBorder()); searchField.setOpaque(false);
        JLabel clearSearchBtn = new JLabel("\u2715");   // ✕ -- καθαρισμος αναζητησης με ενα κλικ
        clearSearchBtn.setFont(FONT_SMALL); clearSearchBtn.setForeground(txtMuted());
        clearSearchBtn.setBorder(new EmptyBorder(0,6,0,0));
        clearSearchBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clearSearchBtn.setToolTipText("Καθαρισμός αναζήτησης");
        clearSearchBtn.setVisible(false);
        clearSearchBtn.addMouseListener(new MouseAdapter(){
            @Override public void mouseClicked(MouseEvent e){ searchField.setText(""); searchField.requestFocusInWindow(); }
            @Override public void mouseEntered(MouseEvent e){ clearSearchBtn.setForeground(txt()); }
            @Override public void mouseExited(MouseEvent e) { clearSearchBtn.setForeground(txtMuted()); }
        });
        searchWrap.add(si, BorderLayout.WEST); searchWrap.add(searchField, BorderLayout.CENTER);
        searchWrap.add(clearSearchBtn, BorderLayout.EAST);
        clearSearchBtn.setVisible(!searchQuery.isEmpty());
        searchField.getDocument().addDocumentListener(new DocumentListener(){
            private void changed() {
                clearSearchBtn.setVisible(!searchField.getText().isEmpty());
                if (suppressSearchEvents) return;
                searchQuery = searchField.getText(); selection.clear(); refreshList();
            }
            public void insertUpdate(DocumentEvent e)  { changed(); }
            public void removeUpdate(DocumentEvent e)  { changed(); }
            public void changedUpdate(DocumentEvent e) {}
        });
        // Esc μεσα στην αναζητηση: καθαρισμα
        searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clearSearch");
        searchField.getActionMap().put("clearSearch", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { searchField.setText(""); listPanel.requestFocusInWindow(); }
        });
        // ↓ ή Enter στην αναζητηση: περνα στα αποτελεσματα και επιλεγει το πρωτο
        AbstractAction toResults = new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                listPanel.requestFocusInWindow();
                selectionAnchor = null; moveSelection(0);
            }
        };
        searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "toResults");
        searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "toResults");
        searchField.getActionMap().put("toResults", toResults);

        JPanel sortWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));
        sortWrap.setOpaque(false);
        // Εναλλαγη προβολης: λιστα / πλεγμα με εξωφυλλα
        JButton listViewBtn = iconBtn(new GlyphIcon(GlyphIcon.Kind.LIST, gridView ? txtMuted() : accent(), 16, 16), "Προβολή λίστας (Ctrl+L)");
        JButton gridViewBtn = iconBtn(new GlyphIcon(GlyphIcon.Kind.GRID, gridView ? accent() : txtMuted(), 16, 16), "Προβολή με εξώφυλλα (Ctrl+G)");
        listViewBtn.addActionListener(e -> setGridView(false));
        gridViewBtn.addActionListener(e -> setGridView(true));
        sortWrap.add(listViewBtn); sortWrap.add(gridViewBtn); sortWrap.add(Box.createHorizontalStrut(10));
        JLabel sl = new JLabel("Ταξινόμηση:");
        sl.setFont(FONT_SMALL); sl.setForeground(txtMuted());
        sortBox = styledCombo(new String[]{
                "Τίτλος A-Z","Τίτλος Z-A","Βαθμολογία ↓","Βαθμολογία ↑",
                "Έτος (νέο)","Έτος (παλαιό)","Πρόσφατα","Αγαπημένα πρώτα"});
        sortBox.setPreferredSize(new Dimension(170,30));
        if (prefSortIndex >= 0 && prefSortIndex < sortBox.getItemCount()) sortBox.setSelectedIndex(prefSortIndex);
        sortBox.addActionListener(e -> { refreshList(); savePrefs(); });
        sortWrap.add(sl); sortWrap.add(sortBox);
        topBar.add(searchWrap, BorderLayout.WEST);
        topBar.add(sortWrap,   BorderLayout.EAST);
        main.add(topBar, BorderLayout.NORTH);

        tabs = new JTabbedPane();
        tabs.setBackground(bg()); tabs.setForeground(txt());
        tabs.setBorder(BorderFactory.createEmptyBorder());
        tabs.setFont(FONT_BODY);
        // Καθαρα tabs εναρμονισμενα με το θεμα (το system L&F δεν τα χρωματιζει σωστα)
        tabs.setUI(new BasicTabbedPaneUI(){
            @Override protected void installDefaults(){
                super.installDefaults();
                tabInsets = new Insets(8,16,8,16);
                selectedTabPadInsets = new Insets(0,0,0,0);
                tabAreaInsets = new Insets(4,8,0,0);
                contentBorderInsets = new Insets(0,0,0,0);
            }
            @Override protected void paintTabBackground(Graphics g,int p,int i,int x,int y,int w,int h,boolean sel){
                g.setColor(sel ? surface() : bg()); g.fillRect(x,y,w,h);
                g.setColor(accent());
                if (tabUnderlineW > 0) {
                    // Κοινος, κινουμενος δεικτης -- ζωγραφιζεται σε καθε tab με τις ιδιες global συντεταγμενες
                    // (βλ. animateTabUnderline). Ασφαλες γιατι τα tabs ζωγραφιζονται σειριακα απο αριστερα προς τα δεξια.
                    g.fillRect(Math.round(tabUnderlineX), y+h-3, Math.round(tabUnderlineW), 3);
                } else if (sel) {
                    g.fillRect(x, y+h-3, w, 3);   // εφεδρικο, πριν προλαβει να αρχικοποιηθει το animation state
                }
            }
            @Override protected void paintTabBorder(Graphics g,int p,int i,int x,int y,int w,int h,boolean sel){}
            @Override protected void paintContentBorder(Graphics g,int p,int sel){}
            @Override protected void paintFocusIndicator(Graphics g,int p,Rectangle[] r,int i,Rectangle ir,Rectangle tr,boolean sel){}
            @Override protected int calculateTabAreaHeight(int p,int rc,int mh){ return super.calculateTabAreaHeight(p,rc,mh); }
        });
        tabs.setForeground(txt());

        JPanel collTab = new JPanel(new BorderLayout());
        collTab.setBackground(bg());

        filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT,6,10));
        filterBar.setBackground(bg()); filterBar.setBorder(new EmptyBorder(0,12,0,12));
        String[] filters = {"Όλα","Ταινίες","Σειρές","Βιβλία","Games"};
        String[] fKeys   = {"all","movie","series","book","game"};
        for (int i=0;i<filters.length;i++) {
            final String key=fKeys[i];
            ChipButton chip = new ChipButton(filters[i], key, key.equals(filterType));
            chip.addActionListener(e -> {
                filterType=key; selection.clear();
                for (Component c : filterBar.getComponents())
                    if (c instanceof ChipButton cb && cb!=favChip && cb!=ratingChip)
                        cb.setChipSelected(cb.key.equals(key));
                filterBar.repaint(); refreshList(); savePrefs();
            });
            filterBar.add(chip);
        }

        // Διαχωριστικο + quick filters
        JLabel sep = new JLabel("  |  "); sep.setForeground(border()); filterBar.add(sep);

        favChip = new ChipButton("♥ Αγαπημένα", "fav", filterFavorite);
        favChip.setFont(FONT_SYM);
        favChip.addActionListener(e -> {
            filterFavorite = !filterFavorite; selection.clear();
            favChip.setChipSelected(filterFavorite);
            refreshList();
        });
        filterBar.add(favChip);

        ratingChip = new ChipButton("4★+", "rating", filterMinRating>0);
        ratingChip.setFont(FONT_SYM);
        ratingChip.addActionListener(e -> {
            filterMinRating = (filterMinRating==0) ? 4 : 0; selection.clear();
            ratingChip.setChipSelected(filterMinRating>0);
            refreshList();
        });
        filterBar.add(ratingChip);

        statusFilterBox = styledCombo(new String[]{
                "Όλες οι καταστάσεις","Εκκρεμεί","Σε εξέλιξη","Ολοκληρωμένο","Εγκαταλείφθηκε",
                "Επόμενα (σε εξέλιξη + εκκρεμή)","Ολοκληρώθηκαν φέτος"});
        statusFilterBox.setPreferredSize(new Dimension(205,28));
        statusFilterBox.setMaximumSize(new Dimension(205,28));
        statusFilterBox.addActionListener(e -> {
            if (suppressStatusEvents) return;
            int sIdx = statusFilterBox.getSelectedIndex();
            filterStatus = sIdx<=0 ? "" : sIdx < STATUS_KEYS.length ? STATUS_KEYS[sIdx]
                    : sIdx == STATUS_KEYS.length ? "next" : "completed_year";
            selection.clear();
            refreshList();
        });
        filterBar.add(statusFilterBox);

        countLabel = new JLabel("0 αποτελέσματα");
        countLabel.setFont(FONT_SMALL); countLabel.setForeground(txtMuted());
        JPanel filterRow = new JPanel(new BorderLayout()); filterRow.setOpaque(false);
        JPanel filterRight = new JPanel(new FlowLayout(FlowLayout.RIGHT,12,10));
        filterRight.setOpaque(false); filterRight.add(countLabel);
        filterRow.add(filterBar, BorderLayout.WEST); filterRow.add(filterRight, BorderLayout.EAST);
        personBar = new JPanel(new BorderLayout(10,0));
        personBar.setBackground(accentSoft());
        personBar.setBorder(new CompoundBorder(new MatteBorder(0,3,0,0,accent()), new EmptyBorder(8,14,8,14)));
        personBar.setVisible(false);
        JPanel personWrap = new JPanel(new BorderLayout()); personWrap.setOpaque(false);
        personWrap.setBorder(new EmptyBorder(0,16,6,16)); personWrap.add(personBar, BorderLayout.CENTER);
        JPanel collNorth = new JPanel(new BorderLayout()); collNorth.setOpaque(false);
        collNorth.add(filterRow, BorderLayout.NORTH); collNorth.add(personWrap, BorderLayout.SOUTH);
        // Μπαρα μαζικων ενεργειων (εμφανιζεται οταν εχουν επιλεγει καρτες με Ctrl/Shift+κλικ)
        bulkBar = new JPanel(new BorderLayout(10,0));
        bulkBar.setBackground(accentSoft());
        bulkBar.setBorder(new CompoundBorder(new MatteBorder(0,3,0,0,accent()), new EmptyBorder(6,14,6,8)));
        bulkBar.setVisible(false);
        JPanel bulkWrap = new JPanel(new BorderLayout()); bulkWrap.setOpaque(false);
        bulkWrap.setBorder(new EmptyBorder(0,16,6,16)); bulkWrap.add(bulkBar, BorderLayout.CENTER);
        collNorth.add(bulkWrap, BorderLayout.CENTER);
        collTab.add(collNorth, BorderLayout.NORTH);

        listPanel = new ViewPane();
        listPanel.setFocusable(true);
        listPanel.addMouseListener(new MouseAdapter() {   // κλικ στο κενο: καθαρισμα επιλογης
            @Override public void mousePressed(MouseEvent e) { listPanel.requestFocusInWindow(); if (!selection.isEmpty()) { selection.clear(); refreshList(); } }
        });
        listPanel.setBackground(bg()); listPanel.setBorder(new EmptyBorder(4,16,16,16));
        JScrollPane scroll = new JScrollPane(listPanel);
        // Τα βελακια μετακινουν την επιλογη (βλ. installKeyBindings), οχι το scroll
        InputMap sim = scroll.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        for (int k : new int[]{KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT})
            sim.put(KeyStroke.getKeyStroke(k, 0), "none");
        scroll.setBorder(BorderFactory.createEmptyBorder()); scroll.setBackground(bg());
        scroll.getViewport().setBackground(bg());
        // Στο πλεγμα, η αλλαγη πλατους αλλαζει και τον αριθμο στηλων
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { if (gridView) { listPanel.revalidate(); } }
        });
        scroll.getVerticalScrollBar().setUnitIncrement(48);
        scroll.getVerticalScrollBar().setBlockIncrement(200);
        collTab.add(scroll, BorderLayout.CENTER);
        tabs.addTab("Συλλογή", collTab);

        statsPanel = new JPanel();
        statsPanel.setLayout(new BoxLayout(statsPanel, BoxLayout.Y_AXIS));
        statsPanel.setBackground(bg()); statsPanel.setBorder(new EmptyBorder(20,20,20,20));
        JScrollPane statsScroll = new JScrollPane(statsPanel);
        statsScroll.setBorder(BorderFactory.createEmptyBorder()); statsScroll.setBackground(bg());
        statsScroll.getVerticalScrollBar().setUnitIncrement(40);
        statsScroll.getVerticalScrollBar().setBlockIncrement(200);
        tabs.addTab("Στατιστικά", statsScroll);

        tabs.addChangeListener(e -> { if (tabs.getSelectedIndex()==1) refreshStats(); });
        tabs.addChangeListener(e -> animateTabUnderline());
        main.add(tabs, BorderLayout.CENTER);
        refreshList();
        // Συγχρονισμος της θεσης του δεικτη tab μολις η διαταξη (layout) εχει ολοκληρωθει.
        SwingUtilities.invokeLater(this::animateTabUnderline);
        return main;
    }

    // Ενημερωνει (ομαλα, με animation) τη θεση/πλατος του κινουμενου δεικτη κατω απο το επιλεγμενο tab.
    private void animateTabUnderline() {
        if (tabs == null || tabs.getTabCount() == 0) return;
        Rectangle r = tabs.getBoundsAt(tabs.getSelectedIndex());
        if (r == null || r.width <= 0) return;
        tabUnderlineTargetX = r.x;
        tabUnderlineTargetW = r.width;
        if (tabUnderlineX < 0) {   // πρωτη φορα -- χωρις animation, πηγαινε κατευθειαν εκει
            tabUnderlineX = tabUnderlineTargetX;
            tabUnderlineW = tabUnderlineTargetW;
            tabs.repaint();
            return;
        }
        if (tabUnderlineTimer != null && tabUnderlineTimer.isRunning()) return;   // ηδη κινειται -- ο στοχος μολις ενημερωθηκε
        tabUnderlineTimer = new javax.swing.Timer(10, e2 -> {
            float t = 0.22f;
            tabUnderlineX += (tabUnderlineTargetX - tabUnderlineX) * t;
            tabUnderlineW += (tabUnderlineTargetW - tabUnderlineW) * t;
            if (Math.abs(tabUnderlineTargetX - tabUnderlineX) < 0.6f && Math.abs(tabUnderlineTargetW - tabUnderlineW) < 0.6f) {
                tabUnderlineX = tabUnderlineTargetX; tabUnderlineW = tabUnderlineTargetW;
                ((javax.swing.Timer) e2.getSource()).stop();
            }
            tabs.repaint();
        });
        tabUnderlineTimer.start();
    }

    // Αν υπαρχει ημερομηνια ολοκληρωσης (ταινια: παρακολουθηση), η κατασταση γινεται «Ολοκληρωμενο».
    private void applyAutoComplete(MediaItem i) {
        String end = "";
        if (i instanceof Movie m)        end = m.getWatchDate();
        else if (i instanceof Series s)  end = s.getEndDate();
        else if (i instanceof Book b)    end = b.getEndDate();
        else if (i instanceof VideoGame g) end = g.getEndDate();
        if (end != null && !end.trim().isEmpty()) i.setStatusKey("completed");
    }

    private Color typeCol(MediaItem i) {
        if (i instanceof Movie)     return movieCol();
        if (i instanceof Series)    return seriesCol();
        if (i instanceof Book)      return bookCol();
        if (i instanceof VideoGame) return gameCol();
        return accent();
    }
    private Color typeBg(MediaItem i) {
        if (i instanceof Movie)     return movieBg();
        if (i instanceof Series)    return seriesBg();
        if (i instanceof Book)      return bookBg();
        if (i instanceof VideoGame) return gameBg();
        return surface2();
    }
    private String typeLabel(MediaItem i) {
        if (i instanceof Movie)     return "Ταινία";
        if (i instanceof Series)    return "Σειρά";
        if (i instanceof Book)      return "Βιβλίο";
        if (i instanceof VideoGame) return "Game";
        return "?";
    }

    // Read-only παραθυρο προβολης μιας καταχωρησης
    private void openViewDialog(MediaItem item) {
        JDialog dlg = new JDialog(this, "Προβολή", true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(surface()); root.setBorder(new EmptyBorder(24,28,24,28));

        // ── Κεφαλιδα: εικονα + τιτλος ──
        JPanel header = new RowPanel(new BorderLayout(16,0)); header.setOpaque(false); header.setAlignmentX(LEFT_ALIGNMENT);
        ImageIcon thumb = imageStore.loadThumb(item.getImagePath(), 92, 130);
        if (thumb != null) {
            JLabel img=new JLabel(thumb); img.setVerticalAlignment(SwingConstants.TOP);
            img.setBorder(new LineBorder(border(),1,true)); header.add(img, BorderLayout.WEST);
            img.setToolTipText("Κλικ για μεγέθυνση");
            img.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            img.addMouseListener(new MouseAdapter(){
                @Override public void mouseClicked(MouseEvent e){ showImageFull(item.getImagePath(), item.getTitle()); }
            });
        }
        JPanel tb = new JPanel(); tb.setOpaque(false); tb.setLayout(new BoxLayout(tb, BoxLayout.Y_AXIS));
        JLabel badge = new JLabel(typeLabel(item)); badge.setFont(FONT_LABEL); badge.setOpaque(true);
        badge.setForeground(Color.WHITE); badge.setBackground(typeCol(item)); badge.setBorder(new EmptyBorder(2,8,2,8));
        badge.setAlignmentX(LEFT_ALIGNMENT);
        JTextArea title = wrapText(item.getTitle(), new Font(Fonts.UI,Font.BOLD,18), txt());
        JLabel sub = new JLabel((item.getYear() > 0 ? item.getYear() + (item.getGenre().isEmpty() ? "" : "   ·   ") : "") + item.getGenre()); sub.setFont(FONT_BODY); sub.setForeground(txtMuted()); sub.setAlignmentX(LEFT_ALIGNMENT);
        JLabel stars = new JLabel(starsStr(item.getRating())); stars.setFont(FONT_SYM); stars.setForeground(starOn()); stars.setAlignmentX(LEFT_ALIGNMENT);
        tb.add(badge); tb.add(vgap(8)); tb.add(title); tb.add(vgap(5)); tb.add(sub); tb.add(vgap(9)); tb.add(stars);
        JPanel sf = new JPanel(new FlowLayout(FlowLayout.LEFT,6,0)); sf.setOpaque(false); sf.setAlignmentX(LEFT_ALIGNMENT);
        sf.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        if (!item.getStatusKey().isEmpty()) {
            JLabel pill=new JLabel(statusLabel(item.getStatusKey())); pill.setFont(FONT_LABEL); pill.setOpaque(true);
            pill.setForeground(Color.WHITE); pill.setBackground(statusColor(item.getStatusKey())); pill.setBorder(new EmptyBorder(2,8,2,8));
            sf.add(pill);
        }
        if (item.isFavorite()) {
            JLabel hv=new JLabel("Αγαπημένο", new GlyphIcon(GlyphIcon.Kind.HEART,new Color(229,73,109),14,14), SwingConstants.LEFT);
            hv.setFont(FONT_SMALL); hv.setForeground(new Color(229,73,109)); hv.setIconTextGap(4); sf.add(hv);
        }
        tb.add(vgap(9)); tb.add(sf);
        header.add(tb, BorderLayout.CENTER);
        root.add(header); root.add(vgap(20)); root.add(viewDivider()); root.add(vgap(16));
        if (!item.getProgressLabel().isEmpty())
            root.add(infoLine("Πρόοδος", item.getProgressLabel()
                    + (item.getProgressFraction() >= 0 && !item.getProgressLabel().endsWith("%")
                       ? "   (" + Math.round(item.getProgressFraction() * 100) + "%)" : "")));

        // ── Λεπτομερειες ανα τυπο (στοιχισμενες γραμμες) ──
        if (item instanceof Movie m) {
            root.add(infoLinePeople("Σκηνοθέτης", m.getDirector(), dlg));
            root.add(infoLinePeople("Ηθοποιοί", m.getActors(), dlg));
            root.add(infoLine("Παρακολούθηση", m.getWatchDate()));
        } else if (item instanceof Series s) {
            root.add(infoLine("Σεζόν", String.valueOf(s.getSeasons())));
            root.add(infoLinePeople("Ηθοποιοί", s.getActors(), dlg));
            root.add(infoLine("Παρακολούθηση", dateRange(s.getStartDate(), s.getEndDate())));
        } else if (item instanceof Book b) {
            root.add(infoLinePeople("Συγγραφέας", b.getAuthor(), dlg));
            root.add(infoLine("Εκδότης", b.getPublisher()));
            root.add(infoLine("Σελίδες", String.valueOf(b.getPages())));
            root.add(infoLine("Ανάγνωση", dateRange(b.getStartDate(), b.getEndDate())));
        } else if (item instanceof VideoGame g) {
            root.add(infoLinePeople("Developer", g.getDeveloper(), dlg));
            root.add(infoLine("Platform", g.getPlatform()));
            root.add(infoLine("Παίξιμο", dateRange(g.getStartDate(), g.getEndDate())));
            if (g.hasPlatinum()) root.add(infoLine("Platinum", "Ναι" + (g.getPlatinumDate().isEmpty()?"":"  ("+g.getPlatinumDate()+")")));
        }
        if (item.getTags() != null && !item.getTags().isEmpty())
            root.add(infoLine("Ετικέτες", "#" + String.join("   #", item.getTags())));

        // ── Σημειωσεις ──
        if (item.getNotes() != null && !item.getNotes().isEmpty()) {
            root.add(vgap(4)); root.add(viewDivider()); root.add(vgap(12));
            JLabel nh = new JLabel("ΣΗΜΕΙΩΣΕΙΣ / ΣΧΟΛΙΑ"); nh.setFont(FONT_LABEL); nh.setForeground(txtMuted()); nh.setAlignmentX(LEFT_ALIGNMENT);
            root.add(nh); root.add(vgap(8));
            JTextArea na = new JTextArea(item.getNotes()); na.setEditable(false); na.setLineWrap(true); na.setWrapStyleWord(true);
            na.setFont(FONT_BODY); na.setBackground(surface2()); na.setForeground(txt()); na.setBorder(new EmptyBorder(10,12,10,12));
            JScrollPane nsp = new JScrollPane(na); nsp.setBorder(new LineBorder(border(),1,true));
            nsp.setAlignmentX(LEFT_ALIGNMENT); nsp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
            nsp.setPreferredSize(new Dimension(500, 120)); nsp.getViewport().setBackground(surface2());
            nsp.getVerticalScrollBar().setUnitIncrement(48);
            root.add(nsp);
        }
        root.add(vgap(24));

        // ── Κουμπια ──
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); btnRow.setOpaque(false); btnRow.setAlignmentX(LEFT_ALIGNMENT);
        btnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        JButton editB = new JButton("Επεξεργασία"); editB.setFont(new Font(Fonts.UI,Font.BOLD,12));
        editB.setBackground(accent()); editB.setForeground(Color.WHITE); editB.setBorderPainted(false); editB.setFocusPainted(false);
        editB.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        editB.addActionListener(e -> { dlg.dispose(); openEditDialog(item); });
        JButton closeB = smallBtn("Κλείσιμο"); closeB.addActionListener(e -> dlg.dispose());
        JButton delB = smallBtn("Διαγραφή"); delB.setForeground(danger());
        delB.addActionListener(e -> { dlg.dispose(); deleteItems(List.of(item)); });
        btnRow.add(delB); btnRow.add(closeB); btnRow.add(editB);
        root.add(btnRow);

        JScrollPane sp = new JScrollPane(root,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.setBackground(surface());
        sp.getViewport().setBackground(surface());
        sp.getVerticalScrollBar().setUnitIncrement(48);
        sp.getVerticalScrollBar().setBlockIncrement(200);
        dlg.setContentPane(sp);
        bindEscape(dlg);
        dlg.getRootPane().registerKeyboardAction(e -> { dlg.dispose(); openItemDialog(item); },
                KeyStroke.getKeyStroke(KeyEvent.VK_E, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        editB.setToolTipText("Επεξεργασία (E)");
        dlg.setSize(620, 660); dlg.setMinimumSize(new Dimension(460, 400));
        reflowOnResize(dlg, root);
        dlg.setLocationRelativeTo(this); dlg.setVisible(true);
    }

    // Κειμενο που αναδιπλωνεται στο διαθεσιμο πλατος (αντι για <html> με σταθερο πλατος σε pixels)
    private JTextArea wrapText(String text, Font font, Color color) {
        JTextArea a = new JTextArea(text == null ? "" : text) {
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        a.setEditable(false); a.setFocusable(false); a.setOpaque(false);
        a.setLineWrap(true); a.setWrapStyleWord(true);
        a.setFont(font); a.setForeground(color); a.setBorder(null);
        a.setAlignmentX(LEFT_ALIGNMENT);
        a.setCursor(Cursor.getDefaultCursor());
        return a;
    }
    // Μετα απο αλλαγη μεγεθους (και στο πρωτο ανοιγμα) ξαναϋπολογιζονται τα υψη των κειμενων
    private void reflowOnResize(JDialog dlg, JComponent root) {
        dlg.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { SwingUtilities.invokeLater(() -> { root.revalidate(); root.repaint(); }); }
            @Override public void componentShown(ComponentEvent e)   { SwingUtilities.invokeLater(() -> { root.revalidate(); root.repaint(); }); }
        });
    }
    // Panel που δεν «τεντωνει» καθετα μεσα σε BoxLayout: μεγιστο υψος = το τρεχον προτιμωμενο
    static class RowPanel extends JPanel {
        RowPanel(LayoutManager lm) { super(lm); }
        @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
    }

    private JComponent viewDivider() {
        JPanel d = new JPanel(); d.setBackground(border());
        d.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        d.setPreferredSize(new Dimension(10,1)); d.setAlignmentX(LEFT_ALIGNMENT);
        return d;
    }
    private String dateRange(String start, String end) {
        boolean hs = start!=null && !start.isEmpty(), he = end!=null && !end.isEmpty();
        if (!hs && !he) return "";
        if (hs && !he)  return start + "   →   σε εξέλιξη";
        if (!hs)        return "—   →   " + end;
        return start + "   →   " + end;
    }
    private JPanel infoLine(String label, String value) {
        if (value == null || value.trim().isEmpty()) {
            JPanel e = new JPanel(); e.setOpaque(false);
            e.setMaximumSize(new Dimension(0,0)); e.setPreferredSize(new Dimension(0,0));
            return e;
        }
        JPanel p = new RowPanel(new BorderLayout(12,0)); p.setOpaque(false); p.setAlignmentX(LEFT_ALIGNMENT);
        p.setBorder(new EmptyBorder(0,0,11,0));
        JLabel l = new JLabel(label); l.setFont(FONT_SMALL); l.setForeground(txtMuted());
        l.setPreferredSize(new Dimension(120, 20)); l.setVerticalAlignment(SwingConstants.TOP);
        p.add(l, BorderLayout.WEST); p.add(wrapText(value, FONT_BODY, txt()), BorderLayout.CENTER);
        return p;
    }

    // Σαν infoLine, αλλα η τιμη μπορει να περιεχει ενα ή περισσοτερα ονοματα
    // (χωρισμενα με κομμα -- π.χ. ηθοποιοι), και καθε ονομα γινεται clickable
    // link: κλικ -> searchForPerson (βλ. παρακατω) -- δειχνει ολες τις καταχωρησεις
    // οπου εμφανιζεται αυτο το ονομα (σκηνοθετης, ηθοποιος, συγγραφεας, developer...).
    // dlgToClose: το παραθυρο προβολης που πρεπει να κλεισει πριν εμφανιστει η αναζητηση (ή null).
    private JPanel infoLinePeople(String label, String value, JDialog dlgToClose) {
        if (value == null || value.trim().isEmpty()) {
            JPanel e = new JPanel(); e.setOpaque(false);
            e.setMaximumSize(new Dimension(0,0)); e.setPreferredSize(new Dimension(0,0));
            return e;
        }
        JPanel p = new RowPanel(new BorderLayout(12,0)); p.setOpaque(false); p.setAlignmentX(LEFT_ALIGNMENT);
        p.setBorder(new EmptyBorder(0,0,11,0));
        JLabel l = new JLabel(label); l.setFont(FONT_SMALL); l.setForeground(txtMuted());
        l.setPreferredSize(new Dimension(120, 20)); l.setVerticalAlignment(SwingConstants.TOP);
        JPanel names = new JPanel(new WrapLayout(FlowLayout.LEFT, 0, 2)); names.setOpaque(false);
        String[] parts = value.split(",");
        for (int i = 0; i < parts.length; i++) {
            String name = parts[i].trim();
            if (name.isEmpty()) continue;
            names.add(personLink(name, dlgToClose, FONT_BODY));
            if (i < parts.length - 1) {
                JLabel comma = new JLabel(",\u00A0\u00A0"); comma.setFont(FONT_BODY); comma.setForeground(txt());
                names.add(comma);
            }
        }
        p.add(l, BorderLayout.WEST); p.add(names, BorderLayout.CENTER);
        return p;
    }

    // Ενα «κλικαρισμενο» ονομα (σκηνοθετης/ηθοποιος/συγγραφεας/developer κλπ):
    // υπογραμμιζεται στο hover, και στο κλικ ανοιγει αναζητηση για ολες τις
    // καταχωρησεις οπου εμφανιζεται αυτο το ονομα.
    private JLabel personLink(String name, JDialog dlgToClose, Font font) {
        JLabel lbl = new JLabel(name);
        lbl.setFont(font); lbl.setForeground(accent());
        lbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        lbl.setToolTipText("Προφίλ: " + name);
        if (people.hasPhoto(name)) {                       // μικρο avatar διπλα στο ονομα
            lbl.setIcon(avatarIcon(name, font.getSize() + 5));
            lbl.setIconTextGap(4);
        }
        lbl.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (dlgToClose != null) dlgToClose.dispose();
                openPersonDialog(name);
            }
            @Override public void mouseEntered(MouseEvent e) { lbl.setText("<html><u>" + htmlEsc(name) + "</u></html>"); }
            @Override public void mouseExited(MouseEvent e)  { lbl.setText(name); }
        });
        return lbl;
    }

    // Αναζητα ολη τη συλλογη για ενα συγκεκριμενο ατομο (σκηνοθετη/ηθοποιο/συγγραφεα/developer):
    // καθαριζει τα υπολοιπα φιλτρα (τυπος/αγαπημενα/βαθμολογια/κατασταση) ωστε να
    // φανουν ΟΛΕΣ οι σχετικες καταχωρησεις, βαζει το ονομα στην αναζητηση και παει στο tab συλλογης.
    private void searchForPerson(String name) {
        if (name == null || name.trim().isEmpty()) return;
        filterType = "all"; filterFavorite = false; filterMinRating = 0; filterStatus = "";
        if (statusFilterBox != null) statusFilterBox.setSelectedIndex(0);
        if (favChip != null) favChip.setChipSelected(false);
        if (ratingChip != null) ratingChip.setChipSelected(false);
        if (filterBar != null)
            for (Component c : filterBar.getComponents())
                if (c instanceof ChipButton cb && cb != favChip && cb != ratingChip)
                    cb.setChipSelected(cb.key.equals("all"));
        filterPerson = name.trim();
        if (searchField != null) searchField.setText("");   // καθαρη αναζητηση — το φιλτρο ατομου αρκει
        searchQuery = "";
        if (tabs != null) tabs.setSelectedIndex(0);
        refreshList();
    }

    private void clearPersonFilter() { filterPerson = ""; refreshList(); }

    // Ενημερωνει τη μπαρα: «Καταχωρησεις με: Christopher Nolan · Σκηνοθετης σε 4 · Ηθοποιος σε 1   [✕]»
    private void updatePersonBar() {
        if (personBar == null) return;
        personBar.removeAll();
        if (filterPerson.isEmpty()) { personBar.setVisible(false); return; }
        Map<String,Long> roles = new LinkedHashMap<>();
        for (MediaItem i : collection) { String r = roleOf(i, filterPerson); if (r != null) roles.merge(r, 1L, Long::sum); }
        StringBuilder rs = new StringBuilder();
        roles.forEach((r,c) -> rs.append("   ·   ").append(r).append(" σε ").append(c));
        JLabel lbl = new JLabel("<html>Καταχωρήσεις με: <b>" + htmlEsc(filterPerson) + "</b>"
                + "<span style='color:" + hex(txtMuted()) + "'>" + htmlEsc(rs.toString()) + "</span></html>");
        lbl.setFont(FONT_BODY); lbl.setForeground(txt());
        lbl.setIcon(avatarIcon(filterPerson, 30)); lbl.setIconTextGap(10);
        JButton prof = smallBtn("Προφίλ");
        prof.addActionListener(e -> openPersonDialog(filterPerson));
        JButton x = smallBtn("\u2715  Καθαρισμός");
        x.setToolTipText("Εμφάνιση όλης της συλλογής");
        x.addActionListener(e -> clearPersonFilter());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); btns.setOpaque(false);
        btns.add(prof); btns.add(x);
        personBar.add(lbl, BorderLayout.CENTER); personBar.add(btns, BorderLayout.EAST);
        personBar.setVisible(true);
        personBar.revalidate(); personBar.repaint();
    }
    private static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }

    // ── Προφιλ ατομου ─────────────────────────────────────────────────────────

    private String canonicalName(String n) {
        PersonStore.Person p = people.get(n);
        if (p != null) return p.getName();
        String k = PersonStore.key(n);
        for (MediaItem i : collection) {
            List<String> all = new ArrayList<>();
            if (i instanceof Movie m) { all.addAll(splitNames(m.getDirector())); all.addAll(splitNames(m.getActors())); }
            else if (i instanceof Series s) all.addAll(splitNames(s.getActors()));
            else if (i instanceof Book b) all.addAll(splitNames(b.getAuthor()));
            else if (i instanceof VideoGame g) all.addAll(splitNames(g.getDeveloper()));
            for (String a : all) if (PersonStore.key(a).equals(k)) return a;
        }
        return n;
    }

    // Στρογγυλο avatar: η φωτογραφια του ατομου (κομμενη σε κυκλο, με ομαλη ακρη)
    // ή, αν δεν εχει, τα αρχικα του πανω σε κυκλο στο χρωμα της εφαρμογης.
    private ImageIcon avatarIcon(String name, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Ellipse2D circle = new Ellipse2D.Float(0, 0, size, size);
        PersonStore.Person p = people.get(name);
        ImageIcon photo = p == null ? null : imageStore.loadThumb(p.getPhotoPath(), size * 2, size * 2);
        if (photo != null) {
            // μασκα: πρωτα ο κυκλος (antialiased), μετα η εικονα μονο μεσα του (SrcIn)
            g2.setColor(Color.WHITE); g2.fill(circle);
            g2.setComposite(AlphaComposite.SrcIn);
            g2.drawImage(photo.getImage(), 0, 0, size, size, null);
        } else {
            g2.setColor(accent()); g2.fill(circle);
            String[] w = name.trim().split("\\s+");
            String ini = (w[0].isEmpty() ? "?" : w[0].substring(0, 1))
                    + (w.length > 1 ? w[w.length - 1].substring(0, 1) : "");
            ini = ini.toUpperCase();
            g2.setColor(Color.WHITE);
            g2.setFont(new Font(Fonts.UI, Font.BOLD, Math.max(8, (int) (size * 0.38))));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(ini, (size - fm.stringWidth(ini)) / 2, (size - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.dispose();
        return new ImageIcon(img);
    }

    // Παραθυρο προφιλ: φωτογραφια (κλικ για αλλαγη), ρολοι, στατιστικα, σημειωσεις
    // και ολες οι καταχωρησεις του ατομου (κλικ σε μια -> προβολη της).
    private void openPersonDialog(String rawName) {
        if (rawName == null || rawName.trim().isEmpty()) return;
        // «Κανονικο» ονομα για εμφανιση: οπως εχει αποθηκευτει στο προφιλ, αλλιως οπως γραφτηκε στις καταχωρησεις
        final String name = canonicalName(rawName.trim());
        List<MediaItem> works = collection.stream()
                .filter(i -> roleOf(i, name) != null)
                .sorted(Comparator.comparingInt(MediaItem::getYear).reversed()
                        .thenComparing(i -> i.getTitle().toLowerCase()))
                .collect(Collectors.toList());

        JDialog dlg = new JDialog(this, name, true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(surface()); root.setBorder(new EmptyBorder(24,28,24,28));

        // ── Κεφαλιδα: avatar + ονομα + ρολοι + στατιστικα ──
        JPanel header = new RowPanel(new BorderLayout(20,0)); header.setOpaque(false);
        header.setAlignmentX(LEFT_ALIGNMENT);
        JLabel avatar = new JLabel(avatarIcon(name, 112));
        avatar.setVerticalAlignment(SwingConstants.TOP);
        avatar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        avatar.setToolTipText("Κλικ για αλλαγή φωτογραφίας");
        header.add(avatar, BorderLayout.WEST);

        JPanel tb = new JPanel(); tb.setOpaque(false); tb.setLayout(new BoxLayout(tb, BoxLayout.Y_AXIS));
        JTextArea nameLbl = wrapText(name, new Font(Fonts.UI, Font.BOLD, 20), txt());
        tb.add(nameLbl); tb.add(vgap(8));

        // Ρολοι ως χρωματιστα pills (π.χ. «Σκηνοθετης · 3»)
        Map<String,Long> roles = new LinkedHashMap<>();
        for (MediaItem i : works) roles.merge(roleOf(i, name), 1L, Long::sum);
        JPanel rolesRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); rolesRow.setOpaque(false);
        rolesRow.setAlignmentX(LEFT_ALIGNMENT); rolesRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        roles.forEach((r, c) -> {
            JLabel pill = new JLabel(r + "  ·  " + c); pill.setFont(FONT_LABEL); pill.setOpaque(true);
            pill.setForeground(accent()); pill.setBackground(surface2()); pill.setBorder(new EmptyBorder(3,9,3,9));
            rolesRow.add(pill);
        });
        tb.add(rolesRow); tb.add(vgap(10));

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
        JTextArea statsLbl = wrapText(String.join("  ·  ", st), FONT_SYM, txtMuted());
        tb.add(statsLbl); tb.add(vgap(12));

        // Κουμπια φωτογραφιας
        JPanel photoBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); photoBtns.setOpaque(false);
        photoBtns.setAlignmentX(LEFT_ALIGNMENT); photoBtns.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JButton pickPhoto = smallBtn(people.hasPhoto(name) ? "Αλλαγή φωτογραφίας..." : "Προσθήκη φωτογραφίας...");
        JButton removePhoto = smallBtn("Αφαίρεση");
        removePhoto.setVisible(people.hasPhoto(name));
        Runnable afterPhotoChange = () -> {
            people.save();
            avatar.setIcon(avatarIcon(name, 112));
            pickPhoto.setText(people.hasPhoto(name) ? "Αλλαγή φωτογραφίας..." : "Προσθήκη φωτογραφίας...");
            removePhoto.setVisible(people.hasPhoto(name));
            refreshList();   // ωστε να φανουν τα μικρα avatars στις καρτες
        };
        Runnable choosePhoto = () -> {
            String path = chooseImageFile();
            if (path == null) return;
            people.getOrCreate(name).setPhotoPath(imageStore.persist(path));
            afterPhotoChange.run();
        };
        pickPhoto.addActionListener(e -> choosePhoto.run());
        removePhoto.addActionListener(e -> { PersonStore.Person p = people.get(name); if (p != null) p.setPhotoPath(""); afterPhotoChange.run(); });
        avatar.addMouseListener(new MouseAdapter(){ @Override public void mouseClicked(MouseEvent e){ choosePhoto.run(); } });
        photoBtns.add(pickPhoto); photoBtns.add(removePhoto);
        tb.add(photoBtns);
        header.add(tb, BorderLayout.CENTER);
        root.add(header); root.add(vgap(20)); root.add(viewDivider()); root.add(vgap(14));

        // ── Σημειωσεις / βιογραφικο (αποθηκευονται στο κλεισιμο) ──
        JLabel bh = new JLabel("ΣΗΜΕΙΩΣΕΙΣ / ΒΙΟΓΡΑΦΙΚΟ"); bh.setFont(FONT_LABEL); bh.setForeground(txtMuted()); bh.setAlignmentX(LEFT_ALIGNMENT);
        root.add(bh); root.add(vgap(6));
        PersonStore.Person existing = people.get(name);
        JTextArea bio = new JTextArea(existing == null ? "" : existing.getBio(), 3, 20);
        bio.setLineWrap(true); bio.setWrapStyleWord(true); bio.setFont(FONT_BODY);
        bio.setBackground(surface2()); bio.setForeground(txt()); bio.setCaretColor(txt()); bio.setBorder(new EmptyBorder(8,10,8,10));
        JScrollPane bioSp = new JScrollPane(bio); bioSp.setBorder(new LineBorder(border(),1,true));
        bioSp.setAlignmentX(LEFT_ALIGNMENT); bioSp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        bioSp.setPreferredSize(new Dimension(520, 80)); bioSp.getViewport().setBackground(surface2());
        root.add(bioSp); root.add(vgap(20));
        Runnable saveBio = () -> {
            String b = bio.getText().trim();
            PersonStore.Person p = people.get(name);
            String old = p == null ? "" : p.getBio();
            if (!b.equals(old)) { people.getOrCreate(name).setBio(b); people.save(); }
        };

        // ── Καταχωρησεις ──
        JLabel wh = new JLabel("ΚΑΤΑΧΩΡΗΣΕΙΣ (" + works.size() + ")"); wh.setFont(FONT_LABEL); wh.setForeground(txtMuted()); wh.setAlignmentX(LEFT_ALIGNMENT);
        root.add(wh); root.add(vgap(8));
        if (works.isEmpty()) {
            JLabel none = new JLabel("Δεν υπάρχουν καταχωρήσεις με αυτό το όνομα.");
            none.setFont(FONT_BODY); none.setForeground(txtMuted()); none.setAlignmentX(LEFT_ALIGNMENT);
            root.add(none);
        }
        for (MediaItem it : works) {
            root.add(personWorkRow(it, roleOf(it, name), () -> { saveBio.run(); dlg.dispose(); openViewDialog(it); }));
            root.add(vgap(8));
        }
        root.add(vgap(16));

        // ── Κουμπια ──
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0)); btnRow.setOpaque(false);
        btnRow.setAlignmentX(LEFT_ALIGNMENT); btnRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        JButton closeB = smallBtn("Κλείσιμο");
        closeB.addActionListener(e -> { saveBio.run(); dlg.dispose(); });
        JButton showB = new JButton("Εμφάνιση στη συλλογή"); showB.setFont(new Font(Fonts.UI,Font.BOLD,12));
        showB.setBackground(accent()); showB.setForeground(Color.WHITE); showB.setBorderPainted(false); showB.setFocusPainted(false);
        showB.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        showB.addActionListener(e -> { saveBio.run(); dlg.dispose(); searchForPerson(name); });
        btnRow.add(closeB); btnRow.add(showB);
        root.add(btnRow);

        dlg.addWindowListener(new WindowAdapter(){ @Override public void windowClosing(WindowEvent e){ saveBio.run(); } });
        JScrollPane sp = new JScrollPane(root, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.setBackground(surface());
        sp.getVerticalScrollBar().setUnitIncrement(48);
        sp.getViewport().setBackground(surface());
        dlg.setContentPane(sp);
        bindEscape(dlg);
        dlg.setSize(640, Math.min(760, 430 + works.size() * 74));
        dlg.setMinimumSize(new Dimension(480, 400));
        reflowOnResize(dlg, root);
        dlg.setLocationRelativeTo(this); dlg.setVisible(true);
    }

    // Μια γραμμη στη λιστα του προφιλ: εξωφυλλο, τιτλος · ετος, τυπος · ρολος · κατασταση, αστερια.
    private JPanel personWorkRow(MediaItem item, String role, Runnable onClick) {
        Color col = typeCol(item);
        HoverCard row = new HoverCard(); row.setLayout(new BorderLayout(12,0)); row.setAlignmentX(LEFT_ALIGNMENT);
        row.setBorder(new CompoundBorder(new LineBorder(border(),1,true), new EmptyBorder(8,10,8,12)));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

        ImageIcon thumb = imageStore.loadThumb(item.getImagePath(), 36, 50);
        JLabel ic;
        if (thumb != null) ic = new JLabel(thumb);
        else {
            ic = new JLabel(typeLabel(item).substring(0,1), SwingConstants.CENTER);
            ic.setFont(new Font(Fonts.UI,Font.BOLD,14)); ic.setForeground(col);
            ic.setOpaque(true); ic.setBackground(typeBg(item));
        }
        ic.setPreferredSize(new Dimension(36, 50));
        row.add(ic, BorderLayout.WEST);

        JPanel mid = new JPanel(); mid.setOpaque(false); mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel t = new JLabel("<html><b>" + htmlEsc(item.getTitle()) + "</b>&nbsp;&nbsp;<span style='color:"
                + hex(txtMuted()) + "'>" + item.getYear() + "</span></html>");
        t.setFont(FONT_CARD); t.setForeground(txt());
        StringBuilder sub = new StringBuilder("<html><span style='color:" + hex(col) + "'>" + htmlEsc(typeLabel(item)) + "</span>");
        sub.append("&nbsp;&nbsp;·&nbsp;&nbsp;").append(htmlEsc(role));
        if (!item.getGenre().isEmpty()) sub.append("&nbsp;&nbsp;·&nbsp;&nbsp;").append(htmlEsc(item.getGenre()));
        if (!item.getStatusKey().isEmpty())
            sub.append("&nbsp;&nbsp;·&nbsp;&nbsp;<span style='color:").append(hex(statusColor(item.getStatusKey())))
                    .append("'>").append(htmlEsc(statusLabel(item.getStatusKey()))).append("</span>");
        sub.append("</html>");
        JLabel s2 = new JLabel(sub.toString()); s2.setFont(FONT_SMALL); s2.setForeground(txtMuted());
        mid.add(Box.createVerticalGlue()); mid.add(t); mid.add(vgap(4)); mid.add(s2); mid.add(Box.createVerticalGlue());
        row.add(mid, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 14)); right.setOpaque(false);
        if (item.isFavorite()) right.add(new JLabel(new GlyphIcon(GlyphIcon.Kind.HEART, new Color(229,73,109), 14, 14)));
        if (item.getRating() > 0) {
            JLabel stars = new JLabel(starsStr(item.getRating())); stars.setFont(FONT_SYM); stars.setForeground(starOn());
            right.add(stars);
        }
        row.add(right, BorderLayout.EAST);

        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        row.setToolTipText("Κλικ για προβολή");
        row.addMouseListener(new MouseAdapter(){ @Override public void mouseClicked(MouseEvent e){ onClick.run(); } });
        return row;
    }

    // ── Παραθυρο καταχωρησης (νεα + επεξεργασια) ──────────────────────────────
    // Αντικαθιστα την παλια φορμα της αριστερης στηλης και το ξεχωριστο παραθυρο επεξεργασιας:
    // ενα παραθυρο, ιδια πεδια, ιδιοι ελεγχοι. existing == null -> νεα καταχωρηση.
    private void openEditDialog(MediaItem item) { openItemDialog(item); }

    static String typeKey(MediaItem i) {
        return i instanceof Movie ? "movie" : i instanceof Series ? "series" : i instanceof Book ? "book" : "game";
    }

    private void openItemDialog(MediaItem existing) {
        final boolean isNew = existing == null;
        final String[] type = { isNew ? lastNewType : typeKey(existing) };
        final String[] img  = { isNew ? "" : existing.getImagePath() };

        JDialog dlg = new JDialog(this, isNew ? "Νέα καταχώρηση" : "Επεξεργασία", true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(surface()); root.setBorder(new EmptyBorder(20,24,12,24));

        JLabel header = new JLabel(isNew ? "Νέα καταχώρηση" : "Επεξεργασία");
        header.setFont(new Font(Fonts.UI, Font.BOLD, 17)); header.setForeground(txt()); header.setAlignmentX(LEFT_ALIGNMENT);
        root.add(header); root.add(vgap(14));

        // ── Πεδια ──
        JTextField titleF = dialogField(isNew ? "" : existing.getTitle());
        JTextField yearF  = dialogField(isNew ? "" : (existing.getYear() > 0 ? String.valueOf(existing.getYear()) : ""));
        JTextField genreF = dialogField(isNew ? "" : existing.getGenre());
        JTextField ex1F = dialogField(""), ex2F = dialogField(""), pubF = dialogField("");
        JTextField d1F = dialogField(""), d2F = dialogField(""), platDateF = dialogField("");
        JTextField prog1F = dialogField(""), prog2F = dialogField("");
        JCheckBox platCheck = new JCheckBox("Platinum Trophy");
        platCheck.setFont(FONT_SMALL); platCheck.setForeground(txt()); platCheck.setOpaque(false);
        platCheck.addActionListener(e -> platDateF.setEnabled(platCheck.isSelected()));
        RatingPanel rating = new RatingPanel(); rating.setAlignmentX(LEFT_ALIGNMENT);
        JComboBox<String> statusBox = styledCombo(STATUS_LABELS);
        JCheckBox favCheck = new JCheckBox("♥  Αγαπημένο");
        favCheck.setFont(FONT_SYM); favCheck.setForeground(txt()); favCheck.setOpaque(false);
        JTextField tagsF = dialogField("");
        JTextArea notesA = new JTextArea(4, 20);
        notesA.setLineWrap(true); notesA.setWrapStyleWord(true);
        notesA.setFont(FONT_BODY); notesA.setBackground(surface2()); notesA.setForeground(txt());
        notesA.setCaretColor(txt()); notesA.setBorder(new EmptyBorder(6,8,6,8));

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
            }
            rating.setRating(it.getRating());
            statusBox.setSelectedItem(statusLabel(it.getStatusKey()));
            favCheck.setSelected(it.isFavorite());
            tagsF.setText(tagsToString(it.getTags()));
            notesA.setText(it.getNotes());
        }
        platDateF.setEnabled(platCheck.isSelected());

        // ── Επιλογη τυπου (μονο σε νεα καταχωρηση) ──
        JPanel typeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0)); typeRow.setOpaque(false);
        typeRow.setAlignmentX(LEFT_ALIGNMENT); typeRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        String[] tKeys = {"movie","series","book","game"}, tNames = {"Ταινία","Σειρά","Βιβλίο","Video Game"};
        List<ChipButton> typeChips = new ArrayList<>();

        // ── Εξωφυλλο (κλικ για επιλογη, ή συρε εδω μια εικονα) ──
        JLabel cover = new JLabel("", SwingConstants.CENTER);
        cover.setPreferredSize(new Dimension(96, 136)); cover.setMinimumSize(new Dimension(96, 136)); cover.setMaximumSize(new Dimension(96, 136));
        cover.setOpaque(true); cover.setBackground(surface2());
        cover.setBorder(BorderFactory.createDashedBorder(border(), 1.5f, 5, 3, true));
        cover.setFont(FONT_SMALL); cover.setForeground(txtMuted());
        cover.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cover.setToolTipText("Κλικ για επιλογή εικόνας — ή σύρε εδώ ένα αρχείο εικόνας");
        Runnable refreshCover = () -> {
            ImageIcon ic = imageStore.loadThumb(img[0], 92, 132);
            if (ic != null) { cover.setIcon(ic); cover.setText(""); cover.setBorder(new LineBorder(border(), 1, true)); }
            else { cover.setIcon(null); cover.setText("<html><center>Εξώφυλλο<br><small>κλικ ή σύρε<br>εικόνα εδώ</small></center></html>");
                   cover.setBorder(BorderFactory.createDashedBorder(border(), 1.5f, 5, 3, true)); }
        };
        refreshCover.run();
        cover.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { String p = chooseImageFile(); if (p != null) { img[0] = p; refreshCover.run(); } }
        });
        JButton removeImg = linkBtn("Αφαίρεση");
        removeImg.addActionListener(e -> { img[0] = ""; refreshCover.run(); });
        installImageDrop(cover, path -> { img[0] = path; refreshCover.run(); });
        installImageDrop(root,  path -> { img[0] = path; refreshCover.run(); });

        JPanel coverCol = new JPanel(); coverCol.setOpaque(false); coverCol.setLayout(new BoxLayout(coverCol, BoxLayout.Y_AXIS));
        cover.setAlignmentX(LEFT_ALIGNMENT); removeImg.setAlignmentX(LEFT_ALIGNMENT);
        coverCol.add(cover); coverCol.add(removeImg);

        // ── Τιτλος + αναζητηση online, ετος, ειδος ──
        JButton lookupBtn = smallBtn("Αναζήτηση online");
        lookupBtn.setIcon(new GlyphIcon(GlyphIcon.Kind.GLOBE, accent(), 14, 14));
        JPanel titleRow = new JPanel(new BorderLayout(6,0)); titleRow.setOpaque(false);
        titleRow.add(titleF, BorderLayout.CENTER); titleRow.add(lookupBtn, BorderLayout.EAST);
        JPanel yg = new JPanel(new GridLayout(1,2,8,0)); yg.setOpaque(false);
        yg.add(labeled("ΕΤΟΣ", yearF)); yg.add(labeled("ΕΙΔΟΣ", genreF));
        JPanel basics = new JPanel(); basics.setOpaque(false); basics.setLayout(new BoxLayout(basics, BoxLayout.Y_AXIS));
        JPanel titleBlock = labeled("ΤΙΤΛΟΣ *", titleRow);
        yg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        basics.add(titleBlock); basics.add(vgap(10)); yg.setAlignmentX(LEFT_ALIGNMENT); basics.add(yg);
        JLabel lookupHint = new JLabel(" "); lookupHint.setFont(FONT_SMALL); lookupHint.setForeground(txtMuted());
        lookupHint.setAlignmentX(LEFT_ALIGNMENT);
        basics.add(vgap(8)); basics.add(lookupHint); basics.add(Box.createVerticalGlue());

        JPanel top = new JPanel(new BorderLayout(16,0)); top.setOpaque(false); top.setAlignmentX(LEFT_ALIGNMENT);
        top.add(coverCol, BorderLayout.WEST); top.add(basics, BorderLayout.CENTER);
        top.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));

        // ── Ειδικα πεδια ανα τυπο ──
        JPanel ex1Row = labeled("", ex1F), ex2Row = labeled("", ex2F), pubRow = labeled("ΕΚΔΟΤΗΣ", pubF);
        JPanel d1Row = labeled("", dateWithPicker(d1F)), d2Row = labeled("", dateWithPicker(d2F));
        JPanel datesRow = new JPanel(new GridLayout(1,2,8,0)); datesRow.setOpaque(false);
        datesRow.add(d1Row); datesRow.add(d2Row);
        JPanel platRow = new JPanel(new GridLayout(1,2,8,0)); platRow.setOpaque(false);
        platRow.add(platCheck); platRow.add(labeled("ΗΜ. PLATINUM", dateWithPicker(platDateF)));
        JPanel p1Row = labeled("", prog1F), p2Row = labeled("ΕΠΕΙΣΟΔΙΟ", prog2F);
        JPanel progRow = new JPanel(new GridLayout(1,2,8,0)); progRow.setOpaque(false);
        progRow.add(p1Row); progRow.add(p2Row);
        for (JComponent c : new JComponent[]{ex1Row, ex2Row, pubRow, datesRow, platRow, progRow}) {
            c.setAlignmentX(LEFT_ALIGNMENT); c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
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
            genreF.setToolTipText(movie || series ? "π.χ. Δράμα, Θρίλερ" : book ? "π.χ. Μυθιστόρημα" : "π.χ. RPG");
            lookupHint.setText(book ? "Βιβλία: Open Library (χωρίς κλειδί)"
                    : game ? (rawgKey.isBlank() ? "Games: χρειάζεται δωρεάν κλειδί RAWG (Ρυθμίσεις)" : "Games: RAWG")
                    : (tmdbKey.isBlank() ? "Ταινίες/σειρές: χρειάζεται δωρεάν κλειδί TMDB (Ρυθμίσεις)" : "Ταινίες/σειρές: TMDB"));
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
                    updateTypeUI.run();
                });
                typeChips.add(chip); typeRow.add(chip);
            }
            root.add(typeRow); root.add(vgap(14));
        }
        root.add(top); root.add(vgap(12));
        root.add(ex1Row); root.add(vgap(10));
        root.add(ex2Row); root.add(vgap(10));
        root.add(pubRow); root.add(vgap(10));
        datesRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        root.add(datesRow); root.add(vgap(10));
        root.add(platRow); root.add(vgap(10));
        root.add(progRow); root.add(vgap(14));

        root.add(formLabel("ΒΑΘΜΟΛΟΓΙΑ")); root.add(vgap(4));
        root.add(rating); root.add(vgap(12));
        JPanel stRow = new JPanel(new GridLayout(1,2,8,0)); stRow.setOpaque(false); stRow.setAlignmentX(LEFT_ALIGNMENT);
        stRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        stRow.add(labeled("ΚΑΤΑΣΤΑΣΗ", statusBox));
        JPanel favWrap = new JPanel(new BorderLayout()); favWrap.setOpaque(false);
        favWrap.setBorder(new EmptyBorder(16,4,0,0)); favWrap.add(favCheck, BorderLayout.CENTER);
        stRow.add(favWrap);
        root.add(stRow); root.add(vgap(12));
        JPanel tagsRow = labeled("ΕΤΙΚΕΤΕΣ (χωρισμένες με κόμμα)", tagsF);
        tagsRow.setAlignmentX(LEFT_ALIGNMENT); tagsRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        root.add(tagsRow); root.add(vgap(12));
        root.add(formLabel("ΣΗΜΕΙΩΣΕΙΣ / ΣΧΟΛΙΑ")); root.add(vgap(4));
        JScrollPane notesSp = new JScrollPane(notesA);
        notesSp.setBorder(new LineBorder(border(),1,true)); notesSp.setAlignmentX(LEFT_ALIGNMENT);
        notesSp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120)); notesSp.setPreferredSize(new Dimension(400, 96));
        notesSp.getViewport().setBackground(surface2());
        root.add(notesSp);
        updateTypeUI.run();

        // ── Αναζητηση online ──
        lookupBtn.addActionListener(e -> {
            String q = titleF.getText().trim();
            if (q.isEmpty()) { showToast("Γράψε πρώτα έναν τίτλο για αναζήτηση", false); titleF.requestFocusInWindow(); return; }
            runLookup(dlg, lookupBtn, type[0], q, r -> {
                if (!r.title.isEmpty()) titleF.setText(r.title);
                if (r.year > 0) yearF.setText(String.valueOf(r.year));
                if (!r.genre.isEmpty()) genreF.setText(r.genre);
                switch (type[0]) {
                    case "movie" -> { if (!r.person.isEmpty()) ex1F.setText(r.person); if (!r.cast.isEmpty()) ex2F.setText(r.cast); }
                    case "series" -> { if (r.number > 0) ex1F.setText(String.valueOf(r.number)); if (!r.cast.isEmpty()) ex2F.setText(r.cast); }
                    case "book" -> { if (!r.person.isEmpty()) ex1F.setText(r.person); if (r.number > 0) ex2F.setText(String.valueOf(r.number));
                                     if (!r.publisher.isEmpty()) pubF.setText(r.publisher); }
                    case "game" -> { if (!r.person.isEmpty()) ex1F.setText(r.person); if (!r.platform.isEmpty()) ex2F.setText(r.platform); }
                }
            }, coverPath -> { img[0] = coverPath; refreshCover.run(); });
        });

        // ── Κουμπια ──
        JPanel btnRow = new JPanel(new BorderLayout()); btnRow.setBackground(surface());
        btnRow.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,border()), new EmptyBorder(10,24,12,24)));
        JLabel hint = new JLabel("Enter: αποθήκευση  ·  Esc: κλείσιμο"); hint.setFont(FONT_SMALL); hint.setForeground(txtMuted());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setOpaque(false);
        JButton cancelBtn = smallBtn("Ακύρωση"); cancelBtn.addActionListener(e -> dlg.dispose());
        JButton saveBtn = primaryBtn(isNew ? "Προσθήκη" : "Αποθήκευση");
        btns.add(cancelBtn); btns.add(saveBtn);
        btnRow.add(hint, BorderLayout.WEST); btnRow.add(btns, BorderLayout.EAST);

        saveBtn.addActionListener(e -> {
            String t = type[0];
            String title = titleF.getText().trim();
            if (title.isEmpty()) { showToast("Ο τίτλος είναι υποχρεωτικός", false); titleF.requestFocusInWindow(); return; }
            int year, num2 = 0, p1, p2;
            try {
                year = parseIntOrZero(yearF.getText());
                if (t.equals("series")) parseIntOrZero(ex1F.getText());
                if (t.equals("book"))   num2 = parseIntOrZero(ex2F.getText());
                p1 = parseIntOrZero(prog1F.getText());
                p2 = parseIntOrZero(prog2F.getText());
            } catch (NumberFormatException ex) {
                showToast("Έτος, σεζόν, σελίδες και πρόοδος δέχονται μόνο αριθμούς", false); return;
            }
            if (year != 0 && (year < 1800 || year > LocalDate.now().getYear() + 10)) {
                showToast("Το έτος δεν φαίνεται σωστό (" + year + ")", false); yearF.requestFocusInWindow(); return;
            }
            if (t.equals("book") && num2 > 0 && p1 > num2) { showToast("Η τρέχουσα σελίδα είναι μεγαλύτερη από τις σελίδες του βιβλίου", false); return; }
            String bad = firstBadDate(d1F.getText(), d2F.getText(), platDateF.getText());
            if (bad != null) { showToast("Η ημερομηνία «" + bad + "» πρέπει να είναι της μορφής ηη/μμ/εεεε", false); return; }

            MediaItem item = existing;
            if (isNew) {
                final int fy = year;
                boolean dup = collection.stream().anyMatch(i -> typeKey(i).equals(t) && norm(i.getTitle()).equals(norm(title)) && i.getYear() == fy);
                if (dup) {
                    int c = JOptionPane.showConfirmDialog(dlg, "Υπάρχει ήδη καταχώρηση «" + title + "»" + (year > 0 ? " (" + year + ")" : "")
                            + ". Να προστεθεί ξανά;", "Πιθανό διπλότυπο", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                    if (c != JOptionPane.YES_OPTION) return;
                }
                String e1 = ex1F.getText().trim(), e2 = ex2F.getText().trim();
                if (t.equals("series")) e1 = String.valueOf(parseIntOrZero(e1));
                if (t.equals("book"))   e2 = String.valueOf(num2);
                item = MediaItemFactory.create(t, title, year, genreF.getText().trim(), e1, e2);
                if (item == null) return;
            }
            pushUndo();
            item.setTitle(title); item.setYear(year); item.setGenre(genreF.getText().trim());
            String d1 = d1F.getText().trim(), d2 = d2F.getText().trim();
            if (item instanceof Movie m) { m.setDirector(ex1F.getText()); m.setActors(ex2F.getText()); m.setWatchDate(d1); }
            else if (item instanceof Series sr) {
                sr.setSeasons(parseIntOrZero(ex1F.getText())); sr.setActors(ex2F.getText());
                sr.setStartDate(d1); sr.setEndDate(d2); sr.setCurrentSeason(p1); sr.setCurrentEpisode(p2);
            } else if (item instanceof Book b) {
                b.setAuthor(ex1F.getText()); b.setPages(num2); b.setPublisher(pubF.getText());
                b.setStartDate(d1); b.setEndDate(d2); b.setCurrentPage(p1);
            } else if (item instanceof VideoGame g) {
                g.setDeveloper(ex1F.getText()); g.setPlatform(ex2F.getText());
                g.setStartDate(d1); g.setEndDate(d2);
                g.setHasPlatinum(platCheck.isSelected()); g.setPlatinumDate(platCheck.isSelected() ? platDateF.getText().trim() : "");
                g.setProgressPercent(p1);
            }
            item.setRating(rating.getRating());
            item.setImagePath(imageStore.persist(img[0]));
            item.setNotes(notesA.getText().trim());
            item.setStatusKey(statusKeyFromLabel((String) statusBox.getSelectedItem()));
            item.setFavorite(favCheck.isSelected());
            item.setTags(parseTags(tagsF.getText()));
            applyAutoComplete(item);
            if (isNew) {
                item.setAdded(System.currentTimeMillis());
                collection.add(item);
                lastNewType = t; savePrefs();
                selection.clear(); selection.add(item);
            }
            refreshList();
            showToast("«" + title + "» " + (isNew ? "προστέθηκε" : "ενημερώθηκε"), true);
            dlg.dispose();
        });

        JScrollPane sp = new JScrollPane(root, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.getViewport().setBackground(surface());
        sp.getVerticalScrollBar().setUnitIncrement(32);
        JPanel content = new JPanel(new BorderLayout()); content.setBackground(surface());
        content.add(sp, BorderLayout.CENTER); content.add(btnRow, BorderLayout.SOUTH);
        dlg.setContentPane(content);
        dlg.getRootPane().setDefaultButton(saveBtn);
        bindEscape(dlg);
        dlg.getRootPane().registerKeyboardAction(e -> saveBtn.doClick(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dlg.setSize(600, Math.min(800, Toolkit.getDefaultToolkit().getScreenSize().height - 80));
        dlg.setMinimumSize(new Dimension(520, 480));
        dlg.setLocationRelativeTo(this);
        SwingUtilities.invokeLater(titleF::requestFocusInWindow);
        dlg.setVisible(true);
    }

    private static int parseIntOrZero(String s) {
        s = s == null ? "" : s.trim();
        return s.isEmpty() ? 0 : Integer.parseInt(s);
    }
    // Επιστρεφει την πρωτη μη-κενη ημερομηνια που δεν ειναι της μορφης dd/MM/yyyy (ή null αν ολες ειναι σωστες)
    private static String firstBadDate(String... dates) {
        for (String d : dates) {
            String t = d == null ? "" : d.trim();
            if (t.isEmpty()) continue;
            try { LocalDate.parse(t, DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)); }
            catch (Exception ex) { return t; }
        }
        return null;
    }

    // Ετικετα πανω απο ενα component (label στη θεση 0 -> μπορει να αλλαξει κειμενο αργοτερα)
    private JPanel labeled(String label, JComponent comp) {
        JPanel p = new JPanel(new BorderLayout(0,4)); p.setOpaque(false); p.setAlignmentX(LEFT_ALIGNMENT);
        p.add(formLabel(label), BorderLayout.NORTH); p.add(comp, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        return p;
    }

    private void bindEscape(JDialog dlg) {
        dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dlg.getRootPane().registerKeyboardAction(e -> dlg.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        // Μολις κλεισει, το focus γυρναει στη λιστα ωστε να δουλευουν αμεσως οι συντομευσεις
        dlg.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) {
                SwingUtilities.invokeLater(() -> {
                    if (dlg.getOwner() == Main.this && !isFocused()) { toFront(); requestFocus(); }
                    if (listPanel != null && !(getFocusOwner() instanceof javax.swing.text.JTextComponent)) listPanel.requestFocusInWindow();
                });
            }
        });
    }

    // ── Drag & drop εικονας ───────────────────────────────────────────────────
    // Δεχεται αρχεια εικονας απο τον Explorer, ή εικονα που συρεται απο browser (URL).
    private void installImageDrop(JComponent target, java.util.function.Consumer<String> onImage) {
        target.setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) {
                return s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)
                        || s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.stringFlavor);
            }
            @Override public boolean importData(TransferSupport s) {
                try {
                    if (s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) {
                        @SuppressWarnings("unchecked")
                        List<File> files = (List<File>) s.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor);
                        for (File f : files) if (isImageFile(f.getName())) { onImage.accept(f.getAbsolutePath()); return true; }
                        showToast("Το αρχείο δεν είναι εικόνα (jpg, png, gif, bmp)", false);
                        return false;
                    }
                    String text = ((String) s.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor)).trim();
                    if (text.startsWith("http")) {
                        String url = text.split("\\s+")[0];
                        new SwingWorker<File, Void>() {
                            @Override protected File doInBackground() throws Exception { return MetadataLookup.downloadCover(url); }
                            @Override protected void done() {
                                try { File f = get(); if (f != null) onImage.accept(f.getAbsolutePath()); else showToast("Δεν κατέβηκε η εικόνα", false); }
                                catch (Exception ex) { showToast("Δεν κατέβηκε η εικόνα", false); }
                            }
                        }.execute();
                        return true;
                    }
                    File f = new File(text.replace("file://", ""));
                    if (f.exists() && isImageFile(f.getName())) { onImage.accept(f.getAbsolutePath()); return true; }
                } catch (Exception ex) {
                    showToast("Δεν ήταν δυνατή η μεταφορά της εικόνας", false);
                }
                return false;
            }
        });
    }
    private static boolean isImageFile(String name) {
        String n = name.toLowerCase();
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".gif") || n.endsWith(".bmp");
    }

    // ── Αναζητηση online: αναζητηση -> επιλογη αποτελεσματος -> λεπτομερειες + εξωφυλλο ──
    private void runLookup(JDialog owner, JButton btn, String type, String query,
                           java.util.function.Consumer<MetadataLookup.Result> onResult,
                           java.util.function.Consumer<String> onCover) {
        MetadataLookup.Keys keys = new MetadataLookup.Keys(tmdbKey, rawgKey, tmdbLang);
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
                if (results.isEmpty()) { reset.run(); showToast("Δεν βρέθηκαν αποτελέσματα για «" + query + "»", false); return; }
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
                            showToast("Τα στοιχεία συμπληρώθηκαν από " + chosen.source + " — έλεγξέ τα πριν την αποθήκευση", true);
                        } catch (Exception ex) {
                            onResult.accept(chosen);   // τουλαχιστον τα βασικα της αναζητησης
                            showToast("Συμπληρώθηκαν μόνο τα βασικά στοιχεία", false);
                        }
                    }
                }.execute();
            }
        }.execute();
    }

    private MetadataLookup.Result chooseLookupResult(JDialog owner, List<MetadataLookup.Result> results) {
        JDialog d = new JDialog(owner, "Διάλεξε αποτέλεσμα", true);
        DefaultListModel<MetadataLookup.Result> model = new DefaultListModel<>();
        results.forEach(model::addElement);
        JList<MetadataLookup.Result> list = new JList<>(model);
        list.setSelectedIndex(0);
        list.setBackground(surface()); list.setFixedCellHeight(-1);
        list.setCellRenderer((l, v, idx, sel, foc) -> {
            JLabel lab = new JLabel("<html><b>" + htmlEsc(v.title) + "</b>" + (v.year > 0 ? " &nbsp;<span style='color:" + hex(sel ? Color.WHITE : txtMuted()) + "'>" + v.year + "</span>" : "")
                    + (v.person.isEmpty() && v.platform.isEmpty() ? "" : "<br><span style='font-size:90%'>" + htmlEsc(v.person.isEmpty() ? v.platform : v.person) + "</span>")
                    + "</html>");
            lab.setFont(FONT_BODY); lab.setOpaque(true);
            lab.setBorder(new EmptyBorder(7,12,7,12));
            lab.setBackground(sel ? accent() : surface()); lab.setForeground(sel ? Color.WHITE : txt());
            return lab;
        });
        final MetadataLookup.Result[] pick = { null };
        Runnable choose = () -> { pick[0] = list.getSelectedValue(); d.dispose(); };
        list.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) choose.run(); } });
        list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "choose");
        list.getActionMap().put("choose", new AbstractAction() { public void actionPerformed(ActionEvent e) { choose.run(); } });
        JScrollPane sp = new JScrollPane(list); sp.setBorder(new LineBorder(border(), 1));
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8)); south.setBackground(surface());
        JButton cancel = smallBtn("Ακύρωση"); cancel.addActionListener(e -> d.dispose());
        JButton ok = primaryBtn("Επιλογή"); ok.addActionListener(e -> choose.run());
        south.add(cancel); south.add(ok);
        JPanel c = new JPanel(new BorderLayout()); c.setBackground(surface()); c.setBorder(new EmptyBorder(10,10,0,10));
        JLabel info = new JLabel("Βρέθηκαν " + results.size() + " αποτελέσματα — διπλό κλικ ή Enter για επιλογή");
        info.setFont(FONT_SMALL); info.setForeground(txtMuted()); info.setBorder(new EmptyBorder(0,2,8,0));
        c.add(info, BorderLayout.NORTH); c.add(sp, BorderLayout.CENTER); c.add(south, BorderLayout.SOUTH);
        d.setContentPane(c); bindEscape(d);
        d.setSize(460, 420); d.setLocationRelativeTo(owner);
        d.setVisible(true);
        return pick[0];
    }

    private JPanel dialogRow(String label, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(0,4)); p.setOpaque(false); p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        p.add(formLabel(label), BorderLayout.NORTH); p.add(field, BorderLayout.CENTER);
        return p;
    }
    private JPanel dialogDateRow(String label, JTextField field) {
        JPanel p = new JPanel(new BorderLayout(0,4)); p.setOpaque(false); p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        p.add(formLabel(label), BorderLayout.NORTH);
        p.add(dateWithPicker(field), BorderLayout.CENTER);
        return p;
    }
    private JTextField dialogField(String val) {
        JTextField f = new JTextField(val); f.setFont(FONT_BODY);
        f.setBackground(surface2()); f.setForeground(txt()); f.setCaretColor(txt());
        f.setBorder(new CompoundBorder(new LineBorder(border(),1,true), new EmptyBorder(5,8,5,8)));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE,34)); f.setAlignmentX(LEFT_ALIGNMENT); return f;
    }

    // ── Επιλογη (πολλαπλη) ────────────────────────────────────────────────────
    // Ctrl+κλικ: προσθηκη/αφαιρεση απο την επιλογη · Shift+κλικ: ευρος · απλο κλικ: προβολη.
    private final Set<MediaItem> selection = Collections.newSetFromMap(new IdentityHashMap<>());
    private List<MediaItem> visibleItems = new ArrayList<>();
    private MediaItem selectionAnchor;
    private JPanel bulkBar;

    private boolean matchesQuery(MediaItem i, String query) {
        if (query == null || query.isBlank()) return true;
        String q = norm(query);
        boolean baseMatch = norm(i.getTitle()).contains(q)
                || norm(i.getGenre()).contains(q)
                || norm(i.getNotes()).contains(q)
                || i.getTags().stream().anyMatch(t -> norm(t).contains(q));
        if (i instanceof Movie m) return baseMatch || norm(m.getDirector()).contains(q) || norm(m.getActors()).contains(q);
        if (i instanceof Series s) return baseMatch || norm(s.getActors()).contains(q);
        if (i instanceof Book b) return baseMatch || norm(b.getAuthor()).contains(q) || norm(b.getPublisher()).contains(q);
        if (i instanceof VideoGame g) return baseMatch || norm(g.getDeveloper()).contains(q) || norm(g.getPlatform()).contains(q);
        return baseMatch;
    }

    private void refreshList() {
        List<MediaItem> filtered = collection.stream()
                .filter(i -> matchesType(i, filterType))
                .filter(i -> !filterFavorite || i.isFavorite())
                .filter(i -> i.getRating() >= filterMinRating)
                .filter(i -> matchesStatus(i, filterStatus))
                .filter(i -> filterPerson.isEmpty() || roleOf(i, filterPerson) != null)
                .filter(i -> matchesQuery(i, searchQuery))
                .sorted(filterStatus.equals("next")
                        // «Επομενα»: πρωτα οσα ειναι σε εξελιξη, μετα τα εκκρεμη
                        ? Comparator.comparing((MediaItem i) -> !"in_progress".equals(i.getStatusKey())).thenComparing(comparator())
                        : comparator())
                .collect(Collectors.toList());
        visibleItems = filtered;
        selection.retainAll(identitySet(collection));   // π.χ. μετα απο αναιρεση τα αντικειμενα ειναι νεα

        listPanel.removeAll();
        if (gridView) listPanel.setLayout(new WrapLayout(FlowLayout.LEFT, 12, 12));
        else listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
        listPanel.setBorder(gridView ? new EmptyBorder(0,6,10,6) : new EmptyBorder(4,16,16,16));
        if (filtered.isEmpty()) {
            JPanel empty = new JPanel(new BorderLayout()); empty.setOpaque(false); empty.setBorder(new EmptyBorder(64,0,0,0));
            JPanel inner = new JPanel(); inner.setOpaque(false); inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
            JLabel icon = new JLabel(new GlyphIcon(GlyphIcon.Kind.NOTE, txtMuted(), 36, 36));
            icon.setAlignmentX(Component.CENTER_ALIGNMENT);
            JLabel lbl = new JLabel(collection.isEmpty() ? "Δεν έχεις προσθέσει κάτι ακόμα" : "Δεν βρέθηκαν αποτελέσματα");
            lbl.setFont(FONT_BODY); lbl.setForeground(txtMuted()); lbl.setAlignmentX(Component.CENTER_ALIGNMENT);
            JLabel sub = new JLabel(collection.isEmpty() ? "Πάτα «+ Νέα καταχώρηση» (Ctrl+N) ή κάνε εισαγωγή από Letterboxd / Goodreads από το μενού ⋯"
                    : "Δοκίμασε διαφορετικά φίλτρα ή αναζήτηση");
            sub.setFont(FONT_SMALL); sub.setForeground(txtMuted()); sub.setAlignmentX(Component.CENTER_ALIGNMENT);
            inner.add(icon); inner.add(Box.createRigidArea(new Dimension(0,10)));
            inner.add(lbl); inner.add(Box.createRigidArea(new Dimension(0,4))); inner.add(sub);
            empty.add(inner, BorderLayout.CENTER);
            if (gridView) { empty.setPreferredSize(new Dimension(Math.max(400, listPanel.getWidth() - 40), 220)); }
            listPanel.add(empty);
        } else if (gridView) {
            for (MediaItem item : filtered) listPanel.add(makeTile(item));
        } else {
            for (MediaItem item : filtered) { listPanel.add(makeCard(item)); listPanel.add(vgap(10)); }
        }
        countLabel.setText(filtered.size() + (filtered.size() == 1 ? " αποτέλεσμα" : " αποτελέσματα"));
        updatePersonBar();
        updateBulkBar();
        refreshNav();
        listPanel.revalidate(); listPanel.repaint();
        if (tabs != null && statsPanel != null && tabs.getSelectedIndex()==1) refreshStats();
    }

    private void setGridView(boolean grid) {
        if (gridView == grid) return;
        gridView = grid; savePrefs();
        refreshTheme();   // ξαναχτιζει και τα κουμπια εναλλαγης με το σωστο χρωμα
    }

    // Κοινη διαχειριση κλικ σε καρτα/πλακιδιο
    private void handleItemClick(MouseEvent e, MediaItem item) {
        listPanel.requestFocusInWindow();
        if (SwingUtilities.isRightMouseButton(e)) {
            if (!selection.contains(item)) { selection.clear(); selection.add(item); selectionAnchor = item; refreshList(); }
            showItemMenu(e.getComponent(), e.getX(), e.getY());
            return;
        }
        boolean ctrl = (e.getModifiersEx() & (InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK)) != 0;
        boolean shift = (e.getModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
        if (shift && selectionAnchor != null && visibleItems.contains(selectionAnchor)) {
            int a = visibleItems.indexOf(selectionAnchor), b = visibleItems.indexOf(item);
            if (!ctrl) selection.clear();
            for (int k = Math.min(a, b); k <= Math.max(a, b); k++) selection.add(visibleItems.get(k));
            refreshList();
        } else if (ctrl) {
            if (!selection.remove(item)) selection.add(item);
            selectionAnchor = item;
            refreshList();
        } else {
            selection.clear(); selection.add(item); selectionAnchor = item;
            refreshList();
            SwingUtilities.invokeLater(() -> openViewDialog(item));   // πρωτα να ζωγραφιστει η λιστα
        }
    }

    // Δεξι κλικ πανω σε καρτα: γρηγορες ενεργειες για την επιλογη
    private void showItemMenu(Component c, int x, int y) {
        List<MediaItem> sel = selectedInOrder();
        if (sel.isEmpty()) return;
        JPopupMenu m = new JPopupMenu();
        if (sel.size() == 1) {
            m.add(menuItem("Προβολή", "Enter", () -> openViewDialog(sel.get(0))));
            m.add(menuItem("Επεξεργασία…", "Ctrl+Enter", () -> openItemDialog(sel.get(0))));
            m.addSeparator();
        }
        JMenu st = new JMenu("Κατάσταση"); st.setFont(FONT_BODY);
        for (int k = 0; k < STATUS_KEYS.length; k++) {
            final String key = STATUS_KEYS[k];
            st.add(menuItem(STATUS_LABELS[k], null, () -> bulkSetStatus(key)));
        }
        m.add(st);
        m.add(menuItem("Εναλλαγή αγαπημένου", null, this::bulkToggleFavorite));
        m.add(menuItem("Προσθήκη ετικέτας…", null, this::bulkAddTag));
        m.addSeparator();
        m.add(menuItem(sel.size() == 1 ? "Διαγραφή" : "Διαγραφή " + sel.size() + " καταχωρήσεων", "Delete", () -> deleteItems(sel)));
        m.show(c, x, y);
    }

    private static Set<MediaItem> identitySet(Collection<MediaItem> items) {
        Set<MediaItem> s = Collections.newSetFromMap(new IdentityHashMap<>());
        s.addAll(items);
        return s;
    }

    private List<MediaItem> selectedInOrder() {
        List<MediaItem> out = new ArrayList<>();
        for (MediaItem i : visibleItems) if (selection.contains(i)) out.add(i);
        return out;
    }

    private void updateBulkBar() {
        if (bulkBar == null) return;
        bulkBar.removeAll();
        int n = selection.size();
        if (n < 2) { bulkBar.setVisible(false); bulkBar.revalidate(); return; }
        JLabel lbl = new JLabel(n + " επιλεγμένα");
        lbl.setFont(FONT_CARD); lbl.setForeground(txt());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); btns.setOpaque(false);
        JButton status = smallBtn("Κατάσταση ▾"); status.setFont(FONT_SYM);
        status.addActionListener(e -> {
            JPopupMenu m = new JPopupMenu();
            for (int k = 0; k < STATUS_KEYS.length; k++) {
                final String key = STATUS_KEYS[k];
                m.add(menuItem(STATUS_LABELS[k], null, () -> bulkSetStatus(key)));
            }
            m.show(status, 0, status.getHeight());
        });
        JButton fav = smallBtn("♥ Αγαπημένο"); fav.setFont(FONT_SYM);
        fav.addActionListener(e -> bulkToggleFavorite());
        JButton tag = smallBtn("+ Ετικέτα"); tag.addActionListener(e -> bulkAddTag());
        JButton del = smallBtn("Διαγραφή"); del.setForeground(danger());
        del.addActionListener(e -> deleteItems(selectedInOrder()));
        JButton all = smallBtn("Όλα (" + visibleItems.size() + ")"); all.setToolTipText("Επιλογή όλων (Ctrl+A)");
        all.addActionListener(e -> { selection.addAll(visibleItems); refreshList(); });
        JButton clear = iconBtn(null, "Καθαρισμός επιλογής (Esc)"); clear.setText("✕"); clear.setFont(FONT_SYM);
        clear.addActionListener(e -> { selection.clear(); refreshList(); });
        btns.add(status); btns.add(fav); btns.add(tag); btns.add(del); btns.add(all); btns.add(clear);
        bulkBar.add(lbl, BorderLayout.WEST); bulkBar.add(btns, BorderLayout.EAST);
        bulkBar.setVisible(true);
        bulkBar.revalidate(); bulkBar.repaint();
    }

    private void bulkSetStatus(String key) {
        List<MediaItem> sel = selectedInOrder(); if (sel.isEmpty()) return;
        pushUndo();
        for (MediaItem i : sel) i.setStatusKey(key);
        refreshList();
        showToast(sel.size() == 1 ? "Η κατάσταση άλλαξε" : "Άλλαξε η κατάσταση σε " + sel.size() + " καταχωρήσεις", true);
    }
    private void bulkToggleFavorite() {
        List<MediaItem> sel = selectedInOrder(); if (sel.isEmpty()) return;
        boolean makeFav = sel.stream().anyMatch(i -> !i.isFavorite());   // αν εστω ενα δεν ειναι, γινονται ολα
        pushUndo();
        for (MediaItem i : sel) i.setFavorite(makeFav);
        refreshList();
        showToast(makeFav ? "Προστέθηκαν στα αγαπημένα" : "Αφαιρέθηκαν από τα αγαπημένα", true);
    }
    private void bulkAddTag() {
        List<MediaItem> sel = selectedInOrder(); if (sel.isEmpty()) return;
        String t = JOptionPane.showInputDialog(this, "Ετικέτα για " + (sel.size() == 1 ? "την καταχώρηση" : "τις " + sel.size() + " καταχωρήσεις") + ":",
                "Προσθήκη ετικέτας", JOptionPane.PLAIN_MESSAGE);
        if (t == null || parseTags(t).isEmpty()) return;
        pushUndo();
        for (MediaItem i : sel) for (String tag : parseTags(t)) i.addTag(tag);
        refreshList();
        showToast("Η ετικέτα προστέθηκε", true);
    }
    private void deleteItems(List<MediaItem> items) {
        if (items.isEmpty()) return;
        pushUndo();
        collection.removeAll(identitySet(items));
        selection.clear();
        refreshList();
        showToast((items.size() == 1 ? "Διαγράφηκε «" + items.get(0).getTitle() + "»" : "Διαγράφηκαν " + items.size() + " καταχωρήσεις")
                + " — Ctrl+Z για αναίρεση", true);
    }

    private Comparator<MediaItem> comparator() {
        int idx = sortBox==null ? 0 : sortBox.getSelectedIndex();
        return switch(idx) {
            case 1  -> Comparator.comparing((MediaItem i)->i.getTitle().toLowerCase()).reversed();
            case 2  -> Comparator.comparingInt((MediaItem i)->i.getRating()).reversed()
                    .thenComparing(i->i.getTitle().toLowerCase());
            case 3  -> Comparator.comparingInt((MediaItem i)->i.getRating())
                    .thenComparing(i->i.getTitle().toLowerCase());
            case 4  -> Comparator.comparingInt((MediaItem i)->i.getYear()).reversed()
                    .thenComparing(i->i.getTitle().toLowerCase());
            case 5  -> Comparator.comparingInt((MediaItem i)->i.getYear())
                    .thenComparing(i->i.getTitle().toLowerCase());
            case 6  -> Comparator.comparingLong((MediaItem i)->i.getAdded()).reversed()
                    .thenComparing(i->i.getTitle().toLowerCase());
            case 7  -> Comparator.comparing((MediaItem i)->!i.isFavorite())   // αγαπημενα πρωτα
                    .thenComparing(i->i.getTitle().toLowerCase());
            default -> Comparator.comparing(i->i.getTitle().toLowerCase());
        };
    }

    // Χτιζει τη γραμμη λεπτομερειων της καρτας (Σκηνοθετης/Ηθοποιοι/Συγγραφεας/Developer κλπ),
    // με τα ονοματα ατομων ως clickable links (βλ. personLink / searchForPerson).
    private JPanel buildDetailRow(MediaItem item) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0)); row.setOpaque(false);
        if (item instanceof Movie m) {
            addFieldLabel(row, "Σκηνοθέτης:");
            addPersonNames(row, m.getDirector());
            addSep(row);
            addFieldLabel(row, "Ηθοποιοί:");
            addPersonNames(row, m.getActors());
        } else if (item instanceof Series s) {
            addFieldLabel(row, "Σεζόν: " + s.getSeasons());
            addSep(row);
            addFieldLabel(row, "Ηθοποιοί:");
            addPersonNames(row, s.getActors());
        } else if (item instanceof Book b) {
            addFieldLabel(row, "Συγγραφέας:");
            addPersonNames(row, b.getAuthor());
            addSep(row);
            addFieldLabel(row, "Σελίδες: " + b.getPages());
        } else if (item instanceof VideoGame g) {
            addFieldLabel(row, "Developer:");
            addPersonNames(row, g.getDeveloper());
            addSep(row);
            addFieldLabel(row, "Platform: " + g.getPlatform());
            if (g.hasPlatinum()) {
                addSep(row);
                addFieldLabel(row, "🏆 Platinum: Ναι (" + g.getPlatinumDate() + ")");
            }
        }
        return row;
    }
    private void addFieldLabel(JPanel row, String text) {
        JLabel l = new JLabel(text); l.setFont(FONT_SMALL); l.setForeground(txtMuted()); row.add(l);
    }
    private void addSep(JPanel row) {
        JLabel l = new JLabel("  |  "); l.setFont(FONT_SMALL); l.setForeground(txtMuted()); row.add(l);
    }
    // Στην καρτα δειχνουμε εως 3 ονοματα (+N), ωστε μια μεγαλη λιστα ηθοποιων να μην «κοβεται» αορατα.
    private void addPersonNames(JPanel row, String csv) {
        List<String> names = splitNames(csv);
        int max = 3;
        for (int i = 0; i < names.size() && i < max; i++) {
            row.add(personLink(names.get(i), null, FONT_SMALL));
            if (i < Math.min(names.size(), max) - 1) {
                JLabel comma = new JLabel(", "); comma.setFont(FONT_SMALL); comma.setForeground(txtMuted()); row.add(comma);
            }
        }
        if (names.size() > max) {
            JLabel more = new JLabel(" +" + (names.size() - max)); more.setFont(FONT_SMALL); more.setForeground(txtMuted());
            more.setToolTipText(String.join(", ", names.subList(max, names.size())));
            row.add(more);
        }
    }

    private JPanel makeCard(MediaItem item) {
        Color col   = typeCol(item); Color colBg = typeBg(item); String tStr = typeLabel(item);
        boolean selected = selection.contains(item);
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

        HoverCard card = new HoverCard(selected); card.setAlignmentX(LEFT_ALIGNMENT); card.setLayout(new BorderLayout(12,0));
        card.setBorder(new CompoundBorder(new LineBorder(selected ? accent() : border(), selected ? 2 : 1, true),
                new EmptyBorder(selected ? 13 : 14, selected ? 15 : 16, selected ? 13 : 14, selected ? 15 : 16)));
        boolean hasMeta = !dateInfo.isEmpty() || !item.getStatusKey().isEmpty() || showProgress;
        boolean hasTags = item.getTags() != null && !item.getTags().isEmpty();
        int cardH = 88 + (hasMeta?20:0) + (hasTags?18:0);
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

        ImageIcon thumb = imageStore.loadThumb(item.getImagePath(), 42, 56);
        JLabel icLbl;
        if (thumb != null) {
            icLbl = new JLabel(thumb);
            icLbl.setPreferredSize(new Dimension(46, 60));
            icLbl.setBorder(new EmptyBorder(0,4,0,8));
        } else {
            icLbl = new JLabel(tStr.substring(0,1), SwingConstants.CENTER);
            icLbl.setFont(new Font(Fonts.UI,Font.BOLD,13)); icLbl.setForeground(col);
            icLbl.setOpaque(true); icLbl.setBackground(colBg);
            icLbl.setPreferredSize(new Dimension(36,36)); icLbl.setBorder(new EmptyBorder(0,4,0,8));
        }
        card.add(icLbl, BorderLayout.LINE_START);

        JPanel info = new JPanel(); info.setOpaque(false); info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        // Γραμμη 1: μονο ο τιτλος «μαζευει» (με …) οταν δεν χωρανε ολα — τα υπολοιπα κρατουν το μεγεθος τους
        JPanel row1 = new JPanel(); row1.setOpaque(false); row1.setLayout(new BoxLayout(row1, BoxLayout.X_AXIS));
        row1.setAlignmentX(LEFT_ALIGNMENT);
        JLabel badge=new JLabel(tStr); badge.setFont(FONT_LABEL); badge.setForeground(col); badge.setBackground(colBg); badge.setOpaque(true); badge.setBorder(new EmptyBorder(2,6,2,6));
        JLabel tl=new JLabel(item.getTitle()); tl.setFont(FONT_CARD); tl.setForeground(txt());
        tl.setMinimumSize(new Dimension(40, tl.getPreferredSize().height));
        tl.setToolTipText(item.getTitle());
        String yg = (item.getYear() > 0 ? "  ·  " + item.getYear() : "") + (item.getGenre().isEmpty() ? "" : "  ·  " + item.getGenre());
        JLabel yl=new JLabel(yg); yl.setFont(FONT_BODY); yl.setForeground(txtMuted());
        fixSize(badge); fixSize(yl);
        row1.add(badge); row1.add(Box.createHorizontalStrut(8)); row1.add(tl); row1.add(yl);
        if (item.isFavorite()) {
            JLabel heart = new JLabel(new GlyphIcon(GlyphIcon.Kind.HEART, new Color(229,73,109), 14, 14));
            heart.setToolTipText("Αγαπημένο"); heart.setBorder(new EmptyBorder(0,6,0,0)); fixSize(heart); row1.add(heart);
        }
        row1.add(Box.createHorizontalGlue());
        row1.setMaximumSize(new Dimension(Integer.MAX_VALUE, row1.getPreferredSize().height + 2));
        info.add(row1);

        JPanel detail = buildDetailRow(item);   // Σκηνοθετης/Ηθοποιοι/Συγγραφεας/Developer -- ονοματα clickable
        detail.setAlignmentX(LEFT_ALIGNMENT);
        info.add(detail);

        if (hasMeta) {
            JPanel row3=new JPanel(new FlowLayout(FlowLayout.LEFT,6,1)); row3.setOpaque(false); row3.setAlignmentX(LEFT_ALIGNMENT);
            if (!item.getStatusKey().isEmpty()) {
                JLabel pill = new JLabel(statusLabel(item.getStatusKey()));
                pill.setFont(FONT_LABEL); pill.setOpaque(true);
                pill.setForeground(Color.WHITE); pill.setBackground(statusColor(item.getStatusKey()));
                pill.setBorder(new EmptyBorder(2,8,2,8));
                row3.add(pill);
            }
            if (showProgress) {
                ProgressBar pb = new ProgressBar(progress, col); pb.setPreferredSize(new Dimension(90, 6));
                row3.add(pb);
                JLabel pl = new JLabel(item.getProgressLabel()); pl.setFont(FONT_SMALL); pl.setForeground(txtMuted()); row3.add(pl);
            }
            if (!dateInfo.isEmpty()) {
                JLabel dtl=new JLabel(dateInfo, new GlyphIcon(GlyphIcon.Kind.CALENDAR, col, 13, 13), SwingConstants.LEFT);
                dtl.setFont(FONT_SMALL); dtl.setForeground(col); dtl.setIconTextGap(4); row3.add(dtl);
            }
            info.add(row3);
        }

        JPanel row4=new JPanel(new FlowLayout(FlowLayout.LEFT,2,1)); row4.setOpaque(false); row4.setAlignmentX(LEFT_ALIGNMENT);
        for (int s=1;s<=5;s++) {
            JLabel star=new JLabel(s<=item.getRating()?"★":"☆");
            star.setFont(FONT_SYM); star.setForeground(s<=item.getRating()?starOn():starOff()); row4.add(star);
        }
        if (item.getNotes() != null && !item.getNotes().isEmpty()) {
            JLabel noteLbl = new JLabel(new GlyphIcon(GlyphIcon.Kind.NOTE, accent(), 15, 15));
            noteLbl.setBorder(new EmptyBorder(0,8,0,0));
            noteLbl.setToolTipText(notesTooltip(item.getNotes()));
            row4.add(noteLbl);
        }
        info.add(row4);

        if (hasTags) {
            JPanel row5=new JPanel(new FlowLayout(FlowLayout.LEFT,4,1)); row5.setOpaque(false); row5.setAlignmentX(LEFT_ALIGNMENT);
            int shown=0;
            for (String tag : item.getTags()) {
                if (shown++ >= 4) { JLabel more=new JLabel("…"); more.setFont(FONT_SMALL); more.setForeground(txtMuted()); row5.add(more); break; }
                JLabel chip=new JLabel("#"+tag);
                chip.setFont(FONT_SMALL); chip.setForeground(accent());
                chip.setOpaque(true); chip.setBackground(surface2());
                chip.setBorder(new EmptyBorder(1,6,1,6));
                row5.add(chip);
            }
            info.add(row5);
        }
        card.add(info, BorderLayout.CENTER);

        JPanel btnCol = new JPanel(); btnCol.setOpaque(false); btnCol.setLayout(new BoxLayout(btnCol, BoxLayout.Y_AXIS));
        JButton editBtn = new JButton(new GlyphIcon(GlyphIcon.Kind.PENCIL, editCol(), 16, 16));
        editBtn.setBackground(editBg()); editBtn.setToolTipText("Επεξεργασία");
        editBtn.setBorderPainted(false); editBtn.setFocusPainted(false); editBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        editBtn.setPreferredSize(new Dimension(34,28)); editBtn.setMaximumSize(new Dimension(34,28));
        editBtn.addActionListener(e -> openItemDialog(item));

        JButton delBtn = new JButton(new GlyphIcon(GlyphIcon.Kind.TRASH, danger(), 16, 16));
        delBtn.setBackground(surface()); delBtn.setToolTipText("Διαγραφή (Delete)");
        delBtn.setBorderPainted(false); delBtn.setFocusPainted(false); delBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        delBtn.setPreferredSize(new Dimension(34,28)); delBtn.setMaximumSize(new Dimension(34,28));
        delBtn.addMouseListener(new MouseAdapter(){
            public void mouseEntered(MouseEvent e){ delBtn.setBackground(dangerBg()); }
            public void mouseExited(MouseEvent e) { delBtn.setBackground(surface()); }
        });
        delBtn.addActionListener(e -> deleteItems(List.of(item)));
        btnCol.add(editBtn); btnCol.add(Box.createVerticalStrut(4)); btnCol.add(delBtn); card.add(btnCol, BorderLayout.EAST);

        // Κλικ: προβολη · Ctrl+κλικ / Shift+κλικ: επιλογη · δεξι κλικ: μενου
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.addMouseListener(new MouseAdapter(){
            @Override public void mouseClicked(MouseEvent e){ handleItemClick(e, item); }
        });
        return card;
    }

    private static void fixSize(JComponent c) {
        Dimension d = c.getPreferredSize();
        c.setMinimumSize(d); c.setMaximumSize(d);
    }

    // ── Πλακιδιο για την προβολη πλεγματος ────────────────────────────────────
    private static final int TILE_W = 150, COVER_H = 214;

    private JComponent makeTile(MediaItem item) {
        ImageIcon cover = imageStore.loadThumb(item.getImagePath(), TILE_W, COVER_H);
        Color col = typeCol(item), colBg = typeBg(item);
        boolean selected = selection.contains(item);
        double progress = item.getProgressFraction();
        boolean showProgress = progress >= 0 && !"completed".equals(item.getStatusKey());
        JComponent tile = new JComponent() {
            boolean hover;
            { addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
                public void mouseClicked(MouseEvent e) { handleItemClick(e, item); }
            }); }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int y0 = hover ? 0 : 2;   // ελαφρυ «σηκωμα» στο hover
                RoundRectangle2D shape = new RoundRectangle2D.Float(2, y0 + 2, TILE_W, COVER_H, 12, 12);
                // σκια
                g2.setColor(new Color(0, 0, 0, hover ? 40 : 22));
                g2.fill(new RoundRectangle2D.Float(3, y0 + 5, TILE_W, COVER_H, 12, 12));
                Shape oldClip = g2.getClip();
                g2.clip(shape);
                if (cover != null) {
                    g2.drawImage(cover.getImage(), 2, y0 + 2, null);
                } else {
                    g2.setPaint(new GradientPaint(0, y0, colBg, 0, y0 + COVER_H, mix(colBg, col, 0.35f)));
                    g2.fill(shape);
                    g2.setColor(col);
                    g2.setFont(new Font(Fonts.UI, Font.BOLD, 44));
                    String ini = initials(item.getTitle());
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(ini, 2 + (TILE_W - fm.stringWidth(ini)) / 2, y0 + 2 + COVER_H / 2 + fm.getAscent() / 3);
                    g2.setFont(FONT_LABEL);
                    String t = typeLabel(item).toUpperCase(Locale.of("el"));
                    t = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
                    fm = g2.getFontMetrics();
                    g2.drawString(t, 2 + (TILE_W - fm.stringWidth(t)) / 2, y0 + COVER_H - 18);
                }
                if (showProgress) {
                    g2.setColor(new Color(0, 0, 0, 110));
                    g2.fillRect(2, y0 + 2 + COVER_H - 6, TILE_W, 6);
                    g2.setColor(accent());
                    g2.fillRect(2, y0 + 2 + COVER_H - 6, (int) Math.round(TILE_W * progress), 6);
                }
                g2.setClip(oldClip);
                // Τυπος (χρωματιστη κουκιδα) + αγαπημενο πανω δεξια
                if (item.isFavorite()) {
                    g2.setColor(new Color(0, 0, 0, 90));
                    g2.fill(new Ellipse2D.Float(TILE_W - 26, y0 + 8, 22, 22));
                    new GlyphIcon(GlyphIcon.Kind.HEART, new Color(255, 92, 128), 14, 14).paintIcon(this, g2, TILE_W - 22, y0 + 12);
                }
                if (!item.getStatusKey().isEmpty()) {
                    g2.setColor(statusColor(item.getStatusKey()));
                    g2.fill(new Ellipse2D.Float(10, y0 + 10, 10, 10));
                    g2.setColor(Color.WHITE); g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(new Ellipse2D.Float(10, y0 + 10, 10, 10));
                }
                if (selected || hover) {
                    g2.setColor(selected ? accent() : border());
                    g2.setStroke(new BasicStroke(selected ? 3f : 1.5f));
                    g2.draw(shape);
                }
                // Τιτλος (εως 2 γραμμες) + ετος · αστερια
                g2.setFont(FONT_CARD); g2.setColor(txt());
                List<String> lines = wrapText(item.getTitle(), g2.getFontMetrics(), TILE_W - 4, 2);
                int ty = COVER_H + 22;
                for (String ln : lines) { g2.drawString(ln, 3, ty); ty += 16; }
                g2.setFont(FONT_SMALL); g2.setColor(txtMuted());
                String meta = item.getYear() > 0 ? String.valueOf(item.getYear()) : "";
                g2.drawString(meta, 3, ty + 1);
                if (item.getRating() > 0) {
                    g2.setFont(FONT_SYM); g2.setColor(starOn());
                    String st = "★".repeat(item.getRating());
                    g2.drawString(st, TILE_W - g2.getFontMetrics().stringWidth(st), ty + 1);
                }
                g2.dispose();
            }
        };
        tile.setPreferredSize(new Dimension(TILE_W + 6, COVER_H + 62));
        tile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        String tip = "<html><b>" + htmlEsc(item.getTitle()) + "</b>" + (item.getYear() > 0 ? " (" + item.getYear() + ")" : "")
                + "<br>" + htmlEsc(typeLabel(item)) + (item.getGenre().isEmpty() ? "" : " · " + htmlEsc(item.getGenre()))
                + (item.getStatusKey().isEmpty() ? "" : "<br>" + htmlEsc(statusLabel(item.getStatusKey())))
                + (item.getProgressLabel().isEmpty() ? "" : " · " + htmlEsc(item.getProgressLabel())) + "</html>";
        tile.setToolTipText(tip);
        return tile;
    }

    private static String initials(String title) {
        String[] w = title.trim().split("\\s+");
        if (w.length == 0 || w[0].isEmpty()) return "?";
        String a = w[0].substring(0, 1);
        String b = w.length > 1 && !w[1].isEmpty() && Character.isLetterOrDigit(w[1].charAt(0)) ? w[1].substring(0, 1) : "";
        return (a + b).toUpperCase();
    }

    // Σπαει κειμενο σε εως maxLines γραμμες, με «…» στο τελος αν δεν χωραει
    private static List<String> wrapText(String text, FontMetrics fm, int width, int maxLines) {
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

    // Λεπτη μπαρα προοδου (καρτες / προβολη)
    static class ProgressBar extends JComponent {
        private final double value; private final Color color;
        ProgressBar(double value, Color color) { this.value = value; this.color = color; setOpaque(false); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int h = Math.min(getHeight(), 6), y = (getHeight() - h) / 2;
            g2.setColor(surface2()); g2.fill(new RoundRectangle2D.Float(0, y, getWidth(), h, h, h));
            g2.setColor(color); g2.fill(new RoundRectangle2D.Float(0, y, (float) (getWidth() * value), h, h, h));
            g2.dispose();
        }
    }

    private void refreshStats() {
        statsPanel.removeAll();

        // Κεφαλιδα + κουμπι εξαγωγης αναφορας
        JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
        head.setAlignmentX(LEFT_ALIGNMENT); head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        JLabel htitle = new JLabel("Στατιστικά συλλογής");
        htitle.setFont(new Font(Fonts.UI,Font.BOLD,16)); htitle.setForeground(txt());
        JButton exportBtn = smallBtn("Εξαγωγή αναφοράς (HTML)");
        exportBtn.addActionListener(e -> exportReport());
        JPanel hr = new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0)); hr.setOpaque(false); hr.add(exportBtn);
        head.add(htitle, BorderLayout.WEST); head.add(hr, BorderLayout.EAST);
        statsPanel.add(head); statsPanel.add(vgap(16));

        long movies = collection.stream().filter(i->i instanceof Movie).count();
        long series = collection.stream().filter(i->i instanceof Series).count();
        long books  = collection.stream().filter(i->i instanceof Book).count();
        long games  = collection.stream().filter(i->i instanceof VideoGame).count();
        double avg  = collection.stream().mapToInt(i->i.getRating()).filter(r->r>0).average().orElse(0);
        long platinums = collection.stream().filter(i -> i instanceof VideoGame && ((VideoGame) i).hasPlatinum()).count();
        long favs   = collection.stream().filter(i->i.isFavorite()).count();
        long completed = collection.stream().filter(i->"completed".equals(i.getStatusKey())).count();
        long inProgress = collection.stream().filter(i->"in_progress".equals(i.getStatusKey())).count();
        int completedThisYear = (int) collection.stream()
                .filter(i->"completed".equals(i.getStatusKey()))
                .filter(i->endYearOf(i)==LocalDate.now().getYear()).count();

        String topGenre = "Κανένα";
        if (!collection.isEmpty()) {
            topGenre = collection.stream()
                    .collect(Collectors.groupingBy(MediaItem::getGenre, Collectors.counting()))
                    .entrySet().stream().max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey).orElse("Κανένα");
        }

        JPanel cards=new JPanel(new GridLayout(1,5,10,0));
        cards.setOpaque(false); cards.setAlignmentX(LEFT_ALIGNMENT); cards.setMaximumSize(new Dimension(Integer.MAX_VALUE,100));
        cards.add(statCard("Σύνολο",  String.valueOf(collection.size()), accent()));
        cards.add(statCard("Ταινίες", String.valueOf(movies),  movieCol()));
        cards.add(statCard("Σειρές",  String.valueOf(series),  seriesCol()));
        cards.add(statCard("Βιβλία",  String.valueOf(books),   bookCol()));
        cards.add(statCard("Games",   String.valueOf(games),   gameCol()));
        statsPanel.add(cards); statsPanel.add(vgap(12));

        JPanel cards2=new JPanel(new GridLayout(1,4,10,0));
        cards2.setOpaque(false); cards2.setAlignmentX(LEFT_ALIGNMENT); cards2.setMaximumSize(new Dimension(Integer.MAX_VALUE,100));
        cards2.add(statCard("Μ.Ο. βαθμ.", String.format("%.1f", avg), new Color(234,179,8)));
        cards2.add(statCard("Αγαπημένα", String.valueOf(favs), new Color(229,73,109)));
        cards2.add(statCard("Ολοκληρωμένα", String.valueOf(completed), statusColor("completed")));
        cards2.add(statCard("Σε εξέλιξη", String.valueOf(inProgress), statusColor("in_progress")));
        statsPanel.add(cards2); statsPanel.add(vgap(20));

        JPanel extraStats = new JPanel(new GridLayout(1, 3, 10, 0));
        extraStats.setOpaque(false); extraStats.setAlignmentX(LEFT_ALIGNMENT);
        extraStats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel genreLbl=new JLabel("Δημοφιλέστερο είδος: " + topGenre,
                new GlyphIcon(GlyphIcon.Kind.FLAME, new Color(234,88,12), 16,16), SwingConstants.LEFT);
        genreLbl.setFont(FONT_BODY); genreLbl.setForeground(accent()); genreLbl.setIconTextGap(6);
        JLabel platLbl=new JLabel("Platinum: " + platinums,
                new GlyphIcon(GlyphIcon.Kind.TROPHY, gameCol(), 16,16), SwingConstants.LEFT);
        platLbl.setFont(FONT_BODY); platLbl.setForeground(gameCol()); platLbl.setIconTextGap(6);
        JLabel cyLbl=new JLabel("Ολοκληρώθηκαν φέτος: " + completedThisYear,
                new GlyphIcon(GlyphIcon.Kind.CHECK, statusColor("completed"), 16,16), SwingConstants.LEFT);
        cyLbl.setFont(FONT_BODY); cyLbl.setForeground(statusColor("completed")); cyLbl.setIconTextGap(6);
        extraStats.add(genreLbl); extraStats.add(platLbl); extraStats.add(cyLbl);
        statsPanel.add(extraStats); statsPanel.add(vgap(20));

        // ── Ετησιος στοχος ──
        statsPanel.add(goalPanel(completedThisYear)); statsPanel.add(vgap(22));

        // ── Ολοκληρωμενα ανα μηνα (12 μηνες, στοιβαγμενα ανα τυπο) ──
        int[][] monthly = new int[12][4];
        YearMonth thisMonth = YearMonth.now();
        Map<LocalDate, List<String>> activity = new HashMap<>();
        for (MediaItem i : collection) {
            int t = i instanceof Movie ? 0 : i instanceof Series ? 1 : i instanceof Book ? 2 : 3;
            LocalDate done = completionDate(i);
            if (done != null && "completed".equals(i.getStatusKey())) {
                long diff = ChronoUnitMonths(YearMonth.from(done), thisMonth);
                if (diff >= 0 && diff < 12) monthly[(int) (11 - diff)][t]++;
            }
            if (done != null) activity.computeIfAbsent(done, d -> new ArrayList<>()).add("✓ " + i.getTitle() + " (ολοκλήρωση)");
            LocalDate start = parseDate(startDateOf(i));
            if (start != null && !start.equals(done)) activity.computeIfAbsent(start, d -> new ArrayList<>()).add("▶ " + i.getTitle() + " (έναρξη)");
            if (i instanceof VideoGame g && g.hasPlatinum()) {
                LocalDate pd = parseDate(g.getPlatinumDate());
                if (pd != null) activity.computeIfAbsent(pd, d -> new ArrayList<>()).add("🏆 " + i.getTitle() + " (Platinum)");
            }
        }
        statsPanel.add(statsHeading("Ολοκληρωμένα ανά μήνα")); statsPanel.add(vgap(4));
        statsPanel.add(typeLegend()); statsPanel.add(vgap(6));
        MonthlyChart mc = new MonthlyChart(monthly); mc.setAlignmentX(LEFT_ALIGNMENT);
        statsPanel.add(mc); statsPanel.add(vgap(22));

        statsPanel.add(statsHeading("Δραστηριότητα τελευταίου έτους")); statsPanel.add(vgap(2));
        JLabel actSub = new JLabel("Κάθε κουτάκι είναι μία μέρα — έναρξη ή ολοκλήρωση μιας καταχώρησης. Πέρνα το ποντίκι από πάνω για λεπτομέρειες.");
        actSub.setFont(FONT_SMALL); actSub.setForeground(txtMuted()); actSub.setAlignmentX(LEFT_ALIGNMENT);
        statsPanel.add(actSub); statsPanel.add(vgap(10));
        ActivityHeatmap hm = new ActivityHeatmap(activity); hm.setAlignmentX(LEFT_ALIGNMENT);
        statsPanel.add(hm); statsPanel.add(vgap(24));

        // Donut chart: οπτικη περιληψη της κατανομης ανα τυπο (με ζωντανο sweep-in animation)
        DonutChart donut = new DonutChart();
        donut.setCenterTextColor(txt());
        donut.setPreferredSize(new Dimension(150, 150));
        donut.setMaximumSize(new Dimension(150, 150));
        List<DonutChart.Slice> donutSlices = new ArrayList<>();
        if (movies > 0) donutSlices.add(new DonutChart.Slice("Ταινίες", movies, movieCol()));
        if (series > 0) donutSlices.add(new DonutChart.Slice("Σειρές", series, seriesCol()));
        if (books  > 0) donutSlices.add(new DonutChart.Slice("Βιβλία", books, bookCol()));
        if (games  > 0) donutSlices.add(new DonutChart.Slice("Games", games, gameCol()));
        donut.setData(donutSlices);

        JPanel donutLegend = new JPanel();
        donutLegend.setOpaque(false);
        donutLegend.setLayout(new BoxLayout(donutLegend, BoxLayout.Y_AXIS));
        for (DonutChart.Slice sl : donutSlices) {
            String hex = String.format("#%02x%02x%02x", sl.color.getRed(), sl.color.getGreen(), sl.color.getBlue());
            JLabel legLbl = new JLabel("<html><font color='" + hex + "'>&#9679;</font>&nbsp;&nbsp;" + sl.label + ": " + (int) sl.value + "</html>");
            legLbl.setFont(FONT_SMALL); legLbl.setForeground(txtMuted());
            legLbl.setAlignmentX(LEFT_ALIGNMENT);
            donutLegend.add(legLbl); donutLegend.add(Box.createRigidArea(new Dimension(0, 6)));
        }

        JPanel donutRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 24, 0));
        donutRow.setOpaque(false); donutRow.setAlignmentX(LEFT_ALIGNMENT);
        donutRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        donutRow.add(donut); donutRow.add(donutLegend);
        statsPanel.add(donutRow); statsPanel.add(vgap(20));

        // Κατανομη ανα τυπο
        JLabel ct=new JLabel("Κατανομή ανά τύπο");
        ct.setFont(new Font(Fonts.UI,Font.BOLD,14)); ct.setForeground(txt()); ct.setAlignmentX(LEFT_ALIGNMENT);
        statsPanel.add(ct); statsPanel.add(vgap(10));
        int total=Math.max(collection.size(),1);
        statsPanel.add(barRow("Ταινίες",(int)movies,total,movieCol())); statsPanel.add(vgap(6));
        statsPanel.add(barRow("Σειρές", (int)series,total,seriesCol())); statsPanel.add(vgap(6));
        statsPanel.add(barRow("Βιβλία", (int)books, total,bookCol()));   statsPanel.add(vgap(6));
        statsPanel.add(barRow("Games",  (int)games, total,gameCol()));   statsPanel.add(vgap(20));

        // Ιστογραμμα βαθμολογιων
        JLabel rh=new JLabel("Κατανομή βαθμολογιών");
        rh.setFont(new Font(Fonts.UI,Font.BOLD,14)); rh.setForeground(txt()); rh.setAlignmentX(LEFT_ALIGNMENT);
        statsPanel.add(rh); statsPanel.add(vgap(10));
        int[] rc = new int[6];
        for (MediaItem i : collection) if (i.getRating()>=1 && i.getRating()<=5) rc[i.getRating()]++;
        int maxRating = 1; for (int s=1;s<=5;s++) maxRating = Math.max(maxRating, rc[s]);
        for (int s=5;s>=1;s--) { statsPanel.add(barRow(starsStr(s), rc[s], maxRating, new Color(234,179,8), FONT_SYM)); statsPanel.add(vgap(6)); }
        statsPanel.add(vgap(14));

        // Εγγραφες ανα ετος (top)
        Map<Integer,Long> byYear = collection.stream().collect(Collectors.groupingBy(MediaItem::getYear, Collectors.counting()));
        if (!byYear.isEmpty()) {
            JLabel yh=new JLabel("Εγγραφές ανά έτος (κορυφαία)");
            yh.setFont(new Font(Fonts.UI,Font.BOLD,14)); yh.setForeground(txt()); yh.setAlignmentX(LEFT_ALIGNMENT);
            statsPanel.add(yh); statsPanel.add(vgap(10));
            long maxY = byYear.values().stream().mapToLong(Long::longValue).max().orElse(1);
            byYear.entrySet().stream()
                    .sorted(Map.Entry.<Integer,Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey(Comparator.reverseOrder())))
                    .limit(6)
                    .forEach(en -> { statsPanel.add(barRow(String.valueOf(en.getKey()), en.getValue().intValue(), (int)maxY, accent())); statsPanel.add(vgap(6)); });
            statsPanel.add(vgap(14));
        }

        if (!collection.isEmpty()) {
            JLabel topT=new JLabel("Top αξιολογήσεις");
            topT.setFont(new Font(Fonts.UI,Font.BOLD,14)); topT.setForeground(txt()); topT.setAlignmentX(LEFT_ALIGNMENT);
            statsPanel.add(topT); statsPanel.add(vgap(8));
            collection.stream().filter(i->i.getRating()>0)
                    .sorted(Comparator.comparingInt((MediaItem i)->i.getRating()).reversed()).limit(5)
                    .forEach(i -> {
                        JLabel lbl=new JLabel(starsStr(i.getRating())+"  "+i.getTitle()+"  ("+i.getYear()+")  ["+typeLabel(i)+"]");
                        lbl.setFont(FONT_SYM); lbl.setForeground(txt()); lbl.setAlignmentX(LEFT_ALIGNMENT);
                        statsPanel.add(lbl); statsPanel.add(vgap(4));
                    });
        }
        statsPanel.add(Box.createVerticalGlue());
        statsPanel.revalidate(); statsPanel.repaint();
    }

    private JLabel statsHeading(String t) {
        JLabel l = new JLabel(t); l.setFont(new Font(Fonts.UI, Font.BOLD, 14)); l.setForeground(txt()); l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }
    private JPanel typeLegend() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0)); p.setOpaque(false); p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        String[] n = {"Ταινίες", "Σειρές", "Βιβλία", "Games"};
        Color[] c = {movieCol(), seriesCol(), bookCol(), gameCol()};
        for (int k = 0; k < 4; k++) {
            JLabel l = new JLabel("<html><font color='" + hex(c[k]) + "'>&#9632;</font>&nbsp;" + n[k] + "</html>");
            l.setFont(FONT_SMALL); l.setForeground(txtMuted()); p.add(l);
        }
        return p;
    }

    // Καρτα ετησιου στοχου: προοδος, ρυθμος, και αν «προλαβαινεις»
    private JPanel goalPanel(int doneThisYear) {
        int year = LocalDate.now().getYear();
        JPanel p = new JPanel(new BorderLayout(16, 6)); p.setBackground(surface()); p.setAlignmentX(LEFT_ALIGNMENT);
        p.setBorder(new CompoundBorder(new LineBorder(border(),1,true), new EmptyBorder(14,16,14,16)));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        if (yearlyGoal <= 0) {
            JLabel l = new JLabel("Όρισε έναν ετήσιο στόχο (π.χ. «24 ολοκληρωμένα το " + year + "») για να βλέπεις την πρόοδό σου.");
            l.setFont(FONT_BODY); l.setForeground(txtMuted());
            JButton set = smallBtn("Ορισμός στόχου…"); set.addActionListener(e -> openSettingsDialog());
            p.add(l, BorderLayout.CENTER); p.add(set, BorderLayout.EAST);
            return p;
        }
        double pct = Math.min(1.0, (double) doneThisYear / yearlyGoal);
        LocalDate today = LocalDate.now();
        double yearFrac = (double) today.getDayOfYear() / today.lengthOfYear();
        int expected = (int) Math.floor(yearlyGoal * yearFrac);
        String pace;
        if (doneThisYear >= yearlyGoal) pace = "Ο στόχος επιτεύχθηκε! 🎉";
        else if (doneThisYear >= expected) pace = "Είσαι μπροστά από τον ρυθμό (" + (doneThisYear - expected) + " παραπάνω από το αναμενόμενο)";
        else pace = "Χρειάζεσαι " + (expected - doneThisYear) + " ακόμη για να είσαι στον ρυθμό · απομένουν " + (yearlyGoal - doneThisYear);
        JLabel big = new JLabel(doneThisYear + " / " + yearlyGoal);
        big.setFont(new Font(Fonts.UI, Font.BOLD, 26)); big.setForeground(accent());
        JPanel mid = new JPanel(); mid.setOpaque(false); mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
        JLabel t = new JLabel("Στόχος " + year + " — ολοκληρωμένα"); t.setFont(FONT_CARD); t.setForeground(txt());
        ProgressBar bar = new ProgressBar(pct, accent());
        bar.setPreferredSize(new Dimension(300, 10)); bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
        JLabel pl = new JLabel(pace); pl.setFont(FONT_SYM); pl.setForeground(txtMuted());
        t.setAlignmentX(LEFT_ALIGNMENT); bar.setAlignmentX(LEFT_ALIGNMENT); pl.setAlignmentX(LEFT_ALIGNMENT);
        mid.add(t); mid.add(vgap(8)); mid.add(bar); mid.add(vgap(8)); mid.add(pl);
        p.add(big, BorderLayout.WEST); p.add(mid, BorderLayout.CENTER);
        return p;
    }

    private static long ChronoUnitMonths(YearMonth a, YearMonth b) { return java.time.temporal.ChronoUnit.MONTHS.between(a, b); }

    private static LocalDate parseDate(String d) {
        if (d == null || d.trim().isEmpty()) return null;
        try { return LocalDate.parse(d.trim(), DateTimeFormatter.ofPattern("dd/MM/uuuu")); } catch (Exception e) { return null; }
    }
    private static String startDateOf(MediaItem i) {
        if (i instanceof Series s) return s.getStartDate();
        if (i instanceof Book b) return b.getStartDate();
        if (i instanceof VideoGame g) return g.getStartDate();
        return "";
    }
    // Ημερομηνια ολοκληρωσης (ταινια: παρακολουθηση) ή null
    private static LocalDate completionDate(MediaItem i) {
        if (i instanceof Movie m) return parseDate(m.getWatchDate());
        if (i instanceof Series s) return parseDate(s.getEndDate());
        if (i instanceof Book b) return parseDate(b.getEndDate());
        if (i instanceof VideoGame g) return parseDate(g.getEndDate());
        return null;
    }

    // Ετος ολοκληρωσης (απο endDate/watchDate) — για στατιστικα "φετος"
    private int endYearOf(MediaItem i) {
        String d = "";
        if (i instanceof Movie m) d = m.getWatchDate();
        else if (i instanceof Series s) d = s.getEndDate().isEmpty()?s.getStartDate():s.getEndDate();
        else if (i instanceof Book b) d = b.getEndDate().isEmpty()?b.getStartDate():b.getEndDate();
        else if (i instanceof VideoGame g) d = g.getEndDate().isEmpty()?g.getStartDate():g.getEndDate();
        try { return LocalDate.parse(d.trim(), DateTimeFormatter.ofPattern("dd/MM/uuuu")).getYear(); }
        catch (Exception e) { return -1; }
    }

    // ── Εξαγωγη αναφορας HTML ─────────────────────────────────────────────────
    private static String htmlEsc(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>");
    }
    private void exportReport() {
        if (collection.isEmpty()) { showToast("Η συλλογή είναι κενή.", false); return; }
        JFileChooser fc = new JFileChooser(); fc.setDialogTitle("Εξαγωγή αναφοράς (HTML)");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("HTML αρχείο","html"));
        fc.setSelectedFile(new File("mediahub_report.html"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".html")) f = new File(f.getParentFile(), f.getName()+".html");
        try {
            Files.writeString(f.toPath(), buildReportHtml(), StandardCharsets.UTF_8);
            showToast("Αναφορά: " + f.getName(), true);
        } catch (IOException ex) { showToast("Σφάλμα εξαγωγής!", false); }
    }
    private String buildReportHtml() {
        long movies = collection.stream().filter(i->i instanceof Movie).count();
        long series = collection.stream().filter(i->i instanceof Series).count();
        long books  = collection.stream().filter(i->i instanceof Book).count();
        long games  = collection.stream().filter(i->i instanceof VideoGame).count();
        double avg  = collection.stream().mapToInt(i->i.getRating()).filter(r->r>0).average().orElse(0);
        long favs   = collection.stream().filter(i->i.isFavorite()).count();
        long completed = collection.stream().filter(i->"completed".equals(i.getStatusKey())).count();
        String now = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html><html lang='el'><head><meta charset='UTF-8'>");
        h.append("<title>MediaHub — Αναφορά</title><style>");
        h.append("body{font-family:'Segoe UI',Arial,sans-serif;margin:0;background:#f4f4f1;color:#1a1a22;}");
        h.append(".wrap{max-width:900px;margin:0 auto;padding:32px 24px;}");
        h.append("h1{margin:0 0 4px;} .sub{color:#777;margin-bottom:24px;}");
        h.append(".cards{display:flex;flex-wrap:wrap;gap:12px;margin-bottom:28px;}");
        h.append(".card{background:#fff;border:1px solid #e2e2dd;border-radius:10px;padding:14px 18px;min-width:120px;}");
        h.append(".card .v{font-size:26px;font-weight:700;} .card .l{color:#888;font-size:12px;}");
        h.append("h2{margin:26px 0 10px;border-bottom:2px solid ").append(hex(accent())).append(";padding-bottom:4px;}");
        h.append(".item{background:#fff;border:1px solid #e2e2dd;border-radius:10px;padding:12px 16px;margin-bottom:10px;}");
        h.append(".item .t{font-weight:700;font-size:15px;} .meta{color:#777;font-size:13px;margin:2px 0;}");
        h.append(".stars{color:#eab308;} .pill{display:inline-block;color:#fff;border-radius:10px;padding:1px 8px;font-size:11px;}");
        h.append(".tag{display:inline-block;background:#eef;color:" + hex(accent()) + ";border-radius:8px;padding:1px 7px;font-size:11px;margin-right:4px;}");
        h.append(".fav{color:#e5496d;} .notes{margin-top:6px;padding:8px 10px;background:#faf9f6;border-left:3px solid " + hex(accent()) + ";white-space:pre-wrap;font-size:13px;}");
        h.append("</style></head><body><div class='wrap'>");
        h.append("<h1>MediaHub — Η συλλογή μου</h1>");
        h.append("<div class='sub'>Δημιουργήθηκε: ").append(now).append("</div>");

        h.append("<div class='cards'>");
        h.append(reportCard("Σύνολο", String.valueOf(collection.size())));
        h.append(reportCard("Ταινίες", String.valueOf(movies)));
        h.append(reportCard("Σειρές", String.valueOf(series)));
        h.append(reportCard("Βιβλία", String.valueOf(books)));
        h.append(reportCard("Games", String.valueOf(games)));
        h.append(reportCard("Μ.Ο. βαθμ.", String.format("%.1f", avg)));
        h.append(reportCard("Αγαπημένα", String.valueOf(favs)));
        h.append(reportCard("Ολοκληρωμένα", String.valueOf(completed)));
        h.append("</div>");

        String[] order = {"Ταινία","Σειρά","Βιβλίο","Game"};
        for (String t : order) {
            List<MediaItem> group = collection.stream()
                    .filter(i -> typeLabel(i).equals(t))
                    .sorted(Comparator.comparing((MediaItem i)->i.getTitle().toLowerCase()))
                    .collect(Collectors.toList());
            if (group.isEmpty()) continue;
            h.append("<h2>").append(htmlEsc(t)).append(" (").append(group.size()).append(")</h2>");
            for (MediaItem i : group) h.append(reportItem(i));
        }
        h.append("</div></body></html>");
        return h.toString();
    }
    private String reportCard(String label, String value) {
        return "<div class='card'><div class='v'>"+htmlEsc(value)+"</div><div class='l'>"+htmlEsc(label)+"</div></div>";
    }
    private String reportItem(MediaItem i) {
        StringBuilder b = new StringBuilder("<div class='item'>");
        b.append("<div class='t'>").append(htmlEsc(i.getTitle())).append(" <span style='color:#999;font-weight:400'>· ").append(i.getYear()).append(" · ").append(htmlEsc(i.getGenre())).append("</span>");
        if (i.isFavorite()) b.append(" <span class='fav'>&#9829;</span>");
        b.append("</div>");
        // λεπτομερειες ανα τυπο
        String detail;
        if (i instanceof Movie m) detail = "Σκηνοθέτης: "+htmlEsc(m.getDirector())+" | Ηθοποιοί: "+htmlEsc(m.getActors())+dateStr("Παρακολ.", m.getWatchDate(), "");
        else if (i instanceof Series s) detail = "Σεζόν: "+s.getSeasons()+" | Ηθοποιοί: "+htmlEsc(s.getActors())+dateStr("Παρακολ.", s.getStartDate(), s.getEndDate());
        else if (i instanceof Book bk) detail = "Συγγραφέας: "+htmlEsc(bk.getAuthor())+(bk.getPublisher().isEmpty()?"":" | Εκδότης: "+htmlEsc(bk.getPublisher()))+" | Σελίδες: "+bk.getPages()+dateStr("Ανάγνωση", bk.getStartDate(), bk.getEndDate());
        else { VideoGame g=(VideoGame)i; detail = "Developer: "+htmlEsc(g.getDeveloper())+" | Platform: "+htmlEsc(g.getPlatform())+(g.hasPlatinum()?" | 🏆 Platinum":"" )+dateStr("Παίξιμο", g.getStartDate(), g.getEndDate()); }
        b.append("<div class='meta'>").append(detail).append("</div>");
        // αστερια + κατασταση
        b.append("<div class='meta'><span class='stars'>").append(starsStr(i.getRating())).append("</span>");
        if (!i.getStatusKey().isEmpty()) {
            Color sc = statusColor(i.getStatusKey());
            String hex = String.format("#%02x%02x%02x", sc.getRed(), sc.getGreen(), sc.getBlue());
            b.append(" &nbsp; <span class='pill' style='background:").append(hex).append("'>").append(htmlEsc(statusLabel(i.getStatusKey()))).append("</span>");
        }
        b.append("</div>");
        if (i.getTags() != null && !i.getTags().isEmpty()) {
            b.append("<div class='meta'>");
            for (String tag : i.getTags()) b.append("<span class='tag'>#").append(htmlEsc(tag)).append("</span>");
            b.append("</div>");
        }
        if (i.getNotes() != null && !i.getNotes().isEmpty())
            b.append("<div class='notes'>").append(htmlEsc(i.getNotes())).append("</div>");
        b.append("</div>");
        return b.toString();
    }
    private String dateStr(String label, String start, String end) {
        if ((start==null||start.isEmpty()) && (end==null||end.isEmpty())) return "";
        if (end==null||end.isEmpty()) return " | "+label+": "+htmlEsc(start);
        return " | "+label+": "+htmlEsc(start.isEmpty()?"-":start)+" → "+htmlEsc(end);
    }

    private String starsStr(int r) {
        StringBuilder sb=new StringBuilder(); for(int i=1;i<=5;i++) sb.append(i<=r?"\u2605":"\u2606"); return sb.toString();
    }
    private JPanel statCard(String label, String value, Color col) {
        JPanel p=new JPanel(new BorderLayout(0,6)); p.setBackground(surface());
        p.setBorder(new CompoundBorder(new LineBorder(border(),1,true),new EmptyBorder(14,16,14,16)));
        JLabel vl=new JLabel(value,SwingConstants.LEFT); vl.setFont(new Font(Fonts.UI,Font.BOLD,28)); vl.setForeground(col);
        JLabel nl=new JLabel(label); nl.setFont(FONT_SMALL); nl.setForeground(txtMuted());
        p.add(vl,BorderLayout.CENTER); p.add(nl,BorderLayout.SOUTH); return p;
    }
    private JPanel barRow(String label, int count, int total, Color col) {
        return barRow(label, count, total, col, FONT_BODY);
    }
    private JPanel barRow(String label, int count, int total, Color col, Font labelFont) {
        JPanel row=new JPanel(new BorderLayout(10,0)); row.setOpaque(false); row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE,28));
        JLabel lbl=new JLabel(label); lbl.setFont(labelFont); lbl.setForeground(txt()); lbl.setPreferredSize(new Dimension(80,20));
        float pct=(float)count/total;
        JPanel barBg=new JPanel(new BorderLayout()); barBg.setBackground(surface2()); barBg.setBorder(new LineBorder(border(),1,true));
        JPanel barFg=new JPanel(){
            protected void paintComponent(Graphics g){
                Graphics2D g2=(Graphics2D)g; g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(col); g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),4,4));
            }
        };
        barFg.setOpaque(false); barFg.setPreferredSize(new Dimension((int)(400*pct),20)); barBg.add(barFg,BorderLayout.WEST);
        JLabel cl=new JLabel(count+" ",SwingConstants.RIGHT); cl.setFont(FONT_SMALL); cl.setForeground(txtMuted()); cl.setPreferredSize(new Dimension(28,20));
        row.add(lbl,BorderLayout.WEST); row.add(barBg,BorderLayout.CENTER); row.add(cl,BorderLayout.EAST); return row;
    }

    private void saveToFile() {
        JFileChooser fc=new JFileChooser(); fc.setDialogTitle("Εξαγωγή συλλογής (JSON)");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("JSON αρχείο","json"));
        fc.setSelectedFile(new File("collection.json"));
        if (fc.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION) return;
        File f=fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".json"))
            f=new File(f.getParentFile(), f.getName()+".json");
        try {
            Files.writeString(f.toPath(), collectionToJson(), StandardCharsets.UTF_8);
            showToast("Αποθηκεύτηκε: "+f.getName(), true);
        } catch (IOException ex) { showToast("Σφάλμα αποθήκευσης!", false); }
    }

    private void loadFromFile() {
        JFileChooser fc=new JFileChooser(); fc.setDialogTitle("Φόρτωση / Εισαγωγή συλλογής");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("JSON ή CSV","json","csv"));
        if (fc.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION) return;
        File f=fc.getSelectedFile();
        try {
            pushUndo();   // ωστε μια κατα λαθος εισαγωγη να αναιρειται
            int loaded;
            if (f.getName().toLowerCase().endsWith(".json"))
                loaded = importJsonText(Files.readString(f.toPath(), StandardCharsets.UTF_8));
            else
                loaded = importCsvLines(Files.readAllLines(f.toPath(), StandardCharsets.UTF_8));
            refreshList();
            showToast("Φορτώθηκαν "+loaded+" εγγραφές!", true);
        } catch (Exception ex) { showToast("Σφάλμα: "+ex.getMessage(), false); }
    }

    // ── JSON ─────────────────────────────────────────────────────────────────
    // Η πραγματικη υλοποιηση (serialize/parse) μετακομισε στο ανεξαρτητο JsonCodec
    // (χωρις εξαρτηση απο Swing). Εδω μενουν μονο λεπτα wrappers, ωστε το υπολοιπο
    // του Main (autoLoad/quickSave/saveToFile/loadFromFile) να μη χρειαστει αλλαγη.
    private String collectionToJson() {
        return JsonCodec.toJson(collection);
    }

    private int importJsonText(String text) {
        List<MediaItem> items = JsonCodec.fromJson(text);
        collection.addAll(items);
        return items.size();
    }

    // ── CSV import (για παλια αρχεια / χειροκινητη εισαγωγη) ───────────────────
    private int importCsvLines(List<String> lines) {
        int loaded = 0;
        for (int idx=1; idx<lines.size(); idx++) {
            String line=lines.get(idx).trim(); if (line.isEmpty()) continue;
            MediaItem it = csvToItem(parseCsvLine(line));
            if (it != null) { collection.add(it); loaded++; }
        }
        return loaded;
    }
    private MediaItem csvToItem(String[] p) {
        if (p.length < 7) return null;
        try {
            String type=p[0].trim(), title=p[1];
            int year=Integer.parseInt(p[2].trim());
            String genre=p[3], e1=p[4], e2=p[5];
            int rating=Integer.parseInt(p[6].trim());
            String d1=p.length>7?p[7]:"", d2=p.length>8?p[8]:"";

            MediaItem item = MediaItemFactory.create(type, title, year, genre, e1, e2);
            if (item == null) return null;
            if (item instanceof Movie m) {
                m.setWatchDate(d1);
            } else if (item instanceof Series s) {
                s.setStartDate(d1); s.setEndDate(d2);
            } else if (item instanceof Book b) {
                b.setStartDate(d1); b.setEndDate(d2);
            } else if (item instanceof VideoGame g) {
                g.setStartDate(d1); g.setEndDate(d2);
                if (p.length > 9) g.setHasPlatinum(Boolean.parseBoolean(p[9]));
                if (p.length > 10) g.setPlatinumDate(p[10]);
            }
            item.setRating(rating);
            if (p.length > 11) item.setImagePath(p[11]);
            if (p.length > 12) item.setNotes(decodeNotes(p[12]));
            return item;
        } catch (Exception ex) { return null; }
    }

    // Στιβαρό CSV Parsing που υποστηρίζει κείμενα με κόμματα (μέσα σε εισαγωγικά)
    private String[] parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"'); i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                result.add(sb.toString()); sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        result.add(sb.toString());
        return result.toArray(new String[0]);
    }

    // Κωδικοποιηση/αποκωδικοποιηση σημειωσεων ωστε οι αλλαγες γραμμης να μενουν
    // σε μια φυσικη γραμμη CSV (το U+2028 δεν θεωρειται αλλαγη γραμμης απο τον reader).
    private String encodeNotes(String s) {
        if (s == null) return "";
        return s.replace("\r\n","\u2028").replace("\n","\u2028").replace("\r","\u2028");
    }

    private String decodeNotes(String s) {
        if (s == null) return "";
        return s.replace("\u2028","\n");
    }

    // Μέθοδος διαφυγής χαρακτήρων για ασφαλή εγγραφή σε CSV
    private String escapeCsv(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    // Ετικετες: μετατροπη μεταξυ κειμενου (χωρισμενο με κομμα) και λιστας
    private List<String> parseTags(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String t : text.split(",")) {
            String s = t.trim();
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        return out;
    }
    private String tagsToString(List<String> tags) {
        return tags == null ? "" : String.join(", ", tags);
    }

    // Tooltip προεπισκοπησης σημειωσεων (HTML, με αναδιπλωση & περικοπη)
    private String notesTooltip(String notes) {
        String t = notes.length() > 400 ? notes.substring(0,400) + "..." : notes;
        t = t.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>");
        return "<html><div style='width:280px;padding:2px'>" + t + "</div></html>";
    }

    // ── Συστημα Αναιρεσης / Επαναληψης ───────────────────────────────────────
    // Πριν απο καθε μεταβολη κραταμε ενα στιγμιοτυπο (snapshot) της συλλογης.
    // Αναιρεση: επαναφερει το τελευταιο και κραταει την τρεχουσα κατασταση για επαναληψη.
    private final Deque<List<MediaItem>> redoStack = new ArrayDeque<>();
    private JButton redoBtn;

    private List<MediaItem> snapshot() {
        List<MediaItem> snap = new ArrayList<>();
        for (MediaItem i : collection) snap.add(i.copy());
        return snap;
    }

    private void pushUndo() {
        undoStack.push(snapshot());
        while (undoStack.size() > 50) undoStack.removeLast();   // οριο ιστορικου
        redoStack.clear();                                       // νεα ενεργεια -> η «επαναληψη» δεν ισχυει πια
        updateUndoState();
        scheduleSave();
    }

    private void undo() {
        if (undoStack.isEmpty()) { showToast("Δεν υπάρχει κάτι για αναίρεση", false); return; }
        redoStack.push(snapshot());
        collection.clear();
        collection.addAll(undoStack.pop());
        selection.clear();
        refreshList();
        updateUndoState();
        scheduleSave();
        showToast("Αναίρεση — Ctrl+Y για επανάληψη", true);
    }

    private void redo() {
        if (redoStack.isEmpty()) { showToast("Δεν υπάρχει κάτι για επανάληψη", false); return; }
        undoStack.push(snapshot());
        collection.clear();
        collection.addAll(redoStack.pop());
        selection.clear();
        refreshList();
        updateUndoState();
        scheduleSave();
        showToast("Επανάληψη", true);
    }

    private void updateUndoState() {
        if (undoBtn != null) undoBtn.setEnabled(!undoStack.isEmpty());
        if (redoBtn != null) redoBtn.setEnabled(!redoStack.isEmpty());
    }

    // ── Συντομευσεις πληκτρολογιου ────────────────────────────────────────────
    private void installKeyBindings() {
        JRootPane rp = getRootPane();
        int ctrl = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();   // Ctrl σε Windows/Linux, ⌘ σε Mac
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_N, ctrl), "new",    () -> openItemDialog(null));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_F, ctrl), "find",   () -> { tabs.setSelectedIndex(0); searchField.requestFocusInWindow(); searchField.selectAll(); });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_Z, ctrl), "undo",   this::undo);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_Y, ctrl), "redo",   this::redo);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_Z, ctrl | InputEvent.SHIFT_DOWN_MASK), "redo2", this::redo);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_S, ctrl), "save",   () -> { if (saveTimer != null) saveTimer.stop(); if (quickSave()) showToast("Η συλλογή αποθηκεύτηκε", true); });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_E, ctrl), "export", this::exportReport);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, ctrl), "settings", this::openSettingsDialog);
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_G, ctrl), "grid",   () -> setGridView(true));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_L, ctrl), "list",   () -> setGridView(false));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_1, ctrl), "tab1",   () -> tabs.setSelectedIndex(0));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_2, ctrl), "tab2",   () -> tabs.setSelectedIndex(1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0),   "help",   this::showShortcutsHelp);
        // Τα παρακατω ισχυουν μονο οταν δεν γραφεις σε πεδιο κειμενου
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_A, ctrl), "selectAll", () -> {
            if (typingInTextField()) { ((javax.swing.text.JTextComponent) getFocusOwner()).selectAll(); return; }
            selection.addAll(visibleItems); refreshList();
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete", () -> {
            if (typingInTextField() || selection.isEmpty() || tabs.getSelectedIndex() != 0) return;
            deleteItems(selectedInOrder());
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open", () -> {
            if (typingInTextField() || tabs.getSelectedIndex() != 0) return;
            List<MediaItem> sel = selectedInOrder();
            if (sel.size() == 1) openViewDialog(sel.get(0));
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, ctrl), "edit", () -> {
            List<MediaItem> sel = selectedInOrder();
            if (sel.size() == 1) openItemDialog(sel.get(0));
        });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "escape", () -> {
            if (!selection.isEmpty()) { selection.clear(); refreshList(); }
            else if (!filterPerson.isEmpty()) clearPersonFilter();
        });
        // Βελακια: μετακινηση επιλογης στη λιστα
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "down", () -> moveSelection(gridView ? gridColumns() : 1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0),   "up",   () -> moveSelection(gridView ? -gridColumns() : -1));
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "right", () -> { if (gridView) moveSelection(1); });
        bind(rp, KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0),  "left",  () -> { if (gridView) moveSelection(-1); });
    }

    private void bind(JRootPane rp, KeyStroke ks, String name, Runnable r) {
        rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, name);
        rp.getActionMap().put(name, new AbstractAction() { public void actionPerformed(ActionEvent e) { r.run(); } });
    }

    private boolean typingInTextField() {
        return getFocusOwner() instanceof javax.swing.text.JTextComponent;
    }

    private int gridColumns() {
        int w = listPanel.getWidth() - 12;
        return Math.max(1, w / (TILE_W + 6 + 12));
    }

    private void moveSelection(int delta) {
        if (getFocusOwner() == searchField) listPanel.requestFocusInWindow();
        else if (typingInTextField()) return;
        if (tabs.getSelectedIndex() != 0 || visibleItems.isEmpty()) return;
        int idx = selectionAnchor == null ? -1 : visibleItems.indexOf(selectionAnchor);
        int next = idx < 0 ? 0 : Math.max(0, Math.min(visibleItems.size() - 1, idx + delta));
        MediaItem it = visibleItems.get(next);
        selection.clear(); selection.add(it); selectionAnchor = it;
        refreshList();
        // κυλα ωστε να φαινεται η επιλεγμενη
        SwingUtilities.invokeLater(() -> {
            int ci = 0;
            for (Component c : listPanel.getComponents()) {
                if (c instanceof HoverCard || (gridView && c instanceof JComponent && !(c instanceof Box.Filler))) {
                    if (ci == next) { ((JComponent) c).scrollRectToVisible(new Rectangle(0, 0, c.getWidth(), c.getHeight())); break; }
                    ci++;
                }
            }
        });
    }

    private void showShortcutsHelp() {
        String[][] rows = {
                {"Ctrl+N", "Νέα καταχώρηση"}, {"Ctrl+F", "Αναζήτηση"}, {"Ctrl+Z", "Αναίρεση"},
                {"Ctrl+Y  ή  Ctrl+Shift+Z", "Επανάληψη"}, {"Ctrl+S", "Αποθήκευση τώρα (γίνεται και αυτόματα)"},
                {"Ctrl+E", "Εξαγωγή αναφοράς HTML"}, {"Ctrl+G  /  Ctrl+L", "Προβολή πλέγματος / λίστας"},
                {"Ctrl+1  /  Ctrl+2", "Συλλογή / Στατιστικά"}, {"Ctrl+,", "Ρυθμίσεις"},
                {"↑ ↓ (← →)", "Μετακίνηση επιλογής"}, {"Enter", "Προβολή επιλεγμένης"}, {"Ctrl+Enter", "Επεξεργασία επιλεγμένης"},
                {"Delete", "Διαγραφή επιλεγμένων"}, {"Ctrl+A", "Επιλογή όλων"}, {"Ctrl+κλικ / Shift+κλικ", "Πολλαπλή επιλογή"},
                {"Δεξί κλικ σε κάρτα", "Γρήγορες ενέργειες"}, {"Esc", "Καθαρισμός επιλογής / κλείσιμο παραθύρου"}};
        StringBuilder h = new StringBuilder("<html><table cellpadding='4'>");
        for (String[] r : rows)
            h.append("<tr><td><b>").append(htmlEsc(r[0])).append("</b></td><td>").append(htmlEsc(r[1])).append("</td></tr>");
        h.append("</table></html>");
        JLabel l = new JLabel(h.toString()); l.setFont(FONT_BODY);
        JOptionPane.showMessageDialog(this, l, "Συντομεύσεις πληκτρολογίου", JOptionPane.PLAIN_MESSAGE);
    }

    // Το βαθυ αντιγραφο ενος στοιχειου (για το snapshot της αναιρεσης) γινεται πλεον
    // με i.copy() -- καθε υποκλαση ξερει να αντιγραφει τον εαυτο της (MediaItem.java).

    // -- Εικονες ---------------------------------------------------------------
    // Η αποθηκευση/κλιμακωση/cache εικονων μετακομισε στο ImageStore (βλ. imageStore field).

    private String chooseImageFile() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Επιλογή εικόνας");
        fc.setAcceptAllFileFilterUsed(false);
        fc.setFileFilter(new FileNameExtensionFilter("Εικόνες (jpg, png, gif, bmp)", "jpg","jpeg","png","gif","bmp"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return null;
        return fc.getSelectedFile().getAbsolutePath();
    }

    // Παραθυρο μεγεθυνσης εικονας (κλικ ή Κλεισιμο για να κλεισει)
    private void showImageFull(String path, String titleText) {
        Dimension scr = Toolkit.getDefaultToolkit().getScreenSize();
        int mw = (int)(scr.width * 0.72), mh = (int)(scr.height * 0.82);
        ImageIcon big = imageStore.loadFitted(path, mw, mh);
        if (big == null) { showToast("Δεν φορτώθηκε η εικόνα", false); return; }
        JDialog dlg = new JDialog(this, titleText == null ? "Εικόνα" : titleText, true);
        JLabel pic = new JLabel(big); pic.setHorizontalAlignment(SwingConstants.CENTER);
        pic.setBackground(new Color(20,20,24)); pic.setOpaque(true);
        pic.setBorder(new EmptyBorder(12,12,12,12));
        pic.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        pic.setToolTipText("Κλικ για κλείσιμο");
        pic.addMouseListener(new MouseAdapter(){ @Override public void mouseClicked(MouseEvent e){ dlg.dispose(); } });
        dlg.setContentPane(pic);
        bindEscape(dlg);
        dlg.pack();
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    // ── Date picker ───────────────────────────────────────────────────────────
    private JButton datePickerButton(JTextField target) {
        JButton b = new JButton(new GlyphIcon(GlyphIcon.Kind.CALENDAR, txtMuted(), 16, 16));
        b.setToolTipText("Επιλογή ημερομηνίας");
        b.setBackground(surface2()); b.setBorder(new LineBorder(border(),1,true));
        b.setFocusPainted(false); b.setContentAreaFilled(true);
        b.setPreferredSize(new Dimension(34, 30));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> showCalendar(b, target));
        return b;
    }
    // Τυλιγει ενα πεδιο ημερομηνιας μαζι με κουμπι ημερολογιου
    private JPanel dateWithPicker(JTextField field) {
        JPanel p = new JPanel(new BorderLayout(4,0)); p.setOpaque(false);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        p.add(field, BorderLayout.CENTER);
        p.add(datePickerButton(field), BorderLayout.EAST);
        return p;
    }
    private void showCalendar(JComponent anchor, JTextField target) {
        JPopupMenu popup = new JPopupMenu();
        popup.setBorder(new LineBorder(border(),1));
        popup.setBackground(surface());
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
    private class CalendarPanel extends JPanel {
        private YearMonth shown;
        private final java.util.function.Consumer<LocalDate> onPick;
        private final JLabel headerLbl = new JLabel("", SwingConstants.CENTER);
        private final JPanel grid = new JPanel(new GridLayout(0,7,2,2));
        CalendarPanel(LocalDate init, java.util.function.Consumer<LocalDate> onPick) {
            this.shown = YearMonth.from(init); this.onPick = onPick;
            setLayout(new BorderLayout(0,6)); setBackground(surface()); setBorder(new EmptyBorder(8,8,8,8));
            setPreferredSize(new Dimension(230, 230));

            JPanel head = new JPanel(new BorderLayout()); head.setOpaque(false);
            JButton prev = navBtn("‹"); prev.addActionListener(e -> { shown=shown.minusMonths(1); rebuild(); });
            JButton next = navBtn("›"); next.addActionListener(e -> { shown=shown.plusMonths(1); rebuild(); });
            headerLbl.setFont(new Font(Fonts.UI,Font.BOLD,13)); headerLbl.setForeground(txt());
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
        // μας paintComponent), οπως και το smallBtn() πιο κατω -- οχι με το προεπιλεγμενο "γεμισμα"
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
            b.setFont(FONT_SMALL); b.setForeground(txt());
            b.setBackground(surface2()); b.setBorder(new EmptyBorder(3,8,3,8));
            b.setFocusPainted(false); b.setContentAreaFilled(false); b.setOpaque(false);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            return b;
        }
        private void rebuild() {
            headerLbl.setText(shown.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.of("el")) + " " + shown.getYear());
            grid.removeAll();
            String[] dn = {"Δε","Τρ","Τε","Πε","Πα","Σα","Κυ"};
            for (String d : dn) { JLabel l=new JLabel(d,SwingConstants.CENTER); l.setFont(FONT_LABEL); l.setForeground(txtMuted()); grid.add(l); }
            LocalDate first = shown.atDay(1);
            int lead = first.getDayOfWeek().getValue() - 1; // Δευτερα=0
            for (int i=0;i<lead;i++) grid.add(new JLabel(""));
            int days = shown.lengthOfMonth();
            LocalDate todayD = LocalDate.now();
            for (int d=1; d<=days; d++) {
                final LocalDate date = shown.atDay(d);
                boolean isToday = date.equals(todayD);
                Color dayBg = isToday ? accent() : surface2();
                Color dayFg = isToday ? Color.WHITE : txt();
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
                b.setFont(FONT_SMALL);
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

    // ── Εισαγωγη απο Letterboxd / Goodreads ───────────────────────────────────
    private void importLetterboxd() {
        JFileChooser fc = new JFileChooser(); fc.setDialogTitle("Εισαγωγή από Letterboxd");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("Εξαγωγή Letterboxd (.zip ή .csv)", "zip", "csv"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        runImport("Letterboxd", () -> ExternalImport.letterboxd(f));
    }
    private void importGoodreads() {
        JFileChooser fc = new JFileChooser(); fc.setDialogTitle("Εισαγωγή από Goodreads");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("goodreads_library_export.csv", "csv"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        runImport("Goodreads", () -> ExternalImport.goodreads(f));
    }

    private interface ImportJob { List<MediaItem> run() throws IOException; }

    // Κοινη διαδικασια: αναγνωση στο παρασκηνιο, παραλειψη διπλοτυπων, μια αναιρεση για ολη την εισαγωγη
    private void runImport(String source, ImportJob job) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<List<MediaItem>, Void>() {
            @Override protected List<MediaItem> doInBackground() throws Exception { return job.run(); }
            @Override protected void done() {
                setCursor(Cursor.getDefaultCursor());
                List<MediaItem> items;
                try { items = get(); }
                catch (Exception ex) {
                    Throwable c = ex.getCause() == null ? ex : ex.getCause();
                    JOptionPane.showMessageDialog(Main.this, "Δεν ήταν δυνατή η ανάγνωση του αρχείου:\n" + c.getMessage(),
                            "Εισαγωγή από " + source, JOptionPane.ERROR_MESSAGE);
                    return;
                }
                if (items.isEmpty()) {
                    JOptionPane.showMessageDialog(Main.this, "Δεν βρέθηκαν εγγραφές στο αρχείο.\nΒεβαιώσου ότι διάλεξες την εξαγωγή του " + source + ".",
                            "Εισαγωγή από " + source, JOptionPane.WARNING_MESSAGE);
                    return;
                }
                Set<String> existing = new HashSet<>();
                for (MediaItem i : collection) existing.add(typeKey(i) + "#" + ExternalImport.key(i.getTitle(), i.getYear()));
                List<MediaItem> fresh = new ArrayList<>();
                for (MediaItem i : items) {
                    String k = typeKey(i) + "#" + ExternalImport.key(i.getTitle(), i.getYear());
                    if (existing.add(k)) fresh.add(i);
                }
                int skipped = items.size() - fresh.size();
                String msg = "Βρέθηκαν " + items.size() + " εγγραφές."
                        + (skipped > 0 ? "\n" + skipped + " υπάρχουν ήδη στη συλλογή και θα παραλειφθούν." : "")
                        + "\n\nΝα προστεθούν " + fresh.size() + " νέες καταχωρήσεις;";
                if (fresh.isEmpty()) { JOptionPane.showMessageDialog(Main.this, "Όλες οι εγγραφές υπάρχουν ήδη στη συλλογή.",
                        "Εισαγωγή από " + source, JOptionPane.INFORMATION_MESSAGE); return; }
                int c = JOptionPane.showConfirmDialog(Main.this, msg, "Εισαγωγή από " + source, JOptionPane.OK_CANCEL_OPTION);
                if (c != JOptionPane.OK_OPTION) return;
                pushUndo();
                long now = System.currentTimeMillis();
                for (int k = 0; k < fresh.size(); k++) fresh.get(k).setAdded(now - k);   // σταθερη σειρα στο «Προσφατα»
                collection.addAll(fresh);
                refreshList();
                showToast("Προστέθηκαν " + fresh.size() + " καταχωρήσεις από " + source + " — Ctrl+Z για αναίρεση", true);
            }
        }.execute();
    }

    // ── Αντιγραφα ασφαλειας ───────────────────────────────────────────────────
    private void openBackupsDialog() {
        if (dirty) quickSave();
        List<File> files = backups.list();
        JDialog dlg = new JDialog(this, "Αντίγραφα ασφαλείας", true);
        JPanel root = new JPanel(new BorderLayout(0,10)); root.setBackground(surface()); root.setBorder(new EmptyBorder(18,20,14,20));
        JLabel info = new JLabel("<html>Σε κάθε εκκίνηση κρατιέται αντίγραφο της συλλογής (τα 5 πιο πρόσφατα).<br>"
                + "Η επαναφορά μπορεί να αναιρεθεί με Ctrl+Z.</html>");
        info.setFont(FONT_SMALL); info.setForeground(txtMuted());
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
        list.setFont(FONT_BODY); list.setBackground(surface2()); list.setForeground(txt());
        list.setSelectionBackground(accent()); list.setSelectionForeground(Color.WHITE);
        list.setFixedCellHeight(30);
        if (!files.isEmpty()) list.setSelectedIndex(0);
        JScrollPane sp = new JScrollPane(list); sp.setBorder(new LineBorder(border(),1,true));
        sp.setPreferredSize(new Dimension(420, 190));
        if (files.isEmpty()) {
            JLabel none = new JLabel("Δεν υπάρχουν ακόμη αντίγραφα — θα δημιουργηθεί στην επόμενη εκκίνηση.", SwingConstants.CENTER);
            none.setFont(FONT_BODY); none.setForeground(txtMuted());
            root.add(none, BorderLayout.CENTER);
        } else root.add(sp, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setOpaque(false);
        JButton openFolder = smallBtn("Άνοιγμα φακέλου");
        openFolder.addActionListener(e -> {
            try { backups.getDir().mkdirs(); Desktop.getDesktop().open(backups.getDir()); }
            catch (Exception ex) { showToast("Ο φάκελος είναι: " + backups.getDir().getAbsolutePath(), false); }
        });
        JButton close = smallBtn("Κλείσιμο"); close.addActionListener(e -> dlg.dispose());
        JButton restore = primaryBtn("Επαναφορά");
        restore.setEnabled(!files.isEmpty());
        restore.addActionListener(e -> {
            int idx = list.getSelectedIndex(); if (idx < 0) return;
            File f = files.get(idx);
            int c = JOptionPane.showConfirmDialog(dlg, "Η τρέχουσα συλλογή (" + collection.size() + " καταχωρήσεις) θα αντικατασταθεί από το αντίγραφο της "
                    + Backups.label(f) + " (" + counts.get(f.getName()) + " καταχωρήσεις).\nΣυνέχεια;", "Επαναφορά", JOptionPane.OK_CANCEL_OPTION);
            if (c != JOptionPane.OK_OPTION) return;
            try {
                List<MediaItem> items = JsonCodec.fromJson(Files.readString(f.toPath(), StandardCharsets.UTF_8));
                pushUndo();
                collection.clear(); collection.addAll(items);
                selection.clear(); refreshList();
                dlg.dispose();
                showToast("Έγινε επαναφορά από " + Backups.label(f) + " — Ctrl+Z για αναίρεση", true);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, "Το αντίγραφο δεν διαβάζεται: " + ex.getMessage(), "Επαναφορά", JOptionPane.ERROR_MESSAGE);
            }
        });
        btns.add(openFolder); btns.add(close); btns.add(restore);
        root.add(btns, BorderLayout.SOUTH);
        dlg.setContentPane(root); bindEscape(dlg);
        dlg.pack(); dlg.setLocationRelativeTo(this); dlg.setVisible(true);
    }

    // ── Ρυθμισεις ─────────────────────────────────────────────────────────────
    private void openSettingsDialog() {
        JDialog dlg = new JDialog(this, "Ρυθμίσεις", true);
        JPanel root = new ViewPane(); root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(surface()); root.setBorder(new EmptyBorder(20,24,12,24));

        JLabel h1 = new JLabel("Εμφάνιση"); h1.setFont(new Font(Fonts.UI, Font.BOLD, 15)); h1.setForeground(txt()); h1.setAlignmentX(LEFT_ALIGNMENT);
        root.add(h1); root.add(vgap(10));
        JComboBox<String> theme = styledCombo(new String[]{"Ανοιχτό", "Σκούρο", "Όπως το σύστημα (Windows)"});
        theme.setSelectedIndex(themeMode.equals("dark") ? 1 : themeMode.equals("system") ? 2 : 0);
        root.add(labeled("ΘΕΜΑ", theme)); root.add(vgap(12));

        root.add(formLabel("ΧΡΩΜΑ ΕΜΦΑΣΗΣ")); root.add(vgap(6));
        final int[] accentPick = { accentIndex };
        JPanel sw = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); sw.setOpaque(false); sw.setAlignmentX(LEFT_ALIGNMENT);
        List<JComponent> swatches = new ArrayList<>();
        for (int k = 0; k < ACCENTS.length; k++) {
            final int idx = k;
            JComponent c = new JComponent() {
                @Override protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(ACCENTS[idx]); g2.fill(new Ellipse2D.Float(4, 4, 26, 26));
                    if (accentPick[0] == idx) {
                        g2.setColor(txt()); g2.setStroke(new BasicStroke(2f)); g2.draw(new Ellipse2D.Float(1, 1, 32, 32));
                        new GlyphIcon(GlyphIcon.Kind.CHECK, Color.WHITE, 16, 16).paintIcon(this, g2, 9, 9);
                    }
                    g2.dispose();
                }
            };
            c.setPreferredSize(new Dimension(34, 34)); c.setToolTipText(ACCENT_NAMES[k]);
            c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            c.addMouseListener(new MouseAdapter() { @Override public void mouseClicked(MouseEvent e) { accentPick[0] = idx; swatches.forEach(JComponent::repaint); } });
            swatches.add(c); sw.add(c);
        }
        sw.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        root.add(sw); root.add(vgap(20));

        JLabel h2 = new JLabel("Στατιστικά"); h2.setFont(h1.getFont()); h2.setForeground(txt()); h2.setAlignmentX(LEFT_ALIGNMENT);
        root.add(h2); root.add(vgap(10));
        JSpinner goal = new JSpinner(new SpinnerNumberModel(yearlyGoal, 0, 9999, 1));
        goal.setFont(FONT_BODY); goal.setMaximumSize(new Dimension(120, 32));
        goal.setPreferredSize(new Dimension(110, 30));
        JPanel goalWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); goalWrap.setOpaque(false); goalWrap.add(goal);
        JPanel goalRow = labeled("ΕΤΗΣΙΟΣ ΣΤΟΧΟΣ ΟΛΟΚΛΗΡΩΣΕΩΝ (0 = χωρίς στόχο)", goalWrap);
        root.add(goalRow); root.add(vgap(20));

        JLabel h3 = new JLabel("Αναζήτηση online"); h3.setFont(h1.getFont()); h3.setForeground(txt()); h3.setAlignmentX(LEFT_ALIGNMENT);
        root.add(h3); root.add(vgap(6));
        JLabel olInfo = new JLabel("<html>Τα βιβλία αναζητούνται στο Open Library χωρίς κλειδί. Για ταινίες/σειρές και games "
                + "χρειάζεται δωρεάν κλειδί από το <b>themoviedb.org</b> (Settings → API) και το <b>rawg.io/apidocs</b>.</html>");
        olInfo.setFont(FONT_SMALL); olInfo.setForeground(txtMuted()); olInfo.setAlignmentX(LEFT_ALIGNMENT);
        olInfo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        root.add(olInfo); root.add(vgap(10));
        JTextField tmdbF = dialogField(tmdbKey), rawgF = dialogField(rawgKey);
        root.add(labeled("ΚΛΕΙΔΙ TMDB (API Key ή Read Access Token)", tmdbF)); root.add(vgap(10));
        JComboBox<String> lang = styledCombo(new String[]{"Ελληνικά (el-GR)", "English (en-US)"});
        lang.setSelectedIndex(tmdbLang.startsWith("en") ? 1 : 0);
        root.add(labeled("ΓΛΩΣΣΑ ΑΠΟΤΕΛΕΣΜΑΤΩΝ TMDB (τίτλοι, είδη)", lang)); root.add(vgap(10));
        root.add(labeled("ΚΛΕΙΔΙ RAWG", rawgF)); root.add(vgap(8));

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); btns.setBackground(surface());
        btns.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,border()), new EmptyBorder(10,24,12,24)));
        JButton cancel = smallBtn("Ακύρωση"); cancel.addActionListener(e -> dlg.dispose());
        JButton save = primaryBtn("Αποθήκευση");
        save.addActionListener(e -> {
            String newTheme = switch (theme.getSelectedIndex()) { case 1 -> "dark"; case 2 -> "system"; default -> "light"; };
            boolean newDark = newTheme.equals("system") ? SystemTheme.isDark() : newTheme.equals("dark");
            boolean visualChange = newDark != darkMode || accentPick[0] != accentIndex;
            themeMode = newTheme; darkMode = newDark; accentIndex = accentPick[0];
            try { goal.commitEdit(); } catch (java.text.ParseException ignored) {}
            yearlyGoal = (Integer) goal.getValue();
            tmdbKey = tmdbF.getText().trim(); rawgKey = rawgF.getText().trim();
            tmdbLang = lang.getSelectedIndex() == 1 ? "en-US" : "el-GR";
            savePrefs();
            dlg.dispose();
            if (visualChange) { setIconImage(createAppIcon()); refreshTheme(); }
            else if (tabs != null && tabs.getSelectedIndex() == 1) refreshStats();
            showToast("Οι ρυθμίσεις αποθηκεύτηκαν", true);
        });
        btns.add(cancel); btns.add(save);
        JScrollPane sp = new JScrollPane(root, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder()); sp.getViewport().setBackground(surface());
        JPanel content = new JPanel(new BorderLayout()); content.add(sp, BorderLayout.CENTER); content.add(btns, BorderLayout.SOUTH);
        dlg.setContentPane(content); bindEscape(dlg);
        dlg.setSize(520, 640); dlg.setLocationRelativeTo(this); dlg.setVisible(true);
    }

    private void refreshTheme() {
        SwingUtilities.invokeLater(()->{getContentPane().removeAll();buildUI();revalidate();repaint();listPanel.requestFocusInWindow();});
    }
    private void showToast(String msg, boolean success) {
        if (!isShowing()) {   // π.χ. απο το autoLoad, πριν εμφανιστει το παραθυρο -> δειξ' το λιγο αργοτερα
            javax.swing.Timer later = new javax.swing.Timer(400, e -> { if (isShowing()) showToast(msg, success); });
            later.setRepeats(false); later.start();
            return;
        }
        JWindow toast=new JWindow(this);
        JLabel lbl=new JLabel(msg,SwingConstants.CENTER); lbl.setFont(FONT_BODY); lbl.setForeground(Color.WHITE);
        lbl.setBackground(success?new Color(22,163,74):new Color(220,38,38)); lbl.setOpaque(true);
        lbl.setBorder(new EmptyBorder(10,20,10,20)); toast.add(lbl); toast.pack();
        Point loc=getLocationOnScreen(); toast.setLocation(loc.x+getWidth()/2-toast.getWidth()/2,loc.y+getHeight()-60);
        toast.setVisible(true); new javax.swing.Timer(2200,e->toast.dispose()).start();
    }

    private JLabel formLabel(String t) {
        JLabel l=new JLabel(t); l.setFont(FONT_LABEL); l.setForeground(txtMuted()); l.setAlignmentX(LEFT_ALIGNMENT); return l;
    }
    private JTextField styledField(String ph) {
        JTextField f=new JTextField(); f.setFont(FONT_BODY); f.setBackground(surface2()); f.setForeground(txt()); f.setCaretColor(txt());
        f.setBorder(new CompoundBorder(new LineBorder(border(),1,true),new EmptyBorder(5,8,5,8)));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE,34)); f.setAlignmentX(LEFT_ALIGNMENT); return f;
    }
    private JComboBox<String> styledCombo(String[] items) {
        JComboBox<String> cb=new JComboBox<>(items); cb.setFont(FONT_BODY);
        cb.setBackground(surface2()); cb.setForeground(txt());
        cb.setMaximumSize(new Dimension(Integer.MAX_VALUE,34)); cb.setAlignmentX(LEFT_ALIGNMENT);
        cb.setBorder(new LineBorder(border(),1,true));
        // Renderer που ελεγχει το χρωμα τοσο της επιλεγμενης τιμης οσο και της λιστας
        cb.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                    boolean isSelected, boolean cellHasFocus) {
                JLabel l=(JLabel)super.getListCellRendererComponent(list,value,index,isSelected,cellHasFocus);
                l.setBorder(new EmptyBorder(4,8,4,8));
                l.setOpaque(true);
                l.setBackground(isSelected ? accent()   : surface2());
                l.setForeground(isSelected ? Color.WHITE : txt());
                return l;
            }
        });
        // Σκουρο βελακι (το default UI του συστηματος μενει ανοιχτοχρωμο)
        cb.setUI(new BasicComboBoxUI(){
            @Override protected JButton createArrowButton(){
                JButton b=new BasicArrowButton(BasicArrowButton.SOUTH,
                        surface2(), surface2(), txtMuted(), surface2());
                b.setBorder(new EmptyBorder(0,0,0,0));
                return b;
            }
            // Το BasicComboBoxUI γεμιζει την περιοχη τιμης με το λευκο default του
            // συστηματος· το αντικαθιστουμε με το χρωμα του θεματος.
            @Override public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus){
                g.setColor(surface2());
                g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        });
        cb.setBackground(surface2()); cb.setForeground(txt());
        cb.setBorder(new CompoundBorder(new LineBorder(border(),1,true), new EmptyBorder(0,4,0,0)));
        return cb;
    }
    private JButton smallBtn(String text) {
        JButton b=new JButton(text){
            @Override protected void paintComponent(Graphics g){
                Graphics2D g2=(Graphics2D)g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),8,8));
                g2.setColor(border());
                g2.draw(new RoundRectangle2D.Float(0.5f,0.5f,getWidth()-1.5f,getHeight()-1.5f,8,8));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(FONT_SMALL); b.setBackground(surface2()); b.setForeground(txt());
        b.setBorder(new EmptyBorder(5,10,5,10));
        b.setContentAreaFilled(false); b.setOpaque(false); b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addChangeListener(e -> b.setBackground(b.getModel().isRollover() ? border() : surface2()));
        return b;
    }
    private JSeparator separator() {
        JSeparator s=new JSeparator(); s.setForeground(border()); s.setMaximumSize(new Dimension(Integer.MAX_VALUE,1)); s.setAlignmentX(LEFT_ALIGNMENT); return s;
    }
    private Component vgap(int h) { return Box.createRigidArea(new Dimension(0,h)); }

    // Φορμα που γεμιζει το πλατος του viewport και κυλαει μονο κατακορυφα.
    static class ScrollableForm extends JPanel implements Scrollable {
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 80; }
        public boolean getScrollableTracksViewportWidth()  { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    // Οπως η ScrollableForm αλλα με γρηγορο βημα ροδας (ιδιο με το main).
    static class ViewPane extends JPanel implements Scrollable {
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 48; }
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 200; }
        public boolean getScrollableTracksViewportWidth()  { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }

    // Διανυσματικα εικονιδια — εμφανιζονται παντα, ανεξαρτητα απο τη γραμματοσειρα.
    static class GlyphIcon implements Icon {
        enum Kind { PENCIL, TRASH, NOTE, HEART, CALENDAR, FLAME, TROPHY, CHECK,
                    UNDO, REDO, SUN, MOON, MENU, LIST, GRID, SEARCH, GLOBE, LAYERS, CLOCK, BOOKMARK }
        private final Kind kind; private final Color color; private final int w, h;
        GlyphIcon(Kind kind, Color color, int w, int h) { this.kind=kind; this.color=color; this.w=w; this.h=h; }
        public int getIconWidth()  { return w; }
        public int getIconHeight() { return h; }
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            // κανονικοποιηση σε καμβα 16x16, κεντραρισμενο
            g2.translate(x + (w - 16) / 2.0, y + (h - 16) / 2.0);
            g2.setColor(color);
            switch (kind) {
                case PENCIL   -> paintPencil(g2);
                case TRASH    -> paintTrash(g2);
                case NOTE     -> paintNote(g2);
                case HEART    -> paintHeart(g2);
                case CALENDAR -> paintCalendar(g2);
                case FLAME    -> paintFlame(g2);
                case TROPHY   -> paintTrophy(g2);
                case CHECK    -> paintCheck(g2);
                case UNDO     -> paintUndo(g2, false);
                case REDO     -> paintUndo(g2, true);
                case SUN      -> paintSun(g2);
                case MOON     -> paintMoon(g2);
                case MENU     -> { for (int k = 0; k < 3; k++) g2.fill(new Ellipse2D.Double(2.2 + k * 4.6, 6.6, 2.8, 2.8)); }
                case LIST     -> paintList(g2);
                case GRID     -> paintGrid(g2);
                case SEARCH   -> paintSearch(g2);
                case GLOBE    -> paintGlobe(g2);
                case LAYERS   -> paintLayers(g2);
                case CLOCK    -> paintClock(g2);
                case BOOKMARK -> paintBookmark(g2);
            }
            g2.dispose();
        }
        private static BasicStroke line(float w) { return new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); }
        private void paintUndo(Graphics2D g2, boolean mirror) {
            if (mirror) { g2.translate(16, 0); g2.scale(-1, 1); }
            g2.setStroke(line(1.6f));
            Path2D p = new Path2D.Double();
            p.moveTo(4.0, 6.0); p.lineTo(10.0, 6.0);
            p.curveTo(13.2, 6.0, 14.0, 8.4, 14.0, 9.8);
            p.curveTo(14.0, 11.6, 12.6, 13.4, 10.0, 13.4); p.lineTo(6.5, 13.4);
            g2.draw(p);
            Path2D a = new Path2D.Double();
            a.moveTo(6.6, 3.2); a.lineTo(3.6, 6.0); a.lineTo(6.6, 8.8);
            g2.draw(a);
        }
        private void paintSun(Graphics2D g2) {
            g2.fill(new Ellipse2D.Double(5.0, 5.0, 6.0, 6.0));
            g2.setStroke(line(1.5f));
            for (int k = 0; k < 8; k++) {
                double ang = Math.PI / 4 * k, c = Math.cos(ang), sn = Math.sin(ang);
                g2.draw(new Line2D.Double(8 + c * 5.0, 8 + sn * 5.0, 8 + c * 7.0, 8 + sn * 7.0));
            }
        }
        private void paintMoon(Graphics2D g2) {
            Area a = new Area(new Ellipse2D.Double(2.0, 2.0, 12.0, 12.0));
            a.subtract(new Area(new Ellipse2D.Double(6.0, -0.5, 11.0, 11.0)));
            g2.fill(a);
        }
        private void paintList(Graphics2D g2) {
            g2.setStroke(line(1.6f));
            for (int k = 0; k < 3; k++) {
                double y = 3.5 + k * 4.5;
                g2.fill(new Ellipse2D.Double(1.6, y - 1.1, 2.2, 2.2));
                g2.draw(new Line2D.Double(6.0, y, 14.4, y));
            }
        }
        private void paintGrid(Graphics2D g2) {
            for (int r = 0; r < 2; r++) for (int c = 0; c < 2; c++)
                g2.fill(new RoundRectangle2D.Double(2.0 + c * 6.6, 2.0 + r * 6.6, 5.4, 5.4, 1.6, 1.6));
        }
        private void paintSearch(Graphics2D g2) {
            g2.setStroke(line(1.7f));
            g2.draw(new Ellipse2D.Double(2.2, 2.2, 8.4, 8.4));
            g2.draw(new Line2D.Double(9.4, 9.4, 13.8, 13.8));
        }
        private void paintGlobe(Graphics2D g2) {
            g2.setStroke(line(1.3f));
            g2.draw(new Ellipse2D.Double(2.0, 2.0, 12.0, 12.0));
            g2.draw(new Ellipse2D.Double(5.2, 2.0, 5.6, 12.0));
            g2.draw(new Line2D.Double(2.2, 8.0, 13.8, 8.0));
        }
        private void paintLayers(Graphics2D g2) {
            g2.setStroke(line(1.4f));
            Path2D top = new Path2D.Double();
            top.moveTo(8, 2); top.lineTo(14.5, 5.5); top.lineTo(8, 9); top.lineTo(1.5, 5.5); top.closePath();
            g2.fill(top);
            Path2D mid = new Path2D.Double();
            mid.moveTo(1.5, 8.5); mid.lineTo(8, 12); mid.lineTo(14.5, 8.5);
            g2.draw(mid);
            Path2D bot = new Path2D.Double();
            bot.moveTo(1.5, 11.5); bot.lineTo(8, 15); bot.lineTo(14.5, 11.5);
            g2.draw(bot);
        }
        private void paintClock(Graphics2D g2) {
            g2.setStroke(line(1.5f));
            g2.draw(new Ellipse2D.Double(2.0, 2.0, 12.0, 12.0));
            g2.draw(new Line2D.Double(8.0, 4.8, 8.0, 8.2));
            g2.draw(new Line2D.Double(8.0, 8.2, 10.6, 9.8));
        }
        private void paintBookmark(Graphics2D g2) {
            g2.setStroke(line(1.5f));
            Path2D b = new Path2D.Double();
            b.moveTo(4.0, 2.0); b.lineTo(12.0, 2.0); b.lineTo(12.0, 14.0); b.lineTo(8.0, 10.8); b.lineTo(4.0, 14.0); b.closePath();
            g2.draw(b);
        }
        private void paintFlame(Graphics2D g2) {
            Path2D f = new Path2D.Double();
            f.moveTo(8.0, 15.0);
            f.curveTo(3.5, 13.5, 3.0, 9.5, 6.0, 6.5);
            f.curveTo(7.0, 5.5, 7.2, 3.5, 6.4, 1.6);
            f.curveTo(9.2, 3.0, 11.2, 5.2, 11.6, 8.2);
            f.curveTo(12.8, 11.2, 11.0, 14.0, 8.0, 15.0);
            f.closePath();
            g2.fill(f);
            g2.setColor(new Color(255,255,255,150));
            Path2D inner = new Path2D.Double();
            inner.moveTo(8.0, 14.0);
            inner.curveTo(6.0, 13.0, 6.0, 10.8, 7.6, 9.2);
            inner.curveTo(8.2, 10.4, 9.6, 10.6, 9.4, 12.2);
            inner.curveTo(9.2, 13.4, 8.6, 13.8, 8.0, 14.0);
            inner.closePath();
            g2.fill(inner);
        }
        private void paintTrophy(Graphics2D g2) {
            g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D cup = new Path2D.Double();
            cup.moveTo(4.5,2.0); cup.lineTo(11.5,2.0); cup.lineTo(11.0,6.0);
            cup.curveTo(11.0,8.5, 9.6,9.6, 8.0,9.6);
            cup.curveTo(6.4,9.6, 5.0,8.5, 5.0,6.0);
            cup.closePath();
            g2.draw(cup);
            g2.draw(new Arc2D.Double(2.0,2.2,3.4,4.2,90,180,Arc2D.OPEN));
            g2.draw(new Arc2D.Double(10.6,2.2,3.4,4.2,270,180,Arc2D.OPEN));
            g2.draw(new Line2D.Double(8.0,9.6,8.0,11.8));
            g2.draw(new Line2D.Double(6.5,11.8,9.5,11.8));
            g2.draw(new Line2D.Double(6.5,11.8,5.5,13.6));
            g2.draw(new Line2D.Double(9.5,11.8,10.5,13.6));
            g2.draw(new Line2D.Double(5.5,13.6,10.5,13.6));
        }
        private void paintCheck(Graphics2D g2) {
            g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D ck = new Path2D.Double();
            ck.moveTo(3.0,8.5); ck.lineTo(6.6,12.0); ck.lineTo(13.0,4.0);
            g2.draw(ck);
        }
        private void paintHeart(Graphics2D g2) {
            Path2D h = new Path2D.Double();
            h.moveTo(8.0, 14.0);
            h.curveTo(2.0, 9.8, 1.4, 6.0, 3.8, 4.0);
            h.curveTo(5.6, 2.5, 7.4, 3.4, 8.0, 5.0);
            h.curveTo(8.6, 3.4, 10.4, 2.5, 12.2, 4.0);
            h.curveTo(14.6, 6.0, 14.0, 9.8, 8.0, 14.0);
            h.closePath();
            g2.fill(h);
        }
        private void paintCalendar(Graphics2D g2) {
            g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new RoundRectangle2D.Double(2.0,3.0,12.0,11.0,2.0,2.0));   // σωμα
            g2.draw(new Line2D.Double(2.0,6.5,14.0,6.5));                      // γραμμη κεφαλιδας
            g2.draw(new Line2D.Double(5.0,1.6,5.0,4.0));                       // κρικος αριστερα
            g2.draw(new Line2D.Double(11.0,1.6,11.0,4.0));                     // κρικος δεξια
            g2.setStroke(new BasicStroke(1.1f));
            g2.fill(new Rectangle2D.Double(4.3,8.4,1.6,1.6));                  // κουκιδες ημερων
            g2.fill(new Rectangle2D.Double(7.2,8.4,1.6,1.6));
            g2.fill(new Rectangle2D.Double(10.1,8.4,1.6,1.6));
            g2.fill(new Rectangle2D.Double(4.3,11.0,1.6,1.6));
            g2.fill(new Rectangle2D.Double(7.2,11.0,1.6,1.6));
        }
        private void paintNote(Graphics2D g2) {
            // σελιδα με τσακισμενη γωνια + γραμμες κειμενου
            Path2D page = new Path2D.Double();
            page.moveTo(3.0,2.0); page.lineTo(10.0,2.0); page.lineTo(13.5,5.5);
            page.lineTo(13.5,14.0); page.lineTo(3.0,14.0); page.closePath();
            g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(page);
            // τσακισμενη γωνια
            g2.draw(new Line2D.Double(10.0,2.0,10.0,5.5));
            g2.draw(new Line2D.Double(10.0,5.5,13.5,5.5));
            // γραμμες κειμενου
            g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Line2D.Double(5.0,8.0,11.5,8.0));
            g2.draw(new Line2D.Double(5.0,10.3,11.5,10.3));
            g2.draw(new Line2D.Double(5.0,12.6,9.0,12.6));
        }
        private void paintPencil(Graphics2D g2) {
            // σωμα μολυβιου (παραλληλογραμμο) κατα μηκος της διαγωνιου
            Path2D body = new Path2D.Double();
            body.moveTo(4.8,13.8); body.lineTo(13.8,4.8); body.lineTo(11.2,2.2); body.lineTo(2.2,11.2); body.closePath();
            g2.fill(body);
            // μυτη (γραφιτης)
            Path2D tip = new Path2D.Double();
            tip.moveTo(2.2,11.2); tip.lineTo(4.8,13.8); tip.lineTo(1.6,14.4); tip.closePath();
            g2.fill(tip);
            // γραμμη που χωριζει το σωμα απο τη μυτη
            g2.setStroke(new BasicStroke(1f));
            g2.setColor(new Color(255,255,255,150));
            g2.draw(new Line2D.Double(3.3,12.0,3.9,11.4));
        }
        private void paintTrash(Graphics2D g2) {
            g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            // χερουλι καπακιου
            g2.draw(new RoundRectangle2D.Double(6.0,1.6,4.0,1.8,1.4,1.4));
            // χειλος (καπακι)
            g2.draw(new Line2D.Double(2.6,4.3,13.4,4.3));
            // σωμα καδου (trapezoid)
            Path2D bodyT = new Path2D.Double();
            bodyT.moveTo(4.0,4.3); bodyT.lineTo(4.9,14.4); bodyT.lineTo(11.1,14.4); bodyT.lineTo(12.0,4.3);
            g2.draw(bodyT);
            // ραβδωσεις
            g2.draw(new Line2D.Double(6.4,6.4,6.7,12.4));
            g2.draw(new Line2D.Double(8.0,6.4,8.0,12.4));
            g2.draw(new Line2D.Double(9.6,6.4,9.3,12.4));
        }
    }

    // Καρτα με ομαλο (animated) hover fade αντι για στιγμιαια αλλαγη χρωματος.
    static class HoverCard extends JPanel {
        private float alpha = 0f;         // τρεχουσα ενταση hover (0..1)
        private float targetAlpha = 0f;   // προς τα που κινειται (0 ή 1)
        private javax.swing.Timer hoverTimer;

        private final boolean selected;
        HoverCard() { this(false); }
        HoverCard(boolean selected) {
            this.selected = selected;
            setOpaque(true);
            addMouseListener(new MouseAdapter(){
                public void mouseEntered(MouseEvent e){ animateTo(1f); }
                public void mouseExited(MouseEvent e) { animateTo(0f); }
            });
        }

        private void animateTo(float target) {
            targetAlpha = target;
            if (hoverTimer != null && hoverTimer.isRunning()) return;   // ηδη τρεχει -- θα προσαρμοστει μονο του
            hoverTimer = new javax.swing.Timer(12, e -> {
                float step = 0.18f;
                if (alpha < targetAlpha) alpha = Math.min(targetAlpha, alpha + step);
                else if (alpha > targetAlpha) alpha = Math.max(targetAlpha, alpha - step);
                repaint();
                if (alpha == targetAlpha) ((javax.swing.Timer) e.getSource()).stop();
            });
            hoverTimer.start();
        }

        private static Color lerp(Color a, Color b, float t) {
            int r  = (int) (a.getRed()   + (b.getRed()   - a.getRed())   * t);
            int g2 = (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t);
            int b2 = (int) (a.getBlue()  + (b.getBlue()  - a.getBlue())  * t);
            return new Color(r, g2, b2);
        }

        protected void paintComponent(Graphics g) {
            Color rest  = selected ? accentSoft() : darkMode ? new Color(28, 28, 36)  : Color.WHITE;
            Color hover = darkMode ? new Color(42, 42, 54)  : new Color(245, 244, 241);
            setBackground(lerp(rest, hover, alpha));
            super.paintComponent(g);
        }
    }

    static class ChipButton extends JButton {
        final String key; private boolean chipSelected;
        ChipButton(String label, String key, boolean sel) {
            super(label); this.key=key; this.chipSelected=sel;
            setFont(FONT_BODY); setFocusPainted(false); setBorderPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); setOpaque(true); updateStyle();
        }
        void setChipSelected(boolean s){chipSelected=s;updateStyle();repaint();}
        void updateStyle(){
            if(chipSelected){setBackground(accent());setForeground(Color.WHITE);}
            else{setBackground(surface2());setForeground(txt());}
            setBorder(new EmptyBorder(5,14,5,14));
        }
        protected void paintComponent(Graphics g){
            Graphics2D g2=(Graphics2D)g.create(); g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getBackground()); g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),20,20));
            g2.dispose(); super.paintComponent(g);
        }
    }

    static class RatingPanel extends JPanel {
        private int rating=0; private final JLabel[] stars=new JLabel[5];
        RatingPanel(){
            setOpaque(false); setLayout(new FlowLayout(FlowLayout.LEFT,4,0)); setMaximumSize(new Dimension(Integer.MAX_VALUE,28));
            for(int i=1;i<=5;i++){
                final int val=i; JLabel s=new JLabel("\u2606"); s.setFont(FONT_SYM_L); s.setForeground(starOff());
                s.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                s.addMouseListener(new MouseAdapter(){
                    public void mouseClicked(MouseEvent e){rating=val;updateStars();}
                    public void mouseEntered(MouseEvent e){highlight(val);}
                    public void mouseExited(MouseEvent e){updateStars();}
                });
                stars[i-1]=s; add(s);
            }
            JLabel hint=new JLabel("  κλικ για βαθμολόγηση"); hint.setFont(FONT_SMALL); hint.setForeground(txtMuted()); add(hint);
        }
        private void highlight(int u){for(int i=0;i<5;i++){stars[i].setText(i<u?"\u2605":"\u2606");stars[i].setForeground(i<u?starOn():starOff());}}
        private void updateStars(){for(int i=0;i<5;i++){stars[i].setText(i<rating?"\u2605":"\u2606");stars[i].setForeground(i<rating?starOn():starOff());}}
        void setRating(int r){rating=r;updateStars();}
        int  getRating(){return rating;}
        void reset(){rating=0;updateStars();}
    }
}