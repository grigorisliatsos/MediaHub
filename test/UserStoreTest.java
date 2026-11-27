import java.io.*;
import java.util.*;

/** Χρήστες: αποθήκευση, κωδικοί (μόνο hash), διαγραφή με δυνατότητα ανάκτησης. */
class UserStoreTest {

    final File base = Check.tempDir();

    void testFreshStoreHasOnlyMainUserAndNoLogin() {
        UserStore s = new UserStore(base);
        Check.eq(1, s.all().size());
        Check.yes(s.main().isMain(), "πρώτος = κύριος");
        Check.no(s.needsLogin(), "ένας χρήστης χωρίς κωδικό -> χωρίς οθόνη εισόδου");
        Check.eq(base, s.dataDirOf(s.main()), "ο κύριος μένει στον βασικό φάκελο (συμβατότητα)");
    }

    void testAddedUserGetsOwnFolderAndTriggersLogin() throws Exception {
        UserStore s = new UserStore(base);
        UserStore.User k = s.add("Κατερίνα", new char[0]);
        Check.yes(s.dataDirOf(k).isDirectory(), "υποφάκελος χρήστη");
        Check.no(s.dataDirOf(k).equals(base), "όχι ο ίδιος φάκελος με τον κύριο");
        Check.yes(s.needsLogin(), "με 2 χρήστες εμφανίζεται επιλογή");
    }

    void testPersistsAcrossReload() throws Exception {
        UserStore s = new UserStore(base);
        UserStore.User k = s.add("Κατερίνα", "1234".toCharArray());
        s.setLastUser(k);
        UserStore r = new UserStore(base);
        Check.eq(2, r.all().size());
        Check.eq("Κατερίνα", r.lastUser().getName());
        Check.eq(UserStore.MAIN_ID, r.all().get(0).getId(), "ο κύριος πάντα πρώτος");
        Check.yes(r.get(k.getId()).hasPassword(), "ο κωδικός «θυμάται»");
    }

    void testPasswordCheck() throws Exception {
        UserStore s = new UserStore(base);
        UserStore.User k = s.add("K", "σωστός".toCharArray());
        Check.yes(s.checkPassword(k, "σωστός".toCharArray()), "σωστός κωδικός");
        Check.no(s.checkPassword(k, "λάθος".toCharArray()), "λάθος κωδικός");
        Check.no(s.checkPassword(k, null), "χωρίς κωδικό");
        Check.yes(s.checkPassword(s.main(), null), "χρήστης χωρίς κωδικό μπαίνει πάντα");
    }

    void testPasswordIsNeverStoredInPlainText() throws Exception {
        UserStore s = new UserStore(base);
        s.add("K", "SuperSecret123".toCharArray());
        String json = Check.read(new File(base, UserStore.USERS_FILE));
        Check.no(json.contains("SuperSecret123"), "ο κωδικός δεν υπάρχει στο αρχείο");
        Check.yes(json.contains("\"hash\": \"") && json.contains("\"salt\": \""), "υπάρχουν salt + hash");
    }

    void testSamePasswordGivesDifferentHashes() throws Exception {
        UserStore s = new UserStore(base);
        s.add("A", "1234".toCharArray()); s.add("B", "1234".toCharArray());
        String json = Check.read(new File(base, UserStore.USERS_FILE));
        List<String> hashes = new ArrayList<>();
        for (String part : json.split("\"hash\": \"")) if (hashes.size() < 3) hashes.add(part.split("\"")[0]);
        Check.no(hashes.get(1).equals(hashes.get(2)), "τυχαίο salt -> διαφορετικό hash");
    }

    void testRemovePasswordAndChange() throws Exception {
        UserStore s = new UserStore(base);
        UserStore.User k = s.add("K", "a".toCharArray());
        s.setPassword(k, "b".toCharArray());
        Check.yes(s.checkPassword(k, "b".toCharArray()), "νέος κωδικός");
        Check.no(s.checkPassword(k, "a".toCharArray()), "ο παλιός δεν δουλεύει");
        s.setPassword(k, new char[0]);
        Check.no(k.hasPassword(), "αφαίρεση κωδικού");
    }

    void testNamesAreUniqueIgnoringCaseAndAccents() throws Exception {
        UserStore s = new UserStore(base);
        UserStore.User k = s.add("Κατερίνα", null);
        Check.yes(s.nameTaken("κατερινα", null), "ίδιο όνομα χωρίς τόνο/κεφαλαία");
        Check.no(s.nameTaken("Κατερίνα", k), "εξαίρεση του ίδιου (μετονομασία)");
    }

    void testRemoveKeepsFolderRecoverable() throws Exception {
        UserStore s = new UserStore(base);
        UserStore.User g = s.add("Guest", null);
        File dir = s.dataDirOf(g);
        Check.write(new File(dir, "mediahub_collection.json"), "[]");
        s.remove(g);
        Check.eq(1, new UserStore(base).all().size());
        Check.no(dir.exists(), "ο αρχικός φάκελος μετακινήθηκε");
        String[] left = new File(base, UserStore.USERS_DIR).list();
        Check.yes(left.length == 1 && left[0].startsWith("_deleted_"), "κρατήθηκε ως _deleted_…: " + Arrays.toString(left));
    }

    void testMainUserCannotBeRemoved() {
        UserStore s = new UserStore(base);
        Check.throwsEx(IllegalArgumentException.class, () -> s.remove(s.main()));
    }

    void testCorruptFileFallsBackToMainAndKeepsBackup() {
        Check.write(new File(base, UserStore.USERS_FILE), "{ \"users\": [ { \"id\": ");
        UserStore s = new UserStore(base);
        Check.eq(1, s.all().size());
        Check.yes(s.main() != null, "υπάρχει κύριος χρήστης");
        Check.yes(new File(base, UserStore.USERS_FILE + ".bak").exists(), "κρατήθηκε .bak του κατεστραμμένου");
    }
}
