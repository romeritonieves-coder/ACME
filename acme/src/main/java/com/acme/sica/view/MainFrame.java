package com.acme.sica.view;

import com.acme.sica.SicaApplication;
import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.MainController;
import com.acme.sica.controller.MainController.Module;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.security.SessionManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Ventana principal de la plataforma SICA con estética "Desert Command":
 * fondo desértico persistente, Sidebar translúcido libre de artefactos con el nuevo
 * emblema vectorial Coyote & Correcaminos, transición suave fade-in (~180ms) y pulso en vivo.
 */
public final class MainFrame extends JFrame {
    private final AppContainer container;
    private final CardLayout cardLayout = new CardLayout();
    private final FadeTransitionPanel cards = new FadeTransitionPanel(cardLayout);
    private final Map<String, JPanel> panels = new LinkedHashMap<>();
    private final Map<String, Module> modules = new LinkedHashMap<>();
    private final Map<String, SidebarNavButton> navigationButtons = new LinkedHashMap<>();
    private final DesktopTheme.LivePulseBadge liveStatusBadge =
            new DesktopTheme.LivePulseBadge("Sistema en línea · Verificando BD");
    private SidebarNavButton logoutButton;
    private JPanel activePanel;
    private Long pendingApprovalsCount = 0L;
    private boolean loggingOut;

    public MainFrame(SicaApplicationContext context) {
        this(context.appContainer());
    }

