import javax.swing.*;
import java.awt.*;

// Οπως η ScrollableForm αλλα με γρηγορο βημα ροδας (ιδιο με το main).
class ViewPane extends JPanel implements Scrollable {
    public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 48; }
    public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 200; }
    public boolean getScrollableTracksViewportWidth()  { return true; }
    public boolean getScrollableTracksViewportHeight() { return false; }
}
