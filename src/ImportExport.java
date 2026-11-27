import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Εισαγωγή / εξαγωγή: αρχεία JSON και CSV της εφαρμογής, καθώς και εισαγωγή από Letterboxd
 * και Goodreads. Η μορφή CSV (με κωδικοποίηση σημειώσεων/ετικετών) ζει εδώ.
 */
final class ImportExport {

    private final Main app;

    ImportExport(Main app) { this.app = app; }

    void saveToFile() {
        JFileChooser fc=new JFileChooser(); fc.setDialogTitle("Εξαγωγή συλλογής (JSON)");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("JSON αρχείο","json"));
        fc.setSelectedFile(new File("collection.json"));
        if (fc.showSaveDialog(app)!=JFileChooser.APPROVE_OPTION) return;
        File f=fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".json"))
            f=new File(f.getParentFile(), f.getName()+".json");
        try {
            Files.writeString(f.toPath(), app.collectionToJson(), StandardCharsets.UTF_8);
            app.showToast("Αποθηκεύτηκε: "+f.getName(), true);
        } catch (IOException ex) { app.showToast("Σφάλμα αποθήκευσης!", false); }
    }

    void loadFromFile() {
        JFileChooser fc=new JFileChooser(); fc.setDialogTitle("Φόρτωση / Εισαγωγή συλλογής");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("JSON ή CSV","json","csv"));
        if (fc.showOpenDialog(app)!=JFileChooser.APPROVE_OPTION) return;
        File f=fc.getSelectedFile();
        try {
            app.pushUndo();   // ωστε μια κατα λαθος εισαγωγη να αναιρειται
            int loaded;
            if (f.getName().toLowerCase().endsWith(".json"))
                loaded = app.importJsonText(Files.readString(f.toPath(), StandardCharsets.UTF_8));
            else
                loaded = importCsvLines(Files.readAllLines(f.toPath(), StandardCharsets.UTF_8));
            app.refreshList();
            app.showToast("Φορτώθηκαν "+loaded+" εγγραφές!", true);
        } catch (Exception ex) { app.showToast("Σφάλμα: "+ex.getMessage(), false); }
    }

    // ── CSV import (για παλια αρχεια / χειροκινητη εισαγωγη) ───────────────────
    int importCsvLines(List<String> lines) {
        int loaded = 0;
        for (int idx=1; idx<lines.size(); idx++) {
            String line=lines.get(idx).trim(); if (line.isEmpty()) continue;
            MediaItem it = csvToItem(parseCsvLine(line));
            if (it != null) { app.collection.add(it); loaded++; }
        }
        return loaded;
    }
    MediaItem csvToItem(String[] p) {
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
    static String[] parseCsvLine(String line) {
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
    static String encodeNotes(String s) {
        if (s == null) return "";
        return s.replace("\r\n","\u2028").replace("\n","\u2028").replace("\r","\u2028");
    }

    static String decodeNotes(String s) {
        if (s == null) return "";
        return s.replace("\u2028","\n");
    }

    // Μέθοδος διαφυγής χαρακτήρων για ασφαλή εγγραφή σε CSV
    static String escapeCsv(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    // Ετικετες: μετατροπη μεταξυ κειμενου (χωρισμενο με κομμα) και λιστας
    static List<String> parseTags(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String t : text.split(",")) {
            String s = t.trim();
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        return out;
    }
    static String tagsToString(List<String> tags) {
        return tags == null ? "" : String.join(", ", tags);
    }

    // ── Εισαγωγη απο Letterboxd / Goodreads ───────────────────────────────────
    void importLetterboxd() {
        JFileChooser fc = new JFileChooser(); fc.setDialogTitle("Εισαγωγή από Letterboxd");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("Εξαγωγή Letterboxd (.zip ή .csv)", "zip", "csv"));
        if (fc.showOpenDialog(app) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        runImport("Letterboxd", () -> ExternalImport.letterboxd(f));
    }
    void importGoodreads() {
        JFileChooser fc = new JFileChooser(); fc.setDialogTitle("Εισαγωγή από Goodreads");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("goodreads_library_export.csv", "csv"));
        if (fc.showOpenDialog(app) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        runImport("Goodreads", () -> ExternalImport.goodreads(f));
    }

    interface ImportJob { List<MediaItem> run() throws IOException; }

    // Κοινη διαδικασια: αναγνωση στο παρασκηνιο, παραλειψη διπλοτυπων, μια αναιρεση για ολη την εισαγωγη
    void runImport(String source, ImportJob job) {
        app.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<List<MediaItem>, Void>() {
            @Override protected List<MediaItem> doInBackground() throws Exception { return job.run(); }
            @Override protected void done() {
                app.setCursor(Cursor.getDefaultCursor());
                List<MediaItem> items;
                try { items = get(); }
                catch (Exception ex) {
                    Throwable c = ex.getCause() == null ? ex : ex.getCause();
                    JOptionPane.showMessageDialog(app, "Δεν ήταν δυνατή η ανάγνωση του αρχείου:\n" + c.getMessage(),
                            "Εισαγωγή από " + source, JOptionPane.ERROR_MESSAGE);
                    return;
                }
                if (items.isEmpty()) {
                    JOptionPane.showMessageDialog(app, "Δεν βρέθηκαν εγγραφές στο αρχείο.\nΒεβαιώσου ότι διάλεξες την εξαγωγή του " + source + ".",
                            "Εισαγωγή από " + source, JOptionPane.WARNING_MESSAGE);
                    return;
                }
                Set<String> existing = new HashSet<>();
                for (MediaItem i : app.collection) existing.add(Fmt.typeKey(i) + "#" + ExternalImport.key(i.getTitle(), i.getYear()));
                List<MediaItem> fresh = new ArrayList<>();
                for (MediaItem i : items) {
                    String k = Fmt.typeKey(i) + "#" + ExternalImport.key(i.getTitle(), i.getYear());
                    if (existing.add(k)) fresh.add(i);
                }
                int skipped = items.size() - fresh.size();
                String msg = "Βρέθηκαν " + items.size() + " εγγραφές."
                        + (skipped > 0 ? "\n" + skipped + " υπάρχουν ήδη στη συλλογή και θα παραλειφθούν." : "")
                        + "\n\nΝα προστεθούν " + fresh.size() + " νέες καταχωρήσεις;";
                if (fresh.isEmpty()) { JOptionPane.showMessageDialog(app, "Όλες οι εγγραφές υπάρχουν ήδη στη συλλογή.",
                        "Εισαγωγή από " + source, JOptionPane.INFORMATION_MESSAGE); return; }
                int c = JOptionPane.showConfirmDialog(app, msg, "Εισαγωγή από " + source, JOptionPane.OK_CANCEL_OPTION);
                if (c != JOptionPane.OK_OPTION) return;
                app.pushUndo();
                long now = System.currentTimeMillis();
                for (int k = 0; k < fresh.size(); k++) fresh.get(k).setAdded(now - k);   // σταθερη σειρα στο «Προσφατα»
                app.collection.addAll(fresh);
                app.refreshList();
                app.showToast("Προστέθηκαν " + fresh.size() + " καταχωρήσεις από " + source + " — Ctrl+Z για αναίρεση", true);
            }
        }.execute();
    }
}
