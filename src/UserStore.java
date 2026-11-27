import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.*;

/**
 * Χρήστες της εφαρμογής (τοπικά προφίλ στον ίδιο υπολογιστή).
 *
 * Κάθε χρήστης έχει δική του συλλογή, πρόσωπα, λίστες, εικόνες και προσωπικές ρυθμίσεις.
 * Η λίστα χρηστών ζει στο mediahub_users.json μέσα στον φάκελο δεδομένων (base).
 *
 * Συμβατότητα με τα παλιά δεδομένα: ο πρώτος, «κύριος» χρήστης (id = "main") χρησιμοποιεί
 * τα αρχεία ΑΚΡΙΒΩΣ εκεί που ήταν πάντα (base/mediahub_collection.json κ.λπ.), οπότε δεν
 * χρειάζεται καμία μεταφορά. Οι επόμενοι χρήστες παίρνουν τον δικό τους υποφάκελο:
 * base/mediahub_users/&lt;id&gt;/.
 *
 * Κωδικοί: δεν αποθηκεύονται ποτέ ως κείμενο. Κρατάμε μόνο τυχαίο salt + PBKDF2-SHA256 hash
 * (120.000 επαναλήψεις). Προσοχή: ο κωδικός «κλειδώνει» την είσοδο στην εφαρμογή, ΔΕΝ
 * κρυπτογραφεί τα αρχεία — όποιος ανοίξει τον φάκελο με άλλο πρόγραμμα τα διαβάζει.
 */
public class UserStore {

    public static final String MAIN_ID = "main";
    static final String USERS_FILE = "mediahub_users.json";
    static final String USERS_DIR  = "mediahub_users";
    private static final int ITERATIONS = 120_000;

    public static final class User {
        private final String id;
        private String name;
        private String salt = "";   // Base64· κενο = χωρις κωδικο
        private String hash = "";
        private int color;          // δεικτης στο Theme.ACCENTS (χρωμα avatar)

        User(String id, String name, int color) { this.id = id; this.name = name.trim(); this.color = color; }

        public String getId()      { return id; }
        public String getName()    { return name; }
        public int getColor()      { return color; }
        public boolean isMain()    { return MAIN_ID.equals(id); }
        public boolean hasPassword() { return !hash.isEmpty(); }
    }

    private final File base;
    private final List<User> users = new ArrayList<>();
    private String lastUserId = MAIN_ID;

    public UserStore(File base) {
        this.base = base;
        load();
        if (users.isEmpty()) users.add(new User(MAIN_ID, defaultMainName(), 0));
    }

