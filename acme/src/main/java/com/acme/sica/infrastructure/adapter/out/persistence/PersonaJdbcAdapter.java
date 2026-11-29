package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.PersonaRepositoryPort;
import com.acme.sica.model.Persona;
import com.acme.sica.repository.PersonaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link PersonaRepositoryPort}.
 */
public final class PersonaJdbcAdapter implements PersonaRepositoryPort {
    private final PersonaRepository repository;

    public PersonaJdbcAdapter(PersonaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Persona> findById(Integer id) {
        return repository.findById(id);
    }

    @Override
    public Optional<Persona> findByDocumentoIdentidad(String documentoIdentidad) {
        return repository.findByDocumentoIdentidad(documentoIdentidad);
    }

    @Override
    public Optional<Persona> findByCodigoTarjetaRfid(String codigoTarjetaRfid) {
        return repository.findByCodigoTarjetaRfid(codigoTarjetaRfid);
    }

    @Override
    public List<Persona> findWithTarjetaRfid() {
        return repository.findWithTarjetaRfid();
    }

    @Override
    public List<Persona> buscarPorNombreODocumento(String query) {
        return repository.buscarPorNombreODocumento(query);
    }

    @Override
    public List<Persona> findAll() {
        return repository.findAll();
    }

    @Override
    public Persona save(Persona persona) {
        return repository.save(persona);
    }

    @Override
    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
