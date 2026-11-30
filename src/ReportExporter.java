import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Εξαγωγή της συλλογής σε αυτόνομη αναφορά HTML (με εξώφυλλα ενσωματωμένα ως data URI),
 * έτοιμη για εκτύπωση ή αποθήκευση ως PDF από τον browser.
 */
final class ReportExporter {

    private final Main app;

    ReportExporter(Main app) { this.app = app; }
    void exportReport() { exportReport(0); }

    /** year > 0: αναφορα μονο για οσα ολοκληρωθηκαν εκεινη τη χρονια. */
    void exportReport(int year) {
        if (app.collection.isEmpty()) { app.showToast("Η συλλογή είναι κενή.", false); return; }
        if (year > 0 && completedIn(year).isEmpty()) { app.showToast("Δεν υπάρχουν ολοκληρωμένα για το " + year + ".", false); return; }
        JFileChooser fc = new JFileChooser(); fc.setDialogTitle(year > 0 ? "Αναφορά " + year + " (HTML)" : "Εξαγωγή αναφοράς (HTML)");
        fc.setAcceptAllFileFilterUsed(false);
        fc.addChoosableFileFilter(new FileNameExtensionFilter("HTML αρχείο","html"));
        fc.setSelectedFile(new File(year > 0 ? "mediahub_" + year + ".html" : "mediahub_report.html"));
        if (fc.showSaveDialog(app) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".html")) f = new File(f.getParentFile(), f.getName()+".html");
        try {
            Files.writeString(f.toPath(), year > 0 ? buildReportHtml(year) : buildReportHtml(), StandardCharsets.UTF_8);
            app.showToast("Αναφορά: " + f.getName(), true);
        } catch (IOException ex) { app.showToast("Σφάλμα εξαγωγής!", false); }
    }
    // Οσα ολοκληρωθηκαν μια χρονια, με τη σειρα ολοκληρωσης
    List<MediaItem> completedIn(int year) {
        return app.collection.stream().filter(i -> "completed".equals(i.getStatusKey()))
                .filter(i -> { LocalDate d = Fmt.completionDate(i); return d != null && d.getYear() == year; })
                .sorted(Comparator.comparing(Fmt::completionDate)).collect(Collectors.toList());
    }

    String buildReportHtml() {
        return buildReportHtml(app.collection, "MediaHub — Η συλλογή μου", null);
    }

    String buildReportHtml(int year) {
        return buildReportHtml(completedIn(year), "MediaHub — Η χρονιά μου: " + year, "Ό,τι ολοκλήρωσα το " + year);
    }

    private String buildReportHtml(List<MediaItem> items, String heading, String subtitle) {
        long movies = items.stream().filter(i->i instanceof Movie).count();
        long series = items.stream().filter(i->i instanceof Series).count();
        long books  = items.stream().filter(i->i instanceof Book).count();
        long games  = items.stream().filter(i->i instanceof VideoGame).count();
        double avg  = items.stream().mapToInt(i->i.getRating()).filter(r->r>0).average().orElse(0);
        long favs   = items.stream().filter(i->i.isFavorite()).count();
        long completed = items.stream().filter(i->"completed".equals(i.getStatusKey())).count();
        String now = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html><html lang='el'><head><meta charset='UTF-8'>");
        h.append("<title>").append(Fmt.htmlEsc(heading)).append("</title><style>");
        h.append("body{font-family:'Segoe UI',Arial,sans-serif;margin:0;background:#f4f4f1;color:#1a1a22;}");
        h.append(".wrap{max-width:900px;margin:0 auto;padding:32px 24px;}");
        h.append("h1{margin:0 0 4px;} .sub{color:#777;margin-bottom:24px;}");
        h.append(".cards{display:flex;flex-wrap:wrap;gap:12px;margin-bottom:28px;}");
        h.append(".card{background:#fff;border:1px solid #e2e2dd;border-radius:10px;padding:14px 18px;min-width:120px;}");
        h.append(".card .v{font-size:26px;font-weight:700;} .card .l{color:#888;font-size:12px;}");
        h.append("h2{margin:26px 0 10px;border-bottom:2px solid ").append(Fmt.hex(Theme.accent())).append(";padding-bottom:4px;}");
        h.append(".item{background:#fff;border:1px solid #e2e2dd;border-radius:10px;padding:12px 16px;margin-bottom:10px;}");
        h.append(".item .t{font-weight:700;font-size:15px;} .meta{color:#777;font-size:13px;margin:2px 0;}");
        h.append(".stars{color:#eab308;} .pill{display:inline-block;color:#fff;border-radius:10px;padding:1px 8px;font-size:11px;}");
        h.append(".tag{display:inline-block;background:#eef;color:" + Fmt.hex(Theme.accent()) + ";border-radius:8px;padding:1px 7px;font-size:11px;margin-right:4px;}");
        h.append(".fav{color:#e5496d;} .notes{margin-top:6px;padding:8px 10px;background:#faf9f6;border-left:3px solid " + Fmt.hex(Theme.accent()) + ";white-space:pre-wrap;font-size:13px;}");
        h.append("</style></head><body><div class='wrap'>");
        h.append("<h1>").append(Fmt.htmlEsc(heading)).append("</h1>");
        h.append("<div class='sub'>").append(subtitle == null ? "" : Fmt.htmlEsc(subtitle) + " · ").append("Δημιουργήθηκε: ").append(now).append("</div>");

        h.append("<div class='cards'>");
        h.append(reportCard("Σύνολο", String.valueOf(items.size())));
        h.append(reportCard("Ταινίες", String.valueOf(movies)));
        h.append(reportCard("Σειρές", String.valueOf(series)));
        h.append(reportCard("Βιβλία", String.valueOf(books)));
        h.append(reportCard("Games", String.valueOf(games)));
        h.append(reportCard("Μ.Ο. βαθμ.", String.format("%.1f", avg)));
        h.append(reportCard("Αγαπημένα", String.valueOf(favs)));
        h.append(reportCard("Ολοκληρωμένα", String.valueOf(completed)));
        h.append("</div>");

        String[] order = {"Ταινία","Σειρά","Βιβλίο","Game"};
        for (String t : order) {
            List<MediaItem> group = items.stream()
                    .filter(i -> Fmt.typeLabel(i).equals(t))
                    .sorted(Comparator.comparing((MediaItem i)->i.getTitle().toLowerCase()))
                    .collect(Collectors.toList());
            if (group.isEmpty()) continue;
            h.append("<h2>").append(Fmt.htmlEsc(t)).append(" (").append(group.size()).append(")</h2>");
            for (MediaItem i : group) h.append(reportItem(i));
        }
        h.append("</div></body></html>");
        return h.toString();
    }
    static String reportCard(String label, String value) {
        return "<div class='card'><div class='v'>"+Fmt.htmlEsc(value)+"</div><div class='l'>"+Fmt.htmlEsc(label)+"</div></div>";
    }
    String reportItem(MediaItem i) {
        StringBuilder b = new StringBuilder("<div class='item'>");
        b.append("<div class='t'>").append(Fmt.htmlEsc(i.getTitle())).append(" <span style='color:#999;font-weight:400'>· ").append(i.getYear()).append(" · ").append(Fmt.htmlEsc(i.getGenre())).append("</span>");
        if (i.isFavorite()) b.append(" <span class='fav'>&#9829;</span>");
        b.append("</div>");
        // λεπτομερειες ανα τυπο
        String detail;
        if (i instanceof Movie m) detail = "Σκηνοθέτης: "+Fmt.htmlEsc(m.getDirector())+" | Ηθοποιοί: "+Fmt.htmlEsc(m.getActors())+Fmt.dateStr("Παρακολ.", m.getWatchDate(), "");
        else if (i instanceof Series s) detail = "Σεζόν: "+s.getSeasons()+" | Ηθοποιοί: "+Fmt.htmlEsc(s.getActors())+Fmt.dateStr("Παρακολ.", s.getStartDate(), s.getEndDate());
        else if (i instanceof Book bk) detail = "Συγγραφέας: "+Fmt.htmlEsc(bk.getAuthor())+(bk.getPublisher().isEmpty()?"":" | Εκδότης: "+Fmt.htmlEsc(bk.getPublisher()))+" | Σελίδες: "+bk.getPages()+Fmt.dateStr("Ανάγνωση", bk.getStartDate(), bk.getEndDate());
        else { VideoGame g=(VideoGame)i; detail = "Developer: "+Fmt.htmlEsc(g.getDeveloper())+" | Platform: "+Fmt.htmlEsc(g.getPlatform())+(g.hasPlatinum()?" | 🏆 Platinum":"" )+Fmt.dateStr("Παίξιμο", g.getStartDate(), g.getEndDate()); }
        b.append("<div class='meta'>").append(detail).append("</div>");
        // αστερια + κατασταση
        b.append("<div class='meta'><span class='stars'>").append(Fmt.starsStr(i.getRating())).append("</span>");
        if (!i.getStatusKey().isEmpty()) {
            Color sc = Theme.statusColor(i.getStatusKey());
            String hex = String.format("#%02x%02x%02x", sc.getRed(), sc.getGreen(), sc.getBlue());
            b.append(" &nbsp; <span class='pill' style='background:").append(hex).append("'>").append(Fmt.htmlEsc(Main.statusLabel(i.getStatusKey()))).append("</span>");
        }
        b.append("</div>");
        if (i.getTags() != null && !i.getTags().isEmpty()) {
            b.append("<div class='meta'>");
            for (String tag : i.getTags()) b.append("<span class='tag'>#").append(Fmt.htmlEsc(tag)).append("</span>");
            b.append("</div>");
        }
        if (i.getNotes() != null && !i.getNotes().isEmpty())
            b.append("<div class='notes'>").append(Fmt.htmlEsc(i.getNotes())).append("</div>");
        b.append("</div>");
        return b.toString();
    }
}
