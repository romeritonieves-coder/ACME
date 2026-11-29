package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.VisitaUseCase;
import com.acme.sica.dto.AccesoResponseDto;
import com.acme.sica.dto.AprobacionRequestDto;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.VwSolicitudesPendientes;
import com.acme.sica.pattern.observer.AccesoObserver;
import com.acme.sica.security.SessionManager;

import java.util.List;

/**
 * Controlador de Aprobaciones en Tiempo Real: consume exclusivamente {@link VisitaUseCase}.
 */
public final class AprobacionesController {
    private final VisitaUseCase visitaUseCase;

    public AprobacionesController(AppContainer container) {
        this(container.visitaUseCase());
    }

    public AprobacionesController(VisitaUseCase visitaUseCase) {
        this.visitaUseCase = visitaUseCase;
    }

    public AprobacionesController(SicaApplicationContext context) {
        this(context.appContainer().visitaUseCase());
    }

    public List<VwSolicitudesPendientes> pendientes() {
        return visitaUseCase.obtenerSolicitudesPendientes(currentUser());
    }

    public AccesoResponseDto resolver(Integer visitaId, boolean aprobado, String observaciones) {
        return visitaUseCase.resolverSolicitud(AprobacionRequestDto.builder()
                .visitaId(visitaId)
                .aprobado(aprobado)
                .observaciones(observaciones)
                .build(), currentUser());
    }

    public void suscribir(AccesoObserver observer) {
        visitaUseCase.suscribirEventos(observer);
    }

    public void cancelarSuscripcion(AccesoObserver observer) {
        visitaUseCase.cancelarSuscripcionEventos(observer);
    }

    private Usuario currentUser() {
        Usuario user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            throw new SecurityException("No hay una sesión activa.");
        }
        return user;
    }
}
