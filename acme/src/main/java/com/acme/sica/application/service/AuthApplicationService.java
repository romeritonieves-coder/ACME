package com.acme.sica.application.service;

import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.port.in.AuditoriaUseCase;
import com.acme.sica.domain.port.in.AuthUseCase;
import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.domain.port.out.TransactionPort;
import com.acme.sica.domain.port.out.UsuarioRepositoryPort;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.LoginRequest;
import com.acme.sica.dto.LoginResponse;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.SessionManager;
import org.mindrot.jbcrypt.BCrypt;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Servicio de aplicación hexagonal para autenticación tradicional, biométrica y RFID.
 * Depende únicamente de puertos de salida (sin acoplamiento a JDBC).
 */
public final class AuthApplicationService implements AuthUseCase {
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final UsuarioRepositoryPort usuarioPort;
    private final CatalogoRepositoryPort catalogoPort;
    private final AuditoriaUseCase auditoriaUseCase;
    private final SessionManager sessionManager;
    private final TransactionPort transactionPort;

    public AuthApplicationService(UsuarioRepositoryPort usuarioPort,
                                  CatalogoRepositoryPort catalogoPort,
                                  AuditoriaUseCase auditoriaUseCase,
                                  SessionManager sessionManager,
                                  TransactionPort transactionPort) {
        this.usuarioPort = usuarioPort;
        this.catalogoPort = catalogoPort;
        this.auditoriaUseCase = auditoriaUseCase;
        this.sessionManager = sessionManager;
        this.transactionPort = transactionPort;
    }

    @Override
    public LoginResponse autenticar(LoginRequest request, String ipOrigen) {
        if (request == null || request.getEmail() == null || request.getEmail().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            sessionManager.endSession();
            auditoriaUseCase.registrarEvento(null, "LOGIN_FALLIDO", "usuarios", null, ipOrigen,
                    Map.of("motivo", "Email o contraseña vacíos"));
            return failed("Email y contraseña son obligatorios.").response();
        }
        final String cleanEmail;
        try {
            cleanEmail = InputValidator.validateEmail(request.getEmail(), "email");
        } catch (ValidationException invalidEmail) {
            sessionManager.endSession();
            return failed(invalidEmail.getMessage()).response();
        }

        sessionManager.endSession();
        AuthResult result = transactionPort.inTransaction(
                () -> authenticatePassword(cleanEmail, request.getPassword(), ipOrigen));
        if (result.usuario() != null && result.autenticado()) {
            sessionManager.startSession(result.usuario(), result.permisos());
        }
        return result.response();
    }

    @Override
    public LoginResponse autenticarPorHuella(String identificador, String ipOrigen) {
        if (identificador == null || identificador.isBlank()) {
            return failed("Seleccione o ingrese el usuario/token de huella digital.").response();
        }
        sessionManager.endSession();
        AuthResult result = transactionPort.inTransaction(() -> {
            Usuario user = usuarioPort.findByEmailOrHuellaToken(identificador.trim()).orElse(null);
            if (user == null) {
                auditoriaUseCase.registrarEvento(null, "LOGIN_HUELLA_FALLIDO", "usuarios", null, ipOrigen,
                        Map.of("identificador", identificador.trim(), "motivo", "Usuario o token de huella no encontrado"));
                return failed("No se encontró un usuario registrado para esa huella digital.");
            }
            AuthResult accountProblem = validateActiveAndUnlocked(user, ipOrigen);
            if (accountProblem != null) {
                return accountProblem;
            }
            if (!Boolean.TRUE.equals(user.getHuellaHabilitada())) {
                auditoriaUseCase.registrarEvento(user, "LOGIN_HUELLA_FALLIDO", "usuarios", user.getId(), ipOrigen,
                        Map.of("motivo", "Huella digital no habilitada para el usuario"));
                return failed("El usuario no tiene huella digital enrolada (huella_habilitada = 0).");
            }
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("metodo", "HUELLA_DIGITAL");
            details.put("rol", user.getRol().getNombreRol());
            if (user.getHuellaToken() != null) {
                details.put("huellaToken", user.getHuellaToken());
            }
            return completeSuccess(user, "LOGIN_HUELLA", ipOrigen, details,
                    "Autenticación biométrica por huella exitosa.");
        });
        if (result.usuario() != null && result.autenticado()) {
            sessionManager.startSession(result.usuario(), result.permisos());
        }
        return result.response();
    }

