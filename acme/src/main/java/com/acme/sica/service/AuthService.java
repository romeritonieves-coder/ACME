package com.acme.sica.service;

import com.acme.sica.config.DatabaseConnectionManager;
import com.acme.sica.dto.LoginRequest;
import com.acme.sica.dto.LoginResponse;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.PermisoRepository;
import com.acme.sica.repository.UsuarioRepository;
import com.acme.sica.security.SessionManager;
import org.mindrot.jbcrypt.BCrypt;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class AuthService {
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final UsuarioRepository usuarioRepository;
    private final PermisoRepository permisoRepository;
    private final AuditoriaService auditoriaService;
    private final SessionManager sessionManager;
    private final DatabaseConnectionManager database;

    public AuthService() {
        this(new UsuarioRepository(), new PermisoRepository(), new AuditoriaService(),
                SessionManager.getInstance(), DatabaseConnectionManager.getInstance());
    }

    public AuthService(UsuarioRepository usuarioRepository, PermisoRepository permisoRepository,
                       AuditoriaService auditoriaService, SessionManager sessionManager,
                       DatabaseConnectionManager database) {
        this.usuarioRepository = usuarioRepository;
        this.permisoRepository = permisoRepository;
        this.auditoriaService = auditoriaService;
        this.sessionManager = sessionManager;
        this.database = database;
    }

    public LoginResponse autenticar(LoginRequest request, String ipOrigen) {
        if (request == null || request.getEmail() == null || request.getEmail().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            sessionManager.endSession();
            auditoriaService.registrarEvento(null, "LOGIN_FALLIDO", "usuarios", null, ipOrigen,
                    Map.of("motivo", "Email o contraseña vacíos"));
            return failed("Email y contraseña son obligatorios.").response();
        }
        sessionManager.endSession();
        AuthResult result = database.inTransaction(() -> authenticatePassword(request, ipOrigen));
        if (result.usuario() != null && result.autenticado()) {
            sessionManager.startSession(result.usuario(), result.permisos());
        }
        return result.response();
    }

    public LoginResponse autenticarPorHuella(String identificador, String ipOrigen) {
        if (identificador == null || identificador.isBlank()) {
            return failed("Seleccione o ingrese el usuario/token de huella digital.").response();
        }
        sessionManager.endSession();
        AuthResult result = database.inTransaction(() -> {
            Usuario user = usuarioRepository.findByEmailOrHuellaToken(identificador.trim()).orElse(null);
            if (user == null) {
                auditoriaService.registrarEvento(null, "LOGIN_HUELLA_FALLIDO", "usuarios", null, ipOrigen,
                        Map.of("identificador", identificador.trim(), "motivo", "Usuario o token de huella no encontrado"));
                return failed("No se encontró un usuario registrado para esa huella digital.");
            }
            AuthResult accountProblem = validateActiveAndUnlocked(user, ipOrigen);
            if (accountProblem != null) {
                return accountProblem;
            }
            if (!Boolean.TRUE.equals(user.getHuellaHabilitada())) {
                auditoriaService.registrarEvento(user, "LOGIN_HUELLA_FALLIDO", "usuarios", user.getId(), ipOrigen,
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

    public LoginResponse autenticarPorRostro(String identificador, String ipOrigen) {
        if (identificador == null || identificador.isBlank()) {
            return failed("Seleccione o ingrese el usuario/token de reconocimiento facial.").response();
        }
        sessionManager.endSession();
        AuthResult result = database.inTransaction(() -> {
            Usuario user = usuarioRepository.findByEmailOrRostroToken(identificador.trim()).orElse(null);
            if (user == null) {
                auditoriaService.registrarEvento(null, "LOGIN_FACIAL_FALLIDO", "usuarios", null, ipOrigen,
                        Map.of("identificador", identificador.trim(), "motivo", "Usuario o token facial no encontrado"));
                return failed("No se encontró un usuario registrado para el reconocimiento facial.");
            }
            AuthResult accountProblem = validateActiveAndUnlocked(user, ipOrigen);
            if (accountProblem != null) {
                return accountProblem;
            }
            if (!Boolean.TRUE.equals(user.getRostroHabilitado())) {
                auditoriaService.registrarEvento(user, "LOGIN_FACIAL_FALLIDO", "usuarios", user.getId(), ipOrigen,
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

    public LoginResponse autenticarPorRfid(String codigoTarjeta, String ipOrigen) {
        if (codigoTarjeta == null || codigoTarjeta.isBlank()) {
            return failed("Acerque o ingrese un código de tarjeta RFID válido.").response();
        }
        sessionManager.endSession();
        AuthResult result = database.inTransaction(() -> {
            String card = codigoTarjeta.trim();
            Usuario user = usuarioRepository.findByCodigoTarjetaRfid(card).orElse(null);
            if (user == null) {
                auditoriaService.registrarEvento(null, "LOGIN_RFID_FALLIDO", "usuarios", null, ipOrigen,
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

    public List<Usuario> listarUsuariosConHuella() {
        return usuarioRepository.findByHuellaHabilitadaTrue();
    }

    public List<Usuario> listarUsuariosConRostro() {
        return usuarioRepository.findByRostroHabilitadoTrue();
    }

    public List<Usuario> listarUsuariosConTarjetaRfid() {
        return usuarioRepository.findWithTarjetaRfid();
    }

    private AuthResult authenticatePassword(LoginRequest request, String ipOrigen) {
        Usuario user = usuarioRepository.findByEmail(request.getEmail().trim()).orElse(null);
        if (user == null) {
            auditoriaService.registrarEvento(null, "LOGIN_FALLIDO", "usuarios", null, ipOrigen,
                    Map.of("emailIntentado", request.getEmail(), "motivo", "Usuario inexistente"));
            return failed("Credenciales inválidas. Verifique su correo o contraseña.");
        }

        AuthResult accountProblem = validateActiveAndUnlocked(user, ipOrigen);
        if (accountProblem != null) {
            return accountProblem;
        }

        if (!BCrypt.checkpw(request.getPassword(), user.getPassword())) {
            user.setIntentosFallidos(user.getIntentosFallidos() + 1);
            usuarioRepository.save(user);
            auditoriaService.registrarEvento(user, "LOGIN_FALLIDO", "usuarios", user.getId(), ipOrigen,
                    Map.of("intentos", user.getIntentosFallidos(), "motivo", "Contraseña incorrecta"));
            return failed("Credenciales inválidas. Verifique su correo o contraseña.");
        }

        return completeSuccess(user, "LOGIN_EXITOSO", ipOrigen,
                Map.of("rol", user.getRol().getNombreRol()),
                "Autenticación exitosa en SICA.");
    }

    private AuthResult validateActiveAndUnlocked(Usuario user, String ipOrigen) {
        int failedCount = user.getIntentosFallidos() == null ? 0 : user.getIntentosFallidos();
        if (!Boolean.TRUE.equals(user.getEstaActivo()) || failedCount >= MAX_FAILED_ATTEMPTS) {
            auditoriaService.registrarEvento(user, "LOGIN_BLOQUEADO", "usuarios", user.getId(), ipOrigen,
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
        usuarioRepository.save(user);
        Set<String> permissions = permisoRepository.findPermisosByRolId(user.getRol().getId()).stream()
                .map(com.acme.sica.model.Permiso::getNombrePermiso)
                .collect(Collectors.toUnmodifiableSet());
        auditoriaService.registrarEvento(user, auditAction, "usuarios", user.getId(), ipOrigen, auditDetails);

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
