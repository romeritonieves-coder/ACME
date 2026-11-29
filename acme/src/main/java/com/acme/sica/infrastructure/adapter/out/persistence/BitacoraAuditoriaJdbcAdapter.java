package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.BitacoraAuditoriaRepositoryPort;
import com.acme.sica.model.BitacoraAuditoria;
import com.acme.sica.repository.BitacoraAuditoriaRepository;

import java.util.List;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link BitacoraAuditoriaRepositoryPort}.
 */
public final class BitacoraAuditoriaJdbcAdapter implements BitacoraAuditoriaRepositoryPort {
    private final BitacoraAuditoriaRepository repository;

    public BitacoraAuditoriaJdbcAdapter(BitacoraAuditoriaRepository repository) {
        this.repository = repository;
    }

    @Override
    public BitacoraAuditoria save(BitacoraAuditoria bitacora) {
        return repository.save(bitacora);
    }

    @Override
    public List<BitacoraAuditoria> findTop100ByOrderByFechaHoraDesc() {
        return repository.findTop100ByOrderByFechaHoraDesc();
    }

    @Override
    public List<BitacoraAuditoria> findTop10ByOrderByFechaHoraDesc() {
        return repository.findTop10ByOrderByFechaHoraDesc();
    }
}
