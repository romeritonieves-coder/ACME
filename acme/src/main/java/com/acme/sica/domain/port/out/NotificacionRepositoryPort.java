package com.acme.sica.domain.port.out;

import com.acme.sica.model.Notificacion;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para notificaciones internas en tiempo real.
 */
public interface NotificacionRepositoryPort {

    Optional<Notificacion> findById(Long id);

    List<Notificacion> findByDestinatarioUsuarioIdOrderByFechaCreacionDesc(Integer usuarioId);

    List<Notificacion> findTop10ByDestinatarioUsuarioIdOrderByFechaCreacionDesc(Integer usuarioId);

    List<Notificacion> findByDestinatarioUsuarioIdAndLeidaFalseOrderByFechaCreacionDesc(Integer usuarioId);

    Notificacion save(Notificacion notificacion);
}
