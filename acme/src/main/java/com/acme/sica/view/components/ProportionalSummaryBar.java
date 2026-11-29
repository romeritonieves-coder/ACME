package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Barra superior de mini-resumen gráfico con contadores visuales, barra segmentada
 * de proporción animada a 60 FPS y tooltip flotante al pasar el cursor.
 * Ideal para Incidentes (por severidad) y Bitácora de Auditoría (por categoría).
 */
public final class ProportionalSummaryBar extends DesertCardPanel {

    public record Segment(String label, int count, Color color) {
    }

    private final SummaryCanvas canvas = new SummaryCanvas();

    public ProportionalSummaryBar(String title) {
        super(new java.awt.BorderLayout(), 14, new Insets(10, 14, 11, 14));
        canvas.title = title == null ? "Resumen Operativo" : title;
        add(canvas, java.awt.BorderLayout.CENTER);
    }

    public void setSegments(List<Segment> segments) {
        canvas.setSegments(segments);
    }

    @Override
    public void removeNotify() {
        canvas.stopTimer();
        super.removeNotify();
    }

    private static final class SummaryCanvas extends JComponent {
        private String title = "Resumen";
        private List<Segment> segments = new ArrayList<>();
        private final List<Rectangle2D.Double> hitRects = new ArrayList<>();
        private int hoveredIndex = -1;
        private Point mousePos;
        private double animProgress = 1.0;
        private long animStartNanos;
        private final Timer animTimer;

        private SummaryCanvas() {
            setOpaque(false);
            setPreferredSize(new Dimension(500, 56));
            this.animTimer = new Timer(16, e -> {
                double raw = (System.nanoTime() - animStartNanos) / 480_000_000.0;
                if (raw >= 1.0) {
                    animProgress = 1.0;
                    ((Timer) e.getSource()).stop();
                } else {
                    animProgress = 1.0 - Math.pow(1.0 - Math.max(0.0, raw), 3.0);
                }
                repaint();
            });
            this.animTimer.setCoalesce(true);

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mousePos = e.getPoint();
                    int found = -1;
                    for (int i = 0; i < hitRects.size(); i++) {
                        if (hitRects.get(i).contains(e.getPoint())) {
                            found = i;
                            break;
                        }
                    }
                    if (found != hoveredIndex || found >= 0) {
                        hoveredIndex = found;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (hoveredIndex != -1) {
                        hoveredIndex = -1;
                        mousePos = null;
                        repaint();
                    }
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
        }

        private void setSegments(List<Segment> newSegments) {
            this.segments = newSegments == null ? new ArrayList<>() : new ArrayList<>(newSegments);
            this.animStartNanos = System.nanoTime();
            this.animProgress = 0.0;
            if (!animTimer.isRunning()) {
                animTimer.start();
            }
            repaint();
        }

        private void stopTimer() {
            animTimer.stop();
            animProgress = 1.0;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int total = 0;
                for (Segment s : segments) {
                    total += Math.max(0, s.count());
                }

                // Fila superior: Título a la izquierda y contadores tipo chip a la derecha
                g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
                g2.setColor(DesktopTheme.TEXT);
                g2.drawString(title + "  (" + total + ")", 2, 16);

                Font chipBold = new Font("Segoe UI", Font.BOLD, 11);
                Font chipPlain = new Font("Segoe UI", Font.PLAIN, 11);
                FontMetrics fmBold = g2.getFontMetrics(chipBold);
                FontMetrics fmPlain = g2.getFontMetrics(chipPlain);

                int cursorX = w - 4;
                for (int i = segments.size() - 1; i >= 0; i--) {
                    Segment s = segments.get(i);
                    String countStr = String.valueOf(s.count());
                    int itemW = 12 + fmPlain.stringWidth(s.label() + ": ") + fmBold.stringWidth(countStr) + 14;
                    cursorX -= itemW;
                    if (cursorX < 180) {
                        break;
                    }
                    g2.setColor(s.color());
                    g2.fill(new Ellipse2D.Double(cursorX, 8, 8, 8));

                    g2.setFont(chipPlain);
                    g2.setColor(DesktopTheme.MUTED);
                    String lbl = s.label() + ": ";
                    g2.drawString(lbl, cursorX + 12, 16);

                    g2.setFont(chipBold);
                    g2.setColor(DesktopTheme.TEXT);
                    g2.drawString(countStr, cursorX + 12 + fmPlain.stringWidth(lbl), 16);
                }

                // Barra inferior de proporción segmentada
                double barY = 28.0;
                double barH = 12.0;
                double trackW = Math.max(40.0, w - 4.0);

                g2.setColor(new Color(0x14, 0x13, 0x1E));
                g2.fill(new RoundRectangle2D.Double(2.0, barY, trackW, barH, barH, barH));

                hitRects.clear();
                if (total > 0) {
                    int nonZero = 0;
                    for (Segment s : segments) {
                        if (s.count() > 0) {
                            nonZero++;
                        }
                    }
                    double totalGap = Math.max(0, nonZero - 1) * 3.0;
                    double usableW = Math.max(10.0, (trackW - totalGap) * animProgress);
                    double sx = 2.0;

                    for (Segment s : segments) {
                        if (s.count() <= 0) {
                            hitRects.add(new Rectangle2D.Double(0, 0, 0, 0));
                            continue;
                        }
                        double segW = Math.max(6.0, usableW * (s.count() / (double) total));
                        RoundRectangle2D.Double segShape = new RoundRectangle2D.Double(sx, barY, segW, barH, barH, barH);
                        boolean isHov = (hitRects.size() == hoveredIndex);
                        g2.setColor(isHov ? s.color().brighter() : s.color());
                        g2.fill(segShape);
                        if (isHov) {
                            g2.setColor(DesktopTheme.TEXT);
                            g2.setStroke(new BasicStroke(1.2f));
                            g2.draw(segShape);
                        }
                        hitRects.add(new Rectangle2D.Double(sx, barY - 4, segW, barH + 8));
                        sx += segW + 3.0;
                    }
                }

                // Tooltip flotante sobre el segmento activo
                if (hoveredIndex >= 0 && hoveredIndex < segments.size() && mousePos != null && total > 0) {
                    Segment s = segments.get(hoveredIndex);
                    int pct = (int) Math.round((s.count() * 100.0) / total);
                    String tip = s.label() + ": " + s.count() + " (" + pct + "%)";
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    FontMetrics tfm = g2.getFontMetrics();
                    int tw = tfm.stringWidth(tip) + 18;
                    int th = 24;
                    int tx = Math.max(4, Math.min(w - tw - 4, mousePos.x - tw / 2));
                    int ty = 2;

                    g2.setColor(new Color(0x14, 0x13, 0x1E, 245));
                    g2.fill(new RoundRectangle2D.Float(tx, ty, tw, th, 8, 8));
                    g2.setColor(s.color());
                    g2.setStroke(new BasicStroke(1.1f));
                    g2.draw(new RoundRectangle2D.Float(tx, ty, tw, th, 8, 8));
                    g2.setColor(DesktopTheme.TEXT);
                    g2.drawString(tip, tx + 9, ty + ((th - tfm.getHeight()) / 2) + tfm.getAscent());
                }
            } finally {
                g2.dispose();
            }
        }
    }
}
