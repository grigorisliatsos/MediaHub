import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.*;

/**
 * Κυλιόμενα αντίγραφα ασφαλείας του αρχείου συλλογής.
 *
 * Μία φορά σε κάθε εκκίνηση (πριν από την πρώτη αποθήκευση) αντιγράφει το
 * τρέχον JSON σε φάκελο αντιγράφων με χρονοσφραγίδα στο όνομα, και κρατά μόνο
 * τα {@code keep} πιο πρόσφατα. Έτσι, ακόμη κι αν μια αυτόματη αποθήκευση
 * γράψει κάτι λάθος, η προηγούμενη κατάσταση υπάρχει.
 */
public final class Backups {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter SHOW  = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String PREFIX = "collection_";

    private final File dir;
    private final int keep;

    public Backups(File dir, int keep) { this.dir = dir; this.keep = keep; }

    public File getDir() { return dir; }

    /** Αντιγράφει το source στον φάκελο αντιγράφων και σβήνει τα παλαιότερα. */
    public void snapshot(File source) {
        if (source == null || !source.exists() || source.length() == 0) return;
        try {
            Files.createDirectories(dir.toPath());
            File dst = new File(dir, PREFIX + LocalDateTime.now().format(STAMP) + ".json");
            Files.copy(source.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
            List<File> all = list();
            for (int i = keep; i < all.size(); i++) all.get(i).delete();
        } catch (IOException ex) {
            System.err.println("Backup failed: " + ex.getMessage());
        }
    }

    /** Όλα τα αντίγραφα, νεότερο πρώτο. */
    public List<File> list() {
        File[] files = dir.listFiles((d, n) -> n.startsWith(PREFIX) && n.endsWith(".json"));
        if (files == null) return new ArrayList<>();
        return Arrays.stream(files)
                .sorted(Comparator.comparing(File::getName).reversed())
                .collect(Collectors.toList());
    }

    /** Φιλική ετικέτα για ένα αρχείο αντιγράφου, π.χ. «20/11/2026 18:45». */
    public static String label(File f) {
        String n = f.getName();
        try {
            String stamp = n.substring(PREFIX.length(), n.length() - ".json".length());
            return LocalDateTime.parse(stamp, STAMP).format(SHOW);
        } catch (Exception e) {
            return n;
        }
    }
}
