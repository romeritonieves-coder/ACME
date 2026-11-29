package com.acme.sica.application.service;

import com.acme.sica.domain.exception.DomainException;
import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.port.in.PersonaUseCase;
import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.domain.port.out.EmpresaRepositoryPort;
import com.acme.sica.domain.port.out.PersonaRepositoryPort;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.dto.PersonaDto;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Persona;
import com.acme.sica.model.PersonaEstadoAcceso;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.SessionManager;

import java.util.List;
import java.util.Optional;

/**
 * Servicio de aplicación hexagonal para gestión de Personas con validación estricta
 * de documentos numéricos, teléfonos, empresas, tipos y estados de acceso.
 */
public final class PersonaApplicationService implements PersonaUseCase {
    private final PersonaRepositoryPort personaPort;
    private final CatalogoRepositoryPort catalogoPort;
    private final EmpresaRepositoryPort empresaPort;
    private final PortAuditedOperationExecutor operations;
    private final SessionManager sessionManager;

    public PersonaApplicationService(PersonaRepositoryPort personaPort,
                                     CatalogoRepositoryPort catalogoPort,
                                     EmpresaRepositoryPort empresaPort,
                                     PortAuditedOperationExecutor operations) {
        this(personaPort, catalogoPort, empresaPort, operations, SessionManager.getInstance());
    }

    public PersonaApplicationService(PersonaRepositoryPort personaPort,
                                     CatalogoRepositoryPort catalogoPort,
                                     EmpresaRepositoryPort empresaPort,
                                     PortAuditedOperationExecutor operations,
                                     SessionManager sessionManager) {
        this.personaPort = personaPort;
        this.catalogoPort = catalogoPort;
        this.empresaPort = empresaPort;
        this.operations = operations;
        this.sessionManager = sessionManager;
    }

    @Override
    public Optional<PersonaDto> buscarPorDocumento(String documento) {
        ensureCanSearchPeople();
        String doc = InputValidator.validateDocumentoIdentidad(documento, "documento");
        return personaPort.findByDocumentoIdentidad(doc).map(this::mapToDto);
    }

    @Override
    public Optional<PersonaDto> buscarPorTarjetaRfidODocumento(String codigoTarjeta) {
        ensureCanSearchPeople();
        if (codigoTarjeta == null || codigoTarjeta.isBlank()) {
            return Optional.empty();
        }
        String clean = codigoTarjeta.trim();
        Optional<Persona> byRfid = personaPort.findByCodigoTarjetaRfid(clean);
        if (byRfid.isPresent()) {
            return byRfid.map(this::mapToDto);
        }
        return personaPort.findByDocumentoIdentidad(clean).map(this::mapToDto);
    }

    @Override
    public List<PersonaDto> listarConTarjetaRfid() {
        ensureCanSearchPeople();
        return personaPort.findWithTarjetaRfid().stream().map(this::mapToDto).toList();
    }

    @Override
    public List<PersonaDto> buscarPersonas(String query) {
        ensureCanSearchPeople();
        if (query != null && query.trim().length() > 100) {
            throw new ValidationException("busqueda",
                    "El texto de búsqueda no puede exceder 100 caracteres.");
        }
        List<Persona> people = query == null || query.isBlank()
                ? personaPort.findAll() : personaPort.buscarPorNombreODocumento(query.trim());
        return people.stream().map(this::mapToDto).toList();
    }

