package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;
import com.acme.sica.view.VectorIcons;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Fila superior de tarjetas KPI compactas semitransparentes para unificar todos los módulos
 * operativos con el nivel visual de "Inicio", manteniendo textos y cifras al 100% de opacidad.
 */
public final class CompactKpiStrip extends JPanel {

    public record KpiSpec(String label, String subtitle, VectorIcons.Kind icon, Color accent) {
    }

    private final List<CompactKpiTile> tiles = new ArrayList<>();

    public CompactKpiStrip(KpiSpec... specs) {
        super(new GridLayout(1, Math.max(1, specs == null ? 1 : specs.length), 12, 0));
        setOpaque(false);
        if (specs != null) {
            for (KpiSpec spec : specs) {
                CompactKpiTile tile = new CompactKpiTile(spec);
                tiles.add(tile);
                add(tile);
            }
        }
    }

    public void updateValues(long... values) {
        if (values == null) {
            return;
        }
        for (int i = 0; i < Math.min(tiles.size(), values.length); i++) {
            tiles.get(i).animateTo(values[i]);
        }
    }

    public void setRawText(int index, String text) {
        if (index >= 0 && index < tiles.size()) {
            tiles.get(index).setRawValue(text);
        }
    }

    @Override
    public void removeNotify() {
        tiles.forEach(CompactKpiTile::stopCountTimer);
        super.removeNotify();
    }

    private static final class CompactKpiTile extends DesertCardPanel {
        private final JLabel valueLabel = new JLabel("0");
        private final Timer countTimer;
        private long targetValue;
        private long startNanos;

        private CompactKpiTile(KpiSpec spec) {
            super(new BorderLayout(10, 0), 14, new Insets(10, 14, 10, 14));
            Color accent = spec.accent() == null ? DesktopTheme.PRIMARY : spec.accent();
            setTopAccentStrip(accent);

            JPanel left = new JPanel();
            left.setOpaque(false);
            left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

            JLabel titleLbl = new JLabel(spec.label());
            titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
            titleLbl.setForeground(DesktopTheme.MUTED); // 100% opaco #C8BFB0

            valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 23));
            valueLabel.setForeground(DesktopTheme.TEXT); // 100% opaco #F5EFE6

            JLabel subLbl = new JLabel(spec.subtitle());
            subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            subLbl.setForeground(DesktopTheme.MUTED);

            left.add(titleLbl);
            left.add(Box.createVerticalStrut(2));
            left.add(valueLabel);
            left.add(Box.createVerticalStrut(1));
            left.add(subLbl);
            add(left, BorderLayout.CENTER);

            add(new MiniCircleBadge(VectorIcons.of(spec.icon(), 16, accent), accent), BorderLayout.EAST);

            this.countTimer = new Timer(16, e -> {
                double raw = (System.nanoTime() - startNanos) / 380_000_000.0;
                if (raw >= 1.0) {
                    valueLabel.setText(String.valueOf(targetValue));
                    ((Timer) e.getSource()).stop();
                } else {
                    double eased = 1.0 - Math.pow(1.0 - Math.max(0.0, raw), 3.0);
                    valueLabel.setText(String.valueOf(Math.round(targetValue * eased)));
                }
            });
            this.countTimer.setCoalesce(true);
        }

        private void animateTo(long value) {
            this.targetValue = Math.max(0, value);
            if (this.targetValue == 0) {
                countTimer.stop();
                valueLabel.setText("0");
                return;
            }
            this.startNanos = System.nanoTime();
            if (!countTimer.isRunning()) {
                countTimer.start();
            }
        }

        private void setRawValue(String text) {
            countTimer.stop();
            valueLabel.setText(text == null ? "—" : text);
        }

        private void stopCountTimer() {
            countTimer.stop();
        }
    }

    private static final class MiniCircleBadge extends JComponent {
        private final Icon icon;
        private final Color accent;

        private MiniCircleBadge(Icon icon, Color accent) {
            this.icon = icon;
            this.accent = accent;
            setPreferredSize(new Dimension(34, 34));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int s = Math.min(getWidth(), getHeight()) - 2;
                int yOff = (getHeight() - s) / 2;
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 38));
                g2.fill(new Ellipse2D.Double(1, yOff, s, s));
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 105));
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(new Ellipse2D.Double(1, yOff, s, s));

                int ix = (getWidth() - icon.getIconWidth()) / 2;
                int iy = (getHeight() - icon.getIconHeight()) / 2;
                icon.paintIcon(this, g2, ix, iy);
            } finally {
                g2.dispose();
            }
        }
    }
}
