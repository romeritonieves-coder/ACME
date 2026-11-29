package com.acme.sica.application.service;

import com.acme.sica.domain.exception.DomainException;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.port.in.VisitaUseCase;
import com.acme.sica.domain.port.out.AccessEventPublisherPort;
import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.domain.port.out.EmpresaRepositoryPort;
import com.acme.sica.domain.port.out.PersonaRepositoryPort;
import com.acme.sica.domain.port.out.UsuarioRepositoryPort;
import com.acme.sica.domain.port.out.VisitaRepositoryPort;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.AccesoRequestDto;
import com.acme.sica.dto.AccesoResponseDto;
import com.acme.sica.dto.AprobacionRequestDto;
import com.acme.sica.dto.EvacuacionPersonaDto;
import com.acme.sica.dto.TipoFlujoAcceso;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Persona;
import com.acme.sica.model.PuntoAcceso;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.acme.sica.model.VisitaEstado;
import com.acme.sica.model.VwPersonasActualmenteDentro;
import com.acme.sica.model.VwSolicitudesPendientes;
import com.acme.sica.pattern.observer.AccesoEvento;
import com.acme.sica.pattern.observer.AccesoObserver;
import com.acme.sica.security.SessionManager;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Servicio de aplicación hexagonal que orquesta los 5 flujos de acceso de Portería,
 * aprobaciones en tiempo real y el censo de Evacuación dependiendo exclusivamente
 * de puertos de salida (sin acoplamiento a JDBC).
 */
public final class VisitaApplicationService implements VisitaUseCase {
    private static final Logger LOGGER = Logger.getLogger(VisitaApplicationService.class.getName());
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern PLACA_PATTERN = Pattern.compile("^[A-Za-z0-9-]{3,15}$");

    private final PersonaRepositoryPort personaPort;
    private final VisitaRepositoryPort visitaPort;
    private final UsuarioRepositoryPort usuarioPort;
    private final EmpresaRepositoryPort empresaPort;
    private final CatalogoRepositoryPort catalogoPort;
    private final AccessEventPublisherPort eventPublisher;
    private final PortAuditedOperationExecutor operations;
    private final SessionManager sessionManager;

    public VisitaApplicationService(PersonaRepositoryPort personaPort,
                                    VisitaRepositoryPort visitaPort,
                                    UsuarioRepositoryPort usuarioPort,
                                    EmpresaRepositoryPort empresaPort,
                                    CatalogoRepositoryPort catalogoPort,
                                    AccessEventPublisherPort eventPublisher,
                                    PortAuditedOperationExecutor operations) {
        this(personaPort, visitaPort, usuarioPort, empresaPort, catalogoPort, eventPublisher,
                operations, SessionManager.getInstance());
    }

    public VisitaApplicationService(PersonaRepositoryPort personaPort,
                                    VisitaRepositoryPort visitaPort,
                                    UsuarioRepositoryPort usuarioPort,
                                    EmpresaRepositoryPort empresaPort,
                                    CatalogoRepositoryPort catalogoPort,
                                    AccessEventPublisherPort eventPublisher,
                                    PortAuditedOperationExecutor operations,
                                    SessionManager sessionManager) {
        this.personaPort = personaPort;
        this.visitaPort = visitaPort;
        this.usuarioPort = usuarioPort;
        this.empresaPort = empresaPort;
        this.catalogoPort = catalogoPort;
        this.eventPublisher = eventPublisher;
        this.operations = operations;
        this.sessionManager = sessionManager;
    }

