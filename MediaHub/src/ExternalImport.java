import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.*;

/**
 * Εισαγωγή συλλογής από τις εξαγωγές του Letterboxd (ταινίες) και του Goodreads (βιβλία).
 *
 * Letterboxd: Settings → Data → Export your data. Δίνει ένα .zip με αρχεία
 *   watched.csv, ratings.csv, diary.csv, watchlist.csv, reviews.csv.
 *   Δεχόμαστε είτε όλο το .zip είτε ένα μεμονωμένο από αυτά τα .csv.
 * Goodreads: My Books → Import and export → Export Library. Δίνει το
 *   goodreads_library_export.csv.
 *
 * Καμία εξάρτηση από Swing — επιστρέφει απλώς λίστα από MediaItem.
 */
public final class ExternalImport {
    private ExternalImport() {}

    // ── Letterboxd ───────────────────────────────────────────────────────────

    public static List<MediaItem> letterboxd(File file) throws IOException {
        Map<String, String> csvByName = new LinkedHashMap<>();
        if (file.getName().toLowerCase().endsWith(".zip")) {
            try (ZipInputStream zin = new ZipInputStream(new FileInputStream(file), StandardCharsets.UTF_8)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName().replace('\\', '/');
                    if (n.contains("/")) continue;            // μόνο τα αρχεία της ρίζας (όχι likes/, deleted/ κ.λπ.)
                    if (!n.toLowerCase().endsWith(".csv")) continue;
                    csvByName.put(n.toLowerCase(), new String(zin.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        } else {
            csvByName.put(file.getName().toLowerCase(), Files.readString(file.toPath(), StandardCharsets.UTF_8));
        }

        Map<String, Movie> movies = new LinkedHashMap<>();
        // Σειρά: πρώτα watchlist (εκκρεμεί), μετά ό,τι δείχνει ότι είδαμε την ταινία — αυτά υπερισχύουν.
        List<String> order = new ArrayList<>(csvByName.keySet());
        order.sort(Comparator.comparingInt(ExternalImport::letterboxdRank));
        for (String name : order) {
            List<Map<String, String>> rows = CsvReader.readMaps(csvByName.get(name));
            boolean watchlist = name.contains("watchlist");
            for (Map<String, String> r : rows) {
                String title = r.getOrDefault("Name", "").trim();
                if (title.isEmpty()) continue;
                int year = parseInt(r.get("Year"));
                String key = key(title, year);
                Movie m = movies.computeIfAbsent(key, k -> {
                    Movie x = new Movie(title, year, "", "", "");
                    x.setStatusKey(watchlist ? "pending" : "completed");
                    return x;
                });
                if (!watchlist) m.setStatusKey("completed");

                String rating = r.get("Rating");
                if (rating != null && !rating.isBlank()) {
                    try { m.setRating((int) Math.round(Double.parseDouble(rating.trim()))); } catch (NumberFormatException ignored) {}
                }
                // Μόνο το diary έχει πραγματική ημερομηνία παρακολούθησης· το «Date» των
                // υπόλοιπων αρχείων είναι η ημερομηνία καταγραφής στο Letterboxd.
                String d = isoToGreek(r.get("Watched Date"));
                if (!d.isEmpty() && laterThan(d, m.getWatchDate())) m.setWatchDate(d);
                String tags = r.get("Tags");
                if (tags != null) for (String t : tags.split(",")) m.addTag(t);
                String review = r.get("Review");
                if (review != null && !review.isBlank() && m.getNotes().isEmpty()) m.setNotes(cleanHtml(review));
            }
        }
        return new ArrayList<>(movies.values());
    }

    private static int letterboxdRank(String fileName) {
        if (fileName.contains("watchlist")) return 0;
        if (fileName.startsWith("watched")) return 1;
        if (fileName.startsWith("ratings")) return 2;
        if (fileName.startsWith("diary"))   return 3;
        if (fileName.startsWith("reviews")) return 4;
        return 9;   // άγνωστα αρχεία: μετά απ' όλα (π.χ. profile.csv, που αγνοείται γιατί δεν έχει «Name»)
    }

    // ── Goodreads ────────────────────────────────────────────────────────────

    public static List<MediaItem> goodreads(File file) throws IOException {
        List<Map<String, String>> rows = CsvReader.readMaps(Files.readString(file.toPath(), StandardCharsets.UTF_8));
        List<MediaItem> out = new ArrayList<>();
        for (Map<String, String> r : rows) {
            String title = r.getOrDefault("Title", "").trim();
            if (title.isEmpty()) continue;
            int year = parseInt(r.get("Original Publication Year"));
            if (year == 0) year = parseInt(r.get("Year Published"));
            Book b = new Book(title, year, "", r.getOrDefault("Author", "").trim(), parseInt(r.get("Number of Pages")));
            b.setPublisher(r.getOrDefault("Publisher", ""));
            b.setRating(parseInt(r.get("My Rating")));

            String shelf = r.getOrDefault("Exclusive Shelf", "").trim();
            switch (shelf) {
                case "read"              -> b.setStatusKey("completed");
                case "currently-reading" -> b.setStatusKey("in_progress");
                case "to-read"           -> b.setStatusKey("pending");
                default                  -> b.setStatusKey("");
            }
            String dateRead = slashToGreek(r.get("Date Read"));
            if (!dateRead.isEmpty()) { b.setEndDate(dateRead); b.setStatusKey("completed"); }

            String shelves = r.getOrDefault("Bookshelves", "");
            for (String t : shelves.split(",")) {
                String s = t.trim();
                if (!s.isEmpty() && !s.equals(shelf) && !s.equals("read") && !s.equals("to-read") && !s.equals("currently-reading"))
                    b.addTag(s);
            }
            String review = r.getOrDefault("My Review", "");
            if (!review.isBlank()) b.setNotes(cleanHtml(review));
            out.add(b);
        }
        return out;
    }

    // ── Βοηθητικά ────────────────────────────────────────────────────────────

    /** Κλειδί σύγκρισης για διπλότυπα: τίτλος χωρίς τόνους/κεφαλαία + έτος. */
    public static String key(String title, int year) {
        String t = Normalizer.normalize(title == null ? "" : title, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
        return t + "|" + year;
    }

    static int parseInt(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.isEmpty()) return 0;
        try { return (int) Math.round(Double.parseDouble(s)); } catch (NumberFormatException e) { return 0; }
    }

    /** 2024-03-09 → 09/03/2024 */
    static String isoToGreek(String iso) {
        if (iso == null) return "";
        String[] p = iso.trim().split("-");
        if (p.length != 3 || p[0].length() != 4) return "";
        return pad(p[2]) + "/" + pad(p[1]) + "/" + p[0];
    }

    /** 2024/03/09 → 09/03/2024 (μορφή Goodreads) */
    static String slashToGreek(String s) {
        if (s == null) return "";
        String[] p = s.trim().split("/");
        if (p.length != 3 || p[0].length() != 4) return "";
        return pad(p[2]) + "/" + pad(p[1]) + "/" + p[0];
    }

    private static String pad(String x) { x = x.trim(); return x.length() == 1 ? "0" + x : x; }

    /** true αν η ημερομηνία a (dd/MM/yyyy) είναι μεταγενέστερη από τη b (ή η b είναι κενή). */
    private static boolean laterThan(String a, String b) {
        if (b == null || b.isEmpty()) return true;
        return sortable(a).compareTo(sortable(b)) > 0;
    }
    private static String sortable(String d) {
        String[] p = d.split("/");
        return p.length == 3 ? p[2] + p[1] + p[0] : d;
    }

    private static String cleanHtml(String s) {
        return s.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("<[^>]+>", "").trim();
    }

    // ── CSV με υποστήριξη πεδίων σε εισαγωγικά που περιέχουν κόμματα / αλλαγές γραμμής ──
    static final class CsvReader {
        static List<List<String>> read(String text) {
            List<List<String>> rows = new ArrayList<>();
            List<String> row = new ArrayList<>();
            StringBuilder cell = new StringBuilder();
            boolean inQuotes = false;
            if (!text.isEmpty() && text.charAt(0) == '﻿') text = text.substring(1);   // BOM
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (inQuotes) {
                    if (c == '"') {
                        if (i + 1 < text.length() && text.charAt(i + 1) == '"') { cell.append('"'); i++; }
                        else inQuotes = false;
                    } else cell.append(c);
                } else {
                    if (c == '"') inQuotes = true;
                    else if (c == ',') { row.add(cell.toString()); cell.setLength(0); }
                    else if (c == '\n' || c == '\r') {
                        if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                        row.add(cell.toString()); cell.setLength(0);
                        if (!(row.size() == 1 && row.get(0).isEmpty())) rows.add(row);
                        row = new ArrayList<>();
                    } else cell.append(c);
                }
            }
            if (cell.length() > 0 || !row.isEmpty()) { row.add(cell.toString()); rows.add(row); }
            return rows;
        }

        /** Πρώτη γραμμή = επικεφαλίδες. Οι τιμές «="0451524934"» του Goodreads καθαρίζονται. */
        static List<Map<String, String>> readMaps(String text) {
            List<List<String>> rows = read(text);
            List<Map<String, String>> out = new ArrayList<>();
            if (rows.isEmpty()) return out;
            List<String> head = rows.get(0);
            for (int r = 1; r < rows.size(); r++) {
                Map<String, String> m = new LinkedHashMap<>();
                List<String> row = rows.get(r);
                for (int c = 0; c < head.size(); c++) {
                    String v = c < row.size() ? row.get(c) : "";
                    if (v.startsWith("=\"") && v.endsWith("\"")) v = v.substring(2, v.length() - 1);
                    m.put(head.get(c).trim(), v);
                }
                out.add(m);
            }
            return out;
        }
    }
}
