package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.AuthUseCase;
import com.acme.sica.domain.port.in.PersonaUseCase;
import com.acme.sica.domain.port.in.VisitaUseCase;
import com.acme.sica.dto.AccesoRequestDto;
import com.acme.sica.dto.AccesoResponseDto;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.dto.TipoFlujoAcceso;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Usuario;
import com.acme.sica.pattern.observer.AccesoObserver;
import com.acme.sica.security.SessionManager;

import java.util.List;
import java.util.Optional;

/**
 * Controlador de Portería desacoplado: consume exclusivamente {@link VisitaUseCase},
 * {@link PersonaUseCase} y {@link AuthUseCase}.
 */
public final class PorteriaController {
    private final VisitaUseCase visitaUseCase;
    private final PersonaUseCase personaUseCase;
    private final AuthUseCase authUseCase;

    public PorteriaController(AppContainer container) {
        this(container.visitaUseCase(), container.personaUseCase(), container.authUseCase());
    }

    public PorteriaController(VisitaUseCase visitaUseCase,
                              PersonaUseCase personaUseCase,
                              AuthUseCase authUseCase) {
        this.visitaUseCase = visitaUseCase;
        this.personaUseCase = personaUseCase;
        this.authUseCase = authUseCase;
    }

    public PorteriaController(SicaApplicationContext context) {
        this(context.appContainer());
    }

    public Optional<PersonaDto> buscarPersona(String documento) {
        return personaUseCase.buscarPorDocumento(documento);
    }

    public Optional<PersonaDto> resolverTarjetaRfid(String codigoTarjeta) {
        if (codigoTarjeta == null || codigoTarjeta.isBlank()) {
            return Optional.empty();
        }
        Optional<PersonaDto> direct = personaUseCase.buscarPorTarjetaRfidODocumento(codigoTarjeta.trim());
        if (direct.isPresent()) {
            return direct;
        }
        List<Usuario> usersWithCards = authUseCase.listarUsuariosConTarjetaRfid();
        for (Usuario u : usersWithCards) {
            if (u.getCodigoTarjetaRfid() != null && u.getCodigoTarjetaRfid().equalsIgnoreCase(codigoTarjeta.trim())) {
                List<PersonaDto> matches = personaUseCase.buscarPersonas(u.getNombre());
                if (!matches.isEmpty()) {
                    return Optional.of(matches.get(0));
                }
            }
        }
        return Optional.empty();
    }

    public List<PersonaDto> listarPersonasConCarnetRfid() {
        List<PersonaDto> withRfid = personaUseCase.listarConTarjetaRfid();
        if (!withRfid.isEmpty()) {
            return withRfid;
        }
        return personaUseCase.buscarPersonas("");
    }

    public AccesoResponseDto procesar(String documento, TipoFlujoAcceso tipo, Integer empresaId,
                                      Integer anfitrionId, String motivo) {
        Usuario user = currentUser();
        return visitaUseCase.procesarFlujoAcceso(AccesoRequestDto.builder()
                .tipoFlujo(tipo)
                .documentoIdentidad(documento)
                .empresaDestinoId(empresaId)
                .anfitrionId(anfitrionId)
                .motivoVisita(motivo)
                .build(), user);
    }

    public AccesoResponseDto registrarSalida(String documento) {
        return visitaUseCase.registrarSalidaPorDocumento(documento, null, currentUser());
    }

    public AccesoResponseDto regularizarSalida(String documento) {
        return procesar(documento, TipoFlujoAcceso.SALIDA_OLVIDADA, null, null,
                "Regularización automática de salida olvidada");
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
