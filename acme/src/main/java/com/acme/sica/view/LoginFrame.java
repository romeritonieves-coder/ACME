package com.acme.sica.view;

import com.acme.sica.SicaApplication;
import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.LoginController;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.LoginResponse;
import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Usuario;
import com.formdev.flatlaf.FlatClientProperties;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Pantalla de inicio de sesión SICA con diseño de doble columna:
 * - Panel lateral izquierdo de bienvenida con /img/security-team.png escalada
 *   proporcionalmente (764x1024), borde fino 1px (#30363D) y esquinas redondeadas.
 * - Tarjeta derecha de autenticación corporativa, biométrica y RFID con /img/logo-acme.png.
 * - Escena inferior animada ChaseAnimationPanel (~60 FPS).
 */
public final class LoginFrame extends JFrame {
    private static final Logger LOGGER = Logger.getLogger(LoginFrame.class.getName());
    private static final Color PORTRAIT_BORDER = new Color(0x30, 0x36, 0x3D);
    private static volatile BufferedImage cachedSecurityTeamScaled;

    private final AppContainer container;
    private final LoginController loginController;
    private final JTextField email = new JTextField(24);
    private final JPasswordField password = new JPasswordField(24);
    private final JButton loginButton = new JButton("Ingresar al Sistema");
    private final JButton fingerprintBtn = new JButton("Huella",
            VectorIcons.of(VectorIcons.Kind.FINGERPRINT, 16, DesktopTheme.PRIMARY_HOVER));
    private final JButton faceBtn = new JButton("Rostro",
            VectorIcons.of(VectorIcons.Kind.FACE_ID, 16, DesktopTheme.SKY));
    private final JButton rfidBtn = new JButton("Acercar Tarjeta RFID",
            VectorIcons.of(VectorIcons.Kind.RFID, 16, DesktopTheme.SAND_GOLD));
    private final JLabel feedback = new JLabel(" ");
    private final ChaseAnimationPanel chaseStrip = new ChaseAnimationPanel();
    private boolean handedOff;

    public LoginFrame(SicaApplicationContext context) {
        this(context.appContainer());
    }

    public LoginFrame(AppContainer container) {
        super("SICA | ACME · Control Integrado de Acceso");
        this.container = container;
        this.loginController = new LoginController(container);
        Image windowIcon = SicaApplication.loadOfficialAppIcon();
        if (windowIcon != null) {
            setIconImage(windowIcon);
            setIconImages(DesktopTheme.windowIconSizes());
        }
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int winW = Math.min(980, Math.max(860, usable.width - 40));
        int winH = Math.min(772, Math.max(700, usable.height - 24));
        setMinimumSize(new Dimension(Math.min(860, winW), Math.min(700, winH)));
        setSize(winW, winH);
        setResizable(false);
        setLocationRelativeTo(null);
        buildUi();
        loginButton.addActionListener(event -> authenticate());
        password.addActionListener(event -> authenticate());
        fingerprintBtn.addActionListener(event -> openBiometricLogin(BiometricAccessDialog.Mode.FINGERPRINT));
        faceBtn.addActionListener(event -> openBiometricLogin(BiometricAccessDialog.Mode.FACIAL));
        rfidBtn.addActionListener(event -> openRfidLogin());

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                chaseStrip.stopAnimation();
                if (getContentPane() instanceof SvgBackgroundPanel background) {
                    background.close();
                }
                if (!handedOff) {
                    container.close();
                }
            }
        });
    }

    private void buildUi() {
        SvgBackgroundPanel root = new SvgBackgroundPanel(new BorderLayout(0, 4), "/img/acme-login-bg.png");
        root.setBorder(BorderFactory.createEmptyBorder(12, 22, 6, 22));

        // 1. Panel lateral de bienvenida con /img/security-team.png (proporción exacta 764:1024)
        JPanel welcomeShowcase = buildSecurityTeamShowcase(548);

        // 2. Tarjeta de inicio de sesión con /img/logo-acme.png
        JPanel card = DesktopTheme.createGlassCard(new BorderLayout(0, 10), 22);
        card.setPreferredSize(new Dimension(456, 548));
        card.setBorder(BorderFactory.createEmptyBorder(18, 32, 16, 32));

        JPanel headerPanel = new JPanel();
        headerPanel.setOpaque(false);
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));

        JPanel logoContainer = DesktopTheme.corporateLogo(220, new Insets(2, 0, 8, 0));
        logoContainer.setAlignmentX(CENTER_ALIGNMENT);
        headerPanel.add(logoContainer);

        JLabel subtitle = new JLabel("Autenticación Corporativa, Biométrica y Tarjeta RFID", SwingConstants.CENTER);
        subtitle.setAlignmentX(CENTER_ALIGNMENT);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setForeground(DesktopTheme.MUTED);

        headerPanel.add(subtitle);
        card.add(headerPanel, BorderLayout.NORTH);

        // Formulario central + Métodos alternativos
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1.0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(4, 0, 3, 0);

        JLabel emailLabel = new JLabel("Correo electrónico corporativo");
        emailLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        emailLabel.setForeground(DesktopTheme.TEXT);
        form.add(emailLabel, c);

        c.gridy++;
        DesktopTheme.styleInput(email);
        email.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 4,8,4,8");
        email.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "ej. admin@acme.com / rrhh@acme.com");
        form.add(email, c);

        c.gridy++;
        c.insets = new Insets(8, 0, 3, 0);
        JLabel passLabel = new JLabel("Contraseña de acceso");
        passLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        passLabel.setForeground(DesktopTheme.TEXT);
        form.add(passLabel, c);

        c.gridy++;
        c.insets = new Insets(3, 0, 12, 0);
        DesktopTheme.styleInput(password);
        password.putClientProperty(FlatClientProperties.STYLE, "arc: 10; margin: 4,8,4,8; showRevealButton: true");
        password.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "••••••••••••");
        form.add(password, c);

        c.gridy++;
        c.insets = new Insets(2, 0, 10, 0);
        loginButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        loginButton.setPreferredSize(new Dimension(100, 42));
        loginButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        DesktopTheme.setButtonColor(loginButton, DesktopTheme.PRIMARY);
        loginButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (loginButton.isEnabled()) {
                    loginButton.setBackground(DesktopTheme.PRIMARY_HOVER);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                loginButton.setBackground(DesktopTheme.PRIMARY);
            }
        });
        form.add(loginButton, c);

        // Separador de acceso biométrico y RFID
        c.gridy++;
        c.insets = new Insets(6, 0, 6, 0);
        JLabel altHeading = new JLabel("—  O ingrese con identificación rápida  —", SwingConstants.CENTER);
        altHeading.setFont(new Font("Segoe UI", Font.BOLD, 11));
        altHeading.setForeground(DesktopTheme.MUTED);
        form.add(altHeading, c);

        // Fila de Huella Digital + Reconocimiento Facial
        c.gridy++;
        c.insets = new Insets(2, 0, 6, 0);
        JPanel bioRow = new JPanel(new GridLayout(1, 2, 10, 0));
        bioRow.setOpaque(false);
        styleSecondaryAccessButton(fingerprintBtn);
        styleSecondaryAccessButton(faceBtn);
        bioRow.add(fingerprintBtn);
        bioRow.add(faceBtn);
        form.add(bioRow, c);

        // Botón ancho: Acercar Tarjeta RFID
        c.gridy++;
        c.insets = new Insets(0, 0, 8, 0);
        styleSecondaryAccessButton(rfidBtn);
        rfidBtn.setPreferredSize(new Dimension(100, 38));
        form.add(rfidBtn, c);

        // Retroalimentación
        c.gridy++;
        c.insets = new Insets(2, 0, 0, 0);
        feedback.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        feedback.setForeground(DesktopTheme.AMBER);
        feedback.setHorizontalAlignment(JLabel.CENTER);
        form.add(feedback, c);

        card.add(form, BorderLayout.CENTER);

        JLabel cardFooter = new JLabel("Zona de Operaciones ACME · Biometría & NFC Habilitados", SwingConstants.CENTER);
        cardFooter.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        cardFooter.setForeground(DesktopTheme.MUTED);
        card.add(cardFooter, BorderLayout.SOUTH);

        JPanel splitContent = new JPanel(new GridBagLayout());
        splitContent.setOpaque(false);
        GridBagConstraints sc = new GridBagConstraints();
        sc.gridy = 0;
        sc.anchor = GridBagConstraints.CENTER;
        sc.insets = new Insets(0, 0, 0, 18);
        if (welcomeShowcase != null) {
            splitContent.add(welcomeShowcase, sc);
        }
        sc.gridx = 1;
        sc.insets = new Insets(0, 0, 0, 0);
        splitContent.add(card, sc);

        root.add(splitContent, BorderLayout.CENTER);
        root.add(chaseStrip, BorderLayout.SOUTH);

        setContentPane(root);
        chaseStrip.startAnimation();
        SwingUtilities.invokeLater(email::requestFocusInWindow);
    }

    private JPanel buildSecurityTeamShowcase(int targetCardHeight) {
        int portraitHeight = 468;
        BufferedImage scaledTeam = loadScaledSecurityTeam(portraitHeight);
        if (scaledTeam == null) {
            return null;
        }
        int portraitWidth = scaledTeam.getWidth();

        JPanel panel = DesktopTheme.createGlassCard(new BorderLayout(0, 10), 22);
        panel.setPreferredSize(new Dimension(portraitWidth + 32, targetCardHeight));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 16, 14, 16));

        RoundedPortraitComponent portrait = new RoundedPortraitComponent(scaledTeam, 14);
        panel.add(portrait, BorderLayout.CENTER);

        JLabel caption = new JLabel("SQUAD DE SEGURIDAD SICA · Coyote & Correcaminos", SwingConstants.CENTER);
        caption.setFont(new Font("Segoe UI", Font.BOLD, 11));
        caption.setForeground(DesktopTheme.MUTED);
        caption.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        panel.add(caption, BorderLayout.SOUTH);
        return panel;
    }

    private static BufferedImage loadScaledSecurityTeam(int targetHeight) {
        BufferedImage cached = cachedSecurityTeamScaled;
        if (cached != null && cached.getHeight() == targetHeight) {
            return cached;
        }
        try {
            URL url = LoginFrame.class.getResource("/img/security-team.png");
            if (url == null) {
                return null;
            }
            BufferedImage raw = ImageIO.read(url);
            if (raw == null || raw.getWidth() <= 0 || raw.getHeight() <= 0) {
                return null;
            }
            // Escala estrictamente proporcional (764x1024 -> ancho = alto * 764 / 1024)
            double exactAspect = (double) raw.getWidth() / raw.getHeight();
            int targetWidth = Math.max(1, (int) Math.round(targetHeight * exactAspect));

            BufferedImage scaled = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = scaled.createGraphics();
            try {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.drawImage(raw, 0, 0, targetWidth, targetHeight, null);
            } finally {
                g2.dispose();
            }
            cachedSecurityTeamScaled = scaled;
            return scaled;
        } catch (IOException | RuntimeException ex) {
            LOGGER.log(Level.WARNING, "Could not load /img/security-team.png", ex);
            return null;
        }
    }

    private static final class RoundedPortraitComponent extends JComponent {
        private final BufferedImage image;
        private final int arc;

        private RoundedPortraitComponent(BufferedImage image, int arc) {
            this.image = image;
            this.arc = arc;
            setOpaque(false);
            setPreferredSize(new Dimension(image.getWidth() + 2, image.getHeight() + 2));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

                int drawW = image.getWidth();
                int drawH = image.getHeight();
                int x = Math.max(1, (getWidth() - drawW) / 2);
                int y = Math.max(1, (getHeight() - drawH) / 2);

                RoundRectangle2D.Float frameShape = new RoundRectangle2D.Float(x, y, drawW, drawH, arc, arc);
                Shape prevClip = g2.getClip();
                g2.clip(frameShape);
                g2.drawImage(image, x, y, null);
                g2.setClip(prevClip);

                // Borde fino de 1px en #30363D con esquinas redondeadas
                g2.setColor(PORTRAIT_BORDER);
                g2.setStroke(new BasicStroke(1.0f));
                g2.draw(new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, drawW - 1.0f, drawH - 1.0f, arc, arc));
            } finally {
                g2.dispose();
            }
        }
    }

    private static void styleSecondaryAccessButton(JButton button) {
        button.setOpaque(true);
        button.setFont(new Font("Segoe UI", Font.BOLD, 12));
        button.setBackground(DesktopTheme.PANEL_HOVER_SOLID);
        button.setForeground(DesktopTheme.TEXT);
        button.setFocusPainted(false);
        button.setIconTextGap(8);
        button.setPreferredSize(new Dimension(100, 36));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.putClientProperty(FlatClientProperties.STYLE, "arc: 10");
    }

    private void setBusy(boolean busy, String statusMessage) {
        loginButton.setEnabled(!busy);
        fingerprintBtn.setEnabled(!busy);
        faceBtn.setEnabled(!busy);
        rfidBtn.setEnabled(!busy);
        loginButton.setText(busy ? "Autenticando en SICA…" : "Ingresar al Sistema");
        if (statusMessage != null) {
            feedback.setText(statusMessage);
            feedback.setForeground(DesktopTheme.SKY);
        }
    }

    private void authenticate() {
        SwingValidationHelper.clearHighlights(email, password);
        char[] secret = password.getPassword();
        String address = email.getText().trim();
        try {
            address = InputValidator.validateEmail(address, "email");
        } catch (ValidationException ex) {
            Arrays.fill(secret, '\0');
            SwingValidationHelper.handleValidationException(
                    this, ex, java.util.Map.of("email", email), feedback);
            return;
        }
        if (secret.length == 0) {
            Arrays.fill(secret, '\0');
            SwingValidationHelper.highlightInvalidField(password);
            feedback.setText("El campo Contraseña es obligatorio.");
            feedback.setForeground(DesktopTheme.AMBER);
            SwingValidationHelper.showWarningDialog(this,
                    "El campo Contraseña es obligatorio.", "Validación de datos · SICA");
            return;
        }
        final String validAddress = address;
        setBusy(true, "Verificando credenciales seguras...");
        UiTasks.run(this, "No fue posible iniciar sesión.", () -> {
            try {
                return loginController.autenticar(validAddress, secret);
            } finally {
                Arrays.fill(secret, '\0');
            }
        }, this::finishLogin, message -> {
            setBusy(false, null);
            feedback.setText(message);
            feedback.setForeground(DesktopTheme.RED);
            password.setText("");
        });
    }

    private void openBiometricLogin(BiometricAccessDialog.Mode mode) {
        feedback.setText("Consultando plantillas biométricas activas...");
        feedback.setForeground(DesktopTheme.MUTED);

        UiTasks.run(this, "No se pudieron cargar los usuarios biométricos.", () -> {
            try {
                List<Usuario> users = mode == BiometricAccessDialog.Mode.FINGERPRINT
                        ? loginController.listarUsuariosConHuella()
                        : loginController.listarUsuariosConRostro();
                List<BiometricAccessDialog.EnrolledCandidate> list = new ArrayList<>();
                for (Usuario u : users) {
                    list.add(new BiometricAccessDialog.EnrolledCandidate(u.getEmail(), u.getNombre()));
                }
                return list;
            } catch (RuntimeException ignored) {
                return defaultBiometricPresets(mode);
            }
        }, candidates -> {
            feedback.setText(" ");
            List<BiometricAccessDialog.EnrolledCandidate> effective =
                    candidates.isEmpty() ? defaultBiometricPresets(mode) : candidates;
            Optional<String> scanned = BiometricAccessDialog.showLoginDialog(this, mode, effective);
            scanned.ifPresent(identifier -> {
                setBusy(true, mode == BiometricAccessDialog.Mode.FINGERPRINT
                        ? "Validando huella digital en sica_db..."
                        : "Validando reconocimiento facial en sica_db...");
                UiTasks.run(this, "Fallo en autenticación biométrica.", () ->
                                mode == BiometricAccessDialog.Mode.FINGERPRINT
                                        ? loginController.autenticarPorHuella(identifier)
                                        : loginController.autenticarPorRostro(identifier),
                        this::finishLogin,
                        err -> {
                            setBusy(false, null);
                            feedback.setText(err);
                            feedback.setForeground(DesktopTheme.RED);
                        });
            });
        }, err -> {
            feedback.setText(err);
            feedback.setForeground(DesktopTheme.RED);
        });
    }

    private void openRfidLogin() {
        feedback.setText("Inicializando lector NFC / RFID...");
        feedback.setForeground(DesktopTheme.MUTED);

        UiTasks.run(this, "No se pudieron consultar las tarjetas RFID.", () -> {
            try {
                List<Usuario> users = loginController.listarUsuariosConTarjetaRfid();
                List<RfidReaderSimulatorDialog.CardPreset> presets = new ArrayList<>();
                for (Usuario u : users) {
                    String role = u.getRol() == null ? "" : " · " + u.getRol().getNombreRol();
                    presets.add(new RfidReaderSimulatorDialog.CardPreset(
                            u.getCodigoTarjetaRfid(), u.getNombre() + role));
                }
                return presets;
            } catch (RuntimeException ignored) {
                return defaultRfidPresets();
            }
        }, presets -> {
            feedback.setText(" ");
            List<RfidReaderSimulatorDialog.CardPreset> effective =
                    presets.isEmpty() ? defaultRfidPresets() : presets;
            Optional<String> scannedCard = RfidReaderSimulatorDialog.showDialog(
                    this,
                    "Inicio de Sesión por Tarjeta RFID",
                    "Seleccione una tarjeta rápida o ingrese su código para autenticar en SICA.",
                    effective,
                    null
            );
            scannedCard.ifPresent(code -> {
                setBusy(true, "Validando tarjeta " + code + " en sica_db...");
                UiTasks.run(this, "No fue posible iniciar sesión con tarjeta RFID.",
                        () -> loginController.autenticarPorRfid(code),
                        this::finishLogin,
                        err -> {
                            setBusy(false, null);
                            feedback.setText(err);
                            feedback.setForeground(DesktopTheme.RED);
                        });
            });
        }, err -> {
            feedback.setText(err);
            feedback.setForeground(DesktopTheme.RED);
        });
    }

    private static List<BiometricAccessDialog.EnrolledCandidate> defaultBiometricPresets(
            BiometricAccessDialog.Mode mode) {
        if (mode == BiometricAccessDialog.Mode.FINGERPRINT) {
            return List.of(
                    new BiometricAccessDialog.EnrolledCandidate("admin@acme.com", "Administrador General SICA"),
                    new BiometricAccessDialog.EnrolledCandidate("rrhh@acme.com", "Directora RRHH Valentina Ríos"),
                    new BiometricAccessDialog.EnrolledCandidate("supervisor@acme.com", "Supervisor Andrés Ramirez"),
                    new BiometricAccessDialog.EnrolledCandidate("guarda@acme.com", "Guarda Mateo Benítez")
            );
        }
        return List.of(
                new BiometricAccessDialog.EnrolledCandidate("admin@acme.com", "Administrador General SICA"),
                new BiometricAccessDialog.EnrolledCandidate("rrhh@acme.com", "Directora RRHH Valentina Ríos"),
                new BiometricAccessDialog.EnrolledCandidate("supervisor@acme.com", "Supervisor Andrés Ramirez"),
                new BiometricAccessDialog.EnrolledCandidate("funcionario@acme.com", "Funcionario Laura Restrepo")
        );
    }

    private static List<RfidReaderSimulatorDialog.CardPreset> defaultRfidPresets() {
        return List.of(
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-001", "Administrador General · Superusuario"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-005", "Valentina Ríos · Recursos Humanos"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-002", "Andrés Ramirez · Supervisor"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-003", "Mateo Benítez · Guarda de Seguridad"),
                new RfidReaderSimulatorDialog.CardPreset("ACME-CARD-004", "Laura Restrepo · Funcionario")
        );
    }

    private void finishLogin(LoginResponse response) {
        if (!response.isAutenticado()) {
            setBusy(false, null);
            feedback.setText(response.getMensaje());
            feedback.setForeground(DesktopTheme.RED);
            password.setText("");
            return;
        }
        handedOff = true;
        chaseStrip.stopAnimation();
        new MainFrame(container).setVisible(true);
        dispose();
    }
}
