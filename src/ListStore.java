import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Προσωπικές λίστες του χρήστη, σε δικό τους αρχείο (mediahub_lists.json):
 *   - «κατάταξη» (rank): διατεταγμένη λίστα, π.χ. «Top 10 ταινίες μου»
 *   - «tier list» (tier): βαθμίδες S/A/B/C/D + όσα δεν έχουν μπει ακόμη σε βαθμίδα
 * Οι καταχωρήσεις αναφέρονται με το σταθερό τους id (MediaItem.getId()).
 */
public class ListStore {

    public static final String[] TIERS = {"S", "A", "B", "C", "D"};

    public static final class UserList {
        public final String id;
        public String name;
        public final String kind;                                   // "rank" | "tier"
        public final List<String> items = new ArrayList<>();        // rank: η σειρα · tier: χωρις βαθμιδα
        public final Map<String, List<String>> tiers = new LinkedHashMap<>();
        UserList(String id, String name, String kind) {
            this.id = id; this.name = name; this.kind = kind;
            for (String t : TIERS) tiers.put(t, new ArrayList<>());
        }
        public boolean isTier() { return "tier".equals(kind); }
        public boolean contains(String itemId) {
            if (items.contains(itemId)) return true;
            for (List<String> l : tiers.values()) if (l.contains(itemId)) return true;
            return false;
        }
        public void remove(String itemId) {
            items.remove(itemId);
            for (List<String> l : tiers.values()) l.remove(itemId);
        }
        public int size() {
            int n = items.size();
            for (List<String> l : tiers.values()) n += l.size();
            return n;
        }
    }

    private File file;
    private final List<UserList> lists = new ArrayList<>();

    public ListStore(File file) { this.file = file; load(); }

    public List<UserList> all() { return lists; }

    public UserList create(String name, boolean tier) {
        UserList l = new UserList(UUID.randomUUID().toString(), name, tier ? "tier" : "rank");
        lists.add(l); save();
        return l;
    }
    public void delete(UserList l) { lists.remove(l); save(); }

    /** Αφαιρεί αναφορές σε καταχωρήσεις που δεν υπάρχουν πια στη συλλογή. */
    public void prune(Set<String> existingIds) {
        boolean changed = false;
        for (UserList l : lists) {
            changed |= l.items.removeIf(id -> !existingIds.contains(id));
            for (List<String> t : l.tiers.values()) changed |= t.removeIf(id -> !existingIds.contains(id));
        }
        if (changed) save();
    }

    public void setFile(File f) { this.file = f; lists.clear(); load(); }

    @SuppressWarnings("unchecked")
    private void load() {
        if (file == null || !file.exists()) return;
        try {
            Object root = JsonCodec.parseRaw(Files.readString(file.toPath(), StandardCharsets.UTF_8));
            if (!(root instanceof List<?> arr)) return;
            for (Object o : arr) {
                if (!(o instanceof Map<?, ?> raw)) continue;
                Map<String, Object> m = (Map<String, Object>) raw;
                UserList l = new UserList(str(m.get("id")), str(m.get("name")), str(m.get("kind")).isEmpty() ? "rank" : str(m.get("kind")));
                if (m.get("items") instanceof List<?> it) for (Object x : it) l.items.add(String.valueOf(x));
                if (m.get("tiers") instanceof Map<?, ?> tm)
                    for (String t : TIERS) if (tm.get(t) instanceof List<?> tl) for (Object x : tl) l.tiers.get(t).add(String.valueOf(x));
                lists.add(l);
            }
        } catch (Exception ex) {
            System.err.println("ListStore load failed: " + ex.getMessage());
        }
    }

    public void save() {
        if (file == null) return;
        StringBuilder b = new StringBuilder("[\n");
        for (int i = 0; i < lists.size(); i++) {
            UserList l = lists.get(i);
            b.append("  {\"id\": \"").append(JsonCodec.escapeJson(l.id)).append("\", \"name\": \"").append(JsonCodec.escapeJson(l.name))
             .append("\", \"kind\": \"").append(l.kind).append("\", \"items\": ").append(arr(l.items)).append(", \"tiers\": {");
            int k = 0;
            for (Map.Entry<String, List<String>> e : l.tiers.entrySet()) {
                b.append("\"").append(e.getKey()).append("\": ").append(arr(e.getValue()));
                if (++k < l.tiers.size()) b.append(", ");
            }
            b.append("}}").append(i < lists.size() - 1 ? ",\n" : "\n");
        }
        b.append("]\n");
        try {
            Path target = file.toPath(), tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.writeString(tmp, b.toString(), StandardCharsets.UTF_8);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            System.err.println("ListStore save failed: " + ex.getMessage());
        }
    }

    private static String arr(List<String> ids) {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < ids.size(); i++) b.append("\"").append(JsonCodec.escapeJson(ids.get(i))).append("\"").append(i < ids.size() - 1 ? ", " : "");
        return b.append("]").toString();
    }
    private static String str(Object o) { return o == null ? "" : o.toString(); }
}
