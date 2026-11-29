package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;
import com.acme.sica.view.VectorIcons;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Encabezado tipo Hero semitransparente unificado para todos los módulos operativos:
 * incluye ícono vectorial en contenedor circular translúcido, título y subtítulo con
 * 100% de opacidad para máxima legibilidad y barra de acciones alineada a la derecha.
 */
public final class ModuleHeaderBand extends DesertCardPanel {
    private final JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));

    public ModuleHeaderBand(VectorIcons.Kind iconKind, Color accent,
                            String titleText, String subtitleText, Component... actions) {
        super(new BorderLayout(14, 6), 16, new Insets(12, 16, 12, 16));
        Color effectiveAccent = accent == null ? DesktopTheme.PRIMARY : accent;
        setTopAccentStrip(effectiveAccent);

        JPanel leftCluster = new JPanel(new BorderLayout(12, 0));
        leftCluster.setOpaque(false);
        leftCluster.add(new CircularEmblem(VectorIcons.of(iconKind, 19, effectiveAccent), effectiveAccent),
                BorderLayout.WEST);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));

        JLabel title = new JLabel(titleText);
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(DesktopTheme.TEXT); // #F5EFE6 100% opaco

        JLabel subtitle = new JLabel(subtitleText);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setForeground(DesktopTheme.MUTED); // #C8BFB0 100% opaco

        titles.add(title);
        titles.add(Box.createVerticalStrut(2));
        titles.add(subtitle);
        leftCluster.add(titles, BorderLayout.CENTER);
        add(leftCluster, BorderLayout.CENTER);

        rightActions.setOpaque(false);
        rightActions.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        if (actions != null) {
            for (Component action : actions) {
                if (action != null) {
                    rightActions.add(action);
                }
            }
        }
        add(rightActions, BorderLayout.EAST);
    }

    public JPanel actionsPanel() {
        return rightActions;
    }

    private static final class CircularEmblem extends JComponent {
        private final Icon icon;
        private final Color accent;

        private CircularEmblem(Icon icon, Color accent) {
            this.icon = icon;
            this.accent = accent;
            setPreferredSize(new Dimension(40, 40));
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int s = Math.min(getWidth(), getHeight()) - 2;
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 42));
                g2.fill(new Ellipse2D.Double(1, 1, s, s));
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 120));
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(new Ellipse2D.Double(1, 1, s, s));

                int ix = (getWidth() - icon.getIconWidth()) / 2;
                int iy = (getHeight() - icon.getIconHeight()) / 2;
                icon.paintIcon(this, g2, ix, iy);
            } finally {
                g2.dispose();
            }
        }
    }
}
