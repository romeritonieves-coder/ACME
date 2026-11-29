package com.acme.sica;

import com.acme.sica.config.DatabaseConnectionManager;
import com.acme.sica.controller.MainController;
import com.acme.sica.dto.LoginResponse;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.repository.EmpresaRepository;
import com.acme.sica.repository.PermisoRepository;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.repository.UsuarioRepository;
import com.acme.sica.security.SessionManager;
import com.acme.sica.service.AuditedOperationProxy;
import com.acme.sica.service.AuditoriaService;
import com.acme.sica.service.AuthService;
import com.acme.sica.service.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;

import org.mockito.ArgumentMatchers;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BiometricAndRrhhTests {
    private final SessionManager sessions = SessionManager.getInstance();

    @AfterEach
    void tearDown() {
        sessions.endSession();
    }

    @Test
    void biometricAndRfidLoginValidateFlagsAndAuditEvents() throws Exception {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        PermisoRepository permisos = mock(PermisoRepository.class);
        AuditoriaService auditoria = mock(AuditoriaService.class);
        DatabaseConnectionManager database = mock(DatabaseConnectionManager.class);
        when(database.inTransaction(any())).thenAnswer(inv -> ((Callable<?>) inv.getArgument(0)).call());

        Rol rrhhRol = Rol.builder().id(5).nombreRol("Recursos Humanos").build();
        Usuario rrhhUser = Usuario.builder()
                .id(5)
                .nombre("Valentina Ríos")
                .email("rrhh@acme.com")
                .rol(rrhhRol)
                .codigoTarjetaRfid("ACME-CARD-005")
                .huellaHabilitada(true)
                .huellaToken("FGP-ACME-005")
                .rostroHabilitado(false)
                .estaActivo(true)
                .intentosFallidos(0)
                .build();

        when(usuarios.findByEmailOrHuellaToken("rrhh@acme.com")).thenReturn(Optional.of(rrhhUser));
        when(usuarios.findByEmailOrRostroToken("rrhh@acme.com")).thenReturn(Optional.of(rrhhUser));
        when(usuarios.findByCodigoTarjetaRfid("ACME-CARD-005")).thenReturn(Optional.of(rrhhUser));
        when(usuarios.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(permisos.findPermisosByRolId(5)).thenReturn(List.of(
                Permiso.builder().id(1).nombrePermiso("USUARIOS_VER").build(),
                Permiso.builder().id(2).nombrePermiso("USUARIOS_CREAR").build()
        ));

        AuthService authService = new AuthService(usuarios, permisos, auditoria, sessions, database);

        // 1. Login por huella habilitada -> éxito y auditoría LOGIN_HUELLA
        LoginResponse fpResp = authService.autenticarPorHuella("rrhh@acme.com", "desktop-biometric");
        assertTrue(fpResp.isAutenticado());
        verify(auditoria).registrarEvento(eq(rrhhUser), eq("LOGIN_HUELLA"), eq("usuarios"), eq(5),
                eq("desktop-biometric"), anyMap());

        // 2. Login facial deshabilitado (rostro_habilitado = 0) -> rechazado
        LoginResponse faceResp = authService.autenticarPorRostro("rrhh@acme.com", "desktop-facial");
        assertFalse(faceResp.isAutenticado());
        verify(auditoria).registrarEvento(eq(rrhhUser), eq("LOGIN_FACIAL_FALLIDO"), eq("usuarios"), eq(5),
                eq("desktop-facial"), anyMap());

        // 3. Login por tarjeta RFID -> éxito y auditoría LOGIN_RFID
        LoginResponse rfidResp = authService.autenticarPorRfid("ACME-CARD-005", "desktop-rfid");
        assertTrue(rfidResp.isAutenticado());
        verify(auditoria).registrarEvento(eq(rrhhUser), eq("LOGIN_RFID"), eq("usuarios"), eq(5),
                eq("desktop-rfid"), anyMap());
    }

    @Test
    void rrhhRoleSeesOnlyDashboardUsuariosPersonasAndEmpresas() {
        Usuario rrhh = Usuario.builder()
                .id(5)
                .nombre("Valentina Ríos")
                .rol(Rol.builder().id(5).nombreRol("Recursos Humanos").build())
                .build();
        sessions.startSession(rrhh, Set.of("USUARIOS_VER", "USUARIOS_CREAR", "USUARIOS_EDITAR", "USUARIOS_ELIMINAR"));

        List<String> rrhhModules = new MainController().visibleModules().stream()
                .map(MainController.Module::id)
                .toList();
        assertEquals(List.of("inicio", "usuarios", "personas", "empresas"), rrhhModules);

        // Supervisor tiene USUARIOS_VER pero NO debe ver el módulo exclusivo 'usuarios'
        Usuario supervisor = Usuario.builder()
                .id(2)
                .nombre("Supervisor")
                .rol(Rol.builder().id(2).nombreRol("Supervisor de Seguridad").build())
                .build();
        sessions.startSession(supervisor, Set.of("USUARIOS_VER", "INCIDENTES_VER"));
        List<String> supModules = new MainController().visibleModules().stream()
                .map(MainController.Module::id)
                .toList();
        assertFalse(supModules.contains("usuarios"));
    }

    @Test
    void crearUsuarioHashes60CharBcryptAndStoresBiometrics() throws Exception {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        RolRepository roles = mock(RolRepository.class);
        EmpresaRepository empresas = mock(EmpresaRepository.class);
        AuditedOperationProxy proxy = mock(AuditedOperationProxy.class);

        when(proxy.execute(anyString(), anyString(), anyString(), any(),
                ArgumentMatchers.<Callable<Usuario>>any()))
                .thenAnswer(inv -> ((Callable<?>) inv.getArgument(4)).call());
        Rol rrhhRol = Rol.builder().id(5).nombreRol("Recursos Humanos").build();
        when(roles.findById(5)).thenReturn(Optional.of(rrhhRol));
        when(usuarios.findByEmail("nuevo@acme.com")).thenReturn(Optional.empty());
        when(usuarios.findByCodigoTarjetaRfid("ACME-CARD-777")).thenReturn(Optional.empty());
        when(usuarios.save(any())).thenAnswer(inv -> inv.getArgument(0));

        UsuarioService service = new UsuarioService(usuarios, roles, empresas, proxy);
        Usuario candidate = Usuario.builder()
                .nombre("Nuevo Analista RRHH")
                .email("nuevo@acme.com")
                .rol(rrhhRol)
                .codigoTarjetaRfid("ACME-CARD-777")
                .huellaHabilitada(true)
                .huellaToken("FGP-ACME-777")
                .build();

        Usuario saved = service.crear(candidate, "ClaveSegura123*");
        assertNotNull(saved.getPassword());
        assertEquals(60, saved.getPassword().length());
        assertTrue(BCrypt.checkpw("ClaveSegura123*", saved.getPassword()));
        assertEquals("ACME-CARD-777", saved.getCodigoTarjetaRfid());
        assertTrue(saved.getHuellaHabilitada());
    }
}
