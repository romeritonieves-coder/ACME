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
 * Panel de fondo con soporte para imágenes raster (BufferedImage cover con interpolación bicúbica),
 * overlay con gradiente oscuro al 55%-65% para garantizar contraste AA/AAA,
 * y fallback automático a SVG o gradiente base sin lanzar excepciones.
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
        setOpaque(false);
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
                    LOGGER.info(() -> "Resource " + imageResourcePath + " not found; fallback to SVG will be used.");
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

            boolean drawn = false;

            // 1. Try Raster Image Cover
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

            // 2. Try SVG Fallback Cover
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
                        drawn = true;
                    } finally {
                        svgG.dispose();
                    }
                }
            }

            // 3. Try Dark Slate Gradient Base if nothing drawn
            if (!drawn) {
                g2.setPaint(new GradientPaint(0, 0, DesktopTheme.BACKGROUND,
                        width, height, DesktopTheme.BACKGROUND_SECONDARY));
                g2.fillRect(0, 0, width, height);
            }

            // 4. Dark Overlay Gradient (55% - 65% opacity) to guarantee AA/AAA contrast on all text
            GradientPaint overlay = new GradientPaint(
                    0, 0, new Color(15, 23, 42, 142), // ~56%
                    0, height, new Color(11, 17, 32, 165) // ~65%
            );
            g2.setPaint(overlay);
            g2.fillRect(0, 0, width, height);

            return image;
        } catch (RuntimeException failure) {
            LOGGER.log(Level.WARNING, "Error creating background composite; fallback to solid gradient.", failure);
            return null;
        } finally {
            g2.dispose();
        }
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
            fallback.setPaint(new GradientPaint(0, 0, DesktopTheme.BACKGROUND,
                    getWidth(), getHeight(), DesktopTheme.BACKGROUND_SECONDARY));
            fallback.fillRect(0, 0, getWidth(), getHeight());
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
