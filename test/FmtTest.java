import java.time.LocalDate;

/** Μορφοποίηση τιμών για εμφάνιση. */
class FmtTest {

    void testStrictDateValidation() {
        Check.eq(null, Fmt.firstBadDate("01/02/2026", "", null, "29/02/2024"), "σωστές (και δίσεκτο)");
        Check.eq("31/02/2026", Fmt.firstBadDate("01/01/2026", "31/02/2026"), "31 Φεβρουαρίου");
        Check.eq("2026-01-01", Fmt.firstBadDate("2026-01-01"), "λάθος μορφή");
    }

    void testParseDate() {
        Check.eq(LocalDate.of(2026, 3, 12), Fmt.parseDate(" 12/03/2026 "));
        Check.eq(null, Fmt.parseDate("κάποτε"));
        Check.eq(null, Fmt.parseDate(""));
    }

    void testHoursMinutes() {
        Check.eq("", Fmt.hm(0));
        Check.eq("45 λεπτά", Fmt.hm(45));
        Check.eq("1 ώρα", Fmt.hm(60));
        Check.eq("2 ώρες", Fmt.hm(120));
        Check.eq("2 ώρ. 15 λ.", Fmt.hm(135));
    }

    void testStars() {
        Check.eq("★★★☆☆", Fmt.starsStr(3));
        Check.eq("☆☆☆☆☆", Fmt.starsStr(0));
    }

    void testHtmlEscape() {
        Check.eq("a &lt;b&gt; &amp; c<br>d", Fmt.htmlEsc("a <b> & c\nd"));
        Check.eq("", Fmt.htmlEsc(null));
    }

    void testDateRange() {
        Check.eq("", Fmt.dateRange("", ""));
        Check.eq("01/01/2026   →   σε εξέλιξη", Fmt.dateRange("01/01/2026", ""));
        Check.eq("01/01/2026   →   02/02/2026", Fmt.dateRange("01/01/2026", "02/02/2026"));
    }

    void testInitialsAndImageFiles() {
        Check.eq("TW", Fmt.initials("the witcher 3"));
        Check.eq("D", Fmt.initials("Dune"));
        Check.yes(Fmt.isImageFile("COVER.JPG"), "κεφαλαία κατάληξη");
        Check.no(Fmt.isImageFile("notes.txt"), "όχι εικόνα");
    }

    void testCompletionDateByType() {
        Movie m = new Movie("A", 0, "", "", ""); m.setWatchDate("05/05/2026");
        Book b = new Book("B", 0, "", "", 1); b.setEndDate("06/06/2026");
        Check.eq(LocalDate.of(2026, 5, 5), Fmt.completionDate(m));
        Check.eq(LocalDate.of(2026, 6, 6), Fmt.completionDate(b));
        Check.eq(null, Fmt.completionDate(new Series("S", 0, "", 1, "")));
    }
}
