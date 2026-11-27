/** Δημιουργία καταχώρησης από τα πεδία της φόρμας ή μιας γραμμής CSV. */
class MediaItemFactoryTest {

    void testCreatesEachTypeFromStorageKeys() {
        Check.yes(MediaItemFactory.create("movie", "A", 2000, "g", "Dir", "Act") instanceof Movie m && m.getDirector().equals("Dir"), "movie");
        Check.yes(MediaItemFactory.create("series", "A", 2000, "g", "3", "Act") instanceof Series s && s.getSeasons() == 3, "series");
        Check.yes(MediaItemFactory.create("book", "A", 2000, "g", "Auth", "250") instanceof Book b && b.getPages() == 250, "book");
        Check.yes(MediaItemFactory.create("game", "A", 2000, "g", "Dev", "PC") instanceof VideoGame v && v.getPlatform().equals("PC"), "game");
    }

    void testAcceptsUiLabelsWithAndWithoutAccents() {
        Check.yes(MediaItemFactory.create("Ταινία", "A", 0, "", "", "") instanceof Movie, "Ταινία");
        Check.yes(MediaItemFactory.create("Ταινια", "A", 0, "", "", "") instanceof Movie, "Ταινια (παλιό CSV)");
        Check.yes(MediaItemFactory.create("Σειρά", "A", 0, "", "1", "") instanceof Series, "Σειρά");
        Check.yes(MediaItemFactory.create("Βιβλιο", "A", 0, "", "", "1") instanceof Book, "Βιβλιο");
        Check.yes(MediaItemFactory.create("Video Game", "A", 0, "", "", "") instanceof VideoGame, "Video Game");
    }

    void testNumbersAreTrimmed() {
        Series s = (Series) MediaItemFactory.create("series", "A", 0, "", "  5 ", "");
        Check.eq(5, s.getSeasons());
    }

    void testInvalidNumberThrows() {
        Check.throwsEx(NumberFormatException.class, () -> MediaItemFactory.create("series", "A", 0, "", "τρεις", ""));
        Check.throwsEx(NumberFormatException.class, () -> MediaItemFactory.create("book", "A", 0, "", "x", ""));
    }

    void testUnknownTypeReturnsNull() {
        Check.eq(null, MediaItemFactory.create("vinyl", "A", 0, "", "", ""));
        Check.eq(null, MediaItemFactory.create(null, "A", 0, "", "", ""));
    }

    void testNormalize() {
        Check.eq("movie", MediaItemFactory.normalize("Ταινία"));
        Check.eq("game", MediaItemFactory.normalize("Game"));
        Check.eq("vinyl", MediaItemFactory.normalize("vinyl"), "άγνωστο μένει ως έχει");
        Check.eq("", MediaItemFactory.normalize(null));
    }

    void testNegativeValuesAreClamped() {
        Book b = (Book) MediaItemFactory.create("book", "A", 0, "", "", "-10");
        Check.eq(0, b.getPages());
    }
}
