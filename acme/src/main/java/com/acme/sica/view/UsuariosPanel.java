package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.UsuariosController;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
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
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * Módulo de Gestión de Usuarios Corporativos, Enrolamiento Biométrico y Tarjetas RFID,
 * unificado con ModuleHeaderBand, CompactKpiStrip y tabla de cristal libre de artefactos.
 */
public final class UsuariosPanel extends DesktopPanel {
    private final UsuariosController controller;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Total Usuarios", "Cuentas registradas", VectorIcons.Kind.USER_BADGE, DesktopTheme.PRIMARY),
            new CompactKpiStrip.KpiSpec("Cuentas Activas", "Acceso corporativo vigente", VectorIcons.Kind.APPROVALS, DesktopTheme.TEAL),
            new CompactKpiStrip.KpiSpec("Con Biometría", "Huella o rostro enrolado", VectorIcons.Kind.FINGERPRINT, DesktopTheme.SKY),
            new CompactKpiStrip.KpiSpec("Con Tarjeta RFID", "Credencial NFC asignada", VectorIcons.Kind.RFID, DesktopTheme.SAND_GOLD)
    );
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"ID", "Nombre", "Correo", "Rol", "Tarjeta RFID", "Biometría", "Estado"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(tableModel);
    private final JTextField searchField = new JTextField(24);
    private final JLabel statusLabel = new JLabel(" ");

    private final JButton newButton = new JButton("Nuevo Usuario",
            VectorIcons.of(VectorIcons.Kind.PLUS, 15, DesktopTheme.TEXT));
    private final JButton editButton = new JButton("Editar",
            VectorIcons.of(VectorIcons.Kind.EDIT, 15, DesktopTheme.TEXT));
    private final JButton toggleActiveButton = new JButton("Activar / Desactivar");
    private final JButton unlockButton = new JButton("Desbloquear",
            VectorIcons.of(VectorIcons.Kind.UNLOCK, 15, DesktopTheme.TEXT));
    private final JButton refreshButton = new JButton("Actualizar",
            VectorIcons.of(VectorIcons.Kind.REFRESH, 15, DesktopTheme.TEXT));

    private List<Usuario> cachedUsers = new ArrayList<>();
    private List<Rol> cachedRoles = new ArrayList<>();
    private List<Empresa> cachedEmpresas = new ArrayList<>();

    public UsuariosPanel(AppContainer container) {
        this.controller = new UsuariosController(container);
        buildUi();
    }

    public UsuariosPanel(SicaApplicationContext context) {
        this(context.appContainer());
    }

    private void buildUi() {
        JPanel northStack = new JPanel(new BorderLayout(0, 10));
        northStack.setOpaque(false);

        DesktopTheme.setButtonColor(refreshButton, DesktopTheme.PANEL_HOVER_SOLID);
        refreshButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshButton.addActionListener(e -> reloadData(true));

        DesktopTheme.setButtonColor(newButton, DesktopTheme.PRIMARY);
        newButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
        newButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        newButton.setEnabled(SessionManager.getInstance().hasPermission("USUARIOS_CREAR"));
        newButton.addActionListener(e -> openUserDialog(null));

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.USER_BADGE,
                DesktopTheme.PRIMARY,
                "Gestión de Usuarios · Biometría y RFID",
                "Administración de cuentas corporativas, carnets NFC/RFID y enrolamiento de huella/rostro.",
                refreshButton,
                newButton
        );
        northStack.add(headerBand, BorderLayout.NORTH);
        northStack.add(kpiStrip, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        // Tarjeta central translúcida con buscador en vivo y tabla estilizada
        DesertCardPanel mainCard = new DesertCardPanel(new BorderLayout(0, 12), 16);

        JPanel filterBar = new JPanel(new BorderLayout(12, 0));
        filterBar.setOpaque(false);

        DesktopTheme.styleInput(searchField);
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Buscar por nombre, correo, rol o código RFID...");
        searchField.setPreferredSize(new Dimension(340, 34));
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void applyFilter() {
                String q = searchField.getText().trim();
                sorter.setRowFilter(q.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(q)));
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        filterBar.add(searchField, BorderLayout.WEST);

        JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rowActions.setOpaque(false);

        boolean canEdit = SessionManager.getInstance().hasPermission("USUARIOS_EDITAR");
        boolean canDeactivate = SessionManager.getInstance().hasPermission("USUARIOS_ELIMINAR");

        DesktopTheme.setButtonColor(editButton, DesktopTheme.PANEL_HOVER_SOLID);
        editButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        editButton.setEnabled(false);
        editButton.addActionListener(e -> {
            Usuario selected = getSelectedUser();
            if (selected != null) {
                openUserDialog(selected);
            }
        });

        DesktopTheme.setButtonColor(toggleActiveButton, DesktopTheme.PANEL_HOVER_SOLID);
        toggleActiveButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        toggleActiveButton.setEnabled(false);
        toggleActiveButton.addActionListener(e -> toggleActiveSelected());

        DesktopTheme.setButtonColor(unlockButton, DesktopTheme.PANEL_HOVER_SOLID);
        unlockButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        unlockButton.setEnabled(false);
        unlockButton.addActionListener(e -> unlockSelected());

        rowActions.add(editButton);
        if (canEdit || canDeactivate) {
            rowActions.add(toggleActiveButton);
        }
        rowActions.add(unlockButton);
        filterBar.add(rowActions, BorderLayout.EAST);

        mainCard.add(filterBar, BorderLayout.NORTH);

        // Tabla ejecutiva unificada con píldoras translúcidas y texto 100% opaco
        ModernTableStyler.apply(table, 4, 5, 6);
        table.setRowSorter(sorter);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(58);
        table.getColumnModel().getColumn(1).setPreferredWidth(185);
        table.getColumnModel().getColumn(2).setPreferredWidth(185);
        table.getColumnModel().getColumn(3).setPreferredWidth(145);
        table.getColumnModel().getColumn(4).setPreferredWidth(140);
        table.getColumnModel().getColumn(5).setPreferredWidth(165);
        table.getColumnModel().getColumn(6).setPreferredWidth(135);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonsForSelection();
            }
        });

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        ModernScrollBarUI.apply(scrollPane);
        mainCard.add(scrollPane, BorderLayout.CENTER);

        statusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        statusLabel.setForeground(DesktopTheme.MUTED);
        mainCard.add(statusLabel, BorderLayout.SOUTH);

        add(mainCard, BorderLayout.CENTER);
    }

    @Override
    void onActivate() {
        reloadData(false);
    }

    private void reloadData(boolean showToast) {
        statusLabel.setText("Consultando usuarios y catálogos en sica_db...");
        statusLabel.setForeground(DesktopTheme.MUTED);

        UiTasks.run(this, "No fue posible cargar los usuarios.", () -> {
            List<Usuario> users = controller.listar();
            List<Rol> roles = controller.listarRoles();
            List<Empresa> empresas = controller.listarEmpresas();
            return new LoadedBundle(users, roles, empresas);
        }, bundle -> {
            this.cachedUsers = bundle.users();
            this.cachedRoles = bundle.roles();
            this.cachedEmpresas = bundle.empresas();
            renderTable();
            statusLabel.setText("Total de usuarios registrados: " + cachedUsers.size());
            statusLabel.setForeground(DesktopTheme.MUTED);
            if (showToast) {
                ToastNotification.show(this, "Directorio de usuarios actualizado", ToastNotification.Type.INFO);
            }
        }, err -> {
            statusLabel.setText(err);
            statusLabel.setForeground(DesktopTheme.RED);
        });
    }

    private void renderTable() {
        tableModel.setRowCount(0);
        long activeAccounts = 0;
        long biometricEnrolled = 0;
        long rfidAssigned = 0;
        for (Usuario u : cachedUsers) {
            if (Boolean.TRUE.equals(u.getEstaActivo())) {
                activeAccounts++;
            }
            if (Boolean.TRUE.equals(u.getHuellaHabilitada()) || Boolean.TRUE.equals(u.getRostroHabilitado())) {
                biometricEnrolled++;
            }
            boolean hasRfid = u.getCodigoTarjetaRfid() != null && !u.getCodigoTarjetaRfid().isBlank();
            if (hasRfid) {
                rfidAssigned++;
            }

            String roleName = u.getRol() == null ? "Sin rol" : u.getRol().getNombreRol();
            String rfid = !hasRfid ? "Sin asignar" : u.getCodigoTarjetaRfid();
            String bio = formatBiometricSummary(u);
            String state = formatAccountState(u);
            tableModel.addRow(new Object[]{
                    u.getId(), u.getNombre(), u.getEmail(), roleName, rfid, bio, state
            });
        }
        kpiStrip.updateValues(cachedUsers.size(), activeAccounts, biometricEnrolled, rfidAssigned);
        updateButtonsForSelection();
    }

    private static String formatBiometricSummary(Usuario u) {
        boolean h = Boolean.TRUE.equals(u.getHuellaHabilitada());
        boolean r = Boolean.TRUE.equals(u.getRostroHabilitado());
        if (h && r) {
            return "Huella + Rostro";
        }
        if (h) {
            return "Huella activa";
        }
        if (r) {
            return "Rostro activo";
        }
        return "Sin enrolar";
    }

    private static String formatAccountState(Usuario u) {
        if (!Boolean.TRUE.equals(u.getEstaActivo())) {
            return "Inactivo";
        }
        int fails = u.getIntentosFallidos() == null ? 0 : u.getIntentosFallidos();
        if (fails >= 5) {
            return "Bloqueado (" + fails + ")";
        }
        if (fails > 0) {
            return "Activo (" + fails + " int.)";
        }
        return "Activo";
    }

    private Usuario getSelectedUser() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        Object idObj = tableModel.getValueAt(modelRow, 0);
        if (!(idObj instanceof Integer id)) {
            return null;
        }
        return cachedUsers.stream().filter(u -> Objects.equals(u.getId(), id)).findFirst().orElse(null);
    }

    private void updateButtonsForSelection() {
        Usuario selected = getSelectedUser();
        boolean canEdit = SessionManager.getInstance().hasPermission("USUARIOS_EDITAR");
        boolean canDeactivate = SessionManager.getInstance().hasPermission("USUARIOS_ELIMINAR");

        if (selected == null) {
            editButton.setEnabled(false);
            toggleActiveButton.setEnabled(false);
            unlockButton.setEnabled(false);
            toggleActiveButton.setText("Activar / Desactivar");
            return;
        }

        editButton.setEnabled(canEdit);
        boolean active = Boolean.TRUE.equals(selected.getEstaActivo());
        toggleActiveButton.setText(active ? "Desactivar" : "Activar");
        toggleActiveButton.setEnabled(active ? canDeactivate : canEdit);

        int fails = selected.getIntentosFallidos() == null ? 0 : selected.getIntentosFallidos();
        unlockButton.setEnabled(canEdit && (fails > 0 || !active));
    }

    private void toggleActiveSelected() {
        Usuario selected = getSelectedUser();
        if (selected == null) {
            return;
        }
        boolean currentlyActive = Boolean.TRUE.equals(selected.getEstaActivo());
        UiTasks.run(this, "No fue posible cambiar el estado del usuario.", () -> {
            if (currentlyActive) {
                controller.desactivar(selected.getId());
            } else {
                controller.activar(selected.getId());
            }
            return !currentlyActive;
        }, nowActive -> {
            ToastNotification.show(this,
                    nowActive ? "Cuenta activada exitosamente" : "Cuenta desactivada",
                    nowActive ? ToastNotification.Type.SUCCESS : ToastNotification.Type.WARNING);
            reloadData(false);
        }, err -> {
            statusLabel.setText(err);
            statusLabel.setForeground(DesktopTheme.RED);
        });
    }

    private void unlockSelected() {
        Usuario selected = getSelectedUser();
        if (selected == null) {
            return;
        }
        UiTasks.run(this, "No fue posible desbloquear la cuenta.", () -> {
            controller.desbloquear(selected.getId());
            return true;
        }, ok -> {
            ToastNotification.show(this,
                    "Cuenta desbloqueada (intentos_fallidos = 0)",
                    ToastNotification.Type.SUCCESS);
            reloadData(false);
        }, err -> {
            statusLabel.setText(err);
            statusLabel.setForeground(DesktopTheme.RED);
        });
    }

    private void openUserDialog(Usuario existing) {
        if (cachedRoles.isEmpty()) {
            ToastNotification.show(this, "Cargando catálogos de roles y empresas...", ToastNotification.Type.WARNING);
            reloadData(false);
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        UsuarioFormDialog dialog = new UsuarioFormDialog(owner, existing, cachedRoles, cachedEmpresas);
        dialog.setVisible(true);
        if (dialog.savedPayload != null) {
            FormPayload payload = dialog.savedPayload;
            UiTasks.runValidated(this, Map.of(), statusLabel, () -> {
                if (existing == null) {
                    return controller.crear(payload.user(), payload.plainPassword());
                }
                return controller.actualizar(payload.user(), payload.plainPassword());
            }, saved -> {
                ToastNotification.show(this,
                        existing == null
                                ? "Usuario creado: " + saved.getNombre()
                                : "Usuario actualizado: " + saved.getNombre(),
                        ToastNotification.Type.SUCCESS);
                reloadData(false);
            });
        }
    }

    private record LoadedBundle(List<Usuario> users, List<Rol> roles, List<Empresa> empresas) {
    }

    private record FormPayload(Usuario user, String plainPassword) {
    }

    /**
     * Diálogo completo para crear o editar usuarios corporativos con asignación de RFID
     * y botones interactivos de Enrolar Huella y Enrolar Rostro.
     */
    private static final class UsuarioFormDialog extends JDialog {
        private final Usuario existing;
        private final JTextField nameField = new JTextField(24);
        private final JTextField emailField = new JTextField(24);
        private final JPasswordField passwordField = new JPasswordField(24);
        private final JComboBox<RolOption> roleCombo = new JComboBox<>();
        private final JComboBox<EmpresaOption> companyCombo = new JComboBox<>();
        private final JTextField rfidField = new JTextField(16);

        private final JLabel fingerprintBadge = new JLabel();
        private final JLabel faceBadge = new JLabel();
        private final JLabel formFeedback = new JLabel(" ");

        private boolean huellaEnabled;
        private String huellaToken;
        private boolean rostroEnabled;
        private String rostroToken;
        private FormPayload savedPayload;

        private UsuarioFormDialog(Window owner, Usuario existing, List<Rol> roles, List<Empresa> empresas) {
            super(owner, existing == null ? "Nuevo Usuario Corporativo" : "Editar Usuario Corporativo",
                    Dialog.ModalityType.APPLICATION_MODAL);
            this.existing = existing;
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            setSize(580, 620);
            setResizable(false);
            setLocationRelativeTo(owner);

            buildFormUi(roles, empresas);
            populateInitialValues();
        }

        private void buildFormUi(List<Rol> roles, List<Empresa> empresas) {
            JPanel root = new JPanel(new BorderLayout(0, 14));
            root.setBackground(DesktopTheme.BACKGROUND);
            root.setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));

            JLabel heading = new JLabel(
                    existing == null ? "Registrar Nuevo Usuario en SICA" : "Actualizar Cuenta y Credenciales Biométricas",
                    VectorIcons.of(VectorIcons.Kind.USER_BADGE, 20, DesktopTheme.PRIMARY),
                    SwingConstants.LEFT
            );
            heading.setIconTextGap(10);
            heading.setFont(new Font("Segoe UI", Font.BOLD, 16));
            heading.setForeground(DesktopTheme.TEXT);
            root.add(heading, BorderLayout.NORTH);

            JPanel card = DesktopTheme.createGlassCard(new GridBagLayout(), 16);
            GridBagConstraints c = new GridBagConstraints();
            c.gridx = 0;
            c.gridy = 0;
            c.weightx = 1.0;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets = new Insets(4, 4, 3, 4);

            c.gridwidth = 2;
            card.add(fieldLabel("Nombre completo"), c);
            c.gridy++;
            DesktopTheme.styleInput(nameField);
            nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ej. Valentina Ríos");
            card.add(nameField, c);

            c.gridy++;
            card.add(fieldLabel("Correo electrónico corporativo"), c);
            c.gridy++;
            DesktopTheme.styleInput(emailField);
            emailField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ej. vrios@acme.com");
            card.add(emailField, c);

            c.gridy++;
            card.add(fieldLabel(existing == null
                    ? "Contraseña inicial (se almacenará con BCrypt de 60 caracteres)"
                    : "Nueva contraseña (dejar vacío para conservar la actual)"), c);
            c.gridy++;
            DesktopTheme.styleInput(passwordField);
            passwordField.putClientProperty(FlatClientProperties.STYLE, "arc: 10; showRevealButton: true");
            passwordField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                    existing == null ? "Mínimo 6 caracteres" : "Sin cambios si se deja en blanco");
            card.add(passwordField, c);

            c.gridy++;
            c.gridwidth = 1;
            card.add(fieldLabel("Rol de seguridad (RBAC)"), c);
            c.gridx = 1;
            card.add(fieldLabel("Empresa asociada"), c);

            c.gridy++;
            c.gridx = 0;
            for (Rol r : roles) {
                roleCombo.addItem(new RolOption(r));
            }
            card.add(roleCombo, c);

            c.gridx = 1;
            companyCombo.addItem(new EmpresaOption(null));
            for (Empresa emp : empresas) {
                companyCombo.addItem(new EmpresaOption(emp));
            }
            card.add(companyCombo, c);

            c.gridy++;
            c.gridx = 0;
            c.gridwidth = 2;
            c.insets = new Insets(10, 4, 3, 4);
            card.add(fieldLabel("Código de Tarjeta RFID / NFC"), c);

            c.gridy++;
            c.insets = new Insets(2, 4, 6, 4);
            JPanel rfidRow = new JPanel(new BorderLayout(8, 0));
            rfidRow.setOpaque(false);
            DesktopTheme.styleInput(rfidField);
            rfidField.setFont(new Font("Consolas", Font.BOLD, 13));
            rfidField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Sin tarjeta asignada");
            rfidRow.add(rfidField, BorderLayout.CENTER);

            JPanel rfidButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            rfidButtons.setOpaque(false);
            JButton genRfidBtn = new JButton("Generar");
            DesktopTheme.setButtonColor(genRfidBtn, DesktopTheme.PANEL_HOVER_SOLID);
            genRfidBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            genRfidBtn.addActionListener(e -> {
                int rand = ThreadLocalRandom.current().nextInt(100, 999);
                rfidField.setText("ACME-CARD-" + rand);
            });

            JButton simRfidBtn = new JButton("Simular Lectura",
                    VectorIcons.of(VectorIcons.Kind.RFID, 15, DesktopTheme.SAND_GOLD));
            DesktopTheme.setButtonColor(simRfidBtn, DesktopTheme.PANEL_HOVER_SOLID);
            simRfidBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            simRfidBtn.addActionListener(e -> {
                List<RfidReaderSimulatorDialog.CardPreset> samplePresets = List.of(
                        new RfidReaderSimulatorDialog.CardPreset(
                                "ACME-CARD-" + ThreadLocalRandom.current().nextInt(200, 990),
                                "Nueva tarjeta corporativa virgen"),
                        new RfidReaderSimulatorDialog.CardPreset(
                                "ACME-VIP-" + ThreadLocalRandom.current().nextInt(10, 99),
                                "Credencial ejecutiva ACME")
                );
                Optional<String> scanned = RfidReaderSimulatorDialog.showDialog(
                        this,
                        "Asignar Tarjeta RFID al Usuario",
                        "Acerque una tarjeta nueva o ingrese el UID para vincularlo a la cuenta.",
                        samplePresets,
                        rfidField.getText()
                );
                scanned.ifPresent(rfidField::setText);
            });

            rfidButtons.add(genRfidBtn);
            rfidButtons.add(simRfidBtn);
            rfidRow.add(rfidButtons, BorderLayout.EAST);
            card.add(rfidRow, c);

            c.gridy++;
            c.insets = new Insets(8, 4, 3, 4);
            card.add(fieldLabel("Enrolamiento Biométrico Interactivo"), c);

            c.gridy++;
            c.insets = new Insets(2, 4, 4, 4);
            card.add(buildBiometricRow(true), c);

            c.gridy++;
            card.add(buildBiometricRow(false), c);

            c.gridy++;
            c.insets = new Insets(8, 4, 0, 4);
            formFeedback.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            formFeedback.setForeground(DesktopTheme.AMBER);
            card.add(formFeedback, c);

            root.add(card, BorderLayout.CENTER);

            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
            footer.setOpaque(false);

            JButton cancelBtn = new JButton("Cancelar");
            DesktopTheme.setButtonColor(cancelBtn, DesktopTheme.PANEL_HOVER_SOLID);
            cancelBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            cancelBtn.addActionListener(e -> dispose());

            JButton saveBtn = new JButton(existing == null ? "Crear Usuario" : "Guardar Cambios",
                    VectorIcons.of(VectorIcons.Kind.APPROVALS, 16, DesktopTheme.TEXT));
            DesktopTheme.setButtonColor(saveBtn, DesktopTheme.PRIMARY);
            saveBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
            saveBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            saveBtn.addActionListener(e -> submitForm());

            footer.add(cancelBtn);
            footer.add(saveBtn);
            root.add(footer, BorderLayout.SOUTH);

            setContentPane(root);
        }

        private JPanel buildBiometricRow(boolean fingerprint) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true),
                    BorderFactory.createEmptyBorder(6, 10, 6, 10)
            ));

            JLabel statusLbl = fingerprint ? fingerprintBadge : faceBadge;
            statusLbl.setFont(new Font("Segoe UI", Font.BOLD, 12));
            row.add(statusLbl, BorderLayout.CENTER);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            actions.setOpaque(false);

            JButton enrollBtn = new JButton(
                    fingerprint ? "Enrolar Huella" : "Enrolar Rostro",
                    VectorIcons.of(
                            fingerprint ? VectorIcons.Kind.FINGERPRINT : VectorIcons.Kind.FACE_ID,
                            15,
                            fingerprint ? DesktopTheme.PRIMARY_HOVER : DesktopTheme.SKY
                    )
            );
            DesktopTheme.setButtonColor(enrollBtn, DesktopTheme.PANEL_HOVER_SOLID);
            enrollBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            enrollBtn.addActionListener(e -> {
                Optional<String> token = BiometricAccessDialog.showEnrollDialog(
                        this,
                        fingerprint ? BiometricAccessDialog.Mode.FINGERPRINT : BiometricAccessDialog.Mode.FACIAL,
                        nameField.getText()
                );
                token.ifPresent(t -> {
                    if (fingerprint) {
                        huellaEnabled = true;
                        huellaToken = t;
                    } else {
                        rostroEnabled = true;
                        rostroToken = t;
                    }
                    refreshBiometricBadges();
                });
            });

            JButton clearBtn = new JButton("Quitar");
            DesktopTheme.setButtonColor(clearBtn, DesktopTheme.PANEL_HOVER_SOLID);
            clearBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            clearBtn.addActionListener(e -> {
                if (fingerprint) {
                    huellaEnabled = false;
                    huellaToken = null;
                } else {
                    rostroEnabled = false;
                    rostroToken = null;
                }
                refreshBiometricBadges();
            });

            actions.add(enrollBtn);
            actions.add(clearBtn);
            row.add(actions, BorderLayout.EAST);
            return row;
        }

        private void populateInitialValues() {
            if (existing != null) {
                nameField.setText(existing.getNombre());
                emailField.setText(existing.getEmail());
                if (existing.getCodigoTarjetaRfid() != null) {
                    rfidField.setText(existing.getCodigoTarjetaRfid());
                }
                huellaEnabled = Boolean.TRUE.equals(existing.getHuellaHabilitada());
                huellaToken = existing.getHuellaToken();
                rostroEnabled = Boolean.TRUE.equals(existing.getRostroHabilitado());
                rostroToken = existing.getRostroToken();

                if (existing.getRol() != null) {
                    for (int i = 0; i < roleCombo.getItemCount(); i++) {
                        if (Objects.equals(roleCombo.getItemAt(i).rol.getId(), existing.getRol().getId())) {
                            roleCombo.setSelectedIndex(i);
                            break;
                        }
                    }
                }
                if (existing.getEmpresa() != null) {
                    for (int i = 0; i < companyCombo.getItemCount(); i++) {
                        Empresa emp = companyCombo.getItemAt(i).empresa;
                        if (emp != null && Objects.equals(emp.getId(), existing.getEmpresa().getId())) {
                            companyCombo.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            }
            refreshBiometricBadges();
        }

        private void refreshBiometricBadges() {
            if (huellaEnabled) {
                fingerprintBadge.setText("Huella enrolada (" + (huellaToken == null ? "Activa" : huellaToken) + ")");
                fingerprintBadge.setForeground(DesktopTheme.TEAL);
            } else {
                fingerprintBadge.setText("Huella digital: Sin enrolar");
                fingerprintBadge.setForeground(DesktopTheme.MUTED);
            }

            if (rostroEnabled) {
                faceBadge.setText("Rostro enrolado (" + (rostroToken == null ? "Activo" : rostroToken) + ")");
                faceBadge.setForeground(DesktopTheme.TEAL);
            } else {
                faceBadge.setText("Reconocimiento facial: Sin enrolar");
                faceBadge.setForeground(DesktopTheme.MUTED);
            }
        }

        private void submitForm() {
            Map<String, JComponent> fields = Map.of(
                    "nombre", nameField,
                    "email", emailField,
                    "password", passwordField,
                    "rol", roleCombo,
                    "empresa", companyCombo,
                    "rfid", rfidField
            );
            SwingValidationHelper.clearHighlights(
                    nameField, emailField, passwordField, roleCombo, companyCombo, rfidField);

            String pwd = new String(passwordField.getPassword()).trim();
            RolOption selectedRole = (RolOption) roleCombo.getSelectedItem();
            EmpresaOption selectedCompany = (EmpresaOption) companyCombo.getSelectedItem();

            final String validName;
            final String validEmail;
            final String validRfid;
            try {
                validName = InputValidator.validateNombre(
                        nameField.getText(), "nombre", "Nombre completo", 3, 100);
                validEmail = InputValidator.validateEmail(emailField.getText(), "email");
                if (selectedRole == null || selectedRole.rol == null) {
                    throw new ValidationException("rol", "Debe seleccionar un rol válido.");
                }
                if (existing == null && (pwd.length() < 6 || pwd.length() > 72)) {
                    throw new ValidationException("password",
                            "La contraseña inicial debe tener entre 6 y 72 caracteres.");
                }
                if (existing != null && !pwd.isEmpty() && (pwd.length() < 6 || pwd.length() > 72)) {
                    throw new ValidationException("password",
                            "Si cambia la contraseña, debe tener entre 6 y 72 caracteres.");
                }
                if ("Funcionario de Empresa".equalsIgnoreCase(selectedRole.rol.getNombreRol())
                        && (selectedCompany == null || selectedCompany.empresa == null)) {
                    throw new ValidationException("empresa",
                            "El rol 'Funcionario de Empresa' requiere seleccionar una empresa asociada.");
                }
                validRfid = InputValidator.validateOptionalRfid(rfidField.getText(), "rfid");
            } catch (ValidationException ex) {
                SwingValidationHelper.handleValidationException(this, ex, fields, formFeedback);
                return;
            }

            Usuario payloadUser = Usuario.builder()
                    .id(existing == null ? null : existing.getId())
                    .nombre(validName)
                    .email(validEmail)
                    .rol(selectedRole.rol)
                    .empresa(selectedCompany == null ? null : selectedCompany.empresa)
                    .codigoTarjetaRfid(validRfid)
                    .huellaHabilitada(huellaEnabled)
                    .huellaToken(huellaEnabled ? huellaToken : null)
                    .rostroHabilitado(rostroEnabled)
                    .rostroToken(rostroEnabled ? rostroToken : null)
                    .estaActivo(existing == null ? Boolean.TRUE : existing.getEstaActivo())
                    .build();

            this.savedPayload = new FormPayload(payloadUser, pwd.isEmpty() ? null : pwd);
            dispose();
        }

        private static JLabel fieldLabel(String text) {
            JLabel lbl = new JLabel(text);
            lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
            lbl.setForeground(DesktopTheme.MUTED);
            return lbl;
        }
    }

    private record RolOption(Rol rol) {
        @Override
        public String toString() {
            return rol.getNombreRol();
        }
    }

    private record EmpresaOption(Empresa empresa) {
        @Override
        public String toString() {
            return empresa == null ? "— Sin empresa (Corporativo Global) —" : empresa.getNombre();
        }
    }
}
