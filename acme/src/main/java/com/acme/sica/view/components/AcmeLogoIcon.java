package com.acme.sica.view.components;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

/**
 * Emblema vectorial Java2D "ACME Coyote & Correcaminos":
 * Escudo hexagonal redondeado con borde metálico arena dorada (#E6A15C) y fondo noche desértica (#181926),
 * integrando las siluetas estilizadas de El Coyote (terracota/canela #A45A32/#D97742 y hocico #E6C7A8)
 * y El Correcaminos (azul eléctrico #1D4ED8/#38BDF8, pico naranja #F59E0B y estelas cinéticas).
 */
public final class AcmeLogoIcon implements Icon {
    private static final Color SHIELD_DARK = new Color(0x18, 0x19, 0x26);
    private static final Color SHIELD_CENTER = new Color(0x28, 0x21, 0x38);
    private static final Color GOLD_LIGHT = new Color(0xF3, 0xC1, 0x78);
    private static final Color GOLD_METALLIC = new Color(0xE6, 0xA1, 0x5C);
    private static final Color GOLD_DEEP = new Color(0x9E, 0x58, 0x2A);

    private static final Color COYOTE_DARK = new Color(0xA4, 0x5A, 0x32);
    private static final Color COYOTE_LIGHT = new Color(0xD9, 0x77, 0x42);
    private static final Color COYOTE_MUZZLE = new Color(0xE6, 0xC7, 0xA8);

    private static final Color RUNNER_DEEP_BLUE = new Color(0x1D, 0x4E, 0xD8);
    private static final Color RUNNER_CYAN = new Color(0x38, 0xBD, 0xF8);
    private static final Color RUNNER_BEAK = new Color(0xF5, 0x9E, 0x0B);

    private final int size;

