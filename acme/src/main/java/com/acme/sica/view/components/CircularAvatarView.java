package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.SwingWorker;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Componente y factoría de íconos para renderizar fotografías de perfil en formato circular
 * ({@link Ellipse2D} clip + {@link RenderingHints#VALUE_INTERPOLATION_BICUBIC}) con borde fino
 * {@code #30363D} y fallback limpio con iniciales cuando un registro no posee imagen válida.
 */
public final class CircularAvatarView extends JComponent {
    private static final Color AVATAR_BORDER = new Color(0x30, 0x36, 0x3D);
    private static final int MAX_REMOTE_BYTES = 6 * 1024 * 1024;
    private static final Map<String, BufferedImage> RAW_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, ImageIcon> THUMB_CACHE = new ConcurrentHashMap<>();

    public static final String[] BUILTIN_AVATARS = new String[]{
            "/img/avatars/avatar-ejecutivo.png",
            "/img/avatars/avatar-sistemas-f.png",
            "/img/avatars/avatar-sistemas-m.png",
            "/img/avatars/avatar-seguridad-m.png",
            "/img/avatars/avatar-seguridad-f.png",
            "/img/avatars/avatar-operaciones-m.png",
            "/img/avatars/avatar-operaciones-f.png",
            "/img/avatars/avatar-logistica-m.png",
            "/img/avatars/avatar-logistica-f.png",
            "/img/avatars/avatar-mantenimiento-m.png",
            "/img/avatars/avatar-administracion-f.png",
            "/img/avatars/avatar-investigacion.png"
    };

    private final int diameter;
    private String photoRef;
    private String fullName;
    private BufferedImage circularRendered;

    public CircularAvatarView(int diameter) {
        this.diameter = Math.max(24, diameter);
        setOpaque(false);
        Dimension d = new Dimension(this.diameter + 4, this.diameter + 4);
        setPreferredSize(d);
        setMinimumSize(d);
        setMaximumSize(d);
    }

    public void setProfile(String photoRef, String fullName) {
        this.photoRef = photoRef;
        this.fullName = fullName;
        BufferedImage raw = loadSyncIfLocal(photoRef);
        this.circularRendered = buildCircularAvatar(raw, fullName, diameter);
        repaint();

        if (raw == null && isRemoteHttp(photoRef)) {
            final String targetUrl = photoRef.trim();
            final String targetName = fullName;
            new SwingWorker<BufferedImage, Void>() {
                @Override
                protected BufferedImage doInBackground() {
                    return loadRemoteImage(targetUrl);
                }

                @Override
                protected void done() {
                    try {
                        BufferedImage fetched = get();
                        if (fetched != null && targetUrl.equals(
                                CircularAvatarView.this.photoRef == null ? "" : CircularAvatarView.this.photoRef.trim())) {
                            CircularAvatarView.this.circularRendered = buildCircularAvatar(fetched, targetName, diameter);
                            repaint();
                        }
                    } catch (Exception ignored) {
                        // Conserva el fallback limpio con iniciales
                    }
                }
            }.execute();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (circularRendered == null) {
                circularRendered = buildCircularAvatar(null, fullName, diameter);
            }
            int x = (getWidth() - circularRendered.getWidth()) / 2;
            int y = (getHeight() - circularRendered.getHeight()) / 2;
            g2.drawImage(circularRendered, x, y, null);
        } finally {
            g2.dispose();
        }
    }

    /**
     * Genera un {@link Icon} circular pre-escalado con alta calidad para celdas de {@code JTable}.
     */
    public static Icon createThumbnailIcon(String photoRef, String fullName, int diameter) {
        String safeRef = photoRef == null ? "" : photoRef.trim();
        String initials = extractInitials(fullName);
        String cacheKey = diameter + "|" + safeRef + "|" + initials;
        ImageIcon cached = THUMB_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        BufferedImage raw = loadSyncIfLocal(safeRef);
        BufferedImage rendered = buildCircularAvatar(raw, fullName, diameter);
        ImageIcon icon = new ImageIcon(rendered);
        THUMB_CACHE.put(cacheKey, icon);
        return icon;
    }

    /**
     * Renderiza una imagen circular con recorte {@link Ellipse2D}, interpolación bicúbica y borde 1px {@code #30363D},
     * o un avatar limpio con iniciales si {@code rawImage} es {@code null}.
     */
    public static BufferedImage buildCircularAvatar(BufferedImage rawImage, String fullName, int diameter) {
        int size = Math.max(20, diameter);
        BufferedImage canvas = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = canvas.createGraphics();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            Ellipse2D.Double circle = new Ellipse2D.Double(0.5, 0.5, size - 1.0, size - 1.0);
            Shape prevClip = g2.getClip();
            g2.setClip(circle);

            if (rawImage != null && rawImage.getWidth() > 0 && rawImage.getHeight() > 0) {
                g2.setColor(DesktopTheme.BACKGROUND_SECONDARY);
                g2.fill(circle);

                int iw = rawImage.getWidth();
                int ih = rawImage.getHeight();
                double scale = Math.max((double) size / iw, (double) size / ih);
                int drawW = Math.max(1, (int) Math.round(iw * scale));
                int drawH = Math.max(1, (int) Math.round(ih * scale));
                int dx = (size - drawW) / 2;
                int dy = (size - drawH) / 2;
                g2.drawImage(rawImage, dx, dy, drawW, drawH, null);
            } else {
                Color[] palette = pickInitialsPalette(fullName);
                g2.setPaint(new GradientPaint(0, 0, palette[0], size, size, palette[1]));
                g2.fill(circle);

                String initials = extractInitials(fullName);
                int fontSize = Math.max(10, (int) Math.round(size * 0.36));
                g2.setFont(new Font("Segoe UI", Font.BOLD, fontSize));
                FontMetrics fm = g2.getFontMetrics();
                int tx = (size - fm.stringWidth(initials)) / 2;
                int ty = (size - fm.getHeight()) / 2 + fm.getAscent();
                g2.setColor(DesktopTheme.TEXT);
                g2.drawString(initials, tx, ty);
            }

            g2.setClip(prevClip);
            g2.setColor(AVATAR_BORDER);
            g2.setStroke(new BasicStroke(1.0f));
            g2.draw(new Ellipse2D.Double(0.5, 0.5, size - 1.0, size - 1.0));
        } finally {
            g2.dispose();
        }
        return canvas;
    }

    public static BufferedImage loadSyncIfLocal(String photoRef) {
        if (photoRef == null || photoRef.isBlank()) {
            return null;
        }
        String trimmed = photoRef.trim();
        BufferedImage cached = RAW_CACHE.get(trimmed);
        if (cached != null) {
            return cached;
        }
        if (isRemoteHttp(trimmed)) {
            return null;
        }
        try {
            BufferedImage img = null;
            if (trimmed.startsWith("/")) {
                URL res = CircularAvatarView.class.getResource(trimmed);
                if (res != null) {
                    img = ImageIO.read(res);
                }
            }
            if (img == null && trimmed.toLowerCase(Locale.ROOT).startsWith("file:")) {
                File f = new File(URI.create(trimmed));
                if (f.isFile()) {
                    img = ImageIO.read(f);
                }
            }
            if (img == null) {
                Path p = Path.of(trimmed);
                if (Files.isRegularFile(p)) {
                    img = ImageIO.read(p.toFile());
                }
            }
            if (img != null) {
                RAW_CACHE.put(trimmed, img);
            }
            return img;
        } catch (Exception ignored) {
            return null;
        }
    }

    public static BufferedImage loadRemoteImage(String urlText) {
        if (urlText == null || urlText.isBlank()) {
            return null;
        }
        String trimmed = urlText.trim();
        BufferedImage cached = RAW_CACHE.get(trimmed);
        if (cached != null) {
            return cached;
        }
        try {
            URL url = URI.create(trimmed).toURL();
            String proto = url.getProtocol();
            if (!"http".equalsIgnoreCase(proto) && !"https".equalsIgnoreCase(proto)) {
                return null;
            }
            URLConnection conn = url.openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            try (InputStream in = conn.getInputStream()) {
                byte[] bytes = in.readNBytes(MAX_REMOTE_BYTES + 1);
                if (bytes.length > MAX_REMOTE_BYTES) {
                    return null;
                }
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
                if (img != null) {
                    RAW_CACHE.put(trimmed, img);
                }
                return img;
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    public static String extractInitials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "AC";
        }
        String base = fullName.trim();
        int dashIdx = base.indexOf(" - ");
        if (dashIdx > 0) {
            base = base.substring(0, dashIdx).trim();
        }
        String[] parts = base.split("\\s+");
        StringBuilder sb = new StringBuilder(2);
        for (String p : parts) {
            if (!p.isEmpty() && Character.isLetterOrDigit(p.charAt(0))) {
                sb.append(Character.toUpperCase(p.charAt(0)));
                if (sb.length() == 2) {
                    break;
                }
            }
        }
        return sb.length() == 0 ? "AC" : sb.toString();
    }

    private static boolean isRemoteHttp(String ref) {
        if (ref == null) {
            return false;
        }
        String lower = ref.trim().toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    private static Color[] pickInitialsPalette(String seedText) {
        int hash = seedText == null ? 0 : Math.abs(seedText.hashCode());
        return switch (hash % 5) {
            case 0 -> new Color[]{new Color(0x9A, 0x34, 0x12), new Color(0x1E, 0x1B, 0x4B)};
            case 1 -> new Color[]{new Color(0x0E, 0x74, 0x90), new Color(0x0F, 0x17, 0x2A)};
            case 2 -> new Color[]{new Color(0x04, 0x78, 0x57), new Color(0x0F, 0x17, 0x2A)};
            case 3 -> new Color[]{new Color(0x6D, 0x28, 0xD9), new Color(0x1E, 0x1B, 0x4B)};
            default -> new Color[]{new Color(0xB4, 0x53, 0x09), new Color(0x1E, 0x29, 0x3B)};
        };
    }
}
