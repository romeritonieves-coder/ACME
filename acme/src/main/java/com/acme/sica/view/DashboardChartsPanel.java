package com.acme.sica.view;

import com.acme.sica.dto.DashboardSnapshot;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Componente ligero de visualización gráfica pintado en Java2D nativo (sin dependencias pesadas).
 * Incluye un Gráfico de Barras horizontales (Flujo de accesos) y un Gráfico de Dona (Distribución de visitas).
 */
public final class DashboardChartsPanel extends JPanel {
    private final BarChartComponent barChart = new BarChartComponent();
    private final DonutChartComponent donutChart = new DonutChartComponent();

    public DashboardChartsPanel() {
        super(new GridLayout(1, 2, 14, 0));
        setOpaque(false);
        buildUi();
    }

    private void buildUi() {
        // Tarjeta Izquierda: Gráfico de Barras
        JPanel barCard = DesktopTheme.createGlassCard(new BorderLayout(0, 10), 16);
        JPanel barHeader = new JPanel(new BorderLayout());
        barHeader.setOpaque(false);
        JLabel barTitle = new JLabel("Flujo de Accesos por Punto de Control");
        barTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        barTitle.setForeground(DesktopTheme.TEXT);
        JLabel barSubtitle = new JLabel("Volumen registrado en los accesos operativos");
        barSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        barSubtitle.setForeground(DesktopTheme.MUTED);
        barHeader.add(barTitle, BorderLayout.NORTH);
        barHeader.add(barSubtitle, BorderLayout.SOUTH);
        barCard.add(barHeader, BorderLayout.NORTH);
        barCard.add(barChart, BorderLayout.CENTER);
        add(barCard);

        // Tarjeta Derecha: Gráfico de Dona
        JPanel donutCard = DesktopTheme.createGlassCard(new BorderLayout(0, 10), 16);
        JPanel donutHeader = new JPanel(new BorderLayout());
        donutHeader.setOpaque(false);
        JLabel donutTitle = new JLabel("Distribución de Visitas / Ocupación");
        donutTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        donutTitle.setForeground(DesktopTheme.TEXT);
        JLabel donutSubtitle = new JLabel("Proporción por estado operativo en el complejo");
        donutSubtitle.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        donutSubtitle.setForeground(DesktopTheme.MUTED);
        donutHeader.add(donutTitle, BorderLayout.NORTH);
        donutHeader.add(donutSubtitle, BorderLayout.SOUTH);
        donutCard.add(donutHeader, BorderLayout.NORTH);
        donutCard.add(donutChart, BorderLayout.CENTER);
        add(donutCard);
    }

    public void updateData(List<DashboardSnapshot.ChartBarItem> bars, List<DashboardSnapshot.DonutSliceItem> donuts) {
        barChart.setData(bars);
        donutChart.setData(donuts);
    }

    /**
     * Componente Java2D que pinta barras horizontales fluidas y redondeadas con gradiente.
     */
    private static final class BarChartComponent extends JComponent {
        private List<DashboardSnapshot.ChartBarItem> items = new ArrayList<>();

        private BarChartComponent() {
            setPreferredSize(new Dimension(300, 150));
            setOpaque(false);
        }

        private void setData(List<DashboardSnapshot.ChartBarItem> newItems) {
            this.items = newItems == null ? new ArrayList<>() : new ArrayList<>(newItems);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (items.isEmpty()) {
                paintEmpty(g, "Sin datos de accesos disponibles");
                return;
            }

            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int width = getWidth();
                int height = getHeight();
                long maxVal = 1;
                for (DashboardSnapshot.ChartBarItem item : items) {
                    if (item.count() > maxVal) {
                        maxVal = item.count();
                    }
                }

                int count = items.size();
                int rowHeight = Math.max(26, height / count);
                int barH = 12;

                g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                FontMetrics fm = g2.getFontMetrics();

                for (int i = 0; i < count; i++) {
                    DashboardSnapshot.ChartBarItem item = items.get(i);
                    int y = i * rowHeight;

                    // Texto etiqueta
                    g2.setColor(DesktopTheme.TEXT);
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    String label = item.label();
                    if (label.length() > 26) {
                        label = label.substring(0, 24) + "…";
                    }
                    g2.drawString(label, 4, y + 13);

                    // Valor numérico a la derecha
                    String valStr = item.count() + " reg.";
                    g2.setColor(DesktopTheme.SECONDARY);
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    int valW = fm.stringWidth(valStr);
                    g2.drawString(valStr, width - valW - 4, y + 13);

                    // Barra track y barra de progreso
                    int barY = y + 16;
                    int trackW = width - 8;
                    g2.setColor(new Color(255, 255, 255, 12));
                    g2.fill(new RoundRectangle2D.Float(4, barY, trackW, barH, barH, barH));

                    int fillW = (int) Math.max(barH, (trackW * item.count()) / (double) maxVal);
                    GradientPaint barGradient = new GradientPaint(
                            4, barY, DesktopTheme.PRIMARY,
                            4 + fillW, barY, DesktopTheme.PRIMARY_HOVER
                    );
                    g2.setPaint(barGradient);
                    g2.fill(new RoundRectangle2D.Float(4, barY, fillW, barH, barH, barH));
                }
            } finally {
                g2.dispose();
            }
        }