    public MainFrame(AppContainer container) {
        super("SICA | ACME · Control Integrado de Acceso");
        this.container = container;
        Image windowIcon = SicaApplication.loadOfficialAppIcon();
        if (windowIcon != null) {
            setIconImage(windowIcon);
            setIconImages(DesktopTheme.windowIconSizes());
        }
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        configureWindowBounds();
        buildPanels();
        buildNavigation();
        liveStatusBadge.startPulse();
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                cards.stopFade();
                liveStatusBadge.stopPulse();
                navigationButtons.values().forEach(SidebarNavButton::stopAnimations);
                if (logoutButton != null) {
                    logoutButton.stopAnimations();
                }
                stopPanels();
                rootBackground().close();
                if (loggingOut) {
                    new LoginFrame(container).setVisible(true);
                } else {
                    container.close();
                }
            }
        });
        if (!modules.isEmpty()) {
            showModule(modules.keySet().iterator().next());
        }
    }

    private void configureWindowBounds() {
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int minW = Math.min(1120, Math.max(960, usable.width - 40));
        int minH = Math.min(700, Math.max(620, usable.height - 40));
        setMinimumSize(new Dimension(minW, minH));

        int prefW = Math.min(1380, usable.width - 24);
        int prefH = Math.min(860, usable.height - 24);
        setSize(Math.max(minW, prefW), Math.max(minH, prefH));
        setLocationRelativeTo(null);
    }

    private void buildPanels() {
        addPanel("inicio", new DashboardPanel(
                container, this::showModule, this::updateConnectionStatus, this::updateApprovalsBadge));
        addPanel("portería", new PorteriaPanel(container));
        addPanel("aprobaciones", new AprobacionesPanel(container));
        addPanel("usuarios", new UsuariosPanel(container));
        addPanel("personas", new PersonasPanel(container));
        addPanel("empresas", new EmpresasPanel(container));
        addPanel("incidentes", new IncidentesPanel(container));
        addPanel("evacuación", new EvacuacionPanel(container));
        addPanel("auditoría", new AuditoriaPanel(container));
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
        content.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 11, 0));

        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));

        JLabel workspaceTitle = DesktopTheme.title("Centro de Comando Operativo");
        workspaceTitle.setFont(new Font("Segoe UI", Font.BOLD, 20));
        workspaceTitle.setForeground(DesktopTheme.TEXT);
        workspaceTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));

        JLabel tagline = new JLabel("Control centralizado de accesos, biometría corporativa y telemetría en tiempo real.");
        tagline.setForeground(DesktopTheme.MUTED);
        tagline.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        titleBlock.add(workspaceTitle);
        titleBlock.add(tagline);
        header.add(titleBlock, BorderLayout.WEST);

        JPanel sessionInfo = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 2));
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
        role.setBackground(DesktopTheme.PANEL_SOLID);
        role.setForeground(DesktopTheme.SAND_GOLD);
        role.setFont(new Font("Segoe UI", Font.BOLD, 11));
        role.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE6, 0xA1, 0x5C, 95), 1, true),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)
        ));

        sessionInfo.add(avatar);
        sessionInfo.add(name);
        sessionInfo.add(role);
        sessionInfo.add(liveStatusBadge);
        header.add(sessionInfo, BorderLayout.EAST);

        content.add(header, BorderLayout.NORTH);
        content.add(cards, BorderLayout.CENTER);
        root.add(content, BorderLayout.CENTER);
        setContentPane(root);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout(0, 14)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setColor(DesktopTheme.SIDEBAR);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        sidebar.setOpaque(false);
        sidebar.setPreferredSize(new Dimension(254, 0));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, DesktopTheme.SIDEBAR_BORDER),
                BorderFactory.createEmptyBorder(16, 14, 15, 14)));

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setOpaque(false);

        JPanel logoHeader = new JPanel(new BorderLayout());
        logoHeader.setOpaque(false);
        logoHeader.add(DesktopTheme.corporateLogo(185, new Insets(6, 10, 12, 10)), BorderLayout.CENTER);
        logoHeader.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(230, 161, 92, 48)));
        top.add(logoHeader, BorderLayout.NORTH);

        JPanel menu = new JPanel();
        menu.setOpaque(false);
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));

        for (Module module : new MainController().visibleModules()) {
            modules.put(module.id(), module);
            SidebarNavButton button = new SidebarNavButton(
                    module.label(),
                    VectorIcons.kindForModule(module.id()),
                    DesktopTheme.PRIMARY,
                    false
            );
            if ("aprobaciones".equals(module.id()) && pendingApprovalsCount != null && pendingApprovalsCount > 0) {
                button.setBadgeCount(pendingApprovalsCount);
            }
            button.addActionListener(event -> showModule(module.id()));
            navigationButtons.put(module.id(), button);
            menu.add(button);
            menu.add(Box.createVerticalStrut(4));
        }

        top.add(menu, BorderLayout.CENTER);
        sidebar.add(top, BorderLayout.NORTH);

        JPanel sidebarFooter = new JPanel(new BorderLayout(0, 8));
        sidebarFooter.setOpaque(false);

        logoutButton = new SidebarNavButton(
                "Cerrar sesión",
                VectorIcons.Kind.LOGOUT,
                DesktopTheme.RED,
                true
        );
        logoutButton.addActionListener(event -> logout());

        JLabel version = new JLabel("ACME Command v3.0 · Desert Glass");
        version.setForeground(DesktopTheme.MUTED);
        version.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        version.setBorder(BorderFactory.createEmptyBorder(2, 6, 0, 0));

        sidebarFooter.add(logoutButton, BorderLayout.NORTH);
        sidebarFooter.add(version, BorderLayout.SOUTH);
        sidebar.add(sidebarFooter, BorderLayout.SOUTH);

        return sidebar;
    }

    public void updateApprovalsBadge(Long count) {
        this.pendingApprovalsCount = count == null ? 0L : count;
        SidebarNavButton button = navigationButtons.get("aprobaciones");
        if (button != null) {
            button.setBadgeCount(this.pendingApprovalsCount);
        }
    }

    private void showModule(String id) {
        if (!modules.containsKey(id) || !panels.containsKey(id)) {
            ToastNotification.show(this, "Módulo restringido para su rol actual", ToastNotification.Type.WARNING);
            return;
        }
        JPanel nextPanel = panels.get(id);
        boolean changing = (activePanel != null && activePanel != nextPanel);
        if (activePanel instanceof DesktopPanel lifecycle && activePanel != nextPanel) {
            lifecycle.onDeactivate();
        }
        cardLayout.show(cards, id);
        activePanel = nextPanel;

        navigationButtons.forEach((moduleId, button) -> button.setActive(moduleId.equals(id)));

        if (changing) {
            cards.triggerFadeIn();
        }
        if (activePanel instanceof DesktopPanel lifecycle) {
            lifecycle.onActivate();
        }
    }

    private void updateConnectionStatus(boolean connected) {
        liveStatusBadge.setStatus(
                connected,
                connected
                        ? "Sistema en línea · Base de datos conectada"
                        : "Sistema en línea · Sin conexión a BD"
        );
    }

    private String initials(String name) {
        if (name == null || name.isBlank()) {
            return "U";
        }
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String second = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + second).toUpperCase(Locale.ROOT);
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

    /**
     * Contenedor de módulos con transición suave fade-in (~180ms a 60 FPS) al alternar vistas.
     */
    private static final class FadeTransitionPanel extends JPanel {
        private static final long FADE_NANOS = 180_000_000L;
        private final Timer fadeTimer;
        private long startNanos;
        private float alpha = 1.0f;

        private FadeTransitionPanel(CardLayout layout) {
            super(layout);
            setOpaque(false);
            this.fadeTimer = new Timer(16, e -> {
                double raw = (System.nanoTime() - startNanos) / (double) FADE_NANOS;
                if (raw >= 1.0) {
                    alpha = 1.0f;
                    ((Timer) e.getSource()).stop();
                } else {
                    double eased = 1.0 - Math.pow(1.0 - Math.max(0.0, raw), 2.5);
                    alpha = (float) (0.22 + 0.78 * eased);
                }
                repaint();
            });
            this.fadeTimer.setCoalesce(true);
        }

        private void triggerFadeIn() {
            startNanos = System.nanoTime();
            alpha = 0.22f;
            if (!fadeTimer.isRunning()) {
                fadeTimer.start();
            }
            repaint();
        }

        private void stopFade() {
            fadeTimer.stop();
            alpha = 1.0f;
        }

        @Override
        public void removeNotify() {
            stopFade();
            super.removeNotify();
        }

        @Override
        public void paint(Graphics g) {
            if (alpha >= 0.995f) {
                super.paint(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));
                super.paint(g2);
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Botón del Sidebar con indicador vertical luminoso en la pestaña activa y transición hover a 60 FPS.
     */
    private static final class SidebarNavButton extends JButton {
        private final Color accentColor;
        private final boolean dangerStyle;
        private final Timer hoverTimer;
        private boolean active;
        private boolean hovered;
        private float hoverProgress = 0f;
        private long badgeCount = 0L;

        private SidebarNavButton(String label, VectorIcons.Kind iconKind, Color accentColor, boolean dangerStyle) {
            super(label, VectorIcons.of(iconKind, 17));
            this.accentColor = accentColor;
            this.dangerStyle = dangerStyle;

            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(12);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            setPreferredSize(new Dimension(224, 42));
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setOpaque(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 12));
            updateForeground();

            this.hoverTimer = new Timer(16, e -> {
                float target = hovered ? 1f : 0f;
                float delta = 0.16f;
                if (Math.abs(hoverProgress - target) <= delta) {
                    hoverProgress = target;
                    ((Timer) e.getSource()).stop();
                } else {
                    hoverProgress += hovered ? delta : -delta;
                }
                updateForeground();
                repaint();
            });
            this.hoverTimer.setCoalesce(true);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    if (!hoverTimer.isRunning()) {
                        hoverTimer.start();
                    }
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    if (!hoverTimer.isRunning()) {
                        hoverTimer.start();
                    }
                }
            });
        }

        private void setActive(boolean active) {
            this.active = active;
            updateForeground();
            repaint();
        }

        private void setBadgeCount(long count) {
            this.badgeCount = Math.max(0L, count);
            setBorder(BorderFactory.createEmptyBorder(8, 16, 8, this.badgeCount > 0 ? 40 : 12));
            repaint();
        }

        private void updateForeground() {
            if (dangerStyle) {
                setForeground(DesktopTheme.blend(new Color(248, 113, 113), DesktopTheme.TEXT, hoverProgress * 0.6f));
            } else if (active) {
                setForeground(DesktopTheme.TEXT);
            } else {
                setForeground(DesktopTheme.blend(DesktopTheme.MUTED, DesktopTheme.TEXT, hoverProgress));
            }
        }

        private void stopAnimations() {
            hoverTimer.stop();
            hoverProgress = 0f;
            hovered = false;
        }

        @Override
        public void removeNotify() {
            stopAnimations();
            super.removeNotify();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();

                if (active) {
                    g2.setPaint(new GradientPaint(
                            0f, 0f, new Color(0xD9, 0x5D, 0x39, 68),
                            w, 0f, new Color(0x26, 0x24, 0x36, 42)
                    ));
                    g2.fill(new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 11, 11));

                    // Halo e indicador vertical luminoso en la pestaña activa
                    g2.setColor(new Color(0xEA, 0x6F, 0x47, 90));
                    g2.fill(new RoundRectangle2D.Float(0, 3, 8, h - 6, 8, 8));
                    g2.setPaint(new GradientPaint(0f, 4f, DesktopTheme.PRIMARY_HOVER, 0f, h - 4f, DesktopTheme.SAND_GOLD));
                    g2.fill(new RoundRectangle2D.Float(1.5f, 5f, 4f, h - 10f, 4f, 4f));

                    Color border = DesktopTheme.blend(
                            new Color(0xD9, 0x5D, 0x39, 135), DesktopTheme.SAND_GOLD, hoverProgress * 0.6f);
                    g2.setColor(border);
                    g2.setStroke(new BasicStroke(1.1f));
                    g2.draw(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 11, 11));
                } else if (dangerStyle || hoverProgress > 0.01f) {
                    int baseAlpha = dangerStyle ? 22 : 0;
                    int hoverAlpha = Math.round((dangerStyle ? 42 : 34) * hoverProgress);
                    g2.setColor(new Color(
                            accentColor.getRed(), accentColor.getGreen(), accentColor.getBlue(),
                            baseAlpha + hoverAlpha));
                    g2.fill(new RoundRectangle2D.Float(1, 1, w - 2, h - 2, 11, 11));

                    int borderAlpha = dangerStyle
                            ? Math.round(55 + 140 * hoverProgress)
                            : Math.round(145 * hoverProgress);
                    g2.setColor(new Color(
                            accentColor.getRed(), accentColor.getGreen(), accentColor.getBlue(), borderAlpha));
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.draw(new RoundRectangle2D.Float(1, 1, w - 3, h - 3, 11, 11));
                }

                super.paintComponent(g);

                if (badgeCount > 0) {
                    String countText = badgeCount > 99 ? "99+" : String.valueOf(badgeCount);
                    Font badgeFont = new Font("Segoe UI", Font.BOLD, 10);
                    g2.setFont(badgeFont);
                    FontMetrics fm = g2.getFontMetrics();
                    int pillW = Math.max(20, fm.stringWidth(countText) + 12);
                    int pillH = 18;
                    int pillX = w - pillW - 10;
                    int pillY = (h - pillH) / 2;

                    g2.setColor(DesktopTheme.PRIMARY);
                    g2.fill(new RoundRectangle2D.Float(pillX, pillY, pillW, pillH, pillH, pillH));

                    g2.setColor(DesktopTheme.TEXT);
                    int tx = pillX + (pillW - fm.stringWidth(countText)) / 2;
                    int ty = pillY + ((pillH - fm.getHeight()) / 2) + fm.getAscent();
                    g2.drawString(countText, tx, ty);
                }
            } finally {
                g2.dispose();
            }
        }
    }

    private static final class AvatarLabel extends JLabel {
        private AvatarLabel(String initials) {
            super(initials, JLabel.CENTER);
            setOpaque(false);
            setForeground(DesktopTheme.TEXT);
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setPreferredSize(new Dimension(34, 34));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(new Color(0xD9, 0x5D, 0x39, 52));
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
