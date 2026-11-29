package com.acme.sica.view;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Notificación flotante ligera tipo Toast (60 FPS) que se desliza suavemente
 * en la esquina inferior derecha con transición fade-in / fade-out de 2.5 segundos.
 */
public final class ToastNotification extends JComponent {

    public enum Type {
        SUCCESS(DesktopTheme.GREEN, VectorIcons.Kind.APPROVALS),
        INFO(DesktopTheme.SECONDARY, VectorIcons.Kind.REFRESH),
        WARNING(DesktopTheme.AMBER, VectorIcons.Kind.INCIDENTS),
        ERROR(DesktopTheme.RED, VectorIcons.Kind.INCIDENTS);

        private final Color accent;
        private final VectorIcons.Kind iconKind;

        Type(Color accent, VectorIcons.Kind iconKind) {
            this.accent = accent;
            this.iconKind = iconKind;
        }
    }

    private static final String ACTIVE_TOAST_KEY = "sica.activeToast";
    private static final long TOTAL_DURATION_MS = 2_500L;
    private static final long ENTER_DURATION_MS = 240L;
    private static final long EXIT_DURATION_MS = 320L;
    private static final int MARGIN_RIGHT = 24;
    private static final int MARGIN_BOTTOM = 22;
    private static final int SLIDE_OFFSET_PX = 20;

    private final String message;
    private final Type type;
    private final Icon icon;
    private final JLayeredPane layeredPane;
    private final ComponentAdapter resizeListener;
    private final Timer animationTimer;
    private final long startMillis;

    private float alpha = 0f;
    private int slideOffset = SLIDE_OFFSET_PX;
    private boolean disposed;

    private ToastNotification(JLayeredPane layeredPane, String message, Type type) {
        this.layeredPane = layeredPane;
        this.message = message == null ? "" : message;
        this.type = type == null ? Type.INFO : type;
        this.icon = VectorIcons.of(this.type.iconKind, 18, this.type.accent);
        setOpaque(false);
        setFocusable(false);

        Font font = new Font("Segoe UI", Font.BOLD, 12);
        setFont(font);
        FontMetrics fm = getFontMetrics(font);
        int width = Math.min(420, Math.max(230, fm.stringWidth(this.message) + 64));
        int height = 44;
        setSize(width, height);

        this.resizeListener = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                reposition();
            }
        };
        layeredPane.addComponentListener(resizeListener);
        this.startMillis = System.currentTimeMillis();
        this.animationTimer = new Timer(16, e -> tick());
        this.animationTimer.setCoalesce(true);
        reposition();
    }

    public static void show(Component owner, String message, Type type) {
        if (owner == null) {
            return;
        }
        Runnable task = () -> {
            JRootPane rootPane = SwingUtilities.getRootPane(owner);
            if (rootPane == null || !rootPane.isDisplayable()) {
                return;
            }
            JLayeredPane layeredPane = rootPane.getLayeredPane();
            if (layeredPane == null) {
                return;
            }
            Object previous = layeredPane.getClientProperty(ACTIVE_TOAST_KEY);
            if (previous instanceof ToastNotification oldToast) {
                oldToast.disposeToast();
            }
            ToastNotification toast = new ToastNotification(layeredPane, message, type);
            layeredPane.putClientProperty(ACTIVE_TOAST_KEY, toast);
            layeredPane.add(toast, JLayeredPane.POPUP_LAYER);
            layeredPane.moveToFront(toast);
            toast.animationTimer.start();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    private void tick() {
        if (disposed || !layeredPane.isDisplayable()) {
            disposeToast();
            return;
        }
        long elapsed = System.currentTimeMillis() - startMillis;
        if (elapsed >= TOTAL_DURATION_MS) {
            disposeToast();
            return;
        }

        if (elapsed < ENTER_DURATION_MS) {
            double t = elapsed / (double) ENTER_DURATION_MS;
            double eased = 1.0 - Math.pow(1.0 - t, 3.0);
            alpha = clamp((float) eased);
            slideOffset = (int) Math.round(SLIDE_OFFSET_PX * (1.0 - eased));
        } else if (elapsed > TOTAL_DURATION_MS - EXIT_DURATION_MS) {
            double t = (elapsed - (TOTAL_DURATION_MS - EXIT_DURATION_MS)) / (double) EXIT_DURATION_MS;
            double eased = Math.pow(Math.min(1.0, t), 2.0);
            alpha = clamp((float) (1.0 - eased));
            slideOffset = (int) Math.round(SLIDE_OFFSET_PX * eased);
        } else {
            alpha = 1.0f;
            slideOffset = 0;
        }
        reposition();
        repaint();
    }

    private void reposition() {
        int x = Math.max(12, layeredPane.getWidth() - getWidth() - MARGIN_RIGHT);
        int y = Math.max(12, layeredPane.getHeight() - getHeight() - MARGIN_BOTTOM + slideOffset);
        setLocation(x, y);
    }

    public void disposeToast() {
        if (disposed) {
            return;
        }
        disposed = true;
        animationTimer.stop();
        layeredPane.removeComponentListener(resizeListener);
        if (layeredPane.getClientProperty(ACTIVE_TOAST_KEY) == this) {
            layeredPane.putClientProperty(ACTIVE_TOAST_KEY, null);
        }
        layeredPane.remove(this);
        layeredPane.repaint(getBounds());
    }

    @Override
    public boolean contains(int x, int y) {
        // Permite hacer clic a través del toast sin bloquear controles inferiores
        return false;
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (alpha <= 0.01f) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

            int w = getWidth();
            int h = getHeight();

            // Sombra sutil inferior
            g2.setColor(new Color(0, 0, 0, 90));
            g2.fill(new RoundRectangle2D.Float(2, 3, w - 3, h - 3, 14, 14));

            // Superficie nocturna Desert Dusk (#1E1D2B)
            g2.setColor(new Color(0x1E, 0x1D, 0x2B, 246));
            g2.fill(new RoundRectangle2D.Float(0, 0, w - 2, h - 2, 14, 14));

            // Barra de acento lateral izquierda
            g2.setColor(type.accent);
            g2.fill(new RoundRectangle2D.Float(3, 6, 4, h - 14, 4, 4));

            // Borde luminoso del color semántico
            g2.setColor(new Color(type.accent.getRed(), type.accent.getGreen(), type.accent.getBlue(), 145));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 3f, h - 3f, 14, 14));

            // Ícono vectorial
            int iconY = (h - 2 - icon.getIconHeight()) / 2;
            icon.paintIcon(this, g2, 16, iconY);

            // Mensaje
            g2.setFont(getFont());
            g2.setColor(DesktopTheme.TEXT);
            FontMetrics fm = g2.getFontMetrics();
            int textY = ((h - 2 - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(message, 42, textY);
        } finally {
            g2.dispose();
        }
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
