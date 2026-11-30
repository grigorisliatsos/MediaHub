import java.io.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

/**
 * Αυτόματη συμπλήρωση στοιχείων από online βάσεις, μόνο με τον HttpClient της JDK.
 *
 *   Βιβλία   → Open Library  (δωρεάν, χωρίς κλειδί)
 *   Ταινίες  → TMDB           (δωρεάν κλειδί API: themoviedb.org → Settings → API)
 *   Σειρές   → TMDB
 *   Games    → RAWG           (δωρεάν κλειδί API: rawg.io/apidocs)
 *
 * Για το TMDB δεχόμαστε είτε το «API Key» (v3) είτε το «API Read Access Token» (v4).
 * Καμία εξάρτηση από Swing: η κλάση επιστρέφει απλά αντικείμενα Result.
 */
public final class MetadataLookup {
    private MetadataLookup() {}

    /** Τα κλειδιά/ρυθμίσεις που χρειάζονται (από τις προτιμήσεις της εφαρμογής). */
    public record Keys(String tmdb, String rawg, String tmdbLanguage, String googleBooks) {
        public Keys(String tmdb, String rawg, String tmdbLanguage) { this(tmdb, rawg, tmdbLanguage, ""); }
    }

    /** Ένα αποτέλεσμα αναζήτησης. Τα πεδία που δεν βρέθηκαν μένουν κενά / 0. */
    public static final class Result {
        public String type = "";        // movie / series / book / game
        public String id = "";          // εσωτερικό id της πηγής (για το details)
        public String title = "";
        public int year;
        public String genre = "";
        public String person = "";      // σκηνοθέτης / συγγραφέας / developer
        public String cast = "";        // ηθοποιοί (ταινίες/σειρές)
        public String platform = "";    // πλατφόρμες (games)
        public int number;              // σελίδες (βιβλία) ή σεζόν (σειρές)
        public String publisher = "";
        public String coverUrl = "";
        public String source = "";      // «Open Library», «TMDB», «RAWG»
        public int runtime;             // λεπτα (ταινιες)
        public int episodes;            // συνολο επεισοδιων (σειρες)
        public int episodeRuntime;      // λεπτα/επεισοδιο (σειρες)
        public String externalId = "";  // π.χ. tmdb:tv:1396

        /** Μία γραμμή για τη λίστα επιλογής. */
        public String summary() {
            StringBuilder b = new StringBuilder(title);
            if (year > 0) b.append(" (").append(year).append(")");
            if (!person.isEmpty()) b.append(" — ").append(person);
            return b.toString();
        }
    }

    public static class LookupException extends IOException {
        public LookupException(String msg) { super(msg); }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    // ── Αναζήτηση ────────────────────────────────────────────────────────────

    public static List<Result> search(String type, String query, Keys keys) throws IOException {
        if (query == null || query.isBlank()) return List.of();
        return switch (type) {
            case "book"   -> searchBooks(query, keys);
            case "movie"  -> searchTmdb("movie", query, keys);
            case "series" -> searchTmdb("tv", query, keys);
            case "game"   -> searchRawg(query, keys);
            default       -> List.of();
        };
    }

    /** Συμπληρώνει τα στοιχεία που δεν έρχονται στην αναζήτηση (σκηνοθέτης, ηθοποιοί, developer…). */
    public static Result details(Result r, Keys keys) throws IOException {
        switch (r.type) {
            case "movie"  -> tmdbDetails("movie", r, keys);
            case "series" -> tmdbDetails("tv", r, keys);
            case "game"   -> rawgDetails(r, keys);
            default       -> { /* το Open Library τα δίνει όλα στην αναζήτηση */ }
        }
        return r;
    }

    /** Κατεβάζει το εξώφυλλο σε προσωρινό αρχείο (το ImageStore το αντιγράφει μετά στον φάκελό του). */
    public static File downloadCover(String url) throws IOException {
        if (url == null || url.isBlank()) return null;
        HttpResponse<byte[]> res = send(url, null, HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() != 200 || res.body().length < 200) return null;
        String ext = url.toLowerCase().contains(".png") ? ".png" : ".jpg";
        File tmp = Files.createTempFile("mediahub_cover_", ext).toFile();
        tmp.deleteOnExit();
        Files.write(tmp.toPath(), res.body());
        return tmp;
    }

    // ── Open Library ─────────────────────────────────────────────────────────

