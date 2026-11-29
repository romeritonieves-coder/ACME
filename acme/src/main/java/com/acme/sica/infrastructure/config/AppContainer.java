package com.acme.sica.infrastructure.config;

import com.acme.sica.application.service.AuditoriaApplicationService;
import com.acme.sica.application.service.AuthApplicationService;
import com.acme.sica.application.service.DashboardApplicationService;
import com.acme.sica.application.service.EmpresaApplicationService;
import com.acme.sica.application.service.IncidenteApplicationService;
import com.acme.sica.application.service.PersonaApplicationService;
import com.acme.sica.application.service.PortAuditedOperationExecutor;
import com.acme.sica.application.service.UsuarioApplicationService;
import com.acme.sica.application.service.VisitaApplicationService;
import com.acme.sica.config.DatabaseConnectionManager;
import com.acme.sica.domain.model.CapacidadComplejo;
import com.acme.sica.domain.port.in.AuditoriaUseCase;
import com.acme.sica.domain.port.in.AuthUseCase;
import com.acme.sica.domain.port.in.DashboardUseCase;
import com.acme.sica.domain.port.in.EmpresaUseCase;
import com.acme.sica.domain.port.in.IncidenteUseCase;
import com.acme.sica.domain.port.in.PersonaUseCase;
import com.acme.sica.domain.port.in.UsuarioUseCase;
import com.acme.sica.domain.port.in.VisitaUseCase;
import com.acme.sica.domain.port.out.BitacoraAuditoriaRepositoryPort;
import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.domain.port.out.DashboardRepositoryPort;
import com.acme.sica.domain.port.out.EmpresaRepositoryPort;
import com.acme.sica.domain.port.out.IncidenteRepositoryPort;
import com.acme.sica.domain.port.out.NotificacionRepositoryPort;
import com.acme.sica.domain.port.out.PersonaRepositoryPort;
import com.acme.sica.domain.port.out.UsuarioRepositoryPort;
import com.acme.sica.domain.port.out.VisitaRepositoryPort;
import com.acme.sica.infrastructure.adapter.out.persistence.AccesoEventBusAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.BitacoraAuditoriaJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.CatalogoJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.DashboardJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.EmpresaJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.IncidenteJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.JdbcTransactionAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.NotificacionJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.PersonaJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.UsuarioJdbcAdapter;
import com.acme.sica.infrastructure.adapter.out.persistence.VisitaJdbcAdapter;
import com.acme.sica.pattern.observer.AccesoSubject;
import com.acme.sica.pattern.observer.DatabaseNotificacionObserver;
import com.acme.sica.repository.BitacoraAuditoriaRepository;
import com.acme.sica.repository.DashboardRepository;
import com.acme.sica.repository.EmpresaRepository;
import com.acme.sica.repository.IncidenteRepository;
import com.acme.sica.repository.NotificacionRepository;
import com.acme.sica.repository.PermisoRepository;
import com.acme.sica.repository.PersonaEstadoAccesoRepository;
import com.acme.sica.repository.PersonaRepository;
import com.acme.sica.repository.PuntoAccesoRepository;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.repository.UsuarioRepository;
import com.acme.sica.repository.VisitaEstadoRepository;
import com.acme.sica.repository.VisitaRepository;
import com.acme.sica.repository.VwPersonasActualmenteDentroRepository;
import com.acme.sica.repository.VwSolicitudesPendientesRepository;
import com.acme.sica.security.SessionManager;

/**
 * Raíz de composición (Composition Root) de la Arquitectura Hexagonal de SICA.
 * Ensambla adaptadores de salida JDBC -> servicios de aplicación -> puertos de entrada UseCase
 * que consumen las vistas y adaptadores Swing sin acoplarse a la infraestructura de persistencia.
 */
public final class AppContainer implements AutoCloseable {
    private final JdbcTransactionAdapter transactionAdapter;
    private final AccesoEventBusAdapter eventBusAdapter;

    private final AuthUseCase authUseCase;
    private final DashboardUseCase dashboardUseCase;
    private final PersonaUseCase personaUseCase;
    private final VisitaUseCase visitaUseCase;
    private final IncidenteUseCase incidenteUseCase;
    private final UsuarioUseCase usuarioUseCase;
    private final EmpresaUseCase empresaUseCase;
    private final AuditoriaUseCase auditoriaUseCase;

