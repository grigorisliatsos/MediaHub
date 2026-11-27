import java.util.*;

public final class JsonCodec {

    private JsonCodec() {}

    // ── Serialize ────────────────────────────────────────────────────────────

    public static String toJson(List<MediaItem> collection) {
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < collection.size(); i++) {
            sb.append("  { ").append(itemJson(collection.get(i))).append(" }");
            if (i < collection.size() - 1) sb.append(",");
            sb.append("\n");
        }
        sb.append("]\n");
        return sb.toString();
    }

    private static String itemJson(MediaItem i) {
        StringBuilder b = new StringBuilder();
        String type = i instanceof Movie ? "movie" : i instanceof Series ? "series"
                : i instanceof Book ? "book" : "game";
        b.append(js("type", type)).append(", ");
        b.append(js("title", i.getTitle())).append(", ");
        b.append(jn("year", i.getYear())).append(", ");
        b.append(js("genre", i.getGenre())).append(", ");
        b.append(jn("rating", i.getRating())).append(", ");
        if (i instanceof Movie m) {
            b.append(js("director", m.getDirector())).append(", ");
            b.append(js("actors", m.getActors())).append(", ");
            b.append(js("watchDate", m.getWatchDate())).append(", ");
            b.append(jn("runtime", m.getRuntime())).append(", ");
        } else if (i instanceof Series s) {
            b.append(jn("seasons", s.getSeasons())).append(", ");
            b.append(jn("currentSeason", s.getCurrentSeason())).append(", ");
            b.append(jn("currentEpisode", s.getCurrentEpisode())).append(", ");
            b.append(jn("episodeCount", s.getEpisodeCount())).append(", ");
            b.append(jn("episodeRuntime", s.getEpisodeRuntime())).append(", ");
            b.append(js("actors", s.getActors())).append(", ");
            b.append(js("startDate", s.getStartDate())).append(", ");
            b.append(js("endDate", s.getEndDate())).append(", ");
        } else if (i instanceof Book bk) {
            b.append(js("author", bk.getAuthor())).append(", ");
            b.append(jn("pages", bk.getPages())).append(", ");
            b.append(jn("currentPage", bk.getCurrentPage())).append(", ");
            b.append(js("publisher", bk.getPublisher())).append(", ");
            b.append(js("startDate", bk.getStartDate())).append(", ");
            b.append(js("endDate", bk.getEndDate())).append(", ");
        } else {
            VideoGame g = (VideoGame) i;
            b.append(js("developer", g.getDeveloper())).append(", ");
            b.append(js("platform", g.getPlatform())).append(", ");
            b.append(js("startDate", g.getStartDate())).append(", ");
            b.append(js("endDate", g.getEndDate())).append(", ");
            b.append(jb("hasPlatinum", g.hasPlatinum())).append(", ");
            b.append(js("platinumDate", g.getPlatinumDate())).append(", ");
            b.append(jn("progress", g.getProgressPercent())).append(", ");
            b.append(jn("hoursPlayed", g.getHoursPlayed())).append(", ");
        }
        b.append(js("imagePath", i.getImagePath())).append(", ");
        b.append(js("notes", i.getNotes())).append(", ");
        b.append(js("status", i.getStatusKey())).append(", ");
        b.append(jb("favorite", i.isFavorite())).append(", ");
        b.append(jl("added", i.getAdded())).append(", ");
        b.append(ja("tags", i.getTags())).append(", ");
        b.append(js("id", i.getId())).append(", ");
        b.append(ja("quotes", i.getQuotes())).append(", ");
        b.append(js("franchise", i.getFranchise())).append(", ");
        b.append("\"franchiseOrder\": ").append(fmtNum(i.getFranchiseOrder())).append(", ");
        b.append(js("format", i.getFormat())).append(", ");
        b.append(js("where", i.getWhereToGet())).append(", ");
        b.append(js("lentTo", i.getLentTo())).append(", ");
        b.append(js("lentDate", i.getLentDate())).append(", ");
        b.append(js("externalId", i.getExternalId())).append(", ");
        b.append("\"log\": [");
        List<MediaItem.LogEntry> log = i.getWatchLog();
        for (int k = 0; k < log.size(); k++) {
            MediaItem.LogEntry e = log.get(k);
            b.append("{").append(js("date", e.getDate())).append(", ").append(jn("rating", e.getRating()))
             .append(", ").append(js("note", e.getNote())).append("}");
            if (k < log.size() - 1) b.append(", ");
        }
        b.append("]");
        return b.toString();
    }

    private static String fmtNum(double d) { return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d); }
    private static String js(String k, String v) { return "\"" + k + "\": \"" + escapeJson(v) + "\""; }
    private static String jn(String k, int v)     { return "\"" + k + "\": " + v; }
    private static String jl(String k, long v)    { return "\"" + k + "\": " + v; }
    private static String jb(String k, boolean v) { return "\"" + k + "\": " + v; }
    private static String ja(String k, List<String> list) {
        StringBuilder b = new StringBuilder("\"" + k + "\": [");
        for (int i = 0; i < list.size(); i++) {
            b.append("\"").append(escapeJson(list.get(i))).append("\"");
            if (i < list.size() - 1) b.append(", ");
        }
        b.append("]");
        return b.toString();
    }

    /** Γενικος parser (object/array/...) για αλλα αρχεια της εφαρμογης, π.χ. PersonStore. */
    static Object parseRaw(String text) { return Json.parse(text); }

    static String escapeJson(String v) {
        if (v == null) return "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            switch (c) {
                case '"'  -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default   -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.toString();
    }

    // ── Parse ────────────────────────────────────────────────────────────────


    public static List<MediaItem> fromJson(String text) {
        List<MediaItem> out = new ArrayList<>();
        Object root;
        try {
            root = Json.parse(text);
        } catch (RuntimeException ex) {
            throw new JsonParseException("Μη έγκυρο JSON: " + ex.getMessage(), ex);
        }
        if (root instanceof List<?> arr) {
            for (Object o : arr) {
                if (o instanceof Map<?, ?> raw) {
                    @SuppressWarnings("unchecked")
                    MediaItem it = itemFromJson((Map<String, Object>) raw);
                    if (it != null) out.add(it);
                }
            }
        }
        return out;
    }

    public static class JsonParseException extends RuntimeException {
        public JsonParseException(String msg, Throwable cause) { super(msg, cause); }
    }

    private static MediaItem itemFromJson(Map<String, Object> m) {
        String type = gs(m, "type");
        String title = gs(m, "title");
        int year = gi(m, "year");
        String genre = gs(m, "genre");
        MediaItem item;
        switch (type) {
            case "movie"  -> { Movie x = new Movie(title, year, genre, gs(m, "director"), gs(m, "actors")); x.setWatchDate(gs(m, "watchDate")); x.setRuntime(gi(m, "runtime")); item = x; }
            case "series" -> { Series x = new Series(title, year, genre, gi(m, "seasons"), gs(m, "actors")); x.setStartDate(gs(m, "startDate")); x.setEndDate(gs(m, "endDate")); x.setCurrentSeason(gi(m, "currentSeason")); x.setCurrentEpisode(gi(m, "currentEpisode")); x.setEpisodeCount(gi(m, "episodeCount")); x.setEpisodeRuntime(gi(m, "episodeRuntime")); item = x; }
            case "book"   -> { Book x = new Book(title, year, genre, gs(m, "author"), gi(m, "pages")); x.setPublisher(gs(m, "publisher")); x.setStartDate(gs(m, "startDate")); x.setEndDate(gs(m, "endDate")); x.setCurrentPage(gi(m, "currentPage")); item = x; }
            case "game"   -> { VideoGame x = new VideoGame(title, year, genre, gs(m, "developer"), gs(m, "platform")); x.setStartDate(gs(m, "startDate")); x.setEndDate(gs(m, "endDate")); x.setHasPlatinum(gb(m, "hasPlatinum")); x.setPlatinumDate(gs(m, "platinumDate")); x.setProgressPercent(gi(m, "progress")); x.setHoursPlayed(gi(m, "hoursPlayed")); item = x; }
            default -> { return null; }
        }
        item.setRating(gi(m, "rating")); item.setImagePath(gs(m, "imagePath")); item.setNotes(gs(m, "notes"));
        item.setStatusKey(gs(m, "status")); item.setFavorite(gb(m, "favorite")); item.setAdded(gL(m, "added")); item.setTags(gl(m, "tags"));
        item.setId(gs(m, "id"));   // παλια αρχεια χωρις id: κραταμε το νεο τυχαιο που φτιαχτηκε στον constructor
        item.setQuotes(gl(m, "quotes"));
        item.setFranchise(gs(m, "franchise"));
        Object fo = m.get("franchiseOrder");
        if (fo instanceof Number n) item.setFranchiseOrder(n.doubleValue());
        item.setFormat(gs(m, "format")); item.setWhereToGet(gs(m, "where"));
        item.setLentTo(gs(m, "lentTo")); item.setLentDate(gs(m, "lentDate"));
        item.setExternalId(gs(m, "externalId"));
        List<MediaItem.LogEntry> log = new ArrayList<>();
        if (m.get("log") instanceof List<?> arr)
            for (Object o : arr) if (o instanceof Map<?, ?> e) {
                @SuppressWarnings("unchecked") Map<String, Object> em = (Map<String, Object>) e;
                log.add(new MediaItem.LogEntry(gs(em, "date"), gi(em, "rating"), gs(em, "note")));
            }
        item.setWatchLog(log);
        return item;
    }

    private static String gs(Map<String, Object> m, String k) { Object o = m.get(k); return o == null ? "" : o.toString(); }
    private static int gi(Map<String, Object> m, String k) {
        Object o = m.get(k);
        if (o instanceof Number n) return n.intValue();
        try { return o == null ? 0 : (int) Double.parseDouble(o.toString()); } catch (Exception e) { return 0; }
    }
    private static boolean gb(Map<String, Object> m, String k) {
        Object o = m.get(k);
        return o instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(o));
    }
    private static long gL(Map<String, Object> m, String k) {
        Object o = m.get(k);
        if (o instanceof Number n) return n.longValue();
        try { return o == null ? 0L : (long) Double.parseDouble(o.toString()); } catch (Exception e) { return 0L; }
    }
    private static List<String> gl(Map<String, Object> m, String k) {
        List<String> out = new ArrayList<>();
        Object o = m.get(k);
        if (o instanceof List<?> a) for (Object e : a) if (e != null) out.add(e.toString());
        return out;
    }

    private static final class Json {
        private final String s; private int i;
        private Json(String s) { this.s = s; }

        static Object parse(String s) {
            Json j = new Json(s);
            j.ws();
            if (j.i >= s.length()) throw new IllegalArgumentException("κενό κείμενο");
            Object v = j.value();
            return v;
        }

        private void ws() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        private char peek() {
            if (i >= s.length()) throw new IllegalArgumentException("απροσδόκητο τέλος κειμένου στη θέση " + i);
            return s.charAt(i);
        }

        private Object value() {
            char c = peek();
            return switch (c) {
                case '{' -> obj();
                case '[' -> arr();
                case '"' -> str();
                case 't' -> { expectLiteral("true"); yield Boolean.TRUE; }
                case 'f' -> { expectLiteral("false"); yield Boolean.FALSE; }
                case 'n' -> { expectLiteral("null"); yield null; }
                default  -> num();
            };
        }

        private void expectLiteral(String lit) {
            if (i + lit.length() > s.length() || !s.regionMatches(i, lit, 0, lit.length()))
                throw new IllegalArgumentException("μη αναγνωρίσιμη τιμή στη θέση " + i);
            i += lit.length();
        }

        private Map<String, Object> obj() {
            Map<String, Object> m = new LinkedHashMap<>(); i++; ws();
            if (peek() == '}') { i++; return m; }
            while (true) {
                ws();
                String k = str(); ws();
                if (peek() != ':') throw new IllegalArgumentException("αναμενόταν ':' στη θέση " + i);
                i++; ws();
                m.put(k, value()); ws();
                char c = peek(); i++;
                if (c == '}') break;
                if (c != ',') throw new IllegalArgumentException("αναμενόταν ',' ή '}' στη θέση " + (i - 1));
            }
            return m;
        }

        private List<Object> arr() {
            List<Object> a = new ArrayList<>(); i++; ws();
            if (peek() == ']') { i++; return a; }
            while (true) {
                ws(); a.add(value()); ws();
                char c = peek(); i++;
                if (c == ']') break;
                if (c != ',') throw new IllegalArgumentException("αναμενόταν ',' ή ']' στη θέση " + (i - 1));
            }
            return a;
        }

        private String str() {
            if (peek() != '"') throw new IllegalArgumentException("αναμενοταν '\"' στη θέση " + i);
            StringBuilder b = new StringBuilder(); i++;
            while (true) {
                if (i >= s.length()) throw new IllegalArgumentException("μη ολοκληρωμένο string");
                char c = s.charAt(i++);
                if (c == '"') break;
                if (c == '\\') {
                    if (i >= s.length()) throw new IllegalArgumentException("μη ολοκληρωμένο escape");
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"'  -> b.append('"');
                        case '\\' -> b.append('\\');
                        case '/'  -> b.append('/');
                        case 'n'  -> b.append('\n');
                        case 't'  -> b.append('\t');
                        case 'r'  -> b.append('\r');
                        case 'b'  -> b.append('\b');
                        case 'f'  -> b.append('\f');
                        case 'u'  -> {
                            if (i + 4 > s.length()) throw new IllegalArgumentException("μη έγκυρο \\u escape στη θέση " + i);
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                        }
                        default -> b.append(e);
                    }
                } else b.append(c);
            }
            return b.toString();
        }

        private Double num() {
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            if (start == i) throw new IllegalArgumentException("μη έγκυρος αριθμός στη θέση " + i);
            return Double.parseDouble(s.substring(start, i));
        }
    }
}