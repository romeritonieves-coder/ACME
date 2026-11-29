package com.acme.sica.view;

import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;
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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;
import java.util.Optional;

/**
 * Simulador global reutilizable de lector NFC / Tarjeta RFID con ondas concéntricas Java2D a 60 FPS.
 * Usado en LoginFrame (acceso rápido), PorteriaPanel (check-in/out por carnet) y UsuariosPanel (enrolamiento).
 */
public final class RfidReaderSimulatorDialog extends JDialog {

    public record CardPreset(String code, String label) {
        @Override
        public String toString() {
            return label == null || label.isBlank() ? code : code + "  —  " + label;
        }
    }

    private final RfidWaveCanvas waveCanvas = new RfidWaveCanvas();
    private final JComboBox<CardPreset> presetCombo = new JComboBox<>();
    private final JTextField cardCodeField = new JTextField(22);
    private final JLabel statusLabel = new JLabel("Esperando proximidad de tarjeta RFID / NFC (13.56 MHz)...", SwingConstants.CENTER);
    private final JButton scanButton = new JButton("Acercar Tarjeta al Lector",
            VectorIcons.of(VectorIcons.Kind.RFID, 16, DesktopTheme.TEXT));

    private final Timer idleWaveTimer;
    private Timer readScanTimer;
    private String scannedCardCode;

