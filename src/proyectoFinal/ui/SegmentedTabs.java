package proyectoFinal.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Timer;

/** Pestañas tipo píldora con transición animada de selección y contador de errores. */
final class SegmentedTabs extends JPanel {
    private final JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
    private final JPanel content = new JPanel(new CardLayout());
    private final List<TabPill> tabs = new ArrayList<>();
    private int selectedIndex = -1;

    SegmentedTabs() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder());
        content.setOpaque(false);
        add(bar, BorderLayout.NORTH);
        add(content, BorderLayout.CENTER);
    }

    @Override
    public void doLayout() {
        int available = getWidth() - getInsets().left - getInsets().right;
        int height = wrappedBarHeight(available);
        Dimension current = bar.getPreferredSize();
        if (current.height != height) {
            bar.setPreferredSize(new Dimension(current.width, height));
        }
        super.doLayout();
    }

    /** Alto necesario para las píldoras según el ancho disponible (una o dos filas). */
    private int wrappedBarHeight(int availableWidth) {
        FlowLayout layout = (FlowLayout) bar.getLayout();
        int hgap = layout.getHgap();
        int vgap = layout.getVgap();
        int maxWidth = Math.max(1, availableWidth - hgap * 2);
        int rowWidth = 0;
        int rowHeight = 0;
        int total = vgap * 2;

        for (TabPill pill : tabs) {
            if (!pill.isVisible()) continue;
            Dimension size = pill.getPreferredSize();
            if (rowWidth > 0 && rowWidth + hgap + size.width > maxWidth) {
                total += rowHeight + vgap;
                rowWidth = 0;
                rowHeight = 0;
            }
            if (rowWidth > 0) rowWidth += hgap;
            rowWidth += size.width;
            rowHeight = Math.max(rowHeight, size.height);
        }
        return total + rowHeight;
    }

    void addTab(String title, JComponent component) {
        final int index = tabs.size();
        TabPill pill = new TabPill(title);
        pill.addActionListener(event -> setSelectedIndex(index));
        tabs.add(pill);
        bar.add(pill);
        content.add(component, Integer.toString(index));
        if (index == 0) setSelectedIndex(0);
    }

    void setSelectedIndex(int index) {
        if (index < 0 || index >= tabs.size() || index == selectedIndex) return;
        selectedIndex = index;
        for (int i = 0; i < tabs.size(); i++) tabs.get(i).setActive(i == index);
        CardLayout layout = (CardLayout) content.getLayout();
        layout.show(content, Integer.toString(index));
    }

    void setBadge(int index, int count) {
        if (index < 0 || index >= tabs.size()) return;
        tabs.get(index).setBadge(count);
    }

    void setTabToolTip(int index, String tooltip) {
        if (index < 0 || index >= tabs.size()) return;
        tabs.get(index).setToolTipText(tooltip);
    }

    private static final class TabPill extends JButton {
        private static final int PAD = 10;

        private final String baseTitle;
        private final Timer animator;
        private boolean selected;
        private boolean hovering;
        private float progress;
        private float hover;
        private int badge;

        TabPill(String title) {
            super(title);
            this.baseTitle = title;
            setFont(Theme.ui(Font.BOLD, 11));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder());
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent event) {
                    hovering = true;
                    start();
                }

                @Override
                public void mouseExited(MouseEvent event) {
                    hovering = false;
                    start();
                }
            });
            animator = new Timer(16, event -> tick());
        }

        void setBadge(int count) {
            this.badge = count;
            revalidate();
            repaint();
        }

        void setActive(boolean value) {
            this.selected = value;
            start();
        }

        private void start() {
            if (!animator.isRunning()) animator.start();
        }

        private void tick() {
            float targetProgress = selected ? 1f : 0f;
            float targetHover = hovering ? 1f : 0f;
            boolean moving = false;
            if (Math.abs(progress - targetProgress) > 0.01f) {
                progress += (targetProgress - progress) * 0.28f;
                moving = true;
            } else {
                progress = targetProgress;
            }
            if (Math.abs(hover - targetHover) > 0.01f) {
                hover += (targetHover - hover) * 0.28f;
                moving = true;
            } else {
                hover = targetHover;
            }
            repaint();
            if (!moving) animator.stop();
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics metrics = getFontMetrics(getFont());
            int width = metrics.stringWidth(baseTitle) + PAD * 2;
            if (badge > 0) width += 19;
            return new Dimension(width, 32);
        }

        @Override
        public Dimension getMinimumSize() {
            return getPreferredSize();
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        private int textWidth() {
            return getFontMetrics(getFont()).stringWidth(baseTitle);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Theme.aa(g2);
            int w = getWidth();
            int h = getHeight();
            float p = Math.min(1f, progress);
            float hv = Math.min(1f, hover);

            if (hv > 0.01f && p < 0.99f) {
                g2.setColor(new Color(255, 255, 255, Math.round(13 * hv)));
                g2.fillRoundRect(0, 0, w, h, h, h);
            }

            if (p > 0.01f) {
                g2.setColor(Theme.alpha(Theme.CYAN, Math.round(45 * p)));
                g2.fillRoundRect(1, 1, w - 2, h - 2, h, h);
                g2.setPaint(new GradientPaint(0, 0,
                        Theme.alpha(Theme.mix(Theme.VIOLET, Theme.BLUE, 0.35f), Math.round(230 * p)),
                        w, h, Theme.alpha(Theme.BLUE, Math.round(230 * p))));
                g2.fillRoundRect(1, 1, w - 2, h - 2, h, h);
                g2.setColor(new Color(255, 255, 255, Math.round(70 * p)));
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(1, 1, w - 3, h - 3, h - 2, h - 2);
            } else {
                g2.setColor(new Color(255, 255, 255, Math.round(10 * hv)));
                g2.drawRoundRect(0, 0, w - 1, h - 1, h, h);
            }

            Color textColor = Theme.mix(Theme.TEXT_MUTED, Color.WHITE, Math.max(p, hv * 0.55f));
            g2.setFont(getFont());
            g2.setColor(textColor);
            FontMetrics metrics = g2.getFontMetrics();
            int baseline = (h - metrics.getHeight()) / 2 + metrics.getAscent();
            g2.drawString(baseTitle, PAD, baseline);

            if (badge > 0) {
                String count = badge > 99 ? "99+" : Integer.toString(badge);
                int diameter = 17;
                int x = w - PAD - diameter + 2;
                int y = (h - diameter) / 2;
                g2.setColor(new Color(248, 113, 113, Math.round(230 * Math.max(p, 0.55f))));
                g2.fillOval(x, y, diameter, diameter);
                g2.setFont(Theme.ui(Font.BOLD, 9));
                FontMetrics badgeMetrics = g2.getFontMetrics();
                int tx = x + (diameter - badgeMetrics.stringWidth(count)) / 2;
                int ty = y + (diameter - badgeMetrics.getHeight()) / 2 + badgeMetrics.getAscent();
                g2.setColor(Color.WHITE);
                g2.drawString(count, tx, ty);
            }

            g2.dispose();
        }
    }
}