    @Override
    public LoginResponse autenticarPorRostro(String identificador, String ipOrigen) {
        if (identificador == null || identificador.isBlank()) {
            return failed("Seleccione o ingrese el usuario/token de reconocimiento facial.").response();
        }
        sessionManager.endSession();
        AuthResult result = transactionPort.inTransaction(() -> {
            Usuario user = usuarioPort.findByEmailOrRostroToken(identificador.trim()).orElse(null);
            if (user == null) {
                auditoriaUseCase.registrarEvento(null, "LOGIN_FACIAL_FALLIDO", "usuarios", null, ipOrigen,
                        Map.of("identificador", identificador.trim(), "motivo", "Usuario o token facial no encontrado"));
                return failed("No se encontró un usuario registrado para el reconocimiento facial.");
            }
            AuthResult accountProblem = validateActiveAndUnlocked(user, ipOrigen);
            if (accountProblem != null) {
                return accountProblem;
            }
            if (!Boolean.TRUE.equals(user.getRostroHabilitado())) {
                auditoriaUseCase.registrarEvento(user, "LOGIN_FACIAL_FALLIDO", "usuarios", user.getId(), ipOrigen,
                        Map.of("motivo", "Reconocimiento facial no habilitado para el usuario"));
                return failed("El usuario no tiene reconocimiento facial habilitado (rostro_habilitado = 0).");
            }
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("metodo", "RECONOCIMIENTO_FACIAL");
            details.put("rol", user.getRol().getNombreRol());
            if (user.getRostroToken() != null) {
                details.put("rostroToken", user.getRostroToken());
            }
            return completeSuccess(user, "LOGIN_FACIAL", ipOrigen, details,
                    "Autenticación por reconocimiento facial exitosa.");
        });
        if (result.usuario() != null && result.autenticado()) {
            sessionManager.startSession(result.usuario(), result.permisos());
        }
        return result.response();
    }

    @Override
    public LoginResponse autenticarPorRfid(String codigoTarjeta, String ipOrigen) {
        final String card;
        try {
            card = InputValidator.validateOptionalRfid(codigoTarjeta, "rfid");
        } catch (ValidationException invalidCard) {
            return failed(invalidCard.getMessage()).response();
        }
        if (card == null) {
            return failed("Acerque o ingrese un código de tarjeta RFID válido.").response();
        }
        sessionManager.endSession();
        AuthResult result = transactionPort.inTransaction(() -> {
            Usuario user = usuarioPort.findByCodigoTarjetaRfid(card).orElse(null);
            if (user == null) {
                auditoriaUseCase.registrarEvento(null, "LOGIN_RFID_FALLIDO", "usuarios", null, ipOrigen,
                        Map.of("tarjeta", card, "motivo", "Tarjeta RFID no asociada a ningún usuario"));
                return failed("Tarjeta RFID no reconocida: " + card);
            }
            AuthResult accountProblem = validateActiveAndUnlocked(user, ipOrigen);
            if (accountProblem != null) {
                return accountProblem;
            }
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("metodo", "TARJETA_RFID");
            details.put("tarjeta", card);
            details.put("rol", user.getRol().getNombreRol());
            return completeSuccess(user, "LOGIN_RFID", ipOrigen, details,
                    "Acceso por tarjeta RFID concedido.");
        });
        if (result.usuario() != null && result.autenticado()) {
            sessionManager.startSession(result.usuario(), result.permisos());
        }
        return result.response();
    }

    @Override
    public List<Usuario> listarUsuariosConHuella() {
        return usuarioPort.findByHuellaHabilitadaTrue();
    }

