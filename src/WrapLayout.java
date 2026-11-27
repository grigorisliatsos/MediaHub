import javax.swing.*;
import java.awt.*;

/**
 * FlowLayout που «σπάει» σωστά σε πολλές γραμμές μέσα σε JScrollPane.
 *
 * Το απλό FlowLayout δηλώνει preferred size σαν να χωρούσαν όλα σε μία
 * γραμμή, οπότε μέσα σε scroll pane τα στοιχεία που περισσεύουν κόβονται.
 * Εδώ το ύψος υπολογίζεται με βάση το πραγματικό διαθέσιμο πλάτος.
 */
public class WrapLayout extends FlowLayout {

    public WrapLayout(int align, int hgap, int vgap) { super(align, hgap, vgap); }

    @Override public Dimension preferredLayoutSize(Container target) { return layoutSize(target, true); }

    @Override public Dimension minimumLayoutSize(Container target) {
        Dimension d = layoutSize(target, false);
        d.width -= (getHgap() + 1);
        return d;
    }

    private Dimension layoutSize(Container target, boolean preferred) {
        synchronized (target.getTreeLock()) {
            int targetWidth = target.getSize().width;
            Container c = target;
            while (c.getSize().width == 0 && c.getParent() != null) c = c.getParent();
            targetWidth = c.getSize().width;
            if (targetWidth == 0) targetWidth = Integer.MAX_VALUE;

            Insets in = target.getInsets();
            int hgap = getHgap(), vgap = getVgap();
            int maxWidth = targetWidth - (in.left + in.right + hgap * 2);

            Dimension dim = new Dimension(0, 0);
            int rowW = 0, rowH = 0;
            for (Component m : target.getComponents()) {
                if (!m.isVisible()) continue;
                Dimension d = preferred ? m.getPreferredSize() : m.getMinimumSize();
                if (rowW + d.width > maxWidth) {
                    addRow(dim, rowW, rowH);
                    rowW = 0; rowH = 0;
                }
                if (rowW != 0) rowW += hgap;
                rowW += d.width;
                rowH = Math.max(rowH, d.height);
            }
            addRow(dim, rowW, rowH);
            dim.width += in.left + in.right + hgap * 2;
            dim.height += in.top + in.bottom + vgap * 2;

            // Μέσα σε scroll pane: να μη ζητάμε περισσότερο πλάτος απ' όσο έχει το viewport.
            Container sp = SwingUtilities.getAncestorOfClass(JScrollPane.class, target);
            if (sp != null && target.isValid()) dim.width -= (hgap + 1);
            return dim;
        }
    }

    private void addRow(Dimension dim, int rowW, int rowH) {
        dim.width = Math.max(dim.width, rowW);
        if (dim.height > 0) dim.height += getVgap();
        dim.height += rowH;
    }
}