    @Override
    public AccesoResponseDto procesarFlujoAcceso(AccesoRequestDto request, Usuario usuarioOperador) {
        String permission = switch (request == null || request.getTipoFlujo() == null
                ? TipoFlujoAcceso.TRABAJADOR_REGULAR : request.getTipoFlujo()) {
            case INVITADO_NO_ANUNCIADO -> "ACCESO_SOLICITAR";
            case CARNET_OLVIDADO -> "ACCESO_PASE_TEMPORAL";
            default -> "ACCESO_CHECKIN";
        };

        return operations.executeAs(usuarioOperador, permission, "PROCESAR_FLUJO_ACCESO", "visitas", null, () -> {
            if (request == null) {
                throw new ValidationException("Los datos de solicitud de acceso son obligatorios.");
            }
            String documento = InputValidator.validateDocumentoIdentidad(
                    request.getDocumentoIdentidad(), "documento");
            Integer puntoId = InputValidator.validatePositiveId(
                    request.getPuntoAccesoId(), "puntoAccesoId", "ID de punto de acceso", false);
            Integer empresaId = InputValidator.validatePositiveId(
                    request.getEmpresaDestinoId(), "empresaDestinoId", "ID de empresa destino", false);
            Integer anfitrionId = InputValidator.validatePositiveId(
                    request.getAnfitrionId(), "anfitrionId", "ID de funcionario anfitrión", false);
            String placa = sanitizePlaca(request.getVehiculoPlaca());

            Persona persona = personaPort.findByDocumentoIdentidad(documento)
                    .orElseThrow(() -> new ValidationException("documento",
                            "No existe una persona registrada con el documento " + documento + "."));
            PuntoAcceso punto = puntoId == null ? null
                    : catalogoPort.findPuntoAccesoById(puntoId)
                    .orElseThrow(() -> new ValidationException("puntoAccesoId",
                            "No existe un punto de acceso con el ID " + puntoId + "."));

            TipoFlujoAcceso flow = request.getTipoFlujo() != null ? request.getTipoFlujo()
                    : ("Trabajador".equalsIgnoreCase(persona.getTipoPersona())
                    ? TipoFlujoAcceso.TRABAJADOR_REGULAR : TipoFlujoAcceso.INVITADO_PRE_REGISTRADO);

            List<Visita> active = visitaPort.findVisitasActivasDentroPorPersona(persona.getId());
            if (!active.isEmpty() && flow != TipoFlujoAcceso.SALIDA_OLVIDADA) {
                flow = TipoFlujoAcceso.SALIDA_OLVIDADA;
            }
            if (flow == TipoFlujoAcceso.SALIDA_OLVIDADA) {
                if (active.isEmpty()) {
                    throw new DomainException("La persona no tiene un ingreso activo previo que requiera regularización.");
                }
                sessionManager.requirePermission("ACCESO_REGULARIZAR");
            }

            request.setDocumentoIdentidad(documento);
            request.setVehiculoPlaca(placa);
            request.setEmpresaDestinoId(empresaId);
            request.setAnfitrionId(anfitrionId);

            return switch (flow) {
                case INVITADO_PRE_REGISTRADO -> ejecutarInvitadoPreRegistrado(request, persona, usuarioOperador, punto);
                case INVITADO_NO_ANUNCIADO -> ejecutarInvitadoNoAnunciado(request, persona, usuarioOperador, punto);
                case CARNET_OLVIDADO -> ejecutarCarnetOlvidado(request, persona, usuarioOperador, punto);
                case SALIDA_OLVIDADA -> ejecutarSalidaOlvidada(request, persona, usuarioOperador, punto, active);
                case TRABAJADOR_REGULAR -> ejecutarTrabajadorRegular(request, persona, usuarioOperador, punto);
            };
        });
    }

    @Override
    public AccesoResponseDto registrarSalida(Integer visitaId, Integer puntoAccesoSalidaId, Usuario usuarioOperador) {
        Integer validVisitaId = InputValidator.validatePositiveId(visitaId, "visitaId", "ID de visita", true);
        Integer validPuntoId = InputValidator.validatePositiveId(
                puntoAccesoSalidaId, "puntoAccesoId", "ID de punto de salida", false);

        return operations.executeAs(usuarioOperador, "ACCESO_CHECKOUT", "CHECK_OUT", "visitas", validVisitaId, () -> {
            Visita visita = visitaPort.findById(validVisitaId)
                    .orElseThrow(() -> new ValidationException("visitaId",
                            "No existe una visita registrada con el ID " + validVisitaId + "."));
            return registrarSalidaInterna(visita, validPuntoId);
        });
    }

