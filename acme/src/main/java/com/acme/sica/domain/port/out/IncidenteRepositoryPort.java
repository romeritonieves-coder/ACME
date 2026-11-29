package com.acme.sica.domain.port.out;

import com.acme.sica.model.Incidente;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para persistencia y consulta de Incidentes de seguridad.
 */
public interface IncidenteRepositoryPort {

    Optional<Incidente> findById(Integer id);

    List<Incidente> findAllByOrderByFechaDesc();

    Incidente save(Incidente incidente);

    void deleteById(Integer id);
}
