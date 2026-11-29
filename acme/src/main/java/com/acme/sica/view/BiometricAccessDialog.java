package com.acme.sica.view;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Modal interactivo en Java2D para autenticación y enrolamiento biométrico:
 * - Mode.FINGERPRINT: Sensor dactilar con crestas vectoriales, láser de barrido y anillo de progreso 0-100%.
 * - Mode.FACIAL: Visor de cámara biométrica con retícula facial, malla de puntos de referencia y barra de confianza.
 */
public final class BiometricAccessDialog extends JDialog {

    public enum Mode {
        FINGERPRINT,
        FACIAL
    }

    public enum Purpose {
        LOGIN,
        ENROLL
    }

    public record EnrolledCandidate(String identifier, String displayName) {
        @Override
        public String toString() {
            return displayName == null || displayName.isBlank()
                    ? identifier
                    : displayName + "  (" + identifier + ")";
        }
    }

    private final Mode mode;
    private final Purpose purpose;
    private final BiometricCanvas sensorCanvas;
    private final JComboBox<EnrolledCandidate> candidateCombo = new JComboBox<>();
    private final JTextField identifierField = new JTextField(22);
    private final JLabel statusLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JButton actionButton;

    private final Timer ambientTimer;
    private Timer scanTimer;
    private double progress = 0.0;
    private boolean scanning = false;
    private String capturedResult;

