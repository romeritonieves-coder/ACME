package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.LoginController;
import com.acme.sica.dto.LoginResponse;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Arrays;

/**
 * Pantalla de inicio de sesión de SICA con estilo Desert Command.
 * Utiliza /img/acme-login-bg.png con tarjeta glassmorphism centrada y redondeada.
 */
public final class LoginFrame extends JFrame {
    private final SicaApplicationContext context;
    private final JTextField email = new JTextField(24);
    private final JPasswordField password = new JPasswordField(24);
    private final JButton loginButton = new JButton("Ingresar al Sistema");
    private final JLabel feedback = new JLabel(" ");
    private boolean handedOff;

    public LoginFrame(SicaApplicationContext context) {
        super("SICA | ACME Desert Command");
        this.context = context;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(680, 620));
        setSize(780, 680);
        setResizable(false);
        setLocationRelativeTo(null);
        buildUi();
        loginButton.addActionListener(event -> authenticate());
        password.addActionListener(event -> authenticate());
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                if (getContentPane() instanceof SvgBackgroundPanel background) {
                    background.close();
                }
                if (!handedOff) {
                    context.close();
                }
            }
        });
    }

    private void buildUi() {
        SvgBackgroundPanel root = new SvgBackgroundPanel(new GridBagLayout(), "/img/acme-login-bg.png");
        root.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        // Tarjeta de login centrada, redondeada y semitransparente (Glassmorphism sutil)
        JPanel card = DesktopTheme.createGlassCard(new BorderLayout(0, 16), 22);
        card.setPreferredSize(new Dimension(440, 520));
        card.setBorder(BorderFactory.createEmptyBorder(28, 36, 28, 36));

        // Header de la tarjeta con Logo ACME
        JPanel headerPanel = new JPanel();
        headerPanel.setOpaque(false);
        headerPanel.setLayout(new javax.swing.BoxLayout(headerPanel, javax.swing.BoxLayout.Y_AXIS));

        JPanel badgeWrapper = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
        badgeWrapper.setOpaque(false);
        badgeWrapper.add(DesktopTheme.logoBadge(250, 70));
        headerPanel.add(badgeWrapper);
        headerPanel.add(javax.swing.Box.createVerticalStrut(14));

        JLabel title = new JLabel("DESERT COMMAND", SwingConstants.CENTER);
        title.setAlignmentX(CENTER_ALIGNMENT);
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(DesktopTheme.TEXT);

        JLabel subtitle = new JLabel("Sistema Integrado de Control de Acceso (SICA)", SwingConstants.CENTER);
        subtitle.setAlignmentX(CENTER_ALIGNMENT);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setForeground(DesktopTheme.MUTED);

        headerPanel.add(title);
        headerPanel.add(javax.swing.Box.createVerticalStrut(4));
        headerPanel.add(subtitle);
        card.add(headerPanel, BorderLayout.NORTH);

        // Formulario central
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1.0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(6, 0, 4, 0);

        JLabel emailLabel = new JLabel("Correo electrónico corporativo");
        emailLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        emailLabel.setForeground(DesktopTheme.TEXT);
        form.add(emailLabel, c);

        c.gridy++;
        email.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 10; margin: 4,8,4,8");
        email.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT, "ej. coyote@acme.corp");
        email.setBackground(new java.awt.Color(11, 18, 32));
        email.setForeground(DesktopTheme.TEXT);
        email.setCaretColor(DesktopTheme.PRIMARY);
        form.add(email, c);

        c.gridy++;
        c.insets = new Insets(10, 0, 4, 0);
        JLabel passLabel = new JLabel("Contraseña de acceso");
        passLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        passLabel.setForeground(DesktopTheme.TEXT);
        form.add(passLabel, c);

        c.gridy++;
        c.insets = new Insets(4, 0, 16, 0);
        password.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 10; margin: 4,8,4,8; showRevealButton: true");
        password.putClientProperty(com.formdev.flatlaf.FlatClientProperties.PLACEHOLDER_TEXT, "••••••••••••");
        password.setBackground(new java.awt.Color(11, 18, 32));
        password.setForeground(DesktopTheme.TEXT);
        password.setCaretColor(DesktopTheme.PRIMARY);
        form.add(password, c);

        c.gridy++;
        c.insets = new Insets(4, 0, 10, 0);
        loginButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        loginButton.setPreferredSize(new Dimension(100, 42));
        loginButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        DesktopTheme.setButtonColor(loginButton, DesktopTheme.PRIMARY);
        form.add(loginButton, c);

        c.gridy++;
        c.insets = new Insets(0, 0, 0, 0);
        feedback.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        feedback.setForeground(DesktopTheme.AMBER);
        feedback.setHorizontalAlignment(JLabel.CENTER);
        form.add(feedback, c);

        card.add(form, BorderLayout.CENTER);

        // Footer dentro de la tarjeta
        JLabel cardFooter = new JLabel("Zona de Operaciones ACME · Seguridad Nivel 4", SwingConstants.CENTER);
        cardFooter.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        cardFooter.setForeground(new java.awt.Color(100, 116, 139));
        card.add(cardFooter, BorderLayout.SOUTH);

        root.add(card, new GridBagConstraints());
        setContentPane(root);
        SwingUtilities.invokeLater(email::requestFocusInWindow);
    }

    private void authenticate() {
        char[] secret = password.getPassword();
        String address = email.getText().trim();
        if (address.isBlank() || secret.length == 0) {
            Arrays.fill(secret, '\0');
            feedback.setText("Ingrese correo y contraseña.");
            feedback.setForeground(DesktopTheme.AMBER);
            return;
        }
        loginButton.setEnabled(false);
        loginButton.setText("Autenticando en SICA…");
        feedback.setText("Verificando credenciales seguras...");
        feedback.setForeground(DesktopTheme.SECONDARY);
        UiTasks.run(this, "No fue posible iniciar sesión.", () -> {
            try {
                return new LoginController(context).autenticar(address, secret);
            } finally {
                Arrays.fill(secret, '\0');
            }
        }, this::finishLogin, message -> {
            feedback.setText(message);
            feedback.setForeground(DesktopTheme.RED);
            loginButton.setEnabled(true);
            loginButton.setText("Ingresar al Sistema");
            password.setText("");
        });
    }

    private void finishLogin(LoginResponse response) {
        if (!response.isAutenticado()) {
            feedback.setText(response.getMensaje());
            feedback.setForeground(DesktopTheme.RED);
            password.setText("");
            loginButton.setEnabled(true);
            loginButton.setText("Ingresar al Sistema");
            return;
        }
        handedOff = true;
        new MainFrame(context).setVisible(true);
        dispose();
    }
}
