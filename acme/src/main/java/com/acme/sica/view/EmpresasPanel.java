package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.EmpresasController;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Empresa;
import com.acme.sica.security.SessionManager;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Directorio Corporativo de Empresas del Complejo ACME unificado con ModuleHeaderBand,
 * CompactKpiStrip semitransparente, filtro instantáneo y tabla de cristal legible.
 */
public final class EmpresasPanel extends DesktopPanel {
    private final EmpresasController controller;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Total Empresas", "Alojadas en complejo", VectorIcons.Kind.COMPANIES, DesktopTheme.SAND_GOLD),
            new CompactKpiStrip.KpiSpec("Empresas Activas", "Convenio habilitado", VectorIcons.Kind.APPROVALS, DesktopTheme.TEAL),
            new CompactKpiStrip.KpiSpec("Con Contacto", "Responsable registrado", VectorIcons.Kind.PEOPLE, DesktopTheme.SKY),
            new CompactKpiStrip.KpiSpec("Inactivas", "Sin acceso temporal", VectorIcons.Kind.INCIDENTS, DesktopTheme.RED)
    );
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"ID", "Nombre", "NIT", "Ubicación", "Contacto", "Teléfono", "Estado"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(tableModel);
    private final JTextField searchField = new JTextField(22);
    private final JTextField name = new JTextField(18);
    private final JTextField nit = new JTextField(14);
    private final JTextField location = new JTextField(16);
    private final JTextField contact = new JTextField(16);
    private final JTextField phone = new JTextField(12);
    private final JLabel status = new JLabel(" ");
    private Integer selectedId;

    public EmpresasPanel(AppContainer container) {
        controller = new EmpresasController(container);
        buildUi();
    }

    public EmpresasPanel(SicaApplicationContext context) {
        this(context.appContainer());
    }

    private void buildUi() {
        JPanel northStack = new JPanel(new BorderLayout(0, 10));
        northStack.setOpaque(false);

        JButton refreshBtn = new JButton("Actualizar", VectorIcons.of(VectorIcons.Kind.REFRESH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(refreshBtn, DesktopTheme.PRIMARY);
        refreshBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshBtn.addActionListener(e -> reload());

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.COMPANIES,
                DesktopTheme.SAND_GOLD,
                "Empresas del Complejo ACME",
                "Administración corporativa de razones sociales, torres/ubicaciones y contactos autorizados.",
                refreshBtn
        );
        northStack.add(headerBand, BorderLayout.NORTH);
        northStack.add(kpiStrip, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.setOpaque(false);

        DesertCardPanel tableCard = new DesertCardPanel(new BorderLayout(0, 10), 16);
        DesktopTheme.styleInput(searchField);
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Filtrar empresas por razón social, NIT, torre o contacto...");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void apply() {
                String q = searchField.getText().trim();
                sorter.setRowFilter(q.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(q)));
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                apply();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                apply();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                apply();
            }
        });
        tableCard.add(searchField, BorderLayout.NORTH);

        ModernTableStyler.apply(table, 6);
        table.setRowSorter(sorter);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                selectRow();
            }
        });

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        ModernScrollBarUI.apply(scrollPane);
        tableCard.add(scrollPane, BorderLayout.CENTER);
        center.add(tableCard, BorderLayout.CENTER);

        DesertCardPanel form = new DesertCardPanel(new GridBagLayout(), 16, new Insets(11, 14, 9, 14));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 6, 2, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        DesktopTheme.styleInput(name);
        DesktopTheme.styleInput(nit);
        DesktopTheme.styleInput(location);
        DesktopTheme.styleInput(contact);
        DesktopTheme.styleInput(phone);

        field(form, c, 0, "Razón social / Nombre", name);
        field(form, c, 1, "NIT", nit);
        field(form, c, 2, "Ubicación (Torre / Piso)", location);
        field(form, c, 3, "Contacto principal", contact);
        field(form, c, 4, "Teléfono", phone);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        buttons.setOpaque(false);

        JButton save = new JButton("Guardar empresa", VectorIcons.of(VectorIcons.Kind.COMPANIES, 15, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(save, DesktopTheme.PRIMARY);
        save.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        save.setEnabled(SessionManager.getInstance().hasPermission("USUARIOS_CREAR")
                || SessionManager.getInstance().hasPermission("USUARIOS_EDITAR"));
        save.addActionListener(event -> save());

        JButton delete = new JButton("Eliminar");
        DesktopTheme.setButtonColor(delete, DesktopTheme.PANEL_HOVER_SOLID);
        delete.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        delete.setEnabled(SessionManager.getInstance().hasPermission("USUARIOS_ELIMINAR"));
        delete.addActionListener(event -> delete());

        JButton clear = new JButton("Limpiar");
        DesktopTheme.setButtonColor(clear, DesktopTheme.PANEL_HOVER_SOLID);
        clear.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clear.addActionListener(event -> clearForm());

        buttons.add(save);
        buttons.add(delete);
        buttons.add(clear);

        c.gridx = 0;
        c.gridy = 2;
        c.gridwidth = 5;
        form.add(buttons, c);

        c.gridy++;
        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        status.setForeground(DesktopTheme.MUTED);
        form.add(status, c);
        center.add(form, BorderLayout.SOUTH);
        add(center, BorderLayout.CENTER);
    }

    private void field(JPanel panel, GridBagConstraints c, int x, String label, Component component) {
        c.gridx = x;
        c.gridy = 0;
        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(DesktopTheme.MUTED);
        panel.add(lbl, c);
        c.gridy = 1;
        panel.add(component, c);
    }

    private void reload() {
        UiTasks.run(this, "No fue posible consultar empresas.", controller::listar, this::showCompanies,
                this::showError);
    }

    private void showCompanies(List<Empresa> companies) {
        tableModel.setRowCount(0);
        long activeCount = 0;
        long inactiveCount = 0;
        long withContact = 0;
        for (Empresa company : companies) {
            boolean active = Boolean.TRUE.equals(company.getEstaActiva());
            if (active) {
                activeCount++;
            } else {
                inactiveCount++;
            }
            if (company.getContactoPrincipal() != null && !company.getContactoPrincipal().isBlank()) {
                withContact++;
            }
            tableModel.addRow(new Object[]{
                    company.getId(), company.getNombre(), company.getNit(), company.getUbicacion(),
                    company.getContactoPrincipal(), company.getTelefono(),
                    active ? "Activo" : "Inactivo"
            });
        }
        kpiStrip.updateValues(companies.size(), activeCount, withContact, inactiveCount);
        status.setText(companies.size() + " empresa(s) alojadas en el complejo");
        status.setForeground(DesktopTheme.MUTED);
    }

    private void selectRow() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            return;
        }
        int row = table.convertRowIndexToModel(selectedRow);
        selectedId = (Integer) tableModel.getValueAt(row, 0);
        name.setText(value(row, 1));
        nit.setText(value(row, 2));
        location.setText(value(row, 3));
        contact.setText(value(row, 4));
        phone.setText(value(row, 5));
    }

    private String value(int row, int column) {
        Object item = tableModel.getValueAt(row, column);
        return item == null ? "" : item.toString();
    }

    private void save() {
        Map<String, JComponent> fields = formFieldMap();
        SwingValidationHelper.clearHighlights(name, nit, location, contact, phone);
        final Empresa company;
        try {
            String validName = InputValidator.validateNombre(
                    name.getText(), "nombre", "Razón social / Nombre", 2, 100);
            String validNit = InputValidator.validateNit(nit.getText(), "nit");
            String validLocation = location.getText().trim().isEmpty() ? null : location.getText().trim();
            if (validLocation != null && validLocation.length() > 100) {
                throw new ValidationException("ubicacion", "La ubicación no puede superar 100 caracteres.");
            }
            String validContact = InputValidator.validateOptionalContacto(
                    contact.getText(), "contacto", "Contacto principal");
            String validPhone = InputValidator.validateTelefono(phone.getText(), "telefono", false);

            company = Empresa.builder()
                    .id(selectedId)
                    .nombre(validName)
                    .nit(validNit)
                    .ubicacion(validLocation)
                    .contactoPrincipal(validContact)
                    .telefono(validPhone)
                    .estaActiva(true)
                    .build();
        } catch (ValidationException ex) {
            SwingValidationHelper.handleValidationException(this, ex, fields, status);
            return;
        }
        UiTasks.runValidated(this, fields, status, () -> controller.guardar(company), saved -> {
            status.setText("Empresa guardada: " + saved.getNombre());
            status.setForeground(DesktopTheme.GREEN);
            ToastNotification.show(this, "Empresa registrada: " + saved.getNombre(), ToastNotification.Type.SUCCESS);
            reload();
        });
    }

    private Map<String, JComponent> formFieldMap() {
        return Map.of(
                "nombre", name,
                "nit", nit,
                "ubicacion", location,
                "contacto", contact,
                "telefono", phone
        );
    }

    private void delete() {
        if (selectedId == null) {
            SwingValidationHelper.showWarningDialog(this,
                    "Seleccione primero una empresa de la tabla para eliminar.",
                    "Validación de datos · SICA");
            showError("Seleccione una empresa.");
            return;
        }
        UiTasks.runValidated(this, formFieldMap(), status,
                () -> {
                    controller.eliminar(selectedId);
                    return null;
                }, result -> {
                    ToastNotification.show(this, "Empresa eliminada", ToastNotification.Type.WARNING);
                    clearForm();
                    reload();
                });
    }

    private void clearForm() {
        selectedId = null;
        SwingValidationHelper.clearHighlights(name, nit, location, contact, phone);
        table.clearSelection();
        name.setText("");
        nit.setText("");
        location.setText("");
        contact.setText("");
        phone.setText("");
    }

    private void showError(String message) {
        status.setText(message);
        status.setForeground(DesktopTheme.RED);
    }

    @Override
    void onActivate() {
        reload();
    }
}