    private BiometricAccessDialog(Window owner, Mode mode, Purpose purpose,
                                  List<EnrolledCandidate> candidates, String subjectHint) {
        super(owner, buildDialogTitle(mode, purpose), Dialog.ModalityType.APPLICATION_MODAL);
        this.mode = mode;
        this.purpose = purpose;
        this.sensorCanvas = new BiometricCanvas();
        this.actionButton = new JButton(
                mode == Mode.FINGERPRINT
                        ? (purpose == Purpose.ENROLL ? "Capturar Huella Digital" : "Escanear Huella")
                        : (purpose == Purpose.ENROLL ? "Capturar Geometría Facial" : "Iniciar Escaneo Facial"),
                VectorIcons.of(mode == Mode.FINGERPRINT ? VectorIcons.Kind.FINGERPRINT : VectorIcons.Kind.FACE_ID,
                        17, DesktopTheme.TEXT)
        );

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(500, purpose == Purpose.ENROLL ? 470 : 535);
        setResizable(false);
        setLocationRelativeTo(owner);

        buildUi(candidates, subjectHint);

        this.ambientTimer = new Timer(16, e -> sensorCanvas.stepAmbient());
        this.ambientTimer.setCoalesce(true);
        this.ambientTimer.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                stopAllTimers();
            }
        });
    }

    public static Optional<String> showLoginDialog(Component parent, Mode mode,
                                                   List<EnrolledCandidate> candidates) {
        Window owner = parent instanceof Window w ? w : SwingUtilities.getWindowAncestor(parent);
        BiometricAccessDialog dialog = new BiometricAccessDialog(owner, mode, Purpose.LOGIN, candidates, null);
        dialog.setVisible(true);
        return Optional.ofNullable(dialog.capturedResult);
    }

    public static Optional<String> showEnrollDialog(Component parent, Mode mode, String subjectHint) {
        Window owner = parent instanceof Window w ? w : SwingUtilities.getWindowAncestor(parent);
        BiometricAccessDialog dialog = new BiometricAccessDialog(owner, mode, Purpose.ENROLL, List.of(), subjectHint);
        dialog.setVisible(true);
        return Optional.ofNullable(dialog.capturedResult);
    }

    private static String buildDialogTitle(Mode mode, Purpose purpose) {
        if (mode == Mode.FINGERPRINT) {
            return purpose == Purpose.ENROLL
                    ? "Enrolamiento Biométrico · Huella Digital"
                    : "Acceso Biométrico · Lector de Huella Digital";
        }
        return purpose == Purpose.ENROLL
                ? "Enrolamiento Biométrico · Reconocimiento Facial"
                : "Acceso Biométrico · Reconocimiento Facial";
    }

    private void buildUi(List<EnrolledCandidate> candidates, String subjectHint) {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(DesktopTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // Cabecera
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        VectorIcons.Kind iconKind = mode == Mode.FINGERPRINT
                ? VectorIcons.Kind.FINGERPRINT : VectorIcons.Kind.FACE_ID;
        Color iconAccent = mode == Mode.FINGERPRINT ? DesktopTheme.PRIMARY : DesktopTheme.SKY;

        JLabel title = new JLabel(buildDialogTitle(mode, purpose),
                VectorIcons.of(iconKind, 20, iconAccent), SwingConstants.LEFT);
        title.setIconTextGap(10);
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        title.setForeground(DesktopTheme.TEXT);

        String subtitleText = mode == Mode.FINGERPRINT
                ? "Mantenga presionado el sensor o haga clic en '" + actionButton.getText() + "' para validar."
                : "Alinee el rostro en la retícula biométrica para analizar los puntos de referencia.";
        JLabel subtitle = new JLabel(subtitleText);
        subtitle.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subtitle.setForeground(DesktopTheme.MUTED);

        header.add(title);
        header.add(Box.createVerticalStrut(4));
        header.add(subtitle);
        root.add(header, BorderLayout.NORTH);

        // Tarjeta central con visor Java2D
        JPanel card = DesktopTheme.createGlassCard(new BorderLayout(0, 12), 18);
        sensorCanvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sensorCanvas.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                startScan();
            }
        });
        card.add(sensorCanvas, BorderLayout.CENTER);

        JPanel bottomControls = new JPanel();
        bottomControls.setOpaque(false);
        bottomControls.setLayout(new BoxLayout(bottomControls, BoxLayout.Y_AXIS));

        statusLabel.setText(mode == Mode.FINGERPRINT
                ? "Sensor óptico listo · Esperando lectura (0%)"
                : "Cámara biométrica activa · Esperando captura");
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        statusLabel.setForeground(DesktopTheme.SAND_GOLD);
        statusLabel.setAlignmentX(LEFT_ALIGNMENT);
        bottomControls.add(statusLabel);

        if (purpose == Purpose.LOGIN) {
            bottomControls.add(Box.createVerticalStrut(10));
            if (candidates != null && !candidates.isEmpty()) {
                JLabel listLbl = new JLabel("Usuarios enrolados disponibles:");
                listLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
                listLbl.setForeground(DesktopTheme.MUTED);
                listLbl.setAlignmentX(LEFT_ALIGNMENT);
                bottomControls.add(listLbl);
                bottomControls.add(Box.createVerticalStrut(4));

                for (EnrolledCandidate c : candidates) {
                    candidateCombo.addItem(c);
                }
                candidateCombo.setAlignmentX(LEFT_ALIGNMENT);
                candidateCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
                candidateCombo.addActionListener(e -> {
                    EnrolledCandidate sel = (EnrolledCandidate) candidateCombo.getSelectedItem();
                    if (sel != null) {
                        identifierField.setText(sel.identifier());
                    }
                });
                bottomControls.add(candidateCombo);
                bottomControls.add(Box.createVerticalStrut(8));
            }

            JLabel idLbl = new JLabel(mode == Mode.FINGERPRINT
                    ? "Correo o token de huella enrolada:"
                    : "Correo o token facial enrolado:");
            idLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
            idLbl.setForeground(DesktopTheme.MUTED);
            idLbl.setAlignmentX(LEFT_ALIGNMENT);
            bottomControls.add(idLbl);
            bottomControls.add(Box.createVerticalStrut(4));

            DesktopTheme.styleInput(identifierField);
            identifierField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                    mode == Mode.FINGERPRINT ? "Ej. admin@acme.com o FGP-ACME-001" : "Ej. admin@acme.com o FACE-ACME-001");
            identifierField.setAlignmentX(LEFT_ALIGNMENT);
            identifierField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            if (candidateCombo.getItemCount() > 0) {
                identifierField.setText(candidateCombo.getItemAt(0).identifier());
            }
            identifierField.addActionListener(e -> startScan());
            bottomControls.add(identifierField);
        } else {
            bottomControls.add(Box.createVerticalStrut(8));
            String who = (subjectHint == null || subjectHint.isBlank()) ? "Nuevo usuario" : subjectHint.trim();
            JLabel enrollHint = new JLabel("Sujeto a enrolar: " + who);
            enrollHint.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            enrollHint.setForeground(DesktopTheme.MUTED);
            enrollHint.setAlignmentX(LEFT_ALIGNMENT);
            bottomControls.add(enrollHint);
        }

        card.add(bottomControls, BorderLayout.SOUTH);
        root.add(card, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);

        JButton cancelButton = new JButton("Cancelar");
        cancelButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cancelButton.addActionListener(e -> dispose());

        DesktopTheme.setButtonColor(actionButton, mode == Mode.FINGERPRINT ? DesktopTheme.PRIMARY : new Color(0x02, 0x84, 0xC7));
        actionButton.setFont(new Font("Segoe UI", Font.BOLD, 13));
        actionButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        actionButton.addActionListener(e -> startScan());

        footer.add(cancelButton);
        footer.add(actionButton);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void startScan() {
        if (scanning) {
            return;
        }
        if (purpose == Purpose.LOGIN && identifierField.getText().trim().isEmpty()) {
            statusLabel.setText("Seleccione o ingrese el correo/token del usuario enrolado.");
            statusLabel.setForeground(DesktopTheme.RED);
            return;
        }
        scanning = true;
        progress = 0.0;
        actionButton.setEnabled(false);
        candidateCombo.setEnabled(false);
        identifierField.setEditable(false);

        long startNanos = System.nanoTime();
        long durationNanos = 1_150_000_000L;

        scanTimer = new Timer(16, e -> {
            double raw = (System.nanoTime() - startNanos) / (double) durationNanos;
            progress = Math.min(1.0, raw);
            int pct = (int) Math.round(progress * 100.0);

            if (mode == Mode.FINGERPRINT) {
                statusLabel.setText("Escaneando minucias dactilares... " + pct + "%");
                statusLabel.setForeground(DesktopTheme.PRIMARY_HOVER);
            } else {
                double conf = Math.min(99.6, progress * 99.6);
                statusLabel.setText(String.format("Analizando malla biométrica · Confianza: %.1f%%", conf));
                statusLabel.setForeground(DesktopTheme.SKY);
            }
            sensorCanvas.repaint();

            if (raw >= 1.0) {
                ((Timer) e.getSource()).stop();
                finishCapture();
            }
        });
        scanTimer.setCoalesce(true);
        scanTimer.start();
    }

    private void finishCapture() {
        statusLabel.setForeground(DesktopTheme.TEAL);
        if (purpose == Purpose.ENROLL) {
            String prefix = mode == Mode.FINGERPRINT ? "FGP-ACME-" : "FACE-ACME-";
            capturedResult = prefix + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            statusLabel.setText("Plantilla generada: " + capturedResult);
        } else {
            capturedResult = identifierField.getText().trim();
            statusLabel.setText("Identidad biométrica capturada (100%)");
        }
        Timer doneDelay = new Timer(220, e -> dispose());
        doneDelay.setRepeats(false);
        doneDelay.start();
    }

    private void stopAllTimers() {
        ambientTimer.stop();
        if (scanTimer != null) {
            scanTimer.stop();
        }
    }

    /**
     * Visor Java2D para Huella Digital (crestas + láser + anillo 0-100%)
     * y Reconocimiento Facial (retícula de cámara + malla de 14 landmarks + barra de confianza).
     */
    private final class BiometricCanvas extends JComponent {
        private double ambientPhase = 0.0;

        private BiometricCanvas() {
            setPreferredSize(new Dimension(420, 210));
            setOpaque(false);
        }

        private void stepAmbient() {
            ambientPhase += 0.06;
            if (ambientPhase > Math.PI * 2.0) {
                ambientPhase -= Math.PI * 2.0;
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                if (mode == Mode.FINGERPRINT) {
                    paintFingerprintSensor(g2);
                } else {
                    paintFacialReticle(g2);
                }
            } finally {
                g2.dispose();
            }
        }

        private void paintFingerprintSensor(Graphics2D g2) {
            int w = getWidth();
            int h = getHeight();
            double cx = w / 2.0;
            double cy = h / 2.0 - 4.0;
            double ringRadius = Math.min(w, h) * 0.40;

            // Anillo base exterior
            g2.setColor(new Color(0x35, 0x2D, 0x42));
            g2.setStroke(new BasicStroke(4.0f));
            g2.draw(new Ellipse2D.Double(cx - ringRadius, cy - ringRadius, ringRadius * 2.0, ringRadius * 2.0));

            // Halo respirando
            double pulse = 0.5 + 0.5 * Math.sin(ambientPhase);
            Color activeCol = progress >= 0.99 ? DesktopTheme.TEAL : DesktopTheme.PRIMARY;
            g2.setColor(new Color(activeCol.getRed(), activeCol.getGreen(), activeCol.getBlue(),
                    (int) (25 + 35 * pulse)));
            g2.fill(new Ellipse2D.Double(cx - ringRadius + 5, cy - ringRadius + 5,
                    (ringRadius - 5) * 2.0, (ringRadius - 5) * 2.0));

            // Anillo de progreso 0-100%
            if (scanning || progress > 0.0) {
                g2.setColor(activeCol);
                g2.setStroke(new BasicStroke(4.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Arc2D.Double(cx - ringRadius, cy - ringRadius, ringRadius * 2.0, ringRadius * 2.0,
                        90.0, -360.0 * progress, Arc2D.OPEN));
            }

            // Crestas papilares vectoriales
            Color ridgeBase = scanning ? DesktopTheme.SAND_GOLD : DesktopTheme.MUTED;
            if (progress >= 0.99) {
                ridgeBase = DesktopTheme.TEAL;
            }
            g2.setColor(ridgeBase);
            g2.setStroke(new BasicStroke(2.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            for (int i = 1; i <= 5; i++) {
                double rx = i * 9.2;
                double ry = i * 11.2;
                double startA = -30.0 + (i % 2 == 0 ? 10 : -8);
                double extentA = 240.0 - i * 12.0;
                g2.draw(new Arc2D.Double(cx - rx, cy - ry + 4, rx * 2.0, ry * 2.0, startA, extentA, Arc2D.OPEN));
            }
            g2.draw(new Line2D.Double(cx, cy - 6, cx, cy + 32));

            // Línea láser horizontal escaneando arriba/abajo
            if (scanning && progress < 1.0) {
                double sweepWave = 0.5 - 0.5 * Math.cos(progress * Math.PI * 3.0);
                double laserY = (cy - ringRadius + 14) + sweepWave * ((ringRadius - 14) * 2.0);
                GradientPaint glow = new GradientPaint(
                        (float) cx, (float) (laserY - 12), new Color(217, 93, 57, 0),
                        (float) cx, (float) laserY, new Color(230, 161, 92, 165)
                );
                g2.setPaint(glow);
                g2.fill(new RoundRectangle2D.Double(cx - ringRadius + 12, laserY - 12,
                        (ringRadius - 12) * 2.0, 12, 6, 6));

                g2.setColor(DesktopTheme.SAND_GOLD);
                g2.setStroke(new BasicStroke(2.2f));
                g2.draw(new Line2D.Double(cx - ringRadius + 10, laserY, cx + ringRadius - 10, laserY));
            }

            // Porcentaje debajo del anillo
            g2.setFont(new Font("Consolas", Font.BOLD, 13));
            g2.setColor(DesktopTheme.TEXT);
            String pctText = (int) Math.round(progress * 100) + "%";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(pctText, (int) (cx - fm.stringWidth(pctText) / 2.0), h - 4);
        }

        private void paintFacialReticle(Graphics2D g2) {
            int w = getWidth();
            int h = getHeight();
            double visorW = Math.min(330, w - 36);
            double visorH = h - 30;
            double vx = (w - visorW) / 2.0;
            double vy = 4.0;
            double cx = w / 2.0;
            double cy = vy + visorH / 2.0;

            // Fondo del visor de cámara
            g2.setColor(new Color(0x14, 0x15, 0x20));
            g2.fill(new RoundRectangle2D.Double(vx, vy, visorW, visorH, 16, 16));

            // Cuadrícula tenue de telemetría
            g2.setColor(new Color(56, 189, 248, 22));
            g2.setStroke(new BasicStroke(1.0f));
            for (double gx = vx + 28; gx < vx + visorW; gx += 28) {
                g2.draw(new Line2D.Double(gx, vy + 4, gx, vy + visorH - 4));
            }
            for (double gy = vy + 24; gy < vy + visorH; gy += 24) {
                g2.draw(new Line2D.Double(vx + 4, gy, vx + visorW - 4, gy));
            }

            // Esquinas de enfoque biométrico
            Color frameCol = progress >= 0.99 ? DesktopTheme.TEAL : DesktopTheme.SKY;
            g2.setColor(frameCol);
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double len = 20.0;
            Path2D brackets = new Path2D.Double();
            brackets.moveTo(vx + 10, vy + 10 + len);
            brackets.lineTo(vx + 10, vy + 10);
            brackets.lineTo(vx + 10 + len, vy + 10);

            brackets.moveTo(vx + visorW - 10 - len, vy + 10);
            brackets.lineTo(vx + visorW - 10, vy + 10);
            brackets.lineTo(vx + visorW - 10, vy + 10 + len);

            brackets.moveTo(vx + 10, vy + visorH - 10 - len);
            brackets.lineTo(vx + 10, vy + visorH - 10);
            brackets.lineTo(vx + 10 + len, vy + visorH - 10);

            brackets.moveTo(vx + visorW - 10 - len, vy + visorH - 10);
            brackets.lineTo(vx + visorW - 10, vy + visorH - 10);
            brackets.lineTo(vx + visorW - 10, vy + visorH - 10 - len);
            g2.draw(brackets);

            // Silueta oval facial guía
            double faceW = 86.0;
            double faceH = 112.0;
            g2.setColor(new Color(frameCol.getRed(), frameCol.getGreen(), frameCol.getBlue(), 130));
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    10f, new float[]{5f, 4f}, 0f));
            g2.draw(new Ellipse2D.Double(cx - faceW / 2.0, cy - faceH / 2.0, faceW, faceH));

            // Puntos de referencia (landmarks) y malla geométrica facial
            double[][] landmarks = {
                    {-20, -16}, {20, -16},   // Ojos exteriores
                    {-10, -16}, {10, -16},   // Ojos interiores
                    {-16, -26}, {16, -26},   // Cejas
                    {0, -8}, {0, 6},         // Puente y punta nasal
                    {-26, 2}, {26, 2},       // Pómulos
                    {-14, 24}, {14, 24},     // Comisuras
                    {0, 28}, {0, 44}         // Labio inferior y mentón
            };

            g2.setStroke(new BasicStroke(1.0f));
            g2.setColor(new Color(45, 212, 191, scanning ? 115 : 55));
            g2.draw(new Line2D.Double(cx - 20, cy - 16, cx, cy + 6));
            g2.draw(new Line2D.Double(cx + 20, cy - 16, cx, cy + 6));
            g2.draw(new Line2D.Double(cx - 26, cy + 2, cx - 14, cy + 24));
            g2.draw(new Line2D.Double(cx + 26, cy + 2, cx + 14, cy + 24));
            g2.draw(new Line2D.Double(cx - 14, cy + 24, cx, cy + 44));
            g2.draw(new Line2D.Double(cx + 14, cy + 24, cx, cy + 44));

            int unlockedCount = scanning ? (int) Math.ceil(landmarks.length * progress) : landmarks.length;
            for (int i = 0; i < landmarks.length; i++) {
                double lx = cx + landmarks[i][0];
                double ly = cy + landmarks[i][1];
                boolean locked = scanning && i < unlockedCount;
                g2.setColor(locked ? DesktopTheme.TEAL : DesktopTheme.SAND_GOLD);
                double r = locked ? 3.2 : 2.3;
                g2.fill(new Ellipse2D.Double(lx - r, ly - r, r * 2.0, r * 2.0));
            }

            // Barrido láser vertical durante captura
            if (scanning && progress < 1.0) {
                double sweep = 0.5 - 0.5 * Math.cos(progress * Math.PI * 2.0);
                double scanY = (cy - faceH / 2.0) + sweep * faceH;
                g2.setColor(new Color(45, 212, 191, 190));
                g2.setStroke(new BasicStroke(2.0f));
                g2.draw(new Line2D.Double(cx - faceW / 2.0 - 12, scanY, cx + faceW / 2.0 + 12, scanY));
            }

            // Barra inferior de confianza biométrica
            double barY = vy + visorH + 8;
            double barW = visorW;
            double barH = 10.0;
            g2.setColor(new Color(0x35, 0x2D, 0x42));
            g2.fill(new RoundRectangle2D.Double(vx, barY, barW, barH, barH, barH));

            double fillW = barW * progress;
            if (fillW > 2.0) {
                GradientPaint confGrad = new GradientPaint(
                        (float) vx, (float) barY, DesktopTheme.SKY,
                        (float) (vx + barW), (float) barY, DesktopTheme.TEAL
                );
                g2.setPaint(confGrad);
                g2.fill(new RoundRectangle2D.Double(vx, barY, fillW, barH, barH, barH));
            }
        }
    }
}
