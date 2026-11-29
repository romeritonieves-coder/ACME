package com.acme.sica.application.service;

import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.port.in.EmpresaUseCase;
import com.acme.sica.domain.port.out.EmpresaRepositoryPort;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.model.Empresa;

import java.util.List;

/**
 * Servicio de aplicación hexagonal para Empresas del complejo ACME con validación estricta
 * de NIT, teléfono, razón social e identificadores.
 */
public final class EmpresaApplicationService implements EmpresaUseCase {
    private final EmpresaRepositoryPort empresaPort;
    private final PortAuditedOperationExecutor operations;

    public EmpresaApplicationService(EmpresaRepositoryPort empresaPort,
                                     PortAuditedOperationExecutor operations) {
        this.empresaPort = empresaPort;
        this.operations = operations;
    }

    @Override
    public List<Empresa> listar() {
        return operations.execute("USUARIOS_VER", "CONSULTAR_EMPRESAS", "empresas", null,
                empresaPort::findAll);
    }

    @Override
    public Empresa crear(Empresa empresa) {
        return operations.execute("USUARIOS_CREAR", "CREAR_EMPRESA", "empresas", null, () -> {
            Empresa sanitized = validateAndNormalize(empresa, false);
            return empresaPort.save(sanitized);
        });
    }

    @Override
    public Empresa actualizar(Empresa empresa) {
        Integer id = empresa == null ? null : empresa.getId();
        return operations.execute("USUARIOS_EDITAR", "ACTUALIZAR_EMPRESA", "empresas", id, () -> {
            Empresa sanitized = validateAndNormalize(empresa, true);
            if (empresaPort.findById(sanitized.getId()).isEmpty()) {
                throw new ValidationException("id", "No existe una empresa registrada con el ID " + sanitized.getId() + ".");
            }
            return empresaPort.save(sanitized);
        });
    }

    @Override
    public void eliminar(Integer empresaId) {
        Integer validId = InputValidator.validatePositiveId(empresaId, "id", "ID de empresa", true);
        operations.execute("USUARIOS_ELIMINAR", "ELIMINAR_EMPRESA", "empresas", validId, () -> {
            if (empresaPort.findById(validId).isEmpty()) {
                throw new ValidationException("id", "No existe una empresa registrada con el ID " + validId + ".");
            }
            empresaPort.deleteById(validId);
        });
    }

    private Empresa validateAndNormalize(Empresa raw, boolean requireId) {
        if (raw == null) {
            throw new ValidationException("Los datos de la empresa son obligatorios.");
        }
        Integer id = InputValidator.validatePositiveId(raw.getId(), "id", "ID de empresa", requireId);
        String nombre = InputValidator.validateNombre(raw.getNombre(), "nombre", "Razón social / Nombre", 2, 100);
        String nit = InputValidator.validateNit(raw.getNit(), "nit");
        String ubicacion = raw.getUbicacion() == null || raw.getUbicacion().isBlank()
                ? null : raw.getUbicacion().trim();
        if (ubicacion != null && ubicacion.length() > 100) {
            throw new ValidationException("ubicacion", "La ubicación no puede superar 100 caracteres.");
        }
        String contacto = InputValidator.validateOptionalContacto(
                raw.getContactoPrincipal(), "contacto", "Contacto principal");
        String telefono = InputValidator.validateTelefono(raw.getTelefono(), "telefono", false);

        empresaPort.findByNombre(nombre)
                .filter(existing -> id == null || !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ValidationException("nombre", "Ya existe una empresa registrada con el nombre '" + nombre + "'.");
                });

        empresaPort.findByNit(nit)
                .filter(existing -> id == null || !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ValidationException("nit", "Ya existe una empresa registrada con el NIT '" + nit + "'.");
                });

        return Empresa.builder()
                .id(id)
                .nombre(nombre)
                .nit(nit)
                .ubicacion(ubicacion)
                .contactoPrincipal(contacto)
                .telefono(telefono)
                .estaActiva(raw.getEstaActiva() == null || raw.getEstaActiva())
                .build();
    }
}
