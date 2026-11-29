package com.acme.sica.view;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.controller.AuditoriaController;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.BitacoraAuditoria;
import com.acme.sica.view.components.CompactKpiStrip;
import com.acme.sica.view.components.DesertCardPanel;
import com.acme.sica.view.components.ModernScrollBarUI;
import com.acme.sica.view.components.ModernTableStyler;
import com.acme.sica.view.components.ModuleHeaderBand;
import com.acme.sica.view.components.ProportionalSummaryBar;
import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Visor forense de Bitácora de Auditoría unificado con ModuleHeaderBand,
 * CompactKpiStrip semitransparente, barra gráfica proporcional y tabla de cristal legible.
 */
public final class AuditoriaPanel extends DesktopPanel {
    private final AuditoriaController controller;
    private final CompactKpiStrip kpiStrip = new CompactKpiStrip(
            new CompactKpiStrip.KpiSpec("Eventos Cargados", "Muestra forense reciente", VectorIcons.Kind.AUDIT, DesktopTheme.SKY),
            new CompactKpiStrip.KpiSpec("Logins y Biometría", "Autenticación validada", VectorIcons.Kind.FINGERPRINT, DesktopTheme.TEAL),
            new CompactKpiStrip.KpiSpec("Accesos y Portería", "Movimientos operativos", VectorIcons.Kind.GATE, DesktopTheme.SAND_GOLD),
            new CompactKpiStrip.KpiSpec("Fallos y Alertas", "Intentos o rechazos", VectorIcons.Kind.INCIDENTS, DesktopTheme.RED)
    );
    private final ProportionalSummaryBar summaryBar =
            new ProportionalSummaryBar("Proporción por Categoría de Evento Forense");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Fecha", "Usuario", "Correo", "Acción", "Tabla", "Registro", "Detalles"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(tableModel);
    private final JTextField searchField = new JTextField(24);
    private final JLabel status = new JLabel(" ");

    public AuditoriaPanel(AppContainer container) {
        controller = new AuditoriaController(container);
        buildUi();
    }

    public AuditoriaPanel(SicaApplicationContext context) {
        this(context.appContainer());
    }

    private void buildUi() {
        JPanel northBlock = new JPanel();
        northBlock.setOpaque(false);
        northBlock.setLayout(new BoxLayout(northBlock, BoxLayout.Y_AXIS));

        JButton refresh = new JButton("Cargar últimos 100 eventos",
                VectorIcons.of(VectorIcons.Kind.REFRESH, 14, DesktopTheme.TEXT));
        DesktopTheme.setButtonColor(refresh, DesktopTheme.PRIMARY);
        refresh.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        refresh.addActionListener(event -> reload(true));

        ModuleHeaderBand headerBand = new ModuleHeaderBand(
                VectorIcons.Kind.AUDIT,
                DesktopTheme.SKY,
                "Bitácora Forense de Auditoría",
                "Registro inmutable de inicios de sesión, verificaciones biométricas, accesos y operaciones críticas.",
                refresh
        );

        northBlock.add(headerBand);
        northBlock.add(Box.createVerticalStrut(9));
        northBlock.add(kpiStrip);
        northBlock.add(Box.createVerticalStrut(9));
        northBlock.add(summaryBar);
        northBlock.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));
        add(northBlock, BorderLayout.NORTH);

        DesertCardPanel card = new DesertCardPanel(new BorderLayout(0, 10), 16);

        JPanel toolbar = new JPanel(new BorderLayout(12, 0));
        toolbar.setOpaque(false);

        DesktopTheme.styleInput(searchField);
        searchField.setPreferredSize(new Dimension(380, 34));
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                VectorIcons.of(VectorIcons.Kind.SEARCH, 15, DesktopTheme.MUTED));
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                "Filtrar bitácora por usuario, correo, acción, tabla o detalles...");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            private void filter() {
                String q = searchField.getText().trim();
                sorter.setRowFilter(q.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(q)));
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });
        toolbar.add(searchField, BorderLayout.CENTER);
        card.add(toolbar, BorderLayout.NORTH);

        ModernTableStyler.apply(table, 3);
        table.setRowSorter(sorter);
        table.getColumnModel().getColumn(3).setPreferredWidth(190);
        table.getColumnModel().getColumn(5).setMaxWidth(85);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        ModernScrollBarUI.apply(scrollPane);
        card.add(scrollPane, BorderLayout.CENTER);

        status.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        status.setForeground(DesktopTheme.MUTED);
        card.add(status, BorderLayout.SOUTH);

        add(card, BorderLayout.CENTER);
    }

    @Override
    void onActivate() {
        reload(false);
    }

    private void reload(boolean userTriggered) {
        UiTasks.run(this, "No fue posible consultar la bitácora.", controller::listarUltimosEventos,
                events -> {
                    showEvents(events);
                    if (userTriggered) {
                        ToastNotification.show(this, "Bitácora forense actualizada", ToastNotification.Type.INFO);
                    }
                },
                message -> {
                    status.setText(message);
                    status.setForeground(DesktopTheme.RED);
                });
    }

    private void showEvents(List<BitacoraAuditoria> events) {
        tableModel.setRowCount(0);
        int authCount = 0;
        int accessCount = 0;
        int adminCount = 0;
        int failureCount = 0;

        for (BitacoraAuditoria event : events) {
            String action = event.getAccionRealizada() == null ? "" : event.getAccionRealizada();
            tableModel.addRow(new Object[]{
                    event.getFechaHora(),
                    event.getUsuario() == null ? "Sistema" : event.getUsuario().getNombre(),
                    event.getUsuario() == null ? "" : event.getUsuario().getEmail(),
                    action,
                    event.getTablaAfectada(),
                    event.getRegistroIdAfectado(),
                    event.getDetalles()
            });

            String norm = action.toLowerCase(Locale.ROOT);
            if (norm.contains("fallido") || norm.contains("bloq") || norm.contains("rechaz")) {
                failureCount++;
            } else if (norm.contains("login")) {
                authCount++;
            } else if (norm.contains("check") || norm.contains("visita") || norm.contains("acceso") || norm.contains("aprob")) {
                accessCount++;
            } else {
                adminCount++;
            }
        }

        kpiStrip.updateValues(events.size(), authCount, accessCount, failureCount);
        summaryBar.setSegments(List.of(
                new ProportionalSummaryBar.Segment("Autenticación / Biometría", authCount, DesktopTheme.TEAL),
                new ProportionalSummaryBar.Segment("Accesos / Portería", accessCount, DesktopTheme.SKY),
                new ProportionalSummaryBar.Segment("Administración / Catálogos", adminCount, DesktopTheme.SAND_GOLD),
                new ProportionalSummaryBar.Segment("Fallos / Alertas", failureCount, DesktopTheme.RED)
        ));

        status.setText(events.size() + " evento(s) inmutables cargados · solo lectura");
        status.setForeground(DesktopTheme.MUTED);
    }
}
