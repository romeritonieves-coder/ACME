package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.dto.AccesoRequestDto;
import com.acme.sica.dto.AccesoResponseDto;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.dto.TipoFlujoAcceso;
import com.acme.sica.model.Usuario;

import java.util.List;
import java.util.Optional;

public final class PorteriaController {
    private final SicaApplicationContext context;

    public PorteriaController(SicaApplicationContext context) {
        this.context = context;
    }

    public Optional<PersonaDto> buscarPersona(String documento) {
        return context.personaService().buscarPorDocumento(documento);
    }

    public Optional<PersonaDto> resolverTarjetaRfid(String codigoTarjeta) {
        if (codigoTarjeta == null || codigoTarjeta.isBlank()) {
            return Optional.empty();
        }
        Optional<PersonaDto> direct = context.personaService().buscarPorTarjetaRfidODocumento(codigoTarjeta.trim());
        if (direct.isPresent()) {
            return direct;
        }
        // Si es el carnet RFID de un usuario corporativo, buscar coincidencia por nombre en personas
        List<Usuario> usersWithCards = context.authService().listarUsuariosConTarjetaRfid();
        for (Usuario u : usersWithCards) {
            if (u.getCodigoTarjetaRfid() != null && u.getCodigoTarjetaRfid().equalsIgnoreCase(codigoTarjeta.trim())) {
                List<PersonaDto> matches = context.personaService().buscarPersonas(u.getNombre());
                if (!matches.isEmpty()) {
                    return Optional.of(matches.get(0));
                }
            }
        }
        return Optional.empty();
    }

    public List<PersonaDto> listarPersonasConCarnetRfid() {
        List<PersonaDto> withRfid = context.personaService().listarConTarjetaRfid();
        if (!withRfid.isEmpty()) {
            return withRfid;
        }
        return context.personaService().buscarPersonas("");
    }

    public AccesoResponseDto procesar(String documento, TipoFlujoAcceso tipo, Integer empresaId, Integer anfitrionId,
                                      String motivo) {
        Usuario user = currentUser();
        return context.accesoService().procesarFlujoAcceso(AccesoRequestDto.builder()
                .tipoFlujo(tipo).documentoIdentidad(documento).empresaDestinoId(empresaId)
                .anfitrionId(anfitrionId).motivoVisita(motivo).build(), user);
    }

    public AccesoResponseDto registrarSalida(String documento) {
        return context.accesoService().registrarSalidaPorDocumento(documento, null, currentUser());
    }

    public AccesoResponseDto regularizarSalida(String documento) {
        return procesar(documento, TipoFlujoAcceso.SALIDA_OLVIDADA, null, null,
                "Regularización automática de salida olvidada");
    }

    private Usuario currentUser() {
        Usuario user = com.acme.sica.security.SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            throw new SecurityException("No hay una sesión activa.");
        }
        return user;
    }
}
