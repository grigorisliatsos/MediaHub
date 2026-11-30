import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Ανίχνευση σκούρου θέματος του λειτουργικού, χωρίς εξωτερικές βιβλιοθήκες.
 *
 * Windows 10/11: διαβάζει την τιμή AppsUseLightTheme από το μητρώο (reg query).
 * macOS: ελέγχει το AppleInterfaceStyle (defaults read).
 * Αλλού επιστρέφει false (ανοιχτό θέμα).
 */
public final class SystemTheme {
    private SystemTheme() {}

    public static boolean isDark() {
        String os = System.getProperty("os.name", "").toLowerCase();
        try {
            if (os.contains("win")) {
                String out = run("reg", "query",
                        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                        "/v", "AppsUseLightTheme");
                // Γραμμή του τύπου: "    AppsUseLightTheme    REG_DWORD    0x0"
                return out != null && out.contains("AppsUseLightTheme") && out.trim().endsWith("0x0");
            }
            if (os.contains("mac")) {
                String out = run("defaults", "read", "-g", "AppleInterfaceStyle");
                return out != null && out.toLowerCase().contains("dark");
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static String run(String... cmd) throws IOException, InterruptedException {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        if (!p.waitFor(2, TimeUnit.SECONDS)) { p.destroyForcibly(); return null; }
        try (InputStream in = p.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
