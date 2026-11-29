package com.acme.sica.view;

import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.view.components.DesertCardPanel;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Suite analítica e interactiva en Java2D puro (60 FPS + Tooltips flotantes al pasar el mouse):
 * 1) Spline Area Chart: Flujo de Accesos por Hora / Tendencia (curvas Bézier suaves + tooltip).
 * 2) Occupancy Gauge: Medidor radial semicircular con umbral dinámico de color.
 * 3) Interactive Donut Chart: Segmentos con pop-out dinámico en hover y centro reactivo.
 * 4) Gradient Bar Chart: Barras horizontales con degradado #D95D39 -> #E6A15C y tooltip.
 * 5) Tactical Control Radar: Mapa/radar minimalista de puntos de acceso con ondas pulsantes.
 */
public final class DashboardChartsPanel extends JPanel implements AutoCloseable {
    private static final long LOAD_ANIMATION_NANOS = 680_000_000L;

    private final SplineAreaChartComponent splineChart = new SplineAreaChartComponent();
    private final OccupancyGaugeComponent gaugeChart = new OccupancyGaugeComponent();
    private final InteractiveDonutComponent donutChart = new InteractiveDonutComponent();
    private final GradientBarChartComponent barChart = new GradientBarChartComponent();
    private final TacticalRadarComponent radarWidget = new TacticalRadarComponent();

    private final Timer loadTimer;
    private final Timer radarPulseTimer;
    private long animStartNanos;
    private double easedProgress = 1.0;

    public DashboardChartsPanel() {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        buildGrid();

        this.loadTimer = new Timer(16, e -> stepLoadAnimation());
        this.loadTimer.setCoalesce(true);

        this.radarPulseTimer = new Timer(32, e -> radarWidget.stepRadar());
        this.radarPulseTimer.setCoalesce(true);
    }

