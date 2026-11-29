package com.acme.sica.domain.exception;

/**
 * Excepción base de negocio y reglas de dominio de SICA (libre de frameworks e infraestructura).
 */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }

    public DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
