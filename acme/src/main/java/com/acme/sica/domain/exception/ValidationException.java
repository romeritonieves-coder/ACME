package com.acme.sica.domain.exception;

/**
 * Excepción de validación de datos de entrada y rangos numéricos/lógicos.
 * Incluye el identificador opcional del campo afectado para que los adaptadores UI puedan resaltarlo.
 */
public class ValidationException extends DomainException {
    private final String field;

    public ValidationException(String message) {
        super(message);
        this.field = null;
    }

    public ValidationException(String field, String message) {
        super(message);
        this.field = (field == null || field.isBlank()) ? null : field.trim();
    }

    public String getField() {
        return field;
    }
}
