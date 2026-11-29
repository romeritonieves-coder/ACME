package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.IncidenteRepositoryPort;
import com.acme.sica.model.Incidente;
import com.acme.sica.repository.IncidenteRepository;

import java.util.List;
import java.util.Optional;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link IncidenteRepositoryPort}.
 */
public final class IncidenteJdbcAdapter implements IncidenteRepositoryPort {
    private final IncidenteRepository repository;

    public IncidenteJdbcAdapter(IncidenteRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Incidente> findById(Integer id) {
        return repository.findById(id);
    }

    @Override
    public List<Incidente> findAllByOrderByFechaDesc() {
        return repository.findAllByOrderByFechaDesc();
    }

    @Override
    public Incidente save(Incidente incidente) {
        return repository.save(incidente);
    }

    @Override
    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
