public class Book extends MediaItem {
    private String author;
    private int pages;
    private String publisher = "";
    private String startDate = "";
    private String endDate = "";
    private int currentPage = 0;

    public Book(String title, int year, String genre, String author, int pages) {
        super(title, year, genre);
        setAuthor(author);
        setPages(pages);
    }

    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author == null ? "" : author.trim(); }

    public int getPages() { return pages; }
    public void setPages(int pages) { this.pages = Math.max(0, pages); }

    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher == null ? "" : publisher.trim(); }

    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate == null ? "" : startDate.trim(); }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate == null ? "" : endDate.trim(); }

    public int getCurrentPage() { return currentPage; }
    public void setCurrentPage(int p) { this.currentPage = Math.max(0, p); }

    @Override public double getProgressFraction() {
        if (pages <= 0 || currentPage <= 0) return -1;
        return Math.min(1.0, (double) currentPage / pages);
    }
    @Override public String getProgressLabel() {
        if (currentPage <= 0) return "";
        return pages > 0 ? "σελ. " + currentPage + "/" + pages : "σελ. " + currentPage;
    }

    /** Εκτιμηση: ~1,5 λεπτο ανα σελιδα. */
    public static final double MIN_PER_PAGE = 1.5;
    @Override public int getMinutesPerRun() { return (int) Math.round(pages * MIN_PER_PAGE); }
    @Override public int getMinutesInProgress() { return (int) Math.round(currentPage * MIN_PER_PAGE); }
    @Override public boolean isTimeEstimated() { return true; }

    @Override public String getType() { return "Βιβλίο"; }

    @Override
    public MediaItem copy() {
        Book c = new Book(getTitle(), getYear(), getGenre(), author, pages);
        c.setPublisher(publisher); c.setStartDate(startDate); c.setEndDate(endDate); c.setCurrentPage(currentPage);
        copyCommonFieldsTo(c);
        return c;
    }

    @Override
    public String getInfo() {
        return "Βιβλίο: " + getTitle() + " | Έτος: " + getYear() + " | Είδος: " + getGenre()
                + " | Συγγραφέας: " + author + " | Σελίδες: " + pages
                + (publisher.isEmpty() ? "" : " | Εκδότης: " + publisher);
    }
}
