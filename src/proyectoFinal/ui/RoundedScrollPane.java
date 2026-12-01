package proyectoFinal.ui;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JScrollPane;

/** Scroll con fondo redondeado que recorta a sus hijos para respetar las esquinas. */
final class RoundedScrollPane extends JScrollPane {
    private final int arc;
    private final java.awt.Color background;

    RoundedScrollPane(Component view, java.awt.Color background, int arc) {
        super(view);
        this.background = background;
        this.arc = arc;
        setOpaque(false);
        setBorder(null);
        setViewportBorder(null);
        getViewport().setOpaque(false);
        Theme.styleScrollPane(this);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.aa(g2);
        int w = getWidth();
        int h = getHeight();
        g2.setColor(background);
        g2.fillRoundRect(0, 0, w, h, arc, arc);
        g2.setColor(Theme.BORDER_SOFT);
        g2.drawRoundRect(0, 0, w - 1, h - 1, arc, arc);
        g2.dispose();
    }

    @Override
    protected void paintChildren(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.aa(g2);
        g2.clip(new RoundRectangle2D.Float(1, 1, getWidth() - 2, getHeight() - 2,
                Math.max(0, arc - 2), Math.max(0, arc - 2)));
        super.paintChildren(g2);
        g2.dispose();
    }
}
