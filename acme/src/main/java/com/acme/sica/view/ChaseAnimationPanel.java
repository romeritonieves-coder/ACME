package com.acme.sica.view;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Componente de animación 2D (~60 FPS / 16ms) para LoginFrame (modo completo)
 * y el banner superior de DashboardPanel / DesertHeroBanner (modo compacto).
 *
 * Incluye:
 * - Restauración exacta en blanco sólido (#FFFFFF) del interior ocular de correcaminos.png.
 * - Precarga y escalado bicúbico único para modo normal y modo compacto.
 * - Torbellino circular giratorio en las patas del Correcaminos y salto parabólico (40%–65%).
 * - Choque del Coyote contra el muro (#161B22 / #30363D) con aplastamiento (0–180ms),
 *   rebote + caída de espaldas a -90° (180–650ms) y estrellitas + desvanecimiento (650–1200ms).
 */
public final class ChaseAnimationPanel extends JPanel {
    private static final Logger LOGGER = Logger.getLogger(ChaseAnimationPanel.class.getName());

    private static final int FULL_PANEL_HEIGHT = 96;
    private static final int COMPACT_PANEL_HEIGHT = 54;

    private static final int RR_FULL_HEIGHT = 56;
    private static final int COYOTE_FULL_HEIGHT = 48;
    private static final int RR_COMPACT_HEIGHT = 35;
    private static final int COYOTE_COMPACT_HEIGHT = 30;

    // Paleta del muro y efectos acorde a SICA
    private static final Color WALL_FILL = new Color(0x16, 0x1B, 0x22);
    private static final Color WALL_BORDER = new Color(0x30, 0x36, 0x3D);
    private static final Color WALL_HIGHLIGHT = new Color(0x48, 0x4F, 0x58, 150);

    private static final Color WHIRL_ORANGE = new Color(217, 119, 54, 180);
    private static final Color WHIRL_BROWN = new Color(164, 90, 50, 165);
    private static final Color WHIRL_GRAY = new Color(220, 226, 234, 155);
    private static final Color SPEED_STREAK_CYAN = new Color(56, 189, 248, 130);
    private static final Color DUST_SAND = new Color(230, 161, 92);
    private static final Color STAR_GOLD = new Color(0xFB, 0xBF, 0x24);
    private static final Color STAR_CREAM = new Color(0xFF, 0xFA, 0xEB);

    // Tiempos de coreografía (milisegundos)
    private static final double COYOTE_ENTRY_DELAY_MS = 260.0;
    private static final double IMPACT_SQUASH_END_MS = 180.0;
    private static final double IMPACT_FALL_END_MS = 650.0;
    private static final double IMPACT_FADE_END_MS = 1200.0;
    private static final double RESTART_WAIT_MS = 1400.0;

    private static final double COYOTE_BOUNCE_SPEED = 19.0;

    // Sprites precargados y escalados una sola vez
    private static final BufferedImage ROAD_RUNNER_RAW = loadRawSprite("/img/correcaminos.png", true);
    private static final BufferedImage COYOTE_RAW = loadRawSprite("/img/coyote.png", false);

    private static final BufferedImage ROAD_RUNNER_FULL = scaleBicubic(ROAD_RUNNER_RAW, RR_FULL_HEIGHT);
    private static final BufferedImage ROAD_RUNNER_COMPACT = scaleBicubic(ROAD_RUNNER_RAW, RR_COMPACT_HEIGHT);
    private static final BufferedImage COYOTE_FULL = scaleBicubic(COYOTE_RAW, COYOTE_FULL_HEIGHT);
    private static final BufferedImage COYOTE_COMPACT = scaleBicubic(COYOTE_RAW, COYOTE_COMPACT_HEIGHT);

    private enum CoyotePhase {
        WAITING_ENTRY,
        RUNNING,
        IMPACTO,
        WAIT_RESTART
    }

    private final boolean compactMode;
    private final double scaleFactor;
    private final BufferedImage rrSprite;
    private final BufferedImage coyoteSprite;
    private final Timer animationTimer;
    private final List<DustParticle> dustParticles = new ArrayList<>();

    private long lastTickNanos;
    private double cycleElapsedMs;
    private double phaseElapsedMs;

    private double rrX;
    private double legWhirlAngle;
    private double dizzyStarAngle;
    private int rrDustCounter;

    private double coyoteX;
    private CoyotePhase coyotePhase = CoyotePhase.WAITING_ENTRY;
    private int coyoteDustCounter;

    public ChaseAnimationPanel() {
        this(false);
    }

    public ChaseAnimationPanel(boolean compactMode) {
        this.compactMode = compactMode;
        this.scaleFactor = compactMode ? 0.64 : 1.0;
        this.rrSprite = compactMode ? ROAD_RUNNER_COMPACT : ROAD_RUNNER_FULL;
        this.coyoteSprite = compactMode ? COYOTE_COMPACT : COYOTE_FULL;

        int prefH = compactMode ? COMPACT_PANEL_HEIGHT : FULL_PANEL_HEIGHT;
        setOpaque(false);
        setPreferredSize(new Dimension(compactMode ? 480 : 640, prefH));
        setMinimumSize(new Dimension(compactMode ? 240 : 320, prefH));
        resetCycle();

        this.animationTimer = new Timer(16, e -> onTick());
        this.animationTimer.setCoalesce(true);
    }

    public boolean isCompactMode() {
        return compactMode;
    }

    private static BufferedImage loadRawSprite(String resourcePath, boolean restoreEyes) {
        try {
            URL url = ChaseAnimationPanel.class.getResource(resourcePath);
            if (url == null) {
                LOGGER.warning(() -> "Sprite resource not found: " + resourcePath);
                return null;
            }
            BufferedImage raw = ImageIO.read(url);
            if (raw == null || raw.getWidth() <= 0 || raw.getHeight() <= 0) {
                return null;
            }
            return restoreEyes ? restoreRoadRunnerEyes(raw) : raw;
        } catch (IOException | RuntimeException ex) {
            LOGGER.log(Level.WARNING, "Unable to load sprite resource: " + resourcePath, ex);
            return null;
        }
    }

    /**
     * Rellena con blanco sólido (#FFFFFF) el interior encerrado de los ojos del Correcaminos
     * que quedó transparente tras remover el fondo, componiendo suavemente los bordes internos
     * de pupila y contorno para preservar el antialiasing sobre fondos oscuros.
     */
    private static BufferedImage restoreRoadRunnerEyes(BufferedImage source) {
        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage copy = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        try {
            g.drawImage(source, 0, 0, null);
        } finally {
            g.dispose();
        }

        // BFS 4-conexo desde los bordes exteriores para distinguir el fondo externo de las cavidades oculares
        boolean[] exterior = new boolean[w * h];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int alphaWallThreshold = 120;

        for (int x = 0; x < w; x++) {
            enqueueIfExterior(copy, exterior, queue, w, x, 0, alphaWallThreshold);
            enqueueIfExterior(copy, exterior, queue, w, x, h - 1, alphaWallThreshold);
        }
        for (int y = 0; y < h; y++) {
            enqueueIfExterior(copy, exterior, queue, w, 0, y, alphaWallThreshold);
            enqueueIfExterior(copy, exterior, queue, w, w - 1, y, alphaWallThreshold);
        }

        while (!queue.isEmpty()) {
            int cur = queue.removeFirst();
            int cx = cur % w;
            int cy = cur / w;
            if (cx > 0) {
                enqueueIfExterior(copy, exterior, queue, w, cx - 1, cy, alphaWallThreshold);
            }
            if (cx + 1 < w) {
                enqueueIfExterior(copy, exterior, queue, w, cx + 1, cy, alphaWallThreshold);
            }
            if (cy > 0) {
                enqueueIfExterior(copy, exterior, queue, w, cx, cy - 1, alphaWallThreshold);
            }
            if (cy + 1 < h) {
                enqueueIfExterior(copy, exterior, queue, w, cx, cy + 1, alphaWallThreshold);
            }
        }

        // Región anatómica de los ojos del Correcaminos (x: 85%..97%, y: 13%..23%)
        int minX = Math.max(0, (int) (w * 0.85));
        int maxX = Math.min(w - 1, (int) (w * 0.97));
        int minY = Math.max(0, (int) (h * 0.13));
        int maxY = Math.min(h - 1, (int) (h * 0.23));

        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                if (exterior[y * w + x]) {
                    continue;
                }
                int argb = copy.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                if (a < 255) {
                    int r = (argb >>> 16) & 0xFF;
                    int gr = (argb >>> 8) & 0xFF;
                    int b = argb & 0xFF;
                    int outR = (r * a + 255 * (255 - a) + 127) / 255;
                    int outG = (gr * a + 255 * (255 - a) + 127) / 255;
                    int outB = (b * a + 255 * (255 - a) + 127) / 255;
                    copy.setRGB(x, y, (0xFF << 24) | (outR << 16) | (outG << 8) | outB);
                }
            }
        }
        return copy;
    }

    private static void enqueueIfExterior(BufferedImage img, boolean[] exterior,
                                          ArrayDeque<Integer> queue, int w, int x, int y, int threshold) {
        int idx = y * w + x;
        if (exterior[idx]) {
            return;
        }
        int alpha = (img.getRGB(x, y) >>> 24) & 0xFF;
        if (alpha < threshold) {
            exterior[idx] = true;
            queue.addLast(idx);
        }
    }

    private static BufferedImage scaleBicubic(BufferedImage raw, int targetHeight) {
        if (raw == null || raw.getWidth() <= 0 || raw.getHeight() <= 0) {
            return null;
        }
        double ratio = (double) raw.getWidth() / raw.getHeight();
        int targetWidth = Math.max(1, (int) Math.round(targetHeight * ratio));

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
        return scaled;
    }

    public void startAnimation() {
        if (!animationTimer.isRunning()) {
            lastTickNanos = System.nanoTime();
            animationTimer.start();
        }
    }

    public void stopAnimation() {
        animationTimer.stop();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        startAnimation();
    }

    @Override
    public void removeNotify() {
        stopAnimation();
        dustParticles.clear();
        super.removeNotify();
    }

    private void resetCycle() {
        int rrW = spriteWidth(rrSprite, compactMode ? 40 : 64);
        int coyW = spriteWidth(coyoteSprite, compactMode ? 42 : 68);
        this.cycleElapsedMs = 0.0;
        this.phaseElapsedMs = 0.0;
        this.rrX = -rrW - 22.0;
        this.coyoteX = -coyW - 34.0;
        this.coyotePhase = CoyotePhase.WAITING_ENTRY;
        this.rrDustCounter = 0;
        this.coyoteDustCounter = 0;
        this.dustParticles.clear();
    }

    private void onTick() {
        long now = System.nanoTime();
        double dtSeconds = (now - lastTickNanos) / 1_000_000_000.0;
        lastTickNanos = now;
        if (dtSeconds <= 0.0 || dtSeconds > 0.1) {
            dtSeconds = 0.016;
        }
        double dtMs = dtSeconds * 1000.0;
        cycleElapsedMs += dtMs;

        int panelW = Math.max(getWidth(), compactMode ? 480 : 640);
        int panelH = Math.max(getHeight(), compactMode ? COMPACT_PANEL_HEIGHT : FULL_PANEL_HEIGHT);
        double groundY = panelH - (compactMode ? 6.0 : 9.0);
        double wallX = getWallX(panelW);

        int rrW = spriteWidth(rrSprite, compactMode ? 40 : 64);
        int coyW = spriteWidth(coyoteSprite, compactMode ? 42 : 68);

        double rrSpeed = (compactMode ? 410.0 : 470.0);
        double coyoteSpeed = (compactMode ? 340.0 : 390.0);

        // 1. Avance del Correcaminos y rotación del torbellino de patas
        rrX += rrSpeed * dtSeconds;
        legWhirlAngle += 0.62 * (dtMs / 16.0);
        if (legWhirlAngle > Math.PI * 20.0) {
            legWhirlAngle -= Math.PI * 20.0;
        }
        dizzyStarAngle += 0.16 * (dtMs / 16.0);
        if (dizzyStarAngle > Math.PI * 20.0) {
            dizzyStarAngle -= Math.PI * 20.0;
        }

        double rrCenterX = rrX + rrW * 0.5;
        boolean rrJumping = isRoadRunnerJumping(rrCenterX, panelW);
        if (!rrJumping && rrX > -rrW * 0.5 && rrX < panelW + 20) {
            rrDustCounter++;
            if (rrDustCounter % 3 == 0) {
                spawnDust(rrX + rrW * 0.22, groundY - 2.5 * scaleFactor, -1.4 * scaleFactor, 5.4 * scaleFactor);
            }
        }

        // 2. Máquina de estados de Wile E. Coyote
        switch (coyotePhase) {
            case WAITING_ENTRY -> {
                if (cycleElapsedMs >= COYOTE_ENTRY_DELAY_MS) {
                    coyotePhase = CoyotePhase.RUNNING;
                    phaseElapsedMs = 0.0;
                }
            }
            case RUNNING -> {
                coyoteX += coyoteSpeed * dtSeconds;
                coyoteDustCounter++;
                if (coyoteDustCounter % 4 == 0 && coyoteX > -coyW * 0.4) {
                    spawnDust(coyoteX + coyW * 0.18, groundY - 2.0 * scaleFactor, -1.0 * scaleFactor, 6.0 * scaleFactor);
                }

                // Colisión frontal con el muro derecho
                double coyoteFrontX = coyoteX + coyW * 0.86;
                if (coyoteFrontX >= wallX) {
                    coyotePhase = CoyotePhase.IMPACTO;
                    phaseElapsedMs = 0.0;
                    spawnDust(wallX - 5.0 * scaleFactor, groundY - 5.0 * scaleFactor, -1.6 * scaleFactor, 8.0 * scaleFactor);
                    spawnDust(wallX - 9.0 * scaleFactor, groundY - 14.0 * scaleFactor, -2.0 * scaleFactor, 6.5 * scaleFactor);
                }
            }
            case IMPACTO -> {
                double prevMs = phaseElapsedMs;
                phaseElapsedMs += dtMs;
                // Pequeña nube de polvo al caer de espaldas contra el suelo (~630ms)
                if (prevMs < IMPACT_FALL_END_MS - 20.0 && phaseElapsedMs >= IMPACT_FALL_END_MS - 20.0) {
                    int coyH = spriteHeight(coyoteSprite, compactMode ? COYOTE_COMPACT_HEIGHT : COYOTE_FULL_HEIGHT);
                    double backCenter = wallX - 20.0 * scaleFactor - coyH * 0.55;
                    spawnDust(backCenter, groundY - 2.0, -0.9 * scaleFactor, 6.8 * scaleFactor);
                    spawnDust(backCenter + coyH * 0.35, groundY - 2.0, 0.7 * scaleFactor, 5.8 * scaleFactor);
                }
                if (phaseElapsedMs >= IMPACT_FADE_END_MS) {
                    coyotePhase = CoyotePhase.WAIT_RESTART;
                    phaseElapsedMs = 0.0;
                }
            }
            case WAIT_RESTART -> {
                phaseElapsedMs += dtMs;
                if (phaseElapsedMs >= RESTART_WAIT_MS && rrX > panelW + 20) {
                    resetCycle();
                }
            }
        }

        // 3. Actualizar partículas de polvo
        Iterator<DustParticle> it = dustParticles.iterator();
        while (it.hasNext()) {
            DustParticle p = it.next();
            p.x += p.vx * (dtMs / 16.0);
            p.y += p.vy * (dtMs / 16.0);
            p.radius += 0.25 * scaleFactor * (dtMs / 16.0);
            p.alpha -= (float) (0.044 * (dtMs / 16.0));
            if (p.alpha <= 0.02f) {
                it.remove();
            }
        }

        repaint();
    }

    private void spawnDust(double x, double y, double vx, double radius) {
        if (dustParticles.size() < 36) {
            dustParticles.add(new DustParticle(x, y, vx, -0.20 * scaleFactor, radius));
        }
    }

    private static boolean isRoadRunnerJumping(double rrCenterX, int panelW) {
        double startX = panelW * 0.40;
        double endX = panelW * 0.65;
        return rrCenterX >= startX && rrCenterX <= endX;
    }

    private double getWallX(int panelW) {
        double margin = compactMode ? 30.0 : 44.0;
        return Math.max(140.0, panelW - margin);
    }

    private static int spriteWidth(BufferedImage img, int fallback) {
        return img != null ? img.getWidth() : fallback;
    }

    private static int spriteHeight(BufferedImage img, int fallback) {
        return img != null ? img.getHeight() : fallback;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth();
        int h = getHeight();
        if (w <= 20 || h <= 16) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            double groundY = h - (compactMode ? 6.0 : 9.0);
            double wallX = getWallX(w);

            // 1. Línea de suelo sutil
            paintGroundTrack(g2, w, groundY);

            // 2. Nubes de polvo
            paintDustParticles(g2);

            // 3. Muro sobrio a la derecha (#161B22 / #30363D)
            paintWall(g2, wallX, groundY);

            // 4. Correcaminos (ojos blancos nítidos, torbellino de patas y salto 40%–65%)
            paintRoadRunner(g2, w, groundY);

            // 5. Wile E. Coyote (carrera, choque 0–180ms, caída de espaldas 180–650ms, estrellitas + fade 650–1200ms)
            paintCoyote(g2, wallX, groundY);
        } finally {
            g2.dispose();
        }
    }

    private void paintGroundTrack(Graphics2D g2, int w, double groundY) {
        double trackH = compactMode ? 3.5 : 5.0;
        g2.setColor(new Color(0x16, 0x1B, 0x22, compactMode ? 105 : 130));
        g2.fill(new RoundRectangle2D.Double(8, groundY, w - 16, trackH, trackH, trackH));

        g2.setColor(new Color(230, 161, 92, compactMode ? 55 : 68));
        g2.setStroke(new BasicStroke(1.0f));
        g2.draw(new Line2D.Double(10, groundY, w - 10, groundY));
    }

    private void paintDustParticles(Graphics2D g2) {
        for (DustParticle p : dustParticles) {
            int a = Math.max(0, Math.min(180, Math.round(p.alpha * 155f)));
            g2.setColor(new Color(DUST_SAND.getRed(), DUST_SAND.getGreen(), DUST_SAND.getBlue(), a));
            g2.fill(new Ellipse2D.Double(p.x - p.radius, p.y - p.radius * 0.68,
                    p.radius * 2.0, p.radius * 1.36));
        }
    }

    private void paintRoadRunner(Graphics2D g2, int panelW, double groundY) {
        int rrW = spriteWidth(rrSprite, compactMode ? 40 : 64);
        int rrH = spriteHeight(rrSprite, compactMode ? RR_COMPACT_HEIGHT : RR_FULL_HEIGHT);
        if (rrX > panelW + 40 || rrX + rrW < -40) {
            return;
        }

        double rrCenterX = rrX + rrW * 0.5;
        double jumpStartX = panelW * 0.40;
        double jumpEndX = panelW * 0.65;
        boolean jumping = rrCenterX >= jumpStartX && rrCenterX <= jumpEndX;

        double jumpHeight = compactMode ? 14.5 : 28.0;
        double jumpOffsetY = 0.0;
        double bodyTiltRad;
        if (jumping) {
            double progresoSalto = (rrCenterX - jumpStartX) / Math.max(1.0, (jumpEndX - jumpStartX));
            progresoSalto = Math.max(0.0, Math.min(1.0, progresoSalto));
            jumpOffsetY = -jumpHeight * Math.sin(progresoSalto * Math.PI);
            bodyTiltRad = -0.20 * Math.cos(progresoSalto * Math.PI);
        } else {
            bodyTiltRad = 0.025 * Math.sin(legWhirlAngle * 0.5);
        }

        double drawY = groundY - rrH + 2.0 * scaleFactor + jumpOffsetY;

        // Líneas horizontales de velocidad detrás del Correcaminos
        g2.setColor(SPEED_STREAK_CYAN);
        g2.setStroke(new BasicStroke((float) (1.5 * scaleFactor + 0.3), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(rrX - 26 * scaleFactor, drawY + rrH * 0.42, rrX - 3 * scaleFactor, drawY + rrH * 0.42));
        g2.setColor(new Color(220, 226, 234, 95));
        g2.draw(new Line2D.Double(rrX - 18 * scaleFactor, drawY + rrH * 0.62, rrX - 2 * scaleFactor, drawY + rrH * 0.62));

        // Dibujo del sprite del Correcaminos con inclinación suave
        AffineTransform oldTx = g2.getTransform();
        double pivotX = rrX + rrW * 0.52;
        double pivotY = drawY + rrH * 0.55;
        g2.rotate(bodyTiltRad, pivotX, pivotY);

        if (rrSprite != null) {
            g2.drawImage(rrSprite, (int) Math.round(rrX), (int) Math.round(drawY), null);
        } else {
            g2.setColor(DesktopTheme.SKY);
            g2.fill(new Ellipse2D.Double(rrX, drawY + 8 * scaleFactor, rrW * 0.8, rrH * 0.5));
        }
        g2.setTransform(oldTx);

        // Efecto de patas girando en círculo (oculto durante el salto 40%–65%)
        if (!jumping) {
            double whirlCx = rrX + rrW * 0.46;
            double whirlCy = groundY - 10.5 * scaleFactor;
            paintSpinningLegsWhirlwind(g2, whirlCx, whirlCy);
        }
    }

    private void paintSpinningLegsWhirlwind(Graphics2D g2, double cx, double cy) {
        AffineTransform saved = g2.getTransform();

        g2.translate(cx, cy);
        g2.scale(scaleFactor, scaleFactor);

        // Halo suave de velocidad
        g2.setColor(new Color(217, 119, 54, 42));
        g2.fill(new Ellipse2D.Double(-16, -9.5, 32, 19));

        // Elipse exterior rotando rápidamente (naranja/café suave)
        g2.rotate(legWhirlAngle);
        g2.setColor(WHIRL_ORANGE);
        g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Ellipse2D.Double(-14.5, -8.5, 29.0, 17.0));
        g2.draw(new Arc2D.Double(-16.0, -9.5, 32.0, 19.0, 20, 130, Arc2D.OPEN));

        // Segunda elipse concéntrica desfasada (café cálido)
        g2.rotate(1.15);
        g2.setColor(WHIRL_BROWN);
        g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Ellipse2D.Double(-11.0, -6.5, 22.0, 13.0));

        // Tercer arco interior en gris claro en contrarrotación
        g2.rotate(-legWhirlAngle * 1.8);
        g2.setColor(WHIRL_GRAY);
        g2.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Arc2D.Double(-8.5, -5.5, 17.0, 11.0, 0, 145, Arc2D.OPEN));
        g2.draw(new Arc2D.Double(-8.5, -5.5, 17.0, 11.0, 185, 135, Arc2D.OPEN));

        g2.setTransform(saved);
    }

    private void paintWall(Graphics2D g2, double wallX, double groundY) {
        double wallW = compactMode ? 14.0 : 20.0;
        double wallH = compactMode ? 42.0 : 68.0;
        double wallY = groundY - wallH + 2.5 * scaleFactor;

        g2.setColor(new Color(0, 0, 0, 95));
        g2.fill(new RoundRectangle2D.Double(wallX - 2.5 * scaleFactor, wallY + 2.5 * scaleFactor,
                wallW + 3.5 * scaleFactor, wallH, 4, 4));

        RoundRectangle2D.Double wallRect = new RoundRectangle2D.Double(wallX, wallY, wallW, wallH, 4, 4);
        g2.setColor(WALL_FILL);
        g2.fill(wallRect);

        g2.setColor(WALL_BORDER);
        g2.setStroke(new BasicStroke(1.0f));
        int rows = compactMode ? 4 : 5;
        for (int row = 1; row < rows; row++) {
            double ry = wallY + row * (wallH / rows);
            g2.draw(new Line2D.Double(wallX + 1, ry, wallX + wallW - 1, ry));
            double jointX = wallX + ((row % 2 == 0) ? wallW * 0.42 : wallW * 0.66);
            g2.draw(new Line2D.Double(jointX, ry - (wallH / rows), jointX, ry));
        }

        g2.setColor(WALL_HIGHLIGHT);
        g2.draw(new Line2D.Double(wallX + 1.5, wallY + 1.1, wallX + wallW - 1.5, wallY + 1.1));

        g2.setColor(WALL_BORDER);
        g2.setStroke(new BasicStroke(1.25f));
        g2.draw(wallRect);
    }

    private void paintCoyote(Graphics2D g2, double wallX, double groundY) {
        if (coyotePhase == CoyotePhase.WAITING_ENTRY || coyotePhase == CoyotePhase.WAIT_RESTART) {
            return;
        }
        int coyW = spriteWidth(coyoteSprite, compactMode ? 42 : 68);
        int coyH = spriteHeight(coyoteSprite, compactMode ? COYOTE_COMPACT_HEIGHT : COYOTE_FULL_HEIGHT);
        double bounceAmp = (compactMode ? 4.2 : 6.5);

        AffineTransform savedTx = g2.getTransform();
        Composite savedComp = g2.getComposite();

        if (coyotePhase == CoyotePhase.RUNNING) {
            double runSec = Math.max(0.0, (cycleElapsedMs - COYOTE_ENTRY_DELAY_MS) / 1000.0);
            double bounceY = Math.abs(Math.sin(runSec * COYOTE_BOUNCE_SPEED)) * bounceAmp;
            double drawY = groundY - coyH + 2.0 * scaleFactor - bounceY;

            g2.rotate(0.085, coyoteX + coyW * 0.5, drawY + coyH * 0.6);
            drawCoyoteImage(g2, coyoteX, drawY, coyW, coyH);
        } else if (coyotePhase == CoyotePhase.IMPACTO) {
            if (phaseElapsedMs <= IMPACT_SQUASH_END_MS) {
                // 1) Choque (0–180ms): scaleX = 0.60, scaleY = 1.12 + shake + líneas de impacto
                double shakeX = Math.sin(phaseElapsedMs * 1.05) * 2.2 * scaleFactor;
                double shakeY = Math.cos(phaseElapsedMs * 1.35) * 1.5 * scaleFactor;

                double scaleX = 0.60;
                double scaleY = 1.12;
                double squashedW = coyW * scaleX;
                double squashedH = coyH * scaleY;
                double anchorX = wallX - squashedW + 2.0 * scaleFactor + shakeX;
                double anchorY = groundY - squashedH + 2.0 * scaleFactor + shakeY;

                g2.translate(anchorX, anchorY);
                g2.scale(scaleX, scaleY);
                drawCoyoteImage(g2, 0, 0, coyW, coyH);
                g2.setTransform(savedTx);

                paintImpactSparks(g2, wallX, anchorY + squashedH * 0.42);
            } else {
                // 2) Rebote y caída de espaldas (180–650ms) + 3) Desvanecimiento con estrellitas (650–1200ms)
                double fallProgress = Math.min(1.0,
                        (phaseElapsedMs - IMPACT_SQUASH_END_MS) / (IMPACT_FALL_END_MS - IMPACT_SQUASH_END_MS));

                // Desplazamiento negativo en X al rebotar hacia atrás contra el muro
                double maxReboundX = 20.0 * scaleFactor;
                double reboundOffsetX = -maxReboundX * Math.sin(fallProgress * Math.PI * 0.5);

                // Recuperación suave del aplastamiento inicial
                double relax = Math.min(1.0, fallProgress * 2.8);
                double curScaleX = 0.60 + 0.40 * relax;
                double curScaleY = 1.12 - 0.12 * relax;

                // Rotación acelerada por gravedad desde 0° hasta -90° (-Math.PI / 2) pivotando desde su base
                double rotCurve = Math.pow(fallProgress, 1.65);
                double angleRad = -(Math.PI / 2.0) * rotCurve;

                // Opacidad: 1.0f hasta ~760ms y descenso suave hasta 0.0f a los 1200ms
                float alpha = 1.0f;
                if (phaseElapsedMs > IMPACT_FALL_END_MS) {
                    double fadeStart = IMPACT_FALL_END_MS + 110.0;
                    if (phaseElapsedMs > fadeStart) {
                        double fadeT = (phaseElapsedMs - fadeStart) / Math.max(1.0, (IMPACT_FADE_END_MS - fadeStart));
                        alpha = (float) Math.max(0.0, Math.min(1.0, 1.0 - fadeT));
                    }
                }
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

                double basePivotX = (wallX - coyW * 0.60 + 2.0 * scaleFactor) + reboundOffsetX;
                double settleDownY = (coyW * 0.15) * rotCurve;
                double basePivotY = groundY + settleDownY;

                g2.translate(basePivotX, basePivotY);
                g2.rotate(angleRad);
                g2.scale(curScaleX, curScaleY);
                drawCoyoteImage(g2, 0, -coyH, coyW, coyH);
                g2.setTransform(savedTx);

                // Estrellitas girando sobre su cabeza al quedar tumbado de espaldas (650–1200ms)
                if (phaseElapsedMs >= IMPACT_FALL_END_MS - 30.0 && alpha > 0.03f) {
                    double headCenterX = basePivotX - coyH * 0.74;
                    double headCenterY = groundY - coyW * 0.64;
                    paintDizzyStars(g2, headCenterX, headCenterY, alpha);
                }
            }
        }

        g2.setComposite(savedComp);
        g2.setTransform(savedTx);
    }

    private void drawCoyoteImage(Graphics2D g2, double x, double y, int coyW, int coyH) {
        if (coyoteSprite != null) {
            g2.drawImage(coyoteSprite, (int) Math.round(x), (int) Math.round(y), null);
        } else {
            g2.setColor(DesktopTheme.PRIMARY);
            g2.fill(new Ellipse2D.Double(x, y + 6 * scaleFactor, coyW * 0.85, coyH * 0.6));
        }
    }

    private void paintImpactSparks(Graphics2D g2, double wallX, double impactCenterY) {
        float fade = (float) Math.max(0.15, 1.0 - (phaseElapsedMs / IMPACT_SQUASH_END_MS) * 0.55);
        int alpha = Math.round(220 * fade);
        g2.setStroke(new BasicStroke((float) (1.6 * scaleFactor + 0.3), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        double[] angles = {-2.55, -2.05, 2.05, 2.55, 3.14};
        for (int i = 0; i < angles.length; i++) {
            double ang = angles[i];
            double inner = (4.5 + phaseElapsedMs * 0.02) * scaleFactor;
            double outer = inner + ((i % 2 == 0) ? 9.5 : 6.8) * scaleFactor;
            double x1 = wallX - 1.0 + Math.cos(ang) * inner;
            double y1 = impactCenterY + Math.sin(ang) * inner;
            double x2 = wallX - 1.0 + Math.cos(ang) * outer;
            double y2 = impactCenterY + Math.sin(ang) * outer;
            g2.setColor(i % 2 == 0
                    ? new Color(230, 161, 92, alpha)
                    : new Color(217, 93, 57, alpha));
            g2.draw(new Line2D.Double(x1, y1, x2, y2));
        }
    }

    private void paintDizzyStars(Graphics2D g2, double cx, double cy, float alpha) {
        Composite prev = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));

        double rx = 13.0 * scaleFactor;
        double ry = 4.6 * scaleFactor;

        // Órbita elíptica tenue sobre la cabeza del Coyote
        g2.setColor(new Color(251, 191, 36, 95));
        g2.setStroke(new BasicStroke(0.9f));
        g2.draw(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2.0, ry * 2.0));

        int starCount = 3;
        double starRadius = 3.8 * scaleFactor + 0.6;
        for (int i = 0; i < starCount; i++) {
            double theta = dizzyStarAngle + i * ((Math.PI * 2.0) / starCount);
            double sx = cx + Math.cos(theta) * rx;
            double sy = cy + Math.sin(theta) * ry;
            paintFourPointStar(g2, sx, sy, starRadius, (i % 2 == 0) ? STAR_GOLD : STAR_CREAM);
        }

        g2.setComposite(prev);
    }

    private static void paintFourPointStar(Graphics2D g2, double cx, double cy, double r, Color color) {
        double inner = r * 0.36;
        Path2D.Double star = new Path2D.Double();
        star.moveTo(cx, cy - r);
        star.lineTo(cx + inner, cy - inner);
        star.lineTo(cx + r, cy);
        star.lineTo(cx + inner, cy + inner);
        star.lineTo(cx, cy + r);
        star.lineTo(cx - inner, cy + inner);
        star.lineTo(cx - r, cy);
        star.lineTo(cx - inner, cy - inner);
        star.closePath();
        g2.setColor(color);
        g2.fill(star);
    }

    private static final class DustParticle {
        private double x;
        private double y;
        private final double vx;
        private final double vy;
        private double radius;
        private float alpha = 1.0f;

        private DustParticle(double x, double y, double vx, double vy, double radius) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.radius = radius;
        }
    }
}
