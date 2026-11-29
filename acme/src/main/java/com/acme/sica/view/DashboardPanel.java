package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.DashboardController;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.security.SessionManager;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.DesertHeroBanner;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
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
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Centro de Comando Ejecutivo "ACME Desert Command":
 * - DesertHeroBanner con arte vectorial de mesetas, estrellas y pulso en vivo
 * - 4 tarjetas KPI con Count-Up, contenedor circular translúcido, píldora de tendencia y Mini-Sparkline Java2D
 * - Suite analítica interactiva de 5 gráficas + radar táctico
 * - Tabla ejecutiva ModernTableStyler con row-hover y ModernScrollBarUI.
 */
public final class DashboardPanel extends DesktopPanel {
    private final DashboardController controller;
    private final Consumer<String> navigate;
    private final Consumer<Boolean> connectionStatus;
    private final Consumer<Long> pendingApprovalsBadge;

    private final DesertHeroBanner heroBanner;
    private final JPanel kpiRow = new JPanel(new GridLayout(1, 4, 14, 0));
    private final Map<String, SparklineKpiCard> cards = new LinkedHashMap<>();
    private final List<QuickActionButton> quickButtons = new ArrayList<>();

    private final DashboardChartsPanel chartsPanel = new DashboardChartsPanel();

    private final DefaultTableModel visitsModel = new DefaultTableModel(
            new Object[]{"Persona", "Empresa", "Estado", "Hora de entrada"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable visitsTable = new JTable(visitsModel);
    private final TableRowSorter<DefaultTableModel> tableSorter = new TableRowSorter<>(visitsModel);
    private final JTextField searchField = new JTextField();
    private final ScrollableVerticalPanel timelineList = new ScrollableVerticalPanel();

    private final AtomicBoolean loading = new AtomicBoolean();
    private final Timer refreshTimer;
    private boolean closed;

    public DashboardPanel(AppContainer container, Consumer<String> navigate,
                          Consumer<Boolean> connectionStatus) {
        this(container, navigate, connectionStatus, null);
    }

    public DashboardPanel(SicaApplicationContext context, Consumer<String> navigate,
                          Consumer<Boolean> connectionStatus) {
        this(context.appContainer(), navigate, connectionStatus, null);
    }

    public DashboardPanel(SicaApplicationContext context, Consumer<String> navigate,
                          Consumer<Boolean> connectionStatus, Consumer<Long> pendingApprovalsBadge) {
        this(context.appContainer(), navigate, connectionStatus, pendingApprovalsBadge);
    }

    public DashboardPanel(AppContainer container, Consumer<String> navigate,
                          Consumer<Boolean> connectionStatus, Consumer<Long> pendingApprovalsBadge) {
        this.controller = new DashboardController(container);
        this.navigate = navigate;
        this.connectionStatus = connectionStatus;
        this.pendingApprovalsBadge = pendingApprovalsBadge;

        com.acme.sica.model.Usuario user = SessionManager.getInstance().getCurrentUser();
        String userName = user != null ? user.getNombre() : "Operador";
        String userRole = SessionManager.getInstance().getCurrentRole() != null
                ? SessionManager.getInstance().getCurrentRole() : "Operador SICA";

        this.heroBanner = new DesertHeroBanner(
                userName,
                userRole,
                () -> refresh(true),
                this::notifyAutoRefreshToggled,
                new ChaseAnimationPanel(true)
        );

        buildUi();

        this.refreshTimer = new Timer(30_000, event -> {
            if (heroBanner.isAutoRefreshEnabled()) {
                refresh(false);
            }
        });
        this.refreshTimer.setCoalesce(true);
    }

    private void notifyAutoRefreshToggled() {
        ToastNotification.show(
                this,
                heroBanner.isAutoRefreshEnabled()
                        ? "Auto-refresco cada 30s activado"
                        : "Auto-refresco en pausa",
                ToastNotification.Type.INFO
        );
    }

    private void buildUi() {
        setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        ScrollableVerticalPanel contentContainer = new ScrollableVerticalPanel();
        contentContainer.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 6));

        // 1. Banner de Bienvenida con Arte Vectorial del Desierto
        contentContainer.add(heroBanner);
        contentContainer.add(Box.createVerticalStrut(13));

        // 2. Fila de 4 KPIs con Mini-Sparklines y Tendencia
        contentContainer.add(buildKpiSection());
        contentContainer.add(Box.createVerticalStrut(13));

        // 3. Suite Avanzada de 5 Gráficas Interactivas + Radar Táctico
        contentContainer.add(chartsPanel);
        contentContainer.add(Box.createVerticalStrut(13));

        // 4. Panel Inferior de Doble Columna (64% Tabla Ejecutiva / 36% Accesos + Timeline)
        contentContainer.add(buildLowerSplitSection());

        JScrollPane scrollPane = new JScrollPane(contentContainer);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        ModernScrollBarUI.apply(scrollPane);

        add(scrollPane, BorderLayout.CENTER);
    }

