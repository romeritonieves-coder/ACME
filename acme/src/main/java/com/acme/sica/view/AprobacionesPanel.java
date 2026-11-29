package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.AprobacionesController;
import com.acme.sica.controller.DashboardController;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.VwSolicitudesPendientes;
import com.acme.sica.pattern.observer.AccesoEvento;
import com.acme.sica.pattern.observer.AccesoObserver;
import com.acme.sica.security.SessionManager;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Módulo de Aprobaciones en Tiempo Real unificado con ModuleHeaderBand,
 * CompactKpiStrip semitransparente y tabla de cristal libre de artefactos.
 */
public final class AprobacionesPanel extends DesktopPanel implements AccesoObserver {
    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final AprobacionesController controller;
    private final DashboardController dashboardController;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Solicitudes Pendientes", "En cola de autorización", VectorIcons.Kind.APPROVALS, DesktopTheme.SAND_GOLD),
            new CompactKpiStrip.KpiSpec("Visitas de Hoy", "Total del día actual", VectorIcons.Kind.GATE, DesktopTheme.PRIMARY),
            new CompactKpiStrip.KpiSpec("Personas Dentro", "Actualmente en complejo", VectorIcons.Kind.EVACUATION, DesktopTheme.TEAL),
            new CompactKpiStrip.KpiSpec("Incidentes Abiertos", "Alertas bajo seguimiento", VectorIcons.Kind.INCIDENTS, DesktopTheme.RED)
    );
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Visita", "Visitante", "Documento", "Tipo", "Estado", "Empresa", "Anfitrión", "Fecha"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JPanel requestCards = new JPanel(new CardLayout());
    private final DesertCardPanel emptyState = new DesertCardPanel(new BorderLayout(8, 8), 16);
    private final JTextField search = new JTextField(22);
    private final JTextField dateFilter = new JTextField(10);
    private final JLabel status = new JLabel(" ");
    private final JLabel refreshed = new JLabel("Actualización automática activa");
    private final JButton approveButton = new JButton("Aprobar", VectorIcons.of(VectorIcons.Kind.APPROVALS, 15, DesktopTheme.TEXT));
    private final JButton rejectButton = new JButton("Rechazar");
    private final JButton refreshButton = new JButton("Actualizar", VectorIcons.of(VectorIcons.Kind.REFRESH, 15, DesktopTheme.TEXT));
    private final AtomicBoolean refreshing = new AtomicBoolean();
    private final AtomicBoolean loadingMetrics = new AtomicBoolean();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "sica-approval-refresh");
        thread.setDaemon(true);
        return thread;
    });
    private final Timer searchTimer;
    private List<VwSolicitudesPendientes> allRequests = List.of();
    private ScheduledFuture<?> refreshTask;
    private ScheduledFuture<?> metricsTask;
    private volatile boolean closed;

    public AprobacionesPanel(SicaApplicationContext context) {
        this(context.appContainer());
    }

    public AprobacionesPanel(AppContainer container) {
        controller = new AprobacionesController(container);
        dashboardController = new DashboardController(container);
        searchTimer = new Timer(180, event -> applyFilters());
        searchTimer.setRepeats(false);
        controller.suscribir(this);
        buildUi();
    }

    private void buildUi() {
        JPanel northStack = new JPanel(new BorderLayout(0, 10));
        northStack.setOpaque(false);

        refreshed.setFont(new Font("Segoe UI", Font.BOLD, 11));
        refreshed.setForeground(DesktopTheme.MUTED);
        refreshed.setHorizontalAlignment(SwingConstants.RIGHT);

        DesktopTheme.setButtonColor(refreshButton, DesktopTheme.PRIMARY);
        refreshButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshButton.setToolTipText("Actualizar la lista ahora");
        refreshButton.addActionListener(event -> refresh());

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.APPROVALS,
                DesktopTheme.SAND_GOLD,
                "Aprobaciones en Tiempo Real",
                "Autorice o rechace solicitudes de acceso no anunciadas y pases temporales con sincronización cada 5 s.",
                refreshed,
                refreshButton
        );
        northStack.add(headerBand, BorderLayout.NORTH);
        northStack.add(kpiStrip, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        DesertCardPanel requestPanel = new DesertCardPanel(new BorderLayout(0, 12), 16);
        requestPanel.add(buildFilters(), BorderLayout.NORTH);
        requestCards.setOpaque(false);

        ModernTableStyler.apply(table, 3, 4);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(0).setPreferredWidth(76);
        table.getColumnModel().getColumn(1).setPreferredWidth(160);
        table.getColumnModel().getColumn(2).setPreferredWidth(130);
        table.getColumnModel().getColumn(3).setPreferredWidth(115);
        table.getColumnModel().getColumn(4).setPreferredWidth(180);
        table.getColumnModel().getColumn(5).setPreferredWidth(155);
        table.getColumnModel().getColumn(6).setPreferredWidth(150);
        table.getColumnModel().getColumn(7).setPreferredWidth(150);
        table.getSelectionModel().addListSelectionListener(event -> updateActionState());

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createEmptyBorder());
        tableScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        ModernScrollBarUI.apply(tableScroll);
        requestCards.add(tableScroll, "table");
        buildEmptyState();
        requestCards.add(emptyState, "empty");
        requestPanel.add(requestCards, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        actions.setOpaque(false);
        DesktopTheme.setButtonColor(approveButton, DesktopTheme.GREEN);
        DesktopTheme.setButtonColor(rejectButton, DesktopTheme.RED);
        approveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        rejectButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        approveButton.setToolTipText("Aprobar la solicitud seleccionada");
        rejectButton.setToolTipText("Rechazar la solicitud seleccionada");
        approveButton.setEnabled(false);
        rejectButton.setEnabled(false);
        approveButton.addActionListener(event -> resolve(true));
        rejectButton.addActionListener(event -> resolve(false));
        actions.add(approveButton);
        actions.add(rejectButton);
        footer.add(actions, BorderLayout.WEST);

        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        status.setForeground(DesktopTheme.MUTED);
        status.setBorder(BorderFactory.createEmptyBorder(8, 2, 0, 0));
        footer.add(status, BorderLayout.SOUTH);
        requestPanel.add(footer, BorderLayout.SOUTH);

        add(requestPanel, BorderLayout.CENTER);
    }

    private JPanel buildFilters() {
        JPanel filters = new JPanel(new BorderLayout(10, 8));
        filters.setOpaque(false);
        JLabel hint = new JLabel("Solicitudes en cola de revisión");
        hint.setForeground(DesktopTheme.TEXT);
        hint.setFont(new Font("Segoe UI", Font.BOLD, 13));
        filters.add(hint, BorderLayout.WEST);

        JPanel fields = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        fields.setOpaque(false);

        DesktopTheme.styleInput(search);
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        search.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        search.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Buscar visitante, documento, empresa…");

        DesktopTheme.styleInput(dateFilter);
        dateFilter.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "AAAA-MM-DD");
        dateFilter.setColumns(10);

        DocumentListener dl = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                searchTimer.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                searchTimer.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                searchTimer.restart();
            }
        };
        search.getDocument().addDocumentListener(dl);
        dateFilter.getDocument().addDocumentListener(dl);

        fields.add(search);
        fields.add(dateFilter);
        filters.add(fields, BorderLayout.EAST);
        return filters;
    }

    private void buildEmptyState() {
        JPanel message = new JPanel();
        message.setOpaque(false);
        message.setLayout(new BoxLayout(message, BoxLayout.Y_AXIS));
        JLabel icon = new JLabel(VectorIcons.of(VectorIcons.Kind.APPROVALS, 44, DesktopTheme.SAND_GOLD), SwingConstants.CENTER);
        icon.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel title = new JLabel("No hay solicitudes pendientes");
        title.setForeground(DesktopTheme.TEXT);
        title.setFont(new Font("Segoe UI", Font.BOLD, 17));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel subtitle = new JLabel("Las nuevas solicitudes de portería aparecerán aquí automáticamente.");
        subtitle.setForeground(DesktopTheme.MUTED);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);
        message.add(Box.createVerticalGlue());
        message.add(icon);
        message.add(Box.createVerticalStrut(10));
        message.add(title);
        message.add(Box.createVerticalStrut(6));
        message.add(subtitle);
        message.add(Box.createVerticalGlue());
        emptyState.add(message, BorderLayout.CENTER);
    }

    @Override
    void onActivate() {
        refresh();
        refreshMetrics();
        if (refreshTask == null || refreshTask.isCancelled()) {
            refreshTask = scheduler.scheduleAtFixedRate(
                    () -> SwingUtilities.invokeLater(this::refresh), 5, 5, TimeUnit.SECONDS);
        }
        if (metricsTask == null || metricsTask.isCancelled()) {
            metricsTask = scheduler.scheduleAtFixedRate(
                    () -> SwingUtilities.invokeLater(this::refreshMetrics), 30, 30, TimeUnit.SECONDS);
        }
    }

    @Override
    void onDeactivate() {
        if (refreshTask != null) {
            refreshTask.cancel(false);
            refreshTask = null;
        }
        if (metricsTask != null) {
            metricsTask.cancel(false);
            metricsTask = null;
        }
    }

    private void refresh() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refresh);
            return;
        }
        if (closed || !refreshing.compareAndSet(false, true)) {
            return;
        }
        refreshButton.setEnabled(false);
        UiTasks.run(this, "No fue posible actualizar las solicitudes.",
                controller::pendientes, this::showRequests, message -> {
                    if (!closed) {
                        status.setText(message);
                        status.setForeground(DesktopTheme.RED);
                        refreshed.setText("Error de actualización");
                        refreshed.setForeground(DesktopTheme.RED);
                    }
                    refreshButton.setEnabled(true);
                    refreshing.set(false);
                });
    }

    private void refreshMetrics() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(this::refreshMetrics);
            return;
        }
        if (closed || !loadingMetrics.compareAndSet(false, true)) {
            return;
        }
        UiTasks.run(this, "No fue posible cargar los indicadores.",
                dashboardController::load, snapshot -> {
                    applyMetrics(snapshot);
                    loadingMetrics.set(false);
                }, message -> loadingMetrics.set(false));
    }

    private void applyMetrics(DashboardSnapshot snapshot) {
        long pending = snapshot.pendingRequests() == null ? allRequests.size() : snapshot.pendingRequests();
        long today = snapshot.visitsToday() == null ? 0L : snapshot.visitsToday();
        long inside = snapshot.peopleInside() == null ? 0L : snapshot.peopleInside();
        long incidents = snapshot.openIncidents() == null ? 0L : snapshot.openIncidents();
        kpiStrip.updateValues(pending, today, inside, incidents);
        if (snapshot.visitsToday() == null) {
            kpiStrip.setRawText(1, "—");
        }
        if (snapshot.peopleInside() == null) {
            kpiStrip.setRawText(2, "—");
        }
        if (snapshot.openIncidents() == null) {
            kpiStrip.setRawText(3, "—");
        }
    }

    private void showRequests(List<VwSolicitudesPendientes> requests) {
        allRequests = List.copyOf(requests);
        applyFilters();
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        refreshed.setText("●  Actualizado " + timestamp);
        refreshed.setForeground(DesktopTheme.GREEN);
        refreshButton.setEnabled(true);
        refreshing.set(false);
    }

    private void applyFilters() {
        if (closed) {
            return;
        }
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        String dateQuery = dateFilter.getText().trim();
        LocalDate date = null;
        if (!dateQuery.isBlank()) {
            try {
                date = InputValidator.parseOptionalIsoDate(dateQuery, "fecha", "Fecha de filtro");
                SwingValidationHelper.restoreBorder(dateFilter);
            } catch (ValidationException invalidDate) {
                SwingValidationHelper.highlightInvalidField(dateFilter);
                status.setText(invalidDate.getMessage());
                status.setForeground(DesktopTheme.AMBER);
                return;
            }
        } else {
            SwingValidationHelper.restoreBorder(dateFilter);
        }
        LocalDate finalDate = date;
        List<VwSolicitudesPendientes> filtered = allRequests.stream().filter(request ->
                matches(request.getVisitante(), query) || matches(request.getDocumentoIdentidad(), query)
                        || matches(request.getEmpresaDestino(), query) || matches(request.getAnfitrion(), query))
                .filter(request -> finalDate == null || matchesDate(request.getFechaSolicitud(), finalDate))
                .toList();
        tableModel.setRowCount(0);
        filtered.forEach(request -> tableModel.addRow(new Object[]{
                request.getVisitaId(), request.getVisitante(), request.getDocumentoIdentidad(),
                request.getTipoPersona(), request.getEstado(), request.getEmpresaDestino(),
                request.getAnfitrion(), formatDate(request.getFechaSolicitud())
        }));
        CardLayout layout = (CardLayout) requestCards.getLayout();
        layout.show(requestCards, filtered.isEmpty() ? "empty" : "table");
        status.setText(filtered.size() + " solicitud(es) pendiente(s)"
                + (filtered.size() != allRequests.size() ? " · filtradas de " + allRequests.size() : "")
                + " · actualización automática cada 5 s");
        status.setForeground(DesktopTheme.MUTED);
        updateActionState();
    }

    private boolean matches(String value, String query) {
        return query.isBlank() || (value != null && value.toLowerCase(Locale.ROOT).contains(query));
    }

    private boolean matchesDate(LocalDateTime timestamp, LocalDate date) {
        return timestamp != null && timestamp.toLocalDate().equals(date);
    }

    private String formatDate(LocalDateTime value) {
        return value == null ? "—" : value.format(DISPLAY_DATE);
    }

    private void updateActionState() {
        boolean selected = table.getSelectedRow() >= 0;
        boolean permitted = SessionManager.getInstance().hasPermission("ACCESO_APROBAR");
        approveButton.setEnabled(selected && permitted && !refreshing.get());
        rejectButton.setEnabled(selected && permitted && !refreshing.get());
    }

    private void resolve(boolean approved) {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            status.setText("Seleccione una solicitud.");
            status.setForeground(DesktopTheme.AMBER);
            return;
        }
        int row = table.convertRowIndexToModel(selected);
        Integer visitId = (Integer) tableModel.getValueAt(row, 0);
        if (!approved) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "¿Confirma que desea rechazar la solicitud de "
                            + tableModel.getValueAt(row, 1) + "?",
                    "Confirmar rechazo", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                return;
            }
        }
        String note = JOptionPane.showInputDialog(this, "Observaciones (opcional):");
        if (note == null) {
            return;
        }
        approveButton.setEnabled(false);
        rejectButton.setEnabled(false);
        approveButton.setText(approved ? "Procesando…" : "Aprobar");
        rejectButton.setText(approved ? "Rechazar" : "Procesando…");
        UiTasks.run(this, "No fue posible resolver la solicitud.",
                () -> controller.resolver(visitId, approved, note), response -> {
                    showToast(response.getMensaje(), approved ? DesktopTheme.GREEN : DesktopTheme.AMBER);
                    approveButton.setText("Aprobar");
                    rejectButton.setText("Rechazar");
                    refresh();
                    refreshMetrics();
                }, message -> {
                    showToast(message, DesktopTheme.RED);
                    approveButton.setText("Aprobar");
                    rejectButton.setText("Rechazar");
                    updateActionState();
                });
    }

    private void showToast(String message, Color color) {
        status.setText(message);
        status.setForeground(color);
        ToastNotification.Type toastType = color == DesktopTheme.GREEN
                ? ToastNotification.Type.SUCCESS
                : (color == DesktopTheme.RED ? ToastNotification.Type.ERROR
                : (color == DesktopTheme.AMBER ? ToastNotification.Type.WARNING : ToastNotification.Type.INFO));
        ToastNotification.show(this, message, toastType);
        Timer reset = new Timer(4500, event -> {
            if (!closed) {
                status.setForeground(DesktopTheme.MUTED);
            }
        });
        reset.setRepeats(false);
        reset.start();
    }

    @Override
    public void onEventoAcceso(AccesoEvento event) {
        if (closed) {
            return;
        }
        String type = event.getTipo();
        if (!"SOLICITUD_INGRESO".equals(type) && !"PASE_TEMPORAL".equals(type)
                && !"RESPUESTA_APROBACION".equals(type)) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (!closed) {
                showToast(event.getMensaje(), DesktopTheme.INFO);
                refresh();
                refreshMetrics();
            }
        });
    }

    @Override
    public void close() {
        closed = true;
        onDeactivate();
        searchTimer.stop();
        scheduler.shutdownNow();
        controller.cancelarSuscripcion(this);
    }
}
