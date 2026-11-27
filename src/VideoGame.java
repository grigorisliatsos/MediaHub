public class VideoGame extends MediaItem {
    private String developer;
    private String platform;
    private String startDate = "";
    private String endDate = "";
    private boolean hasPlatinum = false;
    private String platinumDate = "";
    private int progressPercent = 0;
    private int hoursPlayed = 0;

    public VideoGame(String title, int year, String genre, String developer, String platform) {
        super(title, year, genre);
        setDeveloper(developer);
        setPlatform(platform);
    }

    public String getDeveloper() { return developer; }
    public void setDeveloper(String developer) { this.developer = developer == null ? "" : developer.trim(); }

    public String getPlatform() { return platform; }
    public void setPlatform(String platform) { this.platform = platform == null ? "" : platform.trim(); }

    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate == null ? "" : startDate.trim(); }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate == null ? "" : endDate.trim(); }

    public boolean hasPlatinum() { return hasPlatinum; }
    public void setHasPlatinum(boolean hasPlatinum) { this.hasPlatinum = hasPlatinum; }

    public String getPlatinumDate() { return platinumDate; }
    public void setPlatinumDate(String platinumDate) { this.platinumDate = platinumDate == null ? "" : platinumDate.trim(); }

    public int getProgressPercent() { return progressPercent; }
    public void setProgressPercent(int p) { this.progressPercent = Math.max(0, Math.min(100, p)); }

    @Override public double getProgressFraction() { return progressPercent <= 0 ? -1 : progressPercent / 100.0; }
    @Override public String getProgressLabel() { return progressPercent <= 0 ? "" : progressPercent + "%"; }

    public int getHoursPlayed() { return hoursPlayed; }
    public void setHoursPlayed(int h) { this.hoursPlayed = Math.max(0, h); }
    // Στα games οι ωρες ειναι οι συνολικες που επαιξες — τις μετραμε μια φορα, οχι ανα «διαδρομη»
    @Override public int getMinutesPerRun() { return hoursPlayed * 60; }

    @Override public String getType() { return "Game"; }

    @Override
    public MediaItem copy() {
        VideoGame c = new VideoGame(getTitle(), getYear(), getGenre(), developer, platform);
        c.setStartDate(startDate); c.setEndDate(endDate);
        c.setHasPlatinum(hasPlatinum); c.setPlatinumDate(platinumDate); c.setProgressPercent(progressPercent); c.setHoursPlayed(hoursPlayed);
        copyCommonFieldsTo(c);
        return c;
    }

    @Override
    public String getInfo() {
        String platInfo = hasPlatinum ? " | Platinum: Ναι (" + platinumDate + ")" : "";
        return "Game: " + getTitle() + " | Έτος: " + getYear() + " | Είδος: " + getGenre()
                + " | Developer: " + developer + " | Platform: " + platform + platInfo;
    }
}
