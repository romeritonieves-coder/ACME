package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.PersonasController;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.security.SessionManager;
import com.acme.sica.view.components.CircularAvatarView;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Directorio Corporativo de Personas y Perfiles de Empleados:
 * - Tabla ejecutiva con miniatura circular (Ellipse2D + interpolación bicúbica + borde #30363D)
 * - Tarjeta lateral de detalle de perfil (foto circular, metadatos, estado y descripción completa)
 * - Formulario validado con selector de avatares corporativos, carga de foto local y descripción editable.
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
            new Object[]{"Foto", "ID", "Nombre", "Documento", "Tipo", "Empresa", "Estado", "Teléfono"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return columnIndex == 0 ? Icon.class : Object.class;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JTextField filter = new JTextField(22);

    // Tarjeta lateral de detalle del perfil seleccionado
    private final CircularAvatarView detailAvatar = new CircularAvatarView(92);
    private final JLabel detailName = new JLabel("Seleccione un perfil");
    private final JLabel detailMeta = new JLabel("Documento · Tipo · Empresa");
    private final JLabel detailBadge = new JLabel("Directorio SICA");
    private final JLabel detailContact = new JLabel("Teléfono: —  |  RFID: —");
    private final JTextArea detailDescription = new JTextArea(5, 22);

    // Formulario de creación / edición
    private final JTextField name = new JTextField(18);
    private final JTextField document = new JTextField(14);
    private final JComboBox<String> type = new JComboBox<>(new String[]{"Trabajador", "Invitado"});
    private final JTextField company = new JTextField(8);
    private final JTextField phone = new JTextField(12);
    private final JTextField photoUrl = new JTextField(18);
    private final JComboBox<AvatarPreset> avatarCombo = new JComboBox<>();
    private final JTextArea descriptionArea = new JTextArea(2, 28);
    private final JLabel status = new JLabel(" ");

    private List<PersonaDto> cachedPeople = new ArrayList<>();
    private PersonaDto selected;
    private boolean syncingAvatarCombo;

    public PersonasPanel(AppContainer container) {
        controller = new PersonasController(container);
        buildUi();
    }

    public PersonasPanel(SicaApplicationContext context) {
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
                VectorIcons.Kind.PEOPLE,
                DesktopTheme.SKY,
                "Directorio y Perfiles de Personal",
                "Gestión integral de empleados, contratistas e invitados con fotografía circular y perfil profesional.",
                refreshBtn
        );
        northStack.add(headerBand, BorderLayout.NORTH);
        northStack.add(kpiStrip, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(12, 10));
        center.setOpaque(false);

        // Bloque superior dividido: Tabla con miniaturas (CENTER) + Tarjeta de Perfil (EAST)
        JPanel upperSplit = new JPanel(new BorderLayout(12, 0));
        upperSplit.setOpaque(false);

        DesertCardPanel tableCard = new DesertCardPanel(new BorderLayout(0, 10), 16);
        JPanel searchRow = new JPanel(new BorderLayout(8, 0));
        searchRow.setOpaque(false);

        DesktopTheme.styleInput(filter);
        filter.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        filter.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        filter.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Buscar empleado o visitante por nombre o documento de identidad...");
        filter.addActionListener(e -> reload());
        searchRow.add(filter, BorderLayout.CENTER);

        JButton search = new JButton("Buscar", VectorIcons.of(VectorIcons.Kind.SEARCH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(search, DesktopTheme.PANEL_HOVER_SOLID);
        search.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        search.addActionListener(event -> reload());
        searchRow.add(search, BorderLayout.EAST);
        tableCard.add(searchRow, BorderLayout.NORTH);

        ModernTableStyler.apply(table, 4, 6);
        table.setRowHeight(44);
        table.getColumnModel().getColumn(0).setCellRenderer(ModernTableStyler.avatarColumnRenderer());
        table.getColumnModel().getColumn(0).setMinWidth(54);
        table.getColumnModel().getColumn(0).setMaxWidth(60);
        table.getColumnModel().getColumn(1).setMaxWidth(56);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                selectRow();
            }
        });

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        ModernScrollBarUI.apply(scrollPane);
        tableCard.add(scrollPane, BorderLayout.CENTER);

        upperSplit.add(tableCard, BorderLayout.CENTER);
        upperSplit.add(buildProfileDetailCard(), BorderLayout.EAST);

        center.add(upperSplit, BorderLayout.CENTER);
        center.add(buildForm(), BorderLayout.SOUTH);
        add(center, BorderLayout.CENTER);
    }

    private DesertCardPanel buildProfileDetailCard() {
        DesertCardPanel card = new DesertCardPanel(new BorderLayout(0, 10), 16, new Insets(14, 16, 14, 16));
        card.setPreferredSize(new Dimension(320, 0));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        detailAvatar.setAlignmentX(Component.CENTER_ALIGNMENT);
        detailAvatar.setProfile(CircularAvatarView.BUILTIN_AVATARS[0], "ACME SICA");

        detailName.setFont(new Font("Segoe UI", Font.BOLD, 14));
        detailName.setForeground(DesktopTheme.TEXT);
        detailName.setHorizontalAlignment(SwingConstants.CENTER);
        detailName.setAlignmentX(Component.CENTER_ALIGNMENT);

        detailMeta.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        detailMeta.setForeground(DesktopTheme.SKY);
        detailMeta.setHorizontalAlignment(SwingConstants.CENTER);
        detailMeta.setAlignmentX(Component.CENTER_ALIGNMENT);

        detailBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        detailBadge.setForeground(DesktopTheme.TEAL);
        detailBadge.setHorizontalAlignment(SwingConstants.CENTER);
        detailBadge.setAlignmentX(Component.CENTER_ALIGNMENT);

        detailContact.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        detailContact.setForeground(DesktopTheme.MUTED);
        detailContact.setHorizontalAlignment(SwingConstants.CENTER);
        detailContact.setAlignmentX(Component.CENTER_ALIGNMENT);

        top.add(detailAvatar);
        top.add(Box.createVerticalStrut(8));
        top.add(detailName);
        top.add(Box.createVerticalStrut(3));
        top.add(detailMeta);
        top.add(Box.createVerticalStrut(3));
        top.add(detailBadge);
        top.add(Box.createVerticalStrut(4));
        top.add(detailContact);
        card.add(top, BorderLayout.NORTH);

        JPanel descWrap = new JPanel(new BorderLayout(0, 4));
        descWrap.setOpaque(false);
        JLabel descTitle = new JLabel("PERFIL Y DESCRIPCIÓN PROFESIONAL");
        descTitle.setFont(new Font("Segoe UI", Font.BOLD, 10));
        descTitle.setForeground(DesktopTheme.SAND_GOLD);
        descWrap.add(descTitle, BorderLayout.NORTH);

        detailDescription.setEditable(false);
        detailDescription.setLineWrap(true);
        detailDescription.setWrapStyleWord(true);
        detailDescription.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        detailDescription.setBackground(DesktopTheme.INPUT_BG);
        detailDescription.setForeground(DesktopTheme.TEXT);
        detailDescription.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        detailDescription.setText("Seleccione una persona en la tabla para visualizar su fotografía circular, cargo, empresa y descripción profesional.");

        JScrollPane descScroll = new JScrollPane(detailDescription);
        descScroll.setBorder(BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true));
        ModernScrollBarUI.apply(descScroll);
        descWrap.add(descScroll, BorderLayout.CENTER);

        card.add(descWrap, BorderLayout.CENTER);
        return card;
    }

    private DesertCardPanel buildForm() {
        DesertCardPanel form = new DesertCardPanel(new GridBagLayout(), 16, new Insets(10, 14, 8, 14));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 6, 2, 6);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        DesktopTheme.styleInput(name);
        DesktopTheme.styleInput(document);
        DesktopTheme.styleInput(company);
        DesktopTheme.styleInput(phone);
        DesktopTheme.styleInput(photoUrl);
        DesktopTheme.styleInput(descriptionArea);

        populateAvatarPresets();
        avatarCombo.addActionListener(e -> {
            if (syncingAvatarCombo) {
                return;
            }
            AvatarPreset preset = (AvatarPreset) avatarCombo.getSelectedItem();
            if (preset != null && preset.path() != null) {
                photoUrl.setText(preset.path());
                detailAvatar.setProfile(preset.path(), name.getText().isBlank() ? "ACME" : name.getText());
            }
        });

        JPanel photoPickerRow = new JPanel(new BorderLayout(6, 0));
        photoPickerRow.setOpaque(false);
        photoUrl.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "/img/avatars/... o ruta/URL");
        photoPickerRow.add(photoUrl, BorderLayout.CENTER);

        JPanel photoButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        photoButtons.setOpaque(false);
        photoButtons.add(avatarCombo);

        JButton browseBtn = new JButton("Cargar foto…");
        DesktopTheme.setButtonColor(browseBtn, DesktopTheme.PANEL_HOVER_SOLID);
        browseBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        browseBtn.addActionListener(e -> chooseLocalPhoto());
        photoButtons.add(browseBtn);
        photoPickerRow.add(photoButtons, BorderLayout.EAST);

        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        JScrollPane editDescScroll = new JScrollPane(descriptionArea);
        editDescScroll.setBorder(BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true));
        editDescScroll.setPreferredSize(new Dimension(240, 44));
        ModernScrollBarUI.apply(editDescScroll);

        addField(form, c, 0, 0, "Nombre completo y cargo", name);
        addField(form, c, 1, 0, "Documento de identidad", document);
        addField(form, c, 2, 0, "Tipo de persona", type);
        addField(form, c, 0, 2, "ID empresa (opcional)", company);
        addField(form, c, 1, 2, "Teléfono", phone);
        addField(form, c, 2, 2, "Fotografía / Avatar corporativo", photoPickerRow);

        c.gridx = 0;
        c.gridy = 4;
        c.gridwidth = 3;
        JLabel descLbl = new JLabel("Descripción profesional / Rol operativo");
        descLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        descLbl.setForeground(DesktopTheme.MUTED);
        form.add(descLbl, c);

        c.gridy = 5;
        form.add(editDescScroll, c);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actions.setOpaque(false);

        JButton save = new JButton("Guardar perfil", VectorIcons.of(VectorIcons.Kind.APPROVALS, 15, DesktopTheme.TEXT));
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
        c.gridy = 6;
        c.gridwidth = 3;
        form.add(actions, c);

        c.gridy = 7;
        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        status.setForeground(DesktopTheme.MUTED);
        form.add(status, c);
        return form;
    }

    private void populateAvatarPresets() {
        avatarCombo.addItem(new AvatarPreset(null, "Avatares…"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-ejecutivo.png", "Ejecutivo"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-sistemas-f.png", "Sistemas F"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-sistemas-m.png", "Sistemas M"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-seguridad-m.png", "Seguridad M"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-seguridad-f.png", "Seguridad F"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-operaciones-m.png", "Operaciones M"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-operaciones-f.png", "Operaciones F"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-logistica-m.png", "Logística M"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-logistica-f.png", "Logística F"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-mantenimiento-m.png", "Mantenimiento"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-administracion-f.png", "Administración"));
        avatarCombo.addItem(new AvatarPreset("/img/avatars/avatar-investigacion.png", "I+D / Datos"));
    }

    private void chooseLocalPhoto() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Seleccionar fotografía de perfil");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Imágenes (PNG, JPG, JPEG, GIF, BMP)", "png", "jpg", "jpeg", "gif", "bmp"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File chosen = chooser.getSelectedFile();
        if (chosen == null || !chosen.isFile()) {
            return;
        }
        try {
            Path userAvatarDir = Path.of(System.getProperty("user.home"), ".acme-sica", "avatars");
            Files.createDirectories(userAvatarDir);
            String cleanFileName = System.currentTimeMillis() + "-" + chosen.getName().replaceAll("[^A-Za-z0-9._-]", "_");
            Path copied = userAvatarDir.resolve(cleanFileName);
            Files.copy(chosen.toPath(), copied, StandardCopyOption.REPLACE_EXISTING);
            String ref = copied.toAbsolutePath().toString();
            photoUrl.setText(ref);
            detailAvatar.setProfile(ref, name.getText().isBlank() ? chosen.getName() : name.getText());
            status.setText("Fotografía cargada: " + chosen.getName());
            status.setForeground(DesktopTheme.TEAL);
        } catch (Exception ex) {
            String fallbackPath = chosen.getAbsolutePath();
            photoUrl.setText(fallbackPath);
            detailAvatar.setProfile(fallbackPath, name.getText());
        }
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
        UiTasks.runValidated(this, Map.of("busqueda", filter), status,
                () -> controller.buscar(filter.getText().trim()), this::showPeople);
    }

    private void showPeople(List<PersonaDto> people) {
        this.cachedPeople = new ArrayList<>(people);
        tableModel.setRowCount(0);
        long workers = 0;
        long guests = 0;
        long activeCount = 0;
        for (PersonaDto person : people) {
            Icon thumb = CircularAvatarView.createThumbnailIcon(person.getUrlFoto(), person.getNombre(), 32);
            tableModel.addRow(new Object[]{
                    thumb,
                    person.getId(),
                    person.getNombre(),
                    person.getDocumentoIdentidad(),
                    person.getTipoPersona(),
                    person.getEmpresaNombre(),
                    person.getEstadoAccesoNombre(),
                    person.getTelefono()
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
        status.setText(people.size() + " perfil(es) cargados en el directorio");
        status.setForeground(DesktopTheme.MUTED);

        if (!people.isEmpty() && table.getSelectedRow() < 0) {
            table.setRowSelectionInterval(0, 0);
        }
    }

    private void selectRow() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow < 0) {
            return;
        }
        int row = table.convertRowIndexToModel(selectedRow);
        Object idObj = tableModel.getValueAt(row, 1);
        if (!(idObj instanceof Integer personId)) {
            return;
        }
        PersonaDto found = cachedPeople.stream()
                .filter(p -> Objects.equals(p.getId(), personId))
                .findFirst()
                .orElse(null);
        if (found == null) {
            return;
        }
        selected = found;
        name.setText(found.getNombre() == null ? "" : found.getNombre());
        document.setText(found.getDocumentoIdentidad() == null ? "" : found.getDocumentoIdentidad());
        type.setSelectedItem(found.getTipoPersona());
        company.setText(found.getEmpresaId() == null ? "" : found.getEmpresaId().toString());
        phone.setText(found.getTelefono() == null ? "" : found.getTelefono());
        photoUrl.setText(found.getUrlFoto() == null ? "" : found.getUrlFoto());
        descriptionArea.setText(found.getDescripcion() == null ? "" : found.getDescripcion());

        syncingAvatarCombo = true;
        try {
            avatarCombo.setSelectedIndex(0);
            for (int i = 1; i < avatarCombo.getItemCount(); i++) {
                if (Objects.equals(avatarCombo.getItemAt(i).path(), found.getUrlFoto())) {
                    avatarCombo.setSelectedIndex(i);
                    break;
                }
            }
        } finally {
            syncingAvatarCombo = false;
        }

        renderDetailCard(found);
    }

    private void renderDetailCard(PersonaDto person) {
        detailAvatar.setProfile(person.getUrlFoto(), person.getNombre());
        detailName.setText("<html><div style='text-align:center;width:240px;'>"
                + escape(person.getNombre()) + "</div></html>");
        detailMeta.setText("Doc: " + nonBlank(person.getDocumentoIdentidad(), "—")
                + " · " + nonBlank(person.getEmpresaNombre(), "Sin empresa"));

        boolean active = person.isActivo();
        detailBadge.setText(nonBlank(person.getTipoPersona(), "Invitado")
                + " · " + nonBlank(person.getEstadoAccesoNombre(), "Activo"));
        detailBadge.setForeground(active ? DesktopTheme.TEAL : DesktopTheme.RED);

        detailContact.setText("Tel: " + nonBlank(person.getTelefono(), "—")
                + "  |  RFID: " + nonBlank(person.getCodigoTarjetaRfid(), "Sin asignar"));

        String desc = (person.getDescripcion() == null || person.getDescripcion().isBlank())
                ? "Sin descripción profesional registrada. Puede agregar su rol, especialidad o área operativa en el formulario inferior."
                : person.getDescripcion();
        if (person.getMotivoRestriccion() != null && !person.getMotivoRestriccion().isBlank()) {
            desc = desc + "\n\n⚠ Motivo de restricción: " + person.getMotivoRestriccion();
        }
        detailDescription.setText(desc);
        detailDescription.setCaretPosition(0);
    }

    private void save() {
        Map<String, JComponent> fields = formFieldMap();
        SwingValidationHelper.clearHighlights(name, document, type, company, phone, photoUrl, descriptionArea);
        final PersonaDto person;
        try {
            String validName = InputValidator.validateNombre(name.getText(), "nombre", "Nombre completo", 3, 100);
            String validDoc = InputValidator.validateDocumentoIdentidad(document.getText(), "documento");
            String validType = InputValidator.validateTipoPersona((String) type.getSelectedItem(), "tipoPersona");
            Integer validCompanyId = InputValidator.parseOptionalPositiveId(
                    company.getText(), "empresaId", "ID de empresa");
            String validPhone = InputValidator.validateTelefono(phone.getText(), "telefono", false);
            String validPhotoRef = InputValidator.validateOptionalFotoRef(photoUrl.getText(), "urlFoto");
            String validDesc = InputValidator.validateOptionalDescripcion(descriptionArea.getText(), "descripcion");

            person = PersonaDto.builder()
                    .id(selected == null ? null : selected.getId())
                    .nombre(validName)
                    .documentoIdentidad(validDoc)
                    .codigoTarjetaRfid(selected == null ? null : selected.getCodigoTarjetaRfid())
                    .tipoPersona(validType)
                    .empresaId(validCompanyId)
                    .telefono(validPhone)
                    .urlFoto(validPhotoRef)
                    .descripcion(validDesc)
                    .build();
        } catch (ValidationException ex) {
            SwingValidationHelper.handleValidationException(this, ex, fields, status);
            return;
        }
        UiTasks.runValidated(this, fields, status, () -> controller.guardar(person), saved -> {
            selected = saved;
            renderDetailCard(saved);
            status.setText("Perfil guardado: " + saved.getNombre());
            status.setForeground(DesktopTheme.GREEN);
            ToastNotification.show(this, "Perfil actualizado: " + saved.getNombre(), ToastNotification.Type.SUCCESS);
            reload();
        });
    }

    private Map<String, JComponent> formFieldMap() {
        return Map.of(
                "nombre", name,
                "documento", document,
                "tipoPersona", type,
                "empresaId", company,
                "telefono", phone,
                "urlFoto", photoUrl,
                "descripcion", descriptionArea
        );
    }

    private void delete() {
        if (selected == null || selected.getId() == null) {
            SwingValidationHelper.showWarningDialog(this,
                    "Seleccione primero una persona de la tabla para eliminar.",
                    "Validación de datos · SICA");
            showError("Seleccione una persona para eliminar.");
            return;
        }
        UiTasks.runValidated(this, formFieldMap(), status,
                () -> {
                    controller.eliminar(selected.getId());
                    return null;
                }, result -> {
                    ToastNotification.show(this, "Persona eliminada del directorio", ToastNotification.Type.WARNING);
                    clearForm();
                    reload();
                });
    }

    private void clearForm() {
        selected = null;
        SwingValidationHelper.clearHighlights(name, document, type, company, phone, photoUrl, descriptionArea);
        name.setText("");
        document.setText("");
        type.setSelectedIndex(0);
        company.setText("");
        phone.setText("");
        photoUrl.setText(CircularAvatarView.BUILTIN_AVATARS[1]);
        descriptionArea.setText("");
        table.clearSelection();
        detailAvatar.setProfile(CircularAvatarView.BUILTIN_AVATARS[1], "NP");
        detailName.setText("Nuevo Perfil");
        detailMeta.setText("Complete los datos y guarde el registro");
        detailBadge.setText("Edición activa");
        detailBadge.setForeground(DesktopTheme.SKY);
        detailContact.setText("Tel: —  |  RFID: —");
        detailDescription.setText("Ingrese la descripción profesional del colaborador o visitante y elija un avatar o fotografía local.");
    }

    private void showError(String message) {
        status.setText(message);
        status.setForeground(DesktopTheme.RED);
    }

    private static String nonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    void onActivate() {
        reload();
    }

    private record AvatarPreset(String path, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
