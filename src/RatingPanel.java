import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

class RatingPanel extends JPanel {
    private int rating=0; private final JLabel[] stars=new JLabel[5];
    RatingPanel(){
        setOpaque(false); setLayout(new FlowLayout(FlowLayout.LEFT,4,0)); setMaximumSize(new Dimension(Integer.MAX_VALUE,28));
        for(int i=1;i<=5;i++){
            final int val=i; JLabel s=new JLabel("\u2606"); s.setFont(Theme.FONT_SYM_L); s.setForeground(Theme.starOff());
            s.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            s.addMouseListener(new MouseAdapter(){
                public void mouseClicked(MouseEvent e){rating=val;updateStars();}
                public void mouseEntered(MouseEvent e){highlight(val);}
                public void mouseExited(MouseEvent e){updateStars();}
            });
            stars[i-1]=s; add(s);
        }
        JLabel hint=new JLabel("  κλικ για βαθμολόγηση"); hint.setFont(Theme.FONT_SMALL); hint.setForeground(Theme.txtMuted()); add(hint);
    }
    private void highlight(int u){for(int i=0;i<5;i++){stars[i].setText(i<u?"\u2605":"\u2606");stars[i].setForeground(i<u?Theme.starOn():Theme.starOff());}}
    private void updateStars(){for(int i=0;i<5;i++){stars[i].setText(i<rating?"\u2605":"\u2606");stars[i].setForeground(i<rating?Theme.starOn():Theme.starOff());}}
    void setRating(int r){rating=r;updateStars();}
    int  getRating(){return rating;}
    void reset(){rating=0;updateStars();}
}
