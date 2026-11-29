package com.acme.sica.application.service;

import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.port.in.IncidenteUseCase;
import com.acme.sica.domain.port.out.AccessEventPublisherPort;
import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.domain.port.out.IncidenteRepositoryPort;
import com.acme.sica.domain.port.out.VisitaRepositoryPort;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.IncidenteDto;
import com.acme.sica.model.Incidente;
import com.acme.sica.model.PuntoAcceso;
import com.acme.sica.model.Usuario;
import com.acme.sica.model.Visita;
import com.acme.sica.pattern.observer.AccesoEvento;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Servicio de aplicación hexagonal para Incidentes de seguridad con validación estricta
 * de IDs numéricos de visita/punto de acceso, severidad, descripción y estado.
 */
public final class IncidenteApplicationService implements IncidenteUseCase {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final IncidenteRepositoryPort incidentePort;
    private final VisitaRepositoryPort visitaPort;
    private final CatalogoRepositoryPort catalogoPort;
    private final AccessEventPublisherPort eventPublisher;
    private final PortAuditedOperationExecutor operations;

    public IncidenteApplicationService(IncidenteRepositoryPort incidentePort,
                                       VisitaRepositoryPort visitaPort,
                                       CatalogoRepositoryPort catalogoPort,
                                       AccessEventPublisherPort eventPublisher,
                                       PortAuditedOperationExecutor operations) {
        this.incidentePort = incidentePort;
        this.visitaPort = visitaPort;
        this.catalogoPort = catalogoPort;
        this.eventPublisher = eventPublisher;
        this.operations = operations;
    }

    @Override
    public List<IncidenteDto> listarTodos() {
        return operations.execute("INCIDENTES_VER", "CONSULTAR_INCIDENTES", "incidentes", null,
                () -> incidentePort.findAllByOrderByFechaDesc().stream().map(this::mapToDto).toList());
    }

    @Override
    public IncidenteDto registrarIncidente(IncidenteDto dto, Usuario usuarioOperador) {
        return operations.executeAs(usuarioOperador, "INCIDENTES_REGISTRAR", "REGISTRAR_INCIDENTE", "incidentes",
                dto == null ? null : dto.getId(), () -> {
            if (dto == null) {
                throw new ValidationException("Los datos del incidente son obligatorios.");
            }
            Integer visitaId = InputValidator.validatePositiveId(dto.getVisitaId(), "visitaId", "ID de visita", true);
            Integer puntoId = InputValidator.validatePositiveId(
                    dto.getPuntoAccesoId(), "puntoAccesoId", "ID de punto de acceso", false);
            String severidad = InputValidator.validateSeveridad(dto.getSeveridad(), "severidad");

            if (dto.getDescripcion() == null || dto.getDescripcion().isBlank()) {
                throw new ValidationException("descripcion", "La descripción del incidente es obligatoria.");
            }
            String descripcion = dto.getDescripcion().trim();
            if (descripcion.length() < 5 || descripcion.length() > 1000) {
                throw new ValidationException("descripcion",
                        "La descripción del incidente debe tener entre 5 y 1000 caracteres.");
            }
            String acciones = dto.getAccionesTomadas() == null || dto.getAccionesTomadas().isBlank()
                    ? null : dto.getAccionesTomadas().trim();
            if (acciones != null && acciones.length() > 1000) {
                throw new ValidationException("accionesTomadas",
                        "Las acciones tomadas no pueden exceder 1000 caracteres.");
            }

            Visita visit = visitaPort.findById(visitaId)
                    .orElseThrow(() -> new ValidationException("visitaId",
                            "No existe una visita registrada con el ID " + visitaId + "."));
            PuntoAcceso point = puntoId == null ? null
                    : catalogoPort.findPuntoAccesoById(puntoId)
                    .orElseThrow(() -> new ValidationException("puntoAccesoId",
                            "No existe un punto de acceso registrado con el ID " + puntoId + "."));

            Incidente incident = incidentePort.save(Incidente.builder()
                    .visita(visit)
                    .reportadoPor(usuarioOperador)
                    .puntoAcceso(point)
                    .fecha(LocalDateTime.now())
                    .severidad(severidad)
                    .estado("Abierto")
                    .descripcion(descripcion)
                    .accionesTomadas(acciones)
                    .build());

            eventPublisher.publicar(AccesoEvento.builder()
                    .tipo("ALERTA_SEGURIDAD")
                    .visitaId(visit.getId())
                    .visita(visit)
                    .persona(visit.getPersona())
                    .mensaje("Incidente " + incident.getId() + ": " + incident.getDescripcion())
                    .build());
            return mapToDto(incident);
        });
    }

    @Override
    public IncidenteDto actualizarEstado(Integer incidenteId, String nuevoEstado,
                                         String accionesTomadas, Usuario usuarioOperador) {
        Integer validId = InputValidator.validatePositiveId(incidenteId, "incidenteId", "ID de incidente", true);
        String estadoValido = InputValidator.validateEstadoIncidente(nuevoEstado, "estado");
        String acciones = accionesTomadas == null || accionesTomadas.isBlank() ? null : accionesTomadas.trim();
        if (acciones != null && acciones.length() > 1000) {
            throw new ValidationException("accionesTomadas",
                    "Las acciones tomadas no pueden exceder 1000 caracteres.");
        }

        return operations.executeAs(usuarioOperador, "INCIDENTES_GESTIONAR", "ACTUALIZAR_INCIDENTE", "incidentes",
                validId, () -> {
            Incidente incident = incidentePort.findById(validId)
                    .orElseThrow(() -> new ValidationException("incidenteId",
                            "No existe un incidente registrado con el ID " + validId + "."));
            incident.setEstado(estadoValido);
            if (acciones != null) {
                incident.setAccionesTomadas(acciones);
            }
            return mapToDto(incidentePort.save(incident));
        });
    }

    @Override
    public void eliminarIncidente(Integer incidenteId, Usuario usuarioOperador) {
        Integer validId = InputValidator.validatePositiveId(incidenteId, "incidenteId", "ID de incidente", true);
        operations.executeAs(usuarioOperador, "INCIDENTES_GESTIONAR", "ELIMINAR_INCIDENTE", "incidentes", validId, () -> {
            if (incidentePort.findById(validId).isEmpty()) {
                throw new ValidationException("incidenteId",
                        "No existe un incidente registrado con el ID " + validId + ".");
            }
            incidentePort.deleteById(validId);
        });
    }

    private IncidenteDto mapToDto(Incidente incident) {
        Visita visit = incident.getVisita();
        return IncidenteDto.builder()
                .id(incident.getId())
                .visitaId(visit == null ? null : visit.getId())
                .puntoAccesoId(incident.getPuntoAcceso() == null ? null : incident.getPuntoAcceso().getId())
                .severidad(incident.getSeveridad())
                .estado(incident.getEstado())
                .descripcion(incident.getDescripcion())
                .accionesTomadas(incident.getAccionesTomadas())
                .reportadoPorNombre(incident.getReportadoPor() == null ? "N/A" : incident.getReportadoPor().getNombre())
                .fecha(incident.getFecha() == null ? "N/A" : incident.getFecha().format(FORMATTER))
                .build();
    }
}
