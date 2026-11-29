package com.acme.sica.domain.port.in;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;

import java.util.List;

/**
 * Puerto de entrada para administración de Usuarios corporativos, biometría y RFID.
 */
public interface UsuarioUseCase {

    List<Usuario> listar();

    List<Rol> listarRoles();

    List<Empresa> listarEmpresas();

    Usuario crear(Usuario usuario, String passwordPlano);

    Usuario actualizar(Usuario cambios, String nuevaPassword);

    void activar(Integer id);

    void desactivar(Integer id);

    void desbloquear(Integer id);
}
