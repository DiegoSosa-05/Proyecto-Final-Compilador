package proyectoFinal.ui;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import javax.swing.JPanel;

/** Tarjeta redondeada con degradado, borde sutil y un brillo de acento. */
class RoundedPanel extends JPanel {
    private final int arc;
    private Color accent;

    RoundedPanel(LayoutManager layout, int arc) {
        this(layout, arc, Theme.CYAN);
    }

    RoundedPanel(LayoutManager layout, int arc, Color accent) {
        super(layout);
        this.arc = arc;
        this.accent = accent;
        setOpaque(false);
    }

    void setAccent(Color accent) {
        this.accent = accent;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.aa(g2);
        int w = getWidth();
        int h = getHeight();

        if (w > 4 && h > 4) {
            // Halo de color en la esquina superior izquierda.
            g2.setPaint(new GradientPaint(0, 0, Theme.alpha(accent, 22),
                    Math.max(1, w / 2), Math.max(1, h / 2), Theme.alpha(accent, 0)));
            g2.fillRoundRect(1, 1, w - 2, h - 2, arc, arc);

            g2.setPaint(new GradientPaint(0, 0, Theme.CARD_TOP, 0, h, Theme.CARD_BOTTOM));
            g2.fillRoundRect(2, 2, w - 4, h - 4, arc - 2, arc - 2);

            g2.setColor(Theme.BORDER);
            g2.drawRoundRect(1, 1, w - 3, h - 3, arc - 2, arc - 2);

            g2.setColor(new Color(255, 255, 255, 26));
            g2.fillRoundRect(arc / 2, 2, Math.max(0, w - arc), 1, 2, 2);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
