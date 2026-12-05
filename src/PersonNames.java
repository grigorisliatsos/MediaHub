import java.text.Normalizer;
import java.util.*;

/**
 * Αναγνώριση παραλλαγών του ίδιου ονόματος ατόμου, ώστε να μη δημιουργούνται διπλά πρόσωπα.
 *
 * Θεωρούνται ίδια ή «πιθανώς ίδια»:
 *   «J.R.R. Tolkien», «J. R. R. Tolkien», «jrr tolkien»   (στίξη, κενά, πεζά/κεφαλαία, τόνοι)
 *   «Tolkien» και «J.R.R. Tolkien»                          (μόνο επώνυμο)
 *   «John Ronald Reuel Tolkien» και «J.R.R. Tolkien»        (αρχικά)
 *   «Tolkein» και «Tolkien»                                 (μικρό τυπογραφικό λάθος)
 *   «Tolkien, J.R.R.» / «Tolkien J.R.R.»                    (αντεστραμμένη σειρά)
 */
final class PersonNames {

    private PersonNames() {}

    /** Κλειδί σύγκρισης: χωρίς τόνους/στίξη, πεζά, και τα συνεχόμενα αρχικά ενωμένα («j r r» -> «jrr»). */
    static String key(String name) {
        if (name == null) return "";
        String s = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replace('ς', 'σ');
        s = s.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
        if (s.isEmpty()) return "";
        List<String> out = new ArrayList<>();
        StringBuilder initials = new StringBuilder();
        for (String t : s.split(" ")) {
            if (t.length() == 1) { initials.append(t); continue; }
            if (initials.length() > 0) { out.add(initials.toString()); initials.setLength(0); }
            out.add(t);
        }
        if (initials.length() > 0) out.add(initials.toString());
        return String.join(" ", out);
    }

    /** Ίδιο άτομο με σιγουριά (διαφέρουν μόνο σε στίξη, κενά, πεζά/κεφαλαία, τόνους). */
    static boolean same(String a, String b) {
        String ka = key(a);
        return !ka.isEmpty() && ka.equals(key(b));
    }

    /** Πιθανώς το ίδιο άτομο: χρησιμοποιείται για πρόταση προς τον χρήστη, ποτέ για αυτόματη αλλαγή. */
    static boolean similar(String a, String b) {
        String ka = key(a), kb = key(b);
        if (ka.isEmpty() || kb.isEmpty()) return false;
        if (ka.equals(kb)) return true;
        List<String> ta = Arrays.asList(ka.split(" ")), tb = Arrays.asList(kb.split(" "));

        // αντεστραμμένη σειρά («Tolkien J.R.R.»)
        List<String> sa = new ArrayList<>(ta), sb = new ArrayList<>(tb);
        Collections.sort(sa); Collections.sort(sb);
        if (sa.equals(sb)) return true;
        if (ta.size() > 1 && tb.size() > 1 && ta.get(0).equals(tb.get(tb.size() - 1)) && tb.get(0).equals(ta.get(ta.size() - 1))) {
            List<String> ra = new ArrayList<>(ta); Collections.rotate(ra, -1);
            if (namesCompatible(ra, tb)) return true;
        }
        if (namesCompatible(ta, tb)) return true;

        // μικρό τυπογραφικό λάθος σε όλο το όνομα
        int len = Math.max(ka.length(), kb.length());
        int d = distance(ka, kb);
        return (len >= 6 && d <= 1) || (len >= 10 && d <= 2);
    }

    // Ίδιο (ή σχεδόν ίδιο) επώνυμο και συμβατά μικρά ονόματα/αρχικά.
    private static boolean namesCompatible(List<String> ta, List<String> tb) {
        String la = ta.get(ta.size() - 1), lb = tb.get(tb.size() - 1);
        boolean sameLast = la.equals(lb) || (Math.min(la.length(), lb.length()) >= 5 && distance(la, lb) <= 1);
        if (!sameLast) return false;
        List<String> fa = ta.subList(0, ta.size() - 1), fb = tb.subList(0, tb.size() - 1);
        if (fa.isEmpty() || fb.isEmpty()) return la.length() >= 4;      // μόνο επώνυμο στο ένα από τα δύο
        String ja = String.join("", fa), jb = String.join("", fb);
        if (prefixRelated(ja, jb)) return true;
        // αρχικά απέναντι σε ολόκληρα ονόματα («J.R.R.» / «John Ronald Reuel», «J.» / «John»)
        return isInitials(fa) && initials(fb).startsWith(initials(fa))
                || isInitials(fb) && initials(fa).startsWith(initials(fb));
    }

    private static boolean prefixRelated(String x, String y) {
        return !x.isEmpty() && !y.isEmpty() && (x.startsWith(y) || y.startsWith(x));
    }

    private static String initials(List<String> tokens) {
        StringBuilder sb = new StringBuilder();
        for (String t : tokens) sb.append(isInitialsToken(t) ? t : t.substring(0, 1));
        return sb.toString();
    }