    public AppContainer() {
        DatabaseConnectionManager database = DatabaseConnectionManager.getInstance();
        SessionManager sessions = SessionManager.getInstance();

        UsuarioRepository usuarioRepo = new UsuarioRepository();
        RolRepository rolRepo = new RolRepository();
        PermisoRepository permisoRepo = new PermisoRepository();
        PersonaRepository personaRepo = new PersonaRepository();
        EmpresaRepository empresaRepo = new EmpresaRepository();
        PuntoAccesoRepository puntoRepo = new PuntoAccesoRepository();
        VisitaEstadoRepository visitaEstadoRepo = new VisitaEstadoRepository();
        VisitaRepository visitaRepo = new VisitaRepository();
        NotificacionRepository notificacionRepo = new NotificacionRepository();
        BitacoraAuditoriaRepository bitacoraRepo = new BitacoraAuditoriaRepository();
        VwPersonasActualmenteDentroRepository dentroRepo = new VwPersonasActualmenteDentroRepository();
        VwSolicitudesPendientesRepository pendientesRepo = new VwSolicitudesPendientesRepository();
        PersonaEstadoAccesoRepository personaEstadoRepo = new PersonaEstadoAccesoRepository();
        IncidenteRepository incidenteRepo = new IncidenteRepository();
        DashboardRepository dashboardRepo = new DashboardRepository();

        this.transactionAdapter = new JdbcTransactionAdapter(database);
        AccesoSubject accesoSubject = new AccesoSubject(database);
        accesoSubject.registrarObservador(new DatabaseNotificacionObserver(notificacionRepo, usuarioRepo));
        this.eventBusAdapter = new AccesoEventBusAdapter(accesoSubject);

        UsuarioRepositoryPort usuarioPort = new UsuarioJdbcAdapter(usuarioRepo);
        PersonaRepositoryPort personaPort = new PersonaJdbcAdapter(personaRepo);
        VisitaRepositoryPort visitaPort = new VisitaJdbcAdapter(visitaRepo);
        EmpresaRepositoryPort empresaPort = new EmpresaJdbcAdapter(empresaRepo);
        IncidenteRepositoryPort incidentePort = new IncidenteJdbcAdapter(incidenteRepo);
        DashboardRepositoryPort dashboardPort = new DashboardJdbcAdapter(dashboardRepo);
        BitacoraAuditoriaRepositoryPort bitacoraPort = new BitacoraAuditoriaJdbcAdapter(bitacoraRepo);
        NotificacionRepositoryPort notificacionPort = new NotificacionJdbcAdapter(notificacionRepo);
        CatalogoRepositoryPort catalogoPort = new CatalogoJdbcAdapter(
                rolRepo, permisoRepo, puntoRepo, personaEstadoRepo,
                visitaEstadoRepo, dentroRepo, pendientesRepo);

        this.auditoriaUseCase = new AuditoriaApplicationService(bitacoraPort, sessions);
        PortAuditedOperationExecutor operations =
                new PortAuditedOperationExecutor(transactionAdapter, auditoriaUseCase, sessions);

        this.authUseCase = new AuthApplicationService(
                usuarioPort, catalogoPort, auditoriaUseCase, sessions, transactionAdapter);
        this.dashboardUseCase = new DashboardApplicationService(
                dashboardPort, notificacionPort, bitacoraPort,
                transactionAdapter, sessions, CapacidadComplejo.porDefecto());
        this.personaUseCase = new PersonaApplicationService(
                personaPort, catalogoPort, empresaPort, operations, sessions);
        this.visitaUseCase = new VisitaApplicationService(
                personaPort, visitaPort, usuarioPort, empresaPort,
                catalogoPort, eventBusAdapter, operations, sessions);
        this.incidenteUseCase = new IncidenteApplicationService(
                incidentePort, visitaPort, catalogoPort, eventBusAdapter, operations);
        this.usuarioUseCase = new UsuarioApplicationService(
                usuarioPort, catalogoPort, empresaPort, operations);
        this.empresaUseCase = new EmpresaApplicationService(empresaPort, operations);
    }

    public AppContainer(AuthUseCase authUseCase,
                        DashboardUseCase dashboardUseCase,
                        PersonaUseCase personaUseCase,
                        VisitaUseCase visitaUseCase,
                        IncidenteUseCase incidenteUseCase,
                        UsuarioUseCase usuarioUseCase,
                        EmpresaUseCase empresaUseCase,
                        AuditoriaUseCase auditoriaUseCase) {
        this.transactionAdapter = null;
        this.eventBusAdapter = null;
        this.authUseCase = authUseCase;
        this.dashboardUseCase = dashboardUseCase;
        this.personaUseCase = personaUseCase;
        this.visitaUseCase = visitaUseCase;
        this.incidenteUseCase = incidenteUseCase;
        this.usuarioUseCase = usuarioUseCase;
        this.empresaUseCase = empresaUseCase;
        this.auditoriaUseCase = auditoriaUseCase;
    }

    public AuthUseCase authUseCase() {
        return authUseCase;
    }

    public DashboardUseCase dashboardUseCase() {
        return dashboardUseCase;
    }

    public PersonaUseCase personaUseCase() {
        return personaUseCase;
    }

    public VisitaUseCase visitaUseCase() {
        return visitaUseCase;
    }

    public IncidenteUseCase incidenteUseCase() {
        return incidenteUseCase;
    }

    public UsuarioUseCase usuarioUseCase() {
        return usuarioUseCase;
    }

    public EmpresaUseCase empresaUseCase() {
        return empresaUseCase;
    }

    public AuditoriaUseCase auditoriaUseCase() {
        return auditoriaUseCase;
    }

    @Override
    public void close() {
        if (eventBusAdapter != null) {
            eventBusAdapter.close();
        }
        SessionManager.getInstance().endSession();
        if (transactionAdapter != null) {
            transactionAdapter.close();
        }
    }
}
