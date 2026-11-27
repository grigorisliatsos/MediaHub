import java.awt.*;
import java.time.*;
import java.time.format.*;
import java.util.*;

/**
 * Μορφοποίηση και ανάγνωση τιμών για εμφάνιση: ημερομηνίες (dd/MM/yyyy), διάρκειες, αστέρια,
 * ετικέτες τύπου, HTML escaping. Καθαρές συναρτήσεις χωρίς κατάσταση — εύκολες στο test.
 */
final class Fmt {

    private Fmt() {}
    static String typeLabel(MediaItem i) {
        if (i instanceof Movie)     return "Ταινία";
        if (i instanceof Series)    return "Σειρά";
        if (i instanceof Book)      return "Βιβλίο";
        if (i instanceof VideoGame) return "Game";
        return "?";
    }
    static String dateRange(String start, String end) {
        boolean hs = start!=null && !start.isEmpty(), he = end!=null && !end.isEmpty();
        if (!hs && !he) return "";
        if (hs && !he)  return start + "   →   σε εξέλιξη";
        if (!hs)        return "—   →   " + end;
        return start + "   →   " + end;
    }
    static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }

    static String typeKey(MediaItem i) {
        return i instanceof Movie ? "movie" : i instanceof Series ? "series" : i instanceof Book ? "book" : "game";
    }
    static String formatLabel(String key) {
        int i = Arrays.asList(Main.FORMAT_KEYS).indexOf(key);
        return i <= 0 ? "" : Main.FORMAT_LABELS[i];
    }
    // «2 ώρ. 15 λ.» κτλ.
    static String hm(int minutes) {
        if (minutes <= 0) return "";
        int h = minutes / 60, m = minutes % 60;
        return h == 0 ? m + " λεπτά" : m == 0 ? h + (h == 1 ? " ώρα" : " ώρες") : h + " ώρ. " + m + " λ.";
    }
    static String durationText(MediaItem i) {
        if (i instanceof Movie m) return hm(m.getRuntime());
        if (i instanceof Series s) {
            if (s.getEpisodeCount() <= 0 && s.getEpisodeRuntime() <= 0) return "";
            String t = (s.getEpisodeCount() > 0 ? s.getEpisodeCount() + " επεισόδια" : "")
                    + (s.getEpisodeRuntime() > 0 ? (s.getEpisodeCount() > 0 ? " × " : "") + s.getEpisodeRuntime() + "΄" : "");
            int tot = s.getMinutesPerRun();
            return tot > 0 ? t + "  =  " + hm(tot) : t;
        }
        if (i instanceof Book b) return b.getPages() > 0 ? "~" + hm(b.getMinutesPerRun()) + " ανάγνωσης (εκτίμηση)" : "";
        if (i instanceof VideoGame g) return g.getHoursPlayed() > 0 ? g.getHoursPlayed() + " ώρες παιχνιδιού" : "";
        return "";
    }

    static String fmtOrder(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d).replace('.', ','); }

    static int parseIntOrZero(String s) {
        s = s == null ? "" : s.trim();
        return s.isEmpty() ? 0 : Integer.parseInt(s);
    }
    // Επιστρεφει την πρωτη μη-κενη ημερομηνια που δεν ειναι της μορφης dd/MM/yyyy (ή null αν ολες ειναι σωστες)
    static String firstBadDate(String... dates) {
        for (String d : dates) {
            String t = d == null ? "" : d.trim();
            if (t.isEmpty()) continue;
            try { LocalDate.parse(t, DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)); }
            catch (Exception ex) { return t; }
        }
        return null;
    }
    static boolean isImageFile(String name) {
        String n = name.toLowerCase();
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png") || n.endsWith(".gif") || n.endsWith(".bmp");
    }

    static String initials(String title) {
        String[] w = title.trim().split("\\s+");
        if (w.length == 0 || w[0].isEmpty()) return "?";
        String a = w[0].substring(0, 1);
        String b = w.length > 1 && !w[1].isEmpty() && Character.isLetterOrDigit(w[1].charAt(0)) ? w[1].substring(0, 1) : "";
        return (a + b).toUpperCase();
    }
    static int typeIndex(MediaItem i) { return i instanceof Movie ? 0 : i instanceof Series ? 1 : i instanceof Book ? 2 : 3; }

    static long ChronoUnitMonths(YearMonth a, YearMonth b) { return java.time.temporal.ChronoUnit.MONTHS.between(a, b); }

    static LocalDate parseDate(String d) {
        if (d == null || d.trim().isEmpty()) return null;
        try { return LocalDate.parse(d.trim(), DateTimeFormatter.ofPattern("dd/MM/uuuu")); } catch (Exception e) { return null; }
    }
    static String startDateOf(MediaItem i) {
        if (i instanceof Series s) return s.getStartDate();
        if (i instanceof Book b) return b.getStartDate();
        if (i instanceof VideoGame g) return g.getStartDate();
        return "";
    }
    // Ημερομηνια ολοκληρωσης (ταινια: παρακολουθηση) ή null
    static LocalDate completionDate(MediaItem i) {
        if (i instanceof Movie m) return parseDate(m.getWatchDate());
        if (i instanceof Series s) return parseDate(s.getEndDate());
        if (i instanceof Book b) return parseDate(b.getEndDate());
        if (i instanceof VideoGame g) return parseDate(g.getEndDate());
        return null;
    }

    // ── Εξαγωγη αναφορας HTML ─────────────────────────────────────────────────
    static String htmlEsc(String s) {
        if (s == null) return "";
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\n","<br>");
    }
    static String dateStr(String label, String start, String end) {
        if ((start==null||start.isEmpty()) && (end==null||end.isEmpty())) return "";
        if (end==null||end.isEmpty()) return " | "+label+": "+htmlEsc(start);
        return " | "+label+": "+htmlEsc(start.isEmpty()?"-":start)+" → "+htmlEsc(end);
    }

    static String starsStr(int r) {
        StringBuilder sb=new StringBuilder(); for(int i=1;i<=5;i++) sb.append(i<=r?"\u2605":"\u2606"); return sb.toString();
    }
}
