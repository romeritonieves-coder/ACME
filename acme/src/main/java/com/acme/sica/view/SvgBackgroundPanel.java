package com.acme.sica.view;

import com.formdev.flatlaf.extras.FlatSVGIcon;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Fondo desértico persistente para MainFrame y LoginFrame:
 * combina imagen raster / SVG en modo cover con degradado crepuscular (#12131C -> #261E33),
 * estrellas tenues y siluetas vectoriales de cañones/mesetas del desierto para que las
 * tarjetas translúcidas revelen profundidad atmosférica manteniendo contraste AA/AAA.
 */
public final class SvgBackgroundPanel extends JPanel implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(SvgBackgroundPanel.class.getName());
    private static final String DEFAULT_SVG_PATH = "/img/sica-security-background.svg";
    private static final Object RENDER_LOCK = new Object();
    private static final ThreadFactory RENDER_THREAD_FACTORY = task -> {
        Thread thread = new Thread(task, "sica-background-renderer");
        thread.setDaemon(true);
        return thread;
    };

    private static final double[][] STARS = {
            {0.07, 0.08, 1.5}, {0.14, 0.16, 1.1}, {0.22, 0.06, 1.8}, {0.31, 0.13, 1.2},
            {0.39, 0.05, 1.4}, {0.48, 0.11, 1.7}, {0.57, 0.07, 1.1}, {0.65, 0.15, 1.6},
            {0.73, 0.06, 1.3}, {0.82, 0.12, 1.9}, {0.89, 0.07, 1.2}, {0.94, 0.18, 1.4},
            {0.19, 0.24, 1.0}, {0.52, 0.21, 1.2}, {0.78, 0.23, 1.1}
    };

    private final String imageResourcePath;
    private final ExecutorService renderer = Executors.newSingleThreadExecutor(RENDER_THREAD_FACTORY);
    private final AtomicReference<Dimension> pendingSize = new AtomicReference<>();
    private final AtomicBoolean renderScheduled = new AtomicBoolean();
    private BufferedImage loadedRaster;
    private FlatSVGIcon fallbackSvgIcon;
    private volatile BufferedImage cachedImage;
    private volatile int cachedWidth;
    private volatile int cachedHeight;
    private volatile Dimension lastRequestedSize;
    private volatile boolean closed;

    public SvgBackgroundPanel() {
        this(new java.awt.BorderLayout(), "/img/acme-canyon-bg.png");
    }

    public SvgBackgroundPanel(String imageResourcePath) {
        this(new java.awt.BorderLayout(), imageResourcePath);
    }

    public SvgBackgroundPanel(java.awt.LayoutManager layout) {
        this(layout, "/img/acme-canyon-bg.png");
    }

    public SvgBackgroundPanel(java.awt.LayoutManager layout, String imageResourcePath) {
        super(layout);
        this.imageResourcePath = imageResourcePath;
        setOpaque(true);
        setBackground(DesktopTheme.BACKGROUND);
        loadSources();
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                requestRasterize(getWidth(), getHeight());
            }

            @Override
            public void componentShown(ComponentEvent event) {
                requestRasterize(getWidth(), getHeight());
            }
        });
    }

    private void loadSources() {
        if (imageResourcePath != null && !imageResourcePath.isBlank()) {
            try {
                URL url = SvgBackgroundPanel.class.getResource(imageResourcePath);
                if (url != null) {
                    loadedRaster = ImageIO.read(url);
                } else {
                    LOGGER.info(() -> "Resource " + imageResourcePath + " not found; fallback desert scene will be used.");
                }
            } catch (IOException | IllegalArgumentException failure) {
                LOGGER.log(Level.INFO, "Could not load raster background image: " + imageResourcePath, failure);
            }
        }

        if (loadedRaster == null) {
            fallbackSvgIcon = loadSvgFallback();
        }
    }

    private static FlatSVGIcon loadSvgFallback() {
        URL resource = SvgBackgroundPanel.class.getResource(DEFAULT_SVG_PATH);
        if (resource == null) {
            return null;
        }
        try {
            FlatSVGIcon icon = new FlatSVGIcon(resource);
            if (!icon.hasFound() || icon.getIconWidth() <= 0 || icon.getIconHeight() <= 0) {
                return null;
            }
            return icon;
        } catch (RuntimeException failure) {
            LOGGER.log(Level.WARNING, "Could not load SICA SVG fallback.", failure);
            return null;
        }
    }

    private void requestRasterize(int width, int height) {
        if (closed || width <= 0 || height <= 0) {
            return;
        }
        Dimension requested = new Dimension(width, height);
        if (requested.equals(lastRequestedSize)
                || (cachedWidth == width && cachedHeight == height && pendingSize.get() == null)) {
            return;
        }
        lastRequestedSize = requested;
        pendingSize.set(requested);
        if (renderScheduled.compareAndSet(false, true)) {
            renderer.execute(this::renderPendingSizes);
        }
    }

    private void renderPendingSizes() {
        try {
            Dimension size;
            while (!closed && (size = pendingSize.getAndSet(null)) != null) {
                BufferedImage image = renderComposite(size.width, size.height);
                if (image == null) {
                    continue;
                }
                Dimension renderedSize = size;
                SwingUtilities.invokeLater(() -> {
                    if (!closed && renderedSize.equals(lastRequestedSize)
                            && renderedSize.width == getWidth() && renderedSize.height == getHeight()) {
                        cachedImage = image;
                        cachedWidth = renderedSize.width;
                        cachedHeight = renderedSize.height;
                        repaint();
                    }
                });
            }
        } finally {
            renderScheduled.set(false);
            if (!closed && pendingSize.get() != null
                    && renderScheduled.compareAndSet(false, true)) {
                renderer.execute(this::renderPendingSizes);
            }
        }
    }

    private BufferedImage renderComposite(int width, int height) {
        if (width <= 0 || height <= 0) {
            return null;
        }
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // 1. Base crepuscular (#12131C -> #261E33)
            g2.setPaint(new GradientPaint(
                    0, 0, new Color(0x12, 0x13, 0x1C),
                    0, height, new Color(0x26, 0x1E, 0x33)
            ));
            g2.fillRect(0, 0, width, height);

            boolean drawn = false;

            // 2. Imagen Raster en modo cover si existe
            if (loadedRaster != null) {
                int imgW = loadedRaster.getWidth();
                int imgH = loadedRaster.getHeight();
                if (imgW > 0 && imgH > 0) {
                    double scale = Math.max((double) width / imgW, (double) height / imgH);
                    int drawW = (int) Math.ceil(imgW * scale);
                    int drawH = (int) Math.ceil(imgH * scale);
                    int drawX = (width - drawW) / 2;
                    int drawY = (height - drawH) / 2;
                    g2.drawImage(loadedRaster, drawX, drawY, drawW, drawH, null);
                    drawn = true;
                }
            }

            // 3. Fallback SVG si no hay raster
            if (!drawn && fallbackSvgIcon != null) {
                double scale = Math.max((double) width / fallbackSvgIcon.getIconWidth(),
                        (double) height / fallbackSvgIcon.getIconHeight());
                double offsetX = (width - fallbackSvgIcon.getIconWidth() * scale) / 2.0;
                double offsetY = (height - fallbackSvgIcon.getIconHeight() * scale) / 2.0;
                synchronized (RENDER_LOCK) {
                    Graphics2D svgG = (Graphics2D) g2.create();
                    try {
                        svgG.translate(offsetX, offsetY);
                        svgG.scale(scale, scale);
                        fallbackSvgIcon.paintIcon(this, svgG, 0, 0);
                    } finally {
                        svgG.dispose();
                    }
                }
            }

            // 4. Velo atmosférico crepuscular (#12131C -> #261E33) para contraste AA/AAA
            g2.setPaint(new GradientPaint(
                    0, 0, new Color(0x12, 0x13, 0x1C, drawn ? 132 : 85),
                    0, height, new Color(0x26, 0x1E, 0x33, drawn ? 158 : 115)
            ));
            g2.fillRect(0, 0, width, height);

            // 5. Resplandor cálido de horizonte y estrellas tenues
            g2.setPaint(new GradientPaint(
                    0, height * 0.45f, new Color(0xD9, 0x5D, 0x39, 0),
                    0, height, new Color(0xD9, 0x5D, 0x39, 36)
            ));
            g2.fillRect(0, (int) (height * 0.45), width, (int) Math.ceil(height * 0.55));

            for (double[] star : STARS) {
                double sx = star[0] * width;
                double sy = star[1] * height;
                double sr = star[2];
                g2.setColor(new Color(0xF5, 0xEF, 0xE6, 110));
                g2.fill(new Ellipse2D.Double(sx - sr, sy - sr, sr * 2.0, sr * 2.0));
            }

            // 6. Siluetas vectoriales sutiles de cañones/mesetas del desierto en el horizonte inferior
            paintDesertCanyons(g2, width, height, drawn ? 92 : 165);

            return image;
        } catch (RuntimeException failure) {
            LOGGER.log(Level.WARNING, "Error creating background composite; fallback to twilight gradient.", failure);
            return null;
        } finally {
            g2.dispose();
        }
    }

    private static void paintDesertCanyons(Graphics2D g2, int w, int h, int alpha) {
        // Cordillera lejana de mesetas
        Path2D.Double farMesa = new Path2D.Double();
        farMesa.moveTo(0, h);
        farMesa.lineTo(0, h * 0.72);
        farMesa.lineTo(w * 0.08, h * 0.70);
        farMesa.lineTo(w * 0.12, h * 0.60);
        farMesa.lineTo(w * 0.22, h * 0.60);
        farMesa.lineTo(w * 0.26, h * 0.73);
        farMesa.lineTo(w * 0.41, h * 0.74);
        farMesa.lineTo(w * 0.45, h * 0.64);
        farMesa.lineTo(w * 0.56, h * 0.64);
        farMesa.lineTo(w * 0.61, h * 0.75);
        farMesa.lineTo(w * 0.76, h * 0.72);
        farMesa.lineTo(w * 0.82, h * 0.57);
        farMesa.lineTo(w * 0.94, h * 0.57);
        farMesa.lineTo(w, h * 0.68);
        farMesa.lineTo(w, h);
        farMesa.closePath();
        g2.setColor(new Color(0x2B, 0x1F, 0x33, Math.min(220, alpha)));
        g2.fill(farMesa);

        // Cañón cercano en primer plano oscuro
        Path2D.Double nearCanyon = new Path2D.Double();
        nearCanyon.moveTo(0, h);
        nearCanyon.lineTo(0, h * 0.83);
        nearCanyon.lineTo(w * 0.15, h * 0.80);
        nearCanyon.lineTo(w * 0.21, h * 0.86);
        nearCanyon.lineTo(w * 0.38, h * 0.85);
        nearCanyon.lineTo(w * 0.48, h * 0.79);
        nearCanyon.lineTo(w * 0.63, h * 0.84);
        nearCanyon.lineTo(w * 0.79, h * 0.81);
        nearCanyon.lineTo(w * 0.88, h * 0.75);
        nearCanyon.lineTo(w, h * 0.78);
        nearCanyon.lineTo(w, h);
        nearCanyon.closePath();
        g2.setColor(new Color(0x14, 0x13, 0x1F, Math.min(235, alpha + 35)));
        g2.fill(nearCanyon);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        BufferedImage image = cachedImage;
        if (image != null && cachedWidth == getWidth() && cachedHeight == getHeight()) {
            graphics.drawImage(image, 0, 0, null);
            return;
        }
        Graphics2D fallback = (Graphics2D) graphics.create();
        try {
            fallback.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            fallback.setPaint(new GradientPaint(
                    0, 0, DesktopTheme.BACKGROUND,
                    0, getHeight(), DesktopTheme.BACKGROUND_SECONDARY
            ));
            fallback.fillRect(0, 0, getWidth(), getHeight());
            paintDesertCanyons(fallback, getWidth(), getHeight(), 140);
        } finally {
            fallback.dispose();
        }
        requestRasterize(getWidth(), getHeight());
    }

    @Override
    public void close() {
        closed = true;
        pendingSize.set(null);
        renderer.shutdownNow();
        cachedImage = null;
        loadedRaster = null;
        fallbackSvgIcon = null;
    }
}
