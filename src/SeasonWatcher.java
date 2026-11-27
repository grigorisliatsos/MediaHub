import javax.swing.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Έλεγχος για νέες σεζόν / επερχόμενα επεισόδια στις σειρές της συλλογής μέσω TMDB.
 *
 * Για κάθε σειρά που παρακολουθείς (όχι «Εγκαταλείφθηκε») βρίσκει το id της στο TMDB —
 * από την αναζήτηση online, ή ψάχνοντας με τίτλο + έτος την πρώτη φορά — και συγκρίνει
 * τις σεζόν του TMDB με όσες έχεις καταχωρήσει. Τρέχει στο παρασκηνιο (SwingWorker).
 */
public final class SeasonWatcher {
    private SeasonWatcher() {}

    private static boolean running = false;
    private static final DateTimeFormatter GR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    static void check(Main app, boolean manual) {
        if (running) return;
        MetadataLookup.Keys keys = new MetadataLookup.Keys(Main.tmdbKeyValue(), "", Main.tmdbLangValue());
        if (keys.tmdb().isBlank()) {
            if (manual) JOptionPane.showMessageDialog(app,
                    "Για τον έλεγχο νέων σεζόν χρειάζεται δωρεάν κλειδί TMDB.\nΠρόσθεσέ το στις Ρυθμίσεις (Ctrl+,).",
                    "Νέες σεζόν", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        List<Series> shows = new ArrayList<>();
        for (MediaItem i : app.items())
            if (i instanceof Series s && !"abandoned".equals(s.getStatusKey())) shows.add(s);
        if (shows.isEmpty()) { if (manual) app.showToast("Δεν υπάρχουν σειρές για έλεγχο", false); return; }
        running = true;
        if (manual) app.showToast("Έλεγχος " + shows.size() + " σειρών στο TMDB…", true);

        new SwingWorker<List<Main.Notice>, Void>() {
            final Map<Series, String> newIds = new HashMap<>();
            int errors = 0;

            @Override protected List<Main.Notice> doInBackground() {
                List<Main.Notice> out = new ArrayList<>();
                LocalDate today = LocalDate.now();
                for (Series s : shows) {
                    try {
                        String id = s.getExternalId().startsWith("tmdb:tv:") ? s.getExternalId().substring(8) : null;
                        if (id == null) {
                            id = findId(s, keys);
                            if (id == null) continue;
                            newIds.put(s, "tmdb:tv:" + id);
                        }
                        MetadataLookup.ShowStatus st = MetadataLookup.showStatus(id, keys);
                        if (st.seasons() > s.getSeasons() && s.getSeasons() > 0) {
                            int extra = st.seasons() - s.getSeasons();
                            out.add(new Main.Notice(s.getId() + ":seasons:" + st.seasons(), s,
                                    (extra == 1 ? "Υπάρχει νέα σεζόν" : "Υπάρχουν " + extra + " νέες σεζόν")
                                            + " — σύνολο " + st.seasons() + " στο TMDB (εσύ έχεις " + s.getSeasons() + ")", st.seasons()));
                        }
                        if (!st.nextAirDate().isEmpty()) {
                            LocalDate d = LocalDate.parse(st.nextAirDate());
                            if (!d.isBefore(today) && d.isBefore(today.plusDays(120))) {
                                String what = st.nextEpisode() == 1 ? "Η σεζόν " + st.nextSeason() + " ξεκινά"
                                        : "Νέο επεισόδιο (Σ" + st.nextSeason() + " Ε" + st.nextEpisode() + ")";
                                out.add(new Main.Notice(s.getId() + ":air:" + st.nextAirDate(), s,
                                        what + " στις " + d.format(GR), 0));
                            }
                        }
                        Thread.sleep(120);   // ευγενικα προς το API
                    } catch (MetadataLookup.LookupException ex) {
                        errors++;
                        if (ex.getMessage().contains("κλειδί")) break;   // λαθος κλειδι: δεν εχει νοημα να συνεχισουμε
                    } catch (Exception ex) { errors++; }
                }
                return out;
            }

            @Override protected void done() {
                running = false;
                List<Main.Notice> found;
                try { found = get(); } catch (Exception ex) { found = List.of(); }
                if (!newIds.isEmpty()) {   // κραταμε τα id για τους επομενους ελεγχους
                    newIds.forEach(Series::setExternalId);
                    app.markChanged();
                }
                Main.lastSeasonCheck = System.currentTimeMillis();
                app.setNotices(found);
                app.saveSettings();
                int fresh = app.notices.size();
                if (fresh > 0) app.showToast(fresh == 1 ? "1 ειδοποίηση για τις σειρές σου" : fresh + " ειδοποιήσεις για τις σειρές σου", true);
                else if (manual) app.showToast(errors > 0 && found.isEmpty() ? "Ο έλεγχος δεν ολοκληρώθηκε (σύνδεση ή κλειδί TMDB)" : "Καμία νέα σεζόν", errors == 0);
            }
        }.execute();
    }

    // Αναζητηση με τιτλο: προτιμα αποτελεσμα με ιδιο ετος πρωτης προβολης
    private static String findId(Series s, MetadataLookup.Keys keys) throws Exception {
        List<MetadataLookup.Result> rs = MetadataLookup.search("series", s.getTitle(), keys);
        if (rs.isEmpty()) return null;
        for (MetadataLookup.Result r : rs) if (s.getYear() > 0 && r.year == s.getYear()) return r.id;
        String t = Main.norm(s.getTitle());
        for (MetadataLookup.Result r : rs) if (Main.norm(r.title).equals(t)) return r.id;
        return s.getYear() == 0 ? rs.get(0).id : null;   // χωρις ετος και χωρις ακριβες ταιριασμα: μη μαντεψεις
    }
}
