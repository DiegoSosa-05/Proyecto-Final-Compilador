package proyectoFinal.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Tablero de resumen con tarjetas de métricas y un banner de estado. */
final class SummaryView extends JPanel {
    private final StatusBanner banner = new StatusBanner();
    private final StatTile tokensTile = new StatTile("TOKENS RECONOCIDOS", Theme.CYAN);
    private final StatTile errorsTile = new StatTile("ERRORES TOTALES", Theme.RED);
    private final StatTile symbolsTile = new StatTile("VARIABLES REGISTRADAS", Theme.VIOLET);
    private final MiniStat lexicalStat = new MiniStat("Léxicos", Theme.AMBER);
    private final MiniStat syntacticStat = new MiniStat("Sintácticos", Theme.BLUE);
    private final MiniStat semanticStat = new MiniStat("Semánticos", Theme.GREEN);

    SummaryView() {
        super(new BorderLayout());
        setOpaque(false);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        banner.setAlignmentX(LEFT_ALIGNMENT);
        banner.setMaximumSize(new Dimension(Integer.MAX_VALUE, 104));
        body.add(banner);
        body.add(Box.createVerticalStrut(14));

        JPanel mainStats = new JPanel(new GridLayout(1, 3, 12, 0));
        mainStats.setOpaque(false);
        mainStats.setAlignmentX(LEFT_ALIGNMENT);
        mainStats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 98));
        mainStats.add(tokensTile);
        mainStats.add(errorsTile);
        mainStats.add(symbolsTile);
        body.add(mainStats);
        body.add(Box.createVerticalStrut(12));

        JPanel breakdown = new JPanel(new GridLayout(1, 3, 12, 0));
        breakdown.setOpaque(false);
        breakdown.setAlignmentX(LEFT_ALIGNMENT);
        breakdown.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        breakdown.add(lexicalStat);
        breakdown.add(syntacticStat);
        breakdown.add(semanticStat);
        body.add(breakdown);
        body.add(Box.createVerticalStrut(16));

        JPanel tip = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tip.setOpaque(false);
        tip.setAlignmentX(LEFT_ALIGNMENT);
        JLabel tipIcon = new JLabel("✦");
        tipIcon.setFont(Theme.ui(Font.BOLD, 13));
        tipIcon.setForeground(Theme.CYAN);
        JLabel tipText = new JLabel(
                "Cada pestaña superior muestra el detalle de una etapa del compilador.");
        tipText.setFont(Theme.ui(Font.PLAIN, 12));
        tipText.setForeground(Theme.TEXT_DIM);
        tip.add(tipIcon);
        tip.add(tipText);
        body.add(tip);
        body.add(Box.createVerticalGlue());

        add(body, BorderLayout.CENTER);
    }

    void update(int tokens, int errors, int symbols,
                int lexical, int syntactic, int semantic) {
        banner.update(errors);
        tokensTile.setValue(tokens, Theme.CYAN);
        errorsTile.setValue(errors, errors == 0 ? Theme.GREEN : Theme.RED);
        symbolsTile.setValue(symbols, Theme.VIOLET);
        lexicalStat.setValue(lexical);
        syntacticStat.setValue(syntactic);
        semanticStat.setValue(semantic);
    }

    private static final class StatTile extends RoundedPanel {
        private final JLabel valueLabel = new JLabel("0");

        StatTile(String caption, Color accent) {
            super(new BorderLayout(0, 2), 16, accent);
            setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

            JLabel captionLabel = new JLabel(caption);
            captionLabel.setFont(Theme.ui(Font.BOLD, 10));
            captionLabel.setForeground(Theme.TEXT_DIM);
            valueLabel.setFont(Theme.ui(Font.BOLD, 30));
            valueLabel.setForeground(accent);

            add(captionLabel, BorderLayout.NORTH);
            add(valueLabel, BorderLayout.CENTER);
        }

        void setValue(int value, Color color) {
            valueLabel.setText(Integer.toString(value));
            valueLabel.setForeground(color);
        }
    }

    private static final class MiniStat extends RoundedPanel {
        private final JLabel valueLabel = new JLabel("0");

        MiniStat(String caption, Color accent) {
            super(new BorderLayout(8, 0), 12, accent);
            setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 13));

            JLabel bullet = new JLabel("●");
            bullet.setFont(Theme.ui(Font.PLAIN, 9));
            bullet.setForeground(accent);

            JLabel captionLabel = new JLabel(caption);
            captionLabel.setFont(Theme.ui(Font.PLAIN, 11));
            captionLabel.setForeground(Theme.TEXT_MUTED);

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            left.setOpaque(false);
            left.add(bullet);
            left.add(captionLabel);

            valueLabel.setFont(Theme.ui(Font.BOLD, 15));
            valueLabel.setForeground(accent);

            add(left, BorderLayout.WEST);
            add(valueLabel, BorderLayout.EAST);
        }

        void setValue(int value) {
            valueLabel.setText(Integer.toString(value));
        }
    }

    private static final class StatusBanner extends JPanel {
        private final JLabel title = new JLabel();
        private final JLabel detail = new JLabel();
        private final StatusIcon icon = new StatusIcon();
        private boolean ok = true;

        StatusBanner() {
            super(new BorderLayout(14, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

            title.setFont(Theme.ui(Font.BOLD, 19));
            title.setForeground(Theme.TEXT);
            detail.setFont(Theme.ui(Font.PLAIN, 12));
            detail.setForeground(Theme.TEXT_MUTED);

            JPanel text = new JPanel();
            text.setOpaque(false);
            text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
            text.add(title);
            text.add(Box.createVerticalStrut(4));
            text.add(detail);

            add(icon, BorderLayout.WEST);
            add(text, BorderLayout.CENTER);
        }

        void update(int errors) {
            this.ok = errors == 0;
            if (ok) {
                title.setText("Análisis correcto");
                detail.setText("El programa cumple la gramática y las reglas semánticas.");
            } else {
                title.setText("Se encontraron " + errors
                        + (errors == 1 ? " error" : " errores"));
                detail.setText("Revisa la pestaña Errores para ver ubicación y sugerencia.");
            }
            icon.setOk(ok);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.aa(g2);
            Color accent = ok ? Theme.GREEN : Theme.RED;
            int w = getWidth();
            int h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, Theme.alpha(accent, 46),
                    w, h, Theme.alpha(accent, 8)));
            g2.fillRoundRect(0, 0, w, h, 18, 18);
            g2.setColor(Theme.alpha(accent, 120));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 18, 18);
            g2.setColor(new Color(255, 255, 255, 30));
            g2.fillRoundRect(18, 0, Math.max(0, w - 36), 1, 2, 2);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static final class StatusIcon extends JPanel {
        private boolean ok = true;

        StatusIcon() {
            setOpaque(false);
            setPreferredSize(new Dimension(54, 54));
        }

        void setOk(boolean ok) {
            this.ok = ok;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.aa(g2);
            Color accent = ok ? Theme.GREEN : Theme.RED;
            int size = 46;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;

            g2.setColor(Theme.alpha(accent, 28));
            g2.fillOval(x - 4, y - 4, size + 8, size + 8);
            g2.setPaint(new GradientPaint(x, y, Theme.alpha(accent, 230),
                    x + size, y + size, Theme.alpha(accent, 140)));
            g2.fillOval(x, y, size, size);

            g2.setColor(new Color(6, 16, 28));
            g2.setStroke(new java.awt.BasicStroke(2.6f,
                    java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            int cx = x + size / 2;
            int cy = y + size / 2;
            if (ok) {
                g2.drawLine(cx - 7, cy, cx - 2, cy + 6);
                g2.drawLine(cx - 2, cy + 6, cx + 8, cy - 7);
            } else {
                g2.drawLine(cx, cy - 8, cx, cy + 3);
                g2.fillOval(cx - 1, cy + 7, 3, 3);
            }
            g2.dispose();
        }
    }
}
