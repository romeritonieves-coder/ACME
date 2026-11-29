package com.acme.sica.application.service;

import com.acme.sica.domain.exception.ValidationException;
import com.acme.sica.domain.port.in.UsuarioUseCase;
import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.domain.port.out.EmpresaRepositoryPort;
import com.acme.sica.domain.port.out.UsuarioRepositoryPort;
import com.acme.sica.domain.validation.InputValidator;
import com.acme.sica.model.Empresa;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;
import org.mindrot.jbcrypt.BCrypt;

import java.util.List;

/**
 * Servicio de aplicación hexagonal para administración de Usuarios corporativos,
 * credenciales biométricas y tarjetas RFID sobre puertos de salida.
 */
public final class UsuarioApplicationService implements UsuarioUseCase {
    private static final int MIN_PASSWORD_LEN = 6;
    private static final int MAX_PASSWORD_LEN = 72;

    private final UsuarioRepositoryPort usuarioPort;
    private final CatalogoRepositoryPort catalogoPort;
    private final EmpresaRepositoryPort empresaPort;
    private final PortAuditedOperationExecutor operations;

    public UsuarioApplicationService(UsuarioRepositoryPort usuarioPort,
                                     CatalogoRepositoryPort catalogoPort,
                                     EmpresaRepositoryPort empresaPort,
                                     PortAuditedOperationExecutor operations) {
        this.usuarioPort = usuarioPort;
        this.catalogoPort = catalogoPort;
        this.empresaPort = empresaPort;
        this.operations = operations;
    }

    @Override
    public List<Usuario> listar() {
        return operations.execute("USUARIOS_VER", "CONSULTAR_USUARIOS", "usuarios", null,
                usuarioPort::findAll);
    }

    @Override
    public List<Rol> listarRoles() {
        return operations.execute("USUARIOS_VER", "CONSULTAR_ROLES", "roles", null,
                catalogoPort::findAllRoles);
    }

    @Override
    public List<Empresa> listarEmpresas() {
        return operations.execute("USUARIOS_VER", "CONSULTAR_EMPRESAS_USUARIOS", "empresas", null,
                empresaPort::findByEstaActivaTrue);
    }

    @Override
    public Usuario crear(Usuario usuario, String passwordPlano) {
        return operations.execute("USUARIOS_CREAR", "CREAR_USUARIO", "usuarios", null, () -> {
            if (usuario == null) {
                throw new ValidationException("Los datos del usuario son obligatorios.");
            }
            String nombre = InputValidator.validateNombre(usuario.getNombre(), "nombre", "Nombre completo", 3, 100);
            String email = InputValidator.validateEmail(usuario.getEmail(), "email");
            validatePassword(passwordPlano, true);

            if (usuario.getRol() == null || usuario.getRol().getId() == null) {
                throw new ValidationException("rol", "Debe seleccionar un rol válido para el usuario.");
            }
            Integer rolId = InputValidator.validatePositiveId(usuario.getRol().getId(), "rol", "ID de rol", true);

            if (usuarioPort.findByEmail(email).isPresent()) {
                throw new ValidationException("email", "Ya existe un usuario registrado con el correo '" + email + "'.");
            }
            String rfid = InputValidator.validateOptionalRfid(usuario.getCodigoTarjetaRfid(), "rfid");
            validateUniqueRfid(rfid, null);

            Rol role = catalogoPort.findRolById(rolId)
                    .orElseThrow(() -> new ValidationException("rol", "No existe un rol registrado con el ID " + rolId + "."));
            Empresa company = loadCompany(usuario.getEmpresa());
            if ("Funcionario de Empresa".equalsIgnoreCase(role.getNombreRol()) && company == null) {
                throw new ValidationException("empresa",
                        "El rol 'Funcionario de Empresa' requiere seleccionar una empresa asociada.");
            }

            usuario.setNombre(nombre);
            usuario.setEmail(email);
            usuario.setCodigoTarjetaRfid(rfid);
            usuario.setRol(role);
            usuario.setEmpresa(company);
            usuario.setPassword(BCrypt.hashpw(passwordPlano, BCrypt.gensalt(12)));
            usuario.setEstaActivo(true);
            usuario.setIntentosFallidos(0);
            usuario.setHuellaHabilitada(Boolean.TRUE.equals(usuario.getHuellaHabilitada()));
            usuario.setRostroHabilitado(Boolean.TRUE.equals(usuario.getRostroHabilitado()));
            return usuarioPort.save(usuario);
        });
    }

