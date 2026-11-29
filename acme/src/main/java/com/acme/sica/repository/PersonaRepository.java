package com.acme.sica.repository;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.Persona;
import com.acme.sica.model.PersonaEstadoAcceso;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class PersonaRepository extends JdbcRepositorySupport {
    private static final String SELECT = """
            SELECT p.*,
                   e.id AS empresa_id_ref, e.nombre AS empresa_nombre, e.nit AS empresa_nit,
                   e.ubicacion AS empresa_ubicacion, e.contacto_principal AS empresa_contacto,
                   e.telefono AS empresa_telefono, e.esta_activa AS empresa_activa,
                   s.id AS estado_id, s.nombre_estado AS estado_nombre
            FROM personas p
            LEFT JOIN empresas e ON e.id = p.empresa_id
            JOIN persona_estados_acceso s ON s.id = p.estado_acceso_id
            """;

    public Optional<Persona> findById(Integer id) {
        return queryOne(SELECT + " WHERE p.id = ?", this::map, id);
    }

    public Optional<Persona> findByDocumentoIdentidad(String documentoIdentidad) {
        return queryOne(SELECT + " WHERE p.documento_identidad = ?", this::map, documentoIdentidad);
    }

    public Optional<Persona> findByCodigoTarjetaRfid(String codigoTarjetaRfid) {
        if (codigoTarjetaRfid == null || codigoTarjetaRfid.isBlank()) {
            return Optional.empty();
        }
        try {
            return queryOne(SELECT + " WHERE UPPER(p.codigo_tarjeta_rfid) = UPPER(?)",
                    this::map, codigoTarjetaRfid.trim());
        } catch (RuntimeException ignored) {
            // Compatibilidad si una base antigua aún no agregó codigo_tarjeta_rfid en personas
            return Optional.empty();
        }
    }

    public List<Persona> findWithTarjetaRfid() {
        try {
            return query(SELECT + """
                     WHERE p.codigo_tarjeta_rfid IS NOT NULL
                       AND p.codigo_tarjeta_rfid <> ''
                     ORDER BY p.nombre
                    """, this::map);
        } catch (RuntimeException ignored) {
            return List.of();
        }
    }

    public List<Persona> findByEmpresaId(Integer empresaId) {
        return query(SELECT + " WHERE p.empresa_id = ? ORDER BY p.nombre", this::map, empresaId);
    }

    public List<Persona> findByTipoPersona(String tipoPersona) {
        return query(SELECT + " WHERE p.tipo_persona = ? ORDER BY p.nombre", this::map, tipoPersona);
    }

    public List<Persona> buscarPorNombreODocumento(String query) {
        String filter = "%" + query + "%";
        return query(SELECT + " WHERE LOWER(p.nombre) LIKE LOWER(?) OR p.documento_identidad LIKE ? ORDER BY p.nombre",
                this::map, filter, filter);
    }

    public List<Persona> findAll() {
        return query(SELECT + " ORDER BY p.nombre", this::map);
    }

    public Persona save(Persona persona) {
        Integer empresaId = persona.getEmpresa() == null ? null : persona.getEmpresa().getId();
        Integer estadoId = persona.getEstadoAcceso() == null ? null : persona.getEstadoAcceso().getId();
        if (persona.getId() == null) {
            try {
                persona.setId(insert("""
                        INSERT INTO personas
                        (nombre, documento_identidad, codigo_tarjeta_rfid, empresa_id, tipo_persona,
                         estado_acceso_id, motivo_restriccion, telefono, url_foto, descripcion)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, persona.getNombre(), persona.getDocumentoIdentidad(), persona.getCodigoTarjetaRfid(),
                        empresaId, persona.getTipoPersona(), estadoId, persona.getMotivoRestriccion(),
                        persona.getTelefono(), persona.getUrlFoto(), persona.getDescripcion()));
            } catch (RuntimeException legacyFallback) {
                persona.setId(insert("""
                        INSERT INTO personas
                        (nombre, documento_identidad, empresa_id, tipo_persona, estado_acceso_id,
                         motivo_restriccion, telefono, url_foto)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """, persona.getNombre(), persona.getDocumentoIdentidad(), empresaId, persona.getTipoPersona(),
                        estadoId, persona.getMotivoRestriccion(), persona.getTelefono(), persona.getUrlFoto()));
            }
        } else {
            try {
                update("""
                        UPDATE personas SET nombre = ?, documento_identidad = ?, codigo_tarjeta_rfid = ?,
                        empresa_id = ?, tipo_persona = ?, estado_acceso_id = ?, motivo_restriccion = ?,
                        telefono = ?, url_foto = ?, descripcion = ? WHERE id = ?
                        """, persona.getNombre(), persona.getDocumentoIdentidad(), persona.getCodigoTarjetaRfid(),
                        empresaId, persona.getTipoPersona(), estadoId, persona.getMotivoRestriccion(),
                        persona.getTelefono(), persona.getUrlFoto(), persona.getDescripcion(), persona.getId());
            } catch (RuntimeException legacyFallback) {
                update("""
                        UPDATE personas SET nombre = ?, documento_identidad = ?, empresa_id = ?, tipo_persona = ?,
                        estado_acceso_id = ?, motivo_restriccion = ?, telefono = ?, url_foto = ? WHERE id = ?
                        """, persona.getNombre(), persona.getDocumentoIdentidad(), empresaId, persona.getTipoPersona(),
                        estadoId, persona.getMotivoRestriccion(), persona.getTelefono(), persona.getUrlFoto(), persona.getId());
            }
        }
        return persona;
    }

    public void deleteById(Integer id) {
        update("DELETE FROM personas WHERE id = ?", id);
    }

    private Persona map(ResultSet rs) throws SQLException {
        Set<String> cols = columnLabels(rs);
        Empresa empresa = null;
        int empresaId = rs.getInt("empresa_id_ref");
        if (!rs.wasNull()) {
            empresa = Empresa.builder().id(empresaId).nombre(rs.getString("empresa_nombre"))
                    .nit(rs.getString("empresa_nit")).ubicacion(rs.getString("empresa_ubicacion"))
                    .contactoPrincipal(rs.getString("empresa_contacto")).telefono(rs.getString("empresa_telefono"))
                    .estaActiva(rs.getBoolean("empresa_activa")).build();
        }
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        String rfid = cols.contains("codigo_tarjeta_rfid") ? rs.getString("codigo_tarjeta_rfid") : null;
        if (rfid != null && rfid.isBlank()) {
            rfid = null;
        }
        String descripcion = cols.contains("descripcion") ? rs.getString("descripcion") : null;
        if (descripcion != null && descripcion.isBlank()) {
            descripcion = null;
        }
        return Persona.builder().id(rs.getInt("id")).nombre(rs.getString("nombre"))
                .documentoIdentidad(rs.getString("documento_identidad"))
                .codigoTarjetaRfid(rfid)
                .empresa(empresa)
                .tipoPersona(rs.getString("tipo_persona"))
                .estadoAcceso(PersonaEstadoAcceso.builder().id(rs.getInt("estado_id"))
                        .nombreEstado(rs.getString("estado_nombre")).build())
                .motivoRestriccion(rs.getString("motivo_restriccion")).telefono(rs.getString("telefono"))
                .urlFoto(rs.getString("url_foto"))
                .descripcion(descripcion)
                .createdAt(created == null ? null : created.toLocalDateTime())
                .updatedAt(updated == null ? null : updated.toLocalDateTime()).build();
    }

    private static Set<String> columnLabels(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int count = meta.getColumnCount();
        Set<String> set = new HashSet<>(count * 2);
        for (int i = 1; i <= count; i++) {
            set.add(meta.getColumnLabel(i).toLowerCase(Locale.ROOT));
            set.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
        }
        return set;
    }
}
