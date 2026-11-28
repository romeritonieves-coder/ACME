package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.MainController;
import com.acme.sica.controller.MainController.Module;
import com.acme.sica.security.SessionManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ventana principal de la plataforma SICA con la temática "ACME Desert Command".
 * Renderiza el fondo temático /img/acme-canyon-bg.png con oscurecimiento para contraste óptimo,
 * sidebar estilizada con logo de ACME, indicador lateral activo (#EA580C) y badge de solicitudes pendientes.
 */
public final class MainFrame extends JFrame {
    private final SicaApplicationContext context;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardLayout);
    private final Map<String, JPanel> panels = new LinkedHashMap<>();
    private final Map<String, Module> modules = new LinkedHashMap<>();
    private final Map<String, JButton> navigationButtons = new LinkedHashMap<>();
    private final JLabel connectionLabel = new JLabel("●  Verificando BD");
    private JPanel activePanel;
    private String activeModuleId;
    private Long pendingApprovalsCount = 0L;
    private boolean loggingOut;

    public MainFrame(SicaApplicationContext context) {
        super("SICA | ACME Desert Command · Control Integrado de Acceso");
        this.context = context;
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1160, 760));
        setSize(1380, 880);
        setLocationRelativeTo(null);
        buildPanels();
        buildNavigation();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                stopPanels();
                rootBackground().close();
                if (loggingOut) {
                    new LoginFrame(context).setVisible(true);
                } else {
                    context.close();
                }
            }
        });
        if (!modules.isEmpty()) {
            showModule(modules.keySet().iterator().next());
        }
    }

    private void buildPanels() {
        addPanel("inicio", new DashboardPanel(context, this::showModule, this::updateConnectionStatus, this::updateApprovalsBadge));
        addPanel("portería", new PorteriaPanel(context));
        addPanel("aprobaciones", new AprobacionesPanel(context));
        addPanel("personas", new PersonasPanel(context));
        addPanel("empresas", new EmpresasPanel(context));
        addPanel("incidentes", new IncidentesPanel(context));
        addPanel("evacuación", new EvacuacionPanel(context));
        addPanel("auditoría", new AuditoriaPanel(context));
    }

    private void addPanel(String id, JPanel panel) {
        panel.setOpaque(false);
        panels.put(id, panel);
        cards.add(panel, id);
    }

    private void buildNavigation() {
        SvgBackgroundPanel root = new SvgBackgroundPanel(new BorderLayout(), "/img/acme-canyon-bg.png");
        root.add(buildSidebar(), BorderLayout.WEST);

        JPanel content = new JPanel(new BorderLayout());
        content.setOpaque(false);
        content.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // Header Superior
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));

        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new javax.swing.BoxLayout(titleBlock, javax.swing.BoxLayout.Y_AXIS));

        JLabel workspaceTitle = DesktopTheme.title("ACME · DESERT COMMAND");
        workspaceTitle.setFont(new Font("Segoe UI", Font.BOLD, 22));
        workspaceTitle.setForeground(DesktopTheme.TEXT);
        workspaceTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));

        JLabel tagline = new JLabel("Control centralizado de accesos, visitantes y seguridad corporativa.");
        tagline.setForeground(DesktopTheme.MUTED);
        tagline.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        titleBlock.add(workspaceTitle);
        titleBlock.add(tagline);
        header.add(titleBlock, BorderLayout.WEST);

        // Session Info Badge
        JPanel sessionInfo = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 0));
        sessionInfo.setOpaque(false);

        com.acme.sica.model.Usuario user = SessionManager.getInstance().getCurrentUser();
        JLabel avatar = new AvatarLabel(initials(user == null ? null : user.getNombre()));

        JLabel name = new JLabel(user == null ? "Usuario" : user.getNombre());
        name.setFont(new Font("Segoe UI", Font.BOLD, 13));
        name.setForeground(DesktopTheme.TEXT);

        JLabel role = new JLabel(SessionManager.getInstance().getCurrentRole() == null
                ? "Sin rol" : SessionManager.getInstance().getCurrentRole());
        role.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 12");
        role.setOpaque(true);
        role.setBackground(new Color(20, 31, 54));
        role.setForeground(DesktopTheme.SECONDARY);
        role.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(6, 182, 212, 80), 1, true),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
        ));

        connectionLabel.setForeground(DesktopTheme.MUTED);
        connectionLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        JLabel active = new JLabel("●  Sistema en línea");
        active.setForeground(DesktopTheme.GREEN);
        active.setFont(new Font("Segoe UI", Font.BOLD, 12));

        sessionInfo.add(avatar);
        sessionInfo.add(name);
        sessionInfo.add(role);
        sessionInfo.add(active);
        sessionInfo.add(connectionLabel);
        header.add(sessionInfo, BorderLayout.EAST);

        content.add(header, BorderLayout.NORTH);

        cards.setOpaque(false);
        content.add(cards, BorderLayout.CENTER);
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(DesktopTheme.SIDEBAR);
        sidebar.setPreferredSize(new Dimension(256, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, DesktopTheme.BORDER),
                BorderFactory.createEmptyBorder(22, 16, 18, 16)));

        JPanel top = new JPanel(new BorderLayout(0, 22));
        top.setOpaque(false);

        // Logo ACME y Títulos
        JPanel logoHeader = new JPanel(new BorderLayout(0, 10));
        logoHeader.setOpaque(false);
        logoHeader.add(DesktopTheme.logoBadge(220, 68), BorderLayout.NORTH);

        JPanel brandText = new JPanel();
        brandText.setOpaque(false);
        brandText.setLayout(new javax.swing.BoxLayout(brandText, javax.swing.BoxLayout.Y_AXIS));

        JLabel brand = new JLabel("SICA COMMAND");
        brand.setForeground(DesktopTheme.TEXT);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 15));

        JLabel description = new JLabel("<html>Control de Acceso Complejo ACME<br><span style='color:#EA580C;'>Zona Coyote & Correcaminos</span></html>");
        description.setForeground(DesktopTheme.MUTED);
        description.setFont(new Font("Segoe UI", Font.PLAIN, 10));

        brandText.add(brand);
        brandText.add(javax.swing.Box.createVerticalStrut(2));
        brandText.add(description);
        logoHeader.add(brandText, BorderLayout.CENTER);
        top.add(logoHeader, BorderLayout.NORTH);

        // Menú de Navegación
        JPanel menu = new JPanel();
        menu.setOpaque(false);
        menu.setLayout(new javax.swing.BoxLayout(menu, javax.swing.BoxLayout.Y_AXIS));

        for (Module module : new MainController().visibleModules()) {
            modules.put(module.id(), module);
            JButton button = new JButton(formatButtonText(module.id(), module.icon(), module.label()));
            button.setHorizontalAlignment(JButton.LEFT);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
            button.setBackground(sidebar.getBackground());
            button.setForeground(DesktopTheme.MUTED);
            button.setFont(new Font("Segoe UI", Font.BOLD, 12));
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createEmptyBorder(1, 0, 1, 0),
                    BorderFactory.createEmptyBorder(10, 14, 10, 8)));
            button.setFocusPainted(false);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.addActionListener(event -> showModule(module.id()));
            navigationButtons.put(module.id(), button);
            menu.add(button);
            menu.add(javax.swing.Box.createVerticalStrut(4));
        }

        top.add(menu, BorderLayout.CENTER);
        sidebar.add(top, BorderLayout.NORTH);

        // Footer Sidebar: Cerrar Sesión
        JPanel sidebarFooter = new JPanel(new BorderLayout(0, 8));
        sidebarFooter.setOpaque(false);

        JButton logout = new JButton("↪  Cerrar sesión");
        logout.setHorizontalAlignment(JButton.LEFT);
        logout.setForeground(new Color(248, 113, 113));
        logout.setFont(new Font("Segoe UI", Font.BOLD, 12));
        logout.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(239, 68, 68, 40), 1, true),
                BorderFactory.createEmptyBorder(10, 14, 10, 8)
        ));
        logout.setBackground(new Color(15, 23, 42));
        logout.setFocusPainted(false);
        logout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logout.addActionListener(event -> logout());

        JLabel version = new JLabel("ACME Command v2.0 · SICA");
        version.setForeground(DesktopTheme.MUTED);
        version.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        version.setBorder(BorderFactory.createEmptyBorder(2, 6, 0, 0));

        sidebarFooter.add(logout, BorderLayout.NORTH);
        sidebarFooter.add(version, BorderLayout.SOUTH);
        sidebar.add(sidebarFooter, BorderLayout.SOUTH);

        return sidebar;
    }

    private String formatButtonText(String moduleId, String icon, String label) {
        if ("aprobaciones".equals(moduleId) && pendingApprovalsCount != null && pendingApprovalsCount > 0) {
            return "<html>" + icon + "   " + label + " &nbsp;<span style='background-color:#EA580C; color:#ffffff; font-size:10px; font-weight:bold; padding:1px 5px;'>&nbsp;"
                    + pendingApprovalsCount + "&nbsp;</span></html>";
        }
        return icon + "   " + label;
    }

    public void updateApprovalsBadge(Long count) {
        this.pendingApprovalsCount = count == null ? 0L : count;
        JButton button = navigationButtons.get("aprobaciones");
        Module module = modules.get("aprobaciones");
        if (button != null && module != null) {
            button.setText(formatButtonText("aprobaciones", module.icon(), module.label()));
        }
    }

    private void showModule(String id) {
        if (!modules.containsKey(id) || !panels.containsKey(id)) {
            return;
        }
        if (activePanel instanceof DesktopPanel lifecycle) {
            lifecycle.onDeactivate();
        }
        cardLayout.show(cards, id);
        activePanel = panels.get(id);
        activeModuleId = id;

        // Estilizar botones de navegación con barra lateral naranja (#EA580C) e indicador visual activo
        navigationButtons.forEach((moduleId, button) -> {
            boolean selected = moduleId.equals(id);
            button.setBackground(selected ? new Color(234, 88, 12, 45) : DesktopTheme.SIDEBAR);
            button.setForeground(selected ? DesktopTheme.TEXT : DesktopTheme.MUTED);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, selected ? 4 : 0, 0, 0,
                            selected ? DesktopTheme.PRIMARY : DesktopTheme.SIDEBAR),
                    BorderFactory.createEmptyBorder(10, selected ? 10 : 14, 10, 8)));
        });

        if (activePanel instanceof DesktopPanel lifecycle) {
            lifecycle.onActivate();
        }
    }

    private void updateConnectionStatus(boolean connected) {
        connectionLabel.setText(connected ? "●  Base de datos conectada" : "●  Sin conexión a BD");
        connectionLabel.setForeground(connected ? DesktopTheme.GREEN : DesktopTheme.RED);
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) {
            return "U";
        }
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String second = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + second).toUpperCase(java.util.Locale.ROOT);
    }

    private void logout() {
        loggingOut = true;
        SessionManager.getInstance().endSession();
        dispose();
    }

    private void stopPanels() {
        panels.values().stream().filter(DesktopPanel.class::isInstance)
                .map(DesktopPanel.class::cast).forEach(DesktopPanel::close);
    }

    private SvgBackgroundPanel rootBackground() {
        return (SvgBackgroundPanel) getContentPane();
    }

    private static final class AvatarLabel extends JLabel {
        private AvatarLabel(String initials) {
            super(initials, JLabel.CENTER);
            setForeground(DesktopTheme.TEXT);
            setFont(getFont().deriveFont(java.awt.Font.BOLD, 12f));
            setPreferredSize(new Dimension(34, 34));
        }

        @Override
        protected void paintComponent(java.awt.Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(new Color(234, 88, 12, 50));
                g.fillOval(1, 1, getWidth() - 3, getHeight() - 3);
                g.setColor(DesktopTheme.PRIMARY);
                g.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
            } finally {
                g.dispose();
            }
            super.paintComponent(graphics);
        }
    }
}
