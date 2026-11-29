package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.DashboardController;
import com.acme.sica.controller.PorteriaController;
import com.acme.sica.dto.AccesoResponseDto;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.dto.TipoFlujoAcceso;
import com.acme.sica.pattern.observer.AccesoEvento;
import com.acme.sica.pattern.observer.AccesoObserver;
import com.acme.sica.security.SessionManager;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.formdev.flatlaf.FlatClientProperties;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Módulo operativo de Portería unificado con encabezado Hero semitransparente,
 * KPIs operativos en tiempo real, lector simulado RFID/NFC y tarjetas de cristal legibles.
 */
public final class PorteriaPanel extends DesktopPanel implements AccesoObserver {
    private static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;
    private static final Integer INVALID_ID = Integer.MIN_VALUE;

    private final SicaApplicationContext context;
    private final PorteriaController controller;
    private final DashboardController dashboardController;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Personas Dentro", "Aforo activo en complejo", VectorIcons.Kind.EVACUATION, DesktopTheme.TEAL),
            new CompactKpiStrip.KpiSpec("Visitas de Hoy", "Ingresos acumulados", VectorIcons.Kind.GATE, DesktopTheme.PRIMARY),
            new CompactKpiStrip.KpiSpec("Por Aprobar", "Solicitudes en espera", VectorIcons.Kind.APPROVALS, DesktopTheme.SAND_GOLD),
            new CompactKpiStrip.KpiSpec("Operaciones Turno", "Movimientos en sesión", VectorIcons.Kind.RFID, DesktopTheme.SKY)
    );
    private final JTextField document = new JTextField(20);
    private final JComboBox<String> rfidActionMode = new JComboBox<>(new String[]{
            "RFID: Check-in rápido",
            "RFID: Check-out rápido",
            "RFID: Solo autocompletar"
    });
    private final JTextField companyId = new JTextField(10);
    private final JTextField hostId = new JTextField(10);
    private final JTextField reason = new JTextField(30);
    private final JLabel personDetails = new JLabel("Busque por documento o acerque un carnet RFID para comenzar.");
    private final JLabel photo = new JLabel("Sin foto", JLabel.CENTER);
    private final JLabel status = new JLabel(" ");
    private final JTextArea eventLog = new JTextArea(5, 42);
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicInteger sessionMovements = new AtomicInteger();
    private PersonaDto selectedPerson;

    public PorteriaPanel(SicaApplicationContext context) {
        this.context = context;
        this.controller = new PorteriaController(context);
        this.dashboardController = new DashboardController(context);
        buildUi();
        context.accesoSubject().registrarObservador(this);
    }

    private void buildUi() {
        JPanel northStack = new JPanel(new BorderLayout(0, 10));
        northStack.setOpaque(false);

        rfidActionMode.setToolTipText("Acción automática al leer un carnet RFID en portería");
        JButton scanRfidBtn = new JButton("Acercar Carnet RFID",
                VectorIcons.of(VectorIcons.Kind.RFID, 16, DesktopTheme.SAND_GOLD));
        DesktopTheme.setButtonColor(scanRfidBtn, DesktopTheme.PRIMARY);
        scanRfidBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        scanRfidBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        scanRfidBtn.addActionListener(e -> openPorteriaRfidSimulator());

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.GATE,
                DesktopTheme.PRIMARY,
                "Control Operativo de Portería",
                "Validación inmediata de trabajadores, visitantes, pases temporales y lectura de carnets RFID.",
                rfidActionMode,
                scanRfidBtn
        );
        northStack.add(headerBand, BorderLayout.NORTH);
        northStack.add(kpiStrip, BorderLayout.SOUTH);
        add(northStack, BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(14, 12));
        center.setOpaque(false);

        // Formulario izquierdo en tarjeta translúcida DesertCardPanel
        DesertCardPanel formCard = new DesertCardPanel(new GridBagLayout(), 16);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.insets = new Insets(3, 2, 4, 6);

        formCard.add(sectionLabel("Documento de identidad"), c);

        c.gridy++;
        JPanel searchRow = new JPanel(new BorderLayout(8, 0));
        searchRow.setOpaque(false);
        DesktopTheme.styleInput(document);
        document.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        document.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ej. 10102020 o 20203030");
        document.addActionListener(e -> searchPerson());
        searchRow.add(document, BorderLayout.CENTER);

        JButton search = new JButton("Buscar", VectorIcons.of(VectorIcons.Kind.SEARCH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(search, DesktopTheme.PANEL_HOVER_SOLID);
        search.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        search.addActionListener(event -> searchPerson());
        searchRow.add(search, BorderLayout.EAST);
        formCard.add(searchRow, c);

        c.gridy++;
        c.insets = new Insets(6, 2, 6, 6);
        personDetails.setOpaque(true);
        personDetails.setBackground(DesktopTheme.INPUT_BG);
        personDetails.setForeground(DesktopTheme.TEXT);
        personDetails.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true),
                BorderFactory.createEmptyBorder(9, 12, 9, 12)));
        formCard.add(personDetails, c);

        c.gridy++;
        c.gridwidth = 1;
        c.insets = new Insets(3, 2, 3, 6);
        formCard.add(sectionLabel("ID empresa destino"), c);
        c.gridx = 1;
        formCard.add(sectionLabel("ID funcionario anfitrión"), c);

        c.gridy++;
        c.gridx = 0;
        DesktopTheme.styleInput(companyId);
        formCard.add(companyId, c);
        c.gridx = 1;
        DesktopTheme.styleInput(hostId);
        formCard.add(hostId, c);

        c.gridy++;
        c.gridx = 0;
        c.gridwidth = 2;
        formCard.add(sectionLabel("Motivo de visita"), c);

        c.gridy++;
        DesktopTheme.styleInput(reason);
        reason.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ej. Jornada laboral / Reunión técnica");
        formCard.add(reason, c);

        c.gridy++;
        c.insets = new Insets(6, 2, 4, 6);
        JPanel actions = new JPanel(new GridBagLayout());
        actions.setOpaque(false);
        addAction(actions, "Check-in trabajador", TipoFlujoAcceso.TRABAJADOR_REGULAR,
                "ACCESO_CHECKIN", 0, 0, DesktopTheme.PRIMARY);
        addAction(actions, "Invitado pre-registrado", TipoFlujoAcceso.INVITADO_PRE_REGISTRADO,
                "ACCESO_CHECKIN", 1, 0, DesktopTheme.PANEL_HOVER_SOLID);
        addAction(actions, "Invitado no anunciado", TipoFlujoAcceso.INVITADO_NO_ANUNCIADO,
                "ACCESO_SOLICITAR", 0, 1, DesktopTheme.PANEL_HOVER_SOLID);
        addAction(actions, "Pase temporal", TipoFlujoAcceso.CARNET_OLVIDADO,
                "ACCESO_PASE_TEMPORAL", 1, 1, DesktopTheme.PANEL_HOVER_SOLID);

        JButton checkOut = new JButton("Registrar check-out");
        DesktopTheme.setButtonColor(checkOut, DesktopTheme.PANEL_HOVER_SOLID);
        checkOut.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        checkOut.setEnabled(SessionManager.getInstance().hasPermission("ACCESO_CHECKOUT"));
        checkOut.addActionListener(event -> runAccess("CHECK_OUT", controller::registrarSalida));
        actions.add(checkOut, gridCell(0, 2));

        JButton regularize = new JButton("Regularizar salida olvidada");
        DesktopTheme.setButtonColor(regularize, DesktopTheme.PANEL_HOVER_SOLID);
        regularize.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        regularize.setEnabled(SessionManager.getInstance().hasPermission("ACCESO_REGULARIZAR"));
        regularize.addActionListener(event -> runAccess("SALIDA_OLVIDADA", controller::regularizarSalida));
        actions.add(regularize, gridCell(1, 2));
        formCard.add(actions, c);

        c.gridy++;
        c.insets = new Insets(8, 2, 2, 6);
        status.setFont(new Font("Segoe UI", Font.BOLD, 12));
        status.setForeground(DesktopTheme.MUTED);
        formCard.add(status, c);
        center.add(formCard, BorderLayout.CENTER);

        // Panel derecho: Fotografía + Bitácora en vivo
        DesertCardPanel rightCard = new DesertCardPanel(new BorderLayout(8, 10), 16);
        rightCard.setPreferredSize(new Dimension(296, 0));
        photo.setPreferredSize(new Dimension(265, 200));
        photo.setOpaque(true);
        photo.setBackground(DesktopTheme.INPUT_BG);
        photo.setForeground(DesktopTheme.MUTED);
        photo.setBorder(BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true));
        rightCard.add(photo, BorderLayout.NORTH);

        JPanel logWrap = new JPanel(new BorderLayout(0, 4));
        logWrap.setOpaque(false);
        logWrap.add(sectionLabel("Eventos de portería en vivo"), BorderLayout.NORTH);

        eventLog.setEditable(false);
        eventLog.setLineWrap(true);
        eventLog.setWrapStyleWord(true);
        eventLog.setOpaque(true);
        eventLog.setBackground(DesktopTheme.INPUT_BG);
        eventLog.setForeground(DesktopTheme.TEXT);
        eventLog.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        JScrollPane logScroll = new JScrollPane(eventLog);
        logScroll.setBorder(BorderFactory.createLineBorder(DesktopTheme.BORDER, 1, true));
        ModernScrollBarUI.apply(logScroll);
        logWrap.add(logScroll, BorderLayout.CENTER);
        rightCard.add(logWrap, BorderLayout.CENTER);

        center.add(rightCard, BorderLayout.EAST);
        add(center, BorderLayout.CENTER);
    }

    private static JLabel sectionLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(DesktopTheme.MUTED);
        return lbl;
    }

    @Override
    void onActivate() {
        refreshMetrics();
    }

    private void refreshMetrics() {
        if (closed.get()) {
            return;
        }
        UiTasks.run(this, "No se pudieron cargar los indicadores.", dashboardController::load,
                (DashboardSnapshot snap) -> {
                    long inside = snap.peopleInside() == null ? 0L : snap.peopleInside();
                    long today = snap.visitsToday() == null ? 0L : snap.visitsToday();
                    long pending = snap.pendingRequests() == null ? 0L : snap.pendingRequests();
                    kpiStrip.updateValues(inside, today, pending, sessionMovements.get());
                }, ignored -> {
                });
    }

    private void openPorteriaRfidSimulator() {
        showStatus("Inicializando lector RFID de portería...", DesktopTheme.MUTED);
        UiTasks.run(this, "No se pudieron consultar los carnets RFID.", () -> {
            try {
                List<PersonaDto> people = controller.listarPersonasConCarnetRfid();
                List<RfidReaderSimulatorDialog.CardPreset> presets = new ArrayList<>();
                for (PersonaDto p : people) {
                    String code = (p.getCodigoTarjetaRfid() != null && !p.getCodigoTarjetaRfid().isBlank())
                            ? p.getCodigoTarjetaRfid()
                            : p.getDocumentoIdentidad();
                    presets.add(new RfidReaderSimulatorDialog.CardPreset(
                            code,
                            p.getNombre() + " · Doc: " + p.getDocumentoIdentidad() + " (" + p.getTipoPersona() + ")"
                    ));
                }
                return presets;
            } catch (RuntimeException ignored) {
                return defaultPorteriaPresets();
            }
        }, presets -> {
            showStatus(" ", DesktopTheme.MUTED);
            List<RfidReaderSimulatorDialog.CardPreset> effective =
                    presets.isEmpty() ? defaultPorteriaPresets() : presets;
            Optional<String> scanned = RfidReaderSimulatorDialog.showDialog(
                    this,
                    "Lector RFID de Portería · Control de Acceso",
                    "Acerque el carnet del trabajador o visitante para autocompletar y procesar su movimiento.",
                    effective,
                    null
            );
            scanned.ifPresent(this::processScannedRfidInPorteria);
        }, err -> showStatus(err, DesktopTheme.RED));
    }

    private void processScannedRfidInPorteria(String cardCode) {
        showStatus("Verificando carnet RFID " + cardCode + "...", DesktopTheme.SKY);
        UiTasks.run(this, "Error al consultar carnet RFID.", () -> controller.resolverTarjetaRfid(cardCode),
                found -> {
                    if (found.isEmpty()) {
                        selectedPerson = null;
                        personDetails.setText("Carnet RFID no asociado a ninguna persona: " + escape(cardCode));
                        showStatus("Carnet " + cardCode + " no registrado en el directorio de Personas.", DesktopTheme.RED);
                        ToastNotification.show(this, "Carnet no registrado: " + cardCode, ToastNotification.Type.WARNING);
                        return;
                    }
                    PersonaDto person = found.get();
                    applySelectedPerson(person);
                    eventLog.append("RFID leído [" + cardCode + "] -> " + person.getNombre() + "\n");

                    int modeIndex = rfidActionMode.getSelectedIndex();
                    if (modeIndex == 0 && SessionManager.getInstance().hasPermission("ACCESO_CHECKIN")) {
                        TipoFlujoAcceso autoFlow = "Trabajador".equalsIgnoreCase(person.getTipoPersona())
                                ? TipoFlujoAcceso.TRABAJADOR_REGULAR
                                : TipoFlujoAcceso.INVITADO_PRE_REGISTRADO;
                        String motivo = reason.getText().trim().isEmpty()
                                ? "Ingreso rápido con lectura RFID (" + cardCode + ")"
                                : reason.getText().trim();
                        UiTasks.run(this, "No se pudo completar el check-in RFID.",
                                () -> controller.procesar(person.getDocumentoIdentidad(), autoFlow,
                                        person.getEmpresaId(), null, motivo),
                                resp -> {
                                    sessionMovements.incrementAndGet();
                                    showResponse(resp);
                                    refreshMetrics();
                                    ToastNotification.show(this,
                                            resp.getMensaje(),
                                            resp.isExito() ? ToastNotification.Type.SUCCESS : ToastNotification.Type.ERROR);
                                },
                                err -> {
                                    showStatus(err, DesktopTheme.RED);
                                    ToastNotification.show(this, err, ToastNotification.Type.ERROR);
                                });
                    } else if (modeIndex == 1 && SessionManager.getInstance().hasPermission("ACCESO_CHECKOUT")) {
                        UiTasks.run(this, "No se pudo completar el check-out RFID.",
                                () -> controller.registrarSalida(person.getDocumentoIdentidad()),
                                resp -> {
                                    sessionMovements.incrementAndGet();
                                    showResponse(resp);
                                    refreshMetrics();
                                    ToastNotification.show(this,
                                            resp.getMensaje(),
                                            resp.isExito() ? ToastNotification.Type.SUCCESS : ToastNotification.Type.WARNING);
                                },
                                err -> {
                                    showStatus(err, DesktopTheme.RED);
                                    ToastNotification.show(this, err, ToastNotification.Type.ERROR);
                                });
                    } else {
                        showStatus("Carnet RFID verificado · Ficha cargada para " + person.getNombre(), DesktopTheme.GREEN);
                        ToastNotification.show(this, "Ficha cargada: " + person.getNombre(), ToastNotification.Type.INFO);
                    }
                }, err -> {
                    showStatus(err, DesktopTheme.RED);
                    ToastNotification.show(this, err, ToastNotification.Type.ERROR);
                });
    }

    private static List<RfidReaderSimulatorDialog.CardPreset> defaultPorteriaPresets() {
        return List.of(
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-101", "Pedro Martínez · Trabajador (10102020)"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-102", "Mariana López · Invitada Pre-registrada (20203030)"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-105", "Clara Inés Herrera · Trabajadora (50506060)"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-106", "Roberto Silva · Contratista (60607070)"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-404", "Esteban Morales · Extrabajador Bloqueado (40405050)")
        );
    }

    private void applySelectedPerson(PersonaDto person) {
        selectedPerson = person;
        document.setText(person.getDocumentoIdentidad());
        if (person.getEmpresaId() != null && companyId.getText().isBlank()) {
            companyId.setText(String.valueOf(person.getEmpresaId()));
        }
        String rfidInfo = person.getCodigoTarjetaRfid() == null ? "" : " · RFID: " + escape(person.getCodigoTarjetaRfid());
        personDetails.setText("<html><b>" + escape(person.getNombre()) + "</b><br>"
                + escape(person.getTipoPersona()) + " · "
                + escape(person.getEstadoAccesoNombre()) + rfidInfo + "<br>"
                + escape(person.getEmpresaNombre()) + "</html>");
        loadPhoto(person.getUrlFoto());
    }

    private void addAction(JPanel actions, String label, TipoFlujoAcceso flow, String permission,
                           int x, int y, Color bgColor) {
        JButton button = new JButton(label);
        DesktopTheme.setButtonColor(button, bgColor);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setEnabled(SessionManager.getInstance().hasPermission(permission));
        button.addActionListener(event -> runFlow(flow));
        actions.add(button, gridCell(x, y));
    }

    private GridBagConstraints gridCell(int x, int y) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(4, 4, 4, 4);
        return c;
    }

    private void searchPerson() {
        String identity = document.getText().trim();
        if (identity.isBlank()) {
            showStatus("Ingrese el documento que desea buscar.", DesktopTheme.AMBER);
            return;
        }
        showStatus("Buscando persona...", DesktopTheme.MUTED);
        UiTasks.run(this, "No fue posible buscar a la persona.", () -> controller.buscarPersona(identity),
                result -> {
                    if (result.isEmpty()) {
                        selectedPerson = null;
                        personDetails.setText("No se encontró una persona con ese documento.");
                        photo.setIcon(null);
                        photo.setText("Sin foto");
                        showStatus("Registre la persona desde el módulo Personas antes de continuar.", DesktopTheme.AMBER);
                        return;
                    }
                    applySelectedPerson(result.get());
                    showStatus("Persona lista para la operación.", DesktopTheme.GREEN);
                }, message -> showStatus(message, DesktopTheme.RED));
    }

    private void loadPhoto(String address) {
        photo.setIcon(null);
        photo.setText("Cargando foto…");
        new javax.swing.SwingWorker<Image, Void>() {
            @Override
            protected Image doInBackground() throws Exception {
                if (address == null || address.isBlank()) {
                    return null;
                }
                URL url = new URL(address);
                if (!"https".equalsIgnoreCase(url.getProtocol()) && !"http".equalsIgnoreCase(url.getProtocol())) {
                    throw new IOException("La URL de foto debe usar HTTP o HTTPS.");
                }
                URLConnection connection = url.openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                String contentType = connection.getContentType();
                if (contentType != null && !contentType.toLowerCase().startsWith("image/")) {
                    throw new IOException("La URL no devolvió una imagen.");
                }
                try (InputStream input = connection.getInputStream()) {
                    byte[] bytes = input.readNBytes(MAX_IMAGE_BYTES + 1);
                    if (bytes.length > MAX_IMAGE_BYTES) {
                        throw new IOException("La imagen supera el límite de 8 MB.");
                    }
                    BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                    if (image == null) {
                        throw new IOException("No fue posible interpretar la imagen.");
                    }
                    return image.getScaledInstance(255, 195, Image.SCALE_SMOOTH);
                }
            }

            @Override
            protected void done() {
                try {
                    Image image = get();
                    if (image == null) {
                        photo.setText("Sin foto registrada");
                    } else {
                        photo.setText("");
                        photo.setIcon(new ImageIcon(image));
                    }
                } catch (Exception failure) {
                    photo.setText("Foto no disponible");
                    showStatus(UiTasks.messageOf(failure), DesktopTheme.AMBER);
                }
            }
        }.execute();
    }

    private void runFlow(TipoFlujoAcceso flow) {
        if (selectedPerson == null) {
            showStatus("Busque primero una persona válida o escanee su carnet RFID.", DesktopTheme.AMBER);
            return;
        }
        Integer company = parseOptionalInteger(companyId.getText(), "ID de empresa");
        Integer host = parseOptionalInteger(hostId.getText(), "ID de anfitrión");
        if (Objects.equals(company, INVALID_ID) || Objects.equals(host, INVALID_ID)) {
            return;
        }
        String identity = selectedPerson.getDocumentoIdentidad();
        UiTasks.run(this, "No fue posible registrar el flujo de acceso.",
                () -> controller.procesar(identity, flow, company, host, reason.getText().trim()),
                resp -> {
                    sessionMovements.incrementAndGet();
                    showResponse(resp);
                    refreshMetrics();
                    ToastNotification.show(this, resp.getMensaje(),
                            resp.isExito() ? ToastNotification.Type.SUCCESS : ToastNotification.Type.ERROR);
                },
                message -> showStatus(message, DesktopTheme.RED));
    }

    private void runAccess(String label, java.util.function.Function<String, AccesoResponseDto> operation) {
        String identity = selectedPerson == null ? document.getText().trim() : selectedPerson.getDocumentoIdentidad();
        if (identity.isBlank()) {
            showStatus("Busque una persona o ingrese su documento.", DesktopTheme.AMBER);
            return;
        }
        UiTasks.run(this, "No fue posible completar " + label + ".",
                () -> operation.apply(identity),
                resp -> {
                    sessionMovements.incrementAndGet();
                    showResponse(resp);
                    refreshMetrics();
                    ToastNotification.show(this, resp.getMensaje(),
                            resp.isExito() ? ToastNotification.Type.SUCCESS : ToastNotification.Type.WARNING);
                },
                message -> showStatus(message, DesktopTheme.RED));
    }

    private void showResponse(AccesoResponseDto response) {
        Color color = response.isExito() ? DesktopTheme.GREEN : DesktopTheme.RED;
        showStatus(response.getMensaje() + (response.getCodigoPase() == null
                ? "" : "  Código: " + response.getCodigoPase()), color);
        if (response.isExito() && response.isRequiereAprobacion()) {
            eventLog.append("Solicitud #" + response.getVisitaId() + " enviada para aprobación.\n");
        }
    }

    private Integer parseOptionalInteger(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException failure) {
            showStatus(field + " debe ser numérico.", DesktopTheme.AMBER);
            return INVALID_ID;
        }
    }

    private void showStatus(String message, Color color) {
        status.setText(message);
        status.setForeground(color);
    }

    private String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    public void onEventoAcceso(AccesoEvento evento) {
        if (closed.get()) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (!closed.get()) {
                eventLog.append(evento.getFecha() + " · " + evento.getTipo() + " · " + evento.getMensaje() + "\n");
                eventLog.setCaretPosition(eventLog.getDocument().getLength());
                if (evento.getTipo() != null && evento.getTipo().contains("APROBACION")) {
                    showStatus(evento.getMensaje(), DesktopTheme.GREEN);
                }
                refreshMetrics();
            }
        });
    }

    @Override
    public void close() {
        closed.set(true);
        context.accesoSubject().removerObservador(this);
    }
}
