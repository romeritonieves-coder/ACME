package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.DashboardController;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.security.SessionManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Centro de Comando Ejecutivo SICA "ACME Desert Command".
 * Totalmente rediseñado con Header Ejecutivo dinámico, KPIs interactivos con navegación directa,
 * gráficos ligeros Java2D, tabla de visitas recientes con búsqueda en vivo y badges redondeados,
 * feed vertical de actividad reciente y accesos directos.
 */
public final class DashboardPanel extends DesktopPanel {
    private static final DateTimeFormatter CLOCK_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM yyyy · HH:mm:ss", new Locale("es", "CO"));

    private final DashboardController controller;
    private final Consumer<String> navigate;
    private final Consumer<Boolean> connectionStatus;
    private final Consumer<Long> pendingApprovalsBadge;

    private final JPanel kpiRow = new JPanel(new GridLayout(1, 4, 14, 0));
    private final Map<String, InteractiveKpiCard> cards = new LinkedHashMap<>();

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

    private final JPanel timelineList = new JPanel();
    private final JLabel clockLabel = new JLabel();
    private final JLabel dbBadge = new JLabel("● Conexión MySQL: Verificando...");
    private final JLabel loadStatus = new JLabel("Listo");
    private final JCheckBox autoRefreshToggle = new JCheckBox("Auto-refresco (30s)", true);

    private final AtomicBoolean loading = new AtomicBoolean();
    private final Timer refreshTimer;
    private final Timer clockTimer;
    private boolean closed;

    public DashboardPanel(SicaApplicationContext context, Consumer<String> navigate,
                          Consumer<Boolean> connectionStatus) {
        this(context, navigate, connectionStatus, null);
    }

    public DashboardPanel(SicaApplicationContext context, Consumer<String> navigate,
                          Consumer<Boolean> connectionStatus, Consumer<Long> pendingApprovalsBadge) {
        this.controller = new DashboardController(context);
        this.navigate = navigate;
        this.connectionStatus = connectionStatus;
        this.pendingApprovalsBadge = pendingApprovalsBadge;

        buildUi();

        refreshTimer = new Timer(30_000, event -> {
            if (autoRefreshToggle.isSelected()) {
                refresh();
            }
        });
        refreshTimer.setCoalesce(true);

        clockTimer = new Timer(1000, event -> updateClock());
        clockTimer.setCoalesce(true);
        updateClock();
    }

    private void buildUi() {
        setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        JPanel contentContainer = new JPanel();
        contentContainer.setOpaque(false);
        contentContainer.setLayout(new BoxLayout(contentContainer, BoxLayout.Y_AXIS));

        // 1. Header Ejecutivo
        contentContainer.add(buildExecutiveHeader());
        contentContainer.add(Box.createVerticalStrut(14));

        // 2. Fila de 4 KPIs Interactivos
        contentContainer.add(buildKpiSection());
        contentContainer.add(Box.createVerticalStrut(14));

        // 3. Gráficos Visuales Java2D (Flujo + Donut)
        contentContainer.add(chartsPanel);
        contentContainer.add(Box.createVerticalStrut(14));

        // 4. Panel Inferior de Doble Columna (65% Visitas / 35% Feed + Accesos)
        contentContainer.add(buildLowerSplitSection());

        JScrollPane scrollPane = new JScrollPane(contentContainer);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(scrollPane, BorderLayout.CENTER);
    }

