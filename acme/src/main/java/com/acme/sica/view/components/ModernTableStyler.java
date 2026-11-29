package com.acme.sica.view.components;

import com.acme.sica.view.DesktopTheme;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumnModel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;
import java.util.Map;

/**
 * Estilizador ejecutivo translúcido para JTable:
 * - Filas translúcidas controladas sin artefactos de repintado (setOpaque(false) + SIMPLE_SCROLL_MODE)
 * - Textos e insignias al 100% de opacidad (alpha = 255) para lectura impecable
 * - Efecto row-hover fluido y encabezados ejecutivos en MAYÚSCULAS.
 */
public final class ModernTableStyler {
    private static final String HOVER_ROW_PROP = "sica.hoveredRow";
    private static final String INSTALLED_PROP = "sica.modernTableInstalled";

    private static final Color DIVIDER_COLOR = new Color(230, 161, 92, 34);
    private static final Color HEADER_BG = new Color(20, 19, 31, 208);
    private static final Color ROW_EVEN = new Color(24, 23, 36, 138);
    private static final Color ROW_ODD = new Color(31, 29, 46, 156);
    private static final Color ROW_HOVER = new Color(217, 93, 57, 54);
    private static final Color ROW_SELECTED = new Color(217, 93, 57, 114);

    private static final Color EMERALD = new Color(0x2D, 0xD4, 0xBF);
    private static final Color CYAN_BADGE = new Color(0x38, 0xBD, 0xF8);
    private static final Color AMBER_BADGE = new Color(0xE6, 0xA1, 0x5C);
    private static final Color CORAL_RED = new Color(0xEF, 0x44, 0x44);

    private ModernTableStyler() {
    }

    public static void apply(JTable table, int... pillColumns) {
        if (table == null) {
            return;
        }
        table.setOpaque(false);
        table.setBackground(new Color(0, 0, 0, 0));
        table.setForeground(DesktopTheme.TEXT);
        table.setSelectionBackground(ROW_SELECTED);
        table.setSelectionForeground(DesktopTheme.TEXT);
        table.setGridColor(DIVIDER_COLOR);
        table.setRowHeight(40);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setFillsViewportHeight(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setBorder(BorderFactory.createEmptyBorder());

        configureEnclosingScrollPane(table);

        // Encabezado ejecutivo en mayúsculas con tracking limpio
        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.setOpaque(false);
            header.setReorderingAllowed(false);
            header.setPreferredSize(new Dimension(10, 38));
            header.setBackground(HEADER_BG);
            header.setForeground(DesktopTheme.MUTED);
            header.setDefaultRenderer(new ExecutiveHeaderRenderer());
        }

        // Renderizador base con soporte translúcido y texto 100% opaco
        ExecutiveCellRenderer baseRenderer = new ExecutiveCellRenderer();
        table.setDefaultRenderer(Object.class, baseRenderer);
        table.setDefaultRenderer(Number.class, baseRenderer);
        table.setDefaultRenderer(Integer.class, baseRenderer);

        // Listener ligero de row-hover + auto-configuración de JViewport al montarse
        if (!Boolean.TRUE.equals(table.getClientProperty(INSTALLED_PROP))) {
            table.putClientProperty(INSTALLED_PROP, Boolean.TRUE);
            table.putClientProperty(HOVER_ROW_PROP, -1);

            MouseAdapter hoverListener = new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    updateHoveredRow(table, table.rowAtPoint(e.getPoint()));
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    updateHoveredRow(table, -1);
                }
            };
            table.addMouseMotionListener(hoverListener);
            table.addMouseListener(hoverListener);

