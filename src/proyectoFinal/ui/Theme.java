package proyectoFinal.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Paleta, tipografías y utilidades de dibujo compartidas por la interfaz. */
final class Theme {
    private Theme() { }

    static final Color BG_TOP = new Color(7, 12, 24);
    static final Color BG_BOTTOM = new Color(11, 21, 38);
    static final Color CARD_TOP = new Color(23, 35, 60);
    static final Color CARD_BOTTOM = new Color(15, 24, 43);
    static final Color CARD_INNER = new Color(11, 19, 35);
    static final Color BORDER = new Color(40, 58, 93);
    static final Color BORDER_SOFT = new Color(29, 43, 70);

    static final Color TEXT = new Color(234, 240, 250);
    static final Color TEXT_MUTED = new Color(147, 166, 194);
    static final Color TEXT_DIM = new Color(111, 131, 163);

    static final Color CYAN = new Color(34, 211, 238);
    static final Color BLUE = new Color(59, 130, 246);
    static final Color VIOLET = new Color(139, 92, 246);
    static final Color GREEN = new Color(52, 211, 153);
    static final Color RED = new Color(248, 113, 113);
    static final Color AMBER = new Color(251, 191, 36);

    static final Color EDITOR_TEXT = new Color(215, 227, 244);
    static final Color EDITOR_KEYWORD = new Color(196, 167, 255);
    static final Color EDITOR_TYPE = new Color(125, 211, 252);
    static final Color EDITOR_STRING = new Color(155, 226, 138);
    static final Color EDITOR_NUMBER = new Color(246, 178, 107);
    static final Color EDITOR_COMMENT = new Color(94, 115, 152);
    static final Color EDITOR_ANNOTATION = new Color(251, 191, 36);
    static final Color EDITOR_OPERATOR = new Color(148, 169, 201);

    static Font ui(int style, int size) {
        return new Font("Segoe UI", style, size);
    }

    static Font mono(int style, int size) {
        return new Font("Consolas", style, size);
    }

    static void aa(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    static Color alpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    static Color mix(Color from, Color to, float amount) {
        float t = Math.max(0f, Math.min(1f, amount));
        return new Color(
                Math.round(from.getRed() + (to.getRed() - from.getRed()) * t),
                Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * t),
                Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * t));
    }

    static JLabel chip(String text, Color accent) {
        JLabel label = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                aa(g2);
                g2.setColor(alpha(accent, 26));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(alpha(accent, 95));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        label.setOpaque(false);
        label.setForeground(accent);
        label.setFont(ui(Font.BOLD, 10));
        label.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
        return label;
    }

    static void styleScrollPane(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        styleScrollBar(scroll.getVerticalScrollBar());
        styleScrollBar(scroll.getHorizontalScrollBar());
    }

    static void styleScrollBar(JScrollBar bar) {
        bar.setOpaque(false);
        bar.setUnitIncrement(18);
        bar.setBlockIncrement(90);
        bar.setPreferredSize(new Dimension(10, 10));
        bar.setUI(new BasicScrollBarUI() {
            @Override
            protected void configureScrollBarColors() {
                trackColor = new Color(0, 0, 0, 0);
                thumbColor = new Color(96, 120, 158, 170);
            }

            @Override
            protected JButton createDecreaseButton(int orientation) {
                return invisibleButton();
            }

            @Override
            protected JButton createIncreaseButton(int orientation) {
                return invisibleButton();
            }

            private JButton invisibleButton() {
                JButton button = new JButton();
                button.setPreferredSize(new Dimension(0, 0));
                button.setMinimumSize(new Dimension(0, 0));
                button.setMaximumSize(new Dimension(0, 0));
                button.setBorder(BorderFactory.createEmptyBorder());
                button.setOpaque(false);
                button.setFocusable(false);
                return button;
            }

            @Override
            protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
                // Riel transparente: el fondo redondeado se ve detrás del thumb.
            }

            @Override
            protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
                if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) return;
                Graphics2D g2 = (Graphics2D) g.create();
                aa(g2);
                Color color = isThumbRollover()
                        ? new Color(130, 160, 200, 230)
                        : new Color(96, 120, 158, 185);
                g2.setColor(color);
                if (scrollbar.getOrientation() == JScrollBar.VERTICAL) {
                    int width = 6;
                    int x = thumbBounds.x + (thumbBounds.width - width) / 2;
                    g2.fillRoundRect(x, thumbBounds.y + 2, width,
                            Math.max(12, thumbBounds.height - 4), width, width);
                } else {
                    int height = 6;
                    int y = thumbBounds.y + (thumbBounds.height - height) / 2;
                    g2.fillRoundRect(thumbBounds.x + 2, y,
                            Math.max(12, thumbBounds.width - 4), height, height, height);
                }
                g2.dispose();
            }
        });
    }

    static Component dimLabel(String text, int size) {
        JLabel label = new JLabel(text);
        label.setFont(ui(Font.PLAIN, size));
        label.setForeground(TEXT_DIM);
        return label;
    }
}