    private JPanel buildExecutiveHeader() {
        JPanel headerCard = DesktopTheme.createGlassCard(new BorderLayout(14, 8), 16);
        headerCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        // Lado Izquierdo: Saludo con nombre, rol y reloj en vivo
        JPanel leftBlock = new JPanel();
        leftBlock.setOpaque(false);
        leftBlock.setLayout(new BoxLayout(leftBlock, BoxLayout.Y_AXIS));

        com.acme.sica.model.Usuario user = SessionManager.getInstance().getCurrentUser();
        String userName = user != null ? user.getNombre() : "Operador";
        String userRole = SessionManager.getInstance().getCurrentRole() != null
                ? SessionManager.getInstance().getCurrentRole() : "Usuario Autorizado";

        JLabel welcomeLabel = new JLabel("¡Bienvenido, " + userName + "! · " + userRole);
        welcomeLabel.setFont(new Font("Segoe UI", Font.BOLD, 17));
        welcomeLabel.setForeground(DesktopTheme.TEXT);

        clockLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        clockLabel.setForeground(DesktopTheme.MUTED);

        leftBlock.add(welcomeLabel);
        leftBlock.add(Box.createVerticalStrut(2));
        leftBlock.add(clockLabel);
        headerCard.add(leftBlock, BorderLayout.WEST);

        // Lado Derecho: Estado BD + Botón de refresco + Toggle auto-refresco
        JPanel rightBlock = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightBlock.setOpaque(false);

        dbBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        dbBadge.setForeground(DesktopTheme.GREEN);

        JButton refreshNowBtn = new JButton("↻ Refrescar ahora");
        DesktopTheme.setButtonColor(refreshNowBtn, DesktopTheme.PRIMARY);
        refreshNowBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshNowBtn.addActionListener(event -> refresh());

        autoRefreshToggle.setOpaque(false);
        autoRefreshToggle.setForeground(DesktopTheme.MUTED);
        autoRefreshToggle.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        autoRefreshToggle.setFocusPainted(false);

        loadStatus.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        loadStatus.setForeground(DesktopTheme.MUTED);

        rightBlock.add(dbBadge);
        rightBlock.add(Box.createHorizontalStrut(4));
        rightBlock.add(loadStatus);
        rightBlock.add(autoRefreshToggle);
        rightBlock.add(refreshNowBtn);

        headerCard.add(rightBlock, BorderLayout.EAST);
        return headerCard;
    }

    private void updateClock() {
        LocalDateTime now = LocalDateTime.now();
        String formatted = now.format(CLOCK_FORMAT);
        // Capitalizar la primera letra del día
        if (!formatted.isEmpty()) {
            formatted = Character.toUpperCase(formatted.charAt(0)) + formatted.substring(1);
        }
        clockLabel.setText("🕒 " + formatted);
    }

