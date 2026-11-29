package com.acme.sica.domain.model;

import com.acme.sica.domain.validation.InputValidator;

import java.util.Objects;

/**
 * Objeto de valor puro de dominio para el aforo máximo operativo del complejo ACME.
 */
public final class CapacidadComplejo {
    public static final int DEFAULT_MAX_AFORO = 120;

    private final int maximo;

    private CapacidadComplejo(int maximo) {
        this.maximo = InputValidator.validateAforo(maximo, "aforo");
    }

    public static CapacidadComplejo of(int maximo) {
        return new CapacidadComplejo(maximo);
    }

    public static CapacidadComplejo porDefecto() {
        return new CapacidadComplejo(DEFAULT_MAX_AFORO);
    }

    public int maximo() {
        return maximo;
    }

    public long comoLong() {
        return maximo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CapacidadComplejo that)) {
            return false;
        }
        return maximo == that.maximo;
    }

    @Override
    public int hashCode() {
        return Objects.hash(maximo);
    }
}