    @Override
    public AccesoResponseDto registrarSalidaPorDocumento(String documento, Integer puntoAccesoSalidaId,
                                                         Usuario usuarioOperador) {
        String validDoc = InputValidator.validateDocumentoIdentidad(documento, "documentoSalida");
        Integer validPuntoId = InputValidator.validatePositiveId(
                puntoAccesoSalidaId, "puntoAccesoId", "ID de punto de salida", false);

        return operations.executeAs(usuarioOperador, "ACCESO_CHECKOUT", "CHECK_OUT_POR_DOCUMENTO", "visitas", null, () -> {
            Persona person = personaPort.findByDocumentoIdentidad(validDoc)
                    .orElseThrow(() -> new ValidationException("documentoSalida",
                            "No existe una persona registrada con el documento " + validDoc + "."));
            Visita visit = visitaPort.findVisitasActivasDentroPorPersona(person.getId()).stream()
                    .findFirst()
                    .orElseThrow(() -> new DomainException(
                            "La persona con documento " + validDoc + " no tiene un ingreso activo actualmente."));
            return registrarSalidaInterna(visit, validPuntoId);
        });
    }

    @Override
    public AccesoResponseDto resolverSolicitud(AprobacionRequestDto request, Usuario funcionario) {
        Integer rawVisitaId = request == null ? null : request.getVisitaId();
        return operations.executeAs(funcionario, "ACCESO_APROBAR", "RESOLVER_SOLICITUD_VISITA", "visitas",
                rawVisitaId, () -> {
            if (request == null) {
                throw new ValidationException("Los datos de aprobación son obligatorios.");
            }
            Integer validVisitaId = InputValidator.validatePositiveId(
                    request.getVisitaId(), "visitaId", "ID de solicitud de visita", true);
            Visita visit = visitaPort.findById(validVisitaId)
                    .orElseThrow(() -> new ValidationException("visitaId",
                            "No existe una solicitud de visita con el ID " + validVisitaId + "."));

            String currentState = visit.getEstadoVisita() == null ? null : visit.getEstadoVisita().getNombreEstado();
            if (!"Pendiente de Aprobacion".equals(currentState)
                    && !"Pendiente de Aprobacion por Olvido".equals(currentState)) {
                throw new DomainException("La solicitud #" + validVisitaId + " ya fue resuelta o no está pendiente.");
            }

            String role = funcionario.getRol() == null ? "" : funcionario.getRol().getNombreRol();
            if ("Funcionario de Empresa".equalsIgnoreCase(role)) {
                Integer userCompanyId = funcionario.getEmpresa() == null ? null : funcionario.getEmpresa().getId();
                Integer visitCompanyId = visit.getEmpresaDestino() == null ? null : visit.getEmpresaDestino().getId();
                boolean isHost = visit.getAnfitrion() != null
                        && visit.getAnfitrion().getId().equals(funcionario.getId());
                if (!isHost && (userCompanyId == null || !userCompanyId.equals(visitCompanyId))) {
                    throw new SecurityException("No puede aprobar solicitudes destinadas a otra empresa.");
                }
            }

            String stateName = request.isAprobado() ? "Aprobado" : "Rechazado";
            VisitaEstado state = requireEstado(stateName);
            visit.setEstadoVisita(state);
            visit.setVisitaAprobadaPor(funcionario);
            if (request.getObservaciones() != null && !request.getObservaciones().isBlank()) {
                String obs = request.getObservaciones().trim();
                if (obs.length() > 500) {
                    throw new ValidationException("observaciones",
                            "Las observaciones no pueden exceder 500 caracteres.");
                }
                String previous = visit.getObservaciones();
                visit.setObservaciones((previous == null || previous.isBlank() ? "" : previous + " | ") + obs);
            }
            visit = visitaPort.save(visit);
            Persona person = visit.getPersona();
            String action = request.isAprobado() ? "APROBADA" : "RECHAZADA";

            eventPublisher.publicar(AccesoEvento.builder()
                    .tipo("RESPUESTA_APROBACION")
                    .visitaId(visit.getId())
                    .visita(visit)
                    .persona(person)
                    .destinatarioUsuarioId(visit.getRegistradoPor() == null ? null : visit.getRegistradoPor().getId())
                    .estadoVisita(stateName)
                    .mensaje("Solicitud para " + person.getNombre() + " " + action + " por " + funcionario.getNombre())
                    .build());

            return AccesoResponseDto.builder()
                    .exito(true)
                    .mensaje("Solicitud " + action + ".")
                    .visitaId(visit.getId())
                    .estadoVisita(stateName)
                    .codigoPase(visit.getCodigoPase())
                    .personaNombre(person.getNombre())
                    .documentoIdentidad(person.getDocumentoIdentidad())
                    .anfitrionNombre(funcionario.getNombre())
                    .build();
        });
    }

