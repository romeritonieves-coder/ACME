package com.acme.sica.view;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Paleta visual y estilos de interfaz "ACME Desert Command" (El Coyote y el Correcaminos).
 */
public final class DesktopTheme {
    // 1. Fondos y Superficies
    public static final Color BACKGROUND = new Color(15, 23, 42); // #0F172A Deep Canyon Slate
    public static final Color BACKGROUND_SECONDARY = new Color(24, 34, 58); // #18223A
    public static final Color SIDEBAR = new Color(11, 17, 32, 230); // Dark Slate semi-transparente
    public static final Color PANEL = new Color(15, 23, 42, 215); // Glassmorphism sutil
    public static final Color PANEL_SOLID = new Color(20, 31, 54); // Variante sólida para tablas y menús
    public static final Color PANEL_HOVER = new Color(30, 45, 76, 230);
    public static final Color BORDER = new Color(234, 88, 12, 70); // Terracota sutil
    public static final Color BORDER_SUBTLE = new Color(255, 255, 255, 30);

    // 2. Textos
    public static final Color TEXT = new Color(248, 250, 252); // #F8FAFC Texto Primario
    public static final Color MUTED = new Color(148, 163, 184); // #94A3B8 Texto Secundario

    // 3. Acentos de Marca
    public static final Color PRIMARY = new Color(234, 88, 12); // #EA580C ACME Terracotta / Coyote
    public static final Color PRIMARY_HOVER = new Color(249, 115, 22); // #F97316 Naranja brillante
    public static final Color SECONDARY = new Color(6, 182, 212); // #06B6D4 Road Runner Cyan / Velocidad
    public static final Color INFO = new Color(6, 182, 212); // #06B6D4

    // 4. Estados Semánticos
    public static final Color GREEN = new Color(16, 185, 129); // #10B981 Éxito
    public static final Color GREEN_SOFT = new Color(16, 185, 129, 38);
    public static final Color AMBER = new Color(245, 158, 11); // #F59E0B Alerta
    public static final Color AMBER_SOFT = new Color(245, 158, 11, 38);
    public static final Color RED = new Color(239, 68, 68); // #EF4444 Peligro / Incidente
    public static final Color RED_SOFT = new Color(239, 68, 68, 38);

    private static final Logger LOGGER = Logger.getLogger(DesktopTheme.class.getName());

    private DesktopTheme() {
    }

    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(TEXT);
        label.setFont(label.getFont().deriveFont(java.awt.Font.BOLD, 22f));
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        return label;
    }

    public static JPanel logoBadge(int width, int height) {
        JPanel badge = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 8));
        badge.setBackground(new Color(248, 250, 252));
        badge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(234, 88, 12, 120), 1, true),
                BorderFactory.createEmptyBorder(2, 8, 2, 8)));
        badge.setPreferredSize(new Dimension(width, height));
        try {
            BufferedImage image = ImageIO.read(DesktopTheme.class.getResource("/img/logo-acme.png"));
            double scale = Math.min((double) (width - 28) / image.getWidth(),
                    (double) (height - 24) / image.getHeight());
            int imageWidth = (int) Math.round(image.getWidth() * scale);
            int imageHeight = (int) Math.round(image.getHeight() * scale);
            Image scaled = image.getScaledInstance(imageWidth, imageHeight, Image.SCALE_SMOOTH);
            badge.add(new JLabel(new ImageIcon(scaled)));
        } catch (IOException | IllegalArgumentException failure) {
            LOGGER.log(Level.WARNING, "Could not load the SICA logo resource.", failure);
            JLabel fallback = new JLabel("ACME  |  SICA");
            fallback.setForeground(PRIMARY);
            fallback.setFont(fallback.getFont().deriveFont(java.awt.Font.BOLD, 20f));
            badge.add(fallback);
        }
        badge.setOpaque(true);
        return badge;
    }

    public static JPanel createGlassCard(LayoutManager layout) {
        return createGlassCard(layout, 16);
    }

    public static JPanel createGlassCard(LayoutManager layout, int cornerRadius) {
        JPanel card = new JPanel(layout) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(PANEL);
                    g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, cornerRadius, cornerRadius);
                    g2.setColor(BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, cornerRadius, cornerRadius);
                } finally {
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        return card;
    }

    public static void styleTable(javax.swing.JTable table) {
        table.setBackground(PANEL_SOLID);
        table.setForeground(TEXT);
        table.setSelectionBackground(new Color(234, 88, 12, 110));
        table.setSelectionForeground(TEXT);
        table.setGridColor(new Color(255, 255, 255, 18));
        table.setRowHeight(36);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setFillsViewportHeight(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(10, 36));
        table.getTableHeader().setBackground(BACKGROUND_SECONDARY);
        table.getTableHeader().setForeground(MUTED);
        table.getTableHeader().setFont(table.getTableHeader().getFont().deriveFont(java.awt.Font.BOLD, 12f));
        table.setBorder(BorderFactory.createEmptyBorder());
    }

    public static void setButtonColor(javax.swing.JButton button, Color color) {
        button.setBackground(color);
        button.setForeground(TEXT);
        button.setMargin(new Insets(8, 14, 8, 14));
        button.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE, "arc: 10");
        button.setFocusPainted(false);
    }
}
