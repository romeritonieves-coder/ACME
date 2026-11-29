package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.VisitaUseCase;
import com.acme.sica.dto.EvacuacionPersonaDto;
import com.acme.sica.infrastructure.config.AppContainer;

import java.util.List;

/**
 * Controlador del Censo de Evacuación: consume exclusivamente {@link VisitaUseCase}.
 */
public final class EvacuacionController {
    private final VisitaUseCase visitaUseCase;

    public EvacuacionController(AppContainer container) {
        this(container.visitaUseCase());
    }

    public EvacuacionController(VisitaUseCase visitaUseCase) {
        this.visitaUseCase = visitaUseCase;
    }

    public EvacuacionController(SicaApplicationContext context) {
        this(context.appContainer().visitaUseCase());
    }

    public List<EvacuacionPersonaDto> listarDentro() {
        return visitaUseCase.obtenerReporteEvacuacion();
    }
}