    private static final Set<String> NOISE_SUBJECTS = Set.of(
            "accessible book", "protected daisy", "in library", "lending library",
            "large type books", "open library staff picks", "overdrive", "long now manual for civilization",
            "nyt:combined-print-and-e-book-fiction=", "reading level-grade 11", "reading level-grade 12");

    /**
     * Βιβλία: Google Books (πολύ καλύτερη κάλυψη για ελληνικούς τίτλους/εκδόσεις) + Open Library.
     * Το Google Books θέλει πλέον δωρεάν κλειδί API (χωρίς κλειδί το όριο είναι 0 αιτήματα/ημέρα).
     * Αν αποτύχει η μία πηγή, κρατάμε τα αποτελέσματα της άλλης· αν δεν βρεθεί τίποτα,
     * ξαναδοκιμάζουμε χωρίς τόνους και, αν χρειάζεται, εξηγούμε στον χρήστη γιατί.
     */
    static List<Result> searchBooks(String q, Keys keys) throws IOException {
        String gKey = keys == null || keys.googleBooks() == null ? "" : keys.googleBooks().trim();
        List<Result> out = new ArrayList<>();
        IOException googleError = null, olError = null;
        if (!gKey.isEmpty()) {
            try {
                // Για ελληνική αναζήτηση φέρνουμε πρώτα τις ελληνικές εκδόσεις, μετά όλες τις υπόλοιπες.
                if (hasGreek(q)) out.addAll(searchGoogleBooks(q, gKey, "el"));
                out.addAll(searchGoogleBooks(q, gKey, null));
            } catch (IOException ex) { googleError = ex; }
        }
        try { out.addAll(searchOpenLibrary(q)); } catch (IOException ex) { olError = ex; }

        String plain = stripAccents(q);
        if (out.isEmpty() && !plain.equals(q)) {
            if (!gKey.isEmpty() && googleError == null) {
                try { out.addAll(searchGoogleBooks(plain, gKey, null)); } catch (IOException ignored) { }
            }
            if (olError == null) {
                try { out.addAll(searchOpenLibrary(plain)); } catch (IOException ignored) { }
            }
        }
        if (out.isEmpty()) {
            if (googleError != null)
                throw new LookupException("Google Books: " + googleError.getMessage());
            if (gKey.isEmpty() && hasGreek(q))
                throw new LookupException("Δεν βρέθηκε τίποτα στο Open Library, που έχει ελάχιστα ελληνικά βιβλία. "
                        + "Για ελληνικούς τίτλους πρόσθεσε δωρεάν κλειδί Google Books στις Ρυθμίσεις.");
            if (olError != null) throw olError;
        }
        out = dedupe(out);
        // Σε ελληνική αναζήτηση, οι ελληνικοί τίτλοι μπαίνουν πρώτοι (η σειρά των υπολοίπων μένει ίδια).
        if (hasGreek(q)) out.sort(Comparator.comparing((Result r) -> !hasGreek(r.title)));
        return out;
    }

    private static boolean hasGreek(String s) {
        return s.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.GREEK);
    }

    // ── Google Books ─────────────────────────────────────────────────────────

    static List<Result> searchGoogleBooks(String q, String key, String lang) throws IOException {
        String url = "https://www.googleapis.com/books/v1/volumes?maxResults=15&printType=books&q=" + enc(q)
                + (lang == null ? "" : "&langRestrict=" + enc(lang))
                + "&key=" + enc(key);
        return parseGoogleBooks(getJson(url, null));
    }

    static List<Result> parseGoogleBooks(Object root) {
        List<Result> out = new ArrayList<>();
        for (Object o : list(get(root, "items"))) {
            Object v = get(o, "volumeInfo");
            Result r = new Result();
            r.type = "book"; r.source = "Google Books";
            r.id = str(get(o, "id"));
            r.externalId = "gbooks:" + r.id;
            r.title = str(get(v, "title"));
            r.year = yearOf(str(get(v, "publishedDate")));
            r.person = String.join(", ", firstStrings(get(v, "authors"), 2));
            r.number = num(get(v, "pageCount"));
            r.publisher = str(get(v, "publisher"));
            List<String> cats = firstStrings(get(v, "categories"), 1);
            if (!cats.isEmpty() && cats.get(0).length() <= 30) r.genre = cats.get(0);
            Object links = get(v, "imageLinks");
            String img = str(get(links, "thumbnail"));
            if (img.isEmpty()) img = str(get(links, "smallThumbnail"));
            if (!img.isEmpty()) r.coverUrl = img.replace("http://", "https://").replace("&edge=curl", "");
            if (!r.title.isEmpty()) out.add(r);
        }
        return out;
    }

