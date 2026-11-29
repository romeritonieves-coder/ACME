package com.acme.sica;

import com.acme.sica.application.service.DashboardApplicationService;
import com.acme.sica.application.service.EmpresaApplicationService;
import com.acme.sica.application.service.IncidenteApplicationService;
import com.acme.sica.application.service.PersonaApplicationService;
import com.acme.sica.application.service.PortAuditedOperationExecutor;
import com.acme.sica.application.service.UsuarioApplicationService;
import com.acme.sica.application.service.VisitaApplicationService;
import com.acme.sica.domain.exception.DomainException;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.model.CapacidadComplejo;
import com.acme.sica.domain.model.DocumentoIdentidad;
import com.acme.sica.domain.port.in.AuditoriaUseCase;
import com.acme.sica.domain.port.out.AccessEventPublisherPort;
import com.acme.sica.domain.port.out.BitacoraAuditoriaRepositoryPort;
import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.domain.port.out.DashboardRepositoryPort;
import com.acme.sica.domain.port.out.EmpresaRepositoryPort;
import com.acme.sica.domain.port.out.IncidenteRepositoryPort;
import com.acme.sica.domain.port.out.NotificacionRepositoryPort;
import com.acme.sica.domain.port.out.PersonaRepositoryPort;
import com.acme.sica.domain.port.out.TransactionPort;
import com.acme.sica.domain.port.out.UsuarioRepositoryPort;
import com.acme.sica.domain.port.out.VisitaRepositoryPort;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.AccesoRequestDto;
import com.acme.sica.dto.AccesoResponseDto;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.dto.IncidenteDto;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.dto.TipoFlujoAcceso;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Incidente;
import com.acme.sica.model.Persona;
import com.acme.sica.model.PersonaEstadoAcceso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.acme.sica.model.VisitaEstado;
import com.acme.sica.security.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HexagonalValidationAndUseCaseTests {

    private final SessionManager sessions = SessionManager.getInstance();
    private Usuario adminActor;
    private TransactionPort passthroughTx;
    private AuditoriaUseCase auditoriaMock;
    private PortAuditedOperationExecutor executor;

    @BeforeEach
    void setUp() {
        adminActor = Usuario.builder()
                .id(1)
                .nombre("Admin Hexagonal")
                .email("admin@acme.com")
                .rol(Rol.builder().id(1).nombreRol("Superusuario").build())
                .estaActivo(true)
                .build();
        sessions.startSession(adminActor, Set.of(
                "USUARIOS_VER", "USUARIOS_CREAR", "USUARIOS_EDITAR", "USUARIOS_ELIMINAR",
                "ACCESO_CHECKIN", "ACCESO_CHECKOUT", "ACCESO_SOLICITAR",
                "ACCESO_PASE_TEMPORAL", "ACCESO_REGULARIZAR", "ACCESO_APROBAR",
                "INCIDENTES_VER", "INCIDENTES_REGISTRAR", "INCIDENTES_GESTIONAR",
                "EVACUACION_VER", "AUDITORIA_VER"
        ));

        passthroughTx = new TransactionPort() {
            @Override
            public <T> T inTransaction(Callable<T> operation) {
                try {
                    return operation.call();
                } catch (RuntimeException ex) {
                    throw ex;
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }

            @Override
            public void afterCommit(Runnable action) {
                action.run();
            }

            @Override
            public boolean isConnectionHealthy() {
                return true;
            }
        };
        auditoriaMock = mock(AuditoriaUseCase.class);
        executor = new PortAuditedOperationExecutor(passthroughTx, auditoriaMock, sessions);
    }

    @AfterEach
    void tearDown() {
        sessions.endSession();
    }

    @Test
    void inputValidatorAceptaEntradasValidasYObjetosDeValor() {
        assertEquals(42, InputValidator.parseRequiredPositiveId(" 42 ", "id", "ID de visita"));
        assertNull(InputValidator.parseOptionalPositiveId("   ", "empresaId", "ID de empresa"));
        assertEquals("1020304050", InputValidator.validateDocumentoIdentidad("1020304050", "documento"));
        assertEquals("+57 300 1234567", InputValidator.validateTelefono("+57 300 1234567", "telefono", true));
        assertEquals("900123456-1", InputValidator.validateNit("900123456-1", "nit"));
        assertEquals("NIT-900123456-1", InputValidator.validateNit("nit-900123456-1", "nit"));
        assertEquals(120, InputValidator.parseAforo("120", "aforo"));
        assertEquals(LocalDate.of(2026, 11, 29),
                InputValidator.parseOptionalIsoDate("2026-11-29", "fecha", "Fecha"));

        DocumentoIdentidad docVo = DocumentoIdentidad.of("1098765432");
        assertEquals("1098765432", docVo.valor());

        CapacidadComplejo capVo = CapacidadComplejo.of(250);
        assertEquals(250L, capVo.comoLong());
    }

    @Test
    void inputValidatorRechazaLetrasNegativosCerosYLongitudesFueraDeRangoSinExcepcionesNativas() {
        // Letras y símbolos en campos numéricos
        ValidationException lettersId = assertThrows(ValidationException.class,
                () -> InputValidator.parseRequiredPositiveId("12abc", "visitaId", "ID de visita"));
        assertEquals("visitaId", lettersId.getField());
        assertTrue(lettersId.getMessage().contains("solo admite números válidos"));

        ValidationException lettersDoc = assertThrows(ValidationException.class,
                () -> InputValidator.validateDocumentoIdentidad("1020AB30", "documento"));
        assertEquals("documento", lettersDoc.getField());

        ValidationException lettersPhone = assertThrows(ValidationException.class,
                () -> InputValidator.validateTelefono("300-ABC-999", "telefono", true));
        assertEquals("telefono", lettersPhone.getField());

        ValidationException lettersNit = assertThrows(ValidationException.class,
                () -> InputValidator.validateNit("EMPRESA-XYZ", "nit"));
        assertEquals("nit", lettersNit.getField());

        // Números negativos
        assertThrows(ValidationException.class,
                () -> InputValidator.parseRequiredPositiveId("-15", "id", "ID"));
        assertThrows(ValidationException.class,
                () -> InputValidator.validatePositiveId(-1, "id", "ID", true));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateDocumentoIdentidad("-10203040", "documento"));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateTelefono("-3001234567", "telefono", true));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateNit("-900123456", "nit"));
        assertThrows(ValidationException.class,
                () -> CapacidadComplejo.of(-50));

        // Ceros inválidos
        assertThrows(ValidationException.class,
                () -> InputValidator.parseRequiredPositiveId("0", "id", "ID"));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateDocumentoIdentidad("00000000", "documento"));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateTelefono("00000000", "telefono", true));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateNit("00000000", "nit"));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateAforo(0, "aforo"));

        // Longitudes y rangos fuera de límite
        assertThrows(ValidationException.class,
                () -> InputValidator.validateDocumentoIdentidad("12345", "documento")); // < 6
        assertThrows(ValidationException.class,
                () -> InputValidator.validateDocumentoIdentidad("1234567890123456", "documento")); // > 15
        assertThrows(ValidationException.class,
                () -> InputValidator.validateTelefono("12345", "telefono", true)); // < 7
        assertThrows(ValidationException.class,
                () -> InputValidator.validateAforo(5001, "aforo")); // > 5000
        assertThrows(ValidationException.class,
                () -> InputValidator.parseRequiredPositiveId("9999999999999999999999", "id", "ID"));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateNombre("99887766", "nombre", "Nombre", 3, 100));

        // Fechas incoherentes
        assertThrows(ValidationException.class,
                () -> InputValidator.parseOptionalIsoDate("2026-02-30", "fecha", "Fecha"));
        assertThrows(ValidationException.class,
                () -> InputValidator.validateCoherentTimestamps(
                        LocalDateTime.of(2026, 11, 29, 14, 0),
                        LocalDateTime.of(2026, 11, 29, 13, 0),
                        "fechaSalida"));
    }

    @Test
    void personaApplicationServiceValidaDuplicadosIdsInexistentesYRegistraConPuertosMock() {
        PersonaRepositoryPort personaPort = mock(PersonaRepositoryPort.class);
        CatalogoRepositoryPort catalogoPort = mock(CatalogoRepositoryPort.class);
        EmpresaRepositoryPort empresaPort = mock(EmpresaRepositoryPort.class);

        PersonaApplicationService service = new PersonaApplicationService(
                personaPort, catalogoPort, empresaPort, executor, sessions);

        when(catalogoPort.findPersonaEstadoByNombre("Activo"))
                .thenReturn(Optional.of(PersonaEstadoAcceso.builder().id(1).nombreEstado("Activo").build()));
        when(empresaPort.findById(10))
                .thenReturn(Optional.of(Empresa.builder().id(10).nombre("ACME Labs").build()));
        when(personaPort.findByDocumentoIdentidad("1030507090")).thenReturn(Optional.empty());
        when(personaPort.save(any(Persona.class))).thenAnswer(inv -> {
            Persona p = inv.getArgument(0);
            p.setId(77);
            return p;
        });

        PersonaDto saved = service.registrarPersona(PersonaDto.builder()
                .nombre("Camila Rojas")
                .documentoIdentidad("1030507090")
                .tipoPersona("Trabajador")
                .empresaId(10)
                .telefono("3158899001")
                .urlFoto("/img/avatars/avatar-sistemas-f.png")
                .descripcion("Arquitecta de sistemas de control y seguridad electrónica en Torre Principal.")
                .build(), adminActor);

        assertEquals(77, saved.getId());
        assertEquals("ACME Labs", saved.getEmpresaNombre());
        assertEquals("/img/avatars/avatar-sistemas-f.png", saved.getUrlFoto());
        assertNotNull(saved.getDescripcion());
        assertTrue(saved.isActivo());

        assertThrows(ValidationException.class,
                () -> InputValidator.validateOptionalFotoRef("javascript:alert(1)", "urlFoto"));
        assertEquals("/img/avatars/avatar-ejecutivo.png",
                InputValidator.validateOptionalFotoRef("/img/avatars/avatar-ejecutivo.png", "urlFoto"));

        // Empresa inexistente -> ValidationException controlada en campo empresaId
        when(empresaPort.findById(999)).thenReturn(Optional.empty());
        ValidationException missingCompany = assertThrows(ValidationException.class,
                () -> service.registrarPersona(PersonaDto.builder()
                        .nombre("Pedro Gómez")
                        .documentoIdentidad("1040608090")
                        .empresaId(999)
                        .build(), adminActor));
        assertEquals("empresaId", missingCompany.getField());

        // Persona inexistente al eliminar -> ValidationException controlada
        when(personaPort.findById(888)).thenReturn(Optional.empty());
        ValidationException missingPerson = assertThrows(ValidationException.class,
                () -> service.eliminarPersona(888, adminActor));
        assertEquals("id", missingPerson.getField());
    }

    @Test
    void empresaApplicationServiceRechazaNitDuplicadoEIdInexistente() {
        EmpresaRepositoryPort empresaPort = mock(EmpresaRepositoryPort.class);
        EmpresaApplicationService service = new EmpresaApplicationService(empresaPort, executor);

        when(empresaPort.findByNombre("ACME Cyber")).thenReturn(Optional.empty());
        when(empresaPort.findByNit("901555666-2"))
                .thenReturn(Optional.of(Empresa.builder().id(3).nombre("Otra").nit("901555666-2").build()));

        ValidationException duplicateNit = assertThrows(ValidationException.class,
                () -> service.crear(Empresa.builder()
                        .nombre("ACME Cyber")
                        .nit("901555666-2")
                        .telefono("6017788990")
                        .build()));
        assertEquals("nit", duplicateNit.getField());

        when(empresaPort.findById(404)).thenReturn(Optional.empty());
        ValidationException missingId = assertThrows(ValidationException.class,
                () -> service.eliminar(404));
        assertEquals("id", missingId.getField());
    }

    @Test
    void incidenteApplicationServiceValidaVisitaInexistenteYPublicaAlerta() {
        IncidenteRepositoryPort incidentePort = mock(IncidenteRepositoryPort.class);
        VisitaRepositoryPort visitaPort = mock(VisitaRepositoryPort.class);
        CatalogoRepositoryPort catalogoPort = mock(CatalogoRepositoryPort.class);
        AccessEventPublisherPort eventPublisher = mock(AccessEventPublisherPort.class);

        IncidenteApplicationService service = new IncidenteApplicationService(
                incidentePort, visitaPort, catalogoPort, eventPublisher, executor);

        when(visitaPort.findById(9999)).thenReturn(Optional.empty());
        ValidationException missingVisit = assertThrows(ValidationException.class,
                () -> service.registrarIncidente(IncidenteDto.builder()
                        .visitaId(9999)
                        .severidad("Alta")
                        .descripcion("Intento de ingreso por puerta trasera")
                        .build(), adminActor));
        assertEquals("visitaId", missingVisit.getField());

        Visita validVisit = Visita.builder()
                .id(15)
                .persona(Persona.builder().id(4).nombre("Visitante Prueba").build())
                .build();
        when(visitaPort.findById(15)).thenReturn(Optional.of(validVisit));
        when(incidentePort.save(any(Incidente.class))).thenAnswer(inv -> {
            Incidente i = inv.getArgument(0);
            i.setId(501);
            return i;
        });

        IncidenteDto created = service.registrarIncidente(IncidenteDto.builder()
                .visitaId(15)
                .severidad("Critica")
                .descripcion("Activación de alarma perimetral norte")
                .build(), adminActor);

        assertEquals(501, created.getId());
        verify(eventPublisher).publicar(any());
    }

    @Test
    void visitaApplicationServiceEjecutaCheckInYRechazaDocumentoInexistente() {
        PersonaRepositoryPort personaPort = mock(PersonaRepositoryPort.class);
        VisitaRepositoryPort visitaPort = mock(VisitaRepositoryPort.class);
        UsuarioRepositoryPort usuarioPort = mock(UsuarioRepositoryPort.class);
        EmpresaRepositoryPort empresaPort = mock(EmpresaRepositoryPort.class);
        CatalogoRepositoryPort catalogoPort = mock(CatalogoRepositoryPort.class);
        AccessEventPublisherPort eventPublisher = mock(AccessEventPublisherPort.class);

        VisitaApplicationService service = new VisitaApplicationService(
                personaPort, visitaPort, usuarioPort, empresaPort,
                catalogoPort, eventPublisher, executor, sessions);

        when(personaPort.findByDocumentoIdentidad("99999999")).thenReturn(Optional.empty());
        ValidationException notFound = assertThrows(ValidationException.class,
                () -> service.procesarFlujoAcceso(AccesoRequestDto.builder()
                        .documentoIdentidad("99999999")
                        .tipoFlujo(TipoFlujoAcceso.TRABAJADOR_REGULAR)
                        .build(), adminActor));
        assertEquals("documento", notFound.getField());

        Persona worker = Persona.builder()
                .id(12)
                .nombre("Wile E. Coyote")
                .documentoIdentidad("10102020")
                .tipoPersona("Trabajador")
                .empresa(Empresa.builder().id(1).nombre("ACME Corp").build())
                .estadoAcceso(PersonaEstadoAcceso.builder().id(1).nombreEstado("Activo").build())
                .build();
        when(personaPort.findByDocumentoIdentidad("10102020")).thenReturn(Optional.of(worker));
        when(visitaPort.findVisitasActivasDentroPorPersona(12)).thenReturn(List.of());
        when(catalogoPort.findVisitaEstadoByNombre("Dentro"))
                .thenReturn(Optional.of(VisitaEstado.builder().id(3).nombreEstado("Dentro").build()));
        when(visitaPort.save(any(Visita.class))).thenAnswer(inv -> {
            Visita v = inv.getArgument(0);
            v.setId(300);
            return v;
        });

        AccesoResponseDto resp = service.procesarFlujoAcceso(AccesoRequestDto.builder()
                .documentoIdentidad("10102020")
                .tipoFlujo(TipoFlujoAcceso.TRABAJADOR_REGULAR)
                .vehiculoPlaca("acm-777")
                .build(), adminActor);

        assertTrue(resp.isExito());
        assertEquals(300, resp.getVisitaId());
        assertEquals("Dentro", resp.getEstadoVisita());
        assertTrue(resp.getCodigoPase().startsWith("TRB-"));
    }

    @Test
    void usuarioYDashboardApplicationServiceValidanReglasDeNegocio() {
        UsuarioRepositoryPort usuarioPort = mock(UsuarioRepositoryPort.class);
        CatalogoRepositoryPort catalogoPort = mock(CatalogoRepositoryPort.class);
        EmpresaRepositoryPort empresaPort = mock(EmpresaRepositoryPort.class);

        UsuarioApplicationService usuarioService = new UsuarioApplicationService(
                usuarioPort, catalogoPort, empresaPort, executor);

        Rol funcionarioRol = Rol.builder().id(4).nombreRol("Funcionario de Empresa").build();
        when(usuarioPort.findByEmail("func@acme.com")).thenReturn(Optional.empty());
        when(catalogoPort.findRolById(4)).thenReturn(Optional.of(funcionarioRol));

        ValidationException missingCompany = assertThrows(ValidationException.class,
                () -> usuarioService.crear(Usuario.builder()
                        .nombre("Laura Restrepo")
                        .email("func@acme.com")
                        .rol(funcionarioRol)
                        .build(), "ClaveSegura123"));
        assertEquals("empresa", missingCompany.getField());

        DashboardRepositoryPort dashboardPort = mock(DashboardRepositoryPort.class);
        NotificacionRepositoryPort notificacionPort = mock(NotificacionRepositoryPort.class);
        BitacoraAuditoriaRepositoryPort auditoriaPort = mock(BitacoraAuditoriaRepositoryPort.class);

        when(dashboardPort.countPeopleInside()).thenReturn(28L);
        when(dashboardPort.countPendingRequests(any(), any(), any(Boolean.class))).thenReturn(6L);
        when(dashboardPort.countOpenIncidents()).thenReturn(4L);
        when(dashboardPort.countVisitsToday(any(), any(), any(Boolean.class))).thenReturn(35L);
        when(dashboardPort.findRecentVisits(any(), any(), any(Boolean.class))).thenReturn(List.of());
        when(dashboardPort.findAccessFlowByPoint(any(), any(), any(Boolean.class))).thenReturn(List.of());
        when(dashboardPort.findVisitsDistribution(any(), any(), any(Boolean.class))).thenReturn(List.of());
        when(dashboardPort.findHourlyAccessTrend(any(), any(), any(Boolean.class))).thenReturn(List.of());
        when(auditoriaPort.findTop10ByOrderByFechaHoraDesc()).thenReturn(List.of());

        DashboardApplicationService dashboardService = new DashboardApplicationService(
                dashboardPort, notificacionPort, auditoriaPort, passthroughTx, sessions, CapacidadComplejo.of(120));
        DashboardSnapshot snapshot = dashboardService.load();
        assertEquals(28L, snapshot.peopleInside());
        assertEquals(120L, snapshot.complexCapacity());

        TransactionPort unhealthyTx = mock(TransactionPort.class);
        when(unhealthyTx.isConnectionHealthy()).thenReturn(false);
        DashboardApplicationService unhealthyDashboard = new DashboardApplicationService(
                dashboardPort, notificacionPort, auditoriaPort, unhealthyTx, sessions);
        assertThrows(DomainException.class, unhealthyDashboard::load);
    }

    @Test
    void arquitecturaHexagonalMantieneDominioYAplicacionLibresDeSwingYJdbc() throws IOException {
        Path baseMain = Path.of("src", "main", "java", "com", "acme", "sica");
        if (!Files.exists(baseMain)) {
            baseMain = Path.of("acme", "src", "main", "java", "com", "acme", "sica");
        }
        assertTrue(Files.exists(baseMain), "Directorio base com/acme/sica debe existir");

        for (String pureLayer : List.of("domain", "application")) {
            try (Stream<Path> files = Files.walk(baseMain.resolve(pureLayer))) {
                List<Path> javaFiles = files.filter(p -> p.toString().endsWith(".java")).toList();
                assertFalse(javaFiles.isEmpty(), "La capa " + pureLayer + " no debe estar vacía");
                for (Path file : javaFiles) {
                    String source = Files.readString(file);
                    assertFalse(source.contains("import javax.swing"),
                            file + " no debe importar javax.swing");
                    assertFalse(source.contains("import java.sql"),
                            file + " no debe importar java.sql");
                    assertFalse(source.contains("com.zaxxer.hikari"),
                            file + " no debe acoplarse a HikariCP");
                }
            }
        }

        try (Stream<Path> controllerFiles = Files.walk(baseMain.resolve("controller"))) {
            for (Path file : controllerFiles.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                assertFalse(source.contains("import java.sql"),
                        file + " no debe importar java.sql");
                assertFalse(source.contains("com.acme.sica.repository"),
                        file + " no debe depender de repositorios JDBC");
                assertNotNull(source);
            }
        }
    }
}
