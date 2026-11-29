package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.PersonasController;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.security.SessionManager;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Locale;

/**
 * Directorio de Personas (Trabajadores e Invitados) unificado con ModuleHeaderBand,
 * CompactKpiStrip semitransparente y tabla ejecutiva translúcida de alta legibilidad.
 */
public final class PersonasPanel extends DesktopPanel {
    private final PersonasController controller;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Total Registrados", "Directorio general", VectorIcons.Kind.PEOPLE, DesktopTheme.SKY),
            new CompactKpiStrip.KpiSpec("Trabajadores", "Personal corporativo", VectorIcons.Kind.USER_BADGE, DesktopTheme.PRIMARY),
            new CompactKpiStrip.KpiSpec("Invitados / Externos", "Visitantes y contratistas", VectorIcons.Kind.GATE, DesktopTheme.SAND_GOLD),
            new CompactKpiStrip.KpiSpec("Acceso Habilitado", "Estado activo verificado", VectorIcons.Kind.APPROVALS, DesktopTheme.TEAL)
    );
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"ID", "Nombre", "Documento", "Tipo", "Empresa ID", "Empresa",
                    "Estado", "Teléfono", "URL foto"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JTextField filter = new JTextField(22);
    private final JTextField name = new JTextField(18);
    private final JTextField document = new JTextField(14);
    private final JComboBox<String> type = new JComboBox<>(new String[]{"Invitado", "Trabajador"});
    private final JTextField company = new JTextField(8);
    private final JTextField phone = new JTextField(12);
    private final JTextField photoUrl = new JTextField(20);
    private final JLabel status = new JLabel(" ");
    private PersonaDto selected;

    public PersonasPanel(SicaApplicationContext context) {
        controller = new PersonasController(context);
        buildUi();
    }

    private void buildUi() {
        JPanel northStack = new JPanel(new BorderLayout(0, 10));
        northStack.setOpaque(false);

        JButton refreshBtn = new JButton("Actualizar", VectorIcons.of(VectorIcons.Kind.REFRESH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(refreshBtn, DesktopTheme.PRIMARY);
        refreshBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshBtn.addActionListener(e -> reload());

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.PEOPLE,
                DesktopTheme.SKY,
                "Directorio Corporativo de Personas",
                "Gestión centralizada de trabajadores, contratistas e invitados con estado de autorización.",
                refreshBtn
        );
        northStack.add(headerBand, BorderLayout.NORTH);
        northStack.add(kpiStrip, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.setOpaque(false);

        DesertCardPanel tableCard = new DesertCardPanel(new BorderLayout(0, 10), 16);
        JPanel searchRow = new JPanel(new BorderLayout(8, 0));
        searchRow.setOpaque(false);

        DesktopTheme.styleInput(filter);
        filter.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        filter.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        filter.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Buscar persona por nombre o documento de identidad...");
        filter.addActionListener(e -> reload());
        searchRow.add(filter, BorderLayout.CENTER);

        JButton search = new JButton("Buscar", VectorIcons.of(VectorIcons.Kind.SEARCH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(search, DesktopTheme.PANEL_HOVER_SOLID);
        search.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        search.addActionListener(event -> reload());
        searchRow.add(search, BorderLayout.EAST);
        tableCard.add(searchRow, BorderLayout.NORTH);

        ModernTableStyler.apply(table, 3, 6);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(4).setMaxWidth(95);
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
        center.add(buildForm(), BorderLayout.SOUTH);
        add(center, BorderLayout.CENTER);
    }

    private DesertCardPanel buildForm() {
        DesertCardPanel form = new DesertCardPanel(new GridBagLayout(), 16, new Insets(11, 14, 9, 14));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 6, 2, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        DesktopTheme.styleInput(name);
        DesktopTheme.styleInput(document);
        DesktopTheme.styleInput(company);
        DesktopTheme.styleInput(phone);
        DesktopTheme.styleInput(photoUrl);

        addField(form, c, 0, 0, "Nombre completo", name);
        addField(form, c, 1, 0, "Documento de identidad", document);
        addField(form, c, 2, 0, "Tipo de persona", type);
        addField(form, c, 0, 2, "ID empresa (opcional)", company);
        addField(form, c, 1, 2, "Teléfono", phone);
        addField(form, c, 2, 2, "URL fotografía", photoUrl);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actions.setOpaque(false);

        JButton save = new JButton("Guardar persona", VectorIcons.of(VectorIcons.Kind.APPROVALS, 15, DesktopTheme.TEXT));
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

        JButton clear = new JButton("Limpiar formulario");
        DesktopTheme.setButtonColor(clear, DesktopTheme.PANEL_HOVER_SOLID);
        clear.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        clear.addActionListener(event -> clearForm());

        actions.add(save);
        actions.add(delete);
        actions.add(clear);

        c.gridx = 0;
        c.gridy = 4;
        c.gridwidth = 3;
        form.add(actions, c);

        c.gridy++;
        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        status.setForeground(DesktopTheme.MUTED);
        form.add(status, c);
        return form;
    }

    private void addField(JPanel panel, GridBagConstraints c, int x, int y, String label, Component input) {
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = 1;
        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(DesktopTheme.MUTED);
        panel.add(lbl, c);
        c.gridy++;
        panel.add(input, c);
    }

    private void reload() {
        UiTasks.run(this, "No fue posible consultar personas.", () -> controller.buscar(filter.getText().trim()),
                this::showPeople, this::showError);
    }

    private void showPeople(List<PersonaDto> people) {
        tableModel.setRowCount(0);
        long workers = 0;
        long guests = 0;
        long activeCount = 0;
        for (PersonaDto person : people) {
            tableModel.addRow(new Object[]{
                    person.getId(), person.getNombre(), person.getDocumentoIdentidad(),
                    person.getTipoPersona(), person.getEmpresaId(), person.getEmpresaNombre(),
                    person.getEstadoAccesoNombre(), person.getTelefono(), person.getUrlFoto()
            });
            String t = person.getTipoPersona() == null ? "" : person.getTipoPersona().toLowerCase(Locale.ROOT);
            if (t.contains("trabajador")) {
                workers++;
            } else {
                guests++;
            }
            String st = person.getEstadoAccesoNombre() == null ? "" : person.getEstadoAccesoNombre().toLowerCase(Locale.ROOT);
            if (st.contains("activo") || st.contains("autoriz")) {
                activeCount++;
            }
        }
        kpiStrip.updateValues(people.size(), workers, guests, activeCount);
        status.setText(people.size() + " persona(s) registradas");
        status.setForeground(DesktopTheme.MUTED);
    }

    private void selectRow() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            return;
        }
        int row = table.convertRowIndexToModel(selectedRow);
        Object companyValue = tableModel.getValueAt(row, 4);
        selected = PersonaDto.builder()
                .id((Integer) tableModel.getValueAt(row, 0))
                .nombre(stringValue(row, 1))
                .documentoIdentidad(stringValue(row, 2))
                .tipoPersona(stringValue(row, 3))
                .empresaId(companyValue instanceof Integer id ? id : null)
                .empresaNombre(stringValue(row, 5))
                .estadoAccesoNombre(stringValue(row, 6))
                .telefono(stringValue(row, 7))
                .urlFoto(stringValue(row, 8))
                .build();
        name.setText(selected.getNombre());
        document.setText(selected.getDocumentoIdentidad());
        type.setSelectedItem(selected.getTipoPersona());
        company.setText(selected.getEmpresaId() == null ? "" : selected.getEmpresaId().toString());
        phone.setText(selected.getTelefono() == null ? "" : selected.getTelefono());
        photoUrl.setText(selected.getUrlFoto() == null ? "" : selected.getUrlFoto());
    }

    private String stringValue(int row, int column) {
        Object value = tableModel.getValueAt(row, column);
        return value == null ? "" : value.toString();
    }

    private void save() {
        Integer companyId = parseCompany();
        if (companyId != null && companyId == Integer.MIN_VALUE) {
            return;
        }
        PersonaDto person = PersonaDto.builder()
                .id(selected == null ? null : selected.getId())
                .nombre(name.getText().trim())
                .documentoIdentidad(document.getText().trim())
                .tipoPersona((String) type.getSelectedItem())
                .empresaId(companyId)
                .telefono(phone.getText().trim())
                .urlFoto(photoUrl.getText().trim())
                .build();
        UiTasks.run(this, "No fue posible guardar a la persona.", () -> controller.guardar(person), saved -> {
            selected = saved;
            status.setText("Persona guardada: " + saved.getNombre());
            status.setForeground(DesktopTheme.GREEN);
            ToastNotification.show(this, "Ficha guardada: " + saved.getNombre(), ToastNotification.Type.SUCCESS);
            reload();
        }, this::showError);
    }

    private Integer parseCompany() {
        if (company.getText().isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(company.getText().trim());
        } catch (NumberFormatException failure) {
            showError("El ID de empresa debe ser numérico.");
            return Integer.MIN_VALUE;
        }
    }

    private void delete() {
        if (selected == null) {
            showError("Seleccione una persona para eliminar.");
            return;
        }
        UiTasks.run(this, "No fue posible eliminar a la persona.",
                () -> {
                    controller.eliminar(selected.getId());
                    return null;
                }, result -> {
                    ToastNotification.show(this, "Persona eliminada del directorio", ToastNotification.Type.WARNING);
                    clearForm();
                    reload();
                }, this::showError);
    }

    private void clearForm() {
        selected = null;
        name.setText("");
        document.setText("");
        type.setSelectedIndex(0);
        company.setText("");
        phone.setText("");
        photoUrl.setText("");
        table.clearSelection();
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
