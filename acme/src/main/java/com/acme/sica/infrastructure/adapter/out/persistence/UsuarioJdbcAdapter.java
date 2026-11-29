package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.UsuarioRepositoryPort;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link UsuarioRepositoryPort}.
 */
public final class UsuarioJdbcAdapter implements UsuarioRepositoryPort {
    private final UsuarioRepository repository;

    public UsuarioJdbcAdapter(UsuarioRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Usuario> findById(Integer id) {
        return repository.findById(id);
    }

    @Override
    public Optional<Usuario> findByEmail(String email) {
        return repository.findByEmail(email);
    }

    @Override
    public Optional<Usuario> findByCodigoTarjetaRfid(String codigoTarjeta) {
        return repository.findByCodigoTarjetaRfid(codigoTarjeta);
    }

    @Override
    public Optional<Usuario> findByEmailOrHuellaToken(String identifier) {
        return repository.findByEmailOrHuellaToken(identifier);
    }

    @Override
    public Optional<Usuario> findByEmailOrRostroToken(String identifier) {
        return repository.findByEmailOrRostroToken(identifier);
    }

    @Override
    public List<Usuario> findByHuellaHabilitadaTrue() {
        return repository.findByHuellaHabilitadaTrue();
    }

    @Override
    public List<Usuario> findByRostroHabilitadoTrue() {
        return repository.findByRostroHabilitadoTrue();
    }

    @Override
    public List<Usuario> findWithTarjetaRfid() {
        return repository.findWithTarjetaRfid();
    }

    @Override
    public List<Usuario> findByEmpresaId(Integer empresaId) {
        return repository.findByEmpresaId(empresaId);
    }

    @Override
    public List<Usuario> findByRolId(Integer rolId) {
        return repository.findByRolId(rolId);
    }

    @Override
    public List<Usuario> findAll() {
        return repository.findAll();
    }

    @Override
    public Usuario save(Usuario usuario) {
        return repository.save(usuario);
    }

    @Override
    public void deleteById(Integer id) {
        repository.deleteById(id);
    }
}
