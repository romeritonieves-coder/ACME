package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.dto.LoginRequest;
import com.acme.sica.dto.LoginResponse;
import com.acme.sica.model.Usuario;

import java.util.List;

public final class LoginController {
    private final SicaApplicationContext context;

    public LoginController(SicaApplicationContext context) {
        this.context = context;
    }

    public LoginResponse autenticar(String email, char[] password) {
        return context.authService().autenticar(
                LoginRequest.builder().email(email).password(new String(password)).build(), "desktop");
    }

    public LoginResponse autenticarPorHuella(String identificador) {
        return context.authService().autenticarPorHuella(identificador, "desktop-biometric");
    }

    public LoginResponse autenticarPorRostro(String identificador) {
        return context.authService().autenticarPorRostro(identificador, "desktop-facial");
    }

    public LoginResponse autenticarPorRfid(String codigoTarjeta) {
        return context.authService().autenticarPorRfid(codigoTarjeta, "desktop-rfid");
    }

    public List<Usuario> listarUsuariosConHuella() {
        return context.authService().listarUsuariosConHuella();
    }

    public List<Usuario> listarUsuariosConRostro() {
        return context.authService().listarUsuariosConRostro();
    }

    public List<Usuario> listarUsuariosConTarjetaRfid() {
        return context.authService().listarUsuariosConTarjetaRfid();
    }
}
