package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.EmpresaRepositoryPort;
import com.acme.sica.model.Empresa;
import com.acme.sica.repository.EmpresaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link EmpresaRepositoryPort}.
 */
public final class EmpresaJdbcAdapter implements EmpresaRepositoryPort {
    private final EmpresaRepository repository;

    public EmpresaJdbcAdapter(EmpresaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Empresa> findById(Integer id) {
        return repository.findById(id);
    }

    @Override
    public Optional<Empresa> findByNombre(String nombre) {
        return repository.findByNombre(nombre);
    }

    @Override
    public Optional<Empresa> findByNit(String nit) {
        return repository.findByNit(nit);
    }

    @Override
    public List<Empresa> findAll() {
        return repository.findAll();
    }

    @Override
    public List<Empresa> findByEstaActivaTrue() {
        return repository.findByEstaActivaTrue();
    }

    @Override
    public Empresa save(Empresa empresa) {
        return repository.save(empresa);
    }

    @Override
    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
