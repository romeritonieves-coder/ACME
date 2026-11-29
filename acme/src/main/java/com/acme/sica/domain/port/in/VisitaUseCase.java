package com.acme.sica.domain.port.in;

import com.acme.sica.dto.AccesoRequestDto;
import com.acme.sica.dto.AccesoResponseDto;
import com.acme.sica.dto.AprobacionRequestDto;
import com.acme.sica.dto.EvacuacionPersonaDto;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.VwSolicitudesPendientes;
import com.acme.sica.pattern.observer.AccesoObserver;

import java.util.List;
import java.util.Map;

/**
 * Puerto de entrada para flujos de Portería, Aprobaciones en tiempo real y Censo de Evacuación.
 */
public interface VisitaUseCase {

    AccesoResponseDto procesarFlujoAcceso(AccesoRequestDto request, Usuario usuarioOperador);

    AccesoResponseDto registrarSalida(Integer visitaId, Integer puntoAccesoSalidaId, Usuario usuarioOperador);

    AccesoResponseDto registrarSalidaPorDocumento(String documento, Integer puntoAccesoSalidaId, Usuario usuarioOperador);

    AccesoResponseDto resolverSolicitud(AprobacionRequestDto request, Usuario funcionario);

    List<EvacuacionPersonaDto> obtenerReporteEvacuacion();

    Map<String, Long> obtenerMetricasEvacuacion();

    List<VwSolicitudesPendientes> obtenerSolicitudesPendientes(Usuario usuario);

    void suscribirEventos(AccesoObserver observer);

    void cancelarSuscripcionEventos(AccesoObserver observer);
}