        private void paintEmpty(Graphics g, String message) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(DesktopTheme.MUTED);
                g2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                FontMetrics fm = g2.getFontMetrics();
                int x = (getWidth() - fm.stringWidth(message)) / 2;
                int y = getHeight() / 2 + 4;
                g2.drawString(message, Math.max(0, x), Math.max(12, y));
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Componente Java2D que dibuja un Donut Chart con separación entre arcos, cifra central y leyenda lateral.
     */
    private static final class DonutChartComponent extends JComponent {
        private static final Color[] PALETTE = {
                new Color(6, 182, 212),   // #06B6D4 Road Runner Cyan
                new Color(234, 88, 12),   // #EA580C ACME Terracotta
                new Color(16, 185, 129),  // #10B981 Éxito Esmeralda
                new Color(245, 158, 11),  // #F59E0B Ámbar Alerta
                new Color(168, 85, 247)   // #A855F7 Púrpura Coyote
        };

        private List<DashboardSnapshot.DonutSliceItem> items = new ArrayList<>();

        private DonutChartComponent() {
            setPreferredSize(new Dimension(300, 150));
            setOpaque(false);
        }

        private void setData(List<DashboardSnapshot.DonutSliceItem> newItems) {
            this.items = newItems == null ? new ArrayList<>() : new ArrayList<>(newItems);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (items.isEmpty()) {
                paintEmpty(g, "Sin datos de distribución");
                return;
            }

            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int width = getWidth();
                int height = getHeight();

                long total = 0;
                for (DashboardSnapshot.DonutSliceItem item : items) {
                    total += Math.max(0, item.count());
                }
                if (total <= 0) {
                    paintEmpty(g, "Sin actividad acumulada");
                    return;
                }

                // Dimensiones del Donut
                int donutSize = Math.min(height - 12, (width / 2) - 10);
                donutSize = Math.max(70, donutSize);
                int donutX = 10;
                int donutY = (height - donutSize) / 2;
                int innerHoleSize = (int) (donutSize * 0.62);
                int innerHoleX = donutX + (donutSize - innerHoleSize) / 2;
                int innerHoleY = donutY + (donutSize - innerHoleSize) / 2;

                // Dibujar arcos con pequeña holgura entre sectores
                double currentAngle = 90.0; // Comenzar en la parte superior
                for (int i = 0; i < items.size(); i++) {
                    DashboardSnapshot.DonutSliceItem item = items.get(i);
                    double sliceAngle = (item.count() / (double) total) * 360.0;
                    if (sliceAngle <= 0) {
                        continue;
                    }
                    Color sliceColor = PALETTE[i % PALETTE.length];

                    double renderSliceAngle = Math.max(1.0, sliceAngle - (items.size() > 1 ? 2.5 : 0.0));
                    Arc2D.Double outerArc = new Arc2D.Double(donutX, donutY, donutSize, donutSize,
                            currentAngle, -renderSliceAngle, Arc2D.PIE);
                    Area sliceArea = new Area(outerArc);
                    Ellipse2D.Double innerHole = new Ellipse2D.Double(innerHoleX, innerHoleY, innerHoleSize, innerHoleSize);
                    sliceArea.subtract(new Area(innerHole));

                    g2.setColor(sliceColor);
                    g2.fill(sliceArea);

                    currentAngle -= sliceAngle;
                }

                // Cifra central dentro del agujero del donut
                g2.setColor(DesktopTheme.TEXT);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 17));
                String totalStr = String.valueOf(total);
                FontMetrics fm = g2.getFontMetrics();
                int tx = donutX + (donutSize - fm.stringWidth(totalStr)) / 2;
                int ty = donutY + (donutSize / 2) + 2;
                g2.drawString(totalStr, tx, ty);

                g2.setColor(DesktopTheme.MUTED);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 8));
                fm = g2.getFontMetrics();
                String labelTotal = "TOTAL";
                g2.drawString(labelTotal, donutX + (donutSize - fm.stringWidth(labelTotal)) / 2, ty + 12);

                // Leyenda a la derecha
                int legendX = donutX + donutSize + 18;
                int legendY = 16;
                int legendRowH = Math.max(22, (height - 20) / Math.max(1, items.size()));

                for (int i = 0; i < items.size(); i++) {
                    DashboardSnapshot.DonutSliceItem item = items.get(i);
                    Color color = PALETTE[i % PALETTE.length];
                    int ly = legendY + (i * legendRowH);

                    // Indicador circular de color
                    g2.setColor(color);
                    g2.fillOval(legendX, ly + 2, 9, 9);

                    // Nombre y porcentaje
                    int pct = (int) Math.round((item.count() / (double) total) * 100.0);
                    g2.setColor(DesktopTheme.TEXT);
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                    String itemLabel = item.label();
                    if (itemLabel.length() > 16) {
                        itemLabel = itemLabel.substring(0, 14) + "…";
                    }
                    g2.drawString(itemLabel, legendX + 15, ly + 11);

                    g2.setColor(DesktopTheme.MUTED);
                    g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                    String pctStr = pct + "% (" + item.count() + ")";
                    g2.drawString(pctStr, legendX + 15 + g2.getFontMetrics(new Font("Segoe UI", Font.BOLD, 11)).stringWidth(itemLabel) + 6, ly + 11);
                }
            } finally {
                g2.dispose();
            }
        }

        private void paintEmpty(Graphics g, String message) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setColor(DesktopTheme.MUTED);
                g2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                FontMetrics fm = g2.getFontMetrics();
                int x = (getWidth() - fm.stringWidth(message)) / 2;
                int y = getHeight() / 2 + 4;
                g2.drawString(message, Math.max(0, x), Math.max(12, y));
            } finally {
                g2.dispose();
            }
        }
    }
}
