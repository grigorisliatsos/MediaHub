import javax.swing.*;
import java.awt.*;

// Panel που δεν «τεντωνει» καθετα μεσα σε BoxLayout: μεγιστο υψος = το τρεχον προτιμωμενο
class RowPanel extends JPanel {
    RowPanel(LayoutManager lm) { super(lm); }
    @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
}
