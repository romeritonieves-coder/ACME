package com.acme.sica.view.components;

import com.acme.sica.view.ChaseAnimationPanel;
import com.acme.sica.view.DesktopTheme;
import com.acme.sica.view.VectorIcons;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Banner ejecutivo de bienvenida con arte vectorial Java2D y animación en vivo
 * del Coyote persiguiendo al Correcaminos sobre la carretera del cañón desértico.
 */
public final class DesertHeroBanner extends JPanel {
    private static final DateTimeFormatter CLOCK_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM yyyy  ·  HH:mm:ss", new Locale("es", "CO"));

    private static final Color DUSK_TOP = new Color(42, 33, 54, 194);
    private static final Color DUSK_BOTTOM = new Color(24, 23, 38, 184);
    private static final Color MESA_FAR = new Color(0x28, 0x1F, 0x35, 165);
    private static final Color MESA_MID = new Color(0x1E, 0x18, 0x29, 185);
    private static final Color MESA_NEAR = new Color(0x15, 0x14, 0x20, 205);

    private static final double[][] STARS = {
            {0.34, 0.20, 1.6}, {0.42, 0.14, 1.2}, {0.49, 0.26, 1.8}, {0.56, 0.13, 1.4},
            {0.63, 0.24, 2.0}, {0.70, 0.16, 1.3}, {0.77, 0.11, 1.7}, {0.84, 0.22, 1.5},
            {0.91, 0.14, 1.9}, {0.67, 0.32, 1.2}, {0.80, 0.29, 1.4}
    };

    private final JLabel clockLabel = new JLabel();
    private final JLabel syncStatusLabel = new JLabel("Listo");
    private final DesktopTheme.LivePulseBadge pulseBadge =
            new DesktopTheme.LivePulseBadge("Verificando conexión BD");
    private final JCheckBox autoRefreshToggle = new JCheckBox("Auto 30s", true);
    private final JButton refreshNowButton = new JButton("Refrescar ahora",
            VectorIcons.of(VectorIcons.Kind.REFRESH, 15, DesktopTheme.TEXT));
    private final ChaseAnimationPanel chaseStrip;

    private final Timer clockTimer;
    private double starPhase = 0.0;

    public DesertHeroBanner(String userName, String userRole,
                            Runnable onManualRefresh, Runnable onToggleAutoRefresh) {
        this(userName, userRole, onManualRefresh, onToggleAutoRefresh, new ChaseAnimationPanel(true));
    }

    public DesertHeroBanner(String userName, String userRole,
                            Runnable onManualRefresh, Runnable onToggleAutoRefresh,
                            ChaseAnimationPanel compactChaseStrip) {
        super(new BorderLayout(14, 2));
        this.chaseStrip = compactChaseStrip != null ? compactChaseStrip : new ChaseAnimationPanel(true);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(12, 18, 5, 18));

        JPanel topContent = new JPanel(new BorderLayout(16, 6));
        topContent.setOpaque(false);

        // Bloque izquierdo: Etiqueta táctica + Saludo + Fecha/Reloj en vivo (alpha = 255)
        JPanel leftStack = new JPanel();
        leftStack.setOpaque(false);
        leftStack.setLayout(new BoxLayout(leftStack, BoxLayout.Y_AXIS));

        JLabel commandTag = new JLabel("CENTRO DE COMANDO TÁCTICO  ·  CAÑÓN ACME");
        commandTag.setFont(new Font("Segoe UI", Font.BOLD, 10));
        commandTag.setForeground(DesktopTheme.SAND_GOLD);

        JPanel greetingRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        greetingRow.setOpaque(false);
        greetingRow.setAlignmentX(LEFT_ALIGNMENT);

        JLabel greeting = new JLabel("¡Bienvenido, " + (userName == null ? "Operador" : userName) + "!");
        greeting.setFont(new Font("Segoe UI", Font.BOLD, 19));
        greeting.setForeground(DesktopTheme.TEXT);

