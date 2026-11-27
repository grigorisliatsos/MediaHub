public class Movie extends MediaItem {
    private String director;
    private String actors;
    private int runtime = 0;   // λεπτα

    public Movie(String title, int year, String genre, String director, String actors) {
        super(title, year, genre);
        setDirector(director);
        setActors(actors);
    }

    public String getDirector() { return director; }
    public void setDirector(String director) { this.director = director == null ? "" : director.trim(); }

    public String getActors() { return actors; }
    public void setActors(String actors) { this.actors = actors == null ? "" : actors.trim(); }

    public int getRuntime() { return runtime; }
    public void setRuntime(int r) { this.runtime = Math.max(0, r); }
    @Override public int getMinutesPerRun() { return runtime; }

    @Override public String getType() { return "Ταινία"; }

    @Override
    public MediaItem copy() {
        Movie c = new Movie(getTitle(), getYear(), getGenre(), director, actors);
        c.setRuntime(runtime);
        copyCommonFieldsTo(c);
        return c;
    }

    @Override
    public String getInfo() {
        return "Ταινία: " + getTitle() + " | Έτος: " + getYear() + " | Είδος: " + getGenre()
             + " | Σκηνοθέτης: " + director + " | Ηθοποιοί: " + actors;
    }
}
