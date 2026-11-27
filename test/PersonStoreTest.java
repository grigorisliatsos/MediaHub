import java.io.*;

/** Προφίλ προσώπων: ταίριασμα ονομάτων και αποθήκευση. */
class PersonStoreTest {

    final File file = new File(Check.tempDir(), "people.json");

    void testKeyIgnoresCaseAccentsAndSpaces() {
        Check.eq(PersonStore.key("Νόλαν"), PersonStore.key("  νολαν "));
        Check.eq(PersonStore.key("José"), PersonStore.key("JOSE"));
    }

    void testSaveAndReload() {
        PersonStore s = new PersonStore(file);
        s.getOrCreate("Christopher Nolan").setBio("Σκηνοθέτης");
        s.getOrCreate("Christopher Nolan").setPhotoPath("/tmp/n.png");
        s.save();
        PersonStore r = new PersonStore(file);
        Check.eq("Σκηνοθέτης", r.get("christopher nolan").getBio());
        Check.yes(r.hasPhoto("CHRISTOPHER NOLAN"), "φωτογραφία ανεξαρτήτως πεζών/κεφαλαίων");
    }

    void testEmptyProfilesAreNotSaved() {
        PersonStore s = new PersonStore(file);
        s.getOrCreate("Κανείς");
        s.save();
        Check.eq(null, new PersonStore(file).get("Κανείς"));
    }

    void testCorruptFileIsBackedUp() {
        Check.write(file, "[ { \"name\": \"A\", ");
        PersonStore s = new PersonStore(file);
        Check.eq(null, s.get("A"));
        Check.yes(new File(file.getPath() + ".bak").exists(), ".bak του κατεστραμμένου αρχείου");
    }
}