    @Override
    public List<EvacuacionPersonaDto> obtenerReporteEvacuacion() {
        sessionManager.requirePermission("EVACUACION_VER");
        return catalogoPort.findPersonasActualmenteDentro().stream()
                .map(row -> EvacuacionPersonaDto.builder()
                        .visitaId(row.getVisitaId())
                        .documentoIdentidad(row.getDocumentoIdentidad())
                        .personaNombre(row.getPersonaNombre())
                        .tipoPersona(row.getTipoPersona())
                        .empresaDestino(row.getEmpresaDestino() == null ? "N/A" : row.getEmpresaDestino())
                        .puntoEntrada(row.getPuntoEntrada() == null ? "N/A" : row.getPuntoEntrada())
                        .fechaEntrada(row.getFechaEntrada() == null ? "N/A" : row.getFechaEntrada().format(FORMATTER))
                        .vehiculoPlaca(row.getVehiculoPlaca())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, Long> obtenerMetricasEvacuacion() {
        sessionManager.requirePermission("EVACUACION_VER");
        List<VwPersonasActualmenteDentro> rows = catalogoPort.findPersonasActualmenteDentro();
        return Map.of(
                "totalDentro", (long) rows.size(),
                "trabajadoresDentro", rows.stream()
                        .filter(p -> "Trabajador".equalsIgnoreCase(p.getTipoPersona())).count(),
                "invitadosDentro", rows.stream()
                        .filter(p -> "Invitado".equalsIgnoreCase(p.getTipoPersona())).count()
        );
    }

    @Override
    public List<VwSolicitudesPendientes> obtenerSolicitudesPendientes(Usuario usuario) {
        sessionManager.requirePermission("ACCESO_APROBAR");
        List<VwSolicitudesPendientes> requests = catalogoPort.findSolicitudesPendientesVista();
        if (usuario == null || usuario.getRol() == null
                || !"Funcionario de Empresa".equalsIgnoreCase(usuario.getRol().getNombreRol())) {
            return requests;
        }
        String company = usuario.getEmpresa() == null ? null : usuario.getEmpresa().getNombre();
        return requests.stream()
                .filter(row -> (row.getAnfitrion() != null && row.getAnfitrion().equalsIgnoreCase(usuario.getNombre()))
                        || (company != null && company.equalsIgnoreCase(row.getEmpresaDestino())))
                .collect(Collectors.toList());
    }

    @Override
    public void suscribirEventos(AccesoObserver observer) {
        eventPublisher.suscribir(observer);
    }

    @Override
    public void cancelarSuscripcionEventos(AccesoObserver observer) {
        eventPublisher.cancelarSuscripcion(observer);
    }

    private AccesoResponseDto ejecutarInvitadoPreRegistrado(AccesoRequestDto request, Persona persona,
                                                            Usuario usuarioActual, PuntoAcceso puntoAcceso) {
        AccesoResponseDto denied = verificarRestriccionAcceso(persona);
        if (denied != null) {
            return denied;
        }
        List<Visita> aprobadas = visitaPort.findVisitasAprobadasPorPersona(persona.getId());
        VisitaEstado estadoDentro = requireEstado("Dentro");

        Visita visita = !aprobadas.isEmpty() ? aprobadas.get(0)
                : construirVisita(TipoFlujoAcceso.INVITADO_PRE_REGISTRADO, persona, null,
                        usuarioActual, puntoAcceso, persona.getEmpresa(), request);

        visita.setEstadoVisita(estadoDentro);
        visita.setFechaEntrada(LocalDateTime.now());
        visita.setPuntoAccesoEntrada(puntoAcceso);
        if (request.getVehiculoPlaca() != null && !request.getVehiculoPlaca().isBlank()) {
            visita.setVehiculoPlaca(request.getVehiculoPlaca());
        }
        visita = visitaPort.save(visita);

        String anfitrionNombre = visita.getAnfitrion() != null ? visita.getAnfitrion().getNombre() : "No especificado";
        String empresaNombre = visita.getEmpresaDestino() != null ? visita.getEmpresaDestino().getNombre()
                : (persona.getEmpresa() != null ? persona.getEmpresa().getNombre() : "Complejo Acme");

        eventPublisher.publicar(AccesoEvento.builder()
                .tipo("CHECK_IN")
                .visitaId(visita.getId())
                .visita(visita)
                .persona(persona)
                .mensaje("Check-in exitoso de invitado pre-registrado: " + persona.getNombre())
                .estadoVisita("Dentro")
                .destinatarioUsuarioId(visita.getAnfitrion() != null ? visita.getAnfitrion().getId() : null)
                .build());

        return AccesoResponseDto.builder()
                .exito(true)
                .mensaje("Check-in exitoso. Invitado autorizado a ingresar.")
                .visitaId(visita.getId())
                .estadoVisita("Dentro")
                .codigoPase(visita.getCodigoPase())
                .requiereAprobacion(false)
                .esPaseTemporal(false)
                .personaNombre(persona.getNombre())
                .documentoIdentidad(persona.getDocumentoIdentidad())
                .tipoPersona(persona.getTipoPersona())
                .urlFoto(persona.getUrlFoto())
                .anfitrionNombre(anfitrionNombre)
                .empresaNombre(empresaNombre)
                .build();
    }

    private AccesoResponseDto ejecutarInvitadoNoAnunciado(AccesoRequestDto request, Persona persona,
                                                          Usuario usuarioActual, PuntoAcceso puntoAcceso) {
        AccesoResponseDto denied = verificarRestriccionAcceso(persona);
        if (denied != null) {
            return denied;
        }
        Usuario anfitrion = null;
        if (request.getAnfitrionId() != null) {
            anfitrion = usuarioPort.findById(request.getAnfitrionId())
                    .orElseThrow(() -> new ValidationException("anfitrionId",
                            "No existe un funcionario anfitrión con el ID " + request.getAnfitrionId() + "."));
        }
        if (anfitrion == null && request.getEmpresaDestinoId() != null) {
            anfitrion = usuarioPort.findByEmpresaId(request.getEmpresaDestinoId()).stream()
                    .filter(u -> u.getRol() != null && "Funcionario de Empresa".equalsIgnoreCase(u.getRol().getNombreRol()))
                    .findFirst()
                    .orElse(null);
        }

        Empresa empresaDestino = null;
        if (request.getEmpresaDestinoId() != null) {
            empresaDestino = empresaPort.findById(request.getEmpresaDestinoId())
                    .orElseThrow(() -> new ValidationException("empresaDestinoId",
                            "No existe una empresa destino con el ID " + request.getEmpresaDestinoId() + "."));
        }
        if (anfitrion != null && (!"Funcionario de Empresa".equalsIgnoreCase(anfitrion.getRol().getNombreRol())
                || (empresaDestino != null && (anfitrion.getEmpresa() == null
                || !empresaDestino.getId().equals(anfitrion.getEmpresa().getId()))))) {
            throw new ValidationException("anfitrionId",
                    "El funcionario anfitrión indicado no pertenece a la empresa de destino.");
        }

        Visita visita = construirVisita(TipoFlujoAcceso.INVITADO_NO_ANUNCIADO, persona, anfitrion,
                usuarioActual, puntoAcceso, empresaDestino, request);
        visita = visitaPort.save(visita);

        String mensaje = String.format("Solicitud de ingreso no anunciada: %s (Doc: %s) desea ingresar para: %s",
                persona.getNombre(), persona.getDocumentoIdentidad(),
                request.getMotivoVisita() != null && !request.getMotivoVisita().isBlank()
                        ? request.getMotivoVisita().trim() : "Reunión");

        eventPublisher.publicar(AccesoEvento.builder()
                .tipo("SOLICITUD_INGRESO")
                .visitaId(visita.getId())
                .visita(visita)
                .persona(persona)
                .destinatarioUsuarioId(anfitrion != null ? anfitrion.getId() : null)
                .mensaje(mensaje)
                .estadoVisita("Pendiente de Aprobacion")
                .build());

        return AccesoResponseDto.builder()
                .exito(true)
                .mensaje("Solicitud enviada al funcionario. Esperando aprobación en tiempo real...")
                .visitaId(visita.getId())
                .estadoVisita("Pendiente de Aprobacion")
                .codigoPase(visita.getCodigoPase())
                .requiereAprobacion(true)
                .esPaseTemporal(false)
                .personaNombre(persona.getNombre())
                .documentoIdentidad(persona.getDocumentoIdentidad())
                .tipoPersona(persona.getTipoPersona())
                .urlFoto(persona.getUrlFoto())
                .anfitrionNombre(anfitrion != null ? anfitrion.getNombre() : "Pendiente de Asignación")
                .empresaNombre(empresaDestino != null ? empresaDestino.getNombre() : "Complejo Acme")
                .build();
    }

    private AccesoResponseDto ejecutarCarnetOlvidado(AccesoRequestDto request, Persona persona,
                                                     Usuario usuarioActual, PuntoAcceso puntoAcceso) {
        AccesoResponseDto denied = verificarRestriccionAcceso(persona);
        if (denied != null) {
            return denied;
        }
        Usuario anfitrion = null;
        if (persona.getEmpresa() != null) {
            anfitrion = usuarioPort.findByEmpresaId(persona.getEmpresa().getId()).stream()
                    .filter(u -> u.getRol() != null && "Funcionario de Empresa".equalsIgnoreCase(u.getRol().getNombreRol()))
                    .findFirst()
                    .orElse(null);
        }
        if (anfitrion == null) {
            anfitrion = usuarioPort.findByRolId(2).stream().findFirst().orElse(null);
        }

        Visita visita = construirVisita(TipoFlujoAcceso.CARNET_OLVIDADO, persona, anfitrion,
                usuarioActual, puntoAcceso, persona.getEmpresa(), request);
        visita = visitaPort.save(visita);

        String mensaje = String.format(
                "Pase Temporal Requerido: El trabajador %s (Doc: %s) olvidó su carnet. Requiere aprobación inmediata.",
                persona.getNombre(), persona.getDocumentoIdentidad());

        eventPublisher.publicar(AccesoEvento.builder()
                .tipo("PASE_TEMPORAL")
                .visitaId(visita.getId())
                .visita(visita)
                .persona(persona)
                .destinatarioUsuarioId(anfitrion != null ? anfitrion.getId() : null)
                .mensaje(mensaje)
                .estadoVisita("Pendiente de Aprobacion por Olvido")
                .build());

        return AccesoResponseDto.builder()
                .exito(true)
                .mensaje("Pase temporal generado. Notificación enviada al supervisor/funcionario para aprobación en tiempo real.")
                .visitaId(visita.getId())
                .estadoVisita("Pendiente de Aprobacion por Olvido")
                .codigoPase(visita.getCodigoPase())
                .requiereAprobacion(true)
                .esPaseTemporal(true)
                .personaNombre(persona.getNombre())
                .documentoIdentidad(persona.getDocumentoIdentidad())
                .tipoPersona(persona.getTipoPersona())
                .urlFoto(persona.getUrlFoto())
                .anfitrionNombre(anfitrion != null ? anfitrion.getNombre() : "Supervisor de Seguridad")
                .empresaNombre(persona.getEmpresa() != null ? persona.getEmpresa().getNombre() : "Complejo Acme")
                .build();
    }

    private AccesoResponseDto ejecutarSalidaOlvidada(AccesoRequestDto request, Persona persona,
                                                     Usuario usuarioActual, PuntoAcceso puntoAcceso,
                                                     List<Visita> visitasActivas) {
        AccesoResponseDto denied = verificarRestriccionAcceso(persona);
        if (denied != null) {
            return denied;
        }
        VisitaEstado estadoCerradaOlvido = requireEstado("Cerrada por Sistema (Salida Olvidada)");
        LocalDateTime now = LocalDateTime.now();

        for (Visita anterior : visitasActivas) {
            anterior.setEstadoVisita(estadoCerradaOlvido);
            anterior.setFechaSalida(now);
            anterior.setPuntoAccesoSalida(puntoAcceso);
            anterior.setObservaciones((anterior.getObservaciones() != null ? anterior.getObservaciones() + " | " : "")
                    + "Cerrada automáticamente por regularización del sistema al registrar nuevo acceso");
            visitaPort.save(anterior);
            LOGGER.info(() -> "Visita previa cerrada automáticamente por salida olvidada: " + anterior.getId());
        }

        Visita nuevaVisita = construirVisita(TipoFlujoAcceso.SALIDA_OLVIDADA, persona, null,
                usuarioActual, puntoAcceso, persona.getEmpresa(), request);
        nuevaVisita = visitaPort.save(nuevaVisita);

        eventPublisher.publicar(AccesoEvento.builder()
                .tipo("REGULARIZACION")
                .visitaId(nuevaVisita.getId())
                .visita(nuevaVisita)
                .persona(persona)
                .mensaje("Regularización de salida olvidada completada para: " + persona.getNombre())
                .estadoVisita("Dentro")
                .build());

        return AccesoResponseDto.builder()
                .exito(true)
                .mensaje("Salida previa regularizada y cerrada por el sistema. Nuevo ingreso registrado con éxito.")
                .visitaId(nuevaVisita.getId())
                .estadoVisita("Dentro")
                .codigoPase(nuevaVisita.getCodigoPase())
                .requiereAprobacion(false)
                .esPaseTemporal(false)
                .personaNombre(persona.getNombre())
                .documentoIdentidad(persona.getDocumentoIdentidad())
                .tipoPersona(persona.getTipoPersona())
                .urlFoto(persona.getUrlFoto())
                .anfitrionNombre(persona.getEmpresa() != null ? persona.getEmpresa().getNombre() : "Empresa Registrada")
                .empresaNombre(persona.getEmpresa() != null ? persona.getEmpresa().getNombre() : "Complejo Acme")
                .build();
    }

    private AccesoResponseDto ejecutarTrabajadorRegular(AccesoRequestDto request, Persona persona,
                                                        Usuario usuarioActual, PuntoAcceso puntoAcceso) {
        AccesoResponseDto denied = verificarRestriccionAcceso(persona);
        if (denied != null) {
            return denied;
        }
        Visita visita = construirVisita(TipoFlujoAcceso.TRABAJADOR_REGULAR, persona, null,
                usuarioActual, puntoAcceso, persona.getEmpresa(), request);
        visita = visitaPort.save(visita);

        eventPublisher.publicar(AccesoEvento.builder()
                .tipo("CHECK_IN")
                .visitaId(visita.getId())
                .visita(visita)
                .persona(persona)
                .mensaje("Ingreso habitual de trabajador: " + persona.getNombre())
                .estadoVisita("Dentro")
                .build());

        return AccesoResponseDto.builder()
                .exito(true)
                .mensaje("Ingreso laboral registrado con éxito.")
                .visitaId(visita.getId())
                .estadoVisita("Dentro")
                .codigoPase(visita.getCodigoPase())
                .requiereAprobacion(false)
                .esPaseTemporal(false)
                .personaNombre(persona.getNombre())
                .documentoIdentidad(persona.getDocumentoIdentidad())
                .tipoPersona(persona.getTipoPersona())
                .urlFoto(persona.getUrlFoto())
                .anfitrionNombre("Jornada Laboral")
                .empresaNombre(persona.getEmpresa() != null ? persona.getEmpresa().getNombre() : "Complejo Acme")
                .build();
    }

    private AccesoResponseDto registrarSalidaInterna(Visita visita, Integer puntoAccesoSalidaId) {
        VisitaEstado fuera = requireEstado("Fuera");
        PuntoAcceso point = puntoAccesoSalidaId == null ? null
                : catalogoPort.findPuntoAccesoById(puntoAccesoSalidaId)
                .orElseThrow(() -> new ValidationException("puntoAccesoId",
                        "No existe un punto de acceso con el ID " + puntoAccesoSalidaId + "."));

        LocalDateTime now = LocalDateTime.now();
        InputValidator.validateCoherentTimestamps(visita.getFechaEntrada(), now, "fechaSalida");

        visita.setEstadoVisita(fuera);
        visita.setFechaSalida(now);
        visita.setPuntoAccesoSalida(point);
        visitaPort.save(visita);

        Persona person = visita.getPersona();
        eventPublisher.publicar(AccesoEvento.builder()
                .tipo("CHECK_OUT")
                .visitaId(visita.getId())
                .visita(visita)
                .persona(person)
                .mensaje("Salida registrada para " + person.getNombre())
                .estadoVisita("Fuera")
                .build());

        return AccesoResponseDto.builder()
                .exito(true)
                .mensaje("Salida registrada.")
                .visitaId(visita.getId())
                .estadoVisita("Fuera")
                .personaNombre(person.getNombre())
                .documentoIdentidad(person.getDocumentoIdentidad())
                .tipoPersona(person.getTipoPersona())
                .urlFoto(person.getUrlFoto())
                .build();
    }

    private Visita construirVisita(TipoFlujoAcceso tipoFlujo, Persona persona, Usuario anfitrion,
                                   Usuario registradoPor, PuntoAcceso puntoEntrada,
                                   Empresa empresaDestino, AccesoRequestDto dto) {
        Visita.VisitaBuilder builder = Visita.builder()
                .persona(persona)
                .empresaDestino(empresaDestino != null ? empresaDestino : persona.getEmpresa())
                .anfitrion(anfitrion)
                .registradoPor(registradoPor)
                .puntoAccesoEntrada(puntoEntrada)
                .vehiculoPlaca(dto != null && dto.getVehiculoPlaca() != null ? dto.getVehiculoPlaca() : null)
                .motivoVisita(dto != null && dto.getMotivoVisita() != null && !dto.getMotivoVisita().isBlank()
                        ? dto.getMotivoVisita().trim() : null)
                .observaciones(dto != null && dto.getObservaciones() != null && !dto.getObservaciones().isBlank()
                        ? dto.getObservaciones().trim() : null);

        String shortCode = UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        switch (tipoFlujo) {
            case INVITADO_PRE_REGISTRADO -> builder
                    .estadoVisita(requireEstado("Aprobado"))
                    .esPaseTemporal(false)
                    .codigoPase(dto != null && dto.getCodigoPase() != null && !dto.getCodigoPase().isBlank()
                            ? dto.getCodigoPase().trim() : "PRE-" + shortCode)
                    .fechaProgramada(LocalDateTime.now());
            case INVITADO_NO_ANUNCIADO -> builder
                    .estadoVisita(requireEstado("Pendiente de Aprobacion"))
                    .esPaseTemporal(false)
                    .codigoPase("NOA-" + shortCode)
                    .fechaProgramada(LocalDateTime.now());
            case CARNET_OLVIDADO -> builder
                    .estadoVisita(requireEstado("Pendiente de Aprobacion por Olvido"))
                    .esPaseTemporal(true)
                    .codigoPase("TMP-" + shortCode)
                    .fechaProgramada(LocalDateTime.now())
                    .motivoVisita("Olvido de Carnet Físico - Solicitud de Pase Temporal");
            case SALIDA_OLVIDADA -> builder
                    .estadoVisita(requireEstado("Dentro"))
                    .esPaseTemporal(false)
                    .codigoPase("REG-" + shortCode)
                    .fechaEntrada(LocalDateTime.now())
                    .observaciones("Ingreso regularizado tras cierre automático de salida olvidada previa");
            case TRABAJADOR_REGULAR -> builder
                    .estadoVisita(requireEstado("Dentro"))
                    .esPaseTemporal(false)
                    .codigoPase("TRB-" + shortCode)
                    .fechaEntrada(LocalDateTime.now())
                    .motivoVisita("Jornada Laboral Regular");
        }
        return builder.build();
    }

    private VisitaEstado requireEstado(String nombreEstado) {
        return catalogoPort.findVisitaEstadoByNombre(nombreEstado)
                .orElseThrow(() -> new DomainException("Estado de visita no configurado en la BD: " + nombreEstado));
    }

    private static AccesoResponseDto verificarRestriccionAcceso(Persona persona) {
        if (persona.getEstadoAcceso() == null
                || !"Activo".equalsIgnoreCase(persona.getEstadoAcceso().getNombreEstado())) {
            return AccesoResponseDto.builder()
                    .exito(false)
                    .mensaje("ACCESO DENEGADO: La persona tiene restricción de seguridad: "
                            + (persona.getMotivoRestriccion() == null ? "Sin motivo detallado" : persona.getMotivoRestriccion()))
                    .personaNombre(persona.getNombre())
                    .documentoIdentidad(persona.getDocumentoIdentidad())
                    .urlFoto(persona.getUrlFoto())
                    .build();
        }
        return null;
    }

    private static String sanitizePlaca(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (!PLACA_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException("vehiculoPlaca",
                    "La placa del vehículo solo admite letras, números o guion (3 a 15 caracteres, ej. ABC-123).");
        }
        return trimmed;
    }
}
