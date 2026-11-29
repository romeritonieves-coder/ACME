package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * Barra de desplazamiento minimalista de 8px de grosor, pista transparente,
 * configuración anti-artefactos para JScrollPane/JViewport translúcidos y
 * thumb redondeado en #3E3752 con hover/drag en Terracota (#D95D39).
 */
public final class ModernScrollBarUI extends BasicScrollBarUI {
    private static final int BAR_THICKNESS = 8;
    private static final Color THUMB_IDLE = new Color(0x46, 0x3E, 0x5C, 215);
    private static final Color THUMB_ACTIVE = DesktopTheme.PRIMARY;

    public static ComponentUI createUI(JComponent c) {
        return new ModernScrollBarUI();
    }

    public static void apply(JScrollPane scrollPane) {
        if (scrollPane == null) {
            return;
        }
        scrollPane.setOpaque(false);
        JViewport viewport = scrollPane.getViewport();
        if (viewport != null) {
            viewport.setOpaque(false);
            viewport.setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        }
        JScrollBar vertical = scrollPane.getVerticalScrollBar();
        if (vertical != null) {
            vertical.setUI(new ModernScrollBarUI());
            vertical.setOpaque(false);
            vertical.setUnitIncrement(16);
            vertical.setPreferredSize(new Dimension(BAR_THICKNESS, BAR_THICKNESS));
        }
        JScrollBar horizontal = scrollPane.getHorizontalScrollBar();
        if (horizontal != null) {
            horizontal.setUI(new ModernScrollBarUI());
            horizontal.setOpaque(false);
            horizontal.setUnitIncrement(16);
            horizontal.setPreferredSize(new Dimension(BAR_THICKNESS, BAR_THICKNESS));
        }
    }

    @Override
    protected void configureScrollBarColors() {
        this.thumbColor = THUMB_IDLE;
        this.trackColor = new Color(0, 0, 0, 0);
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        if (scrollbar != null && scrollbar.getOrientation() == JScrollBar.HORIZONTAL) {
            return new Dimension(super.getPreferredSize(c).width, BAR_THICKNESS);
        }
        return new Dimension(BAR_THICKNESS, super.getPreferredSize(c).height);
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return zeroButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return zeroButton();
    }

    private static JButton zeroButton() {
        JButton btn = new JButton();
        Dimension zero = new Dimension(0, 0);
        btn.setPreferredSize(zero);
        btn.setMinimumSize(zero);
        btn.setMaximumSize(zero);
        btn.setFocusable(false);
        btn.setOpaque(false);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        return btn;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        // Track transparente para integrarse sobre tarjetas translúcidas sin artefactos
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds == null || thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean active = isDragging || isThumbRollover();
            g2.setColor(active ? THUMB_ACTIVE : THUMB_IDLE);

            if (scrollbar.getOrientation() == JScrollBar.VERTICAL) {
                float x = thumbBounds.x + 1f;
                float y = thumbBounds.y + 2f;
                float w = Math.max(4f, thumbBounds.width - 2f);
                float h = Math.max(16f, thumbBounds.height - 4f);
                g2.fill(new RoundRectangle2D.Float(x, y, w, h, w, w));
            } else {
                float x = thumbBounds.x + 2f;
                float y = thumbBounds.y + 1f;
                float w = Math.max(16f, thumbBounds.width - 4f);
                float h = Math.max(4f, thumbBounds.height - 2f);
                g2.fill(new RoundRectangle2D.Float(x, y, w, h, h, h));
            }
        } finally {
            g2.dispose();
        }
    }
}
