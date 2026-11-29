package com.acme.sica.domain.port.out;

import com.acme.sica.model.Visita;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para persistencia y consulta de Visitas y movimientos de acceso.
 */
public interface VisitaRepositoryPort {

    Optional<Visita> findById(Integer id);

    Optional<Visita> findByCodigoPase(String codigoPase);

    List<Visita> findVisitasActivasDentroPorPersona(Integer personaId);

    List<Visita> findVisitasAprobadasPorPersona(Integer personaId);

    List<Visita> findSolicitudesPendientes();

    List<Visita> findAll();

    Visita save(Visita visita);

    void deleteById(Integer id);
}