    private JPanel buildKpiSection() {
        kpiRow.setOpaque(false);

        SparklineKpiCard cardInside = new SparklineKpiCard(
                VectorIcons.Kind.PEOPLE,
                "Personas dentro",
                "● En tiempo real",
                "Censo activo en sitio",
                DesktopTheme.TEAL,
                new double[]{4, 9, 12, 11, 15, 14, 17},
                () -> navigate.accept("evacuación")
        );
        cards.put("peopleInside", cardInside);
        kpiRow.add(cardInside);

        SparklineKpiCard cardPending = new SparklineKpiCard(
                VectorIcons.Kind.APPROVALS,
                "Solicitudes pendientes",
                "● Por autorizar",
                "Bandeja en vivo",
                DesktopTheme.SAND_GOLD,
                new double[]{2, 5, 4, 7, 5, 6, 4},
                () -> navigate.accept("aprobaciones")
        );
        cards.put("pendingRequests", cardPending);
        kpiRow.add(cardPending);

        SparklineKpiCard cardVisits = new SparklineKpiCard(
                VectorIcons.Kind.GATE,
                "Visitas registradas hoy",
                "▲ +12% hoy",
                "Flujo en porterías",
                DesktopTheme.PRIMARY,
                new double[]{3, 8, 11, 14, 13, 18, 21},
                () -> navigate.accept("portería")
        );
        cards.put("visitsToday", cardVisits);
        kpiRow.add(cardVisits);

        SparklineKpiCard cardIncidents = new SparklineKpiCard(
                VectorIcons.Kind.INCIDENTS,
                "Incidentes activos",
                "● Monitoreo 24/7",
                "Novedades abiertas",
                DesktopTheme.RED,
                new double[]{3, 2, 4, 2, 1, 2, 1},
                () -> navigate.accept("incidentes")
        );
        cards.put("openIncidents", cardIncidents);
        kpiRow.add(cardIncidents);

        return kpiRow;
    }

