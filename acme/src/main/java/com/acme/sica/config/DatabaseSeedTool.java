package com.acme.sica.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Herramienta de carga idempotente de semillas SQL (INSERT IGNORE) sobre sica_db
 * para poblar el Dashboard ejecutivo, personas, usuarios e incidentes sin afectar datos previos.
 */
public final class DatabaseSeedTool {

    private DatabaseSeedTool() {
    }

    public static void main(String[] args) throws IOException, SQLException {
        List<Path> scripts = (args != null && args.length > 0)
                ? java.util.Arrays.stream(args).map(Path::of).toList()
                : resolveDefaultScripts();

        try (DatabaseConnectionManager db = DatabaseConnectionManager.getInstance();
             Connection conn = db.getConnection();
             Statement st = conn.createStatement()) {

            ensureSchemaExtensions(st);

            for (Path script : scripts) {
                if (!Files.exists(script)) {
                    System.out.println("[DatabaseSeedTool] Archivo omitido (no encontrado): " + script.toAbsolutePath());
                    continue;
                }
                int count = executeSqlScript(st, script);
                System.out.println("[DatabaseSeedTool] Ejecutadas " + count + " sentencias desde " + script.getFileName());
            }

            printSummary(st);
        }
    }

    private static List<Path> resolveDefaultScripts() {
        Path localSqlDir = Path.of("sql");
        if (Files.isDirectory(localSqlDir)) {
            return List.of(
                    localSqlDir.resolve("seed_20_empleados.sql"),
                    localSqlDir.resolve("seed_dashboard_demo.sql"),
                    localSqlDir.resolve("update_perfiles_empleados.sql")
            );
        }
        return List.of(
                Path.of("acme", "sql", "seed_20_empleados.sql"),
                Path.of("acme", "sql", "seed_dashboard_demo.sql"),
                Path.of("acme", "sql", "update_perfiles_empleados.sql")
        );
    }

    private static void ensureSchemaExtensions(Statement st) throws SQLException {
        ensureColumn(st, "personas", "codigo_tarjeta_rfid",
                "ALTER TABLE personas ADD COLUMN codigo_tarjeta_rfid VARCHAR(40) NULL UNIQUE AFTER documento_identidad");
        ensureColumn(st, "personas", "descripcion",
                "ALTER TABLE personas ADD COLUMN descripcion TEXT NULL AFTER url_foto");
        ensureColumn(st, "usuarios", "codigo_tarjeta_rfid",
                "ALTER TABLE usuarios ADD COLUMN codigo_tarjeta_rfid VARCHAR(40) NULL UNIQUE AFTER empresa_id");
        ensureColumn(st, "usuarios", "huella_habilitada",
                "ALTER TABLE usuarios ADD COLUMN huella_habilitada BOOLEAN NOT NULL DEFAULT FALSE");
        ensureColumn(st, "usuarios", "huella_token",
                "ALTER TABLE usuarios ADD COLUMN huella_token VARCHAR(120) NULL");
        ensureColumn(st, "usuarios", "rostro_habilitado",
                "ALTER TABLE usuarios ADD COLUMN rostro_habilitado BOOLEAN NOT NULL DEFAULT FALSE");
        ensureColumn(st, "usuarios", "rostro_token",
                "ALTER TABLE usuarios ADD COLUMN rostro_token VARCHAR(120) NULL");
        ensureColumn(st, "usuarios", "avatar_path",
                "ALTER TABLE usuarios ADD COLUMN avatar_path VARCHAR(255) NULL AFTER rostro_token");
        ensureColumn(st, "usuarios", "descripcion",
                "ALTER TABLE usuarios ADD COLUMN descripcion TEXT NULL AFTER avatar_path");
    }

    private static void ensureColumn(Statement st, String table, String column, String alterSql) throws SQLException {
        String checkSql = "SELECT COUNT(*) FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" + table + "' AND COLUMN_NAME = '" + column + "'";
        try (ResultSet rs = st.executeQuery(checkSql)) {
            if (rs.next() && rs.getInt(1) == 0) {
                System.out.println("[DatabaseSeedTool] Agregando columna faltante: " + table + "." + column);
                st.execute(alterSql);
            }
        }
    }

    private static int executeSqlScript(Statement st, Path file) throws IOException, SQLException {
        String content = Files.readString(file, StandardCharsets.UTF_8);
        StringBuilder cleaned = new StringBuilder();
        for (String line : content.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            cleaned.append(line).append('\n');
        }
        int executed = 0;
        for (String rawStmt : cleaned.toString().split(";")) {
            String stmt = rawStmt.trim();
            if (stmt.isEmpty() || stmt.toUpperCase().startsWith("USE ")) {
                continue;
            }
            st.execute(stmt);
            executed++;
        }
        return executed;
    }

    private static void printSummary(Statement st) throws SQLException {
        System.out.println("=== RESUMEN EN VIVO DE SICA_DB ===");
        printMetric(st, "Total personas en directorio", "SELECT COUNT(*) FROM personas");
        printMetric(st, "KPI Personas dentro", "SELECT COUNT(*) FROM vw_personas_actualmente_dentro");
        printMetric(st, "KPI Solicitudes pendientes", "SELECT COUNT(*) FROM vw_solicitudes_pendientes");
        printMetric(st, "KPI Visitas registradas hoy",
                "SELECT COUNT(*) FROM visitas v WHERE v.created_at >= CURRENT_DATE AND v.created_at < CURRENT_DATE + INTERVAL 1 DAY");
        printMetric(st, "KPI Incidentes activos",
                "SELECT COUNT(*) FROM incidentes WHERE estado IN ('Abierto', 'En Investigacion')");
    }

    private static void printMetric(Statement st, String label, String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                System.out.println("  * " + label + ": " + rs.getLong(1));
            }
        }
    }
}