    private RfidReaderSimulatorDialog(Window owner, String title, String subtitle,
                                      List<CardPreset> presets, String initialCode) {
        super(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(490, 495);
        setResizable(false);
        setLocationRelativeTo(owner);

        buildUi(title, subtitle, presets, initialCode);

        this.idleWaveTimer = new Timer(16, e -> waveCanvas.stepIdle());
        this.idleWaveTimer.setCoalesce(true);
        this.idleWaveTimer.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                stopTimers();
            }
        });
    }

    public static Optional<String> showDialog(Component parent, String title, String subtitle,
                                              List<CardPreset> presets, String initialCode) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        if (parent instanceof Window win) {
            owner = win;
        }
        RfidReaderSimulatorDialog dialog = new RfidReaderSimulatorDialog(
                owner, title, subtitle, presets, initialCode);
        dialog.setVisible(true);
        return Optional.ofNullable(dialog.scannedCardCode);
    }

    private void buildUi(String title, String subtitle, List<CardPreset> presets, String initialCode) {
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(DesktopTheme.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // Cabecera
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));

        JLabel heading = new JLabel(title, VectorIcons.of(VectorIcons.Kind.RFID, 20, DesktopTheme.SAND_GOLD), SwingConstants.LEFT);
        heading.setIconTextGap(10);
        heading.setFont(new Font("Segoe UI", Font.BOLD, 17));
        heading.setForeground(DesktopTheme.TEXT);

        JLabel sub = new JLabel(subtitle);
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        sub.setForeground(DesktopTheme.MUTED);

        header.add(heading);
        header.add(Box.createVerticalStrut(4));
        header.add(sub);
        root.add(header, BorderLayout.NORTH);

        // Centro: Visor de ondas NFC/RFID + Selección de tarjeta
        JPanel centerCard = DesktopTheme.createGlassCard(new BorderLayout(0, 12), 18);
        centerCard.add(waveCanvas, BorderLayout.CENTER);

        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));

        statusLabel.setAlignmentX(LEFT_ALIGNMENT);
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        statusLabel.setForeground(DesktopTheme.SAND_GOLD);
        controls.add(statusLabel);
        controls.add(Box.createVerticalStrut(10));

        if (presets != null && !presets.isEmpty()) {
            JLabel quickLbl = new JLabel("Tarjetas rápidas disponibles para simulación:");
            quickLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
            quickLbl.setForeground(DesktopTheme.MUTED);
            quickLbl.setAlignmentX(LEFT_ALIGNMENT);
            controls.add(quickLbl);
            controls.add(Box.createVerticalStrut(4));

            for (CardPreset preset : presets) {
                presetCombo.addItem(preset);
            }
            presetCombo.setAlignmentX(LEFT_ALIGNMENT);
            presetCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            presetCombo.addActionListener(e -> {
                CardPreset selected = (CardPreset) presetCombo.getSelectedItem();
                if (selected != null) {
                    cardCodeField.setText(selected.code());
                }
            });
            controls.add(presetCombo);
            controls.add(Box.createVerticalStrut(10));
        }

        JLabel codeLbl = new JLabel("Código UID / Tarjeta RFID:");
        codeLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        codeLbl.setForeground(DesktopTheme.MUTED);
        codeLbl.setAlignmentX(LEFT_ALIGNMENT);
        controls.add(codeLbl);
        controls.add(Box.createVerticalStrut(4));

        DesktopTheme.styleInput(cardCodeField);
        cardCodeField.setFont(new Font("Consolas", Font.BOLD, 13));
        cardCodeField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Ej. ACME-CARD-001");
        cardCodeField.setAlignmentX(LEFT_ALIGNMENT);
        cardCodeField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        if (initialCode != null && !initialCode.isBlank()) {
            cardCodeField.setText(initialCode.trim());
        } else if (presetCombo.getItemCount() > 0) {
            cardCodeField.setText(presetCombo.getItemAt(0).code());
        }
        cardCodeField.addActionListener(e -> triggerScan());
        controls.add(cardCodeField);

        centerCard.add(controls, BorderLayout.SOUTH);
        root.add(centerCard, BorderLayout.CENTER);

        // Footer: Botones
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);

        JButton cancelBtn = new JButton("Cancelar");
        cancelBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cancelBtn.addActionListener(e -> dispose());

        DesktopTheme.setButtonColor(scanButton, DesktopTheme.PRIMARY);
        scanButton.setFont(new Font("Segoe UI", Font.BOLD, 13));
        scanButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        scanButton.addActionListener(e -> triggerScan());

        footer.add(cancelBtn);
        footer.add(scanButton);
        root.add(footer, BorderLayout.SOUTH);

        setContentPane(root);
    }

    private void triggerScan() {
        SwingValidationHelper.clearHighlights(cardCodeField);
        final String code;
        try {
            code = InputValidator.validateOptionalRfid(cardCodeField.getText(), "rfid");
        } catch (ValidationException ex) {
            SwingValidationHelper.handleValidationException(
                    this, ex, java.util.Map.of("rfid", cardCodeField), statusLabel);
            return;
        }
        if (code == null) {
            SwingValidationHelper.highlightInvalidField(cardCodeField);
            statusLabel.setText("Ingrese o elija un código de tarjeta RFID válido.");
            statusLabel.setForeground(DesktopTheme.AMBER);
            SwingValidationHelper.showWarningDialog(this,
                    "Ingrese o elija un código de tarjeta RFID válido.",
                    "Validación de datos · SICA");
            return;
        }
        if (readScanTimer != null && readScanTimer.isRunning()) {
            return;
        }
        scanButton.setEnabled(false);
        presetCombo.setEnabled(false);
        cardCodeField.setEditable(false);
        statusLabel.setText("Leyendo transpondedor RFID: " + code + " ...");
        statusLabel.setForeground(DesktopTheme.SKY);
        waveCanvas.setReading(true);

        long start = System.nanoTime();
        long durationNanos = 620_000_000L;
        readScanTimer = new Timer(16, e -> {
            double raw = (System.nanoTime() - start) / (double) durationNanos;
            waveCanvas.setScanProgress(Math.min(1.0, raw));
            if (raw >= 1.0) {
                ((Timer) e.getSource()).stop();
                statusLabel.setText("Lectura verificada: " + code);
                statusLabel.setForeground(DesktopTheme.TEAL);
                scannedCardCode = code;
                Timer closeDelay = new Timer(180, ev -> dispose());
                closeDelay.setRepeats(false);
                closeDelay.start();
            }
        });
        readScanTimer.setCoalesce(true);
        readScanTimer.start();
    }

    private void stopTimers() {
        idleWaveTimer.stop();
        if (readScanTimer != null) {
            readScanTimer.stop();
        }
    }

    /**
     * Lienzo Java2D que dibuja el pad lector RFID con tarjeta inteligente y ondas electromagnéticas NFC.
     */
    private static final class RfidWaveCanvas extends JComponent {
        private double phase = 0.0;
        private boolean reading = false;
        private double scanProgress = 0.0;

        private RfidWaveCanvas() {
            setPreferredSize(new Dimension(410, 175));
            setOpaque(false);
        }

        private void stepIdle() {
            phase += reading ? 0.14 : 0.045;
            if (phase > Math.PI * 2.0) {
                phase -= Math.PI * 2.0;
            }
            repaint();
        }

        private void setReading(boolean reading) {
            this.reading = reading;
            repaint();
        }

        private void setScanProgress(double progress) {
            this.scanProgress = progress;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                double cx = w / 2.0;
                double cy = h / 2.0;

                Color waveColor = reading
                        ? (scanProgress >= 0.95 ? DesktopTheme.TEAL : DesktopTheme.SKY)
                        : DesktopTheme.SAND_GOLD;

                // 4 anillos concéntricos de ondas NFC expansivas
                int rings = 4;
                double maxRadius = Math.min(w, h) * 0.48;
                double minRadius = 28.0;
                double normPhase = (phase / (Math.PI * 2.0));

                for (int i = 0; i < rings; i++) {
                    double t = (normPhase + (i / (double) rings)) % 1.0;
                    double radius = minRadius + (maxRadius - minRadius) * t;
                    int alpha = (int) Math.round((reading ? 175 : 95) * (1.0 - t));
                    g2.setColor(new Color(waveColor.getRed(), waveColor.getGreen(), waveColor.getBlue(),
                            Math.max(0, Math.min(255, alpha))));
                    g2.setStroke(new BasicStroke(reading ? 2.2f : 1.5f));
                    g2.draw(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2.0, radius * 2.0));
                }

                // Anillo de progreso circular durante lectura activa
                if (reading) {
                    double ringR = 66.0;
                    g2.setColor(new Color(DesktopTheme.TEAL.getRed(), DesktopTheme.TEAL.getGreen(),
                            DesktopTheme.TEAL.getBlue(), 210));
                    g2.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(new Arc2D.Double(cx - ringR, cy - ringR, ringR * 2.0, ringR * 2.0,
                            90.0, -360.0 * scanProgress, Arc2D.OPEN));
                }

                // Tarjeta inteligente central con chip dorado
                double cardW = 92.0;
                double cardH = 58.0;
                double cardX = cx - cardW / 2.0;
                double cardY = cy - cardH / 2.0;

                g2.setColor(DesktopTheme.PANEL_HOVER_SOLID);
                g2.fill(new RoundRectangle2D.Double(cardX, cardY, cardW, cardH, 12.0, 12.0));
                g2.setColor(reading ? DesktopTheme.TEAL : DesktopTheme.PRIMARY);
                g2.setStroke(new BasicStroke(1.8f));
                g2.draw(new RoundRectangle2D.Double(cardX, cardY, cardW, cardH, 12.0, 12.0));

                // Chip metálico dorado
                g2.setColor(DesktopTheme.SAND_GOLD);
                g2.fill(new RoundRectangle2D.Double(cardX + 12.0, cardY + 18.0, 18.0, 14.0, 4.0, 4.0));
                g2.setColor(DesktopTheme.BACKGROUND);
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawLine((int) (cardX + 12), (int) (cardY + 25), (int) (cardX + 30), (int) (cardY + 25));
                g2.drawLine((int) (cardX + 21), (int) (cardY + 18), (int) (cardX + 21), (int) (cardY + 32));

                // Sigla ACME RFID en la tarjeta
                g2.setFont(new Font("Segoe UI", Font.BOLD, 10));
                g2.setColor(DesktopTheme.TEXT);
                FontMetrics fm = g2.getFontMetrics();
                String tag = "ACME · NFC";
                g2.drawString(tag, (int) (cardX + cardW - fm.stringWidth(tag) - 10), (int) (cardY + 28));

                g2.setFont(new Font("Consolas", Font.PLAIN, 9));
                g2.setColor(DesktopTheme.MUTED);
                g2.drawString("ISO 14443A", (int) (cardX + 12), (int) (cardY + cardH - 10));
            } finally {
                g2.dispose();
            }
        }
    }
}
