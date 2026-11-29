package com.acme.sica.domain.port.out;

import com.acme.sica.model.Usuario;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para persistencia y consulta de Usuarios corporativos, biometría y RFID.
 */
public interface UsuarioRepositoryPort {

    Optional<Usuario> findById(Integer id);

    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findByCodigoTarjetaRfid(String codigoTarjeta);

    Optional<Usuario> findByEmailOrHuellaToken(String identifier);

    Optional<Usuario> findByEmailOrRostroToken(String identifier);

    List<Usuario> findByHuellaHabilitadaTrue();

    List<Usuario> findByRostroHabilitadoTrue();

    List<Usuario> findWithTarjetaRfid();

    List<Usuario> findByEmpresaId(Integer empresaId);

    List<Usuario> findByRolId(Integer rolId);

    List<Usuario> findAll();

    Usuario save(Usuario usuario);

    void deleteById(Integer id);
}
