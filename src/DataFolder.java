import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Αλλαγή φακέλου δεδομένων (π.χ. μέσα στο OneDrive): μεταφορά συλλογής, προσώπων, λιστών,
 * εικόνων και όλων των χρηστών, με σωστές διαδρομές εικόνων στον νέο φάκελο.
 */
final class DataFolder {

    private final Main app;

    DataFolder(Main app) { this.app = app; }

    // ── Αλλαγη φακελου δεδομενων ──────────────────────────────────────────────
    void changeDataDir(Component parent) {
        if (!Main.isMainUser()) {
            JOptionPane.showMessageDialog(parent, "Ο φάκελος δεδομένων αλλάζει από τον κύριο χρήστη (" + Main.userStore.main().getName() + ").\n"
                    + "Μεταφέρει μαζί όλους τους χρήστες.", "Φάκελος δεδομένων", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser fc = new JFileChooser(Main.BASE_DIR);
        fc.setDialogTitle("Φάκελος δεδομένων (π.χ. μέσα στο OneDrive)");
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (fc.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) return;
        File target = fc.getSelectedFile();
        if (target.getAbsoluteFile().equals(Main.BASE_DIR.getAbsoluteFile())) return;
        moveDataTo(target, parent);
    }

    void moveDataTo(File target, Component parent) {
        if (!Main.isMainUser()) { changeDataDir(parent); return; }   // δειχνει το μηνυμα «μονο ο κυριος»
        boolean toHome = target.getAbsoluteFile().equals(Main.HOME.getAbsoluteFile());
        File tJson = new File(target, "mediahub_collection.json");
        boolean useExisting = false;
        if (tJson.exists()) {
            int n;
            try { n = JsonCodec.fromJson(Files.readString(tJson.toPath(), StandardCharsets.UTF_8)).size(); } catch (Exception ex) { n = -1; }
            Object[] opts = {"Χρήση της συλλογής του φακέλου", "Αντικατάσταση με την τρέχουσα", "Ακύρωση"};
            int c = JOptionPane.showOptionDialog(parent,
                    "Ο φάκελος έχει ήδη συλλογή MediaHub" + (n >= 0 ? " (" + n + " καταχωρήσεις)" : "") + ".\n"
                    + "Αν προέρχεται από τον άλλο σου υπολογιστή, διάλεξε «Χρήση».\n"
                    + "Η τρέχουσα συλλογή (" + app.collection.size() + " καταχωρήσεις) έχει αντίγραφο ασφαλείας ούτως ή άλλως.",
                    "Υπάρχουσα συλλογή", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
            if (c == 2 || c < 0) return;
            useExisting = c == 0;
        }
        if (app.saveTimer != null) app.saveTimer.stop();
        app.quickSave();
        app.backups.snapshot(Main.DEFAULT_JSON_FILE);
        try {
            if (!useExisting) copyDataTo(target, toHome);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(parent, "Η μεταφορά απέτυχε: " + ex.getMessage(), "Φάκελος δεδομένων", JOptionPane.ERROR_MESSAGE);
            return;
        }
        File oldBase = Main.BASE_DIR;
        Main.applyDataDir(target);
        // Οι χρηστες: με «Χρηση» κραταμε οσους εχει ο νεος φακελος, αλλιως μεταφερουμε και τους δικους μας
        if (!useExisting) {
            try { copyUsersTo(oldBase, target); }
            catch (IOException ex) { app.showToast("Οι υπόλοιποι χρήστες δεν μεταφέρθηκαν: " + ex.getMessage(), false); }
        }
        Main.userStore = new UserStore(Main.BASE_DIR);
        Main.currentUser = Main.userStore.main();
        Main.userStore.setLastUser(Main.currentUser);
        Main.applyUserDir();
        app.backups = Main.newBackups();
        app.savePrefs();
        app.reloadAllData();
        app.showToast(useExisting ? "Φορτώθηκε η συλλογή από " + target.getName() : "Τα δεδομένα μεταφέρθηκαν στο " + target.getAbsolutePath(), true);
    }

    // Αντιγραφει συλλογη, προφιλ, λιστες και εικονες στον νεο φακελο, με τις σωστες διαδρομες εικονων
    void copyDataTo(File target, boolean toHome) throws IOException {
        File imgDir = toHome ? new File(Main.HOME, ".mediahub_images") : new File(target, "images");
        Files.createDirectories(imgDir.toPath());
        ImageStore dst = new ImageStore(imgDir, target, !toHome);
        List<MediaItem> copy = new ArrayList<>();
        for (MediaItem i : app.collection) {
            MediaItem c = i.copy();
            File src = app.imageStore.resolve(i.getImagePath());
            c.setImagePath(src == null ? "" : dst.persist(src.getAbsolutePath()));
            copy.add(c);
        }
        Files.writeString(new File(target, "mediahub_collection.json").toPath(), JsonCodec.toJson(copy), StandardCharsets.UTF_8);
        if (Main.PEOPLE_FILE.exists()) {
            File tp = new File(target, "mediahub_people.json");
            Files.copy(Main.PEOPLE_FILE.toPath(), tp.toPath(), StandardCopyOption.REPLACE_EXISTING);
            PersonStore ps = new PersonStore(tp);
            for (PersonStore.Person p : ps.all()) {
                File src = app.imageStore.resolve(p.getPhotoPath());
                if (src != null) p.setPhotoPath(dst.persist(src.getAbsolutePath()));
            }
            ps.save();
        }
        if (Main.LISTS_FILE.exists()) Files.copy(Main.LISTS_FILE.toPath(), new File(target, "mediahub_lists.json").toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    // Αντιγραφει το mediahub_users.json και τους φακελους των αλλων χρηστων. Οι αλλοι χρηστες
    // εχουν ηδη σχετικες διαδρομες εικονων (μεσα στον φακελο τους), οποτε αρκει απλη αντιγραφη.
    static void copyUsersTo(File from, File to) throws IOException {
        File uf = new File(from, UserStore.USERS_FILE);
        if (uf.exists()) Files.copy(uf.toPath(), new File(to, UserStore.USERS_FILE).toPath(), StandardCopyOption.REPLACE_EXISTING);
        Path src = new File(from, UserStore.USERS_DIR).toPath();
        if (!Files.isDirectory(src)) return;
        Path dst = new File(to, UserStore.USERS_DIR).toPath();
        try (var walk = Files.walk(src)) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                Path t = dst.resolve(src.relativize(p).toString());
                if (Files.isDirectory(p)) Files.createDirectories(t);
                else Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
}
