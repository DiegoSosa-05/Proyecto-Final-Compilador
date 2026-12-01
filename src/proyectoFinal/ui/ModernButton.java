package proyectoFinal.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import javax.swing.JButton;
import javax.swing.Timer;

/**
 * Botón dibujado a mano con relleno degradado, halo al pasar el cursor y
 * microanimación de pulsación. No usa el Look and Feel del sistema, por lo que
 * conserva la misma apariencia en cualquier plataforma.
 */
final class ModernButton extends JButton {
    enum Variant { PRIMARY, SECONDARY, GHOST, DANGER, TINTED }
    enum Glyph { NONE, PLAY, TABLE, ERASE, SPARKLE, OPEN, SAVE }

    private static final int ARC = 14;

    private final Variant variant;
    private final Glyph glyph;
    private final boolean pulse;
    private final boolean compact;
    private final Color tintAccent;
    private final int padX;
    private final int height;
    private final Timer animator;
    private float hover;
    private float phase;
    private boolean hovering;
    private boolean pressed;

    ModernButton(String text, Variant variant, Glyph glyph, boolean pulse) {
        this(text, variant, glyph, pulse, null, false);
    }

    /** Botón compacto con color propio: se usa para las acciones secundarias. */
    ModernButton(String text, Color accent, Glyph glyph) {
        this(text, Variant.TINTED, glyph, false, accent, true);
    }