            table.addHierarchyListener(e -> {
                if ((e.getChangeFlags() & HierarchyEvent.PARENT_CHANGED) != 0) {
                    configureEnclosingScrollPane(table);
                }
            });
        }

        // Aplicar píldoras en columnas indicadas
        if (pillColumns != null && pillColumns.length > 0) {
            TableColumnModel colModel = table.getColumnModel();
            PillBadgeRenderer pillRenderer = new PillBadgeRenderer();
            for (int colIdx : pillColumns) {
                if (colIdx >= 0 && colIdx < colModel.getColumnCount()) {
                    colModel.getColumn(colIdx).setCellRenderer(pillRenderer);
                }
            }
        }
    }

    /**
     * Renderizador centrado para columnas de miniatura circular (Icon) preservando row-hover translúcido.
     */
    public static DefaultTableCellRenderer avatarColumnRenderer() {
        return new DefaultTableCellRenderer() {
            private Color rowFill = ROW_EVEN;

            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, "", isSelected, false, row, column);
                setOpaque(false);
                setHorizontalAlignment(SwingConstants.CENTER);
                setIcon(value instanceof Icon ic ? ic : null);
                this.rowFill = resolveRowBackground(table, row, isSelected);
                setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
                return this;
            }

            @Override
            protected void paintComponent(Graphics g) {
                if (rowFill != null) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    try {
                        g2.setColor(rowFill);
                        g2.fillRect(0, 0, getWidth(), getHeight());
                    } finally {
                        g2.dispose();
                    }
                }
                super.paintComponent(g);
            }
        };
    }

    private static void configureEnclosingScrollPane(JTable table) {
        Container parent = table.getParent();
        if (parent instanceof JViewport viewport) {
            viewport.setOpaque(false);
            viewport.setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
            if (viewport.getParent() instanceof JScrollPane scrollPane) {
                scrollPane.setOpaque(false);
                if (scrollPane.getColumnHeader() != null) {
                    scrollPane.getColumnHeader().setOpaque(false);
                }
            }
        }
    }

    private static void updateHoveredRow(JTable table, int newRow) {
        Object prevObj = table.getClientProperty(HOVER_ROW_PROP);
        int prevRow = prevObj instanceof Integer i ? i : -1;
        if (prevRow == newRow) {
            return;
        }
        table.putClientProperty(HOVER_ROW_PROP, newRow);
        repaintRowBand(table, prevRow);
        repaintRowBand(table, newRow);
    }

    private static void repaintRowBand(JTable table, int viewRow) {
        if (viewRow < 0 || viewRow >= table.getRowCount()) {
            return;
        }
        Rectangle first = table.getCellRect(viewRow, 0, true);
        Container parent = table.getParent();
        if (parent != null) {
            parent.repaint(0, first.y, table.getWidth(), first.height + 2);
        } else {
            table.repaint(0, first.y, table.getWidth(), first.height + 2);
        }
    }

    static Color resolveRowBackground(JTable table, int row, boolean isSelected) {
        if (isSelected) {
            return ROW_SELECTED;
        }
        Object hov = table == null ? null : table.getClientProperty(HOVER_ROW_PROP);
        if (hov instanceof Integer h && h == row) {
            return ROW_HOVER;
        }
        return (row % 2 == 0) ? ROW_EVEN : ROW_ODD;
    }

    private static final class ExecutiveHeaderRenderer extends DefaultTableCellRenderer {
        private final Font trackedFont;

        private ExecutiveHeaderRenderer() {
            Font base = new Font("Segoe UI", Font.BOLD, 11);
            this.trackedFont = base.deriveFont(Map.of(TextAttribute.TRACKING, 0.06f));
            setOpaque(false);
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            String raw = value == null ? "" : value.toString().toUpperCase(Locale.ROOT);
            super.getTableCellRendererComponent(table, raw, false, false, row, column);
            setOpaque(false);
            setFont(trackedFont);
            setForeground(DesktopTheme.MUTED);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, DesktopTheme.BORDER),
                    BorderFactory.createEmptyBorder(0, 12, 0, 10)
            ));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setColor(HEADER_BG);
                g2.fillRect(0, 0, getWidth(), getHeight());
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    private static final class ExecutiveCellRenderer extends DefaultTableCellRenderer {
        private final Font cellFont = new Font("Segoe UI", Font.PLAIN, 12);
        private Color rowFill = ROW_EVEN;

        private ExecutiveCellRenderer() {
            setOpaque(false);
        }

        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, false, row, column);
            setOpaque(false);
            setFont(cellFont);
            setForeground(DesktopTheme.TEXT); // alpha = 255 estricto
            this.rowFill = resolveRowBackground(table, row, isSelected);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 10));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (rowFill != null) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setColor(rowFill);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                } finally {
                    g2.dispose();
                }
            }
            super.paintComponent(g);
        }
    }

    /**
     * Renderizador universal de insignias tipo píldora con texto 100% opaco.
     */
    public static final class PillBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(
                JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            String text = value == null ? "" : value.toString();
            Color rowBg = resolveRowBackground(table, row, isSelected);
            return new PillBadgeCell(text, rowBg);
        }
    }

    private static final class PillBadgeCell extends JComponent {
        private final String text;
        private final Color rowBg;

        private PillBadgeCell(String text, Color rowBg) {
            this.text = text;
            this.rowBg = rowBg;
            setOpaque(false);
            setPreferredSize(new Dimension(145, 34));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();
                if (rowBg != null) {
                    g2.setColor(rowBg);
                    g2.fillRect(0, 0, w, h);
                }
                if (text.isBlank()) {
                    return;
                }

                Color tone = resolveTone(text);
                Color bgPill = new Color(tone.getRed(), tone.getGreen(), tone.getBlue(), 44);
                Color borderPill = new Color(tone.getRed(), tone.getGreen(), tone.getBlue(), 125);

                boolean monospace = text.startsWith("ACME-") || text.startsWith("PRE-") || text.startsWith("TMP-");
                g2.setFont(new Font(monospace ? "Consolas" : "Segoe UI", Font.BOLD, 11));
                FontMetrics fm = g2.getFontMetrics();

                int maxTextW = Math.max(36, w - 30);
                String display = text;
                if (fm.stringWidth(display) > maxTextW) {
                    int end = display.length();
                    while (end > 1 && fm.stringWidth(display.substring(0, end) + "…") > maxTextW) {
                        end--;
                    }
                    display = display.substring(0, end).trim() + "…";
                }

                int textW = fm.stringWidth(display);
                int pillW = Math.min(w - 12, textW + 20);
                int pillH = 23;
                int px = 10;
                int py = (h - pillH) / 2;

                g2.setColor(bgPill);
                g2.fill(new RoundRectangle2D.Float(px, py, pillW, pillH, pillH, pillH));
                g2.setColor(borderPill);
                g2.setStroke(new BasicStroke(1.0f));
                g2.draw(new RoundRectangle2D.Float(px, py, pillW, pillH, pillH, pillH));

                // Texto de la píldora al 100% de opacidad (alpha = 255)
                g2.setColor(new Color(tone.getRed(), tone.getGreen(), tone.getBlue(), 255));
                int tx = px + (pillW - textW) / 2;
                int ty = py + ((pillH - fm.getHeight()) / 2) + fm.getAscent();
                g2.drawString(display, tx, ty);
            } finally {
                g2.dispose();
            }
        }

        private static Color resolveTone(String raw) {
            String norm = raw.toLowerCase(Locale.ROOT).trim();
            if (norm.contains("dentro") || norm.startsWith("activo") || norm.equals("sí") || norm.equals("si")
                    || norm.contains("huella + rostro") || norm.equals("baja") || norm.contains("exitoso")) {
                return EMERALD;
            }
            if (norm.contains("aprobado") || norm.contains("trabajador") || norm.equals("cerrado")
                    || norm.contains("huella activa") || norm.contains("rostro activo") || norm.contains("check_in")) {
                return CYAN_BADGE;
            }
            if (norm.contains("pendiente") || norm.contains("investigacion") || norm.equals("media")
                    || norm.contains("invitado") || norm.startsWith("acme-") || norm.startsWith("bloqueado")) {
                return AMBER_BADGE;
            }
            if (norm.contains("rechaz") || norm.contains("incidente") || norm.contains("prohib")
                    || norm.startsWith("inactivo") || norm.equals("no") || norm.equals("alta")
                    || norm.equals("critica") || norm.contains("fallido")) {
                return CORAL_RED;
            }
            return DesktopTheme.MUTED;
        }
    }
}
