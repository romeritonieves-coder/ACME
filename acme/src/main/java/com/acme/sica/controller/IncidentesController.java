package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.IncidenteUseCase;
import com.acme.sica.dto.IncidenteDto;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.SessionManager;

import java.util.List;

/**
 * Controlador de Incidentes de seguridad: consume exclusivamente {@link IncidenteUseCase}.
 */
public final class IncidentesController {
    private final IncidenteUseCase incidenteUseCase;

    public IncidentesController(AppContainer container) {
        this(container.incidenteUseCase());
    }

    public IncidentesController(IncidenteUseCase incidenteUseCase) {
        this.incidenteUseCase = incidenteUseCase;
    }

    public IncidentesController(SicaApplicationContext context) {
        this(context.appContainer().incidenteUseCase());
    }

    public List<IncidenteDto> listar() {
        return incidenteUseCase.listarTodos();
    }

    public IncidenteDto registrar(IncidenteDto dto) {
        return incidenteUseCase.registrarIncidente(dto, currentUser());
    }

    public IncidenteDto actualizarEstado(Integer id, String estado, String acciones) {
        return incidenteUseCase.actualizarEstado(id, estado, acciones, currentUser());
    }

    private Usuario currentUser() {
        Usuario user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            throw new SecurityException("No hay una sesión activa.");
        }
        return user;
    }
}