    private ModernButton(String text, Variant variant, Glyph glyph, boolean pulse,
                         Color tintAccent, boolean compact) {
        super(text);
        this.variant = variant;
        this.glyph = glyph;
        this.pulse = pulse;
        this.tintAccent = tintAccent == null ? Theme.CYAN : tintAccent;
        this.compact = compact;
        this.height = compact ? 32 : (variant == Variant.GHOST ? 38 : 42);
        this.padX = compact ? 12 : (variant == Variant.GHOST ? 13 : 19);

        setFont(Theme.ui(Font.BOLD, compact ? 11 : 13));
        setForeground(Theme.TEXT);
        setFocusPainted(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setOpaque(false);
        setRolloverEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent event) {
                hovering = true;
                startAnimator();
            }

            @Override
            public void mouseExited(MouseEvent event) {
                hovering = false;
                pressed = false;
                startAnimator();
            }

            @Override
            public void mousePressed(MouseEvent event) {
                pressed = true;
                repaint();
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                pressed = false;
                repaint();
            }
        });

        animator = new Timer(16, event -> tick());
        if (pulse) startAnimator();
    }

    private void startAnimator() {
        if (!animator.isRunning()) animator.start();
    }

    private void tick() {
        float target = hovering ? 1f : 0f;
        boolean moving = Math.abs(hover - target) > 0.01f;
        if (moving) hover += (target - hover) * 0.24f;
        else hover = target;

        if (pulse) {
            phase += 0.055f;
            if (phase > Math.PI * 2) phase -= (float) (Math.PI * 2);
        } else {
            phase = 0f;
        }

        repaint();
        if (!moving && !hovering && !pulse) animator.stop();
    }

    private int iconWidth() {
        return glyph == Glyph.NONE ? 0 : 14;
    }

    private int iconGap(int textWidth) {
        return textWidth > 0 && iconWidth() > 0 ? (compact ? 7 : 8) : 0;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics metrics = getFontMetrics(getFont());
        String text = getText() == null ? "" : getText();
        int textWidth = metrics.stringWidth(text);
        int width = textWidth + iconWidth() + iconGap(textWidth) + padX * 2;
        return new Dimension(Math.max(width, height), height);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        Theme.aa(g2);

        int w = getWidth();
        int h = getHeight();
        int y = pressed ? 1 : 0;
        float hv = Math.min(1f, hover);
        boolean enabled = isEnabled();

        Color accent;
        Color start;
        Color end;
        Color textColor;
        Color borderColor;
        boolean fillBorder = false;

        switch (variant) {
            case PRIMARY:
                accent = Theme.CYAN;
                start = Theme.mix(Theme.CYAN, Color.WHITE, 0.12f * hv);
                end = Theme.mix(Theme.BLUE, Theme.VIOLET, 0.30f + 0.30f * hv);
                textColor = new Color(5, 15, 30);
                borderColor = new Color(255, 255, 255, 95);
                fillBorder = true;
                break;
            case DANGER:
                accent = Theme.RED;
                start = Theme.mix(new Color(248, 113, 113), Color.WHITE, 0.14f * hv);
                end = new Color(220, 38, 38);
                textColor = Color.WHITE;
                borderColor = new Color(255, 255, 255, 80);
                fillBorder = true;
                break;
            case TINTED:
                accent = tintAccent;
                start = Theme.alpha(accent, 62 + Math.round(22 * hv));
                end = Theme.alpha(accent, 20 + Math.round(12 * hv));
                textColor = Theme.mix(accent, Color.WHITE, 0.34f + 0.22f * hv);
                borderColor = Theme.alpha(accent, 150 + Math.round(75 * hv));
                break;
            case GHOST:
                accent = Theme.CYAN;
                start = new Color(255, 255, 255, 8 + Math.round(8 * hv));
                end = new Color(255, 255, 255, 3 + Math.round(6 * hv));
                textColor = Theme.mix(Theme.TEXT_MUTED, Theme.TEXT, hv);
                borderColor = Theme.alpha(Theme.BORDER, 120 + Math.round(80 * hv));
                break;
            case SECONDARY:
            default:
                accent = Theme.VIOLET;
                start = Theme.mix(new Color(255, 255, 255, 16), new Color(255, 255, 255, 28), hv);
                end = Theme.mix(new Color(255, 255, 255, 7), new Color(255, 255, 255, 16), hv);
                textColor = Theme.mix(Theme.TEXT, Color.WHITE, hv);
                borderColor = Theme.mix(Theme.BORDER, Theme.alpha(Theme.CYAN, 170), hv);
                break;
        }

        if (!enabled) {
            start = new Color(60, 70, 90, 90);
            end = new Color(45, 55, 75, 90);
            textColor = Theme.TEXT_DIM;
            borderColor = Theme.alpha(Theme.BORDER, 90);
            accent = Theme.TEXT_DIM;
        }

        // Halo exterior: respira suavemente en el botón principal.
        if (enabled) {
            float breathing = pulse && !hovering
                    ? 0.10f + 0.07f * (float) ((Math.sin(phase) + 1) / 2)
                    : 0f;
            float strength = Math.max(hv * 0.30f, breathing);
            if (strength > 0.01f) {
                for (int i = 5; i >= 1; i--) {
                    g2.setColor(Theme.alpha(accent, Math.round(26 * strength * (6 - i) / 5f)));
                    g2.fillRoundRect(-i, y - i, w + i * 2, h + i * 2, ARC + i * 2, ARC + i * 2);
                }
            }
        }

        // Cuerpo del botón.
        g2.setPaint(new GradientPaint(0, y, start, w, y + h, end));
        g2.fillRoundRect(0, y, w, h, ARC, ARC);

        if (fillBorder) {
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(1, y + 1, w - 3, h - 3, ARC - 2, ARC - 2);
        } else {
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(1f));
            g2.drawRoundRect(0, y, w - 1, h - 1, ARC, ARC);
        }

        // Línea de luz superior para dar volumen.
        g2.setColor(new Color(255, 255, 255, fillBorder ? 110 : 55 + Math.round(40 * hv)));
        g2.fillRoundRect(6, y + 1, Math.max(0, w - 12), 1, 2, 2);

        if (pressed) {
            g2.setColor(new Color(0, 0, 0, 34));
            g2.fillRoundRect(0, y, w, h, ARC, ARC);
        }

        drawContent(g2, w, h, y, textColor);
        g2.dispose();
    }

    private void drawContent(Graphics2D g2, int w, int h, int y, Color color) {
        Font font = getFont();
        FontMetrics metrics = g2.getFontMetrics(font);
        String text = getText() == null ? "" : getText();
        int textWidth = metrics.stringWidth(text);
        int iconWidth = iconWidth();
        int gap = iconGap(textWidth);
        int total = textWidth + iconWidth + gap;
        int startX = (w - total) / 2;
        int centerY = y + h / 2;

        if (glyph != Glyph.NONE) {
            g2.setColor(color);
            drawGlyph(g2, startX, centerY);
        }

        if (textWidth > 0) {
            g2.setFont(font);
            g2.setColor(color);
            int baseline = centerY - metrics.getHeight() / 2 + metrics.getAscent();
            g2.drawString(text, startX + iconWidth + gap, baseline);
        }
    }

    private void drawGlyph(Graphics2D g2, int x, int centerY) {
        switch (glyph) {
            case PLAY: {
                Path2D.Float triangle = new Path2D.Float();
                triangle.moveTo(x + 1, centerY - 5.5f);
                triangle.lineTo(x + 11.5f, centerY);
                triangle.lineTo(x + 1, centerY + 5.5f);
                triangle.closePath();
                g2.fill(triangle);
                break;
            }
            case TABLE: {
                int cell = 5;
                for (int row = 0; row < 2; row++) {
                    for (int col = 0; col < 2; col++) {
                        g2.fillRoundRect(x + col * 7, centerY - 6 + row * 7, cell, cell, 2, 2);
                    }
                }
                break;
            }
            case ERASE: {
                g2.setStroke(new BasicStroke(1.7f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawRoundRect(x + 1, centerY - 4, 10, 9, 3, 3);
                g2.drawLine(x + 4, centerY - 7, x + 12, centerY - 7);
                g2.drawLine(x + 5, centerY - 7, x + 6, centerY - 5);
                g2.drawLine(x + 10, centerY - 7, x + 11, centerY - 5);
                break;
            }
            case SPARKLE: {
                g2.setStroke(new BasicStroke(1.6f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x + 7, centerY - 6, x + 7, centerY + 3);
                g2.drawLine(x + 3, centerY - 1, x + 11, centerY - 1);
                g2.drawLine(x + 4, centerY - 4, x + 10, centerY + 2);
                g2.drawLine(x + 10, centerY - 4, x + 4, centerY + 2);
                break;
            }
            case OPEN: {
                g2.setStroke(new BasicStroke(1.6f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D.Float folder = new Path2D.Float();
                folder.moveTo(x + 1, centerY - 3);
                folder.lineTo(x + 4, centerY - 3);
                folder.lineTo(x + 5.5f, centerY - 6);
                folder.lineTo(x + 9, centerY - 6);
                folder.lineTo(x + 9, centerY - 3);
                folder.lineTo(x + 12, centerY - 3);
                folder.lineTo(x + 11, centerY + 5);
                folder.lineTo(x + 1, centerY + 5);
                folder.closePath();
                g2.draw(folder);
                break;
            }
            case SAVE: {
                g2.setStroke(new BasicStroke(1.5f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawRoundRect(x + 1, centerY - 6, 11, 12, 2, 2);
                g2.drawRect(x + 4, centerY - 6, 5, 4);
                g2.drawRoundRect(x + 3, centerY + 1, 7, 5, 1, 1);
                break;
            }
            case NONE:
            default:
                break;
        }
    }
}
