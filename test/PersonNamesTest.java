import java.util.*;

/** Αναγνώριση παραλλαγών του ίδιου ονόματος (ώστε να μη γίνονται διπλά πρόσωπα). */
class PersonNamesTest {

    void testKeyIgnoresPunctuationAndSpacing() {
        Check.eq("jrr tolkien", PersonNames.key("J. R. R. Tolkien"));
        Check.eq("jrr tolkien", PersonNames.key("J.R.R. Tolkien"));
        Check.eq("τολκιν", PersonNames.key("Τόλκιν"));
        Check.yes(PersonNames.same("J.R.R. Tolkien", "j. r. r. tolkien"), "ίδιο με διαφορετική στίξη");
    }

    void testSimilarVariants() {
        Check.yes(PersonNames.similar("Tolkien", "J.R.R. Tolkien"), "μόνο επώνυμο");
        Check.yes(PersonNames.similar("John Ronald Reuel Tolkien", "J.R.R. Tolkien"), "αρχικά");
        Check.yes(PersonNames.similar("Tolkein", "Tolkien"), "τυπογραφικό");
        Check.yes(PersonNames.similar("J.R.R. Tolkein", "J.R.R. Tolkien"), "τυπογραφικό σε ολόκληρο όνομα");
        Check.yes(PersonNames.similar("Tolkien, J.R.R.", "J.R.R. Tolkien"), "αντεστραμμένο");
        Check.yes(PersonNames.similar("Chris Nolan", "Christopher Nolan"), "σύντομο μικρό όνομα");
        Check.yes(PersonNames.similar("E.A. Poe", "Edgar Allan Poe"), "αρχικά με φωνήεντα");
    }

    void testDifferentPeopleNotSimilar() {
        Check.no(PersonNames.similar("Joel Coen", "Ethan Coen"), "αδέρφια");
        Check.no(PersonNames.similar("Anna Smith", "Andrew Smith"), "άλλο μικρό όνομα");
        Check.no(PersonNames.similar("Tom Hardy", "Tom Hanks"), "άλλο επώνυμο");
        Check.no(PersonNames.similar("Li", "Jet Li"), "πολύ σύντομο επώνυμο");
    }

    void testSuggestion() {
        Map<String, Integer> known = new LinkedHashMap<>();
        known.put("J.R.R. Tolkien", 3);
        known.put("Christopher Nolan", 2);
        Check.eq("J.R.R. Tolkien", PersonNames.suggestion("tolkien", known));
        Check.eq(null, PersonNames.suggestion("j.r.r. tolkien", known), "υπάρχει ήδη αυτούσιο");
        Check.eq(null, PersonNames.suggestion("Ursula K. Le Guin", known), "άγνωστο");
    }

    void testReplaceInList() {
        Check.eq("J.R.R. Tolkien, Christopher Tolkien",
                PersonNames.replaceIn("Tolkien, Christopher Tolkien", "tolkien", "J.R.R. Tolkien"));
        Check.eq("J.R.R. Tolkien", PersonNames.replaceIn("J.R.R. Tolkien, Tolkien", "Tolkien", "J.R.R. Tolkien"), "χωρίς διπλά");
    }

    void testRenameItem() {
        Book b = (Book) MediaItemFactory.create("book", "Τα παιδιά του Χούριν", 2007, "", "tolkien", "300");
        Check.yes(PersonNames.rename(b, "tolkien", "J.R.R. Tolkien"), "άλλαξε");
        Check.eq("J.R.R. Tolkien", b.getAuthor());
        Check.no(PersonNames.rename(b, "Nolan", "Christopher Nolan"), "δεν αφορά");
    }
}
