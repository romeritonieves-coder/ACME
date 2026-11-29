package com.acme.sica.view;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Paleta visual "Desert Dusk / Noche Desértica" con efecto cristal legible para ACME SICA,
 * cargador bicúbico del logo corporativo horizontal (/img/logo-acme.png) e ícono de ventana.
 */
public final class DesktopTheme {
    private static final Logger LOGGER = Logger.getLogger(DesktopTheme.class.getName());
    private static final String LOGO_RESOURCE_PATH = "/img/logo-acme.png";

    // 1. Fondos y Superficies ("Desert Dusk" + Cristal Controlado)
    public static final Color BACKGROUND = new Color(0x12, 0x13, 0x1C); // #12131C Noche desértica profunda
    public static final Color BACKGROUND_SECONDARY = new Color(0x26, 0x1E, 0x33); // #261E33 Crepúsculo púrpura cálido
    public static final Color SIDEBAR = new Color(20, 19, 31, 212); // Barra lateral translúcida controlada
    public static final Color SIDEBAR_BORDER = new Color(230, 161, 92, 58); // Borde dorado sutil en sidebar
    public static final Color PANEL = new Color(24, 23, 36, 175); // ~68% opacidad glass controlada
    public static final Color PANEL_SOLID = new Color(0x1E, 0x1D, 0x2B); // #1E1D2B Variante sólida (modales/popups)
    public static final Color PANEL_HOVER = new Color(34, 31, 49, 196); // Hover tarjeta translúcida
    public static final Color PANEL_HOVER_SOLID = new Color(0x26, 0x24, 0x36); // #262436 Hover sólido
    public static final Color INPUT_BG = new Color(0x15, 0x14, 0x20); // Campo de entrada 100% opaco para lectura nítida
    public static final Color BORDER = new Color(230, 161, 92, 55); // Borde cristal arena dorada sutil
    public static final Color BORDER_HOVER = new Color(217, 93, 57, 160); // Borde hover terracota
    public static final Color BORDER_SUBTLE = new Color(245, 239, 230, 32);

    // 2. Textos cálidos al 100% de opacidad (alpha = 255) para legibilidad total
    public static final Color TEXT = new Color(0xF5, 0xEF, 0xE6); // #F5EFE6 Blanco arena cálido (100% opaco)
    public static final Color MUTED = new Color(0xC8, 0xBF, 0xB0); // #C8BFB0 Subtítulo arena clara (100% opaco)

    // 3. Acentos "Desert Dusk" (alpha = 255)
    public static final Color PRIMARY = new Color(0xD9, 0x5D, 0x39); // #D95D39 Terracota / Cañón
    public static final Color PRIMARY_HOVER = new Color(0xEA, 0x6F, 0x47); // #EA6F47 Terracota luminoso
    public static final Color SAND_GOLD = new Color(0xE6, 0xA1, 0x5C); // #E6A15C Arena Dorada
    public static final Color SKY = new Color(0x38, 0xBD, 0xF8); // #38BDF8 Azul Correcaminos / Cielo Crepuscular
    public static final Color TEAL = new Color(0x2D, 0xD4, 0xBF); // #2DD4BF Teal Desértico
    public static final Color SECONDARY = SKY; // Acento operativo principal
    public static final Color INFO = SKY;

    // 4. Estados Semánticos armonizados
    public static final Color GREEN = TEAL; // #2DD4BF Éxito / Activo
    public static final Color GREEN_SOFT = new Color(0x2D, 0xD4, 0xBF, 42);
    public static final Color AMBER = SAND_GOLD; // #E6A15C Alerta / Pendiente
    public static final Color AMBER_SOFT = new Color(0xE6, 0xA1, 0x5C, 44);
    public static final Color RED = new Color(0xEF, 0x44, 0x44); // #EF4444 Peligro / Incidente
    public static final Color RED_SOFT = new Color(0xEF, 0x44, 0x44, 44);

    private static volatile BufferedImage cachedRawLogo;
    private static volatile BufferedImage cachedWindowIcon;

