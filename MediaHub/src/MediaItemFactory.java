/**
 * Κατασκευάζει MediaItem από «γενικά» πεδία (τύπος + 2 ειδικά πεδία ως strings),
 * όπως έρχονται είτε από τη φόρμα προσθήκης (UI) είτε από μια γραμμή CSV.
 *
 * Πριν από αυτή την κλάση, η ίδια αντιστοίχιση τύπου -> constructor ήταν
 * αντιγραμμένη σε 3 σημεία μέσα στο Main (addItem, csvToItem, itemFromJson),
 * που σήμαινε ότι μια αλλαγή έπρεπε να γίνει σε 3 μέρη ταυτόχρονα.
 *
 * Πετάει NumberFormatException αν το αριθμητικό πεδίο (σεζόν/σελίδες) δεν
 * είναι έγκυρος αριθμός — το ίδιο συμβόλαιο που είχε και ο αρχικός κώδικας,
 * ώστε το υπάρχον catch(NumberFormatException) στους callers να συνεχίσει να δουλεύει.
 */
public final class MediaItemFactory {

    private MediaItemFactory() {}

    /**
     * type: δέχεται είτε τα storage keys ("movie","series","book","game")
     * είτε τις ελληνικές/αγγλικές ετικέτες του UI ("Ταινια","Σειρα","Βιβλιο","Video Game","Game").
     * extra1/extra2: τα δύο βασικά ειδικά πεδία ανά τύπο
     *   (movie: σκηνοθέτης/ηθοποιοί, series: σεζόν/ηθοποιοί, book: συγγραφέας/σελίδες, game: developer/platform).
     * Επιστρέφει null αν ο τύπος είναι άγνωστος.
     */
    public static MediaItem create(String type, String title, int year, String genre,
                                    String extra1, String extra2) {
        return switch (normalize(type)) {
            case "movie"  -> new Movie(title, year, genre, extra1, extra2);
            case "series" -> new Series(title, year, genre, Integer.parseInt(extra1.trim()), extra2);
            case "book"   -> new Book(title, year, genre, extra1, Integer.parseInt(extra2.trim()));
            case "game"   -> new VideoGame(title, year, genre, extra1, extra2);
            default -> null;
        };
    }

    /** Μετατρέπει οποιαδήποτε γνωστή ετικέτα (UI ή storage) στο ενιαίο εσωτερικό key. */
    public static String normalize(String type) {
        if (type == null) return "";
        return switch (type) {
            case "Ταινία", "Ταινια", "movie" -> "movie";   // και η παλια μορφη χωρις τονο (παλια CSV)
            case "Σειρά", "Σειρα", "series" -> "series";
            case "Βιβλίο", "Βιβλιο", "book" -> "book";
            case "Video Game", "Game", "game" -> "game";
            default -> type;
        };
    }
}
