package com.acme.sica.view;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;

/**
 * Íconos vectoriales nítidos dibujados en Java2D puro (KEY_ANTIALIASING + KEY_STROKE_CONTROL)
 * incluyendo biometría (huella, reconocimiento facial), lector NFC/RFID y módulos de gestión.
 */
public final class VectorIcons implements Icon {

    public enum Kind {
        HOME,
        GATE,
        APPROVALS,
        USER_BADGE,
        PEOPLE,
        COMPANIES,
        INCIDENTS,
        EVACUATION,
        AUDIT,
        LOGOUT,
        CALENDAR,
        REFRESH,
        SEARCH,
        FINGERPRINT,
        FACE_ID,
        RFID,
        UNLOCK,
        PLUS,
        EDIT
    }

    private final Kind kind;
    private final int size;
    private final Color fixedColor;

    private VectorIcons(Kind kind, int size, Color fixedColor) {
        this.kind = kind;
        this.size = Math.max(12, size);
        this.fixedColor = fixedColor;
    }

    public static Icon of(Kind kind, int size) {
        return new VectorIcons(kind, size, null);
    }

    public static Icon of(Kind kind, int size, Color color) {
        return new VectorIcons(kind, size, color);
    }

    public static Icon forModule(String moduleId, int size) {
        return of(kindForModule(moduleId), size, null);
    }

    public static Icon forModule(String moduleId, int size, Color color) {
        return of(kindForModule(moduleId), size, color);
    }