    private static String defaultMainName() {
        String n = System.getProperty("user.name", "").trim();
        if (n.isEmpty()) return "Κύριος χρήστης";
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    // ── Ερωτηματα ────────────────────────────────────────────────────────────
    public List<User> all() { return Collections.unmodifiableList(users); }
    public User get(String id) { for (User u : users) if (u.id.equals(id)) return u; return null; }
    public User main() { return get(MAIN_ID); }
    public User lastUser() { User u = get(lastUserId); return u == null ? main() : u; }

    /** Χρειαζεται οθονη εισοδου; Οχι αν υπαρχει ενας μονο χρηστης χωρις κωδικο. */
    public boolean needsLogin() { return users.size() > 1 || users.get(0).hasPassword(); }

    public boolean nameTaken(String name, User except) {
        String k = PersonStore.key(name);
        for (User u : users) if (u != except && PersonStore.key(u.name).equals(k)) return true;
        return false;
    }

    /** Ο φακελος δεδομενων του χρηστη: ο ιδιος ο base για τον κυριο, υποφακελος για τους αλλους. */
    public File dataDirOf(User u) {
        return u.isMain() ? base : new File(new File(base, USERS_DIR), u.id);
    }

    // ── Αλλαγες ──────────────────────────────────────────────────────────────
    public User add(String name, char[] password) throws IOException {
        String id = "u" + Long.toString(System.currentTimeMillis(), 36);
        User u = new User(id, name, users.size() % Theme.ACCENTS.length);
        if (password != null && password.length > 0) setPassword(u, password);
        Files.createDirectories(dataDirOf(u).toPath());
        users.add(u);
        save();
        return u;
    }

    public void rename(User u, String name) { u.name = name.trim(); save(); }

    public void setColor(User u, int color) { u.color = color; save(); }

    /** Ορίζει/αλλάζει κωδικό· κενός ή null = αφαίρεση κωδικού. */
    public void setPassword(User u, char[] password) {
        if (password == null || password.length == 0) { u.salt = ""; u.hash = ""; }
        else {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            u.salt = Base64.getEncoder().encodeToString(salt);
            u.hash = Base64.getEncoder().encodeToString(pbkdf2(password, salt));
        }
        save();
    }

    public boolean checkPassword(User u, char[] password) {
        if (!u.hasPassword()) return true;
        if (password == null) return false;
        byte[] expected = Base64.getDecoder().decode(u.hash);
        byte[] actual = pbkdf2(password, Base64.getDecoder().decode(u.salt));
        return MessageDigest.isEqual(expected, actual);   // συγκριση σταθερου χρονου
    }

    /**
     * Αφαιρεί τον χρήστη. Ο φάκελός του ΔΕΝ σβήνεται: μετονομάζεται σε _deleted_..., ώστε μια
     * βιαστική διαγραφή να μπορεί να αναιρεθεί με το χέρι. Ο κύριος χρήστης δεν διαγράφεται.
     */
    public void remove(User u) throws IOException {
        if (u.isMain()) throw new IllegalArgumentException("Ο κύριος χρήστης δεν διαγράφεται");
        File dir = dataDirOf(u);
        if (dir.exists()) {
            File dst = new File(dir.getParentFile(), "_deleted_" + u.id + "_" + LocalDate.now());
            Files.move(dir.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        users.remove(u);
        if (lastUserId.equals(u.id)) lastUserId = MAIN_ID;
        save();
    }

    public void setLastUser(User u) {
        if (u == null || u.id.equals(lastUserId)) return;
        lastUserId = u.id;
        save();
    }

    private static byte[] pbkdf2(char[] password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, 256);
            try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
            finally { spec.clearPassword(); }
        } catch (Exception ex) {
            throw new IllegalStateException("PBKDF2 δεν είναι διαθέσιμο", ex);
        }
    }

    // ── Αρχειο ───────────────────────────────────────────────────────────────
    private File file() { return new File(base, USERS_FILE); }

    public void save() {
        StringBuilder sb = new StringBuilder("{\n  \"last\": \"").append(JsonCodec.escapeJson(lastUserId)).append("\",\n  \"users\": [\n");
        for (int i = 0; i < users.size(); i++) {
            User u = users.get(i);
            sb.append("    { \"id\": \"").append(JsonCodec.escapeJson(u.id))
              .append("\", \"name\": \"").append(JsonCodec.escapeJson(u.name))
              .append("\", \"color\": ").append(u.color)
              .append(", \"salt\": \"").append(u.salt)
              .append("\", \"hash\": \"").append(u.hash).append("\" }");
            if (i < users.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("  ]\n}\n");
        try {
            Path target = file().toPath();
            Path tmp = target.resolveSibling(USERS_FILE + ".tmp");
            Files.writeString(tmp, sb.toString(), StandardCharsets.UTF_8);
            try { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException ex) {
            System.err.println("UserStore.save failed: " + ex.getMessage());
        }
    }

    private void load() {
        File f = file();
        if (!f.exists()) return;
        try {
            Object root = JsonCodec.parseRaw(Files.readString(f.toPath(), StandardCharsets.UTF_8));
            if (!(root instanceof Map<?, ?> m)) return;
            Object last = m.get("last");
            if (last != null) lastUserId = last.toString();
            if (!(m.get("users") instanceof List<?> arr)) return;
            for (Object o : arr) {
                if (!(o instanceof Map<?, ?> um)) continue;
                Object id = um.get("id"), name = um.get("name");
                if (id == null || name == null || id.toString().isBlank() || get(id.toString()) != null) continue;
                int color = um.get("color") instanceof Number n ? n.intValue() : 0;
                User u = new User(id.toString(), name.toString(), color);
                Object s = um.get("salt"), h = um.get("hash");
                u.salt = s == null ? "" : s.toString();
                u.hash = h == null ? "" : h.toString();
                if (u.salt.isEmpty() || u.hash.isEmpty()) { u.salt = ""; u.hash = ""; }
                users.add(u);
            }
            // Ο κυριος χρηστης πρεπει παντα να υπαρχει (και πρωτος), αλλιως χανεται η παλια συλλογη
            User mainU = get(MAIN_ID);
            if (mainU == null) users.add(0, new User(MAIN_ID, defaultMainName(), 0));
            else if (users.indexOf(mainU) != 0) { users.remove(mainU); users.add(0, mainU); }
        } catch (Exception ex) {
            // Κατεστραμμενο αρχειο: κρατα αντιγραφο, και συνεχισε με τον κυριο χρηστη
            System.err.println("UserStore.load failed: " + ex.getMessage());
            users.clear();
            try { Files.copy(f.toPath(), new File(f.getPath() + ".bak").toPath(), StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException ignored) {}
        }
    }
}
