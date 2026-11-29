package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.AuditoriaUseCase;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.BitacoraAuditoria;

import java.util.List;

/**
 * Controlador del visor forense de Auditoría: consume exclusivamente {@link AuditoriaUseCase}.
 */
public final class AuditoriaController {
    private final AuditoriaUseCase auditoriaUseCase;

    public AuditoriaController(AppContainer container) {
        this(container.auditoriaUseCase());
    }

    public AuditoriaController(AuditoriaUseCase auditoriaUseCase) {
        this.auditoriaUseCase = auditoriaUseCase;
    }

    public AuditoriaController(SicaApplicationContext context) {
        this(context.appContainer().auditoriaUseCase());
    }

    public List<BitacoraAuditoria> listarUltimosEventos() {
        return auditoriaUseCase.obtenerUltimosEventos();
    }
}