    private JPanel buildKpiSection() {
        kpiRow.setOpaque(false);

        // 1. Personas Actualmente Dentro -> Evacuación
        InteractiveKpiCard cardInside = new InteractiveKpiCard(
                "👥", "Personas dentro", "Censo de ocupación actual",
                DesktopTheme.SECONDARY, () -> navigate.accept("evacuación")
        );
        cards.put("peopleInside", cardInside);
        kpiRow.add(cardInside);

        // 2. Solicitudes Pendientes -> Aprobaciones
        InteractiveKpiCard cardPending = new InteractiveKpiCard(
                "⏳", "Solicitudes pendientes", "Autorizaciones por revisar",
                DesktopTheme.AMBER, () -> navigate.accept("aprobaciones")
        );
        cards.put("pendingRequests", cardPending);
        kpiRow.add(cardPending);

        // 3. Visitas Hoy -> Portería
        InteractiveKpiCard cardVisits = new InteractiveKpiCard(
                "📋", "Visitas registradas hoy", "Flujo operativo del día",
                DesktopTheme.PRIMARY, () -> navigate.accept("portería")
        );
        cards.put("visitsToday", cardVisits);
        kpiRow.add(cardVisits);

        // 4. Incidentes Abiertos -> Incidentes
        InteractiveKpiCard cardIncidents = new InteractiveKpiCard(
                "⚠️", "Incidentes activos", "Novedades en investigación",
                DesktopTheme.RED, () -> navigate.accept("incidentes")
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

        // Columna Izquierda (65%): Tabla de Visitas Recientes con Búsqueda en Vivo
        gbc.gridx = 0;
        gbc.weightx = 0.65;
        gbc.insets = new Insets(0, 0, 0, 7);
        splitPanel.add(buildRecentVisitsCard(), gbc);

        // Columna Derecha (35%): Feed de Actividad + Accesos Rápidos
        gbc.gridx = 1;
        gbc.weightx = 0.35;
        gbc.insets = new Insets(0, 7, 0, 0);
        splitPanel.add(buildActivityAndActionsCard(), gbc);

        return splitPanel;
    }

    private JPanel buildRecentVisitsCard() {
        JPanel card = DesktopTheme.createGlassCard(new BorderLayout(0, 10), 16);

        // Header de la tarjeta con Buscador en Vivo
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Visitas Recientes");
        title.setFont(new Font("Segoe UI", Font.BOLD, 15));
        title.setForeground(DesktopTheme.TEXT);
        JLabel subtitle = new JLabel("Monitoreo en tiempo real de ingresos y salidas");
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        subtitle.setForeground(DesktopTheme.MUTED);
        titleBlock.add(title);
        titleBlock.add(subtitle);
        header.add(titleBlock, BorderLayout.WEST);

        // Campo de búsqueda en vivo con RowFilter
        searchField.setPreferredSize(new Dimension(240, 32));
        searchField.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT, "🔍 Filtrar por persona, empresa...");
        searchField.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 10; margin: 2,6,2,6");
        searchField.setBackground(new Color(11, 18, 32));
        searchField.setForeground(DesktopTheme.TEXT);
        searchField.setCaretColor(DesktopTheme.PRIMARY);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void updateFilter() {
                String query = searchField.getText().trim();
                if (query.isEmpty()) {
                    tableSorter.setRowFilter(null);
                } else {
                    tableSorter.setRowFilter(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(query)));
                }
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

        // Tabla estilizada con StateBadgeRenderer
        DesktopTheme.styleTable(visitsTable);
        visitsTable.setRowSorter(tableSorter);
        visitsTable.setRowHeight(36);
        visitsTable.getColumnModel().getColumn(2).setCellRenderer(new StateBadgeRenderer());

        JScrollPane tableScroll = new JScrollPane(visitsTable);
        tableScroll.setBorder(BorderFactory.createEmptyBorder());
        tableScroll.getViewport().setBackground(DesktopTheme.PANEL_SOLID);
        tableScroll.setPreferredSize(new Dimension(400, 240));
        card.add(tableScroll, BorderLayout.CENTER);

        return card;
    }

    private JPanel buildActivityAndActionsCard() {
        JPanel rightContainer = new JPanel();
        rightContainer.setOpaque(false);
        rightContainer.setLayout(new BoxLayout(rightContainer, BoxLayout.Y_AXIS));

        // 1. Accesos Rápidos (Botones Directos)
        JPanel actionsCard = DesktopTheme.createGlassCard(new BorderLayout(0, 8), 16);
        JLabel actionsTitle = new JLabel("Accesos Rápidos");
        actionsTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        actionsTitle.setForeground(DesktopTheme.TEXT);
        actionsCard.add(actionsTitle, BorderLayout.NORTH);

        JPanel actionsGrid = new JPanel(new GridLayout(2, 2, 8, 8));
        actionsGrid.setOpaque(false);

        actionsGrid.add(createQuickActionButton("Registrar Ingreso", "◈ Portería", "portería"));
        actionsGrid.add(createQuickActionButton("Revisar Aprobaciones", "✓ Solicitudes", "aprobaciones"));
        actionsGrid.add(createQuickActionButton("Reportar Incidente", "⚠️ Novedades", "incidentes"));
        actionsGrid.add(createQuickActionButton("Lista Evacuación", "⌖ Censo general", "evacuación"));

        actionsCard.add(actionsGrid, BorderLayout.CENTER);
        rightContainer.add(actionsCard);
        rightContainer.add(Box.createVerticalStrut(10));

        // 2. Feed de Actividad Reciente (Timeline Vertical)
        JPanel feedCard = DesktopTheme.createGlassCard(new BorderLayout(0, 8), 16);
        JLabel feedTitle = new JLabel("Feed de Actividad");
        feedTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        feedTitle.setForeground(DesktopTheme.TEXT);
        feedCard.add(feedTitle, BorderLayout.NORTH);

        timelineList.setOpaque(false);
        timelineList.setLayout(new BoxLayout(timelineList, BoxLayout.Y_AXIS));

        JScrollPane timelineScroll = new JScrollPane(timelineList);
        timelineScroll.setBorder(BorderFactory.createEmptyBorder());
        timelineScroll.setOpaque(false);
        timelineScroll.getViewport().setOpaque(false);
        timelineScroll.setPreferredSize(new Dimension(280, 160));
        feedCard.add(timelineScroll, BorderLayout.CENTER);

        rightContainer.add(feedCard);
        return rightContainer;
    }

