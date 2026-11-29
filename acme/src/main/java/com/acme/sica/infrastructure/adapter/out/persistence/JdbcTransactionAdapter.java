package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.config.DatabaseConnectionManager;
import com.acme.sica.domain.port.out.TransactionPort;

import java.sql.Connection;
import java.util.concurrent.Callable;

/**
 * Adaptador de infraestructura JDBC/HikariCP que implementa {@link TransactionPort}.
 */
public final class JdbcTransactionAdapter implements TransactionPort, AutoCloseable {
    private final DatabaseConnectionManager database;

    public JdbcTransactionAdapter(DatabaseConnectionManager database) {
        this.database = database;
    }

    @Override
    public <T> T inTransaction(Callable<T> operation) {
        return database.inTransaction(operation);
    }

    @Override
    public void afterCommit(Runnable action) {
        database.afterCommit(action);
    }

    @Override
    public boolean isConnectionHealthy() {
        try {
            return database.withConnection((Connection conn) -> conn.isValid(3));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    @Override
    public void close() {
        database.close();
    }
}