    public AcmeLogoIcon(int size) {
        this.size = Math.max(28, size);
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            // Lienzo virtual normalizado de 100x100
            double scale = size / 100.0;
            g2.translate(x, y);
            g2.scale(scale, scale);

            Path2D outerShield = createHexShield(50.0, 50.0, 46.5);
            Path2D innerShield = createHexShield(50.0, 50.0, 42.0);

            // 1. Borde metálico exterior Arena Dorada
            g2.setPaint(new GradientPaint(10f, 6f, GOLD_LIGHT, 90f, 94f, GOLD_DEEP));
            g2.fill(outerShield);

            // 2. Interior Noche Desértica con resplandor crepuscular
            g2.setPaint(new RadialGradientPaint(
                    new Point2D.Float(52f, 44f),
                    44f,
                    new float[]{0f, 0.7f, 1f},
                    new Color[]{SHIELD_CENTER, SHIELD_DARK, new Color(0x12, 0x13, 0x1C)}
            ));
            g2.fill(innerShield);

            Shape oldClip = g2.getClip();
            g2.clip(innerShield);

            // Horizonte desértico sutil al fondo del escudo
            Path2D dune = new Path2D.Double();
            dune.moveTo(4, 78);
            dune.quadTo(34, 68, 62, 74);
            dune.quadTo(82, 78, 96, 70);
            dune.lineTo(96, 98);
            dune.lineTo(4, 98);
            dune.closePath();
            g2.setColor(new Color(0xD9, 0x5D, 0x39, 42));
            g2.fill(dune);

            // 3. Silueta estilizada de EL COYOTE (perfil izquierdo decidido con orejas largas)
            paintCoyoteEmblem(g2);

            // 4. Silueta estilizada de EL CORRECAMINOS (primer plano derecho + líneas cinéticas)
            paintRoadRunnerEmblem(g2);

            g2.setClip(oldClip);

            // Filete interior dorado fino
            g2.setColor(new Color(GOLD_METALLIC.getRed(), GOLD_METALLIC.getGreen(), GOLD_METALLIC.getBlue(), 180));
            g2.setStroke(new BasicStroke(1.5f));
            g2.draw(innerShield);
        } finally {
            g2.dispose();
        }
    }

    private static void paintCoyoteEmblem(Graphics2D g2) {
        // Oreja trasera larga
        Path2D backEar = new Path2D.Double();
        backEar.moveTo(25, 42);
        backEar.quadTo(17, 22, 23, 14);
        backEar.quadTo(29, 23, 31, 39);
        backEar.closePath();
        g2.setColor(COYOTE_DARK);
        g2.fill(backEar);

        // Oreja principal larga e inclinada + cabeza y cuello en terracota/canela
        Path2D headNeck = new Path2D.Double();
        headNeck.moveTo(22, 82);
        headNeck.quadTo(23, 60, 27, 46);
        headNeck.quadTo(24, 26, 33, 15); // Punta oreja principal
        headNeck.quadTo(38, 26, 36, 40);
        headNeck.quadTo(43, 39, 47, 44); // Ceja decidida
        headNeck.lineTo(42, 48);
        headNeck.lineTo(45, 58);
        headNeck.quadTo(38, 69, 36, 84);
        headNeck.closePath();
        g2.setPaint(new GradientPaint(22f, 18f, COYOTE_LIGHT, 42f, 80f, COYOTE_DARK));
        g2.fill(headNeck);

        // Interior cálido de la oreja
        Path2D innerEar = new Path2D.Double();
        innerEar.moveTo(29.5, 38);
        innerEar.quadTo(28.5, 26, 32.8, 19);
        innerEar.quadTo(35.2, 27, 33.8, 38);
        innerEar.closePath();
        g2.setColor(COYOTE_MUZZLE);
        g2.fill(innerEar);

        // Hocico alargado beige claro (#E6C7A8)
        Path2D muzzle = new Path2D.Double();
        muzzle.moveTo(39, 47);
        muzzle.quadTo(51, 47, 58, 50);
        muzzle.quadTo(55, 56, 42, 57);
        muzzle.quadTo(48, 59, 52, 60);
        muzzle.quadTo(43, 63, 35, 58);
        muzzle.closePath();
        g2.setColor(COYOTE_MUZZLE);
        g2.fill(muzzle);

        // Punta de nariz oscura y ojo ámbar decidido
        g2.setColor(SHIELD_DARK);
        g2.fill(new Ellipse2D.Double(56.0, 48.2, 3.8, 2.8));

        g2.setColor(GOLD_LIGHT);
        g2.fill(new Ellipse2D.Double(39.2, 43.2, 4.6, 3.4));
        g2.setColor(SHIELD_DARK);
        g2.fill(new Ellipse2D.Double(41.2, 44.0, 2.0, 2.2));
        // Ceja fruncida de determinación
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(37.5, 42.2, 45.2, 44.0));
    }

    private static void paintRoadRunnerEmblem(Graphics2D g2) {
        // Líneas cinéticas de velocidad (estelas cian y doradas)
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(0x38, 0xBD, 0xF8, 195));
        g2.draw(new Line2D.Double(28, 68, 50, 68));
        g2.draw(new Line2D.Double(34, 74, 55, 74));
        g2.setColor(new Color(0xF5, 0x9E, 0x0B, 175));
        g2.draw(new Line2D.Double(39, 80, 58, 80));

        // Plumas de cola aerodinámica y cuerpo azul eléctrico
        Path2D bodyTail = new Path2D.Double();
        bodyTail.moveTo(40, 64);
        bodyTail.quadTo(48, 59, 57, 63);
        bodyTail.quadTo(65, 62, 70, 52); // Cuello esbelto inclinado hacia adelante
        bodyTail.lineTo(74, 54);
        bodyTail.quadTo(69, 66, 62, 71);
        bodyTail.quadTo(53, 73, 45, 69);
        bodyTail.lineTo(36, 67);
        bodyTail.closePath();
        g2.setPaint(new GradientPaint(38f, 68f, RUNNER_DEEP_BLUE, 74f, 50f, RUNNER_CYAN));
        g2.fill(bodyTail);

        // Cresta despeinada hacia atrás en azul eléctrico brillante (#38BDF8)
        Path2D crest = new Path2D.Double();
        crest.moveTo(71, 43);
        crest.quadTo(61, 35, 55, 37);
        crest.lineTo(63, 42);
        crest.lineTo(56, 44);
        crest.lineTo(65, 47);
        crest.quadTo(61, 49, 66, 51);
        crest.quadTo(74, 52, 76, 47);
        crest.quadTo(76, 43, 71, 43);
        crest.closePath();
        g2.setPaint(new GradientPaint(56f, 38f, RUNNER_CYAN, 76f, 49f, RUNNER_DEEP_BLUE));
        g2.fill(crest);

        // Pico aerodinámico naranja/amarillo (#F59E0B) y patas veloces
        Path2D beak = new Path2D.Double();
        beak.moveTo(74, 46);
        beak.lineTo(88, 48.5);
        beak.lineTo(75, 51.8);
        beak.quadTo(82, 53.0, 85, 53.5);
        beak.lineTo(73, 53.2);
        beak.closePath();
        g2.setColor(RUNNER_BEAK);
        g2.fill(beak);

        // Remolino cinético de patas en carrera
        g2.setColor(RUNNER_BEAK);
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Ellipse2D.Double(55, 71, 14, 9));
        g2.draw(new Line2D.Double(59, 69, 63, 76));

        // Ojo vivo del Correcaminos
        g2.setColor( Color.WHITE );
        g2.fill(new Ellipse2D.Double(71.2, 45.4, 3.6, 3.6));
        g2.setColor(SHIELD_DARK);
        g2.fill(new Ellipse2D.Double(72.6, 46.2, 1.8, 1.8));
    }

    private static Path2D createHexShield(double cx, double cy, double r) {
        Path2D path = new Path2D.Double();
        int sides = 6;
        double cornerPull = 0.16;
        double[] vx = new double[sides];
        double[] vy = new double[sides];
        for (int i = 0; i < sides; i++) {
            double angle = Math.toRadians(-90.0 + i * 60.0);
            vx[i] = cx + Math.cos(angle) * r;
            vy[i] = cy + Math.sin(angle) * r;
        }
        for (int i = 0; i < sides; i++) {
            int prev = (i + sides - 1) % sides;
            int next = (i + 1) % sides;
            double sx = vx[i] + (vx[prev] - vx[i]) * cornerPull;
            double sy = vy[i] + (vy[prev] - vy[i]) * cornerPull;
            double ex = vx[i] + (vx[next] - vx[i]) * cornerPull;
            double ey = vy[i] + (vy[next] - vy[i]) * cornerPull;
            if (i == 0) {
                path.moveTo(sx, sy);
            } else {
                path.lineTo(sx, sy);
            }
            path.quadTo(vx[i], vy[i], ex, ey);
        }
        path.closePath();
        return path;
    }
}