    public static Kind kindForModule(String moduleId) {
        if (moduleId == null) {
            return Kind.HOME;
        }
        String norm = moduleId.toLowerCase(Locale.ROOT);
        if (norm.startsWith("porter")) {
            return Kind.GATE;
        }
        if (norm.startsWith("aprob")) {
            return Kind.APPROVALS;
        }
        if (norm.startsWith("usuario")) {
            return Kind.USER_BADGE;
        }
        if (norm.startsWith("person")) {
            return Kind.PEOPLE;
        }
        if (norm.startsWith("empres")) {
            return Kind.COMPANIES;
        }
        if (norm.startsWith("incid")) {
            return Kind.INCIDENTS;
        }
        if (norm.startsWith("evac")) {
            return Kind.EVACUATION;
        }
        if (norm.startsWith("audit")) {
            return Kind.AUDIT;
        }
        return Kind.HOME;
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

            Color color = fixedColor != null
                    ? fixedColor
                    : (c != null && c.getForeground() != null ? c.getForeground() : DesktopTheme.TEXT);
            g2.setColor(color);

            double scale = size / 24.0;
            g2.translate(x, y);
            g2.scale(scale, scale);
            g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            switch (kind) {
                case HOME -> drawHome(g2);
                case GATE -> drawGate(g2);
                case APPROVALS -> drawApprovals(g2);
                case USER_BADGE -> drawUserBadge(g2);
                case PEOPLE -> drawPeople(g2);
                case COMPANIES -> drawCompanies(g2);
                case INCIDENTS -> drawIncidents(g2);
                case EVACUATION -> drawEvacuation(g2);
                case AUDIT -> drawAudit(g2);
                case LOGOUT -> drawLogout(g2);
                case CALENDAR -> drawCalendar(g2);
                case REFRESH -> drawRefresh(g2);
                case SEARCH -> drawSearch(g2);
                case FINGERPRINT -> drawFingerprint(g2);
                case FACE_ID -> drawFaceId(g2);
                case RFID -> drawRfid(g2);
                case UNLOCK -> drawUnlock(g2);
                case PLUS -> drawPlus(g2);
                case EDIT -> drawEdit(g2);
            }
        } finally {
            g2.dispose();
        }
    }

    private static void drawHome(Graphics2D g2) {
        Path2D roof = new Path2D.Double();
        roof.moveTo(3.0, 10.5);
        roof.lineTo(12.0, 3.2);
        roof.lineTo(21.0, 10.5);
        g2.draw(roof);

        Path2D body = new Path2D.Double();
        body.moveTo(5.5, 9.2);
        body.lineTo(5.5, 20.0);
        body.lineTo(18.5, 20.0);
        body.lineTo(18.5, 9.2);
        g2.draw(body);

        Path2D door = new Path2D.Double();
        door.moveTo(9.8, 20.0);
        door.lineTo(9.8, 13.8);
        door.lineTo(14.2, 13.8);
        door.lineTo(14.2, 20.0);
        g2.draw(door);
    }

    private static void drawGate(Graphics2D g2) {
        Path2D shield = new Path2D.Double();
        shield.moveTo(12.0, 2.8);
        shield.lineTo(19.5, 5.8);
        shield.lineTo(19.5, 11.8);
        shield.curveTo(19.5, 16.5, 16.2, 19.8, 12.0, 21.4);
        shield.curveTo(7.8, 19.8, 4.5, 16.5, 4.5, 11.8);
        shield.lineTo(4.5, 5.8);
        shield.closePath();
        g2.draw(shield);

        g2.draw(new Ellipse2D.Double(10.2, 9.0, 3.6, 3.6));
        g2.draw(new Line2D.Double(12.0, 12.8, 12.0, 16.2));
    }

    private static void drawApprovals(Graphics2D g2) {
        g2.draw(new Arc2D.Double(3.0, 3.0, 18.0, 18.0, 45.0, 295.0, Arc2D.OPEN));
        Path2D check = new Path2D.Double();
        check.moveTo(8.5, 12.2);
        check.lineTo(11.3, 15.0);
        check.lineTo(19.8, 6.2);
        g2.draw(check);
    }

    private static void drawUserBadge(Graphics2D g2) {
        g2.draw(new RoundRectangle2D.Double(3.5, 4.0, 17.0, 16.0, 3.5, 3.5));
        g2.draw(new Ellipse2D.Double(7.0, 7.6, 4.8, 4.8));
        Path2D shoulders = new Path2D.Double();
        shoulders.moveTo(5.6, 17.2);
        shoulders.curveTo(5.6, 14.5, 7.4, 13.4, 9.4, 13.4);
        shoulders.curveTo(11.4, 13.4, 13.2, 14.5, 13.2, 17.2);
        g2.draw(shoulders);
        g2.draw(new Line2D.Double(14.5, 9.5, 18.2, 9.5));
        g2.draw(new Line2D.Double(14.5, 13.0, 17.6, 13.0));
    }

    private static void drawPeople(Graphics2D g2) {
        g2.draw(new Ellipse2D.Double(6.2, 4.2, 6.8, 6.8));
        Path2D shoulders = new Path2D.Double();
        shoulders.moveTo(3.2, 19.8);
        shoulders.curveTo(3.2, 15.4, 6.2, 13.6, 9.6, 13.6);
        shoulders.curveTo(13.0, 13.6, 16.0, 15.4, 16.0, 19.8);
        g2.draw(shoulders);

        g2.draw(new Arc2D.Double(13.5, 4.8, 5.6, 5.6, -70, 200, Arc2D.OPEN));
        Path2D second = new Path2D.Double();
        second.moveTo(16.8, 13.8);
        second.curveTo(19.2, 14.3, 21.0, 16.2, 21.0, 19.8);
        g2.draw(second);
    }

    private static void drawCompanies(Graphics2D g2) {
        g2.draw(new RoundRectangle2D.Double(4.0, 3.5, 10.5, 17.0, 2.0, 2.0));
        Path2D annex = new Path2D.Double();
        annex.moveTo(14.5, 9.5);
        annex.lineTo(20.0, 9.5);
        annex.lineTo(20.0, 20.5);
        annex.lineTo(14.5, 20.5);
        g2.draw(annex);

        g2.draw(new Line2D.Double(7.4, 7.5, 8.6, 7.5));
        g2.draw(new Line2D.Double(10.6, 7.5, 11.8, 7.5));
        g2.draw(new Line2D.Double(7.4, 11.2, 8.6, 11.2));
        g2.draw(new Line2D.Double(10.6, 11.2, 11.8, 11.2));
        g2.draw(new Line2D.Double(16.8, 13.2, 17.8, 13.2));
        g2.draw(new Line2D.Double(16.8, 16.5, 17.8, 16.5));
        g2.draw(new Line2D.Double(9.2, 20.5, 9.2, 16.2));
    }

    private static void drawIncidents(Graphics2D g2) {
        Path2D triangle = new Path2D.Double();
        triangle.moveTo(12.0, 3.6);
        triangle.lineTo(21.0, 19.6);
        triangle.lineTo(3.0, 19.6);
        triangle.closePath();
        g2.draw(triangle);

        g2.draw(new Line2D.Double(12.0, 9.6, 12.0, 14.0));
        g2.fill(new Ellipse2D.Double(11.0, 16.2, 2.0, 2.0));
    }

    private static void drawEvacuation(Graphics2D g2) {
        Path2D door = new Path2D.Double();
        door.moveTo(13.5, 4.0);
        door.lineTo(5.0, 4.0);
        door.lineTo(5.0, 20.0);
        door.lineTo(13.5, 20.0);
        g2.draw(door);

        g2.draw(new Line2D.Double(9.5, 12.0, 20.5, 12.0));
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(16.5, 8.2);
        arrow.lineTo(20.5, 12.0);
        arrow.lineTo(16.5, 15.8);
        g2.draw(arrow);
    }

    private static void drawAudit(Graphics2D g2) {
        Path2D doc = new Path2D.Double();
        doc.moveTo(13.0, 20.2);
        doc.lineTo(5.0, 20.2);
        doc.lineTo(5.0, 4.0);
        doc.lineTo(16.5, 4.0);
        doc.lineTo(16.5, 10.0);
        g2.draw(doc);

        g2.draw(new Line2D.Double(8.0, 8.2, 13.5, 8.2));
        g2.draw(new Line2D.Double(8.0, 12.0, 11.5, 12.0));

        g2.draw(new Ellipse2D.Double(12.4, 12.4, 8.4, 8.4));
        Path2D hands = new Path2D.Double();
        hands.moveTo(16.6, 14.5);
        hands.lineTo(16.6, 16.8);
        hands.lineTo(18.2, 17.8);
        g2.draw(hands);
    }

    private static void drawLogout(Graphics2D g2) {
        Path2D bracket = new Path2D.Double();
        bracket.moveTo(10.5, 4.2);
        bracket.lineTo(5.2, 4.2);
        bracket.lineTo(5.2, 19.8);
        bracket.lineTo(10.5, 19.8);
        g2.draw(bracket);

        g2.draw(new Line2D.Double(9.5, 12.0, 20.2, 12.0));
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(16.4, 8.2);
        arrow.lineTo(20.2, 12.0);
        arrow.lineTo(16.4, 15.8);
        g2.draw(arrow);
    }

    private static void drawCalendar(Graphics2D g2) {
        g2.draw(new RoundRectangle2D.Double(3.5, 5.2, 17.0, 15.3, 3.0, 3.0));
        g2.draw(new Line2D.Double(3.5, 9.8, 20.5, 9.8));
        g2.draw(new Line2D.Double(8.2, 3.2, 8.2, 6.8));
        g2.draw(new Line2D.Double(15.8, 3.2, 15.8, 6.8));
        g2.fill(new Ellipse2D.Double(7.5, 13.0, 2.0, 2.0));
        g2.fill(new Ellipse2D.Double(11.0, 13.0, 2.0, 2.0));
        g2.fill(new Ellipse2D.Double(14.5, 13.0, 2.0, 2.0));
        g2.fill(new Ellipse2D.Double(7.5, 16.4, 2.0, 2.0));
        g2.fill(new Ellipse2D.Double(11.0, 16.4, 2.0, 2.0));
    }

    private static void drawRefresh(Graphics2D g2) {
        g2.draw(new Arc2D.Double(4.2, 4.2, 15.6, 15.6, 32.0, 135.0, Arc2D.OPEN));
        Path2D topHead = new Path2D.Double();
        topHead.moveTo(16.2, 4.0);
        topHead.lineTo(19.6, 7.6);
        topHead.lineTo(15.8, 8.4);
        g2.draw(topHead);

        g2.draw(new Arc2D.Double(4.2, 4.2, 15.6, 15.6, 212.0, 135.0, Arc2D.OPEN));
        Path2D bottomHead = new Path2D.Double();
        bottomHead.moveTo(7.8, 20.0);
        bottomHead.lineTo(4.4, 16.4);
        bottomHead.lineTo(8.2, 15.6);
        g2.draw(bottomHead);
    }

    private static void drawSearch(Graphics2D g2) {
        g2.draw(new Ellipse2D.Double(4.0, 4.0, 12.2, 12.2));
        g2.draw(new Line2D.Double(14.8, 14.8, 20.2, 20.2));
    }

    private static void drawFingerprint(Graphics2D g2) {
        g2.draw(new Arc2D.Double(4.0, 3.6, 16.0, 16.0, 15.0, 150.0, Arc2D.OPEN));
        g2.draw(new Arc2D.Double(6.6, 6.2, 10.8, 12.0, -25.0, 215.0, Arc2D.OPEN));
        g2.draw(new Arc2D.Double(9.2, 8.8, 5.6, 8.8, -50.0, 240.0, Arc2D.OPEN));
        g2.draw(new Line2D.Double(12.0, 11.4, 12.0, 19.6));
        g2.draw(new Line2D.Double(6.6, 13.0, 6.6, 18.8));
        g2.draw(new Line2D.Double(17.4, 12.0, 17.4, 17.6));
    }

    private static void drawFaceId(Graphics2D g2) {
        // Esquinas de visor biométrico
        Path2D corners = new Path2D.Double();
        corners.moveTo(3.8, 7.8);
        corners.lineTo(3.8, 3.8);
        corners.lineTo(7.8, 3.8);
        corners.moveTo(16.2, 3.8);
        corners.lineTo(20.2, 3.8);
        corners.lineTo(20.2, 7.8);
        corners.moveTo(3.8, 16.2);
        corners.lineTo(3.8, 20.2);
        corners.lineTo(7.8, 20.2);
        corners.moveTo(16.2, 20.2);
        corners.lineTo(20.2, 20.2);
        corners.lineTo(20.2, 16.2);
        g2.draw(corners);

        // Rasgos faciales
        g2.draw(new Line2D.Double(9.0, 9.2, 9.0, 10.8));
        g2.draw(new Line2D.Double(15.0, 9.2, 15.0, 10.8));
        Path2D nose = new Path2D.Double();
        nose.moveTo(12.0, 9.2);
        nose.lineTo(12.0, 13.0);
        nose.lineTo(10.8, 13.0);
        g2.draw(nose);
        g2.draw(new Arc2D.Double(8.8, 12.6, 6.4, 4.2, 200.0, 140.0, Arc2D.OPEN));
    }

    private static void drawRfid(Graphics2D g2) {
        // Tarjeta con chip y ondas NFC
        g2.draw(new RoundRectangle2D.Double(3.0, 6.2, 12.5, 11.6, 2.6, 2.6));
        g2.draw(new RoundRectangle2D.Double(5.6, 9.8, 3.4, 3.0, 1.0, 1.0));
        g2.draw(new Arc2D.Double(14.5, 8.2, 4.2, 7.6, -55.0, 110.0, Arc2D.OPEN));
        g2.draw(new Arc2D.Double(16.6, 6.0, 5.2, 12.0, -55.0, 110.0, Arc2D.OPEN));
    }

    private static void drawUnlock(Graphics2D g2) {
        g2.draw(new RoundRectangle2D.Double(5.2, 10.6, 13.6, 9.6, 2.8, 2.8));
        Path2D shackle = new Path2D.Double();
        shackle.moveTo(8.5, 10.6);
        shackle.lineTo(8.5, 7.2);
        shackle.curveTo(8.5, 4.5, 14.8, 4.0, 15.8, 6.8);
        g2.draw(shackle);
        g2.draw(new Line2D.Double(12.0, 14.2, 12.0, 16.8));
    }

    private static void drawPlus(Graphics2D g2) {
        g2.draw(new Line2D.Double(12.0, 5.0, 12.0, 19.0));
        g2.draw(new Line2D.Double(5.0, 12.0, 19.0, 12.0));
    }

    private static void drawEdit(Graphics2D g2) {
        Path2D pen = new Path2D.Double();
        pen.moveTo(15.8, 4.2);
        pen.lineTo(19.8, 8.2);
        pen.lineTo(8.8, 19.2);
        pen.lineTo(4.2, 20.0);
        pen.lineTo(5.0, 15.4);
        pen.closePath();
        g2.draw(pen);
        g2.draw(new Line2D.Double(13.5, 6.5, 17.5, 10.5));
    }
}