    @Override
    public PersonaDto cambiarEstadoAcceso(Integer personaId, String nuevoEstado,
                                          String motivoRestriccion, Usuario operador) {
        Integer validId = InputValidator.validatePositiveId(personaId, "id", "ID de persona", true);
        if (nuevoEstado == null || nuevoEstado.isBlank()) {
            throw new ValidationException("estadoAcceso", "Debe seleccionar un estado de acceso válido.");
        }
        String cleanReason = motivoRestriccion == null || motivoRestriccion.isBlank()
                ? null : motivoRestriccion.trim();
        if (cleanReason != null && cleanReason.length() > 500) {
            throw new ValidationException("motivoRestriccion",
                    "El motivo de restricción no puede exceder 500 caracteres.");
        }
        return operations.executeAs(operador, "USUARIOS_EDITAR", "CAMBIO_ESTADO_ACCESO", "personas", validId, () -> {
            Persona person = personaPort.findById(validId)
                    .orElseThrow(() -> new ValidationException("id",
                            "No existe una persona registrada con el ID " + validId + "."));
            PersonaEstadoAcceso state = catalogoPort.findPersonaEstadoByNombre(nuevoEstado.trim())
                    .orElseThrow(() -> new ValidationException("estadoAcceso",
                            "El estado de acceso '" + nuevoEstado.trim() + "' no existe en el catálogo."));
            person.setEstadoAcceso(state);
            person.setMotivoRestriccion(cleanReason);
            return mapToDto(personaPort.save(person));
        });
    }

    @Override
    public PersonaDto registrarPersona(PersonaDto dto, Usuario operador) {
        return operations.executeAs(operador, "USUARIOS_CREAR", "CREAR_PERSONA", "personas", null, () -> {
            if (dto == null) {
                throw new ValidationException("Los datos de la persona son obligatorios.");
            }
            String nombre = InputValidator.validateNombre(dto.getNombre(), "nombre", "Nombre completo", 3, 100);
            String documento = InputValidator.validateDocumentoIdentidad(dto.getDocumentoIdentidad(), "documento");
            String tipo = InputValidator.validateTipoPersona(dto.getTipoPersona(), "tipoPersona");
            String telefono = InputValidator.validateTelefono(dto.getTelefono(), "telefono", false);
            String urlFoto = InputValidator.validateOptionalFotoRef(dto.getUrlFoto(), "urlFoto");
            String descripcion = InputValidator.validateOptionalDescripcion(dto.getDescripcion(), "descripcion");
            String rfid = InputValidator.validateOptionalRfid(dto.getCodigoTarjetaRfid(), "rfid");
            Integer empresaId = InputValidator.validatePositiveId(dto.getEmpresaId(), "empresaId", "Empresa", false);

            personaPort.findByDocumentoIdentidad(documento).ifPresent(existing -> {
                throw new ValidationException("documento",
                        "Ya existe una persona registrada con el documento " + documento + ".");
            });

            PersonaEstadoAcceso active = catalogoPort.findPersonaEstadoByNombre("Activo")
                    .orElseThrow(() -> new DomainException("El estado 'Activo' no existe en la base de datos."));
            Empresa company = empresaId == null ? null
                    : empresaPort.findById(empresaId)
                    .orElseThrow(() -> new ValidationException("empresaId",
                            "No existe una empresa activa con el ID " + empresaId + "."));

            Persona person = Persona.builder()
                    .nombre(nombre)
                    .documentoIdentidad(documento)
                    .codigoTarjetaRfid(rfid)
                    .empresa(company)
                    .tipoPersona(tipo)
                    .estadoAcceso(active)
                    .telefono(telefono)
                    .urlFoto(urlFoto)
                    .descripcion(descripcion)
                    .build();
            return mapToDto(personaPort.save(person));
        });
    }