    private JButton createQuickActionButton(String title, String subtitle, String targetModule) {
        JButton button = new JButton("<html><b>" + title + "</b><br><span style='color:#94A3B8; font-size:10px;'>"
                + subtitle + "</span></html>");
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 12");
        button.setBackground(new Color(20, 31, 54));
        button.setForeground(DesktopTheme.TEXT);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(234, 88, 12, 60), 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(new Color(30, 45, 76));
                button.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(DesktopTheme.PRIMARY, 1, true),
                        BorderFactory.createEmptyBorder(6, 10, 6, 10)
                ));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(new Color(20, 31, 54));
                button.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(new Color(234, 88, 12, 60), 1, true),
                        BorderFactory.createEmptyBorder(6, 10, 6, 10)
                ));
            }
        });
        button.addActionListener(event -> navigate.accept(targetModule));
        return button;
    }

    private void refresh() {
        if (closed || !loading.compareAndSet(false, true)) {
            return;
        }
        loadStatus.setText("Actualizando…");
        loadStatus.setForeground(DesktopTheme.SECONDARY);

        UiTasks.run(this, "No fue posible cargar el dashboard.", controller::load, this::showSnapshot,
                message -> {
                    if (!closed) {
                        loadStatus.setText("Error al actualizar");
                        loadStatus.setForeground(DesktopTheme.RED);
                        dbBadge.setText("● Sin conexión a BD");
                        dbBadge.setForeground(DesktopTheme.RED);
                        connectionStatus.accept(false);
                    }
                    loading.set(false);
                });
    }

    private void showSnapshot(DashboardSnapshot snapshot) {
        if (closed) {
            loading.set(false);
            return;
        }

        // Actualizar KPIs
        setKpiValue("peopleInside", snapshot.peopleInside());
        setKpiValue("pendingRequests", snapshot.pendingRequests());
        setKpiValue("visitsToday", snapshot.visitsToday());
        setKpiValue("openIncidents", snapshot.openIncidents());

        // Notificar badge en MainFrame si existe
        if (pendingApprovalsBadge != null) {
            pendingApprovalsBadge.accept(snapshot.pendingRequests());
        }

        // Actualizar Gráficos
        chartsPanel.updateData(snapshot.accessFlow(), snapshot.visitsDistribution());

        // Actualizar Tabla de Visitas Recientes
        visitsModel.setRowCount(0);
        snapshot.recentVisits().forEach(visit -> visitsModel.addRow(new Object[]{
                visit.person(), visit.company(), visit.state(), visit.entryTime()
        }));

        // Actualizar Feed de Actividad (Timeline)
        showTimeline(snapshot.recentActivity());

        // Estado de conexión y hora
        dbBadge.setText("● Base de datos conectada");
        dbBadge.setForeground(DesktopTheme.GREEN);
        loadStatus.setText("Actualizado " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));
        loadStatus.setForeground(DesktopTheme.MUTED);

        connectionStatus.accept(true);
        loading.set(false);
    }

    private void setKpiValue(String key, Long value) {
        InteractiveKpiCard card = cards.get(key);
        if (card != null) {
            card.setValue(value == null ? "—" : String.valueOf(value), value != null && value > 0);
        }
    }

    private void showTimeline(List<DashboardSnapshot.ActivityItem> items) {
        timelineList.removeAll();
        if (items.isEmpty()) {
            JLabel empty = new JLabel("No hay actividad reciente.");
            empty.setForeground(DesktopTheme.MUTED);
            empty.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            empty.setBorder(BorderFactory.createEmptyBorder(10, 8, 10, 8));
            timelineList.add(empty);
        } else {
            for (DashboardSnapshot.ActivityItem item : items) {
                timelineList.add(new TimelineNode(item));
                timelineList.add(Box.createVerticalStrut(4));
            }
        }
        timelineList.revalidate();
        timelineList.repaint();
    }

    @Override
    void onActivate() {
        refresh();
        refreshTimer.start();
        clockTimer.start();
    }

    @Override
    void onDeactivate() {
        refreshTimer.stop();
        clockTimer.stop();
    }

    @Override
    public void close() {
        closed = true;
        refreshTimer.stop();
        clockTimer.stop();
    }

    /**
     * Tarjeta interactiva de KPI con bordes redondeados (RoundRectangle2D),
     * barra superior de acento, icono distintivo, cifra grande, subtítulo y click para navegar.
     */
    private static final class InteractiveKpiCard extends JPanel {
        private final JLabel valueLabel = new JLabel("—");
        private final JLabel subtitleLabel = new JLabel();
        private final Color accentColor;
        private boolean hovered;

        private InteractiveKpiCard(String icon, String title, String description, Color accent, Runnable onClick) {
            super(new BorderLayout(0, 6));
            this.accentColor = accent;
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

            // Cabecera: Título e Icono
            JPanel head = new JPanel(new BorderLayout());
            head.setOpaque(false);
            JLabel titleLabel = new JLabel(title);
            titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
            titleLabel.setForeground(DesktopTheme.MUTED);

            JLabel iconLabel = new JLabel(icon);
            iconLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 15));
            head.add(titleLabel, BorderLayout.WEST);
            head.add(iconLabel, BorderLayout.EAST);
            add(head, BorderLayout.NORTH);

            // Cifra grande
            valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 30));
            valueLabel.setForeground(DesktopTheme.TEXT);
            add(valueLabel, BorderLayout.CENTER);

            // Subtítulo descriptivo
            subtitleLabel.setText(description);
            subtitleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            subtitleLabel.setForeground(DesktopTheme.MUTED);
            add(subtitleLabel, BorderLayout.SOUTH);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (onClick != null) {
                        onClick.run();
                    }
                }
            });
        }

        private void setValue(String val, boolean hasValue) {
            valueLabel.setText(val);
            if (hasValue) {
                valueLabel.setForeground(DesktopTheme.TEXT);
            } else {
                valueLabel.setForeground(new Color(148, 163, 184, 160));
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                // Fondo Glassmorphism
                g2.setColor(hovered ? DesktopTheme.PANEL_HOVER : DesktopTheme.PANEL);
                g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 16, 16));

                // Barra superior de acento temático
                g2.setColor(accentColor);
                g2.fill(new RoundRectangle2D.Float(1, 1, w - 3, 4, 4, 4));

                // Borde redondeado
                g2.setColor(hovered ? accentColor : DesktopTheme.BORDER);
                g2.setStroke(new BasicStroke(hovered ? 1.5f : 1.0f));
                g2.draw(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, 16, 16));
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /**
     * Renderer de insignias redondeadas (Píldoras) con color según estado semántico.
     */
    private static final class StateBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            String text = value == null ? "" : value.toString();
            return new StateBadgeComponent(text);
        }
    }

    private static final class StateBadgeComponent extends JComponent {
        private final String state;

        private StateBadgeComponent(String state) {
            this.state = state;
            setPreferredSize(new Dimension(130, 28));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                Color textColor;
                Color bgPill;
                Color borderPill;

                String norm = state.toLowerCase(Locale.ROOT);
                if (norm.contains("dentro") || norm.contains("aprobado") || norm.contains("activo")) {
                    textColor = DesktopTheme.GREEN;
                    bgPill = DesktopTheme.GREEN_SOFT;
                    borderPill = new Color(16, 185, 129, 90);
                } else if (norm.contains("pendiente")) {
                    textColor = DesktopTheme.AMBER;
                    bgPill = DesktopTheme.AMBER_SOFT;
                    borderPill = new Color(245, 158, 11, 90);
                } else if (norm.contains("rechaz") || norm.contains("incidente") || norm.contains("prohib")) {
                    textColor = DesktopTheme.RED;
                    bgPill = DesktopTheme.RED_SOFT;
                    borderPill = new Color(239, 68, 68, 90);
                } else {
                    textColor = DesktopTheme.SECONDARY;
                    bgPill = new Color(6, 182, 212, 35);
                    borderPill = new Color(6, 182, 212, 80);
                }

                int w = getWidth();
                int h = getHeight();

                g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
                FontMetrics fm = g2.getFontMetrics();
                int textW = fm.stringWidth(state);
                int pillW = Math.min(w - 12, textW + 18);
                int pillH = 22;
                int pillX = 6;
                int pillY = (h - pillH) / 2;

                g2.setColor(bgPill);
                g2.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, pillH, pillH));

                g2.setColor(borderPill);
                g2.setStroke(new BasicStroke(1.0f));
                g2.draw(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, pillH, pillH));

                g2.setColor(textColor);
                int tx = pillX + (pillW - textW) / 2;
                int ty = pillY + ((pillH - fm.getHeight()) / 2) + fm.getAscent();
                g2.drawString(state, tx, ty);
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Nodo de la línea de tiempo vertical para eventos de actividad reciente.
     */
    private static final class TimelineNode extends JPanel {
        private TimelineNode(DashboardSnapshot.ActivityItem item) {
            super(new BorderLayout(10, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 2));

            // Indicador de punto de timeline
            JPanel dotCol = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics2D g2 = (Graphics2D) g.create();
                    try {
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        Color dotColor = DesktopTheme.PRIMARY;
                        String t = (item.type() == null ? "" : item.type()).toLowerCase(Locale.ROOT);
                        if (t.contains("aprob") || t.contains("in") || t.contains("crea")) {
                            dotColor = DesktopTheme.GREEN;
                        } else if (t.contains("rechaz") || t.contains("inci") || t.contains("err")) {
                            dotColor = DesktopTheme.RED;
                        } else if (t.contains("pend")) {
                            dotColor = DesktopTheme.AMBER;
                        }

                        // Punto circular
                        g2.setColor(dotColor);
                        g2.fillOval(3, 4, 8, 8);
                        // Anillo tenue
                        g2.setColor(new Color(dotColor.getRed(), dotColor.getGreen(), dotColor.getBlue(), 60));
                        g2.drawOval(1, 2, 12, 12);
                    } finally {
                        g2.dispose();
                    }
                }
            };
            dotCol.setOpaque(false);
            dotCol.setPreferredSize(new Dimension(16, 28));
            add(dotCol, BorderLayout.WEST);

            // Contenido: Título + Hora + Detalle
            JPanel content = new JPanel();
            content.setOpaque(false);
            content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

            JPanel titleRow = new JPanel(new BorderLayout());
            titleRow.setOpaque(false);
            JLabel titleLabel = new JLabel(item.title() == null ? "Actividad" : item.title());
            titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
            titleLabel.setForeground(DesktopTheme.TEXT);

            JLabel timeLabel = new JLabel(item.timestamp());
            timeLabel.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            timeLabel.setForeground(DesktopTheme.MUTED);

            titleRow.add(titleLabel, BorderLayout.WEST);
            titleRow.add(timeLabel, BorderLayout.EAST);
            content.add(titleRow);

            JLabel detailLabel = new JLabel(item.detail() == null ? "" : item.detail());
            detailLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            detailLabel.setForeground(DesktopTheme.MUTED);
            content.add(detailLabel);

            add(content, BorderLayout.CENTER);
        }
    }
}
