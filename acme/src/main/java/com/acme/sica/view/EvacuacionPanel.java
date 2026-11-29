package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.EvacuacionController;
import com.acme.sica.dto.EvacuacionPersonaDto;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Font;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Censo Táctico de Evacuación en Vivo unificado con ModuleHeaderBand,
 * CompactKpiStrip semitransparente y tabla ejecutiva translúcida de alto contraste.
 */
public final class EvacuacionPanel extends DesktopPanel {
    private final EvacuacionController controller;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Total en Complejo", "Aforo nominal activo", VectorIcons.Kind.EVACUATION, DesktopTheme.TEAL),
            new CompactKpiStrip.KpiSpec("Trabajadores", "Personal interno dentro", VectorIcons.Kind.USER_BADGE, DesktopTheme.PRIMARY),
            new CompactKpiStrip.KpiSpec("Invitados / Visitas", "Personal externo dentro", VectorIcons.Kind.PEOPLE, DesktopTheme.SAND_GOLD),
            new CompactKpiStrip.KpiSpec("Con Vehículo", "Placas registradas hoy", VectorIcons.Kind.GATE, DesktopTheme.SKY)
    );
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Visita", "Documento", "Persona", "Tipo", "Empresa destino", "Punto entrada",
                    "Fecha entrada", "Placa"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JTextField filter = new JTextField(25);
    private final JLabel summary = new JLabel(" ");
    private final AtomicBoolean refreshing = new AtomicBoolean();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "sica-evacuation-refresh");
        thread.setDaemon(true);
        return thread;
    });
    private List<EvacuacionPersonaDto> peopleInside = List.of();
    private ScheduledFuture<?> refreshTask;
    private volatile boolean closed;

    public EvacuacionPanel(AppContainer container) {
        controller = new EvacuacionController(container);
        buildUi();
    }

    public EvacuacionPanel(SicaApplicationContext context) {
        this(context.appContainer());
    }

    private void buildUi() {
        JPanel northStack = new JPanel(new BorderLayout(0, 10));
        northStack.setOpaque(false);

        JButton refreshBtn = new JButton("Actualizar censo",
                VectorIcons.of(VectorIcons.Kind.REFRESH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(refreshBtn, DesktopTheme.PRIMARY);
        refreshBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshBtn.addActionListener(e -> refresh(true));

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.EVACUATION,
                DesktopTheme.TEAL,
                "Censo Táctico de Evacuación",
                "Listado nominal en tiempo real de todas las personas actualmente dentro de las instalaciones.",
                refreshBtn
        );
        northStack.add(headerBand, BorderLayout.NORTH);
        northStack.add(kpiStrip, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        DesertCardPanel card = new DesertCardPanel(new BorderLayout(0, 10), 16);
        JPanel filterRow = new JPanel(new BorderLayout(10, 0));
        filterRow.setOpaque(false);

        DesktopTheme.styleInput(filter);
        filter.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        filter.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        filter.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Filtrar censo por nombre, documento, empresa, punto de acceso o placa...");
        filterRow.add(filter, BorderLayout.CENTER);
        card.add(filterRow, BorderLayout.NORTH);

        ModernTableStyler.apply(table, 3);
        table.getColumnModel().getColumn(0).setMaxWidth(72);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        ModernScrollBarUI.apply(scrollPane);
        card.add(scrollPane, BorderLayout.CENTER);

        summary.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        summary.setForeground(DesktopTheme.MUTED);
        summary.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        card.add(summary, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        filter.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                renderFiltered();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                renderFiltered();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                renderFiltered();
            }
        });
    }

    @Override
    void onActivate() {
        refresh(false);
        if (refreshTask == null || refreshTask.isCancelled()) {
            refreshTask = scheduler.scheduleAtFixedRate(
                    () -> SwingUtilities.invokeLater(() -> refresh(false)), 10, 10, TimeUnit.SECONDS);
        }
    }

    @Override
    void onDeactivate() {
        if (refreshTask != null) {
            refreshTask.cancel(false);
            refreshTask = null;
        }
    }

    private void refresh(boolean userTriggered) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> refresh(userTriggered));
            return;
        }
        if (closed || !refreshing.compareAndSet(false, true)) {
            return;
        }
        UiTasks.run(this, "No fue posible obtener el reporte de evacuación.",
                controller::listarDentro, rows -> {
                    peopleInside = rows;
                    updateKpis(rows);
                    renderFiltered();
                    refreshing.set(false);
                    if (userTriggered) {
                        ToastNotification.show(this, "Censo de evacuación actualizado", ToastNotification.Type.INFO);
                    }
                }, message -> {
                    summary.setText(message);
                    summary.setForeground(DesktopTheme.RED);
                    refreshing.set(false);
                });
    }

    private void updateKpis(List<EvacuacionPersonaDto> rows) {
        long workers = 0;
        long visitors = 0;
        long vehicles = 0;
        for (EvacuacionPersonaDto person : rows) {
            String t = person.getTipoPersona() == null ? "" : person.getTipoPersona().toLowerCase(Locale.ROOT);
            if (t.contains("trabajador")) {
                workers++;
            } else {
                visitors++;
            }
            if (person.getVehiculoPlaca() != null && !person.getVehiculoPlaca().isBlank()) {
                vehicles++;
            }
        }
        kpiStrip.updateValues(rows.size(), workers, visitors, vehicles);
    }

    private void renderFiltered() {
        String query = filter.getText().trim().toLowerCase(Locale.ROOT);
        List<EvacuacionPersonaDto> filtered = peopleInside.stream().filter(person ->
                query.isBlank() || contains(person.getPersonaNombre(), query)
                        || contains(person.getDocumentoIdentidad(), query)
                        || contains(person.getEmpresaDestino(), query)
                        || contains(person.getPuntoEntrada(), query)
                        || contains(person.getVehiculoPlaca(), query)
                        || contains(person.getTipoPersona(), query)).toList();
        tableModel.setRowCount(0);
        filtered.forEach(person -> tableModel.addRow(new Object[]{
                person.getVisitaId(), person.getDocumentoIdentidad(), person.getPersonaNombre(),
                person.getTipoPersona(), person.getEmpresaDestino(), person.getPuntoEntrada(),
                person.getFechaEntrada(), person.getVehiculoPlaca()
        }));
        summary.setText(filtered.size() + " persona(s) coinciden · " + peopleInside.size()
                + " actualmente en instalaciones · sincronización automática cada 10 s");
        summary.setForeground(DesktopTheme.MUTED);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    public void close() {
        closed = true;
        onDeactivate();
        scheduler.shutdownNow();
    }
}
