package com.acme.sica.domain.port.in;

import com.acme.sica.dto.LoginRequest;
import com.acme.sica.dto.LoginResponse;
import com.acme.sica.model.Usuario;

import java.util.List;

/**
 * Puerto de entrada para autenticación tradicional, biométrica y por tarjeta RFID.
 */
public interface AuthUseCase {

    LoginResponse autenticar(LoginRequest request, String ipOrigen);

    LoginResponse autenticarPorHuella(String identificador, String ipOrigen);

    LoginResponse autenticarPorRostro(String identificador, String ipOrigen);

    LoginResponse autenticarPorRfid(String codigoTarjeta, String ipOrigen);

    List<Usuario> listarUsuariosConHuella();

    List<Usuario> listarUsuariosConRostro();

    List<Usuario> listarUsuariosConTarjetaRfid();
}
