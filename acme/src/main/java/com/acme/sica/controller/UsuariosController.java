package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.UsuarioUseCase;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;

import java.util.List;

/**
 * Controlador de administración de Usuarios: consume exclusivamente {@link UsuarioUseCase}.
 */
public final class UsuariosController {
    private final UsuarioUseCase usuarioUseCase;

    public UsuariosController(AppContainer container) {
        this(container.usuarioUseCase());
    }

    public UsuariosController(UsuarioUseCase usuarioUseCase) {
        this.usuarioUseCase = usuarioUseCase;
    }

    public UsuariosController(SicaApplicationContext context) {
        this(context.appContainer().usuarioUseCase());
    }

    public List<Usuario> listar() {
        return usuarioUseCase.listar();
    }

    public List<Rol> listarRoles() {
        return usuarioUseCase.listarRoles();
    }

    public List<Empresa> listarEmpresas() {
        return usuarioUseCase.listarEmpresas();
    }

    public Usuario crear(Usuario usuario, String passwordPlano) {
        return usuarioUseCase.crear(usuario, passwordPlano);
    }

    public Usuario actualizar(Usuario cambios, String nuevaPassword) {
        return usuarioUseCase.actualizar(cambios, nuevaPassword);
    }

    public void activar(Integer id) {
        usuarioUseCase.activar(id);
    }

    public void desactivar(Integer id) {
        usuarioUseCase.desactivar(id);
    }

    public void desbloquear(Integer id) {
        usuarioUseCase.desbloquear(id);
    }
}
