package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.PersonaUseCase;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.SessionManager;

import java.util.List;

/**
 * Controlador del Directorio de Personas: consume exclusivamente {@link PersonaUseCase}.
 */
public final class PersonasController {
    private final PersonaUseCase personaUseCase;

    public PersonasController(AppContainer container) {
        this(container.personaUseCase());
    }

    public PersonasController(PersonaUseCase personaUseCase) {
        this.personaUseCase = personaUseCase;
    }

    public PersonasController(SicaApplicationContext context) {
        this(context.appContainer().personaUseCase());
    }

    public List<PersonaDto> buscar(String filtro) {
        return personaUseCase.buscarPersonas(filtro);
    }

    public PersonaDto guardar(PersonaDto persona) {
        Usuario user = currentUser();
        return persona.getId() == null
                ? personaUseCase.registrarPersona(persona, user)
                : personaUseCase.actualizarPersona(persona, user);
    }

    public void eliminar(Integer id) {
        personaUseCase.eliminarPersona(id, currentUser());
    }

    private Usuario currentUser() {
        Usuario user = SessionManager.getInstance().getCurrentUser();
        if (user == null) {
            throw new SecurityException("No hay una sesión activa.");
        }
        return user;
    }
}
