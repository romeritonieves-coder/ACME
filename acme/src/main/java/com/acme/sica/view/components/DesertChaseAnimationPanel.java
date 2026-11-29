package com.acme.sica.view.components;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Escena animada en Java2D (~50 FPS) del Coyote persiguiendo al Correcaminos
 * sobre la carretera del cañón desértico:
 * - Correcaminos veloz en azul eléctrico (#1D4ED8 / #38BDF8) y naranja (#F59E0B) con estelas cinéticas.
 * - Nubes de polvo (#E6A15C semitransparente) que nacen, se expanden y se desvanecen.
 * - Destello discreto ocasional de "BEEP! BEEP!" al cruzar el tramo central.
 * - Coyote detrás corriendo a zancadas con sus colores terracota/canela (#A45A32 / #D97742) y hocico (#E6C7A8).
 * Detiene automáticamente su Timer en removeNotify() para consumo cero fuera de pantalla.
 */
public final class DesertChaseAnimationPanel extends JComponent {
    private static final Color RUNNER_BLUE = new Color(0x1D, 0x4E, 0xD8);
    private static final Color RUNNER_CYAN = new Color(0x38, 0xBD, 0xF8);
    private static final Color RUNNER_ORANGE = new Color(0xF5, 0x9E, 0x0B);

    private static final Color COYOTE_DARK = new Color(0xA4, 0x5A, 0x32);
    private static final Color COYOTE_FUR = new Color(0xD9, 0x77, 0x42);
    private static final Color COYOTE_MUZZLE = new Color(0xE6, 0xC7, 0xA8);

    private final Timer chaseTimer;
    private final List<DustPuff> dustPuffs = new ArrayList<>();
    private final boolean paintRoadBackdrop;

    private double runnerX = -60.0;
    private double stridePhase = 0.0;
    private int tickCounter = 0;

    public DesertChaseAnimationPanel(boolean paintRoadBackdrop, int preferredHeight) {
        this.paintRoadBackdrop = paintRoadBackdrop;
        setOpaque(false);
        setPreferredSize(new Dimension(320, Math.max(26, preferredHeight)));
        this.chaseTimer = new Timer(20, e -> stepScene()); // 50 FPS estables
        this.chaseTimer.setCoalesce(true);
    }

    public void startAnimation() {
        if (!chaseTimer.isRunning() && isDisplayable()) {
            chaseTimer.start();
        }
    }

    public void stopAnimation() {
        chaseTimer.stop();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        startAnimation();
    }

    @Override
    public void removeNotify() {
        stopAnimation();
        super.removeNotify();
    }

    private void stepScene() {
        int w = Math.max(360, getWidth());
        runnerX += 3.9;
        stridePhase += 0.36;
        tickCounter++;

        double coyoteX = runnerX - 96.0;
        if (coyoteX > w + 90.0) {
            runnerX = -90.0;
            dustPuffs.clear();
        }

        double groundY = getHeight() - 5.0;
        if (tickCounter % 2 == 0 && runnerX > -20 && runnerX < w + 30) {
            dustPuffs.add(new DustPuff(runnerX - 14.0, groundY - 3.0, 4.5, true));
        }
        if (tickCounter % 3 == 0 && coyoteX > -20 && coyoteX < w + 30) {
            dustPuffs.add(new DustPuff(coyoteX - 12.0, groundY - 2.5, 4.0, false));
        }

        Iterator<DustPuff> it = dustPuffs.iterator();
        while (it.hasNext()) {
            DustPuff puff = it.next();
            puff.x -= 0.7;
            puff.y -= 0.18;
            puff.radius += 0.42;
            puff.alpha -= 0.048f;
            if (puff.alpha <= 0.02f) {
                it.remove();
            }
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 10 || h <= 10) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            double groundY = h - 5.0;

            if (paintRoadBackdrop) {
                paintDesertRoad(g2, w, h, groundY);
            } else {
                // Línea sutil de pista desértica
                g2.setColor(new Color(0xE6, 0xA1, 0x5C, 42));
                g2.setStroke(new BasicStroke(1.0f));
                g2.draw(new Line2D.Double(12, groundY + 1.5, w - 12, groundY + 1.5));
            }

            // 1. Nubes de polvo (#E6A15C semitransparente) expandiéndose y desvaneciéndose
            for (DustPuff puff : dustPuffs) {
                int a = Math.max(0, Math.min(130, Math.round(puff.alpha * 125f)));
                Color dustCol = puff.fastDust
                        ? new Color(0xE6, 0xA1, 0x5C, a)
                        : new Color(0xD9, 0x8A, 0x55, a);
                g2.setColor(dustCol);
                g2.fill(new Ellipse2D.Double(
                        puff.x - puff.radius, puff.y - puff.radius * 0.7,
                        puff.radius * 2.1, puff.radius * 1.4));
            }

            double coyoteX = runnerX - 96.0;

            // 2. El Coyote corriendo a zancadas detrás
            if (coyoteX > -70 && coyoteX < w + 60) {
                paintRunningCoyote(g2, coyoteX, groundY, stridePhase);
            }

            // 3. El Correcaminos cruzando velozmente delante + estela azul + "BEEP! BEEP!" discreto
            if (runnerX > -70 && runnerX < w + 70) {
                paintSpeedingRoadRunner(g2, runnerX, groundY, stridePhase);

                double centerDist = Math.abs(runnerX - w * 0.56);
                if (centerDist < 72.0) {
                    float beepAlpha = (float) (1.0 - (centerDist / 72.0));
                    paintDiscreteBeep(g2, runnerX + 14.0, groundY - 24.0, beepAlpha);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    private static void paintDesertRoad(Graphics2D g2, int w, int h, double groundY) {
        // Silueta lejana de mesetas
        Path2D ridge = new Path2D.Double();
        ridge.moveTo(0, groundY);
        ridge.lineTo(w * 0.14, groundY - 11);
        ridge.lineTo(w * 0.23, groundY - 11);
        ridge.lineTo(w * 0.28, groundY - 3);
        ridge.lineTo(w * 0.68, groundY - 4);
        ridge.lineTo(w * 0.75, groundY - 13);
        ridge.lineTo(w * 0.86, groundY - 13);
        ridge.lineTo(w * 0.91, groundY - 4);
        ridge.lineTo(w, groundY - 6);
        ridge.lineTo(w, h);
        ridge.lineTo(0, h);
        ridge.closePath();
        g2.setColor(new Color(0x1A, 0x17, 0x28, 175));
        g2.fill(ridge);

        // Carretera crepuscular con líneas discontinuas doradas
        g2.setColor(new Color(0x14, 0x13, 0x1E, 210));
        g2.fill(new RoundRectangle2D.Double(8, groundY - 3, w - 16, 7, 6, 6));
        g2.setColor(new Color(0xE6, 0xA1, 0x5C, 80));
        g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                10f, new float[]{8f, 10f}, 0f));
        g2.draw(new Line2D.Double(20, groundY + 0.5, w - 20, groundY + 0.5));
    }

    private static void paintSpeedingRoadRunner(Graphics2D g2, double x, double groundY, double phase) {
        double bob = Math.sin(phase * 2.2) * 1.1;
        double y = groundY - 11.0 + bob;

        // Estelas cinéticas azules y cian detrás del Correcaminos
        g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(0x38, 0xBD, 0xF8, 165));
        g2.draw(new Line2D.Double(x - 42, y + 2, x - 12, y + 2));
        g2.setColor(new Color(0x1D, 0x4E, 0xD8, 140));
        g2.draw(new Line2D.Double(x - 32, y + 6, x - 10, y + 6));

        // Remolino veloz de patas naranjas (efecto turbina clásica)
        g2.setColor(new Color(0xF5, 0x9E, 0x0B, 195));
        g2.setStroke(new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Ellipse2D.Double(x - 6, groundY - 8.5, 13, 7.5));
        double spokeAngle = phase * 3.4;
        g2.draw(new Line2D.Double(
                x + 0.5 - Math.cos(spokeAngle) * 5.0, groundY - 4.8 - Math.sin(spokeAngle) * 3.0,
                x + 0.5 + Math.cos(spokeAngle) * 5.0, groundY - 4.8 + Math.sin(spokeAngle) * 3.0
        ));

        // Cola horizontal y cuerpo aerodinámico azul eléctrico
        Path2D body = new Path2D.Double();
        body.moveTo(x - 19, y - 1);
        body.lineTo(x - 8, y + 1);
        body.quadTo(x, y - 2, x + 7, y + 1);
        body.quadTo(x + 12, y - 3, x + 16, y - 9); // Cuello lanzado hacia adelante
        body.lineTo(x + 18.5, y - 8);
        body.quadTo(x + 14, y + 1, x + 6, y + 5);
        body.quadTo(x - 3, y + 6, x - 16, y + 3);
        body.closePath();
        g2.setPaint(new GradientPaint((float) (x - 18), (float) y, RUNNER_BLUE, (float) (x + 18), (float) (y - 9), RUNNER_CYAN));
        g2.fill(body);

        // Cresta azul eléctrico hacia atrás
        Path2D crest = new Path2D.Double();
        crest.moveTo(x + 16, y - 12);
        crest.lineTo(x + 9, y - 15);
        crest.lineTo(x + 13, y - 11);
        crest.lineTo(x + 10, y - 10);
        crest.quadTo(x + 16, y - 8, x + 19, y - 10);
        crest.closePath();
        g2.setColor(RUNNER_CYAN);
        g2.fill(crest);

        // Pico amarillo/naranja
        Path2D beak = new Path2D.Double();
        beak.moveTo(x + 18, y - 10.5);
        beak.lineTo(x + 25.5, y - 9.2);
        beak.lineTo(x + 18, y - 7.8);
        beak.closePath();
        g2.setColor(RUNNER_ORANGE);
        g2.fill(beak);
    }

    private static void paintRunningCoyote(Graphics2D g2, double x, double groundY, double phase) {
        double stride = Math.sin(phase * 1.45);
        double bob = Math.abs(stride) * -2.2;
        double y = groundY - 12.0 + bob;

        // Cola tupida extendida hacia atrás
        Path2D tail = new Path2D.Double();
        tail.moveTo(x - 9, y + 3);
        tail.quadTo(x - 21, y + 1, x - 24, y + 5);
        tail.quadTo(x - 18, y + 8, x - 8, y + 5);
        tail.closePath();
        g2.setColor(COYOTE_DARK);
        g2.fill(tail);

        // Piernas en ciclo de zancada amplia
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(COYOTE_DARK);
        g2.draw(new Line2D.Double(x - 4, y + 5, x - 4 - stride * 8.5, groundY - 1));
        g2.setColor(COYOTE_FUR);
        g2.draw(new Line2D.Double(x + 4, y + 4, x + 4 + stride * 8.5, groundY - 1));

        // Torso inclinado en persecución
        Path2D torso = new Path2D.Double();
        torso.moveTo(x - 9, y + 2);
        torso.quadTo(x, y - 3, x + 9, y - 2);
        torso.lineTo(x + 12, y - 8);
        torso.lineTo(x + 15, y - 6);
        torso.quadTo(x + 10, y + 4, x - 7, y + 6);
        torso.closePath();
        g2.setPaint(new GradientPaint((float) (x - 9), (float) y, COYOTE_DARK, (float) (x + 14), (float) (y - 7), COYOTE_FUR));
        g2.fill(torso);

        // Brazos extendidos tratando de alcanzar al Correcaminos
        g2.setColor(COYOTE_FUR);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(x + 9, y - 1, x + 18, y - 2 + stride * 1.6));

        // Orejas largas echadas hacia atrás por la velocidad
        Path2D ears = new Path2D.Double();
        ears.moveTo(x + 12, y - 8);
        ears.lineTo(x + 4, y - 16);
        ears.lineTo(x + 14, y - 10);
        ears.lineTo(x + 7, y - 14);
        ears.closePath();
        g2.setColor(COYOTE_FUR);
        g2.fill(ears);

        // Cabeza y hocico beige claro (#E6C7A8)
        g2.fill(new Ellipse2D.Double(x + 10.5, y - 11.5, 6.5, 5.5));
        Path2D muzzle = new Path2D.Double();
        muzzle.moveTo(x + 15.5, y - 9.5);
        muzzle.lineTo(x + 22.5, y - 8.2);
        muzzle.lineTo(x + 15.5, y - 6.5);
        muzzle.closePath();
        g2.setColor(COYOTE_MUZZLE);
        g2.fill(muzzle);
    }

    private static void paintDiscreteBeep(Graphics2D g2, double x, double y, float intensity) {
        int alpha = Math.max(0, Math.min(200, Math.round(intensity * 185f)));
        if (alpha < 15) {
            return;
        }
        g2.setFont(new Font("Segoe UI", Font.BOLD | Font.ITALIC, 9));
        g2.setColor(new Color(0x38, 0xBD, 0xF8, alpha));
        g2.drawString("BEEP! BEEP!", (int) x, (int) Math.max(10, y));
    }

    private static final class DustPuff {
        private double x;
        private double y;
        private double radius;
        private float alpha = 0.85f;
        private final boolean fastDust;

        private DustPuff(double x, double y, double radius, boolean fastDust) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.fastDust = fastDust;
        }
    }
}