    /** Αφαιρεί διπλά (ίδιος τίτλος + συγγραφέας, χωρίς τόνους/κεφαλαία), κρατώντας το πρώτο. */
    private static List<Result> dedupe(List<Result> in) {
        Map<String, Result> seen = new LinkedHashMap<>();
        for (Result r : in) seen.putIfAbsent(stripAccents(r.title + "|" + r.person).toLowerCase(Locale.ROOT), r);
        return new ArrayList<>(seen.values());
    }

    private static String stripAccents(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    static List<Result> searchOpenLibrary(String q) throws IOException {
        String url = "https://openlibrary.org/search.json?limit=10&fields=key,title,author_name,"
                + "first_publish_year,number_of_pages_median,publisher,subject,cover_i&q=" + enc(q);
        return parseOpenLibrary(getJson(url, null));
    }

    static List<Result> parseOpenLibrary(Object root) {
        List<Result> out = new ArrayList<>();
        for (Object o : list(get(root, "docs"))) {
            Result r = new Result();
            r.type = "book"; r.source = "Open Library";
            r.id = str(get(o, "key"));
            r.title = str(get(o, "title"));
            r.year = num(get(o, "first_publish_year"));
            r.person = String.join(", ", firstStrings(get(o, "author_name"), 2));
            r.number = num(get(o, "number_of_pages_median"));
            List<String> pubs = firstStrings(get(o, "publisher"), 1);
            r.publisher = pubs.isEmpty() ? "" : pubs.get(0);
            for (String s : firstStrings(get(o, "subject"), 30)) {
                String l = s.toLowerCase(Locale.ROOT);
                if (NOISE_SUBJECTS.stream().noneMatch(l::startsWith) && s.length() <= 30) { r.genre = s; break; }
            }
            int cover = num(get(o, "cover_i"));
            if (cover > 0) r.coverUrl = "https://covers.openlibrary.org/b/id/" + cover + "-L.jpg";
            if (!r.title.isEmpty()) out.add(r);
        }
        return out;
    }

    // ── TMDB ─────────────────────────────────────────────────────────────────

    static List<Result> searchTmdb(String kind, String q, Keys keys) throws IOException {
        requireKey(keys.tmdb(), "TMDB");
        String url = "https://api.themoviedb.org/3/search/" + kind + "?include_adult=false&query=" + enc(q)
                + "&language=" + enc(lang(keys));
        return parseTmdbSearch(kind, getJson(tmdbUrl(url, keys), tmdbAuth(keys)));
    }

    static List<Result> parseTmdbSearch(String kind, Object root) {
        List<Result> out = new ArrayList<>();
        for (Object o : list(get(root, "results"))) {
            Result r = new Result();
            r.type = kind.equals("tv") ? "series" : "movie"; r.source = "TMDB";
            r.id = str(get(o, "id"));
            r.externalId = "tmdb:" + kind + ":" + r.id;
            r.title = str(get(o, kind.equals("tv") ? "name" : "title"));
            r.year = yearOf(str(get(o, kind.equals("tv") ? "first_air_date" : "release_date")));
            String poster = str(get(o, "poster_path"));
            if (!poster.isEmpty()) r.coverUrl = "https://image.tmdb.org/t/p/w500" + poster;
            if (!r.title.isEmpty()) out.add(r);
            if (out.size() >= 10) break;
        }
        return out;
    }

    // Ποσους ηθοποιους κραταμε απο το TMDB (Ρυθμισεις)· 0 = ολους
    public static final int[] CAST_LIMITS = {4, 6, 8, 10, 15, 0};
    static int castLimit = 8;

    static void tmdbDetails(String kind, Result r, Keys keys) throws IOException {
        // Ονοματα (σκηνοθετης, ηθοποιοι) και ειδη παντα στα αγγλικα, οπως γραφονται διεθνως —
        // μονο ο τιτλος (απο την αναζητηση) ερχεται στη γλωσσα που διαλεξε ο χρηστης.
        String url = "https://api.themoviedb.org/3/" + kind + "/" + enc(r.id)
                + "?append_to_response=" + (kind.equals("tv") ? "credits,aggregate_credits" : "credits")
                + "&language=en-US";
        applyTmdbDetails(kind, r, getJson(tmdbUrl(url, keys), tmdbAuth(keys)));
    }

    static void applyTmdbDetails(String kind, Result r, Object root) {
        List<String> genres = new ArrayList<>();
        for (Object g : list(get(root, "genres"))) genres.add(str(get(g, "name")));
        if (!genres.isEmpty()) r.genre = genres.get(0);
        Object credits = get(root, "credits");
        // Σειρες: το «credits» εχει μονο το καστ της τελευταιας σεζον· το «aggregate_credits»
        // εχει ολες τις σεζον — ταξινομουμε κατα πληθος επεισοδιων, ωστε πρωτοι να ερχονται οι πρωταγωνιστες.
        List<Object> castList = list(get(credits, "cast"));
        List<Object> aggregate = new ArrayList<>(list(get(get(root, "aggregate_credits"), "cast")));
        if (kind.equals("tv") && !aggregate.isEmpty()) {
            aggregate.sort(Comparator.comparingInt((Object c) -> -num(get(c, "total_episode_count"))));
            castList = aggregate;
        }
        LinkedHashSet<String> cast = new LinkedHashSet<>();
        for (Object c : castList) {
            String n = str(get(c, "name")).trim();
            if (!n.isEmpty()) cast.add(n);
            if (castLimit > 0 && cast.size() >= castLimit) break;
        }
        r.cast = String.join(", ", cast);
        if (kind.equals("tv")) {
            r.number = num(get(root, "number_of_seasons"));
            r.episodes = num(get(root, "number_of_episodes"));
            List<Object> ert = list(get(root, "episode_run_time"));
            r.episodeRuntime = ert.isEmpty() ? num(get(get(root, "last_episode_to_air"), "runtime")) : num(ert.get(0));
            List<String> creators = new ArrayList<>();
            for (Object c : list(get(root, "created_by"))) creators.add(str(get(c, "name")));
            r.person = String.join(", ", creators);
        } else {
            List<String> dirs = new ArrayList<>();
            for (Object c : list(get(credits, "crew")))
                if ("Director".equals(str(get(c, "job")))) dirs.add(str(get(c, "name")));
            r.person = String.join(", ", dirs);
            r.runtime = num(get(root, "runtime"));
        }
    }

    // Το v4 token είναι JWT (ξεκινά με «eyJ») και μπαίνει σε header· το v3 key μπαίνει στο URL.
    private static boolean isBearer(Keys k) { return k.tmdb().trim().startsWith("eyJ"); }
    private static String tmdbUrl(String url, Keys k) { return isBearer(k) ? url : url + "&api_key=" + enc(k.tmdb().trim()); }
    private static String tmdbAuth(Keys k) { return isBearer(k) ? "Bearer " + k.tmdb().trim() : null; }
    private static String lang(Keys k) { return k.tmdbLanguage() == null || k.tmdbLanguage().isBlank() ? "el-GR" : k.tmdbLanguage(); }

    // ── Ελεγχος για νεα σεζον ───────────────────────────────────────────────
    /** Κατάσταση μιας σειράς στο TMDB: πόσες σεζόν υπάρχουν και αν έρχεται νέο επεισόδιο/σεζόν. */
    public record ShowStatus(int seasons, int episodes, String nextAirDate, int nextSeason, int nextEpisode, String status) {}

    public static ShowStatus showStatus(String tmdbTvId, Keys keys) throws IOException {
        requireKey(keys.tmdb(), "TMDB");
        String url = "https://api.themoviedb.org/3/tv/" + enc(tmdbTvId) + "?language=" + enc(lang(keys));
        return parseShowStatus(getJson(tmdbUrl(url, keys), tmdbAuth(keys)));
    }
    static ShowStatus parseShowStatus(Object root) {
        Object next = get(root, "next_episode_to_air");
        return new ShowStatus(num(get(root, "number_of_seasons")), num(get(root, "number_of_episodes")),
                str(get(next, "air_date")), num(get(next, "season_number")), num(get(next, "episode_number")),
                str(get(root, "status")));
    }

    // ── RAWG ─────────────────────────────────────────────────────────────────

    static List<Result> searchRawg(String q, Keys keys) throws IOException {
        requireKey(keys.rawg(), "RAWG");
        String url = "https://api.rawg.io/api/games?page_size=10&search=" + enc(q) + "&key=" + enc(keys.rawg().trim());
        return parseRawgSearch(getJson(url, null));
    }

    static List<Result> parseRawgSearch(Object root) {
        List<Result> out = new ArrayList<>();
        for (Object o : list(get(root, "results"))) {
            Result r = new Result();
            r.type = "game"; r.source = "RAWG";
            r.id = str(get(o, "id"));
            r.externalId = "rawg:" + r.id;
            r.title = str(get(o, "name"));
            r.year = yearOf(str(get(o, "released")));
            List<Object> genres = list(get(o, "genres"));
            if (!genres.isEmpty()) r.genre = str(get(genres.get(0), "name"));
            List<String> plats = new ArrayList<>();
            for (Object p : list(get(o, "platforms"))) { plats.add(str(get(get(p, "platform"), "name"))); if (plats.size() == 3) break; }
            r.platform = String.join(", ", plats);
            r.coverUrl = str(get(o, "background_image"));
            if (!r.title.isEmpty()) out.add(r);
        }
        return out;
    }

    static void rawgDetails(Result r, Keys keys) throws IOException {
        String url = "https://api.rawg.io/api/games/" + enc(r.id) + "?key=" + enc(keys.rawg().trim());
        applyRawgDetails(r, getJson(url, null));
    }

    static void applyRawgDetails(Result r, Object root) {
        List<String> devs = new ArrayList<>();
        for (Object d : list(get(root, "developers"))) { devs.add(str(get(d, "name"))); if (devs.size() == 2) break; }
        r.person = String.join(", ", devs);
    }

    // ── HTTP / JSON βοηθητικά ────────────────────────────────────────────────

    private static void requireKey(String key, String service) throws LookupException {
        if (key == null || key.isBlank())
            throw new LookupException("Χρειάζεται κλειδί API για το " + service + ". Πρόσθεσέ το στις Ρυθμίσεις.");
    }

    private static Object getJson(String url, String auth) throws IOException {
        HttpResponse<String> res = send(url, auth, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int code = res.statusCode();
        if (code == 401 || code == 403) throw new LookupException("Το κλειδί API δεν έγινε δεκτό (" + code + "). Έλεγξέ το στις Ρυθμίσεις.");
        if (code == 429) throw new LookupException("Πολλά αιτήματα σε λίγο χρόνο — δοκίμασε ξανά σε λίγο.");
        if (code != 200) throw new LookupException("Η υπηρεσία απάντησε με σφάλμα " + code + ".");
        try { return JsonCodec.parseRaw(res.body()); }
        catch (RuntimeException ex) { throw new LookupException("Μη αναμενόμενη απάντηση από την υπηρεσία."); }
    }

    private static <T> HttpResponse<T> send(String url, String auth, HttpResponse.BodyHandler<T> handler) throws IOException {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "MediaHub/1.0 (personal media collection app)")
                .header("Accept", "application/json, image/*");
        if (auth != null) b.header("Authorization", auth);
        try {
            return HTTP.send(b.GET().build(), handler);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new LookupException("Η αναζήτηση διακόπηκε.");
        } catch (java.net.http.HttpTimeoutException ex) {
            throw new LookupException("Η σύνδεση άργησε πολύ. Έλεγξε τη σύνδεσή σου στο διαδίκτυο.");
        } catch (java.net.ConnectException | java.nio.channels.UnresolvedAddressException ex) {
            throw new LookupException("Δεν υπάρχει σύνδεση με την υπηρεσία. Έλεγξε τη σύνδεσή σου στο διαδίκτυο.");
        }
    }

    private static String enc(String s) { return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8); }

    private static Object get(Object o, String k) { return o instanceof Map<?, ?> m ? m.get(k) : null; }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o) { return o instanceof List<?> l ? (List<Object>) l : List.of(); }

    private static String str(Object o) {
        if (o == null) return "";
        if (o instanceof Double d && d == Math.rint(d)) return String.valueOf(d.longValue());
        return o.toString().trim();
    }

    private static int num(Object o) {
        if (o instanceof Number n) return n.intValue();
        try { return o == null ? 0 : (int) Double.parseDouble(o.toString()); } catch (Exception e) { return 0; }
    }

    private static List<String> firstStrings(Object o, int max) {
        List<String> out = new ArrayList<>();
        for (Object x : list(o)) { String s = str(x); if (!s.isEmpty()) out.add(s); if (out.size() == max) break; }
        return out;
    }

    private static int yearOf(String date) {
        if (date == null || date.length() < 4) return 0;
        try { return Integer.parseInt(date.substring(0, 4)); } catch (NumberFormatException e) { return 0; }
    }
}