    @Override
    public PersonaDto actualizarPersona(PersonaDto dto, Usuario operador) {
        Integer rawId = dto == null ? null : dto.getId();
        return operations.executeAs(operador, "USUARIOS_EDITAR", "ACTUALIZAR_PERSONA", "personas", rawId, () -> {
            if (dto == null) {
                throw new ValidationException("Los datos de la persona son obligatorios.");
            }
            Integer validId = InputValidator.validatePositiveId(dto.getId(), "id", "ID de persona", true);
            Persona person = personaPort.findById(validId)
                    .orElseThrow(() -> new ValidationException("id",
                            "No existe una persona registrada con el ID " + validId + "."));

            String nombre = InputValidator.validateNombre(dto.getNombre(), "nombre", "Nombre completo", 3, 100);
            String documento = InputValidator.validateDocumentoIdentidad(dto.getDocumentoIdentidad(), "documento");
            String tipo = InputValidator.validateTipoPersona(dto.getTipoPersona(), "tipoPersona");
            String telefono = InputValidator.validateTelefono(dto.getTelefono(), "telefono", false);
            String urlFoto = InputValidator.validateOptionalFotoRef(dto.getUrlFoto(), "urlFoto");
            String descripcion = InputValidator.validateOptionalDescripcion(dto.getDescripcion(), "descripcion");
            Integer empresaId = InputValidator.validatePositiveId(dto.getEmpresaId(), "empresaId", "Empresa", false);

            personaPort.findByDocumentoIdentidad(documento)
                    .filter(existing -> !existing.getId().equals(validId))
                    .ifPresent(existing -> {
                        throw new ValidationException("documento",
                                "El documento " + documento + " ya pertenece a otra persona registrada.");
                    });

            Empresa company = empresaId == null ? null
                    : empresaPort.findById(empresaId)
                    .orElseThrow(() -> new ValidationException("empresaId",
                            "No existe una empresa registrada con el ID " + empresaId + "."));

            person.setNombre(nombre);
            person.setDocumentoIdentidad(documento);
            person.setEmpresa(company);
            person.setTipoPersona(tipo);
            person.setTelefono(telefono);
            person.setUrlFoto(urlFoto);
            person.setDescripcion(descripcion);
            if (dto.getCodigoTarjetaRfid() != null) {
                person.setCodigoTarjetaRfid(InputValidator.validateOptionalRfid(dto.getCodigoTarjetaRfid(), "rfid"));
            }
            return mapToDto(personaPort.save(person));
        });
    }

    @Override
    public void eliminarPersona(Integer personaId, Usuario operador) {
        Integer validId = InputValidator.validatePositiveId(personaId, "id", "ID de persona", true);
        operations.executeAs(operador, "USUARIOS_ELIMINAR", "ELIMINAR_PERSONA", "personas", validId, () -> {
            if (personaPort.findById(validId).isEmpty()) {
                throw new ValidationException("id",
                        "No existe una persona registrada con el ID " + validId + ".");
            }
            personaPort.deleteById(validId);
        });
    }

    public PersonaDto mapToDto(Persona person) {
        return PersonaDto.builder()
                .id(person.getId())
                .nombre(person.getNombre())
                .documentoIdentidad(person.getDocumentoIdentidad())
                .codigoTarjetaRfid(person.getCodigoTarjetaRfid())
                .tipoPersona(person.getTipoPersona())
                .empresaId(person.getEmpresa() == null ? null : person.getEmpresa().getId())
                .empresaNombre(person.getEmpresa() == null ? "Sin empresa asignada" : person.getEmpresa().getNombre())
                .estadoAccesoId(person.getEstadoAcceso() == null ? null : person.getEstadoAcceso().getId())
                .estadoAccesoNombre(person.getEstadoAcceso() == null
                        ? "Desconocido" : person.getEstadoAcceso().getNombreEstado())
                .motivoRestriccion(person.getMotivoRestriccion())
                .telefono(person.getTelefono())
                .urlFoto(person.getUrlFoto())
                .descripcion(person.getDescripcion())
                .activo(person.getEstadoAcceso() != null
                        && "Activo".equalsIgnoreCase(person.getEstadoAcceso().getNombreEstado()))
                .build();
    }

    private void ensureCanSearchPeople() {
        if (!sessionManager.hasPermission("USUARIOS_VER")
                && !sessionManager.hasPermission("ACCESO_CHECKIN")
                && !sessionManager.hasPermission("ACCESO_SOLICITAR")) {
            throw new SecurityException("No tiene permiso para buscar personas.");
        }
    }
}
