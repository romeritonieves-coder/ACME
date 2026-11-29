package com.acme.sica.domain.port.out;

import java.util.concurrent.Callable;

/**
 * Puerto de salida para demarcación transaccional y verificación de salud del almacén de datos.
 * Desacopla la capa de aplicación de JDBC/HikariCP.
 */
public interface TransactionPort {

    <T> T inTransaction(Callable<T> operation);

    void afterCommit(Runnable action);

    boolean isConnectionHealthy();
}
