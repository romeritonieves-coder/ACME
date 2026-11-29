package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;

import java.util.List;

public final class UsuariosController {
    private final SicaApplicationContext context;

    public UsuariosController(SicaApplicationContext context) {
        this.context = context;
    }

    public List<Usuario> listar() {
        return context.usuarioService().listar();
    }

    public List<Rol> listarRoles() {
        return context.usuarioService().listarRoles();
    }

    public List<Empresa> listarEmpresas() {
        return context.usuarioService().listarEmpresas();
    }

    public Usuario crear(Usuario usuario, String passwordPlano) {
        return context.usuarioService().crear(usuario, passwordPlano);
    }

    public Usuario actualizar(Usuario cambios, String nuevaPassword) {
        return context.usuarioService().actualizar(cambios, nuevaPassword);
    }

    public void activar(Integer id) {
        context.usuarioService().activar(id);
    }

    public void desactivar(Integer id) {
        context.usuarioService().desactivar(id);
    }

    public void desbloquear(Integer id) {
        context.usuarioService().desbloquear(id);
    }
}
