package proyectoFinal.ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JSplitPane;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;

/** Divisor fino con un indicador luminoso, en lugar del divisor gris del sistema. */
final class ModernSplitPane extends JSplitPane {
    ModernSplitPane(int orientation, java.awt.Component left, java.awt.Component right) {
        super(orientation, true, left, right);
        setBorder(null);
        setOpaque(false);
        setContinuousLayout(true);
        setResizeWeight(0.44);
        setBackground(new Color(0, 0, 0, 0));
        setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        Theme.aa(g2);
                        int w = getWidth();
                        int h = getHeight();
                        int centerX = w / 2;
                        int centerY = h / 2;

                        g2.setColor(new Color(34, 211, 238, 34));
                        g2.fillRoundRect(centerX - 4, centerY - 26, 8, 52, 8, 8);
                        g2.setColor(new Color(120, 200, 235, 150));
                        g2.fillRoundRect(centerX - 1, centerY - 18, 2, 36, 2, 2);
                        g2.setColor(new Color(255, 255, 255, 90));
                        g2.fillOval(centerX - 1, centerY - 26, 2, 2);
                        g2.fillOval(centerX - 1, centerY + 24, 2, 2);
                        g2.dispose();
                    }
                };
            }
        });
        setDividerSize(16);
    }
}