    // «jrr», «ea» (ενωμένα αρχικά από «J.R.R.», «E.A.»)
    private static boolean isInitialsToken(String t) {
        return t.length() <= 3;
    }

    private static boolean isInitials(List<String> tokens) {
        for (String t : tokens) if (!isInitialsToken(t)) return false;
        return true;
    }

    /** Απόσταση επεξεργασίας με μετάθεση γειτονικών γραμμάτων («ei» <-> «ie» μετράει 1). */
    static int distance(String a, String b) {
        int n = a.length(), m = b.length();
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++)
            for (int j = 1; j <= m; j++) {
                int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + c);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1))
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
            }
        return d[n][m];
    }

    /** Όλα τα ονόματα ατόμων των καταχωρήσεων (με τη γραφή που εμφανίζεται πιο συχνά) και πόσες φορές υπάρχουν. */
    static Map<String, Integer> known(Collection<MediaItem> items, MediaItem skip) {
        Map<String, Map<String, Integer>> byKey = new LinkedHashMap<>();
        for (MediaItem i : items) {
            if (i == skip) continue;
            for (String n : namesOf(i))
                byKey.computeIfAbsent(Main.norm(n), k -> new LinkedHashMap<>()).merge(n, 1, Integer::sum);
        }
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Map<String, Integer> spellings : byKey.values()) {
            String best = null; int total = 0, max = -1;
            for (Map.Entry<String, Integer> e : spellings.entrySet()) {
                total += e.getValue();
                if (e.getValue() > max) { max = e.getValue(); best = e.getKey(); }
            }
            out.put(best, total);
        }
        return out;
    }

    static List<String> namesOf(MediaItem i) {
        List<String> all = new ArrayList<>();
        if (i instanceof Movie m) { all.addAll(Main.splitNames(m.getDirector())); all.addAll(Main.splitNames(m.getActors())); }
        else if (i instanceof Series s) all.addAll(Main.splitNames(s.getActors()));
        else if (i instanceof Book b) all.addAll(Main.splitNames(b.getAuthor()));
        else if (i instanceof VideoGame g) all.addAll(Main.splitNames(g.getDeveloper()));
        return all;
    }

    /**
     * Το υπάρχον όνομα που μάλλον εννοεί ο χρήστης, ή null αν δεν βρεθεί κάποιο
     * (ή αν το όνομα υπάρχει ήδη αυτούσιο). Προτιμάται το πιο σίγουρο και, μετά, το πιο συχνό.
     */
    static String suggestion(String typed, Map<String, Integer> known) {
        String nt = Main.norm(typed);
        if (nt.isEmpty()) return null;
        for (String k : known.keySet()) if (Main.norm(k).equals(nt)) return null;
        String best = null; int bestScore = -1;
        for (Map.Entry<String, Integer> e : known.entrySet()) {
            String k = e.getKey();
            int score;
            if (same(typed, k)) score = 2_000_000;
            else if (similar(typed, k)) score = 1_000_000;
            else continue;
            score += e.getValue() * 100 + Math.min(99, k.length());     // πιο συχνό, μετά το πιο πλήρες
            if (score > bestScore) { bestScore = score; best = k; }
        }
        return best;
    }

    /** Αντικαθιστά σε μια λίστα ονομάτων («A, B, C») το from με το to, χωρίς να αφήσει διπλά. */
    static String replaceIn(String csv, String from, String to) {
        String nf = Main.norm(from);
        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        for (String n : Main.splitNames(csv)) {
            String v = Main.norm(n).equals(nf) ? to : n;
            out.putIfAbsent(Main.norm(v), v);
        }
        return String.join(", ", out.values());
    }

    /** Γράφει το from ως to σε όλα τα πεδία ατόμων της καταχώρησης. Επιστρέφει αν άλλαξε κάτι. */
    static boolean rename(MediaItem i, String from, String to) {
        if (i instanceof Movie m) {
            String d = replaceIn(m.getDirector(), from, to), a = replaceIn(m.getActors(), from, to);
            boolean ch = !d.equals(m.getDirector()) || !a.equals(m.getActors());
            if (ch) { m.setDirector(d); m.setActors(a); }
            return ch;
        } else if (i instanceof Series s) {
            String a = replaceIn(s.getActors(), from, to);
            if (a.equals(s.getActors())) return false;
            s.setActors(a); return true;
        } else if (i instanceof Book b) {
            String a = replaceIn(b.getAuthor(), from, to);
            if (a.equals(b.getAuthor())) return false;
            b.setAuthor(a); return true;
        } else if (i instanceof VideoGame g) {
            String a = replaceIn(g.getDeveloper(), from, to);
            if (a.equals(g.getDeveloper())) return false;
            g.setDeveloper(a); return true;
        }
        return false;
    }
}
