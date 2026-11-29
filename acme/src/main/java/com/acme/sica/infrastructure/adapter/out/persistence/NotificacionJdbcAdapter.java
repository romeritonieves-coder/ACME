package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.NotificacionRepositoryPort;
import com.acme.sica.model.Notificacion;
import com.acme.sica.repository.NotificacionRepository;

import java.util.List;
import java.util.Optional;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link NotificacionRepositoryPort}.
 */
public final class NotificacionJdbcAdapter implements NotificacionRepositoryPort {
    private final NotificacionRepository repository;

    public NotificacionJdbcAdapter(NotificacionRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Notificacion> findById(Long id) {
        return repository.findById(id);
    }

    @Override
    public List<Notificacion> findByDestinatarioUsuarioIdOrderByFechaCreacionDesc(Integer usuarioId) {
        return repository.findByDestinatarioUsuarioIdOrderByFechaCreacionDesc(usuarioId);
    }

    @Override
    public List<Notificacion> findTop10ByDestinatarioUsuarioIdOrderByFechaCreacionDesc(Integer usuarioId) {
        return repository.findTop10ByDestinatarioUsuarioIdOrderByFechaCreacionDesc(usuarioId);
    }

    @Override
    public List<Notificacion> findByDestinatarioUsuarioIdAndLeidaFalseOrderByFechaCreacionDesc(Integer usuarioId) {
        return repository.findByDestinatarioUsuarioIdAndLeidaFalseOrderByFechaCreacionDesc(usuarioId);
    }

    @Override
    public Notificacion save(Notificacion notificacion) {
        return repository.save(notificacion);
    }
}
