package com.acme.sica.view;

import com.acme.sica.infrastructure.adapter.in.swing.SwingValidationHelper;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class UiTasks {
    private UiTasks() {
    }

    static <T> void run(Component parent, String message, Callable<T> operation,
                        Consumer<T> success, Consumer<String> failure) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return operation.call();
            }

            @Override
            protected void done() {
                try {
                    success.accept(get());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    failure.accept("La operación fue interrumpida.");
                } catch (ExecutionException execution) {
                    failure.accept(messageOf(execution.getCause()));
                }
            }
        }.execute();
    }

    static <T> void runValidated(Component parent,
                                 Map<String, JComponent> fieldMap,
                                 JLabel statusLabel,
                                 Callable<T> operation,
                                 Consumer<T> success) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return operation.call();
            }

            @Override
            protected void done() {
                try {
                    success.accept(get());
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    if (statusLabel != null) {
                        statusLabel.setText("La operación fue interrumpida.");
                        statusLabel.setForeground(DesktopTheme.AMBER);
                    }
                } catch (ExecutionException execution) {
                    SwingValidationHelper.handleFailure(parent, execution.getCause(), fieldMap, statusLabel);
                }
            }
        }.execute();
    }

    static String messageOf(Throwable failure) {
        return SwingValidationHelper.extractCleanMessage(failure);
    }
}
