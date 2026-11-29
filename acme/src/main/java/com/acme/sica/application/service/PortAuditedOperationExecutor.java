package com.acme.sica.application.service;

import com.acme.sica.domain.port.in.AuditoriaUseCase;
import com.acme.sica.domain.port.out.TransactionPort;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.SessionManager;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ejecutor auditable hexagonal (Patrón Proxy sobre puertos):
 * valida permisos RBAC en sesión, ejecuta dentro de TransactionPort y registra eventos
 * de éxito o fallo en AuditoriaUseCase sin acoplarse a JDBC.
 */
public class PortAuditedOperationExecutor {
    private static final Logger LOGGER = Logger.getLogger(PortAuditedOperationExecutor.class.getName());

    private final TransactionPort transactionPort;
    private final AuditoriaUseCase auditoriaUseCase;
    private final SessionManager sessionManager;

    public PortAuditedOperationExecutor(TransactionPort transactionPort,
                                        AuditoriaUseCase auditoriaUseCase,
                                        SessionManager sessionManager) {
        this.transactionPort = transactionPort;
        this.auditoriaUseCase = auditoriaUseCase;
        this.sessionManager = sessionManager;
    }

    public <T> T execute(String permission, String action, String table, Integer recordId,
                         Callable<T> operation) {
        Usuario user = sessionManager.getCurrentUser();
        try {
            return transactionPort.inTransaction(() -> {
                if (permission != null && !permission.isBlank()) {
                    sessionManager.requirePermission(permission);
                }
                T result = operation.call();
                auditoriaUseCase.registrarEvento(user, action, table, recordId, "127.0.0.1", null);
                return result;
            });
        } catch (RuntimeException failure) {
            try {
                auditoriaUseCase.registrarEvento(user, action + "_FALLIDO", table, recordId, "127.0.0.1",
                        Map.of("error", failure.getMessage() == null
                                ? failure.getClass().getSimpleName() : failure.getMessage()));
            } catch (RuntimeException auditFailure) {
                failure.addSuppressed(auditFailure);
                LOGGER.log(Level.SEVERE, "No se pudo registrar auditoría de fallo para " + action, auditFailure);
            }
            throw failure;
        }
    }

    public <T> T executeAs(Usuario actor, String permission, String action, String table, Integer recordId,
                           Callable<T> operation) {
        return execute(permission, action, table, recordId, () -> {
            Usuario authenticated = sessionManager.getCurrentUser();
            if (actor == null || authenticated == null || !Objects.equals(actor.getId(), authenticated.getId())) {
                throw new SecurityException("El operador debe coincidir con la sesión autenticada activa.");
            }
            return operation.call();
        });
    }

    public void executeAs(Usuario actor, String permission, String action, String table, Integer recordId,
                          Runnable operation) {
        executeAs(actor, permission, action, table, recordId, () -> {
            operation.run();
            return null;
        });
    }

    public void execute(String permission, String action, String table, Integer recordId, Runnable operation) {
        execute(permission, action, table, recordId, () -> {
            operation.run();
            return null;
        });
    }
}
