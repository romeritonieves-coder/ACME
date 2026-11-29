package com.acme.sica.domain.model;

import com.acme.sica.domain.validation.InputValidator;

import java.util.Objects;

/**
 * Objeto de valor puro de dominio para un Documento de Identidad válido (6 a 15 dígitos numéricos).
 */
public final class DocumentoIdentidad {
    private final String valor;

    private DocumentoIdentidad(String valor) {
        this.valor = valor;
    }

    public static DocumentoIdentidad of(String raw) {
        return new DocumentoIdentidad(InputValidator.validateDocumentoIdentidad(raw, "documento"));
    }

    public String valor() {
        return valor;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DocumentoIdentidad that)) {
            return false;
        }
        return Objects.equals(valor, that.valor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(valor);
    }

    @Override
    public String toString() {
        return valor;
    }
}
