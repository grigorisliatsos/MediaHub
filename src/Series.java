public class Series extends MediaItem {
    private int seasons;
    private String actors;
    private String startDate = "";
    private String endDate = "";
    private int currentSeason = 0;
    private int currentEpisode = 0;
    private int episodeCount = 0;     // συνολο επεισοδιων
    private int episodeRuntime = 0;   // λεπτα ανα επεισοδιο

    public Series(String title, int year, String genre, int seasons, String actors) {
        super(title, year, genre);
        setSeasons(seasons);
        setActors(actors);
    }

    public int getSeasons() { return seasons; }
    public void setSeasons(int seasons) { this.seasons = Math.max(0, seasons); }

    public String getActors() { return actors; }
    public void setActors(String actors) { this.actors = actors == null ? "" : actors.trim(); }

    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate == null ? "" : startDate.trim(); }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate == null ? "" : endDate.trim(); }

    public int getCurrentSeason() { return currentSeason; }
    public void setCurrentSeason(int s) { this.currentSeason = Math.max(0, s); }
    public int getCurrentEpisode() { return currentEpisode; }
    public void setCurrentEpisode(int e) { this.currentEpisode = Math.max(0, e); }

    @Override public double getProgressFraction() {
        if (seasons <= 0 || currentSeason <= 0) return -1;
        double done = (currentSeason - 1) + (currentEpisode > 0 ? 0.5 : 0);
        return Math.max(0, Math.min(1.0, done / seasons));
    }
    @Override public String getProgressLabel() {
        if (currentSeason <= 0) return "";
        String s = "Σεζόν " + currentSeason + (seasons > 0 ? "/" + seasons : "");
        return currentEpisode > 0 ? s + " · Επ. " + currentEpisode : s;
    }

    public int getEpisodeCount() { return episodeCount; }
    public void setEpisodeCount(int n) { this.episodeCount = Math.max(0, n); }
    public int getEpisodeRuntime() { return episodeRuntime; }
    public void setEpisodeRuntime(int m) { this.episodeRuntime = Math.max(0, m); }
    @Override public int getMinutesPerRun() { return episodeCount * episodeRuntime; }
    @Override public int getMinutesInProgress() {
        if (episodeRuntime <= 0 || currentSeason <= 0) return 0;
        int perSeason = seasons > 0 && episodeCount > 0 ? Math.round((float) episodeCount / seasons) : 0;
        return ((currentSeason - 1) * perSeason + currentEpisode) * episodeRuntime;
    }

    @Override public String getType() { return "Σειρά"; }

    @Override
    public MediaItem copy() {
        Series c = new Series(getTitle(), getYear(), getGenre(), seasons, actors);
        c.setStartDate(startDate); c.setEndDate(endDate);
        c.setCurrentSeason(currentSeason); c.setCurrentEpisode(currentEpisode);
        c.setEpisodeCount(episodeCount); c.setEpisodeRuntime(episodeRuntime);
        copyCommonFieldsTo(c);
        return c;
    }

    @Override
    public String getInfo() {
        return "Σειρά: " + getTitle() + " | Έτος: " + getYear() + " | Είδος: " + getGenre()
             + " | Σεζόν: " + seasons + " | Ηθοποιοί: " + actors;
    }
}
