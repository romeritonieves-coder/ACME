package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Tarjeta elevada con estética "Desert Command" y transparencia de cristal controlada (~68% opacidad):
 * - setOpaque(false) estricto para evitar artefactos de repintado en Swing
 * - Relleno translúcido controlado (alrededor de rgba(24, 23, 36, 175)) que deja entrever el desierto
 * - Borde translúcido arena dorada rgba(230, 161, 92, 55) y hover terracota rgba(217, 93, 57, 160)
 * - Brillo especular superior de 1px (rgba(255,255,255,0.085))
 * - Los componentes hijos mantienen opacidad del 100% en textos, KPIs, botones e insignias.
 */
public class DesertCardPanel extends JPanel {
    private static final Color TOP_SURFACE = new Color(26, 25, 39, 178);
    private static final Color BOTTOM_SURFACE = new Color(21, 20, 32, 172);
    private static final Color TOP_HOVER_SURFACE = new Color(36, 33, 52, 196);
    private static final Color BOTTOM_HOVER_SURFACE = new Color(28, 26, 42, 190);
    private static final Color IDLE_BORDER = new Color(230, 161, 92, 55);
    private static final Color SPECULAR_HIGHLIGHT = new Color(255, 255, 255, 22);

    private final int cornerRadius;
    private Color hoverAccent = DesktopTheme.PRIMARY;
    private Color topAccentStrip;
    private boolean interactive;
    private boolean hovered;
    private float hoverProgress = 0f;
    private Timer hoverTimer;

    public DesertCardPanel() {
        this(new BorderLayout(), 16, new Insets(14, 16, 15, 16));
    }

    public DesertCardPanel(LayoutManager layout) {
        this(layout, 16, new Insets(14, 16, 15, 16));
    }

    public DesertCardPanel(LayoutManager layout, int cornerRadius) {
        this(layout, cornerRadius, new Insets(14, 16, 15, 16));
    }

    public DesertCardPanel(LayoutManager layout, int cornerRadius, Insets padding) {
        super(layout);
        this.cornerRadius = Math.max(8, cornerRadius);
        setOpaque(false);
        if (padding != null) {
            setBorder(BorderFactory.createEmptyBorder(
                    padding.top, padding.left, padding.bottom + 3, padding.right));
        }
    }

    public DesertCardPanel setInteractive(boolean interactive, Color accentColor) {
        this.interactive = interactive;
        if (accentColor != null) {
            this.hoverAccent = accentColor;
        }
        if (interactive) {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            ensureHoverSupport();
        } else {
            setCursor(Cursor.getDefaultCursor());
            stopAnimations();
        }
        return this;
    }

    public DesertCardPanel setTopAccentStrip(Color stripColor) {
        this.topAccentStrip = stripColor;
        repaint();
        return this;
    }

    private void ensureHoverSupport() {
        if (hoverTimer != null) {
            return;
        }
        hoverTimer = new Timer(16, e -> {
            float target = hovered ? 1f : 0f;
            float step = 0.15f;
            if (Math.abs(hoverProgress - target) <= step) {
                hoverProgress = target;
                ((Timer) e.getSource()).stop();
            } else {
                hoverProgress += hovered ? step : -step;
            }
            repaint();
        });
        hoverTimer.setCoalesce(true);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!interactive) {
                    return;
                }
                hovered = true;
                if (!hoverTimer.isRunning()) {
                    hoverTimer.start();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                if (hoverTimer != null && !hoverTimer.isRunning()) {
                    hoverTimer.start();
                }
            }
        });
    }

    public void stopAnimations() {
        if (hoverTimer != null) {
            hoverTimer.stop();
        }
        hovered = false;
        hoverProgress = 0f;
    }

    @Override
    public void removeNotify() {
        stopAnimations();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 4 || h <= 6) {
            super.paintComponent(g);
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            float cardX = 1.0f;
            float cardY = 1.0f;
            float cardW = w - 3.0f;
            float cardH = h - 5.0f;
            float r = cornerRadius;

            // 1. Sombra proyectada suave para elevación sobre el cañón desértico
            g2.setColor(new Color(0, 0, 0, 44));
            g2.fill(new RoundRectangle2D.Float(cardX + 0.5f, cardY + 3.0f, cardW, cardH, r + 2, r + 2));

            // 2. Relleno translúcido controlado (~68% opacidad)
            Color topCol = interactive
                    ? DesktopTheme.blend(TOP_SURFACE, TOP_HOVER_SURFACE, hoverProgress)
                    : TOP_SURFACE;
            Color botCol = interactive
                    ? DesktopTheme.blend(BOTTOM_SURFACE, BOTTOM_HOVER_SURFACE, hoverProgress)
                    : BOTTOM_SURFACE;

            RoundRectangle2D.Float cardShape = new RoundRectangle2D.Float(cardX, cardY, cardW, cardH, r, r);
            g2.setPaint(new GradientPaint(0f, cardY, topCol, 0f, cardY + cardH, botCol));
            g2.fill(cardShape);

            // 3. Brillo especular superior de 1px
            Shape oldClip = g2.getClip();
            g2.clip(cardShape);
            g2.setClip(0, (int) cardY, w, Math.max(8, cornerRadius / 2 + 2));
            g2.setColor(SPECULAR_HIGHLIGHT);
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(new RoundRectangle2D.Float(cardX + 0.8f, cardY + 1.0f, cardW - 1.6f, cardH, r, r));
            g2.setClip(oldClip);

            // 4. Franja superior opcional de acento (KPIs y encabezados)
            if (topAccentStrip != null) {
                Shape prevClip = g2.getClip();
                g2.clip(cardShape);
                Color solidAccent = new Color(topAccentStrip.getRed(), topAccentStrip.getGreen(), topAccentStrip.getBlue(), 235);
                g2.setPaint(new GradientPaint(
                        cardX, cardY, solidAccent,
                        cardX + cardW, cardY, DesktopTheme.blend(solidAccent, DesktopTheme.SAND_GOLD, 0.45f)
                ));
                g2.fillRect((int) cardX, (int) cardY, (int) Math.ceil(cardW), 3);
                g2.setClip(prevClip);
            }

            // 5. Halo luminoso en hover + borde translúcido sutil
            if (interactive && hoverProgress > 0.02f) {
                g2.setColor(new Color(hoverAccent.getRed(), hoverAccent.getGreen(), hoverAccent.getBlue(),
                        Math.round(46 * hoverProgress)));
                g2.setStroke(new BasicStroke(2.6f));
                g2.draw(new RoundRectangle2D.Float(cardX + 0.5f, cardY + 0.5f, cardW - 1.0f, cardH - 1.0f, r, r));
            }

            Color hoverBorderTarget = new Color(
                    hoverAccent.getRed(), hoverAccent.getGreen(), hoverAccent.getBlue(), 165);
            Color borderColor = interactive
                    ? DesktopTheme.blend(IDLE_BORDER, hoverBorderTarget, hoverProgress)
                    : IDLE_BORDER;
            g2.setColor(borderColor);
            g2.setStroke(new BasicStroke(1.0f + (interactive ? 0.35f * hoverProgress : 0f)));
            g2.draw(cardShape);
        } finally {
            g2.dispose();
        }
        super.paintComponent(g);
    }
}