    @Override
    public Usuario actualizar(Usuario cambios, String nuevaPassword) {
        Integer rawId = cambios == null ? null : cambios.getId();
        return operations.execute("USUARIOS_EDITAR", "ACTUALIZAR_USUARIO", "usuarios", rawId, () -> {
            if (cambios == null) {
                throw new ValidationException("Los datos del usuario son obligatorios.");
            }
            Integer validId = InputValidator.validatePositiveId(cambios.getId(), "id", "ID de usuario", true);
            Usuario user = usuarioPort.findById(validId)
                    .orElseThrow(() -> new ValidationException("id",
                            "No existe un usuario registrado con el ID " + validId + "."));

            if (cambios.getNombre() != null && !cambios.getNombre().isBlank()) {
                user.setNombre(InputValidator.validateNombre(cambios.getNombre(), "nombre", "Nombre completo", 3, 100));
            }
            if (cambios.getEmail() != null && !cambios.getEmail().isBlank()) {
                String email = InputValidator.validateEmail(cambios.getEmail(), "email");
                usuarioPort.findByEmail(email)
                        .filter(other -> !other.getId().equals(user.getId()))
                        .ifPresent(other -> {
                            throw new ValidationException("email", "El correo '" + email + "' ya está en uso por otro usuario.");
                        });
                user.setEmail(email);
            }

            String rfid = InputValidator.validateOptionalRfid(cambios.getCodigoTarjetaRfid(), "rfid");
            validateUniqueRfid(rfid, user.getId());

            if (cambios.getRol() != null && cambios.getRol().getId() != null) {
                Integer rolId = InputValidator.validatePositiveId(cambios.getRol().getId(), "rol", "ID de rol", true);
                user.setRol(catalogoPort.findRolById(rolId)
                        .orElseThrow(() -> new ValidationException("rol", "No existe un rol con el ID " + rolId + ".")));
            }
            user.setEmpresa(loadCompany(cambios.getEmpresa()));
            user.setCodigoTarjetaRfid(rfid);
            user.setHuellaHabilitada(Boolean.TRUE.equals(cambios.getHuellaHabilitada()));
            user.setHuellaToken(cambios.getHuellaToken());
            user.setRostroHabilitado(Boolean.TRUE.equals(cambios.getRostroHabilitado()));
            user.setRostroToken(cambios.getRostroToken());

            if (cambios.getEstaActivo() != null) {
                user.setEstaActivo(cambios.getEstaActivo());
            }
            if (nuevaPassword != null && !nuevaPassword.isBlank()) {
                validatePassword(nuevaPassword, false);
                user.setPassword(BCrypt.hashpw(nuevaPassword, BCrypt.gensalt(12)));
                user.setIntentosFallidos(0);
            }
            if ("Funcionario de Empresa".equalsIgnoreCase(user.getRol().getNombreRol()) && user.getEmpresa() == null) {
                throw new ValidationException("empresa",
                        "El rol 'Funcionario de Empresa' requiere seleccionar una empresa asociada.");
            }
            return usuarioPort.save(user);
        });
    }

    @Override
    public void desactivar(Integer id) {
        Integer validId = InputValidator.validatePositiveId(id, "id", "ID de usuario", true);
        operations.execute("USUARIOS_ELIMINAR", "DESACTIVAR_USUARIO", "usuarios", validId, () -> {
            Usuario user = usuarioPort.findById(validId)
                    .orElseThrow(() -> new ValidationException("id",
                            "No existe un usuario registrado con el ID " + validId + "."));
            user.setEstaActivo(false);
            usuarioPort.save(user);
        });
    }

    @Override
    public void activar(Integer id) {
        Integer validId = InputValidator.validatePositiveId(id, "id", "ID de usuario", true);
        operations.execute("USUARIOS_EDITAR", "ACTIVAR_USUARIO", "usuarios", validId, () -> {
            Usuario user = usuarioPort.findById(validId)
                    .orElseThrow(() -> new ValidationException("id",
                            "No existe un usuario registrado con el ID " + validId + "."));
            user.setEstaActivo(true);
            user.setIntentosFallidos(0);
            usuarioPort.save(user);
        });
    }

    @Override
    public void desbloquear(Integer id) {
        Integer validId = InputValidator.validatePositiveId(id, "id", "ID de usuario", true);
        operations.execute("USUARIOS_EDITAR", "DESBLOQUEAR_USUARIO", "usuarios", validId, () -> {
            Usuario user = usuarioPort.findById(validId)
                    .orElseThrow(() -> new ValidationException("id",
                            "No existe un usuario registrado con el ID " + validId + "."));
            user.setIntentosFallidos(0);
            user.setEstaActivo(true);
            usuarioPort.save(user);
        });
    }

    private void validatePassword(String passwordPlano, boolean required) {
        if (passwordPlano == null || passwordPlano.isBlank()) {
            if (required) {
                throw new ValidationException("password", "El campo Contraseña es obligatorio.");
            }
            return;
        }
        if (passwordPlano.length() < MIN_PASSWORD_LEN || passwordPlano.length() > MAX_PASSWORD_LEN) {
            throw new ValidationException("password",
                    "La contraseña debe tener entre " + MIN_PASSWORD_LEN + " y " + MAX_PASSWORD_LEN + " caracteres.");
        }
    }

    private void validateUniqueRfid(String rfid, Integer currentUserId) {
        if (rfid == null || rfid.isBlank()) {
            return;
        }
        usuarioPort.findByCodigoTarjetaRfid(rfid)
                .filter(other -> currentUserId == null || !other.getId().equals(currentUserId))
                .ifPresent(other -> {
                    throw new ValidationException("rfid",
                            "La tarjeta RFID '" + rfid + "' ya pertenece a " + other.getNombre() + ".");
                });
    }

    private Empresa loadCompany(Empresa company) {
        if (company == null || company.getId() == null) {
            return null;
        }
        Integer empresaId = InputValidator.validatePositiveId(company.getId(), "empresa", "ID de empresa", true);
        return empresaPort.findById(empresaId)
                .orElseThrow(() -> new ValidationException("empresa",
                        "No existe una empresa registrada con el ID " + empresaId + "."));
    }
}