    private JPanel buildLowerSplitSection() {
        JPanel splitPanel = new JPanel(new GridBagLayout());
        splitPanel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.64;
        gbc.insets = new Insets(0, 0, 0, 7);
        splitPanel.add(buildRecentVisitsCard(), gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.36;
        gbc.insets = new Insets(0, 7, 0, 0);
        splitPanel.add(buildActivityAndActionsCard(), gbc);

        return splitPanel;
    }

    private DesertCardPanel buildRecentVisitsCard() {
        DesertCardPanel card = new DesertCardPanel(new BorderLayout(0, 10), 16);

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Visitas Recientes");
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(DesktopTheme.TEXT);
        JLabel subtitle = new JLabel("Monitoreo ejecutivo con resaltado de fila y filtro instantáneo");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        subtitle.setForeground(DesktopTheme.MUTED);
        titleBlock.add(title);
        titleBlock.add(subtitle);
        header.add(titleBlock, BorderLayout.WEST);

        searchField.setPreferredSize(new Dimension(245, 34));
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Filtrar persona, empresa o estado...");
        DesktopTheme.styleInput(searchField);
        searchField.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 2,8,2,8");

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void updateFilter() {
                String query = searchField.getText().trim();
                tableSorter.setRowFilter(query.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(query)));
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                updateFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateFilter();
            }
        });
        header.add(searchField, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        ModernTableStyler.apply(visitsTable, 2);
        visitsTable.setRowSorter(tableSorter);
        visitsTable.getColumnModel().getColumn(0).setPreferredWidth(165);
        visitsTable.getColumnModel().getColumn(1).setPreferredWidth(145);
        visitsTable.getColumnModel().getColumn(2).setPreferredWidth(180);
        visitsTable.getColumnModel().getColumn(3).setPreferredWidth(130);

        JScrollPane tableScroll = new JScrollPane(visitsTable);
        tableScroll.setBorder(BorderFactory.createEmptyBorder());
        tableScroll.setPreferredSize(new Dimension(420, 265));
        ModernScrollBarUI.apply(tableScroll);
        card.add(tableScroll, BorderLayout.CENTER);

        return card;
    }

    private JPanel buildActivityAndActionsCard() {
        JPanel rightContainer = new JPanel(new BorderLayout(0, 10));
        rightContainer.setOpaque(false);

        DesertCardPanel actionsCard = new DesertCardPanel(new BorderLayout(0, 8), 16);
        JLabel actionsTitle = new JLabel("Accesos Rápidos");
        actionsTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        actionsTitle.setForeground(DesktopTheme.TEXT);
        actionsCard.add(actionsTitle, BorderLayout.NORTH);

        JPanel actionsGrid = new JPanel(new GridLayout(2, 2, 8, 8));
        actionsGrid.setOpaque(false);

        actionsGrid.add(addQuickButton("Registrar Ingreso", "Portería",
                VectorIcons.Kind.GATE, DesktopTheme.PRIMARY, "portería"));
        actionsGrid.add(addQuickButton("Revisar Aprobaciones", "Solicitudes",
                VectorIcons.Kind.APPROVALS, DesktopTheme.SKY, "aprobaciones"));
        actionsGrid.add(addQuickButton("Reportar Incidente", "Novedades",
                VectorIcons.Kind.INCIDENTS, DesktopTheme.SAND_GOLD, "incidentes"));
        actionsGrid.add(addQuickButton("Lista Evacuación", "Censo general",
                VectorIcons.Kind.EVACUATION, DesktopTheme.TEAL, "evacuación"));

        actionsCard.add(actionsGrid, BorderLayout.CENTER);
        rightContainer.add(actionsCard, BorderLayout.NORTH);

        DesertCardPanel feedCard = new DesertCardPanel(new BorderLayout(0, 8), 16);
        JLabel feedTitle = new JLabel("Feed de Actividad");
        feedTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        feedTitle.setForeground(DesktopTheme.TEXT);
        feedCard.add(feedTitle, BorderLayout.NORTH);

        JScrollPane timelineScroll = new JScrollPane(timelineList);
        timelineScroll.setBorder(BorderFactory.createEmptyBorder());
        timelineScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        timelineScroll.setOpaque(false);
        timelineScroll.getViewport().setOpaque(false);
        timelineScroll.setPreferredSize(new Dimension(280, 185));
        ModernScrollBarUI.apply(timelineScroll);
        feedCard.add(timelineScroll, BorderLayout.CENTER);

        rightContainer.add(feedCard, BorderLayout.CENTER);
        return rightContainer;
    }

    private QuickActionButton addQuickButton(String title, String subtitle,
                                             VectorIcons.Kind iconKind, Color glowAccent, String targetModule) {
        QuickActionButton button = new QuickActionButton(title, subtitle, iconKind, glowAccent,
                () -> navigate.accept(targetModule));
        quickButtons.add(button);
        return button;
    }

    private void refresh(boolean userInitiated) {
        if (closed || !loading.compareAndSet(false, true)) {
            return;
        }
        heroBanner.setSyncStatus("Sincronizando telemetría…", DesktopTheme.SKY);

        UiTasks.run(this, "No fue posible cargar el dashboard.", controller::load,
                snapshot -> {
                    showSnapshot(snapshot);
                    if (userInitiated && !closed) {
                        ToastNotification.show(this,
                                "Centro de comando sincronizado",
                                ToastNotification.Type.SUCCESS);
                    }
                },
                message -> {
                    if (!closed) {
                        heroBanner.setSyncStatus("Sin conexión activa", DesktopTheme.RED);
                        heroBanner.setConnectionStatus(false, "Sin conexión a BD");
                        connectionStatus.accept(false);
                        if (userInitiated) {
                            ToastNotification.show(this,
                                    "Sin conexión a la base de datos",
                                    ToastNotification.Type.ERROR);
                        }
                    }
                    loading.set(false);
                });
    }

    private void showSnapshot(DashboardSnapshot snapshot) {
        if (closed) {
            loading.set(false);
            return;
        }

        setKpiValue("peopleInside", snapshot.peopleInside(), snapshot.hourlyTrend());
        setKpiValue("pendingRequests", snapshot.pendingRequests(), null);
        setKpiValue("visitsToday", snapshot.visitsToday(), snapshot.hourlyTrend());
        setKpiValue("openIncidents", snapshot.openIncidents(), null);

        if (pendingApprovalsBadge != null) {
            pendingApprovalsBadge.accept(snapshot.pendingRequests());
        }

        chartsPanel.updateData(snapshot);

        visitsModel.setRowCount(0);
        snapshot.recentVisits().forEach(visit -> visitsModel.addRow(new Object[]{
                visit.person(), visit.company(), visit.state(), visit.entryTime()
        }));

        showTimeline(snapshot.recentActivity());

        heroBanner.setConnectionStatus(true, "Base de datos conectada");
        heroBanner.setSyncStatus(
                "Actualizado " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                DesktopTheme.MUTED
        );

        connectionStatus.accept(true);
        loading.set(false);
    }

    private void setKpiValue(String key, Long value, List<DashboardSnapshot.HourlyTrendPoint> trend) {
        SparklineKpiCard card = cards.get(key);
        if (card != null) {
            if (trend != null && trend.size() >= 3) {
                double[] series = new double[trend.size()];
                for (int i = 0; i < trend.size(); i++) {
                    series[i] = trend.get(i).count();
                }
                card.setSparklineSeries(series);
            }
            card.animateToValue(value);
        }
    }

    private void showTimeline(List<DashboardSnapshot.ActivityItem> items) {
        timelineList.removeAll();
        if (items.isEmpty()) {
            JLabel empty = new JLabel("No hay actividad reciente.");
            empty.setForeground(DesktopTheme.MUTED);
            empty.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            empty.setBorder(BorderFactory.createEmptyBorder(10, 6, 10, 6));
            timelineList.add(empty);
        } else {
            for (int i = 0; i < items.size(); i++) {
                timelineList.add(new TimelineNode(items.get(i), i < items.size() - 1));
            }
        }
        timelineList.revalidate();
        timelineList.repaint();
    }

    @Override
    void onActivate() {
        heroBanner.startAnimations();
        chartsPanel.startAmbientAnimations();
        refreshTimer.start();
        refresh(false);
    }

    @Override
    void onDeactivate() {
        stopAllTimers();
    }

    @Override
    public void removeNotify() {
        stopAllTimers();
        super.removeNotify();
    }

    @Override
    public void close() {
        closed = true;
        stopAllTimers();
    }

    private void stopAllTimers() {
        refreshTimer.stop();
        heroBanner.stopAnimations();
        chartsPanel.stopAnimations();
        cards.values().forEach(SparklineKpiCard::stopAllAnimations);
        quickButtons.forEach(QuickActionButton::stopAnimations);
    }

    private static final class ScrollableVerticalPanel extends JPanel implements Scrollable {
        private ScrollableVerticalPanel() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return Math.max(48, visibleRect.height - 32);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    /**
     * Tarjeta KPI elevada (DesertCardPanel) con contenedor circular translúcido para el ícono,
     * animación Count-Up, píldora de tendencia y Mini-Sparkline suavizado en la esquina inferior derecha.
     */
    private static final class SparklineKpiCard extends DesertCardPanel {
        private static final long COUNT_DURATION_NANOS = 460_000_000L;

        private final JLabel valueLabel = new JLabel("—");
        private final SparklineCanvas sparklineCanvas;
        private final Timer countTimer;
        private Long targetValue;
        private long countStartNanos;

        private SparklineKpiCard(VectorIcons.Kind iconKind, String title, String trendText,
                                 String description, Color accent, double[] initialSeries, Runnable onClick) {
            super(new BorderLayout(0, 6), 16, new Insets(13, 16, 12, 16));
            setInteractive(true, accent);
            setTopAccentStrip(accent);
            this.sparklineCanvas = new SparklineCanvas(accent, initialSeries);

            // Cabecera: Título + Ícono en contenedor circular translúcido
            JPanel head = new JPanel(new BorderLayout(8, 0));
            head.setOpaque(false);
            JLabel titleLbl = new JLabel(title);
            titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
            titleLbl.setForeground(DesktopTheme.MUTED);

            CircleIconBadge circleBadge = new CircleIconBadge(VectorIcons.of(iconKind, 16, accent), accent);
            head.add(titleLbl, BorderLayout.CENTER);
            head.add(circleBadge, BorderLayout.EAST);
            add(head, BorderLayout.NORTH);

            // Cifra principal animada
            valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 31));
            valueLabel.setForeground(DesktopTheme.TEXT);
            add(valueLabel, BorderLayout.CENTER);

            // Fila inferior: Píldora de variación + subtítulo a la izquierda y Mini-Sparkline a la derecha
            JPanel bottomRow = new JPanel(new BorderLayout(8, 0));
            bottomRow.setOpaque(false);

            JPanel trendStack = new JPanel();
            trendStack.setOpaque(false);
            trendStack.setLayout(new BoxLayout(trendStack, BoxLayout.Y_AXIS));

            TrendPill trendPill = new TrendPill(trendText, accent);
            trendPill.setAlignmentX(LEFT_ALIGNMENT);

            JLabel descLbl = new JLabel(description);
            descLbl.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            descLbl.setForeground(DesktopTheme.MUTED);
            descLbl.setAlignmentX(LEFT_ALIGNMENT);

            trendStack.add(trendPill);
            trendStack.add(Box.createVerticalStrut(3));
            trendStack.add(descLbl);

            bottomRow.add(trendStack, BorderLayout.CENTER);
            bottomRow.add(sparklineCanvas, BorderLayout.EAST);
            add(bottomRow, BorderLayout.SOUTH);

            this.countTimer = new Timer(16, e -> stepCountUp());
            this.countTimer.setCoalesce(true);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (onClick != null) {
                        onClick.run();
                    }
                }
            });
        }

        private void setSparklineSeries(double[] series) {
            sparklineCanvas.setSeries(series);
        }

        private void animateToValue(Long newValue) {
            this.targetValue = newValue;
            if (newValue == null) {
                countTimer.stop();
                valueLabel.setText("—");
                valueLabel.setForeground(new Color(168, 159, 145, 160));
                sparklineCanvas.setProgress(1.0);
                return;
            }
            valueLabel.setForeground(DesktopTheme.TEXT);
            if (newValue <= 0) {
                countTimer.stop();
                valueLabel.setText("0");
                sparklineCanvas.setProgress(1.0);
                return;
            }
            countStartNanos = System.nanoTime();
            valueLabel.setText("0");
            sparklineCanvas.setProgress(0.0);
            if (!countTimer.isRunning()) {
                countTimer.start();
            }
        }

        private void stepCountUp() {
            if (targetValue == null) {
                countTimer.stop();
                return;
            }
            double raw = (System.nanoTime() - countStartNanos) / (double) COUNT_DURATION_NANOS;
            if (raw >= 1.0) {
                valueLabel.setText(String.valueOf(targetValue));
                sparklineCanvas.setProgress(1.0);
                countTimer.stop();
                return;
            }
            double eased = 1.0 - Math.pow(1.0 - Math.max(0.0, raw), 3.0);
            valueLabel.setText(String.valueOf(Math.round(targetValue * eased)));
            sparklineCanvas.setProgress(eased);
        }

        private void stopAllAnimations() {
            countTimer.stop();
            stopAnimations();
            if (targetValue != null) {
                valueLabel.setText(String.valueOf(targetValue));
            }
            sparklineCanvas.setProgress(1.0);
        }

        @Override
        public void removeNotify() {
            countTimer.stop();
            super.removeNotify();
        }
    }

    private static final class CircleIconBadge extends JComponent {
        private final Icon icon;
        private final Color accent;

        private CircleIconBadge(Icon icon, Color accent) {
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
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 38));
                g2.fill(new Ellipse2D.Double(1, 1, s, s));
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 95));
                g2.setStroke(new BasicStroke(1.1f));
                g2.draw(new Ellipse2D.Double(1, 1, s, s));

                int ix = (getWidth() - icon.getIconWidth()) / 2;
                int iy = (getHeight() - icon.getIconHeight()) / 2;
                icon.paintIcon(this, g2, ix, iy);
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class TrendPill extends JComponent {
        private final String text;
        private final Color accent;

        private TrendPill(String text, Color accent) {
            this.text = text;
            this.accent = accent;
            setOpaque(false);
            setFont(new Font("Segoe UI", Font.BOLD, 10));
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            return new Dimension(fm.stringWidth(text) + 14, 19);
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 32));
                g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h));
                g2.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 85));
                g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h));

                g2.setFont(getFont());
                g2.setColor(accent);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(text, 7, ((h - fm.getHeight()) / 2) + fm.getAscent());
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Mini-Sparkline suavizado en Java2D dentro de cada tarjeta KPI.
     */
    private static final class SparklineCanvas extends JComponent {
        private final Color accent;
        private double[] series;
        private double progress = 1.0;

        private SparklineCanvas(Color accent, double[] series) {
            this.accent = accent;
            this.series = series == null ? new double[]{2, 5, 4, 7, 6} : series.clone();
            setPreferredSize(new Dimension(76, 30));
            setOpaque(false);
        }

        private void setSeries(double[] newSeries) {
            if (newSeries != null && newSeries.length >= 2) {
                this.series = newSeries.clone();
                repaint();
            }
        }

        private void setProgress(double progress) {
            this.progress = progress;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (series == null || series.length < 2) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

                int w = getWidth();
                int h = getHeight();
                double pad = 4.0;
                double plotW = Math.max(10.0, (w - pad * 2.0) * Math.max(0.15, progress));
                double plotH = Math.max(8.0, h - pad * 2.0);

                double min = Double.MAX_VALUE;
                double max = -Double.MAX_VALUE;
                for (double v : series) {
                    min = Math.min(min, v);
                    max = Math.max(max, v);
                }
                double span = Math.max(1.0, max - min);

                int n = series.length;
                double[] xs = new double[n];
                double[] ys = new double[n];
                for (int i = 0; i < n; i++) {
                    xs[i] = pad + (plotW * i) / (n - 1.0);
                    ys[i] = pad + plotH - ((series[i] - min) / span) * plotH;
                }

                Path2D.Double line = new Path2D.Double();
                line.moveTo(xs[0], ys[0]);
                for (int i = 0; i < n - 1; i++) {
                    double midX = (xs[i] + xs[i + 1]) / 2.0;
                    line.curveTo(midX, ys[i], midX, ys[i + 1], xs[i + 1], ys[i + 1]);
                }

                Path2D.Double fill = new Path2D.Double(line);
                fill.lineTo(xs[n - 1], h - 1.0);
                fill.lineTo(xs[0], h - 1.0);
                fill.closePath();

                g2.setPaint(new GradientPaint(
                        0f, 0f, new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 68),
                        0f, h, new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 0)
                ));
                g2.fill(fill);

                g2.setColor(accent);
                g2.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(line);

                g2.fill(new Ellipse2D.Double(xs[n - 1] - 2.6, ys[n - 1] - 2.6, 5.2, 5.2));
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class QuickActionButton extends JButton {
        private final Color glowColor;
        private final Timer hoverTimer;
        private boolean hovered;
        private float hoverProgress = 0f;

        private QuickActionButton(String title, String subtitle, VectorIcons.Kind iconKind,
                                  Color glowColor, Runnable action) {
            this.glowColor = glowColor;
            setLayout(new BorderLayout(8, 0));
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));

            JLabel iconLabel = new JLabel(VectorIcons.of(iconKind, 17, glowColor));
            iconLabel.setVerticalAlignment(SwingConstants.CENTER);
            add(iconLabel, BorderLayout.WEST);

            JPanel textStack = new JPanel();
            textStack.setOpaque(false);
            textStack.setLayout(new BoxLayout(textStack, BoxLayout.Y_AXIS));

            JLabel titleLbl = new JLabel(title);
            titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
            titleLbl.setForeground(DesktopTheme.TEXT);

            JLabel subLbl = new JLabel(subtitle);
            subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            subLbl.setForeground(DesktopTheme.MUTED);

            textStack.add(titleLbl);
            textStack.add(subLbl);
            add(textStack, BorderLayout.CENTER);

            this.hoverTimer = new Timer(16, e -> {
                float target = hovered ? 1f : 0f;
                float delta = 0.15f;
                if (Math.abs(hoverProgress - target) <= delta) {
                    hoverProgress = target;
                    ((Timer) e.getSource()).stop();
                } else {
                    hoverProgress += hovered ? delta : -delta;
                }
                repaint();
            });
            this.hoverTimer.setCoalesce(true);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    if (!hoverTimer.isRunning()) {
                        hoverTimer.start();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    if (!hoverTimer.isRunning()) {
                        hoverTimer.start();
                    }
                }
            });
            addActionListener(e -> {
                if (action != null) {
                    action.run();
                }
            });
        }

        private void stopAnimations() {
            hoverTimer.stop();
            hoverProgress = 0f;
            hovered = false;
        }

        @Override
        public void removeNotify() {
            stopAnimations();
            super.removeNotify();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                Color bg = DesktopTheme.blend(DesktopTheme.PANEL_SOLID, DesktopTheme.PANEL_HOVER_SOLID, hoverProgress);
                g2.setColor(bg);
                g2.fill(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 12, 12));

                if (hoverProgress > 0.02f) {
                    g2.setColor(new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(),
                            Math.round(50 * hoverProgress)));
                    g2.setStroke(new BasicStroke(2.6f));
                    g2.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 4f, h - 4f, 12, 12));
                }

                Color border = DesktopTheme.blend(DesktopTheme.BORDER, glowColor, hoverProgress);
                g2.setColor(border);
                g2.setStroke(new BasicStroke(1.0f + 0.4f * hoverProgress));
                g2.draw(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 12, 12));
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    private static final class TimelineNode extends JPanel {
        private TimelineNode(DashboardSnapshot.ActivityItem item, boolean showBottomDivider) {
            super(new BorderLayout(0, 3));
            setOpaque(false);
            setAlignmentX(LEFT_ALIGNMENT);
            setBorder(BorderFactory.createCompoundBorder(
                    showBottomDivider
                            ? BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(255, 255, 255, 16))
                            : BorderFactory.createEmptyBorder(),
                    BorderFactory.createEmptyBorder(7, 4, 8, 14)
            ));

            Color dotColor = resolveDotColor(item.type());

            JPanel topRow = new JPanel(new BorderLayout(8, 0));
            topRow.setOpaque(false);

            String rawTitle = item.title() == null || item.title().isBlank() ? "Actividad" : item.title();
            JLabel titleLabel = new JLabel(rawTitle, new StatusDotIcon(dotColor), SwingConstants.LEFT);
            titleLabel.setIconTextGap(8);
            titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
            titleLabel.setForeground(DesktopTheme.TEXT);
            titleLabel.setMinimumSize(new Dimension(40, 18));

            String rawTime = item.timestamp() == null ? "" : item.timestamp();
            JLabel timeLabel = new JLabel(rawTime, SwingConstants.RIGHT);
            timeLabel.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            timeLabel.setForeground(DesktopTheme.MUTED);

            topRow.add(titleLabel, BorderLayout.CENTER);
            topRow.add(timeLabel, BorderLayout.EAST);
            add(topRow, BorderLayout.NORTH);

            String rawDetail = item.detail() == null ? "" : item.detail();
            JLabel detailLabel = new JLabel(rawDetail, SwingConstants.LEFT);
            detailLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            detailLabel.setForeground(DesktopTheme.MUTED);
            detailLabel.setBorder(BorderFactory.createEmptyBorder(0, 18, 0, 0));
            detailLabel.setMinimumSize(new Dimension(40, 16));
            add(detailLabel, BorderLayout.CENTER);
        }

        private static Color resolveDotColor(String type) {
            String t = (type == null ? "" : type).toLowerCase(Locale.ROOT);
            if (t.contains("aprob") || t.contains("checkin") || t.contains("check_in") || t.contains("crea") || t.contains("exitoso")) {
                return DesktopTheme.TEAL;
            }
            if (t.contains("rechaz") || t.contains("inci") || t.contains("err") || t.contains("fallido") || t.contains("bloq")) {
                return DesktopTheme.RED;
            }
            if (t.contains("pend") || t.contains("olvido")) {
                return DesktopTheme.SAND_GOLD;
            }
            return DesktopTheme.PRIMARY;
        }
    }

    private static final class StatusDotIcon implements Icon {
        private final Color color;

        private StatusDotIcon(Color color) {
            this.color = color;
        }

        @Override
        public int getIconWidth() {
            return 10;
        }

        @Override
        public int getIconHeight() {
            return 10;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 60));
                g2.fill(new Ellipse2D.Double(x, y, 10.0, 10.0));
                g2.setColor(color);
                g2.fill(new Ellipse2D.Double(x + 2.0, y + 2.0, 6.0, 6.0));
            } finally {
                g2.dispose();
            }
        }
    }
}
