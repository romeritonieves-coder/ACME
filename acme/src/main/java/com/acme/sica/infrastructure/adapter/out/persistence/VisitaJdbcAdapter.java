package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.VisitaRepositoryPort;
import com.acme.sica.model.Visita;
import com.acme.sica.repository.VisitaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link VisitaRepositoryPort}.
 */
public final class VisitaJdbcAdapter implements VisitaRepositoryPort {
    private final VisitaRepository repository;

    public VisitaJdbcAdapter(VisitaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Visita> findById(Integer id) {
        return repository.findById(id);
    }

    @Override
    public Optional<Visita> findByCodigoPase(String codigoPase) {
        return repository.findByCodigoPase(codigoPase);
    }

    @Override
    public List<Visita> findVisitasActivasDentroPorPersona(Integer personaId) {
        return repository.findVisitasActivasDentroPorPersona(personaId);
    }

    @Override
    public List<Visita> findVisitasAprobadasPorPersona(Integer personaId) {
        return repository.findVisitasAprobadasPorPersona(personaId);
    }

    @Override
    public List<Visita> findSolicitudesPendientes() {
        return repository.findSolicitudesPendientes();
    }

    @Override
    public List<Visita> findAll() {
        return repository.findAll();
    }

    @Override
    public Visita save(Visita visita) {
        return repository.save(visita);
    }

    @Override
    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
