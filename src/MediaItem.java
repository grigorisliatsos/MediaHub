import java.util.*;

public abstract class MediaItem {
    private String title;
    private int year;
    private String genre;
    private int rating = 0;
    private String watchDate = "";
    private String imagePath = "";
    private String notes = "";
    private Status status = Status.NONE;
    private boolean favorite = false;
    private List<String> tags = new ArrayList<>();
    private long added = 0L;
    private String id = UUID.randomUUID().toString();   // σταθερο αναγνωριστικο (για λιστες/κατατάξεις)
    private List<LogEntry> watchLog = new ArrayList<>(); // επαναληψεις: ξαναειδα / ξαναδιαβασα / ξαναπαιξα
    private List<String> quotes = new ArrayList<>();     // αγαπημενα αποσπασματα
    private String franchise = "";                       // σειρα/franchise, π.χ. «Dune»
    private double franchiseOrder = 0;                   // θεση μεσα στη σειρα (1, 2, 2.5 …)
    private String format = "";                          // "" | physical | digital | streaming
    private String whereToGet = "";                      // π.χ. Netflix, Kindle, Steam, ραφι σαλονιου
    private String lentTo = "";                          // σε ποιον το δανεισα
    private String lentDate = "";
    private String externalId = "";                      // π.χ. tmdb:tv:1396 (για ελεγχο νεας σεζον)

    /** Μια επανάληψη (ξαναπαρακολούθηση / ξαναδιάβασμα / ξαναπαίξιμο) με δική της βαθμολογία. */
    public static final class LogEntry {
        private String date; private int rating; private String note;
        public LogEntry(String date, int rating, String note) {
            this.date = date == null ? "" : date.trim();
            this.rating = Math.max(0, Math.min(5, rating));
            this.note = note == null ? "" : note.trim();
        }
        public String getDate() { return date; }
        public int getRating() { return rating; }
        public String getNote() { return note; }
        public LogEntry copy() { return new LogEntry(date, rating, note); }
    }

    public MediaItem(String title, int year, String genre) {
        setTitle(title);
        setYear(year);
        setGenre(genre);
        this.added = System.currentTimeMillis();
    }

    public abstract String getInfo();
    public abstract String getType();

    /** Επιστρέφει ένα ανεξάρτητο, βαθύ αντίγραφο αυτού του στοιχείου (π.χ. για undo). */
    public abstract MediaItem copy();