    private DesktopTheme() {
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT);
        label.setFont(new Font("Segoe UI", Font.BOLD, 22));
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        return label;
    }

    /**
     * Carga /img/logo-acme.png una sola vez en memoria.
     */
    public static BufferedImage loadRawCorporateLogo() {
        BufferedImage existing = cachedRawLogo;
        if (existing != null) {
            return existing;
        }
        try {
            URL url = DesktopTheme.class.getResource(LOGO_RESOURCE_PATH);
            if (url == null) {
                return null;
            }
            BufferedImage loaded = ImageIO.read(url);
            if (loaded != null && loaded.getWidth() > 0 && loaded.getHeight() > 0) {
                cachedRawLogo = loaded;
                return loaded;
            }
        } catch (IOException | RuntimeException ex) {
            LOGGER.log(Level.WARNING, "Could not load corporate logo resource: " + LOGO_RESOURCE_PATH, ex);
        }
        return null;
    }

    /**
     * Escala /img/logo-acme.png con interpolación bicúbica manteniendo estrictamente
     * su relación de aspecto original, centrado con EmptyBorder limpio sobre fondo transparente.
     */
    public static JPanel corporateLogo(int maxWidth, Insets padding) {
        BufferedImage raw = loadRawCorporateLogo();
        JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);
        if (padding != null) {
            container.setBorder(BorderFactory.createEmptyBorder(
                    padding.top, padding.left, padding.bottom, padding.right));
        }

        if (raw != null) {
            int targetWidth = Math.max(48, maxWidth);
            double aspectRatio = (double) raw.getHeight() / raw.getWidth();
            int targetHeight = Math.max(16, (int) Math.round(targetWidth * aspectRatio));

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

            JLabel imageLabel = new JLabel(new ImageIcon(scaled), SwingConstants.CENTER);
            imageLabel.setOpaque(false);
            container.add(imageLabel, BorderLayout.CENTER);
        } else {
            JLabel fallback = new JLabel("ACME · SICA", SwingConstants.CENTER);
            fallback.setForeground(TEXT);
            fallback.setFont(new Font("Segoe UI", Font.BOLD, 18));
            container.add(fallback, BorderLayout.CENTER);
        }
        return container;
    }

    /**
     * Obtiene el ícono de ventana (setIconImage) a partir del mismo recurso /img/logo-acme.png,
     * aislando proporcionalmente el escudo del yunque sobre un lienzo cuadrado nítido para la barra de título.
     */
    public static Image windowIconImage() {
        BufferedImage cached = cachedWindowIcon;
        if (cached != null) {
            return cached;
        }
        BufferedImage raw = loadRawCorporateLogo();
        if (raw == null) {
            return null;
        }

        int w = raw.getWidth();
        int h = raw.getHeight();
        int shieldEndX = -1;
        for (int x = w / 6; x < w / 2; x++) {
            boolean transparentColumn = true;
            for (int y = 0; y < h; y++) {
                if (((raw.getRGB(x, y) >>> 24) & 0xFF) > 10) {
                    transparentColumn = false;
                    break;
                }
            }
            if (transparentColumn) {
                shieldEndX = x;
                break;
            }
        }

        BufferedImage sourceRegion = (shieldEndX > 16)
                ? raw.getSubimage(0, 0, shieldEndX, h)
                : raw;

        int iconSize = 128;
        BufferedImage squareIcon = new BufferedImage(iconSize, iconSize, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = squareIcon.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            double scale = Math.min((double) (iconSize - 8) / sourceRegion.getWidth(),
                    (double) (iconSize - 8) / sourceRegion.getHeight());
            int drawW = Math.max(1, (int) Math.round(sourceRegion.getWidth() * scale));
            int drawH = Math.max(1, (int) Math.round(sourceRegion.getHeight() * scale));
            int drawX = (iconSize - drawW) / 2;
            int drawY = (iconSize - drawH) / 2;
            g2.drawImage(sourceRegion, drawX, drawY, drawW, drawH, null);
        } finally {
            g2.dispose();
        }
        cachedWindowIcon = squareIcon;
        return squareIcon;
    }

    public static java.util.List<Image> windowIconSizes() {
        Image base = windowIconImage();
        if (!(base instanceof BufferedImage src)) {
            return base == null ? java.util.List.of() : java.util.List.of(base);
        }
        int[] sizes = {16, 24, 32, 48, 64, 128};
        java.util.List<Image> icons = new java.util.ArrayList<>(sizes.length);
        for (int s : sizes) {
            BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            try {
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.drawImage(src, 0, 0, s, s, null);
            } finally {
                g2.dispose();
            }
            icons.add(img);
        }
        return icons;
    }

    public static JPanel logoBadge(int width, int height) {
        return corporateLogo(Math.min(width, 220), new Insets(4, 8, 4, 8));
    }

    public static Color blend(Color from, Color to, float progress) {
        float t = Math.max(0f, Math.min(1f, progress));
        int r = Math.round(from.getRed() + (to.getRed() - from.getRed()) * t);
        int g = Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * t);
        int b = Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * t);
        int a = Math.round(from.getAlpha() + (to.getAlpha() - from.getAlpha()) * t);
        return new Color(r, g, b, a);
    }

    public static JPanel createGlassCard(LayoutManager layout) {
        return createGlassCard(layout, 16);
    }

    public static JPanel createGlassCard(LayoutManager layout, int cornerRadius) {
        return new com.acme.sica.view.components.DesertCardPanel(layout, cornerRadius);
    }

    public static void styleTable(javax.swing.JTable table) {
        com.acme.sica.view.components.ModernTableStyler.apply(table);
    }

    public static void styleInput(javax.swing.JComponent field) {
        field.setOpaque(true);
        field.setBackground(INPUT_BG);
        field.setForeground(TEXT);
        if (field instanceof javax.swing.text.JTextComponent textComponent) {
            textComponent.setCaretColor(PRIMARY);
        }
        field.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 10");
    }

    public static void setButtonColor(javax.swing.JButton button, Color color) {
        Color solidBg = color.getAlpha() == 255
                ? color
                : new Color(color.getRed(), color.getGreen(), color.getBlue(), 255);
        button.setOpaque(true);
        button.setBackground(solidBg);
        button.setForeground(TEXT);
        button.setMargin(new Insets(8, 14, 8, 14));
        button.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 10");
        button.setFocusPainted(false);
    }

    public static final class LivePulseBadge extends JComponent implements AutoCloseable {
        private final Timer pulseTimer;
        private String text;
        private boolean online = true;
        private double phase = 0.0;

        public LivePulseBadge(String initialText) {
            this.text = initialText == null ? "" : initialText;
            setOpaque(false);
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            this.pulseTimer = new Timer(16, e -> {
                phase += 0.085;
                if (phase > Math.PI * 2.0) {
                    phase -= Math.PI * 2.0;
                }
                repaint();
            });
            this.pulseTimer.setCoalesce(true);
        }

        public void setStatus(boolean online, String text) {
            this.online = online;
            this.text = text == null ? "" : text;
            revalidate();
            repaint();
        }

        public void startPulse() {
            if (!pulseTimer.isRunning()) {
                pulseTimer.start();
            }
        }

        public void stopPulse() {
            pulseTimer.stop();
        }

        @Override
        public void close() {
            stopPulse();
        }

        @Override
        public void removeNotify() {
            stopPulse();
            super.removeNotify();
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            int width = 26 + fm.stringWidth(text) + 14;
            int height = Math.max(26, fm.getHeight() + 8);
            return new Dimension(width, height);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                Color baseColor = online ? TEAL : RED;

                g2.setColor(new Color(24, 23, 36, 210));
                g2.fill(new RoundRectangle2D.Float(0, 0, w - 1, h - 1, h, h));
                g2.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), 95));
                g2.setStroke(new BasicStroke(1.0f));
                g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 2f, h - 2f, h, h));

                double wave = 0.5 + 0.5 * Math.sin(phase);
                double haloRadius = 5.0 + 3.6 * wave;
                int haloAlpha = (int) Math.round(115 * (1.0 - 0.55 * wave));
                double cx = 14.0;
                double cy = h / 2.0;

                g2.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), haloAlpha));
                g2.fill(new Ellipse2D.Double(cx - haloRadius, cy - haloRadius, haloRadius * 2.0, haloRadius * 2.0));

                double dotRadius = 3.8;
                g2.setColor(baseColor);
                g2.fill(new Ellipse2D.Double(cx - dotRadius, cy - dotRadius, dotRadius * 2.0, dotRadius * 2.0));

                g2.setFont(getFont());
                g2.setColor(online ? TEXT : RED);
                FontMetrics fm = g2.getFontMetrics();
                int ty = ((h - fm.getHeight()) / 2) + fm.getAscent();
                g2.drawString(text, 25, ty);
            } finally {
                g2.dispose();
            }
        }
    }
}
