package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.IncidentesController;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.IncidenteDto;
import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.security.SessionManager;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.acme.sica.view.components.ProportionalSummaryBar;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Módulo de Incidentes de Seguridad unificado con ModuleHeaderBand, CompactKpiStrip,
 * barra gráfica proporcional por severidad y tabla ejecutiva translúcida.
 */
public final class IncidentesPanel extends DesktopPanel {
    private final IncidentesController controller;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Total Incidentes", "Historial registrado", VectorIcons.Kind.INCIDENTS, DesktopTheme.PRIMARY),
            new CompactKpiStrip.KpiSpec("Abiertos / En Curso", "Requieren seguimiento", VectorIcons.Kind.AUDIT, DesktopTheme.SAND_GOLD),
            new CompactKpiStrip.KpiSpec("Críticos y Altos", "Prioridad inmediata", VectorIcons.Kind.INCIDENTS, DesktopTheme.RED),
            new CompactKpiStrip.KpiSpec("Casos Cerrados", "Resueltos y auditados", VectorIcons.Kind.APPROVALS, DesktopTheme.TEAL)
    );
    private final ProportionalSummaryBar summaryBar =
            new ProportionalSummaryBar("Proporción de Incidentes por Severidad");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"ID", "Visita", "Fecha", "Severidad", "Estado", "Reportado por", "Descripción", "Acciones"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JTextField visitId = new JTextField(8);
    private final JTextField pointId = new JTextField(8);
    private final JComboBox<String> severity = new JComboBox<>(new String[]{"Baja", "Media", "Alta", "Critica"});
    private final JComboBox<String> state = new JComboBox<>(new String[]{"Abierto", "En Investigacion", "Cerrado"});
    private final JTextArea description = new JTextArea(2, 26);
    private final JTextArea actionsTaken = new JTextArea(2, 26);
    private final JLabel status = new JLabel(" ");
    private Integer selectedId;

    public IncidentesPanel(SicaApplicationContext context) {
        this(context.appContainer());
    }

    public IncidentesPanel(AppContainer container) {
        controller = new IncidentesController(container);
        buildUi();
        if (SessionManager.getInstance().hasPermission("INCIDENTES_VER")) {
            reload();
        } else {
            showStatus("Puede registrar incidentes; el historial requiere INCIDENTES_VER.", DesktopTheme.MUTED);
        }
    }

    private void buildUi() {
        JPanel northBlock = new JPanel();
        northBlock.setOpaque(false);
        northBlock.setLayout(new BoxLayout(northBlock, BoxLayout.Y_AXIS));

        JButton refreshHeaderBtn = new JButton("Actualizar lista",
                VectorIcons.of(VectorIcons.Kind.REFRESH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(refreshHeaderBtn, DesktopTheme.PRIMARY);
        refreshHeaderBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshHeaderBtn.addActionListener(event -> reload());

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.INCIDENTS,
                DesktopTheme.RED,
                "Incidentes de Seguridad",
                "Registro táctico de novedades, clasificación de severidad y trazabilidad de acciones tomadas.",
                refreshHeaderBtn
        );

        northBlock.add(headerBand);
        northBlock.add(Box.createVerticalStrut(9));
        northBlock.add(kpiStrip);
        northBlock.add(Box.createVerticalStrut(9));
        northBlock.add(summaryBar);
        northBlock.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        add(northBlock, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(12, 10));
        center.setOpaque(false);

        // Tabla ejecutiva dentro de DesertCardPanel translúcido
        DesertCardPanel tableCard = new DesertCardPanel(new BorderLayout(), 16, new Insets(10, 12, 10, 12));
        ModernTableStyler.apply(table, 3, 4);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(1).setMaxWidth(75);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                selectRow();
            }
        });
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createEmptyBorder());
        ModernScrollBarUI.apply(tableScroll);
        tableCard.add(tableScroll, BorderLayout.CENTER);
        center.add(tableCard, BorderLayout.CENTER);

        // Formulario inferior en DesertCardPanel translúcido
        DesertCardPanel formCard = new DesertCardPanel(new GridBagLayout(), 16, new Insets(10, 14, 9, 14));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 5, 2, 5);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        DesktopTheme.styleInput(visitId);
        DesktopTheme.styleInput(pointId);
        DesktopTheme.styleInput(description);
        DesktopTheme.styleInput(actionsTaken);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        actionsTaken.setLineWrap(true);
        actionsTaken.setWrapStyleWord(true);

        JScrollPane descScroll = new JScrollPane(description);
        descScroll.setBorder(BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true));
        ModernScrollBarUI.apply(descScroll);

        JScrollPane actScroll = new JScrollPane(actionsTaken);
        actScroll.setBorder(BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true));
        ModernScrollBarUI.apply(actScroll);

        addField(formCard, c, 0, 0, "ID visita", visitId);
        addField(formCard, c, 1, 0, "ID punto de acceso", pointId);
        addField(formCard, c, 2, 0, "Severidad", severity);
        addField(formCard, c, 0, 2, "Estado", state);
        addField(formCard, c, 1, 2, "Descripción del incidente", descScroll);
        addField(formCard, c, 2, 2, "Acciones tomadas", actScroll);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        buttons.setOpaque(false);

        JButton register = new JButton("Registrar incidente",
                VectorIcons.of(VectorIcons.Kind.INCIDENTS, 15, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(register, DesktopTheme.PRIMARY);
        register.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        register.setEnabled(SessionManager.getInstance().hasPermission("INCIDENTES_REGISTRAR"));
        register.addActionListener(event -> register());

        JButton update = new JButton("Actualizar estado",
                VectorIcons.of(VectorIcons.Kind.EDIT, 15, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(update, DesktopTheme.PANEL_HOVER_SOLID);
        update.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        update.setEnabled(SessionManager.getInstance().hasPermission("INCIDENTES_GESTIONAR"));
        update.addActionListener(event -> update());

        buttons.add(register);
        buttons.add(update);

        c.gridx = 0;
        c.gridy = 4;
        c.gridwidth = 3;
        formCard.add(buttons, c);

        c.gridy++;
        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        status.setForeground(DesktopTheme.MUTED);
        formCard.add(status, c);

        center.add(formCard, BorderLayout.SOUTH);
        add(center, BorderLayout.CENTER);
    }

    private void addField(JPanel panel, GridBagConstraints c, int x, int y, String label, Component component) {
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = 1;
        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(DesktopTheme.MUTED);
        panel.add(lbl, c);
        c.gridy++;
        panel.add(component, c);
    }

    @Override
    void onActivate() {
        if (SessionManager.getInstance().hasPermission("INCIDENTES_VER")) {
            reload();
        }
    }

    private void reload() {
        if (!SessionManager.getInstance().hasPermission("INCIDENTES_VER")) {
            showStatus("No tiene permiso para consultar el historial.", DesktopTheme.AMBER);
            return;
        }
        UiTasks.run(this, "No fue posible consultar incidentes.", controller::listar, incidents -> {
            tableModel.setRowCount(0);
            int crit = 0;
            int alta = 0;
            int media = 0;
            int baja = 0;
            long activeCases = 0;
            long closedCases = 0;
            for (IncidenteDto incident : incidents) {
                tableModel.addRow(new Object[]{
                        incident.getId(), incident.getVisitaId(), incident.getFecha(),
                        incident.getSeveridad(), incident.getEstado(),
                        incident.getReportadoPorNombre(), incident.getDescripcion(), incident.getAccionesTomadas()
                });
                String sev = (incident.getSeveridad() == null ? "" : incident.getSeveridad()).toLowerCase(Locale.ROOT);
                if (sev.contains("crit")) {
                    crit++;
                } else if (sev.contains("alta")) {
                    alta++;
                } else if (sev.contains("media")) {
                    media++;
                } else {
                    baja++;
                }

                String est = (incident.getEstado() == null ? "" : incident.getEstado()).toLowerCase(Locale.ROOT);
                if (est.contains("cerrad")) {
                    closedCases++;
                } else {
                    activeCases++;
                }
            }
            kpiStrip.updateValues(incidents.size(), activeCases, (long) crit + alta, closedCases);
            summaryBar.setSegments(List.of(
                    new ProportionalSummaryBar.Segment("Crítica", crit, DesktopTheme.RED),
                    new ProportionalSummaryBar.Segment("Alta", alta, DesktopTheme.PRIMARY),
                    new ProportionalSummaryBar.Segment("Media", media, DesktopTheme.SAND_GOLD),
                    new ProportionalSummaryBar.Segment("Baja", baja, DesktopTheme.TEAL)
            ));
            showStatus(incidents.size() + " incidente(s) cargados", DesktopTheme.MUTED);
        }, message -> showStatus(message, DesktopTheme.RED));
    }

    private void selectRow() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            return;
        }
        int row = table.convertRowIndexToModel(selectedRow);
        selectedId = (Integer) tableModel.getValueAt(row, 0);
        visitId.setText(String.valueOf(tableModel.getValueAt(row, 1)));
        severity.setSelectedItem(tableModel.getValueAt(row, 3));
        state.setSelectedItem(tableModel.getValueAt(row, 4));
        description.setText(String.valueOf(tableModel.getValueAt(row, 6)));
        Object actions = tableModel.getValueAt(row, 7);
        actionsTaken.setText(actions == null ? "" : actions.toString());
    }

    private void register() {
        Map<String, JComponent> fields = formFieldMap();
        SwingValidationHelper.clearHighlights(visitId, pointId, severity, state, description, actionsTaken);
        final IncidenteDto dto;
        try {
            Integer visit = InputValidator.parseRequiredPositiveId(
                    visitId.getText(), "visitaId", "ID de visita");
            Integer point = InputValidator.parseOptionalPositiveId(
                    pointId.getText(), "puntoAccesoId", "ID de punto de acceso");
            String validSev = InputValidator.validateSeveridad((String) severity.getSelectedItem(), "severidad");
            String desc = description.getText().trim();
            if (desc.isEmpty()) {
                throw new ValidationException("descripcion", "La descripción del incidente es obligatoria.");
            }
            if (desc.length() < 5 || desc.length() > 1000) {
                throw new ValidationException("descripcion",
                        "La descripción del incidente debe tener entre 5 y 1000 caracteres.");
            }
            String act = actionsTaken.getText().trim();
            if (act.length() > 1000) {
                throw new ValidationException("accionesTomadas",
                        "Las acciones tomadas no pueden exceder 1000 caracteres.");
            }
            dto = IncidenteDto.builder()
                    .visitaId(visit)
                    .puntoAccesoId(point)
                    .severidad(validSev)
                    .descripcion(desc)
                    .accionesTomadas(act.isEmpty() ? null : act)
                    .build();
        } catch (ValidationException ex) {
            SwingValidationHelper.handleValidationException(this, ex, fields, status);
            return;
        }
        UiTasks.runValidated(this, fields, status, () -> controller.registrar(dto), saved -> {
            showStatus("Incidente #" + saved.getId() + " registrado.", DesktopTheme.GREEN);
            ToastNotification.show(this, "Incidente #" + saved.getId() + " registrado", ToastNotification.Type.SUCCESS);
            reload();
        });
    }

    private void update() {
        Map<String, JComponent> fields = formFieldMap();
        SwingValidationHelper.clearHighlights(visitId, pointId, severity, state, description, actionsTaken);
        if (selectedId == null) {
            showStatus("Seleccione un incidente para actualizar.", DesktopTheme.AMBER);
            SwingValidationHelper.showWarningDialog(this,
                    "Seleccione primero un incidente de la tabla para actualizar su estado.",
                    "Validación de datos · SICA");
            return;
        }
        final String validState;
        final String cleanActions;
        try {
            validState = InputValidator.validateEstadoIncidente((String) state.getSelectedItem(), "estado");
            cleanActions = actionsTaken.getText().trim();
            if (cleanActions.length() > 1000) {
                throw new ValidationException("accionesTomadas",
                        "Las acciones tomadas no pueden exceder 1000 caracteres.");
            }
        } catch (ValidationException ex) {
            SwingValidationHelper.handleValidationException(this, ex, fields, status);
            return;
        }
        UiTasks.runValidated(this, fields, status,
                () -> controller.actualizarEstado(selectedId, validState, cleanActions), saved -> {
                    showStatus("Estado actualizado para el incidente #" + saved.getId(), DesktopTheme.GREEN);
                    ToastNotification.show(this, "Incidente #" + saved.getId() + " actualizado", ToastNotification.Type.INFO);
                    reload();
                });
    }

    private Map<String, JComponent> formFieldMap() {
        return Map.of(
                "visitaId", visitId,
                "puntoAccesoId", pointId,
                "severidad", severity,
                "estado", state,
                "descripcion", description,
                "accionesTomadas", actionsTaken
        );
    }

    private void showStatus(String message, Color color) {
        status.setText(message);
        status.setForeground(color);
    }
}