    /** Βοηθητική για τις υποκλάσεις: αντιγράφει τα κοινά (μη ειδικά ανά τύπο) πεδία σε ένα ήδη φτιαγμένο αντίγραφο. */
    protected void copyCommonFieldsTo(MediaItem target) {
        target.setRating(rating);
        target.setWatchDate(watchDate);
        target.setImagePath(imagePath);
        target.setNotes(notes);
        target.setStatusKey(getStatusKey());
        target.setFavorite(favorite);
        target.setTags(new ArrayList<>(tags));
        target.setAdded(added);
        target.id = id;
        target.watchLog = new ArrayList<>();
        for (LogEntry e : watchLog) target.watchLog.add(e.copy());
        target.quotes = new ArrayList<>(quotes);
        target.franchise = franchise; target.franchiseOrder = franchiseOrder;
        target.format = format; target.whereToGet = whereToGet;
        target.lentTo = lentTo; target.lentDate = lentDate;
        target.externalId = externalId;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title == null ? "" : title.trim(); }

    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }

    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre == null ? "" : genre.trim(); }

    public int getRating() { return rating; }
    public void setRating(int rating) {
        if (rating < 0) rating = 0;
        if (rating > 5) rating = 5;
        this.rating = rating;
    }

    public String getWatchDate() { return watchDate; }
    public void setWatchDate(String watchDate) { this.watchDate = watchDate == null ? "" : watchDate.trim(); }

    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath == null ? "" : imagePath.trim(); }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes.trim(); }

    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status == null ? Status.NONE : status; }
    public String getStatusKey() { return status.getKey(); }
    public void setStatusKey(String key) { this.status = Status.fromKey(key); }

    public boolean isFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }
    public void toggleFavorite() { this.favorite = !this.favorite; }

    public List<String> getTags() { return new ArrayList<>(tags); }
    public void setTags(List<String> tags) {
        this.tags = new ArrayList<>();
        if (tags == null) return;
        for (String tag : tags) addTag(tag);
    }
    public void addTag(String tag) {
        if (tag == null) return;
        String cleaned = tag.trim();
        if (!cleaned.isEmpty() && !tags.contains(cleaned)) tags.add(cleaned);
    }
    public void removeTag(String tag) {
        if (tag == null) return;
        tags.remove(tag.trim());
    }
    public void clearTags() { tags.clear(); }

    public long getAdded() { return added; }
    public void setAdded(long added) { this.added = added; }

    public String getId() { return id; }
    public void setId(String id) { if (id != null && !id.isBlank()) this.id = id.trim(); }

    public List<LogEntry> getWatchLog() { return new ArrayList<>(watchLog); }
    public void setWatchLog(List<LogEntry> log) { this.watchLog = log == null ? new ArrayList<>() : new ArrayList<>(log); }

    public List<String> getQuotes() { return new ArrayList<>(quotes); }
    public void setQuotes(List<String> q) {
        this.quotes = new ArrayList<>();
        if (q != null) for (String s : q) if (s != null && !s.isBlank()) quotes.add(s.trim());
    }

    public String getFranchise() { return franchise; }
    public void setFranchise(String f) { this.franchise = f == null ? "" : f.trim(); }
    public double getFranchiseOrder() { return franchiseOrder; }
    public void setFranchiseOrder(double o) { this.franchiseOrder = Math.max(0, o); }

    public String getFormat() { return format; }
    public void setFormat(String f) { this.format = f == null ? "" : f.trim(); }
    public String getWhereToGet() { return whereToGet; }
    public void setWhereToGet(String w) { this.whereToGet = w == null ? "" : w.trim(); }
    public String getLentTo() { return lentTo; }
    public void setLentTo(String l) { this.lentTo = l == null ? "" : l.trim(); }
    public String getLentDate() { return lentDate; }
    public void setLentDate(String d) { this.lentDate = d == null ? "" : d.trim(); }
    public boolean isLent() { return !lentTo.isEmpty(); }

    public String getExternalId() { return externalId; }
    public void setExternalId(String e) { this.externalId = e == null ? "" : e.trim(); }

    /** Πόσες φορές έχει ολοκληρωθεί συνολικά (η αρχική + οι επαναλήψεις). */
    public int getTimesCompleted() { return ("completed".equals(getStatusKey()) ? 1 : 0) + watchLog.size(); }

    /** Λεπτά για μία πλήρη «διαδρομή» (μια προβολή, μια ανάγνωση…). 0 αν δεν ξέρουμε. */
    public int getMinutesPerRun() { return 0; }

    /** Λεπτά της τρέχουσας (μισοτελειωμένης) διαδρομής, για ό,τι είναι σε εξέλιξη. */
    public int getMinutesInProgress() { return 0; }

    /** Αν ο χρόνος είναι εκτίμηση (π.χ. βιβλία: από τις σελίδες). */
    public boolean isTimeEstimated() { return false; }

    /** Προοδος 0..1 για τη μπαρα προοδου, ή -1 αν δεν εχει νοημα / δεν εχει οριστει. */
    public double getProgressFraction() { return -1; }

    /** Συντομη περιγραφη προοδου (π.χ. «σελ. 120/350»), ή "" αν δεν υπαρχει. */
    public String getProgressLabel() { return ""; }

    @Override
    public String toString() {
        return getType() + ": " + title + " (" + year + ")";
    }
}
