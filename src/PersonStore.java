import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.Normalizer;
import java.util.*;

/**
 * Προφιλ ατομων (σκηνοθετες, ηθοποιοι, συγγραφεις, developers): φωτογραφια + σημειωσεις.
 *
 * Τα ατομα ΔΕΝ ειναι ξεχωριστη οντοτητα μεσα στα MediaItem — εκει μενουν απλα ονοματα
 * (π.χ. "Leonardo DiCaprio, Tom Hardy"). Εδω κραταμε μονο τα επιπλεον στοιχεια ανα ονομα,
 * σε δικο τους αρχειο (mediahub_people.json), ωστε η μορφη της συλλογης να μην αλλαξει.
 * Κλειδι = κανονικοποιημενο ονομα (πεζα, χωρις τονους) -> «Νόλαν» και «νολαν» ειναι το ιδιο ατομο.
 */
public class PersonStore {

    public static final class Person {
        private String name;
        private String photoPath = "";
        private String bio = "";

        Person(String name) { this.name = name == null ? "" : name.trim(); }

        public String getName()      { return name; }
        public String getPhotoPath() { return photoPath; }
        public String getBio()       { return bio; }
        public void setPhotoPath(String p) { photoPath = p == null ? "" : p.trim(); }
        public void setBio(String b)       { bio = b == null ? "" : b.trim(); }
        boolean isEmpty() { return photoPath.isEmpty() && bio.isEmpty(); }
    }

    private final File file;
    private final Map<String, Person> people = new LinkedHashMap<>();

    public PersonStore(File file) {
        this.file = file;
        load();
    }

    public static String key(String name) {
        if (name == null) return "";
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }

    /** Το προφιλ του ατομου, ή null αν δεν εχει οριστει τιποτα γι' αυτο. */
    public Person get(String name) { return people.get(key(name)); }

    public Person getOrCreate(String name) {
        return people.computeIfAbsent(key(name), k -> new Person(name));
    }

    /**
     * Ενωνει το προφιλ του from στο to (οταν ειναι το ιδιο ατομο γραμμενο αλλιως).
     * Φωτογραφια: κραταμε του to, αλλιως του from. Σημειωσεις: ενωνονται.
     */
    public void merge(String from, String to) {
        Person pf = get(from);
        if (pf == null) return;
        Person pt = getOrCreate(to);
        if (pf == pt) { pt.name = to.trim(); return; }
        if (pt.getPhotoPath().isEmpty()) pt.setPhotoPath(pf.getPhotoPath());
        if (pt.getBio().isEmpty()) pt.setBio(pf.getBio());
        else if (!pf.getBio().isEmpty() && !pt.getBio().contains(pf.getBio())) pt.setBio(pt.getBio() + "\n\n" + pf.getBio());
        people.remove(key(from));
    }

    /** Όλα τα προφίλ (π.χ. για μεταφορά σε άλλο φάκελο δεδομένων). */
    public Collection<Person> all() { return people.values(); }

    public boolean hasPhoto(String name) {
        Person p = get(name);
        return p != null && !p.getPhotoPath().isEmpty();
    }

    public void save() {
        people.values().removeIf(Person::isEmpty);   // μη γεμιζει το αρχειο με αδεια προφιλ
        StringBuilder sb = new StringBuilder("[\n");
        Iterator<Person> it = people.values().iterator();
        while (it.hasNext()) {
            Person p = it.next();
            sb.append("  { \"name\": \"").append(JsonCodec.escapeJson(p.name))
                    .append("\", \"photoPath\": \"").append(JsonCodec.escapeJson(p.photoPath))
                    .append("\", \"bio\": \"").append(JsonCodec.escapeJson(p.bio)).append("\" }");
            if (it.hasNext()) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");
        try {
            Files.writeString(file.toPath(), sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.err.println("PersonStore.save failed: " + ex.getMessage());
        }
    }

    private void load() {
        if (file == null || !file.exists()) return;
        try {
            Object root = JsonCodec.parseRaw(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            if (!(root instanceof List<?> arr)) return;
            for (Object o : arr) {
                if (!(o instanceof Map<?, ?> m)) continue;
                Object n = m.get("name");
                if (n == null || n.toString().isBlank()) continue;
                Person p = getOrCreate(n.toString());
                Object ph = m.get("photoPath"), bio = m.get("bio");
                p.setPhotoPath(ph == null ? "" : ph.toString());
                p.setBio(bio == null ? "" : bio.toString());
            }
        } catch (Exception ex) {
            // Κατεστραμμενο αρχειο: δεν πεταμε τα δεδομενα — το κραταμε ως .bak πριν το ξαναγραψει το save().
            System.err.println("PersonStore.load failed: " + ex.getMessage());
            try {
                Files.copy(file.toPath(), new File(file.getPath() + ".bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {}
        }
    }
}