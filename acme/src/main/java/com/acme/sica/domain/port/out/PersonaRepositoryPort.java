package com.acme.sica.domain.port.out;

import com.acme.sica.model.Persona;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para persistencia y consulta de Personas.
 */
public interface PersonaRepositoryPort {

    Optional<Persona> findById(Integer id);

    Optional<Persona> findByDocumentoIdentidad(String documentoIdentidad);

    Optional<Persona> findByCodigoTarjetaRfid(String codigoTarjetaRfid);

    List<Persona> findWithTarjetaRfid();

    List<Persona> buscarPorNombreODocumento(String query);

    List<Persona> findAll();

    Persona save(Persona persona);

    void deleteById(Integer id);
}
