/** Στοιχεία από το TMDB: πόσοι ηθοποιοί κρατιούνται και με ποια σειρά (χωρίς δίκτυο — δείγματα JSON). */
class MetadataLookupTest {

    // n ηθοποιοι «Actor 1», «Actor 2», ... (με οποιο πεδιο θελουμε)
    static String cast(int n, String extra) {
        StringBuilder b = new StringBuilder("[");
        for (int i = 1; i <= n; i++) b.append(i > 1 ? "," : "").append("{\"name\":\"Actor ").append(i).append("\"").append(extra.replace("#", String.valueOf(i))).append("}");
        return b.append("]").toString();
    }

    static MetadataLookup.Result apply(String kind, String json) {
        MetadataLookup.Result r = new MetadataLookup.Result();
        MetadataLookup.applyTmdbDetails(kind, r, JsonCodec.parseRaw(json));
        return r;
    }

    final int saved = MetadataLookup.castLimit;
    void restore() { MetadataLookup.castLimit = saved; }

    void testMovieKeepsConfiguredNumberOfActors() {
        try {
            MetadataLookup.castLimit = 8;
            MetadataLookup.Result r = apply("movie", "{\"credits\":{\"cast\":" + cast(20, "") + ",\"crew\":[{\"name\":\"Dir\",\"job\":\"Director\"}]}}");
            Check.eq(8, r.cast.split(", ").length);
            Check.yes(r.cast.startsWith("Actor 1, Actor 2"), "με τη σειρά του TMDB: " + r.cast);
            Check.eq("Dir", r.person);
        } finally { restore(); }
    }

    void testZeroMeansAllActors() {
        try {
            MetadataLookup.castLimit = 0;
            Check.eq(20, apply("movie", "{\"credits\":{\"cast\":" + cast(20, "") + "}}").cast.split(", ").length);
        } finally { restore(); }
    }

    void testSeriesUseWholeShowCastOrderedByEpisodes() {
        try {
            MetadataLookup.castLimit = 3;
            // credits: μονο η τελευταια σεζον· aggregate_credits: ολες, με επεισοδια 1..5 (ο 5 εχει τα περισσοτερα)
            String json = "{\"credits\":{\"cast\":[{\"name\":\"Only Last Season\"}]},"
                    + "\"aggregate_credits\":{\"cast\":" + cast(5, ",\"total_episode_count\":#") + "}}";
            MetadataLookup.Result r = apply("tv", json);
            Check.eq("Actor 5, Actor 4, Actor 3", r.cast);
        } finally { restore(); }
    }

    void testSeriesWithoutAggregateFallBackToCredits() {
        try {
            MetadataLookup.castLimit = 8;
            Check.eq("Actor 1, Actor 2", apply("tv", "{\"credits\":{\"cast\":" + cast(2, "") + "}}").cast);
        } finally { restore(); }
    }

    void testDuplicatesAndBlankNamesAreSkipped() {
        try {
            MetadataLookup.castLimit = 8;
            String json = "{\"credits\":{\"cast\":[{\"name\":\"A\"},{\"name\":\"\"},{\"name\":\"A\"},{\"name\":\"B\"}]}}";
            Check.eq("A, B", apply("movie", json).cast);
        } finally { restore(); }
    }
}
