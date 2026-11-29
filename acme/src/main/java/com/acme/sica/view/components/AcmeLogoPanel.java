package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.TextAttribute;
import java.awt.geom.RoundRectangle2D;
import java.util.Map;

/**
 * Componente de marca vectorial "ACME · SICA" sin recuadros blancos:
 * integra AcmeLogoIcon (Coyote & Correcaminos en Java2D) junto con tipografía nítida al 100% de opacidad.
 */
public final class AcmeLogoPanel extends JPanel {
    public AcmeLogoPanel(int width, int height) {
        super(new BorderLayout(11, 0));
        setOpaque(false);
        setPreferredSize(new Dimension(width, height));
        setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));

        int iconSize = Math.max(36, Math.min(54, height - 14));
        JLabel emblem = new JLabel(new AcmeLogoIcon(iconSize));
        add(emblem, BorderLayout.WEST);

        JPanel textBlock = new JPanel();
        textBlock.setOpaque(false);
        textBlock.setLayout(new BoxLayout(textBlock, BoxLayout.Y_AXIS));
        textBlock.add(Box.createVerticalGlue());

        Font brandBase = new Font("Segoe UI", Font.BOLD, height >= 68 ? 18 : 16);
        JLabel brandLabel = new JLabel("ACME · SICA");
        brandLabel.setFont(brandBase.deriveFont(Map.of(TextAttribute.TRACKING, 0.05f)));
        brandLabel.setForeground(new Color(0xF5, 0xEF, 0xE6)); // 100% opaco

        Font subBase = new Font("Segoe UI", Font.BOLD, 9);
        JLabel subLabel = new JLabel("COYOTE & ROAD RUNNER SEC");
        subLabel.setFont(subBase.deriveFont(Map.of(TextAttribute.TRACKING, 0.06f)));
        subLabel.setForeground(DesktopTheme.SAND_GOLD); // 100% opaco

        textBlock.add(brandLabel);
        textBlock.add(Box.createVerticalStrut(2));
        textBlock.add(subLabel);
        textBlock.add(Box.createVerticalGlue());

        add(textBlock, BorderLayout.CENTER);
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(1f, 1f, w - 3f, h - 3f, 16f, 16f);
            g2.setPaint(new GradientPaint(
                    0f, 0f, new Color(28, 26, 42, 185),
                    w, h, new Color(20, 19, 30, 175)
            ));
            g2.fill(shape);

            g2.setColor(new Color(230, 161, 92, 80));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(shape);
        } finally {
            g2.dispose();
        }
        super.paintComponent(g);
    }
}
