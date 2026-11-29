package com.acme.sica.domain.port.out;

import com.acme.sica.model.BitacoraAuditoria;

import java.util.List;

/**
 * Puerto de salida para la bitácora forense inmutable de auditoría.
 */
public interface BitacoraAuditoriaRepositoryPort {

    BitacoraAuditoria save(BitacoraAuditoria bitacora);

    List<BitacoraAuditoria> findTop100ByOrderByFechaHoraDesc();

    List<BitacoraAuditoria> findTop10ByOrderByFechaHoraDesc();
}