    @Override
    public List<Usuario> listarUsuariosConRostro() {
        return usuarioPort.findByRostroHabilitadoTrue();
    }

    @Override
    public List<Usuario> listarUsuariosConTarjetaRfid() {
        return usuarioPort.findWithTarjetaRfid();
    }

    private AuthResult authenticatePassword(String email, String password, String ipOrigen) {
        Usuario user = usuarioPort.findByEmail(email).orElse(null);
        if (user == null) {
            auditoriaUseCase.registrarEvento(null, "LOGIN_FALLIDO", "usuarios", null, ipOrigen,
                    Map.of("emailIntentado", email, "motivo", "Usuario inexistente"));
            return failed("Credenciales inválidas. Verifique su correo o contraseña.");
        }

        AuthResult accountProblem = validateActiveAndUnlocked(user, ipOrigen);
        if (accountProblem != null) {
            return accountProblem;
        }

        if (!BCrypt.checkpw(password, user.getPassword())) {
            int fails = (user.getIntentosFallidos() == null ? 0 : user.getIntentosFallidos()) + 1;
            user.setIntentosFallidos(fails);
            usuarioPort.save(user);
            auditoriaUseCase.registrarEvento(user, "LOGIN_FALLIDO", "usuarios", user.getId(), ipOrigen,
                    Map.of("intentos", fails, "motivo", "Contraseña incorrecta"));
            return failed("Credenciales inválidas. Verifique su correo o contraseña.");
        }

        return completeSuccess(user, "LOGIN_EXITOSO", ipOrigen,
                Map.of("rol", user.getRol().getNombreRol()),
                "Autenticación exitosa en SICA.");
    }

    private AuthResult validateActiveAndUnlocked(Usuario user, String ipOrigen) {
        int failedCount = user.getIntentosFallidos() == null ? 0 : user.getIntentosFallidos();
        if (!Boolean.TRUE.equals(user.getEstaActivo()) || failedCount >= MAX_FAILED_ATTEMPTS) {
            auditoriaUseCase.registrarEvento(user, "LOGIN_BLOQUEADO", "usuarios", user.getId(), ipOrigen,
                    Map.of("motivo", Boolean.TRUE.equals(user.getEstaActivo())
                            ? "Límite de intentos fallidos alcanzado" : "Cuenta inactiva"));
            return failed("La cuenta está inactiva o bloqueada. Contacte al administrador o RRHH.");
        }
        return null;
    }

    private AuthResult completeSuccess(Usuario user, String auditAction, String ipOrigen,
                                       Map<String, Object> auditDetails, String welcomeMessage) {
        user.setIntentosFallidos(0);
        user.setUltimoAcceso(LocalDateTime.now());
        usuarioPort.save(user);
        Set<String> permissions = catalogoPort.findPermisosByRolId(user.getRol().getId()).stream()
                .map(Permiso::getNombrePermiso)
                .collect(Collectors.toUnmodifiableSet());
        auditoriaUseCase.registrarEvento(user, auditAction, "usuarios", user.getId(), ipOrigen, auditDetails);

        LoginResponse response = LoginResponse.builder()
                .autenticado(true)
                .mensaje(welcomeMessage)
                .usuarioId(user.getId())
                .nombre(user.getNombre())
                .email(user.getEmail())
                .rol(user.getRol().getNombreRol())
                .empresaId(user.getEmpresa() == null ? null : user.getEmpresa().getId())
                .empresaNombre(user.getEmpresa() == null ? "SICA Global" : user.getEmpresa().getNombre())
                .permisos(permissions.stream().sorted().toList())
                .build();
        return new AuthResult(user, permissions, response, true);
    }

    private static AuthResult failed(String message) {
        return new AuthResult(null, Set.of(), LoginResponse.builder()
                .autenticado(false).mensaje(message).permisos(List.of()).build(), false);
    }

    private record AuthResult(Usuario usuario, Set<String> permisos, LoginResponse response, boolean autenticado) {
    }
}
