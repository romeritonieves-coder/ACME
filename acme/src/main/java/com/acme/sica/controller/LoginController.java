package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.AuthUseCase;
import com.acme.sica.dto.LoginRequest;
import com.acme.sica.dto.LoginResponse;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Usuario;

import java.util.List;

/**
 * Controlador de inicio de sesión desacoplado: consume exclusivamente {@link AuthUseCase}.
 */
public final class LoginController {
    private final AuthUseCase authUseCase;

    public LoginController(AppContainer container) {
        this(container.authUseCase());
    }

    public LoginController(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    public LoginController(SicaApplicationContext context) {
        this(context.appContainer().authUseCase());
    }

    public LoginResponse autenticar(String email, char[] password) {
        return authUseCase.autenticar(
                LoginRequest.builder().email(email).password(new String(password)).build(), "desktop");
    }

    public LoginResponse autenticarPorHuella(String identificador) {
        return authUseCase.autenticarPorHuella(identificador, "desktop-biometric");
    }

    public LoginResponse autenticarPorRostro(String identificador) {
        return authUseCase.autenticarPorRostro(identificador, "desktop-facial");
    }

    public LoginResponse autenticarPorRfid(String codigoTarjeta) {
        return authUseCase.autenticarPorRfid(codigoTarjeta, "desktop-rfid");
    }

    public List<Usuario> listarUsuariosConHuella() {
        return authUseCase.listarUsuariosConHuella();
    }

    public List<Usuario> listarUsuariosConRostro() {
        return authUseCase.listarUsuariosConRostro();
    }

    public List<Usuario> listarUsuariosConTarjetaRfid() {
        return authUseCase.listarUsuariosConTarjetaRfid();
    }
}