        JLabel rolePill = new JLabel(userRole == null ? "Operador" : userRole) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(new Color(0xE6, 0xA1, 0x5C, 42));
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
                    g2.setColor(new Color(0xE6, 0xA1, 0x5C, 120));
                    g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 2f, getHeight() - 2f, 12, 12));
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        rolePill.setOpaque(false);
        rolePill.setFont(new Font("Segoe UI", Font.BOLD, 11));
        rolePill.setForeground(DesktopTheme.SAND_GOLD);
        rolePill.setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 10));

        greetingRow.add(greeting);
        greetingRow.add(Box.createHorizontalStrut(10));
        greetingRow.add(rolePill);

        clockLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        clockLabel.setForeground(DesktopTheme.MUTED);
        clockLabel.setIcon(VectorIcons.of(VectorIcons.Kind.CALENDAR, 14, DesktopTheme.SKY));
        clockLabel.setIconTextGap(7);
        clockLabel.setAlignmentX(LEFT_ALIGNMENT);

        commandTag.setAlignmentX(LEFT_ALIGNMENT);
        leftStack.add(commandTag);
        leftStack.add(Box.createVerticalStrut(3));
        leftStack.add(greetingRow);
        leftStack.add(Box.createVerticalStrut(4));
        leftStack.add(clockLabel);
        topContent.add(leftStack, BorderLayout.CENTER);

        // Bloque derecho: Pulso en vivo + Estado + Auto-refresco + Botón Refrescar
        JPanel rightPanel = new JPanel();
        rightPanel.setOpaque(false);
        rightPanel.setLayout(new BoxLayout(rightPanel, BoxLayout.Y_AXIS));

        JPanel topControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        topControls.setOpaque(false);

        autoRefreshToggle.setOpaque(false);
        autoRefreshToggle.setForeground(DesktopTheme.TEXT);
        autoRefreshToggle.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        autoRefreshToggle.setFocusPainted(false);
        autoRefreshToggle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        if (onToggleAutoRefresh != null) {
            autoRefreshToggle.addActionListener(e -> onToggleAutoRefresh.run());
        }

        DesktopTheme.setButtonColor(refreshNowButton, DesktopTheme.PRIMARY);
        refreshNowButton.setFont(new Font("Segoe UI", Font.BOLD, 12));
        refreshNowButton.setIconTextGap(7);
        refreshNowButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refreshNowButton.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                refreshNowButton.setBackground(DesktopTheme.PRIMARY_HOVER);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                refreshNowButton.setBackground(DesktopTheme.PRIMARY);
            }
        });
        if (onManualRefresh != null) {
            refreshNowButton.addActionListener(e -> onManualRefresh.run());
        }

        topControls.add(pulseBadge);
        topControls.add(autoRefreshToggle);
        topControls.add(refreshNowButton);

        JPanel bottomStatus = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 1));
        bottomStatus.setOpaque(false);
        syncStatusLabel.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        syncStatusLabel.setForeground(DesktopTheme.MUTED);
        bottomStatus.add(syncStatusLabel);

        rightPanel.add(topControls);
        rightPanel.add(Box.createVerticalStrut(3));
        rightPanel.add(bottomStatus);
        topContent.add(rightPanel, BorderLayout.EAST);

        add(topContent, BorderLayout.CENTER);
        add(chaseStrip, BorderLayout.SOUTH);

        updateClockText();
        this.clockTimer = new Timer(1000, e -> {
            starPhase += 0.55;
            updateClockText();
            repaint();
        });
        this.clockTimer.setCoalesce(true);
    }

    private void updateClockText() {
        String formatted = LocalDateTime.now().format(CLOCK_FORMAT);
        if (!formatted.isEmpty()) {
            formatted = Character.toUpperCase(formatted.charAt(0)) + formatted.substring(1);
        }
        clockLabel.setText(formatted);
    }

    public boolean isAutoRefreshEnabled() {
        return autoRefreshToggle.isSelected();
    }

    public void setConnectionStatus(boolean online, String badgeText) {
        pulseBadge.setStatus(online, badgeText);
    }

    public void setSyncStatus(String text, Color color) {
        syncStatusLabel.setText(text);
        syncStatusLabel.setForeground(color == null ? DesktopTheme.MUTED : color);
    }

    public void startAnimations() {
        pulseBadge.startPulse();
        chaseStrip.startAnimation();
        if (!clockTimer.isRunning()) {
            clockTimer.start();
        }
    }

    public void stopAnimations() {
        clockTimer.stop();
        pulseBadge.stopPulse();
        chaseStrip.stopAnimation();
    }

    @Override
    public void removeNotify() {
        stopAnimations();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 4 || h <= 6) {
            super.paintComponent(g);
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            float cx = 1f;
            float cy = 1f;
            float cw = w - 3f;
            float ch = h - 4f;
            float r = 18f;

            // Sombra proyectada suave
            g2.setColor(new Color(0, 0, 0, 56));
            g2.fill(new RoundRectangle2D.Float(cx, cy + 2f, cw, ch, r, r));

            RoundRectangle2D.Float shape = new RoundRectangle2D.Float(cx, cy, cw, ch, r, r);
            Shape oldClip = g2.getClip();
            g2.clip(shape);

            // 1. Degradado crepuscular translúcido controlado
            g2.setPaint(new GradientPaint(0f, cy, DUSK_TOP, w * 0.85f, cy + ch, DUSK_BOTTOM));
            g2.fill(shape);

            // 2. Resplandor cálido de puesta de sol en el horizonte centro-derecho
            float sunX = w * 0.62f;
            float sunY = h * 0.80f;
            float sunR = Math.max(120f, w * 0.28f);
            g2.setPaint(new RadialGradientPaint(
                    new Point2D.Float(sunX, sunY),
                    sunR,
                    new float[]{0f, 0.55f, 1f},
                    new Color[]{
                            new Color(0xD9, 0x5D, 0x39, 54),
                            new Color(0xE6, 0xA1, 0x5C, 22),
                            new Color(0x18, 0x19, 0x26, 0)
                    }
            ));
            g2.fillRect(0, 0, w, h);

            // 3. Estrellas tenues del desierto
            for (int i = 0; i < STARS.length; i++) {
                double sx = w * STARS[i][0];
                double sy = h * STARS[i][1];
                double sr = STARS[i][2];
                int alpha = (int) (45 + 40 * (0.5 + 0.5 * Math.sin(starPhase + i * 1.3)));
                g2.setColor(new Color(245, 239, 230, alpha));
                g2.fill(new Ellipse2D.Double(sx, sy, sr, sr));
            }

            // 4. Siluetas vectoriales escalonadas de mesetas y cañones del desierto
            Path2D farMesa = new Path2D.Double();
            farMesa.moveTo(w * 0.22, h);
            farMesa.lineTo(w * 0.30, h * 0.68);
            farMesa.lineTo(w * 0.39, h * 0.68);
            farMesa.lineTo(w * 0.43, h * 0.82);
            farMesa.lineTo(w * 0.54, h * 0.78);
            farMesa.lineTo(w * 0.58, h * 0.54);
            farMesa.lineTo(w * 0.68, h * 0.54);
            farMesa.lineTo(w * 0.72, h * 0.74);
            farMesa.lineTo(w * 0.85, h * 0.62);
            farMesa.lineTo(w * 0.94, h * 0.62);
            farMesa.lineTo(w, h * 0.72);
            farMesa.lineTo(w, h);
            farMesa.closePath();
            g2.setColor(MESA_FAR);
            g2.fill(farMesa);

            Path2D midCanyon = new Path2D.Double();
            midCanyon.moveTo(w * 0.36, h);
            midCanyon.lineTo(w * 0.45, h * 0.76);
            midCanyon.lineTo(w * 0.52, h * 0.76);
            midCanyon.lineTo(w * 0.56, h * 0.86);
            midCanyon.lineTo(w * 0.66, h * 0.68);
            midCanyon.lineTo(w * 0.75, h * 0.68);
            midCanyon.lineTo(w * 0.80, h * 0.82);
            midCanyon.lineTo(w * 0.90, h * 0.74);
            midCanyon.lineTo(w, h * 0.78);
            midCanyon.lineTo(w, h);
            midCanyon.closePath();
            g2.setColor(MESA_MID);
            g2.fill(midCanyon);

            Path2D nearRidge = new Path2D.Double();
            nearRidge.moveTo(0, h);
            nearRidge.lineTo(0, h * 0.86);
            nearRidge.lineTo(w * 0.25, h * 0.88);
            nearRidge.lineTo(w * 0.48, h * 0.90);
            nearRidge.lineTo(w * 0.72, h * 0.84);
            nearRidge.lineTo(w * 0.88, h * 0.86);
            nearRidge.lineTo(w, h * 0.82);
            nearRidge.lineTo(w, h);
            nearRidge.closePath();
            g2.setColor(MESA_NEAR);
            g2.fill(nearRidge);

            // 5. Brillo superior de 1px + Borde cálido translúcido
            g2.setClip(0, (int) cy, w, 12);
            g2.setColor(new Color(255, 255, 255, 24));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(new RoundRectangle2D.Float(cx + 0.8f, cy + 1f, cw - 1.6f, ch, r, r));
            g2.setClip(oldClip);

            g2.setColor(new Color(0xE6, 0xA1, 0x5C, 82));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(shape);
        } finally {
            g2.dispose();
        }
        super.paintComponent(g);
    }
}