    private void buildGrid() {
        // Fila 1 (62% Spline Area Chart / 38% Radial Occupancy Gauge)
        JPanel topRow = new JPanel(new GridBagLayout());
        topRow.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.62;
        gbc.insets = new Insets(0, 0, 0, 7);
        topRow.add(wrapChartCard(
                "Flujo de Accesos por Hora / Tendencia",
                "Curva suavizada de movimientos por franja horaria (pase el cursor sobre los nodos)",
                splineChart
        ), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.38;
        gbc.insets = new Insets(0, 7, 0, 0);
        topRow.add(wrapChartCard(
                "Capacidad y Ocupación del Complejo",
                "Nivel actual de aforo operativo en Zona ACME",
                gaugeChart
        ), gbc);

        add(topRow);
        add(Box.createVerticalStrut(12));

        // Fila 2 (3 columnas iguales: Donut Interactivo + Barras con Degradado + Radar Táctico)
        JPanel bottomRow = new JPanel(new GridLayout(1, 3, 14, 0));
        bottomRow.setOpaque(false);
        bottomRow.add(wrapChartCard(
                "Distribución de Visitas y Estados",
                "Pase el mouse sobre los sectores para inspeccionar",
                donutChart
        ));
        bottomRow.add(wrapChartCard(
                "Accesos por Punto de Control",
                "Volumen acumulado por garita y torniquete",
                barChart
        ));
        bottomRow.add(wrapChartCard(
                "Mapa / Radar de Puntos de Control",
                "Telemetría activa en perímetro corporativo ACME",
                radarWidget
        ));

        add(bottomRow);
    }

    private static DesertCardPanel wrapChartCard(String title, String subtitle, JComponent chart) {
        DesertCardPanel card = new DesertCardPanel(new BorderLayout(0, 8), 16, new Insets(13, 15, 13, 15));
        JPanel header = new JPanel(new BorderLayout(0, 2));
        header.setOpaque(false);

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        titleLbl.setForeground(DesktopTheme.TEXT);

        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        subLbl.setForeground(DesktopTheme.MUTED);

        header.add(titleLbl, BorderLayout.NORTH);
        header.add(subLbl, BorderLayout.SOUTH);
        card.add(header, BorderLayout.NORTH);
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    public void updateData(DashboardSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        splineChart.setData(snapshot.hourlyTrend());
        long inside = snapshot.peopleInside() == null ? 0L : snapshot.peopleInside();
        gaugeChart.setData(inside, snapshot.complexCapacity());
        donutChart.setData(snapshot.visitsDistribution());
        barChart.setData(snapshot.accessFlow());
        radarWidget.setData(snapshot.accessFlow());
        startLoadAnimation();
    }

    public void updateData(List<DashboardSnapshot.ChartBarItem> bars, List<DashboardSnapshot.DonutSliceItem> donuts) {
        barChart.setData(bars);
        donutChart.setData(donuts);
        radarWidget.setData(bars);
        startLoadAnimation();
    }

    private void startLoadAnimation() {
        animStartNanos = System.nanoTime();
        easedProgress = 0.0;
        applyProgress(0.0);
        if (!loadTimer.isRunning()) {
            loadTimer.start();
        }
        if (!radarPulseTimer.isRunning() && isDisplayable()) {
            radarPulseTimer.start();
        }
    }

    private void stepLoadAnimation() {
        double raw = (System.nanoTime() - animStartNanos) / (double) LOAD_ANIMATION_NANOS;
        if (raw >= 1.0) {
            easedProgress = 1.0;
            loadTimer.stop();
        } else {
            easedProgress = 1.0 - Math.pow(1.0 - Math.max(0.0, raw), 3.0);
        }
        applyProgress(easedProgress);
    }

    private void applyProgress(double p) {
        splineChart.setProgress(p);
        gaugeChart.setProgress(p);
        donutChart.setProgress(p);
        barChart.setProgress(p);
    }

    public void startAmbientAnimations() {
        if (!radarPulseTimer.isRunning()) {
            radarPulseTimer.start();
        }
    }

    public void stopAnimations() {
        loadTimer.stop();
        radarPulseTimer.stop();
        donutChart.stopPopTimer();
        if (easedProgress < 1.0) {
            easedProgress = 1.0;
            applyProgress(1.0);
        }
    }

    @Override
    public void removeNotify() {
        stopAnimations();
        super.removeNotify();
    }

    @Override
    public void close() {
        stopAnimations();
    }

    private static void paintFloatingTooltip(Graphics2D g2, int compW, int compH,
                                             int anchorX, int anchorY,
                                             String titleLine, String valueLine, Color accent) {
        Font boldFont = new Font("Segoe UI", Font.BOLD, 11);
        Font plainFont = new Font("Segoe UI", Font.PLAIN, 11);
        FontMetrics fmBold = g2.getFontMetrics(boldFont);
        FontMetrics fmPlain = g2.getFontMetrics(plainFont);

        int padX = 11;
        int boxW = Math.max(fmBold.stringWidth(titleLine), fmPlain.stringWidth(valueLine)) + padX * 2;
        int boxH = 42;

        int tx = Math.max(6, Math.min(compW - boxW - 6, anchorX - boxW / 2));
        int ty = anchorY - boxH - 12;
        if (ty < 4) {
            ty = Math.min(compH - boxH - 4, anchorY + 14);
        }

        g2.setColor(new Color(0, 0, 0, 95));
        g2.fill(new RoundRectangle2D.Float(tx + 1, ty + 2, boxW, boxH, 10, 10));

        g2.setColor(new Color(0x14, 0x13, 0x1E, 246));
        g2.fill(new RoundRectangle2D.Float(tx, ty, boxW, boxH, 10, 10));

        g2.setColor(accent == null ? DesktopTheme.PRIMARY : accent);
        g2.setStroke(new BasicStroke(1.2f));
        g2.draw(new RoundRectangle2D.Float(tx, ty, boxW, boxH, 10, 10));

        g2.setFont(boldFont);
        g2.setColor(DesktopTheme.TEXT);
        g2.drawString(titleLine, tx + padX, ty + 17);

        g2.setFont(plainFont);
        g2.setColor(accent == null ? DesktopTheme.SAND_GOLD : accent);
        g2.drawString(valueLine, tx + padX, ty + 33);
    }

    private static String ellipsize(String text, FontMetrics fm, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 14) {
            return "";
        }
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        int end = text.length();
        while (end > 1 && fm.stringWidth(text.substring(0, end) + "…") > maxWidth) {
            end--;
        }
        return text.substring(0, end).trim() + "…";
    }

    /**
     * 1. Gráfico de Área Suavizada (Spline Area Chart) con curvas Bézier cúbicas y tooltip interactivo.
     */
    private static final class SplineAreaChartComponent extends JComponent {
        private List<DashboardSnapshot.HourlyTrendPoint> points = new ArrayList<>();
        private final List<Point2D.Double> screenCoords = new ArrayList<>();
        private double progress = 1.0;
        private int hoveredIndex = -1;

        private SplineAreaChartComponent() {
            setPreferredSize(new Dimension(420, 168));
            setOpaque(false);

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int nearest = -1;
                    double bestDist = 26.0;
                    for (int i = 0; i < screenCoords.size(); i++) {
                        Point2D.Double pt = screenCoords.get(i);
                        double dx = Math.abs(e.getX() - pt.x);
                        if (dx < bestDist) {
                            bestDist = dx;
                            nearest = i;
                        }
                    }
                    if (nearest != hoveredIndex) {
                        hoveredIndex = nearest;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (hoveredIndex != -1) {
                        hoveredIndex = -1;
                        repaint();
                    }
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
        }

        private void setData(List<DashboardSnapshot.HourlyTrendPoint> data) {
            this.points = data == null ? new ArrayList<>() : new ArrayList<>(data);
            repaint();
        }

        private void setProgress(double progress) {
            this.progress = progress;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                if (points.size() < 2 || w < 60 || h < 50) {
                    g2.setColor(DesktopTheme.MUTED);
                    g2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
                    g2.drawString("Recopilando serie temporal...", 12, h / 2);
                    return;
                }

                int leftPad = 32;
                int rightPad = 16;
                int topPad = 14;
                int bottomPad = 24;
                double plotW = Math.max(40, w - leftPad - rightPad);
                double plotH = Math.max(30, h - topPad - bottomPad);
                double baseY = topPad + plotH;

                long maxVal = 5;
                for (DashboardSnapshot.HourlyTrendPoint pt : points) {
                    if (pt.count() > maxVal) {
                        maxVal = pt.count();
                    }
                }
                maxVal = (long) Math.ceil(maxVal * 1.15);

                // Líneas horizontales guía sutiles + eje Y
                g2.setFont(new Font("Segoe UI", Font.PLAIN, 10));
                FontMetrics axisFm = g2.getFontMetrics();
                int gridLines = 3;
                for (int i = 0; i <= gridLines; i++) {
                    double ratio = i / (double) gridLines;
                    double gy = baseY - plotH * ratio;
                    g2.setColor(new Color(0x35, 0x2D, 0x42, 130));
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.draw(new Line2D.Double(leftPad, gy, leftPad + plotW, gy));

                    long tickVal = Math.round(maxVal * ratio);
                    String tickStr = String.valueOf(tickVal);
                    g2.setColor(DesktopTheme.MUTED);
                    g2.drawString(tickStr, Math.max(2, leftPad - axisFm.stringWidth(tickStr) - 6), (int) gy + 4);
                }

                // Calcular coordenadas suavizadas con animación vertical
                screenCoords.clear();
                int n = points.size();
                for (int i = 0; i < n; i++) {
                    double px = leftPad + (plotW * i) / (n - 1.0);
                    double norm = (points.get(i).count() / (double) maxVal) * progress;
                    double py = baseY - plotH * norm;
                    screenCoords.add(new Point2D.Double(px, py));

                    // Etiqueta horaria eje X
                    String slot = points.get(i).slot();
                    int sw = axisFm.stringWidth(slot);
                    g2.setColor(i == hoveredIndex ? DesktopTheme.TEXT : DesktopTheme.MUTED);
                    g2.drawString(slot, (int) Math.round(px - sw / 2.0), h - 6);
                }

                // Construir curva Catmull-Rom convertida a Bézier cúbica suave
                Path2D.Double curve = new Path2D.Double();
                Point2D.Double first = screenCoords.get(0);
                curve.moveTo(first.x, first.y);
                for (int i = 0; i < n - 1; i++) {
                    Point2D.Double p0 = screenCoords.get(Math.max(0, i - 1));
                    Point2D.Double p1 = screenCoords.get(i);
                    Point2D.Double p2 = screenCoords.get(i + 1);
                    Point2D.Double p3 = screenCoords.get(Math.min(n - 1, i + 2));

                    double cp1x = p1.x + (p2.x - p0.x) / 6.0;
                    double cp1y = clampY(p1.y + (p2.y - p0.y) / 6.0, topPad, baseY);
                    double cp2x = p2.x - (p3.x - p1.x) / 6.0;
                    double cp2y = clampY(p2.y - (p3.y - p1.y) / 6.0, topPad, baseY);
                    curve.curveTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y);
                }

                // Relleno degradado bajo la curva
                Path2D.Double area = new Path2D.Double(curve);
                Point2D.Double last = screenCoords.get(n - 1);
                area.lineTo(last.x, baseY);
                area.lineTo(first.x, baseY);
                area.closePath();

                g2.setPaint(new GradientPaint(
                        0f, topPad, new Color(0x38, 0xBD, 0xF8, 92),
                        0f, (float) baseY, new Color(0xD9, 0x5D, 0x39, 4)
                ));
                g2.fill(area);

                // Trazo principal de la curva con degradado horizontal cyan -> terracota
                g2.setPaint(new GradientPaint(
                        leftPad, 0f, DesktopTheme.SKY,
                        (float) (leftPad + plotW), 0f, DesktopTheme.PRIMARY_HOVER
                ));
                g2.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(curve);

                // Guía vertical si hay nodo en hover
                if (hoveredIndex >= 0 && hoveredIndex < screenCoords.size()) {
                    Point2D.Double hp = screenCoords.get(hoveredIndex);
                    g2.setColor(new Color(0x38, 0xBD, 0xF8, 95));
                    g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                            8f, new float[]{4f, 4f}, 0f));
                    g2.draw(new Line2D.Double(hp.x, topPad, hp.x, baseY));
                }

                // Puntos luminosos
                for (int i = 0; i < screenCoords.size(); i++) {
                    Point2D.Double pt = screenCoords.get(i);
                    boolean hov = (i == hoveredIndex);
                    double r = hov ? 5.8 : 3.6;

                    if (hov) {
                        g2.setColor(new Color(0x38, 0xBD, 0xF8, 75));
                        g2.fill(new Ellipse2D.Double(pt.x - 10, pt.y - 10, 20, 20));
                    }
                    g2.setColor(DesktopTheme.BACKGROUND);
                    g2.fill(new Ellipse2D.Double(pt.x - r - 1.2, pt.y - r - 1.2, (r + 1.2) * 2, (r + 1.2) * 2));
                    g2.setColor(hov ? DesktopTheme.SAND_GOLD : DesktopTheme.SKY);
                    g2.fill(new Ellipse2D.Double(pt.x - r, pt.y - r, r * 2, r * 2));
                }

                // Tooltip flotante
                if (hoveredIndex >= 0 && hoveredIndex < points.size()) {
                    DashboardSnapshot.HourlyTrendPoint item = points.get(hoveredIndex);
                    Point2D.Double hp = screenCoords.get(hoveredIndex);
                    paintFloatingTooltip(
                            g2, w, h, (int) hp.x, (int) hp.y,
                            "Franja " + item.slot() + " hrs",
                            item.count() + " movimientos registrados",
                            DesktopTheme.SKY
                    );
                }
            } finally {
                g2.dispose();
            }
        }

        private static double clampY(double y, double min, double max) {
            return Math.max(min, Math.min(max, y));
        }
    }

    /**
     * 2. Medidor Radial Semicircular (Occupancy Gauge) con color dinámico por umbral y tooltip.
     */
    private static final class OccupancyGaugeComponent extends JComponent {
        private long peopleInside = 0;
        private long capacity = 120;
        private double progress = 1.0;
        private boolean hovered = false;
        private Point mousePos;

        private OccupancyGaugeComponent() {
            setPreferredSize(new Dimension(260, 168));
            setOpaque(false);

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mousePos = e.getPoint();
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    mousePos = null;
                    repaint();
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
        }

        private void setData(long inside, long capacity) {
            this.peopleInside = Math.max(0, inside);
            this.capacity = Math.max(10, capacity);
            repaint();
        }

        private void setProgress(double progress) {
            this.progress = progress;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();

                double rawPct = Math.min(1.0, peopleInside / (double) capacity);
                double animatedPct = rawPct * progress;
                int displayPct = (int) Math.round(animatedPct * 100.0);

                Color gaugeColor;
                String statusLabel;
                if (rawPct < 0.60) {
                    gaugeColor = DesktopTheme.TEAL;
                    statusLabel = "Ocupación Óptima";
                } else if (rawPct <= 0.85) {
                    gaugeColor = DesktopTheme.SAND_GOLD;
                    statusLabel = "Flujo Moderado-Alto";
                } else {
                    gaugeColor = DesktopTheme.RED;
                    statusLabel = "Aforo Crítico";
                }

                float strokeW = 15f;
                double maxArcW = w - 44.0;
                double maxArcH = (h - 38.0) * 1.75;
                double diameter = Math.max(90.0, Math.min(maxArcW, maxArcH));
                double arcX = (w - diameter) / 2.0;
                double arcY = Math.max(14.0, (h - diameter * 0.55) / 2.0 + 4.0);

                // Pista semicircular oscura
                g2.setColor(new Color(0x14, 0x13, 0x1E));
                g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Arc2D.Double(arcX, arcY, diameter, diameter, 180.0, -180.0, Arc2D.OPEN));

                // Arco activo relleno desde 0% hasta el porcentaje actual
                double sweep = -180.0 * Math.max(peopleInside > 0 ? 0.04 * progress : 0.0, animatedPct);
                if (Math.abs(sweep) > 0.5) {
                    g2.setPaint(new GradientPaint(
                            (float) arcX, (float) arcY, gaugeColor,
                            (float) (arcX + diameter), (float) arcY,
                            DesktopTheme.blend(gaugeColor, DesktopTheme.PRIMARY_HOVER, 0.35f)
                    ));
                    g2.draw(new Arc2D.Double(arcX, arcY, diameter, diameter, 180.0, sweep, Arc2D.OPEN));
                }

                // Porcentaje grande central
                double centerBaseY = arcY + diameter / 2.0;
                g2.setFont(new Font("Segoe UI", Font.BOLD, 27));
                g2.setColor(DesktopTheme.TEXT);
                String pctStr = displayPct + "%";
                FontMetrics bigFm = g2.getFontMetrics();
                g2.drawString(pctStr, (int) ((w - bigFm.stringWidth(pctStr)) / 2.0), (int) (centerBaseY - 8));

                // Subtítulo de aforo
                long animInside = Math.round(peopleInside * progress);
                String capStr = animInside + " / " + capacity + " personas en sitio";
                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                g2.setColor(gaugeColor);
                FontMetrics subFm = g2.getFontMetrics();
                g2.drawString(statusLabel, (int) ((w - subFm.stringWidth(statusLabel)) / 2.0), (int) (centerBaseY + 11));

                g2.setFont(new Font("Segoe UI", Font.PLAIN, 11));
                g2.setColor(DesktopTheme.MUTED);
                FontMetrics capFm = g2.getFontMetrics();
                g2.drawString(capStr, (int) ((w - capFm.stringWidth(capStr)) / 2.0), (int) (centerBaseY + 27));

                if (hovered && mousePos != null) {
                    paintFloatingTooltip(
                            g2, w, h, mousePos.x, mousePos.y,
                            "Aforo Operativo ACME",
                            peopleInside + " dentro · Disponible: " + Math.max(0, capacity - peopleInside),
                            gaugeColor
                    );
                }
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * 3. Gráfico de Dona Interactivo con separación de sectores, pop-out radial en hover y centro dinámico.
     */
    private static final class InteractiveDonutComponent extends JComponent {
        private static final Color[] PALETTE = {
                DesktopTheme.TEAL,          // #2DD4BF
                DesktopTheme.SKY,           // #38BDF8
                DesktopTheme.SAND_GOLD,     // #E6A15C
                DesktopTheme.PRIMARY,       // #D95D39
                new Color(0xA7, 0x8B, 0xFA) // Violeta Crepuscular
        };

        private List<DashboardSnapshot.DonutSliceItem> items = new ArrayList<>();
        private final List<Rectangle2D.Double> legendRects = new ArrayList<>();
        private double progress = 1.0;
        private int hoveredSlice = -1;
        private float popAmount = 0f;
        private final Timer popTimer;
        private Point mousePos;

        private InteractiveDonutComponent() {
            setPreferredSize(new Dimension(290, 178));
            setOpaque(false);

            this.popTimer = new Timer(16, e -> {
                float target = hoveredSlice >= 0 ? 1f : 0f;
                float step = 0.18f;
                if (Math.abs(popAmount - target) <= step) {
                    popAmount = target;
                    ((Timer) e.getSource()).stop();
                } else {
                    popAmount += (target > popAmount) ? step : -step;
                }
                repaint();
            });
            this.popTimer.setCoalesce(true);

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mousePos = e.getPoint();
                    int detected = hitTestSlice(e.getPoint());
                    if (detected != hoveredSlice) {
                        hoveredSlice = detected;
                        if (!popTimer.isRunning()) {
                            popTimer.start();
                        }
                    }
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    mousePos = null;
                    if (hoveredSlice != -1) {
                        hoveredSlice = -1;
                        if (!popTimer.isRunning()) {
                            popTimer.start();
                        }
                    }
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
        }

        private void setData(List<DashboardSnapshot.DonutSliceItem> newItems) {
            this.items = newItems == null ? new ArrayList<>() : new ArrayList<>(newItems);
            repaint();
        }

        private void setProgress(double progress) {
            this.progress = progress;
            repaint();
        }

        private void stopPopTimer() {
            popTimer.stop();
        }

        private int hitTestSlice(Point p) {
            if (items.isEmpty() || p == null) {
                return -1;
            }
            for (int i = 0; i < legendRects.size(); i++) {
                if (legendRects.get(i).contains(p)) {
                    return i;
                }
            }
            long total = 0;
            for (DashboardSnapshot.DonutSliceItem item : items) {
                total += Math.max(0, item.count());
            }
            if (total <= 0) {
                return -1;
            }
            int h = getHeight();
            int w = getWidth();
            int donutSize = Math.min(h - 18, Math.min(122, (w / 2) - 10));
            donutSize = Math.max(72, donutSize);
            double cx = 12 + donutSize / 2.0;
            double cy = h / 2.0;
            double dist = p.distance(cx, cy);
            double outerR = donutSize / 2.0 + 7.0;
            double innerR = (donutSize * 0.62) / 2.0;
            if (dist < innerR || dist > outerR) {
                return -1;
            }

            // Ángulo horario desde las 12 en punto (0..360)
            double rad = Math.atan2(p.y - cy, p.x - cx);
            double degClockwiseFromTop = (Math.toDegrees(rad) + 90.0 + 360.0) % 360.0;
            double accum = 0.0;
            for (int i = 0; i < items.size(); i++) {
                double span = (items.get(i).count() / (double) total) * 360.0;
                if (degClockwiseFromTop >= accum && degClockwiseFromTop < accum + span) {
                    return i;
                }
                accum += span;
            }
            return -1;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                long total = 0;
                for (DashboardSnapshot.DonutSliceItem item : items) {
                    total += Math.max(0, item.count());
                }
                if (total <= 0) {
                    g2.setColor(DesktopTheme.MUTED);
                    g2.drawString("Sin visitas registradas", 14, h / 2);
                    return;
                }

                int donutSize = Math.min(h - 18, Math.min(122, (w / 2) - 10));
                donutSize = Math.max(72, donutSize);
                double donutX = 12.0;
                double donutY = (h - donutSize) / 2.0;
                double innerSize = donutSize * 0.63;
                double innerX = donutX + (donutSize - innerSize) / 2.0;
                double innerY = donutY + (donutSize - innerSize) / 2.0;

                double maxSweep = 360.0 * progress;
                double consumed = 0.0;
                double currentAngle = 90.0;

                for (int i = 0; i < items.size(); i++) {
                    if (consumed >= maxSweep) {
                        break;
                    }
                    DashboardSnapshot.DonutSliceItem item = items.get(i);
                    double fullSpan = (item.count() / (double) total) * 360.0;
                    if (fullSpan <= 0) {
                        continue;
                    }
                    double visibleSpan = Math.min(fullSpan, maxSweep - consumed);
                    double gap = items.size() > 1 ? 2.8 : 0.0;
                    double renderSpan = Math.max(0.6, visibleSpan - (visibleSpan >= fullSpan ? gap : 0.0));

                    boolean isHov = (i == hoveredSlice);
                    double shift = isHov ? 6.5 * popAmount : 0.0;
                    double midAngleRad = Math.toRadians(currentAngle - fullSpan / 2.0);
                    double dx = Math.cos(midAngleRad) * shift;
                    double dy = -Math.sin(midAngleRad) * shift;

                    Arc2D.Double outer = new Arc2D.Double(
                            donutX + dx, donutY + dy, donutSize, donutSize,
                            currentAngle, -renderSpan, Arc2D.PIE);
                    Area slice = new Area(outer);
                    slice.subtract(new Area(new Ellipse2D.Double(innerX + dx, innerY + dy, innerSize, innerSize)));

                    Color baseCol = PALETTE[i % PALETTE.length];
                    g2.setColor(isHov ? baseCol.brighter() : baseCol);
                    g2.fill(slice);

                    currentAngle -= fullSpan;
                    consumed += fullSpan;
                }

                // Texto central dinámico (muestra el sector bajo el mouse o el total global)
                double centerCx = donutX + donutSize / 2.0;
                double centerCy = donutY + donutSize / 2.0;
                if (hoveredSlice >= 0 && hoveredSlice < items.size()) {
                    DashboardSnapshot.DonutSliceItem sel = items.get(hoveredSlice);
                    int pct = (int) Math.round((sel.count() * 100.0) / total);
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 16));
                    g2.setColor(PALETTE[hoveredSlice % PALETTE.length]);
                    String big = pct + "%";
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(big, (int) (centerCx - fm.stringWidth(big) / 2.0), (int) centerCy + 1);

                    g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                    g2.setColor(DesktopTheme.TEXT);
                    FontMetrics sfm = g2.getFontMetrics();
                    String shortLbl = ellipsize(sel.label(), sfm, (int) innerSize - 8);
                    g2.drawString(shortLbl, (int) (centerCx - sfm.stringWidth(shortLbl) / 2.0), (int) centerCy + 13);
                } else {
                    long animTotal = Math.round(total * progress);
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 17));
                    g2.setColor(DesktopTheme.TEXT);
                    String totalStr = String.valueOf(animTotal);
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(totalStr, (int) (centerCx - fm.stringWidth(totalStr) / 2.0), (int) centerCy + 2);

                    g2.setFont(new Font("Segoe UI", Font.BOLD, 8));
                    g2.setColor(DesktopTheme.MUTED);
                    FontMetrics tfm = g2.getFontMetrics();
                    String cap = "VISITAS";
                    g2.drawString(cap, (int) (centerCx - tfm.stringWidth(cap) / 2.0), (int) centerCy + 13);
                }

                // Leyenda derecha limpia e interactiva
                legendRects.clear();
                int legendX = (int) Math.round(donutX + donutSize + 18);
                int availW = Math.max(60, w - legendX - 6);
                int rowH = Math.min(26, Math.max(20, (h - 12) / Math.max(1, items.size())));
                int startY = Math.max(8, (h - rowH * items.size()) / 2);

                Font boldFont = new Font("Segoe UI", Font.BOLD, 11);
                Font plainFont = new Font("Segoe UI", Font.PLAIN, 11);
                FontMetrics bfm = g2.getFontMetrics(boldFont);
                FontMetrics pfm = g2.getFontMetrics(plainFont);

                for (int i = 0; i < items.size(); i++) {
                    DashboardSnapshot.DonutSliceItem item = items.get(i);
                    Color col = PALETTE[i % PALETTE.length];
                    int ly = startY + i * rowH;
                    boolean isHov = (i == hoveredSlice);

                    if (isHov) {
                        g2.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 26));
                        g2.fill(new RoundRectangle2D.Float(legendX - 4, ly - 1, availW + 4, rowH - 2, 7, 7));
                    }
                    g2.setColor(col);
                    g2.fill(new Ellipse2D.Double(legendX, ly + 4.5, 8.5, 8.5));

                    String valStr = String.valueOf(item.count());
                    int valW = pfm.stringWidth(valStr);
                    String name = ellipsize(item.label(), bfm, Math.max(36, availW - 16 - valW - 8));

                    g2.setFont(boldFont);
                    g2.setColor(isHov ? DesktopTheme.TEXT : new Color(0xE8, 0xE1, 0xD7));
                    g2.drawString(name, legendX + 14, ly + 13);

                    g2.setFont(plainFont);
                    g2.setColor(isHov ? col : DesktopTheme.MUTED);
                    g2.drawString(valStr, w - valW - 6, ly + 13);

                    legendRects.add(new Rectangle2D.Double(legendX - 4, ly - 1, availW + 4, rowH));
                }

                if (hoveredSlice >= 0 && hoveredSlice < items.size() && mousePos != null) {
                    DashboardSnapshot.DonutSliceItem sel = items.get(hoveredSlice);
                    int pct = (int) Math.round((sel.count() * 100.0) / total);
                    paintFloatingTooltip(
                            g2, w, h, mousePos.x, mousePos.y,
                            sel.label(),
                            sel.count() + " registros (" + pct + "% del total)",
                            PALETTE[hoveredSlice % PALETTE.length]
                    );
                }
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * 4. Gráfico de Barras Horizontales con Degradado (#D95D39 -> #E6A15C), pista oscura y tooltip.
     */
    private static final class GradientBarChartComponent extends JComponent {
        private List<DashboardSnapshot.ChartBarItem> items = new ArrayList<>();
        private final List<Rectangle2D.Double> rowRects = new ArrayList<>();
        private double progress = 1.0;
        private int hoveredIndex = -1;
        private Point mousePos;

        private GradientBarChartComponent() {
            setPreferredSize(new Dimension(290, 178));
            setOpaque(false);

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mousePos = e.getPoint();
                    int found = -1;
                    for (int i = 0; i < rowRects.size(); i++) {
                        if (rowRects.get(i).contains(e.getPoint())) {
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

        private void setData(List<DashboardSnapshot.ChartBarItem> newItems) {
            this.items = newItems == null ? new ArrayList<>() : new ArrayList<>(newItems);
            repaint();
        }

        private void setProgress(double progress) {
            this.progress = progress;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                if (items.isEmpty()) {
                    g2.setColor(DesktopTheme.MUTED);
                    g2.drawString("Sin registros de acceso", 10, h / 2);
                    return;
                }

                long maxVal = 1;
                long totalVal = 0;
                for (DashboardSnapshot.ChartBarItem item : items) {
                    maxVal = Math.max(maxVal, item.count());
                    totalVal += Math.max(0, item.count());
                }

                rowRects.clear();
                int count = items.size();
                int rowH = Math.max(32, h / count);
                double barH = 11.0;
                Font bold = new Font("Segoe UI", Font.BOLD, 11);
                g2.setFont(bold);
                FontMetrics fm = g2.getFontMetrics();

                for (int i = 0; i < count; i++) {
                    DashboardSnapshot.ChartBarItem item = items.get(i);
                    int y = i * rowH;
                    boolean hov = (i == hoveredIndex);

                    long animCount = Math.round(item.count() * progress);
                    String valStr = String.valueOf(animCount);
                    int valW = fm.stringWidth(valStr);

                    String label = ellipsize(item.label(), fm, Math.max(60, w - valW - 18));
                    g2.setColor(hov ? DesktopTheme.SAND_GOLD : DesktopTheme.TEXT);
                    g2.drawString(label, 4, y + 14);

                    g2.setColor(DesktopTheme.SAND_GOLD);
                    g2.drawString(valStr, w - valW - 4, y + 14);

                    double barY = y + 19.0;
                    double trackW = Math.max(24.0, w - 8.0);
                    g2.setColor(new Color(0x14, 0x13, 0x1E));
                    g2.fill(new RoundRectangle2D.Double(4.0, barY, trackW, barH, barH, barH));

                    double targetFill = (trackW * item.count()) / (double) maxVal;
                    double fillW = targetFill * progress;
                    if (fillW > 1.5) {
                        double drawW = Math.max(Math.min(barH, targetFill), fillW);
                        g2.setPaint(new GradientPaint(
                                4f, (float) barY, DesktopTheme.PRIMARY,
                                (float) (4.0 + Math.max(14.0, drawW)), (float) barY, DesktopTheme.SAND_GOLD
                        ));
                        g2.fill(new RoundRectangle2D.Double(4.0, barY, drawW, barH, barH, barH));
                        if (hov) {
                            g2.setColor(new Color(255, 255, 255, 110));
                            g2.setStroke(new BasicStroke(1.1f));
                            g2.draw(new RoundRectangle2D.Double(4.0, barY, drawW, barH, barH, barH));
                        }
                    }

                    rowRects.add(new Rectangle2D.Double(0, y, w, rowH));
                }

                if (hoveredIndex >= 0 && hoveredIndex < items.size() && mousePos != null) {
                    DashboardSnapshot.ChartBarItem sel = items.get(hoveredIndex);
                    int share = totalVal > 0 ? (int) Math.round((sel.count() * 100.0) / totalVal) : 0;
                    paintFloatingTooltip(
                            g2, w, h, mousePos.x, mousePos.y,
                            sel.label(),
                            sel.count() + " accesos (" + share + "% del tráfico)",
                            DesktopTheme.SAND_GOLD
                    );
                }
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * 5. Widget Táctico: Mapa / Radar de Puntos de Control del Complejo ACME con ondas pulsantes.
     */
    private static final class TacticalRadarComponent extends JComponent {
        private static final double[][] NODE_COORDS = {
                {-0.48, -0.34}, // Noroeste: Portería Principal
                {0.46, -0.38},  // Noreste: Vehicular Norte
                {-0.40, 0.44},  // Suroeste: Torniquetes Torre B
                {0.44, 0.36},   // Sureste: Acceso Mixto Sur
                {0.00, -0.58}   // Centro Norte (5º nodo opcional)
        };

        private List<DashboardSnapshot.ChartBarItem> checkpoints = new ArrayList<>();
        private final List<Point2D.Double> nodePositions = new ArrayList<>();
        private double sweepAngle = 0.0;
        private double pulsePhase = 0.0;
        private int hoveredNode = -1;

        private TacticalRadarComponent() {
            setPreferredSize(new Dimension(290, 178));
            setOpaque(false);

            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    int found = -1;
                    for (int i = 0; i < nodePositions.size(); i++) {
                        if (nodePositions.get(i).distance(e.getPoint()) <= 18.0) {
                            found = i;
                            break;
                        }
                    }
                    if (found != hoveredNode) {
                        hoveredNode = found;
                        repaint();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    if (hoveredNode != -1) {
                        hoveredNode = -1;
                        repaint();
                    }
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
        }

        private void setData(List<DashboardSnapshot.ChartBarItem> points) {
            this.checkpoints = points == null ? new ArrayList<>() : new ArrayList<>(points);
            repaint();
        }

        private void stepRadar() {
            sweepAngle = (sweepAngle + 2.4) % 360.0;
            pulsePhase = (pulsePhase + 0.08) % (Math.PI * 2.0);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                double cx = w / 2.0;
                double cy = h / 2.0 + 2.0;
                double radius = Math.max(48.0, Math.min(w * 0.44, h * 0.46));

                // Superficie táctica circular oscura
                g2.setColor(new Color(0x14, 0x13, 0x1E, 235));
                g2.fill(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2.0, radius * 2.0));

                // Anillos concéntricos de alcance y ejes cardinales
                g2.setColor(new Color(0x2D, 0xD4, 0xBF, 38));
                g2.setStroke(new BasicStroke(1.0f));
                for (double f : new double[]{0.35, 0.68, 1.0}) {
                    double r = radius * f;
                    g2.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2.0, r * 2.0));
                }
                g2.draw(new Line2D.Double(cx - radius, cy, cx + radius, cy));
                g2.draw(new Line2D.Double(cx, cy - radius, cx, cy + radius));

                // Haz rotatorio suave de barrido radar
                g2.setColor(new Color(0x2D, 0xD4, 0xBF, 30));
                g2.fill(new Arc2D.Double(cx - radius, cy - radius, radius * 2.0, radius * 2.0,
                        sweepAngle, 38.0, Arc2D.PIE));
                double leadRad = Math.toRadians(sweepAngle + 38.0);
                g2.setColor(new Color(0x2D, 0xD4, 0xBF, 120));
                g2.setStroke(new BasicStroke(1.4f));
                g2.draw(new Line2D.Double(cx, cy,
                        cx + Math.cos(leadRad) * radius,
                        cy - Math.sin(leadRad) * radius));

                // Contorno minimalista del edificio central ACME
                g2.setColor(new Color(0xE6, 0xA1, 0x5C, 80));
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(new RoundRectangle2D.Double(cx - 18, cy - 12, 36, 24, 6, 6));

                // Nodos activos de puntos de control con ondas de pulso
                nodePositions.clear();
                long maxTraffic = 1;
                for (DashboardSnapshot.ChartBarItem cp : checkpoints) {
                    maxTraffic = Math.max(maxTraffic, cp.count());
                }

                int nodeCount = Math.min(checkpoints.size(), NODE_COORDS.length);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 9));
                FontMetrics nfm = g2.getFontMetrics();

                for (int i = 0; i < nodeCount; i++) {
                    DashboardSnapshot.ChartBarItem cp = checkpoints.get(i);
                    double nx = cx + NODE_COORDS[i][0] * radius * 1.12;
                    double ny = cy + NODE_COORDS[i][1] * radius * 1.05;
                    nx = Math.max(20, Math.min(w - 20, nx));
                    ny = Math.max(18, Math.min(h - 18, ny));
                    nodePositions.add(new Point2D.Double(nx, ny));

                    boolean highTraffic = cp.count() >= maxTraffic * 0.75 && cp.count() > 10;
                    Color nodeCol = highTraffic ? DesktopTheme.PRIMARY_HOVER : DesktopTheme.TEAL;
                    boolean hov = (i == hoveredNode);

                    double wave = ( (pulsePhase / (Math.PI * 2.0)) + i * 0.25 ) % 1.0;
                    double ringR = 5.0 + 13.0 * wave;
                    int ringAlpha = (int) Math.round(145 * (1.0 - wave));
                    g2.setColor(new Color(nodeCol.getRed(), nodeCol.getGreen(), nodeCol.getBlue(), ringAlpha));
                    g2.setStroke(new BasicStroke(1.4f));
                    g2.draw(new Ellipse2D.Double(nx - ringR, ny - ringR, ringR * 2.0, ringR * 2.0));

                    double dotR = hov ? 5.6 : 4.2;
                    g2.setColor(nodeCol);
                    g2.fill(new Ellipse2D.Double(nx - dotR, ny - dotR, dotR * 2.0, dotR * 2.0));

                    String shortTag = shortCheckpointName(cp.label());
                    int tw = nfm.stringWidth(shortTag);
                    int lx = (int) Math.max(4, Math.min(w - tw - 4, nx - tw / 2.0));
                    int ly = ny < cy ? (int) (ny - 8) : (int) (ny + 15);
                    g2.setColor(hov ? DesktopTheme.TEXT : DesktopTheme.MUTED);
                    g2.drawString(shortTag, lx, ly);
                }

                if (hoveredNode >= 0 && hoveredNode < nodeCount) {
                    DashboardSnapshot.ChartBarItem cp = checkpoints.get(hoveredNode);
                    Point2D.Double pt = nodePositions.get(hoveredNode);
                    paintFloatingTooltip(
                            g2, w, h, (int) pt.x, (int) pt.y,
                            cp.label(),
                            "EN LÍNEA · " + cp.count() + " registros activos",
                            DesktopTheme.TEAL
                    );
                }
            } finally {
                g2.dispose();
            }
        }

        private static String shortCheckpointName(String full) {
            if (full == null || full.isBlank()) {
                return "Pto.";
            }
            String clean = full.replace("Portería ", "").replace("Acceso ", "").trim();
            return clean.length() > 14 ? clean.substring(0, 13).trim() + "…" : clean;
        }
    }
}
