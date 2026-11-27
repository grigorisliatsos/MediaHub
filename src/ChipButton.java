import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.geom.*;

class ChipButton extends JButton {
    final String key; private boolean chipSelected;
    ChipButton(String label, String key, boolean sel) {
        super(label); this.key=key; this.chipSelected=sel;
        setFont(Theme.FONT_BODY); setFocusPainted(false); setBorderPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); setOpaque(true); updateStyle();
    }
    void setChipSelected(boolean s){chipSelected=s;updateStyle();repaint();}
    void updateStyle(){
        if(chipSelected){setBackground(Theme.accent());setForeground(Color.WHITE);}
        else{setBackground(Theme.surface2());setForeground(Theme.txt());}
        setBorder(new EmptyBorder(5,14,5,14));
    }
    protected void paintComponent(Graphics g){
        Graphics2D g2=(Graphics2D)g.create(); g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(getBackground()); g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),20,20));
        g2.dispose(); super.paintComponent(g);
    }
}
