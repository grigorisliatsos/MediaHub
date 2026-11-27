import java.awt.*;

/**
 * Θέμα της εφαρμογής: παλέτα χρωμάτων (ανοιχτό/σκούρο), χρώμα έμφασης, χρώματα ανά τύπο
 * καταχώρησης και κατάστασης, και γραμματοσειρές.
 *
 * Όλα είναι στατικά και διαβάζονται κάθε φορά που ζωγραφίζεται κάτι, οπότε μια αλλαγή
 * θέματος (darkMode / accentIndex) φαίνεται μόλις ξαναχτιστεί το UI.
 */
final class Theme {

    private Theme() {}

    // ── Palette ───────────────────────────────────────────────────────────────
    static boolean darkMode = false;
    static String  themeMode = "light";          // "light" | "dark" | "system"

    // Χρωματα εμφασης που μπορει να διαλεξει ο χρηστης (Ρυθμισεις)
    static final String[] ACCENT_NAMES = {"Πετρόλ", "Μπλε", "Μωβ", "Πράσινο", "Πορτοκαλί", "Ροζ"};
    static final Color[]  ACCENTS = {
            new Color(11,130,134), new Color(37,99,235), new Color(124,58,237),
            new Color(22,140,74),  new Color(217,105,12), new Color(214,51,108)};
    static int accentIndex = 0;

    static Color bg()       { return darkMode ? new Color(13,13,18)    : new Color(248,248,246); }
    static Color surface()  { return darkMode ? new Color(27,27,35)    : Color.WHITE; }
    static Color surface2() { return darkMode ? new Color(45,45,58)    : new Color(243,242,239); }
    static Color border()   { return darkMode ? new Color(76,76,94)    : new Color(218,216,210); }
    static Color txt()      { return darkMode ? new Color(245,245,250) : new Color(22,22,20); }
    static Color txtMuted() { return darkMode ? new Color(172,172,185) : new Color(115,113,108); }

    static Color accent()   { return ACCENTS[Math.max(0, Math.min(ACCENTS.length-1, accentIndex))]; }
    static Color accentHov(){ return mix(accent(), Color.BLACK, 0.2f); }
    // Απαλη αποχρωση του accent για φοντα (π.χ. μπαρα ατομου, επιλεγμενες καρτες)
    static Color accentSoft(){ return mix(accent(), darkMode ? new Color(13,13,18) : Color.WHITE, darkMode ? 0.72f : 0.86f); }
    static Color mix(Color a, Color b, float t) {
        return new Color((int)(a.getRed()+(b.getRed()-a.getRed())*t), (int)(a.getGreen()+(b.getGreen()-a.getGreen())*t),
                (int)(a.getBlue()+(b.getBlue()-a.getBlue())*t));
    }

    static Color movieCol()  { return darkMode ? new Color(37,99,235)   : new Color(55,138,221); }
    static Color movieBg()   { return darkMode ? new Color(23,37,84)    : new Color(230,241,251); }
    static Color seriesCol() { return darkMode ? new Color(124,58,237)  : new Color(99,60,210); }
    static Color seriesBg()  { return darkMode ? new Color(46,16,101)   : new Color(237,233,254); }
    static Color bookCol()   { return darkMode ? new Color(16,185,129)  : new Color(5,120,85); }
    static Color bookBg()    { return darkMode ? new Color(6,78,59)     : new Color(209,250,229); }
    static Color gameCol()   { return darkMode ? new Color(245,158,11)  : new Color(180,100,0); }
    static Color gameBg()    { return darkMode ? new Color(78,52,4)     : new Color(254,243,199); }

    static Color starOn()   { return new Color(251,191,36); }
    static Color starOff()  { return darkMode ? new Color(80,80,98)    : new Color(209,207,200); }
    static Color danger()   { return new Color(239,68,68); }
    static Color dangerBg() { return darkMode ? new Color(69,10,10)    : new Color(254,226,226); }
    static Color editCol()  { return new Color(16,185,129); }
    static Color editBg()   { return darkMode ? new Color(6,78,59)     : new Color(209,250,229); }

    static Font FONT_TITLE = Fonts.ui(Font.BOLD,  20);
    static Font FONT_CARD  = Fonts.ui(Font.BOLD,  13);
    static Font FONT_BODY  = Fonts.ui(Font.PLAIN, 13);
    static Font FONT_SMALL = Fonts.ui(Font.PLAIN, 11);
    static Font FONT_LABEL = Fonts.ui(Font.BOLD,  10);
    static Font FONT_SYM   = Fonts.symbol(Font.PLAIN, 13);
    static Font FONT_SYM_L = Fonts.symbol(Font.PLAIN, 20);

    /** Ξαναφτιαχνει τις γραμματοσειρες (μετα απο αλλαγη μεγεθους γραμματων). */
    static void reloadFonts() {
        FONT_TITLE = Fonts.ui(Font.BOLD,  20);
        FONT_CARD = Fonts.ui(Font.BOLD,  13);
        FONT_BODY = Fonts.ui(Font.PLAIN, 13);
        FONT_SMALL = Fonts.ui(Font.PLAIN, 11);
        FONT_LABEL = Fonts.ui(Font.BOLD,  10);
        FONT_SYM = Fonts.symbol(Font.PLAIN, 13);
        FONT_SYM_L = Fonts.symbol(Font.PLAIN, 20);
    }
    static Color statusColor(String key){
        return switch (key) {
            case "pending"     -> new Color(217,119,6);
            case "in_progress" -> new Color(37,99,235);
            case "completed"   -> new Color(16,185,129);
            case "abandoned"   -> new Color(120,120,130);
            default            -> new Color(150,150,160);
        };
    }

    static Color typeCol(MediaItem i) {
        if (i instanceof Movie)     return movieCol();
        if (i instanceof Series)    return seriesCol();
        if (i instanceof Book)      return bookCol();
        if (i instanceof VideoGame) return gameCol();
        return accent();
    }
    static Color typeBg(MediaItem i) {
        if (i instanceof Movie)     return movieBg();
        if (i instanceof Series)    return seriesBg();
        if (i instanceof Book)      return bookBg();
        if (i instanceof VideoGame) return gameBg();
        return surface2();
    }
}
