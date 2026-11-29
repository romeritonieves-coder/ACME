package com.acme.sica.repository;

import com.acme.sica.model.Empresa;
import com.acme.sica.model.Rol;
import com.acme.sica.model.Usuario;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class UsuarioRepository extends JdbcRepositorySupport {
    private static final String SELECT = """
            SELECT u.*,
                   r.id AS rol_id_ref, r.nombre_rol, r.descripcion AS rol_descripcion,
                   e.id AS empresa_id_ref, e.nombre AS empresa_nombre, e.nit AS empresa_nit,
                   e.ubicacion AS empresa_ubicacion, e.contacto_principal AS empresa_contacto,
                   e.telefono AS empresa_telefono, e.esta_activa AS empresa_activa
            FROM usuarios u
            JOIN roles r ON r.id = u.rol_id
            LEFT JOIN empresas e ON e.id = u.empresa_id
            """;

    public Optional<Usuario> findById(Integer id) {
        return queryOne(SELECT + " WHERE u.id = ?", this::map, id);
    }

    public Optional<Usuario> findByEmail(String email) {
        return queryOne(SELECT + " WHERE u.email = ?", this::map, email);
    }

    public Optional<Usuario> findByCodigoTarjetaRfid(String codigoTarjeta) {
        if (codigoTarjeta == null || codigoTarjeta.isBlank()) {
            return Optional.empty();
        }
        return queryOne(SELECT + " WHERE UPPER(u.codigo_tarjeta_rfid) = UPPER(?)",
                this::map, codigoTarjeta.trim());
    }

    public Optional<Usuario> findByEmailOrHuellaToken(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }
        String trimmed = identifier.trim();
        return queryOne(SELECT + " WHERE LOWER(u.email) = LOWER(?) OR u.huella_token = ?",
                this::map, trimmed, trimmed);
    }

    public Optional<Usuario> findByEmailOrRostroToken(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }
        String trimmed = identifier.trim();
        return queryOne(SELECT + " WHERE LOWER(u.email) = LOWER(?) OR u.rostro_token = ?",
                this::map, trimmed, trimmed);
    }

    public List<Usuario> findByHuellaHabilitadaTrue() {
        return query(SELECT + " WHERE u.esta_activo = TRUE AND u.huella_habilitada = TRUE ORDER BY u.nombre",
                this::map);
    }

    public List<Usuario> findByRostroHabilitadoTrue() {
        return query(SELECT + " WHERE u.esta_activo = TRUE AND u.rostro_habilitado = TRUE ORDER BY u.nombre",
                this::map);
    }

    public List<Usuario> findWithTarjetaRfid() {
        return query(SELECT + """
                 WHERE u.esta_activo = TRUE
                   AND u.codigo_tarjeta_rfid IS NOT NULL
                   AND u.codigo_tarjeta_rfid <> ''
                 ORDER BY u.nombre
                """, this::map);
    }

    public List<Usuario> findByRolId(Integer rolId) {
        return query(SELECT + " WHERE u.rol_id = ? ORDER BY u.nombre", this::map, rolId);
    }

    public List<Usuario> findByEmpresaId(Integer empresaId) {
        return query(SELECT + " WHERE u.empresa_id = ? ORDER BY u.nombre", this::map, empresaId);
    }

    public List<Usuario> findByEstaActivoTrue() {
        return query(SELECT + " WHERE u.esta_activo = TRUE ORDER BY u.nombre", this::map);
    }

    public List<Usuario> findAll() {
        return query(SELECT + " ORDER BY u.nombre", this::map);
    }

    public Usuario save(Usuario user) {
        Integer roleId = user.getRol() == null ? null : user.getRol().getId();
        Integer companyId = user.getEmpresa() == null ? null : user.getEmpresa().getId();
        String rfid = normalizeNullable(user.getCodigoTarjetaRfid());
        boolean huella = Boolean.TRUE.equals(user.getHuellaHabilitada());
        String huellaToken = huella ? normalizeNullable(user.getHuellaToken()) : null;
        boolean rostro = Boolean.TRUE.equals(user.getRostroHabilitado());
        String rostroToken = rostro ? normalizeNullable(user.getRostroToken()) : null;
        boolean activo = user.getEstaActivo() == null || user.getEstaActivo();
        int intentos = user.getIntentosFallidos() == null ? 0 : user.getIntentosFallidos();

        user.setCodigoTarjetaRfid(rfid);
        user.setHuellaHabilitada(huella);
        user.setHuellaToken(huellaToken);
        user.setRostroHabilitado(rostro);
        user.setRostroToken(rostroToken);
        user.setEstaActivo(activo);
        user.setIntentosFallidos(intentos);

        if (user.getId() == null) {
            user.setId(insert("""
                    INSERT INTO usuarios (
                        nombre, email, password, rol_id, empresa_id,
                        codigo_tarjeta_rfid, huella_habilitada, huella_token, rostro_habilitado, rostro_token,
                        esta_activo, intentos_fallidos, ultimo_acceso
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    user.getNombre(), user.getEmail(), user.getPassword(), roleId, companyId,
                    rfid, huella, huellaToken, rostro, rostroToken,
                    activo, intentos, user.getUltimoAcceso()));
        } else {
            update("""
                    UPDATE usuarios SET
                        nombre = ?, email = ?, password = ?, rol_id = ?, empresa_id = ?,
                        codigo_tarjeta_rfid = ?, huella_habilitada = ?, huella_token = ?,
                        rostro_habilitado = ?, rostro_token = ?,
                        esta_activo = ?, intentos_fallidos = ?, ultimo_acceso = ?
                    WHERE id = ?
                    """,
                    user.getNombre(), user.getEmail(), user.getPassword(), roleId, companyId,
                    rfid, huella, huellaToken, rostro, rostroToken,
                    activo, intentos, user.getUltimoAcceso(), user.getId());
        }
        return user;
    }

    public void deleteById(Integer id) {
        update("DELETE FROM usuarios WHERE id = ?", id);
    }

    private Usuario map(ResultSet rs) throws SQLException {
        Set<String> cols = columnLabels(rs);

        Rol role = Rol.builder()
                .id(rs.getInt("rol_id_ref"))
                .nombreRol(rs.getString("nombre_rol"))
                .descripcion(rs.getString("rol_descripcion"))
                .build();

        Empresa company = null;
        int companyId = rs.getInt("empresa_id_ref");
        if (!rs.wasNull()) {
            company = Empresa.builder()
                    .id(companyId)
                    .nombre(rs.getString("empresa_nombre"))
                    .nit(rs.getString("empresa_nit"))
                    .ubicacion(rs.getString("empresa_ubicacion"))
                    .contactoPrincipal(rs.getString("empresa_contacto"))
                    .telefono(rs.getString("empresa_telefono"))
                    .estaActiva(getBooleanSafe(rs, cols, "empresa_activa", true))
                    .build();
        }

        Timestamp lastLogin = getTimestampSafe(rs, cols, "ultimo_acceso");
        Timestamp created = getTimestampSafe(rs, cols, "created_at");
        Timestamp updated = getTimestampSafe(rs, cols, "updated_at");

        return Usuario.builder()
                .id(rs.getInt("id"))
                .nombre(rs.getString("nombre"))
                .email(rs.getString("email"))
                .password(rs.getString("password"))
                .rol(role)
                .empresa(company)
                .codigoTarjetaRfid(getStringSafe(rs, cols, "codigo_tarjeta_rfid"))
                .huellaHabilitada(getBooleanSafe(rs, cols, "huella_habilitada", false))
                .huellaToken(getStringSafe(rs, cols, "huella_token"))
                .rostroHabilitado(getBooleanSafe(rs, cols, "rostro_habilitado", false))
                .rostroToken(getStringSafe(rs, cols, "rostro_token"))
                .estaActivo(getBooleanSafe(rs, cols, "esta_activo", true))
                .intentosFallidos(getIntSafe(rs, cols, "intentos_fallidos", 0))
                .ultimoAcceso(lastLogin == null ? null : lastLogin.toLocalDateTime())
                .createdAt(created == null ? null : created.toLocalDateTime())
                .updatedAt(updated == null ? null : updated.toLocalDateTime())
                .build();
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

    private static String getStringSafe(ResultSet rs, Set<String> cols, String column) throws SQLException {
        if (!cols.contains(column.toLowerCase(Locale.ROOT))) {
            return null;
        }
        String value = rs.getString(column);
        return value == null || value.isBlank() ? null : value;
    }

    private static boolean getBooleanSafe(ResultSet rs, Set<String> cols, String column, boolean fallback)
            throws SQLException {
        if (!cols.contains(column.toLowerCase(Locale.ROOT))) {
            return fallback;
        }
        Object raw = rs.getObject(column);
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw instanceof Number n) {
            return n.intValue() != 0;
        }
        return Boolean.parseBoolean(raw.toString());
    }

    private static int getIntSafe(ResultSet rs, Set<String> cols, String column, int fallback)
            throws SQLException {
        if (!cols.contains(column.toLowerCase(Locale.ROOT))) {
            return fallback;
        }
        int val = rs.getInt(column);
        return rs.wasNull() ? fallback : val;
    }

    private static Timestamp getTimestampSafe(ResultSet rs, Set<String> cols, String column) throws SQLException {
        if (!cols.contains(column.toLowerCase(Locale.ROOT))) {
            return null;
        }
        return rs.getTimestamp(column);
    }

    private static String normalizeNullable(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
