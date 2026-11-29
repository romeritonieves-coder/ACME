package com.acme.sica.infrastructure.adapter.in.swing;

import com.acme.sica.domain.exception.DomainException;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.view.DesktopTheme;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.Color;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionListener;
import java.util.Map;

/**
 * Adaptador auxiliar de entrada para Swing que gestiona el resaltado visual de campos inválidos
 * y presenta alertas limpias de {@link ValidationException} y {@link DomainException} sin cerrar
 * ni congelar las ventanas activas.
 */
public final class SwingValidationHelper {
    private static final String PROP_ORIGINAL_BORDER = "sica.validation.originalBorder";
    private static final String PROP_LISTENER_INSTALLED = "sica.validation.listenerInstalled";
    private static final Color ERROR_BORDER_COLOR = new Color(0xEF, 0x44, 0x44);

    private SwingValidationHelper() {
    }

    /**
     * Restaura el borde normal de los componentes indicados antes de ejecutar una nueva validación.
     */
    public static void clearHighlights(JComponent... components) {
        if (components == null) {
            return;
        }
        for (JComponent component : components) {
            restoreBorder(component);
        }
    }

    /**
     * Resalta visualmente un componente inválido con borde rojo y foco activo,
     * restaurando su borde original en cuanto el usuario edita el valor.
     */
    public static void highlightInvalidField(JComponent component) {
        if (component == null) {
            return;
        }
        if (component.getClientProperty(PROP_ORIGINAL_BORDER) == null) {
            Border current = component.getBorder();
            component.putClientProperty(PROP_ORIGINAL_BORDER, current);
        }
        Border innerPadding = BorderFactory.createEmptyBorder(6, 9, 6, 9);
        if (component instanceof JComboBox<?>) {
            innerPadding = BorderFactory.createEmptyBorder(2, 4, 2, 4);
        } else if (!(component instanceof JTextComponent)) {
            innerPadding = BorderFactory.createEmptyBorder(1, 1, 1, 1);
        }
        component.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ERROR_BORDER_COLOR, 2, true),
                innerPadding
        ));
        installAutoResetListener(component);
        component.requestFocusInWindow();
        component.repaint();
    }

    public static void restoreBorder(JComponent component) {
        if (component == null) {
            return;
        }
        Object saved = component.getClientProperty(PROP_ORIGINAL_BORDER);
        if (saved instanceof Border original) {
            component.setBorder(original);
            component.putClientProperty(PROP_ORIGINAL_BORDER, null);
            component.repaint();
        }
    }

    /**
     * Maneja una {@link ValidationException}: resalta el campo afectado, actualiza la etiqueta de estado
     * y muestra un diálogo de advertencia limpio sin cerrar la ventana.
     */
    public static void handleValidationException(Component parent,
                                                 ValidationException ex,
                                                 Map<String, JComponent> fieldMap,
                                                 JLabel statusLabel) {
        if (fieldMap != null && ex.getField() != null) {
            JComponent target = fieldMap.get(ex.getField());
            if (target != null) {
                highlightInvalidField(target);
            }
        }
        if (statusLabel != null) {
            statusLabel.setText(ex.getMessage());
            statusLabel.setForeground(DesktopTheme.AMBER);
        }
        showWarningDialog(parent, ex.getMessage(), "Validación de datos · SICA");
    }

    /**
     * Inspecciona cualquier excepción (por ejemplo desde un SwingWorker) y aplica el manejo adecuado
     * para ValidationException, DomainException o errores generales.
     */
    public static void handleFailure(Component parent,
                                     Throwable failure,
                                     Map<String, JComponent> fieldMap,
                                     JLabel statusLabel) {
        ValidationException validation = findInChain(failure, ValidationException.class);
        if (validation != null) {
            handleValidationException(parent, validation, fieldMap, statusLabel);
            return;
        }
        DomainException domain = findInChain(failure, DomainException.class);
        if (domain != null) {
            if (statusLabel != null) {
                statusLabel.setText(domain.getMessage());
                statusLabel.setForeground(DesktopTheme.AMBER);
            }
            showWarningDialog(parent, domain.getMessage(), "Regla de negocio · SICA");
            return;
        }
        String msg = extractCleanMessage(failure);
        if (statusLabel != null) {
            statusLabel.setText(msg);
            statusLabel.setForeground(DesktopTheme.RED);
        }
        showWarningDialog(parent, msg, "Aviso operativo · SICA");
    }

    public static void showWarningDialog(Component parent, String message, String title) {
        if (!GraphicsEnvironment.isHeadless()) {
            JOptionPane.showMessageDialog(parent, message, title, JOptionPane.WARNING_MESSAGE);
        }
    }

    public static <E extends Throwable> E findInChain(Throwable error, Class<E> type) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth < 12) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            current = current.getCause();
            depth++;
        }
        return null;
    }

    public static String extractCleanMessage(Throwable failure) {
        if (failure == null) {
            return "Error inesperado al procesar la solicitud.";
        }
        Throwable current = failure;
        while (current.getCause() != null
                && (current.getMessage() == null || current.getMessage().isBlank())) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank()
                ? "No fue posible completar la operación solicitada."
                : message;
    }

    private static void installAutoResetListener(JComponent component) {
        if (Boolean.TRUE.equals(component.getClientProperty(PROP_LISTENER_INSTALLED))) {
            return;
        }
        component.putClientProperty(PROP_LISTENER_INSTALLED, Boolean.TRUE);
        if (component instanceof JTextComponent textComponent) {
            textComponent.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    restoreBorder(component);
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    restoreBorder(component);
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    restoreBorder(component);
                }
            });
        } else if (component instanceof JComboBox<?> comboBox) {
            ActionListener listener = e -> restoreBorder(component);
            comboBox.addActionListener(listener);
        }
    }
}
