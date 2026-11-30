import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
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

    // ── Φακελος δεδομενων ─────────────────────────────────────────────────────
    // Προεπιλογη: ο φακελος χρηστη (οπως παντα). Αν ο χρηστης διαλεξει αλλον (π.χ. μεσα στο
    // OneDrive / Dropbox), εκει μπαινουν η συλλογη, τα προφιλ, οι λιστες και οι εικονες,
    // με σχετικες διαδρομες ωστε ο ιδιος φακελος να δουλευει σε περισσοτερους υπολογιστες.
    // Οι ρυθμισεις και τα αντιγραφα ασφαλειας μενουν παντα τοπικα.
    static final File HOME = new File(System.getProperty("user.home"));
    static File DATA_DIR = HOME;
    // Κυριο αρχειο αποθηκευσης (JSON). Το CSV κρατιεται μονο ως παλιο αντιγραφο.
    static File DEFAULT_JSON_FILE = new File(HOME, "mediahub_collection.json");
    // ── Φακελος αποθηκευσης εικονων (δικα μας αντιγραφα, ανεξαρτητα απο τα πρωτοτυπα)
    private static File IMAGE_DIR = new File(HOME, ".mediahub_images");

    static boolean isDefaultDataDir() { return DATA_DIR.getAbsoluteFile().equals(HOME.getAbsoluteFile()); }

    // ── Χρηστες ───────────────────────────────────────────────────────────────
    // BASE_DIR = ο φακελος δεδομενων που διαλεγει ο χρηστης στις Ρυθμισεις (προεπιλογη: ο φακελος χρηστη).
    // Εκει ζει το mediahub_users.json. Ο κυριος χρηστης εχει τα αρχεια του στον ιδιο τον BASE_DIR
    // (οπως παντα — καμια μεταφορα), οι υπολοιποι στο BASE_DIR/mediahub_users/<id>/.
    // DATA_DIR = ο φακελος του τρεχοντος χρηστη.
    static File BASE_DIR = HOME;
    static UserStore userStore;
    static UserStore.User currentUser;
    static boolean isDefaultBaseDir() { return BASE_DIR.getAbsoluteFile().equals(HOME.getAbsoluteFile()); }
    static boolean isMainUser() { return currentUser == null || currentUser.isMain(); }

    // Κλειδι ρυθμισης ανα χρηστη: ο κυριος κραταει τα παλια ονοματα (συμβατοτητα), οι αλλοι «user.<id>.<κλειδι>»
    static String uk(String key) { return isMainUser() ? key : "user." + currentUser.getId() + "." + key; }

    static void applyDataDir(File dir) {
        BASE_DIR = dir == null || !dir.isDirectory() ? HOME : dir;
        applyUserDir();
    }

    // Οριζει τα αρχεια (συλλογη, προσωπα, λιστες, εικονες) για τον τρεχοντα χρηστη
    static void applyUserDir() {
        File dir = currentUser == null || userStore == null ? BASE_DIR : userStore.dataDirOf(currentUser);
        if (!dir.isDirectory()) dir.mkdirs();
        DATA_DIR = dir.isDirectory() ? dir : BASE_DIR;
        DEFAULT_JSON_FILE = new File(DATA_DIR, "mediahub_collection.json");
        PEOPLE_FILE = new File(DATA_DIR, "mediahub_people.json");
        LISTS_FILE = new File(DATA_DIR, "mediahub_lists.json");
        IMAGE_DIR = isDefaultDataDir() ? new File(HOME, ".mediahub_images") : new File(DATA_DIR, "images");
    }
    private static ImageStore newImageStore() { return new ImageStore(IMAGE_DIR, DATA_DIR, !isDefaultDataDir()); }

    // ── Data ──────────────────────────────────────────────────────────────────
    final List<MediaItem> collection = new ArrayList<>();
    String filterType  = "all";
    String searchQuery = "";
    boolean filterFavorite = false;     // μονο αγαπημενα
    boolean dirty = false;               // υπαρχουν μη-αποθηκευμενες αλλαγες;
    int     filterMinRating = 0;         // 0 = ολες, 4 = 4+ αστερια
    String  filterStatus = "";           // "" = ολες οι καταστασεις
    String  filterPerson = "";           // "" = κανενα· αλλιως ακριβες ονομα (σκηνοθετης/ηθοποιος/συγγραφεας/developer)
    JPanel  personBar;                   // μπαρα «Καταχωρησεις με: X» πανω απο τη λιστα

    // ── Ατομα (people) ────────────────────────────────────────────────────────
    // Κανονικοποιηση για συγκριση: πεζα + χωρις τονους, ωστε «Νόλαν» == «νολαν».
    static String norm(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }
    static List<String> splitNames(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null) return out;
        for (String p : csv.split(",")) { String n = p.trim(); if (!n.isEmpty()) out.add(n); }
        return out;
    }
    // Ο ρολος του ατομου στην καταχωρηση (ή null αν δεν συμμετεχει). Ακριβες ταιριασμα ονοματος,
    // οχι substring — αλλιως ο «Ann» θα εβγαζε και τη «Joanna».
    static String roleOf(MediaItem i, String person) {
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

    // ── Undo (αναιρεση) ───────────────────────────────────────────────────────
    private final Deque<List<MediaItem>> undoStack = new ArrayDeque<>();
    JButton undoBtn;                         // κουμπι στο toolbar

    // ── Εικονες ───────────────────────────────────────────────────────────────
    ImageStore imageStore = newImageStore();

    // ── Προφιλ ατομων (φωτογραφια + σημειωσεις ανα σκηνοθετη/ηθοποιο/συγγραφεα/developer)
    static File PEOPLE_FILE = new File(HOME, "mediahub_people.json");
    PersonStore people = new PersonStore(PEOPLE_FILE);
    static File LISTS_FILE = new File(HOME, "mediahub_lists.json");
    final ListStore listStore = new ListStore(LISTS_FILE);
    ListsPanel listsPanel;

    // ── UI refs ───────────────────────────────────────────────────────────────
    JPanel      rootPanel, listPanel, statsPanel;
    JTextField  searchField;
    JComboBox<String> sortBox;
    JLabel      countLabel;
    JTabbedPane tabs;
    // -- Animation του κινουμενου (sliding) δεικτη κατω απο το επιλεγμενο tab --
    float tabUnderlineX = -1f, tabUnderlineW = 0f;
    float tabUnderlineTargetX = 0f, tabUnderlineTargetW = 0f;
    javax.swing.Timer tabUnderlineTimer;
    JPanel      filterBar;
    JComboBox<String> statusFilterBox;  // φιλτρο καταστασης
    ChipButton favChip, ratingChip;     // quick-filter chips

    // Προτιμησεις (διατηρουνται μεταξυ εκκινησεων)
    private static final File PREFS_FILE =
            new File(System.getProperty("user.home"), "mediahub_prefs.properties");
    int prefSortIndex = 0;
    static boolean gridView = false;        // προβολη: λιστα ή πλεγμα με εξωφυλλα
    static int yearlyGoal = 0;              // ετησιος στοχος ολοκληρωσεων (0 = χωρις στοχο)
    static String tmdbKey = "", rawgKey = "", googleBooksKey = "", tmdbLang = "el-GR";
    static String lastNewType = "movie";    // τυπος που προεπιλεγεται στη «Νεα καταχωρηση»
    final List<String[]> savedFilters = new ArrayList<>();   // {ονομα, spec}

    // ── Boot ──────────────────────────────────────────────────────────────────
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
            loadStaticPrefs();   // θεμα/χρωμα πριν το splash, ωστε να ταιριαζουν
            ToolTipManager.sharedInstance().setInitialDelay(350);
            userStore = new UserStore(BASE_DIR);
            currentUser = userStore.lastUser();
            loadPersonalStaticPrefs(readPrefs());   // θεμα του τελευταιου χρηστη για την οθονη εισοδου
            new SplashScreen().showFor(1100, () -> {
                if (userStore.needsLogin()) {
                    UserStore.User u = UserDialogs.login(null, userStore, currentUser, "Έξοδος");
                    if (u == null) { System.exit(0); return; }
                    currentUser = u;
                }
                userStore.setLastUser(currentUser);
                applyUserDir();
                loadPersonalStaticPrefs(readPrefs());
                new Main().setVisible(true);
            });
        });
    }

    public Main() {
        updateTitle();
        setIconImages(AppIcon.all());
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
            @Override public void windowOpened(WindowEvent e) {
                listPanel.requestFocusInWindow();
                // Αυτοματος ελεγχος νεων σεζον: το πολυ μια φορα την ημερα, στο παρασκηνιο
                if (!tmdbKey.isBlank() && System.currentTimeMillis() - lastSeasonCheck > 20L * 3600 * 1000)
                    new javax.swing.Timer(4000, ev -> checkNewSeasons(false)) {{ setRepeats(false); start(); }};
            }
            @Override public void windowActivated(WindowEvent e) { checkExternalChange(); }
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
                knownMtime = DEFAULT_JSON_FILE.lastModified();
                // Παλιο αρχειο χωρις id: τα νεα id πρεπει να γραφτουν αμεσως, αλλιως οι λιστες χανουν τα στοιχεια τους
                if (!collection.isEmpty() && !text.contains("\"id\"")) quickSave();
                return;
            }
            // 2) Πρωτη φορα μετα την αναβαθμιση: μεταφορα απο το παλιο CSV
            if (isMainUser() && DEFAULT_SAVE_FILE.exists()) {   // το παλιο CSV ανηκει μονο στον κυριο χρηστη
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
    boolean quickSave() {
        try {
            Path target = DEFAULT_JSON_FILE.toPath();
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.writeString(tmp, collectionToJson(), StandardCharsets.UTF_8);
            try { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING); }
            dirty = false;
            lastSavedAt = LocalTime.now();
            knownMtime = DEFAULT_JSON_FILE.lastModified();
            updateSaveStatus();
            return true;
        } catch (IOException ex) {
            System.err.println("QuickSave failed: " + ex.getMessage());
            if (saveStatusLabel != null) { saveStatusLabel.setText("Σφάλμα αποθήκευσης"); saveStatusLabel.setForeground(Theme.danger()); }
            return false;
        }
    }

    // ── Αυτοματη αποθηκευση ───────────────────────────────────────────────────
    // Καθε αλλαγη (μεσω pushUndo / undo / redo) σημαδευει τη συλλογη ως «βρωμικη» και
    // ξεκινα εναν μικρο χρονοδιακοπτη. Ετσι πολλες γρηγορες αλλαγες γινονται μια εγγραφη.
    javax.swing.Timer saveTimer;
    private LocalTime lastSavedAt;
    JLabel saveStatusLabel;
    Backups backups = newBackups();
    // Τα αντιγραφα ασφαλειας μενουν τοπικα· καθε χρηστης (εκτος του κυριου) σε δικο του υποφακελο
    static Backups newBackups() {
        File root = new File(System.getProperty("user.home"), ".mediahub_backups");
        return new Backups(isMainUser() ? root : new File(root, currentUser.getId()), 5);
    }

    private long knownMtime = 0;   // τελευταια γνωστη αλλαγη του αρχειου (για συγχρονισμο απο αλλη συσκευη)

    // Αν το αρχειο αλλαξε απ' εξω (π.χ. το OneDrive εφερε την εκδοση του αλλου υπολογιστη)
    // και δεν εχουμε δικες μας αναποθηκευτες αλλαγες, φορτωνουμε τη νεα εκδοση.
    private void checkExternalChange() {
        if (dirty || !DEFAULT_JSON_FILE.exists()) return;
        long m = DEFAULT_JSON_FILE.lastModified();
        if (knownMtime == 0 || m == knownMtime) return;
        try {
            List<MediaItem> fresh = JsonCodec.fromJson(Files.readString(DEFAULT_JSON_FILE.toPath(), StandardCharsets.UTF_8));
            pushUndoNoSave();
            collection.clear(); collection.addAll(fresh);
            knownMtime = m;
            people = new PersonStore(PEOPLE_FILE);
            listStore.setFile(LISTS_FILE);
            selection.clear(); refreshList();
            if (listsPanel != null) listsPanel.refresh();
            showToast("Η συλλογή ενημερώθηκε από άλλη συσκευή (Ctrl+Z για επαναφορά)", true);
        } catch (Exception ex) {
            knownMtime = m;   // μισογραμμενο αρχειο απο τον συγχρονισμο: θα ξαναδοκιμασουμε στην επομενη αλλαγη
        }
    }

    // ── Ειδοποιησεις (νεες σεζον κ.λπ.) ───────────────────────────────────────
    /** Μια ειδοποίηση για μια καταχώρηση. key: για να μην ξαναεμφανιστεί αφού απορριφθεί. */
    record Notice(String key, MediaItem item, String text, int newSeasons) {}
    final List<Notice> notices = new ArrayList<>();

    void setNotices(List<Notice> found) {
        notices.clear();
        for (Notice n : found) if (!dismissedNotices.contains(n.key())) notices.add(n);
        refreshNav();
    }

    // Snapshot για αναιρεση χωρις να προγραμματιστει αποθηκευση (η αλλαγη ηρθε απο το αρχειο)
    private void pushUndoNoSave() {
        undoStack.push(snapshot());
        while (undoStack.size() > 50) undoStack.removeLast();
        redoStack.clear(); updateUndoState();
    }

    // ── Αλλαγη χρηστη (χωρις επανεκκινηση: αποθηκευση -> αλλαγη φακελου -> φορτωση) ──
    void updateTitle() {
        boolean many = userStore != null && userStore.all().size() > 1;
        setTitle(many && currentUser != null ? "MediaHub — " + currentUser.getName() : "MediaHub");
    }

    void switchUser(UserStore.User u) {
        if (u == null || u == currentUser) return;
        if (saveTimer != null) saveTimer.stop();
        if (dirty && !quickSave()) {
            JOptionPane.showMessageDialog(this, "Η συλλογή δεν αποθηκεύτηκε, οπότε η αλλαγή χρήστη ακυρώθηκε.",
                    "Αλλαγή χρήστη", JOptionPane.ERROR_MESSAGE);
            return;
        }
        savePrefs();                       // ρυθμισεις του χρηστη που φευγει
        currentUser = u;
        userStore.setLastUser(u);
        applyUserDir();
        Properties p = readPrefs();
        loadPersonalStaticPrefs(p);
        loadPrefs();
        searchQuery = ""; filterPerson = "";
        backups = newBackups();
        backups.snapshot(DEFAULT_JSON_FILE);
        reloadAllData();                   // ξαναχτιζει και το UI (refreshTheme)
        updateTitle();
        showToast("Συνδέθηκες ως " + u.getName() + " · " + collection.size() + " καταχωρήσεις", true);
    }

    void reloadAllData() {
        collection.clear();
        undoStack.clear(); redoStack.clear(); updateUndoState();
        imageStore = newImageStore();
        people = new PersonStore(PEOPLE_FILE);
        listStore.setFile(LISTS_FILE);
        try {
            if (DEFAULT_JSON_FILE.exists()) {
                collection.addAll(JsonCodec.fromJson(Files.readString(DEFAULT_JSON_FILE.toPath(), StandardCharsets.UTF_8)));
                knownMtime = DEFAULT_JSON_FILE.lastModified();
            }
        } catch (Exception ex) { showToast("Σφάλμα ανάγνωσης: " + ex.getMessage(), false); }
        dirty = false; selection.clear(); quoteOfSession = null;
        refreshTheme();
    }

    private void scheduleSave() {
        dirty = true;
        if (saveStatusLabel != null) { saveStatusLabel.setText("Αποθήκευση…"); saveStatusLabel.setForeground(Theme.txtMuted()); }
        if (saveTimer == null) {
            saveTimer = new javax.swing.Timer(700, e -> quickSave());
            saveTimer.setRepeats(false);
        }
        saveTimer.restart();
    }

    void updateSaveStatus() {
        if (saveStatusLabel == null) return;
        saveStatusLabel.setForeground(Theme.txtMuted());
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
        loadPersonalStaticPrefs(p);
        tmdbKey    = p.getProperty("tmdbKey", "");
        rawgKey    = p.getProperty("rawgKey", "");
        googleBooksKey = p.getProperty("googleBooksKey", "");
        tmdbLang   = p.getProperty("tmdbLang", "el-GR");
        try { MetadataLookup.castLimit = Integer.parseInt(p.getProperty("castLimit", "8")); } catch (NumberFormatException ignored) {}
        String dd = p.getProperty("dataDir", "");
        applyDataDir(dd.isEmpty() ? null : new File(dd));
        dismissedNotices.clear();
        for (String k : p.getProperty("dismissedNotices", "").split(";")) if (!k.isBlank()) dismissedNotices.add(k);
    }
    // Προσωπικες ρυθμισεις του τρεχοντος χρηστη (θεμα, χρωμα, προβολη, στοχος...).
    // Νεος χρηστης: παιρνει το θεμα του κυριου και ως χρωμα εμφασης το χρωμα του avatar του.
    private static void loadPersonalStaticPrefs(Properties p) {
        String legacyTheme = Boolean.parseBoolean(p.getProperty("darkMode", "false")) ? "dark" : "light";
        Theme.themeMode = p.getProperty(uk("theme"), p.getProperty("theme", legacyTheme));
        Theme.darkMode  = Theme.themeMode.equals("system") ? SystemTheme.isDark() : Theme.themeMode.equals("dark");
        String defAccent = isMainUser() ? "0" : String.valueOf(Math.floorMod(currentUser.getColor(), Theme.ACCENTS.length));
        try { Theme.accentIndex = Integer.parseInt(p.getProperty(uk("accent"), defAccent)); } catch (NumberFormatException ignored) { Theme.accentIndex = 0; }
        gridView   = "grid".equals(p.getProperty(uk("view"), "list"));
        try { yearlyGoal = Integer.parseInt(p.getProperty(uk("yearlyGoal"), "0")); } catch (NumberFormatException ignored) { yearlyGoal = 0; }
        lastNewType = p.getProperty(uk("lastNewType"), "movie");
        try { lastSeasonCheck = Long.parseLong(p.getProperty(uk("lastSeasonCheck"), "0")); } catch (NumberFormatException ignored) { lastSeasonCheck = 0; }
        try { setTileScale(Double.parseDouble(p.getProperty(uk("tileScale"), "1"))); } catch (NumberFormatException ignored) { setTileScale(1); }
        try { Fonts.setScale(Float.parseFloat(p.getProperty(uk("fontScale"), "1"))); } catch (NumberFormatException ignored) { Fonts.setScale(1f); }
        Theme.reloadFonts();
    }
    static long lastSeasonCheck = 0;
    static final Set<String> dismissedNotices = new LinkedHashSet<>();
    private void loadPrefs() {
        try {
            Properties p = readPrefs();
            filterType    = p.getProperty(uk("filterType"), "all");
            prefSortIndex = Integer.parseInt(p.getProperty(uk("sortIndex"), "0"));
            savedFilters.clear();
            for (int i = 0; p.containsKey(uk("filter." + i + ".name")); i++)
                savedFilters.add(new String[]{ p.getProperty(uk("filter." + i + ".name")), p.getProperty(uk("filter." + i + ".spec"), "") });
        } catch (Exception ex) {
            System.err.println("loadPrefs failed: " + ex.getMessage());
        }
    }
    void savePrefs() {
        try {
            // Διαβαζουμε πρωτα το υπαρχον αρχειο, ωστε να μη χαθουν οι ρυθμισεις των αλλων χρηστων
            Properties p = readPrefs();
            String fp = uk("filter.");
            p.keySet().removeIf(k -> k.toString().startsWith(fp));   // παλια αποθηκευμενα φιλτρα αυτου του χρηστη
            p.setProperty(uk("theme"), Theme.themeMode);
            if (isMainUser()) p.setProperty("darkMode", String.valueOf(Theme.darkMode));
            p.setProperty(uk("accent"), String.valueOf(Theme.accentIndex));
            p.setProperty(uk("view"), gridView ? "grid" : "list");
            p.setProperty(uk("yearlyGoal"), String.valueOf(yearlyGoal));
            p.setProperty(uk("tileScale"), String.valueOf(tileScale));
            p.setProperty(uk("fontScale"), String.valueOf(Fonts.scale()));
            p.setProperty("tmdbKey", tmdbKey);
            p.setProperty("rawgKey", rawgKey);
            p.setProperty("googleBooksKey", googleBooksKey);
            p.setProperty("tmdbLang", tmdbLang);
            p.setProperty("castLimit", String.valueOf(MetadataLookup.castLimit));
            p.setProperty(uk("lastNewType"), lastNewType);
            p.setProperty("dataDir", isDefaultBaseDir() ? "" : BASE_DIR.getAbsolutePath());
            p.setProperty(uk("lastSeasonCheck"), String.valueOf(lastSeasonCheck));
            p.setProperty("dismissedNotices", String.join(";", dismissedNotices));
            for (int i = 0; i < savedFilters.size(); i++) {
                p.setProperty(uk("filter." + i + ".name"), savedFilters.get(i)[0]);
                p.setProperty(uk("filter." + i + ".spec"), savedFilters.get(i)[1]);
            }
            p.setProperty(uk("filterType"), filterType);
            p.setProperty(uk("sortIndex"), String.valueOf(sortBox==null ? prefSortIndex : sortBox.getSelectedIndex()));
            try (Writer w = Files.newBufferedWriter(PREFS_FILE.toPath(), StandardCharsets.UTF_8)) {
                p.store(w, "MediaHub preferences");
            }
        } catch (Exception ex) {
            System.err.println("savePrefs failed: " + ex.getMessage());
        }
    }

    private void buildUI() {
        rootPanel = new JPanel(new BorderLayout());
        rootPanel.setBackground(Theme.bg());
        setContentPane(rootPanel);
        rootPanel.add(buildSidebar(),  BorderLayout.WEST);
        rootPanel.add(buildMainArea(), BorderLayout.CENTER);
    }

    // ── Αριστερη στηλη: νεα καταχωρηση, λιστες, αποθηκευμενα φιλτρα, εργαλεια ──
    JPanel navPanel;   // ξαναχτιζεται σε καθε refreshList (μετρητες / επιλογη)

    // ── Φιλτρα ως κειμενο (για τις λιστες / τα αποθηκευμενα φιλτρα) ─────────────
    static final String DEFAULT_SPEC = specOf("all", "", false, 0, "");

    static String specOf(String type, String status, boolean fav, int minRating, String q) {
        return "type=" + type + ";status=" + status + ";fav=" + (fav ? 1 : 0) + ";rating=" + minRating
                + ";q=" + java.net.URLEncoder.encode(q == null ? "" : q, StandardCharsets.UTF_8);
    }
    String currentSpec() { return specOf(filterType, filterStatus, filterFavorite, filterMinRating, searchQuery.trim()); }

    private static Map<String,String> parseSpec(String spec) {
        Map<String,String> m = new HashMap<>();
        for (String part : spec.split(";")) {
            int eq = part.indexOf('=');
            if (eq > 0) m.put(part.substring(0, eq), part.substring(eq + 1));
        }
        m.put("q", java.net.URLDecoder.decode(m.getOrDefault("q", ""), StandardCharsets.UTF_8));
        return m;
    }

    void applySpec(String spec) {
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
    boolean suppressSearchEvents = false, suppressStatusEvents = false;

    private boolean matchesStatus(MediaItem i, String status) {
        return switch (status) {
            case "" -> true;
            case "next" -> "in_progress".equals(i.getStatusKey()) || "pending".equals(i.getStatusKey());
            case "completed_year" -> "completed".equals(i.getStatusKey()) && endYearOf(i) == LocalDate.now().getYear();
            case "lent" -> i.isLent();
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
    boolean matchesSpec(MediaItem i, String spec) {
        Map<String,String> m = parseSpec(spec);
        int r; try { r = Integer.parseInt(m.getOrDefault("rating", "0")); } catch (NumberFormatException e) { r = 0; }
        return matchesType(i, m.getOrDefault("type", "all"))
                && matchesStatus(i, m.getOrDefault("status", ""))
                && (!"1".equals(m.get("fav")) || i.isFavorite())
                && i.getRating() >= r
                && matchesQuery(i, m.get("q"));
    }

    // Αναζητα ολη τη συλλογη για ενα συγκεκριμενο ατομο (σκηνοθετη/ηθοποιο/συγγραφεα/developer):
    // καθαριζει τα υπολοιπα φιλτρα (τυπος/αγαπημενα/βαθμολογια/κατασταση) ωστε να
    // φανουν ΟΛΕΣ οι σχετικες καταχωρησεις, βαζει το ονομα στην αναζητηση και παει στο tab συλλογης.
    void searchForPerson(String name) {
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

    void clearPersonFilter() { filterPerson = ""; refreshList(); }

    // Ενημερωνει τη μπαρα: «Καταχωρησεις με: Christopher Nolan · Σκηνοθετης σε 4 · Ηθοποιος σε 1   [✕]»
    private void updatePersonBar() {
        if (personBar == null) return;
        personBar.removeAll();
        if (filterPerson.isEmpty()) { personBar.setVisible(false); return; }
        Map<String,Long> roles = new LinkedHashMap<>();
        for (MediaItem i : collection) { String r = roleOf(i, filterPerson); if (r != null) roles.merge(r, 1L, Long::sum); }
        StringBuilder rs = new StringBuilder();
        roles.forEach((r,c) -> rs.append("   ·   ").append(r).append(" σε ").append(c));
        JLabel lbl = new JLabel("<html>Καταχωρήσεις με: <b>" + Fmt.htmlEsc(filterPerson) + "</b>"
                + "<span style='color:" + Fmt.hex(Theme.txtMuted()) + "'>" + Fmt.htmlEsc(rs.toString()) + "</span></html>");
        lbl.setFont(Theme.FONT_BODY); lbl.setForeground(Theme.txt());
        lbl.setIcon(avatarIcon(filterPerson, 30)); lbl.setIconTextGap(10);
        JButton prof = Ui.smallBtn("Προφίλ");
        prof.addActionListener(e -> openPersonDialog(filterPerson));
        JButton x = Ui.smallBtn("\u2715  Καθαρισμός");
        x.setToolTipText("Εμφάνιση όλης της συλλογής");
        x.addActionListener(e -> clearPersonFilter());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); btns.setOpaque(false);
        btns.add(prof); btns.add(x);
        personBar.add(lbl, BorderLayout.CENTER); personBar.add(btns, BorderLayout.EAST);
        personBar.setVisible(true);
        personBar.revalidate(); personBar.repaint();
    }

    static final String[] FORMAT_KEYS   = {"", "physical", "digital", "streaming"};
    static final String[] FORMAT_LABELS = {"—", "Φυσικό αντίτυπο", "Ψηφιακό", "Streaming"};

    void bindEscape(JDialog dlg) {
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

    // ── Επιλογη (πολλαπλη) ────────────────────────────────────────────────────
    // Ctrl+κλικ: προσθηκη/αφαιρεση απο την επιλογη · Shift+κλικ: ευρος · απλο κλικ: προβολη.
    final Set<MediaItem> selection = Collections.newSetFromMap(new IdentityHashMap<>());
    List<MediaItem> visibleItems = new ArrayList<>();
    MediaItem selectionAnchor;
    JPanel bulkBar;

    private boolean matchesQuery(MediaItem i, String query) {
        if (query == null || query.isBlank()) return true;
        String q = norm(query);
        boolean baseMatch = norm(i.getTitle()).contains(q)
                || norm(i.getGenre()).contains(q)
                || norm(i.getNotes()).contains(q)
                || norm(i.getFranchise()).contains(q)
                || norm(i.getWhereToGet()).contains(q)
                || norm(i.getLentTo()).contains(q)
                || i.getQuotes().stream().anyMatch(x -> norm(x).contains(q))
                || i.getTags().stream().anyMatch(t -> norm(t).contains(q));
        if (i instanceof Movie m) return baseMatch || norm(m.getDirector()).contains(q) || norm(m.getActors()).contains(q);
        if (i instanceof Series s) return baseMatch || norm(s.getActors()).contains(q);
        if (i instanceof Book b) return baseMatch || norm(b.getAuthor()).contains(q) || norm(b.getPublisher()).contains(q);
        if (i instanceof VideoGame g) return baseMatch || norm(g.getDeveloper()).contains(q) || norm(g.getPlatform()).contains(q);
        return baseMatch;
    }

    void refreshList() {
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
            JLabel icon = new JLabel(new GlyphIcon(GlyphIcon.Kind.NOTE, Theme.txtMuted(), 36, 36));
            icon.setAlignmentX(Component.CENTER_ALIGNMENT);
            JLabel lbl = new JLabel(collection.isEmpty() ? "Δεν έχεις προσθέσει κάτι ακόμα" : "Δεν βρέθηκαν αποτελέσματα");
            lbl.setFont(Theme.FONT_BODY); lbl.setForeground(Theme.txtMuted()); lbl.setAlignmentX(Component.CENTER_ALIGNMENT);
            JLabel sub = new JLabel(collection.isEmpty() ? "Πάτα «+ Νέα καταχώρηση» (Ctrl+N) ή κάνε εισαγωγή από Letterboxd / Goodreads από το μενού ⋯"
                    : "Δοκίμασε διαφορετικά φίλτρα ή αναζήτηση");
            sub.setFont(Theme.FONT_SMALL); sub.setForeground(Theme.txtMuted()); sub.setAlignmentX(Component.CENTER_ALIGNMENT);
            inner.add(icon); inner.add(Box.createRigidArea(new Dimension(0,10)));
            inner.add(lbl); inner.add(Box.createRigidArea(new Dimension(0,4))); inner.add(sub);
            empty.add(inner, BorderLayout.CENTER);
            if (gridView) { empty.setPreferredSize(new Dimension(Math.max(400, listPanel.getWidth() - 40), 220)); }
            listPanel.add(empty);
        } else if (gridView) {
            for (MediaItem item : filtered) listPanel.add(makeTile(item));
        } else {
            for (MediaItem item : filtered) { listPanel.add(makeCard(item)); listPanel.add(Ui.vgap(10)); }
        }
        countLabel.setText(filtered.size() + (filtered.size() == 1 ? " αποτέλεσμα" : " αποτελέσματα"));
        updatePersonBar();
        updateBulkBar();
        updateTodayBar();
        refreshNav();
        listPanel.revalidate(); listPanel.repaint();
        if (tabs != null && statsPanel != null && tabs.getSelectedIndex()==1) refreshStats();
    }

    void setGridView(boolean grid) {
        if (gridView == grid) return;
        gridView = grid; savePrefs();
        refreshTheme();   // ξαναχτιζει και τα κουμπια εναλλαγης με το σωστο χρωμα
    }

    // Κοινη διαχειριση κλικ σε καρτα/πλακιδιο
    void handleItemClick(MouseEvent e, MediaItem item) {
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
            m.add(Ui.menuItem("Προβολή", "Enter", () -> openViewDialog(sel.get(0))));
            m.add(Ui.menuItem("Επεξεργασία…", "Ctrl+Enter", () -> openItemDialog(sel.get(0))));
            m.addSeparator();
        }
        JMenu st = new JMenu("Κατάσταση"); st.setFont(Theme.FONT_BODY);
        for (int k = 0; k < STATUS_KEYS.length; k++) {
            final String key = STATUS_KEYS[k];
            st.add(Ui.menuItem(STATUS_LABELS[k], null, () -> bulkSetStatus(key)));
        }
        m.add(st);
        m.add(Ui.menuItem("Εναλλαγή αγαπημένου", null, this::bulkToggleFavorite));
        JMenu toList = new JMenu("Προσθήκη σε λίστα"); toList.setFont(Theme.FONT_BODY);
        for (ListStore.UserList ul : listStore.all()) {
            toList.add(Ui.menuItem(ul.name, null, () -> {
                int added = 0;
                for (MediaItem it : sel) if (!ul.contains(it.getId())) { ul.items.add(it.getId()); added++; }
                listStore.save();
                showToast(added == 0 ? "Υπάρχουν ήδη στη λίστα «" + ul.name + "»" : "Προστέθηκαν " + added + " στη λίστα «" + ul.name + "»", added > 0);
            }));
        }
        if (!listStore.all().isEmpty()) toList.addSeparator();
        toList.add(Ui.menuItem("Νέα λίστα…", null, () -> {
            String n = JOptionPane.showInputDialog(this, "Όνομα νέας κατάταξης:", "Νέα λίστα", JOptionPane.PLAIN_MESSAGE);
            if (n == null || n.isBlank()) return;
            ListStore.UserList ul = listStore.create(n.trim(), false);
            for (MediaItem it : sel) ul.items.add(it.getId());
            listStore.save();
            tabs.setSelectedIndex(2); listsPanel.refresh(); listsPanel.selectList(ul);
        }));
        m.add(toList);
        m.add(Ui.menuItem("Προσθήκη ετικέτας…", null, this::bulkAddTag));
        m.addSeparator();
        m.add(Ui.menuItem(sel.size() == 1 ? "Διαγραφή" : "Διαγραφή " + sel.size() + " καταχωρήσεων", "Delete", () -> deleteItems(sel)));
        m.show(c, x, y);
    }

    // ── Σαν σημερα + αποσπασμα ημερας ─────────────────────────────────────────
    JPanel todayBar;
    boolean todayDismissed = false;
    String[] quoteOfSession;   // {αποσπασμα, τιτλος} — διαλεγεται μια φορα ανα εκκινηση

    /** Ένα γεγονός στο ιστορικό: πότε, ποια καταχώρηση, τι έγινε. */
    record Event(LocalDate date, MediaItem item, String what) {}

    // Ολα τα χρονολογημενα γεγονοτα της συλλογης (εναρξη, ολοκληρωση, platinum, επαναληψεις)
    List<Event> allEvents() {
        List<Event> out = new ArrayList<>();
        for (MediaItem i : collection) {
            LocalDate st = Fmt.parseDate(Fmt.startDateOf(i)), done = Fmt.completionDate(i);
            String doneVerb = i instanceof Movie ? "είδες" : i instanceof VideoGame ? "τερμάτισες" : "τελείωσες";
            String startVerb = i instanceof Book ? "άρχισες να διαβάζεις" : i instanceof VideoGame ? "άρχισες να παίζεις" : "άρχισες";
            String againVerb = i instanceof Book ? "ξαναδιάβασες" : i instanceof VideoGame ? "ξαναέπαιξες" : "ξαναείδες";
            if (st != null && !st.equals(done)) out.add(new Event(st, i, startVerb));
            if (done != null) out.add(new Event(done, i, doneVerb));
            if (i instanceof VideoGame g && g.hasPlatinum()) {
                LocalDate pd = Fmt.parseDate(g.getPlatinumDate());
                if (pd != null) out.add(new Event(pd, i, "πήρες το Platinum στο"));
            }
            for (MediaItem.LogEntry le : i.getWatchLog()) {
                LocalDate d = Fmt.parseDate(le.getDate());
                if (d != null) out.add(new Event(d, i, againVerb));
            }
        }
        return out;
    }

    private static Set<MediaItem> identitySet(Collection<MediaItem> items) {
        Set<MediaItem> s = Collections.newSetFromMap(new IdentityHashMap<>());
        s.addAll(items);
        return s;
    }

    List<MediaItem> selectedInOrder() {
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
        lbl.setFont(Theme.FONT_CARD); lbl.setForeground(Theme.txt());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0)); btns.setOpaque(false);
        JButton status = Ui.smallBtn("Κατάσταση ▾"); status.setFont(Theme.FONT_SYM);
        status.addActionListener(e -> {
            JPopupMenu m = new JPopupMenu();
            for (int k = 0; k < STATUS_KEYS.length; k++) {
                final String key = STATUS_KEYS[k];
                m.add(Ui.menuItem(STATUS_LABELS[k], null, () -> bulkSetStatus(key)));
            }
            m.show(status, 0, status.getHeight());
        });
        JButton fav = Ui.smallBtn("♥ Αγαπημένο"); fav.setFont(Theme.FONT_SYM);
        fav.addActionListener(e -> bulkToggleFavorite());
        JButton tag = Ui.smallBtn("+ Ετικέτα"); tag.addActionListener(e -> bulkAddTag());
        JButton del = Ui.smallBtn("Διαγραφή"); del.setForeground(Theme.danger());
        del.addActionListener(e -> deleteItems(selectedInOrder()));
        JButton all = Ui.smallBtn("Όλα (" + visibleItems.size() + ")"); all.setToolTipText("Επιλογή όλων (Ctrl+A)");
        all.addActionListener(e -> { selection.addAll(visibleItems); refreshList(); });
        JButton clear = Ui.iconBtn(null, "Καθαρισμός επιλογής (Esc)"); clear.setText("✕"); clear.setFont(Theme.FONT_SYM);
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
        if (t == null || ImportExport.parseTags(t).isEmpty()) return;
        pushUndo();
        for (MediaItem i : sel) for (String tag : ImportExport.parseTags(t)) i.addTag(tag);
        refreshList();
        showToast("Η ετικέτα προστέθηκε", true);
    }
    void deleteItems(List<MediaItem> items) {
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

    // ── Πλακιδιο για την προβολη πλεγματος ────────────────────────────────────
    // Μεγεθος πλακιδιων στο πλεγμα: αλλαζει με Ctrl+ροδελα ή Ctrl +/−/0 (και κραταται ανα χρηστη)
    static final int BASE_TILE_W = 150, BASE_COVER_H = 214;
    static final double MIN_TILE_SCALE = 0.7, MAX_TILE_SCALE = 1.8;
    static double tileScale = 1.0;
    static int TILE_W = BASE_TILE_W, COVER_H = BASE_COVER_H;

    static void setTileScale(double s) {
        tileScale = Math.max(MIN_TILE_SCALE, Math.min(MAX_TILE_SCALE, Math.round(s * 10) / 10.0));
        TILE_W  = (int) Math.round(BASE_TILE_W * tileScale);
        COVER_H = (int) Math.round(BASE_COVER_H * tileScale);
    }

    /** Αλλαζει το μεγεθος των πλακιδιων κατα delta (π.χ. +0.1) — μονο στην προβολη πλεγματος. */
    void changeTileScale(double delta) {
        if (!gridView) { showHint("Το μέγεθος καρτών αλλάζει στην προβολή πλέγματος"); return; }
        double before = tileScale;
        setTileScale(delta == 0 ? 1.0 : tileScale + delta);
        if (tileScale != before) { refreshList(); savePrefs(); }
        showHint("Μέγεθος καρτών: " + Math.round(tileScale * 100) + "%");
    }

    // Μικρη, επαναχρησιμοποιουμενη ενδειξη (για γρηγορες διαδοχικες αλλαγες, π.χ. ροδελα):
    // ενημερωνει το ιδιο παραθυρακι αντι να ανοιγει καινουργιο toast καθε φορα.
    private JWindow hintWindow; private JLabel hintLabel; private javax.swing.Timer hintTimer;
    void showHint(String text) {
        if (!isShowing()) return;
        if (hintWindow == null) {
            hintWindow = new JWindow(this);
            hintLabel = new JLabel("", SwingConstants.CENTER);
            hintLabel.setOpaque(true); hintLabel.setForeground(Color.WHITE);
            hintLabel.setBorder(new EmptyBorder(8, 18, 8, 18));
            hintWindow.add(hintLabel);
            hintTimer = new javax.swing.Timer(1200, e -> hintWindow.setVisible(false));
            hintTimer.setRepeats(false);
        }
        hintLabel.setFont(Theme.FONT_BODY); hintLabel.setBackground(new Color(40, 40, 48));
        hintLabel.setText(text);
        hintWindow.pack();
        Point loc = getLocationOnScreen();
        hintWindow.setLocation(loc.x + getWidth() / 2 - hintWindow.getWidth() / 2, loc.y + getHeight() - 70);
        hintWindow.setVisible(true);
        hintTimer.restart();
    }

    /** Νεο εξωφυλλο απο drag &amp; drop πανω σε καρτα/πλακιδιο της λιστας (αναιρειται με Ctrl+Z). */
    void setCoverFromDrop(MediaItem item, String path) {
        pushUndo();
        item.setImagePath(imageStore.persist(path));
        refreshList();
        showToast("Νέο εξώφυλλο για «" + item.getTitle() + "» — Ctrl+Z για αναίρεση", true);
    }

    // ── Wrapped ───────────────────────────────────────────────────────────────
    static final String[] MONTH_NAMES = {"Ιανουάριος","Φεβρουάριος","Μάρτιος","Απρίλιος","Μάιος","Ιούνιος",
            "Ιούλιος","Αύγουστος","Σεπτέμβριος","Οκτώβριος","Νοέμβριος","Δεκέμβριος"};

    void openCollabGraph() { CollabGraph.open(this); }

    void checkNewSeasons(boolean manual) { SeasonWatcher.check(this, manual); }
    static String tmdbKeyValue() { return tmdbKey; }
    static String tmdbLangValue() { return tmdbLang; }
    void markChanged() { scheduleSave(); refreshList(); }
    void saveSettings() { savePrefs(); }
    List<MediaItem> items() { return collection; }

    // ── JSON ─────────────────────────────────────────────────────────────────
    // Η σειριοποιηση γινεται στο JsonCodec (χωρις εξαρτηση απο Swing)·
    // εδω απλως εφαρμοζεται στη συλλογη της εφαρμογης.
    String collectionToJson() {
        return JsonCodec.toJson(collection);
    }

    int importJsonText(String text) {
        List<MediaItem> items = JsonCodec.fromJson(text);
        collection.addAll(items);
        return items.size();
    }

    // ── Συστημα Αναιρεσης / Επαναληψης ───────────────────────────────────────
    // Πριν απο καθε μεταβολη κραταμε ενα στιγμιοτυπο (snapshot) της συλλογης.
    // Αναιρεση: επαναφερει το τελευταιο και κραταει την τρεχουσα κατασταση για επαναληψη.
    private final Deque<List<MediaItem>> redoStack = new ArrayDeque<>();
    JButton redoBtn;

    private List<MediaItem> snapshot() {
        List<MediaItem> snap = new ArrayList<>();
        for (MediaItem i : collection) snap.add(i.copy());
        return snap;
    }

    void pushUndo() {
        undoStack.push(snapshot());
        while (undoStack.size() > 50) undoStack.removeLast();   // οριο ιστορικου
        redoStack.clear();                                       // νεα ενεργεια -> η «επαναληψη» δεν ισχυει πια
        updateUndoState();
        scheduleSave();
    }

    void undo() {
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

    void redo() {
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

    void updateUndoState() {
        if (undoBtn != null) undoBtn.setEnabled(!undoStack.isEmpty());
        if (redoBtn != null) redoBtn.setEnabled(!redoStack.isEmpty());
    }

    int gridColumns() {
        int w = listPanel.getWidth() - 12;
        return Math.max(1, w / (TILE_W + 6 + 12));
    }

    void moveSelection(int delta) {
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

    void refreshTheme() {
        SwingUtilities.invokeLater(()->{getContentPane().removeAll();buildUI();revalidate();repaint();listPanel.requestFocusInWindow();});
    }
    void showToast(String msg, boolean success) {
        if (!isShowing()) {   // π.χ. απο το autoLoad, πριν εμφανιστει το παραθυρο -> δειξ' το λιγο αργοτερα
            javax.swing.Timer later = new javax.swing.Timer(400, e -> { if (isShowing()) showToast(msg, success); });
            later.setRepeats(false); later.start();
            return;
        }
        JWindow toast=new JWindow(this);
        JLabel lbl=new JLabel(msg,SwingConstants.CENTER); lbl.setFont(Theme.FONT_BODY); lbl.setForeground(Color.WHITE);
        lbl.setBackground(success?new Color(22,163,74):new Color(220,38,38)); lbl.setOpaque(true);
        lbl.setBorder(new EmptyBorder(10,20,10,20)); toast.add(lbl); toast.pack();
        Point loc=getLocationOnScreen(); toast.setLocation(loc.x+getWidth()/2-toast.getWidth()/2,loc.y+getHeight()-60);
        toast.setVisible(true); new javax.swing.Timer(2200,e->toast.dispose()).start();
    }

    // ── StatsView ─────────────────────────────────────────────────────────────
    final StatsView statsView = new StatsView(this);
    void refreshStats() { statsView.refreshStats(); }
    void openWrappedDialog() { statsView.openWrappedDialog(); }
    int endYearOf(MediaItem i) { return statsView.endYearOf(i); }

    // ── ReportExporter ────────────────────────────────────────────────────────
    final ReportExporter reportExporter = new ReportExporter(this);
    void exportReport() { reportExporter.exportReport(); }

    // ── PersonView ────────────────────────────────────────────────────────────
    final PersonView personView = new PersonView(this);
    ImageIcon avatarIcon(String name, int size) { return personView.avatarIcon(name, size); }
    void openPersonDialog(String rawName) { personView.openPersonDialog(rawName); }
    JPanel personWorkRow(MediaItem item, String role, Runnable onClick) { return personView.personWorkRow(item, role, onClick); }

    // ── ItemEditor ────────────────────────────────────────────────────────────
    final ItemEditor itemEditor = new ItemEditor(this);
    String chooseImageFile() { return itemEditor.chooseImageFile(); }
    void openEditDialog(MediaItem item) { itemEditor.openEditDialog(item); }
    void openItemDialog(MediaItem existing) { itemEditor.openItemDialog(existing); }
    List<MediaItem> franchiseMembers(String franchise) { return itemEditor.franchiseMembers(franchise); }
    MediaItem nextInFranchise(MediaItem item) { return itemEditor.nextInFranchise(item); }

    // ── ItemViewer ────────────────────────────────────────────────────────────
    final ItemViewer itemViewer = new ItemViewer(this);
    void reflowOnResize(JDialog dlg, JComponent root) { itemViewer.reflowOnResize(dlg, root); }
    void openViewDialog(MediaItem item) { itemViewer.openViewDialog(item); }
    JLabel personLink(String name, JDialog dlgToClose, Font font) { return itemViewer.personLink(name, dlgToClose, font); }

    // ── ItemCards ─────────────────────────────────────────────────────────────
    final ItemCards itemCards = new ItemCards(this);
    JPanel makeCard(MediaItem item) { return itemCards.makeCard(item); }
    JComponent makeTile(MediaItem item) { return itemCards.makeTile(item); }

    // ── SettingsDialog ────────────────────────────────────────────────────────
    final SettingsDialog settingsDialog = new SettingsDialog(this);
    void openBackupsDialog() { settingsDialog.openBackupsDialog(); }
    void openSettingsDialog() { settingsDialog.openSettingsDialog(); }

    // ── ImportExport ──────────────────────────────────────────────────────────
    final ImportExport importExport = new ImportExport(this);
    void saveToFile() { importExport.saveToFile(); }
    void loadFromFile() { importExport.loadFromFile(); }
    int importCsvLines(List<String> lines) { return importExport.importCsvLines(lines); }
    MediaItem csvToItem(String[] p) { return importExport.csvToItem(p); }
    void importLetterboxd() { importExport.importLetterboxd(); }
    void importGoodreads() { importExport.importGoodreads(); }

    // ── Shortcuts ─────────────────────────────────────────────────────────────
    final Shortcuts shortcuts = new Shortcuts(this);
    void openPalette() { shortcuts.openPalette(); }
    void quickAdd(CommandPalette.QuickAdd q, boolean thenEdit) { shortcuts.quickAdd(q, thenEdit); }
    void installKeyBindings() { shortcuts.installKeyBindings(); }
    boolean typingInTextField() { return shortcuts.typingInTextField(); }
    void showShortcutsHelp() { shortcuts.showShortcutsHelp(); }

    // ── DataFolder ────────────────────────────────────────────────────────────
    final DataFolder dataFolder = new DataFolder(this);
    void changeDataDir(Component parent) { dataFolder.changeDataDir(parent); }
    void moveDataTo(File target, Component parent) { dataFolder.moveDataTo(target, parent); }

    // ── Sidebar ───────────────────────────────────────────────────────────────
    final Sidebar sidebar = new Sidebar(this);
    void openUsersDialog() { sidebar.openUsersDialog(); }
    void openUserSwitcher() { sidebar.openUserSwitcher(); }
    JPanel buildSidebar() { return sidebar.buildSidebar(); }
    void refreshNav() { sidebar.refreshNav(); }

    // ── NoticesDialog ─────────────────────────────────────────────────────────
    final NoticesDialog noticesDialog = new NoticesDialog(this);
    void openNoticesDialog() { noticesDialog.openNoticesDialog(); }

    // ── MainArea ──────────────────────────────────────────────────────────────
    final MainArea mainArea = new MainArea(this);
    JPanel buildMainArea() { return mainArea.buildMainArea(); }
    void updateTodayBar() { mainArea.updateTodayBar(); }
}
