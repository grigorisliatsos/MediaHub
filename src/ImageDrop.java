import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.dnd.*;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/**
 * Drag &amp; drop εικόνας πάνω σε ένα component: αρχείο από τον υπολογιστή, εικόνα σερμένη από
 * browser (URL — κατεβαίνει στο παρασκήνιο) ή διαδρομή αρχείου ως κείμενο.
 *
 * Χρησιμοποιείται στο εξώφυλλο του διαλόγου επεξεργασίας, στις κάρτες / στα πλακίδια της λίστας
 * και στη φωτογραφία ενός προσώπου. Όσο σέρνεται κάτι από πάνω, το component παίρνει την ιδιότητα
 * {@link #HOVER}, και οι κλάσεις που το ζωγραφίζουν καλούν {@link #paintHint} για να δείξουν
 * «άφησέ το εδώ».
 */
final class ImageDrop {

    static final String HOVER = "mediahub.dropHover";

    private ImageDrop() {}

    static void install(Main app, JComponent target, Consumer<String> onImage) {
        target.setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) {
                return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                        || s.isDataFlavorSupported(DataFlavor.stringFlavor);
            }
            @Override public boolean importData(TransferSupport s) {
                setHover(target, false);
                try {
                    if (s.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        @SuppressWarnings("unchecked")
                        List<File> files = (List<File>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                        for (File f : files) if (Fmt.isImageFile(f.getName())) { onImage.accept(f.getAbsolutePath()); return true; }
                        app.showToast("Το αρχείο δεν είναι εικόνα (jpg, png, gif, bmp)", false);
                        return false;
                    }
                    String text = ((String) s.getTransferable().getTransferData(DataFlavor.stringFlavor)).trim();
                    if (text.startsWith("http")) {
                        String url = text.split("\\s+")[0];
                        new SwingWorker<File, Void>() {
                            @Override protected File doInBackground() throws Exception { return MetadataLookup.downloadCover(url); }
                            @Override protected void done() {
                                try { File f = get(); if (f != null) onImage.accept(f.getAbsolutePath()); else app.showToast("Δεν κατέβηκε η εικόνα", false); }
                                catch (Exception ex) { app.showToast("Δεν κατέβηκε η εικόνα", false); }
                            }
                        }.execute();
                        return true;
                    }
                    File f = new File(text.replace("file://", ""));
                    if (f.exists() && Fmt.isImageFile(f.getName())) { onImage.accept(f.getAbsolutePath()); return true; }
                } catch (Exception ex) {
                    app.showToast("Δεν ήταν δυνατή η μεταφορά της εικόνας", false);
                }
                return false;
            }
        });
        // Οπτικη ενδειξη: το Swing δημιουργει DropTarget με το setTransferHandler· του προσθετουμε listener
        DropTarget dt = target.getDropTarget();
        if (dt != null) {
            try {
                dt.addDropTargetListener(new DropTargetAdapter() {
                    @Override public void dragEnter(DropTargetDragEvent e) {
                        setHover(target, e.isDataFlavorSupported(DataFlavor.javaFileListFlavor)
                                || e.isDataFlavorSupported(DataFlavor.stringFlavor));
                    }
                    @Override public void dragExit(DropTargetEvent e) { setHover(target, false); }
                    @Override public void drop(DropTargetDropEvent e)  { setHover(target, false); }
                });
            } catch (java.util.TooManyListenersException ignored) {
                // χωρις ενδειξη· το drop δουλευει κανονικα
            }
        }
    }

    private static void setHover(JComponent c, boolean on) {
        if (Boolean.valueOf(on).equals(c.getClientProperty(HOVER))) return;
        c.putClientProperty(HOVER, on);
        c.repaint();
    }

    /** Ζωγραφιζει πανω απο το component (αν σερνεται εικονα) διακεκομμενο πλαισιο και «Άφησε για εξώφυλλο». */
    static void paintHint(Graphics g, JComponent c, int x, int y, int w, int h, String text) {
        if (!Boolean.TRUE.equals(c.getClientProperty(HOVER))) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color a = Theme.accent();
        g2.setColor(new Color(a.getRed(), a.getGreen(), a.getBlue(), 46));
        RoundRectangle2D r = new RoundRectangle2D.Float(x + 1, y + 1, w - 3, h - 3, 12, 12);
        g2.fill(r);
        g2.setColor(a);
        g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{7f, 5f}, 0f));
        g2.draw(r);
        g2.setFont(Theme.FONT_CARD);
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(text) + 20, th = fm.getHeight() + 8;
        int tx = x + (w - tw) / 2, ty = y + (h - th) / 2;
        g2.fill(new RoundRectangle2D.Float(tx, ty, tw, th, th, th));
        g2.setColor(Color.WHITE);
        g2.drawString(text, tx + 10, ty + 4 + fm.getAscent());
        g2.dispose();
    }
}
