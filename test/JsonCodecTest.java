import java.util.*;

/** Σειριοποίηση της συλλογής: ό,τι γράφεται πρέπει να διαβάζεται πίσω ακριβώς ίδιο. */
class JsonCodecTest {

    // Μια καταχώρηση από κάθε τύπο, με συμπληρωμένα όλα τα πεδία (και «δύσκολους» χαρακτήρες)
    static List<MediaItem> sample() {
        Movie m = new Movie("Inception", 2010, "Sci-fi", "Christopher Nolan", "Leonardo DiCaprio, Tom Hardy");
        m.setWatchDate("12/03/2026"); m.setRuntime(148); m.setRating(5); m.setFavorite(true);
        m.setNotes("Είπε \"γεια\"\nκαι έφυγε \\ τέλος\tκαι 😀");
        m.setTags(List.of("mind", "heist")); m.setStatusKey("completed");
        m.setQuotes(List.of("You mustn't be afraid to dream a little bigger, darling."));
        m.setFranchise("Nolan"); m.setFranchiseOrder(2.5); m.setFormat("bluray"); m.setWhereToGet("Netflix");
        m.setLentTo("Κατερίνα"); m.setLentDate("01/11/2026");
        m.setWatchLog(List.of(new MediaItem.LogEntry("12/03/2026", 5, "πρώτη φορά"), new MediaItem.LogEntry("01/10/2026", 4, "")));

        Series s = new Series("Dark", 2017, "Μυστήριο", 3, "Louis Hofmann");
        s.setStartDate("01/01/2026"); s.setEndDate("20/02/2026"); s.setCurrentSeason(3); s.setCurrentEpisode(8);
        s.setEpisodeCount(26); s.setEpisodeRuntime(55);

        Book b = new Book("Η Οδύσσεια", -700, "Έπος", "Όμηρος", 400);
        b.setPublisher("Πατάκη"); b.setStartDate("01/06/2026"); b.setCurrentPage(120);

        VideoGame g = new VideoGame("The Witcher 3", 2015, "RPG", "CD Projekt Red", "PC");
        g.setStartDate("01/01/2025"); g.setEndDate("01/04/2025"); g.setHasPlatinum(true); g.setPlatinumDate("05/04/2025");
        g.setProgressPercent(100); g.setHoursPlayed(140);
        return new ArrayList<>(List.of(m, s, b, g));
    }

    void testRoundTripIsStable() {
        String json1 = JsonCodec.toJson(sample());
        String json2 = JsonCodec.toJson(JsonCodec.fromJson(json1));
        Check.eq(json1, json2, "toJson(fromJson(x)) πρέπει να δίνει το ίδιο κείμενο");
    }

    void testRoundTripKeepsTypesAndFields() {
        List<MediaItem> back = JsonCodec.fromJson(JsonCodec.toJson(sample()));
        Check.eq(4, back.size());
        Movie m = (Movie) back.get(0);
        Check.eq("Christopher Nolan", m.getDirector());
        Check.eq(148, m.getRuntime());
        Check.yes(m.isFavorite(), "favorite");
        Check.eq(List.of("mind", "heist"), m.getTags());
        Check.eq(2, m.getWatchLog().size());
        Check.eq("πρώτη φορά", m.getWatchLog().get(0).getNote());
        Check.eq(2.5, m.getFranchiseOrder());
        Check.eq("Κατερίνα", m.getLentTo());
        Series s = (Series) back.get(1);
        Check.eq(3, s.getSeasons()); Check.eq(8, s.getCurrentEpisode()); Check.eq(55, s.getEpisodeRuntime());
        Book b = (Book) back.get(2);
        Check.eq(-700, b.getYear(), "αρνητικό έτος (π.Χ.)"); Check.eq(120, b.getCurrentPage());
        VideoGame g = (VideoGame) back.get(3);
        Check.yes(g.hasPlatinum(), "platinum"); Check.eq("05/04/2025", g.getPlatinumDate()); Check.eq(140, g.getHoursPlayed());
    }

    void testSpecialCharactersSurvive() {
        MediaItem m = JsonCodec.fromJson(JsonCodec.toJson(sample())).get(0);
        Check.eq("Είπε \"γεια\"\nκαι έφυγε \\ τέλος\tκαι 😀", m.getNotes());
    }

    void testIdsArePreserved() {
        List<MediaItem> s = sample();
        List<MediaItem> back = JsonCodec.fromJson(JsonCodec.toJson(s));
        for (int i = 0; i < s.size(); i++) Check.eq(s.get(i).getId(), back.get(i).getId(), "id #" + i);
    }

    void testOldFileWithoutIdGetsUniqueIds() {
        List<MediaItem> l = JsonCodec.fromJson("[{\"type\":\"movie\",\"title\":\"A\"},{\"type\":\"movie\",\"title\":\"B\"}]");
        Check.no(l.get(0).getId().isBlank(), "id δημιουργείται");
        Check.no(l.get(0).getId().equals(l.get(1).getId()), "τα id είναι μοναδικά");
    }

    void testEmptyCollection() {
        Check.eq(0, JsonCodec.fromJson(JsonCodec.toJson(new ArrayList<>())).size());
    }

    void testUnknownTypeIsSkipped() {
        List<MediaItem> l = JsonCodec.fromJson("[{\"type\":\"vinyl\",\"title\":\"x\"},{\"type\":\"book\",\"title\":\"y\",\"pages\":10}]");
        Check.eq(1, l.size()); Check.eq("y", l.get(0).getTitle());
    }

    void testLenientNumbersAndMissingFields() {
        // παλιο/χειροποιητο αρχειο: αριθμοι ως strings, ελλειποντα πεδια
        MediaItem m = JsonCodec.fromJson("[{\"type\":\"series\",\"title\":\"X\",\"year\":\"1999\",\"seasons\":\"4\"}]").get(0);
        Check.eq(1999, m.getYear()); Check.eq(4, ((Series) m).getSeasons());
        Check.eq("", m.getGenre()); Check.eq(0, m.getRating()); Check.eq(List.of(), m.getTags());
    }

    void testRatingIsClamped() {
        MediaItem m = JsonCodec.fromJson("[{\"type\":\"movie\",\"title\":\"X\",\"rating\":9}]").get(0);
        Check.eq(5, m.getRating());
    }

    void testMalformedJsonGivesClearError() {
        JsonCodec.JsonParseException e = Check.throwsEx(JsonCodec.JsonParseException.class,
                () -> JsonCodec.fromJson("[{\"type\": \"movie\", \"title\": \"Incep"));
        Check.yes(e.getMessage().startsWith("Μη έγκυρο JSON"), "μήνυμα: " + e.getMessage());
        Check.throwsEx(JsonCodec.JsonParseException.class, () -> JsonCodec.fromJson(""));
        Check.throwsEx(JsonCodec.JsonParseException.class, () -> JsonCodec.fromJson("[1, 2"));
    }

    void testUnicodeEscapesAreDecoded() {
        MediaItem m = JsonCodec.fromJson("[{\"type\":\"movie\",\"title\":\"\\u0391\\u03b8\\u03ae\\u03bd\\u03b1\"}]").get(0);
        Check.eq("Αθήνα", m.getTitle());
    }
}
