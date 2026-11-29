-- ============================================================================
-- ACME SICA - Script de Semilla Operativa (seed_20_empleados.sql)
-- Compatible con database/schema.sql y database/data.sql (MySQL 8.x / sica_db)
-- Usa exclusivamente INSERT IGNORE (sin DELETE) para respetar todas las llaves
-- foráneas activas de incidentes, notificaciones y bitacora_auditoria.
-- ============================================================================

USE sica_db;
SET NAMES utf8mb4;

-- ============================================================================
-- 1. 20 EMPLEADOS Y CONTRATISTAS REALISTAS EN `personas`
-- Columnas reales: (id, nombre, documento_identidad, codigo_tarjeta_rfid,
--   empresa_id, tipo_persona ['Trabajador'|'Invitado'], estado_acceso_id,
--   motivo_restriccion, telefono, url_foto)
-- Empresas existentes: 1=Acme Corp, 2=Industrias Wayne, 3=Cyberdyne, 4=Stark Tech
-- Estados acceso: 1=Activo, 2=Con Prohibicion de Ingreso
-- ============================================================================
INSERT IGNORE INTO personas (
    id, nombre, documento_identidad, codigo_tarjeta_rfid,
    empresa_id, tipo_persona, estado_acceso_id, motivo_restriccion, telefono, url_foto
) VALUES
(101, 'Alejandro Mejía - Arquitecto Cloud', '1032450101', 'ACME-EMP-101', 1, 'Trabajador', 1, NULL, '3004120101', NULL),
(102, 'Natalia Cárdenas - Líder de Ciberseguridad', '1032450102', 'ACME-EMP-102', 1, 'Trabajador', 1, NULL, '3004120102', NULL),
(103, 'Santiago Valderrama - Ingeniero de Datos', '1032450103', 'ACME-EMP-103', 1, 'Trabajador', 1, NULL, '3004120103', NULL),
(104, 'Juliana Montoya - Analista Financiera', '1032450104', 'ACME-EMP-104', 1, 'Trabajador', 1, NULL, '3004120104', NULL),
(105, 'Felipe Arango - Especialista DevOps', '1032450105', 'ACME-EMP-105', 2, 'Trabajador', 1, NULL, '3105230105', NULL),
(106, 'Daniela Quintero - Gerente de Proyectos', '1032450106', 'ACME-EMP-106', 2, 'Trabajador', 1, NULL, '3105230106', NULL),
(107, 'Mauricio Salgado - Ingeniero Electrónico', '1032450107', 'ACME-EMP-107', 2, 'Trabajador', 1, NULL, '3105230107', NULL),
(108, 'Carolina Ospina - Coordinadora Legal', '1032450108', 'ACME-EMP-108', 2, 'Trabajador', 1, NULL, '3105230108', NULL),
(109, 'Juan Pablo Rincón - Investigador IA', '1032450109', 'ACME-EMP-109', 3, 'Trabajador', 1, NULL, '3156340109', NULL),
(110, 'Paula Andrea Vélez - Ingeniera QA Automation', '1032450110', 'ACME-EMP-110', 3, 'Trabajador', 1, NULL, '3156340110', NULL),
(111, 'Óscar Fernando Duarte - Administrador de Redes', '1032450111', 'ACME-EMP-111', 3, 'Trabajador', 1, NULL, '3156340111', NULL),
(112, 'Manuela Echeverri - Diseñadora Industrial', '1032450112', 'ACME-EMP-112', 4, 'Trabajador', 1, NULL, '3187450112', NULL),
(113, 'Nicolás Bermúdez - Ingeniero Mecatrónico', '1032450113', 'ACME-EMP-113', 4, 'Trabajador', 1, NULL, '3187450113', NULL),
(114, 'Valeria Castellanos - Analista de Operaciones', '1032450114', 'ACME-EMP-114', 4, 'Trabajador', 1, NULL, '3187450114', NULL),
(115, 'Héctor Julio Tamayo - Contratista HVAC', '1032450115', 'ACME-CON-115', 1, 'Invitado', 1, NULL, '3208560115', NULL),
(116, 'Adriana Lucía Mora - Consultora ISO 27001', '1032450116', 'ACME-CON-116', 2, 'Invitado', 1, NULL, '3208560116', NULL),
(117, 'Ricardo Bustamante - Contratista Fibra Óptica', '1032450117', 'ACME-CON-117', 3, 'Invitado', 1, NULL, '3208560117', NULL),
(118, 'Luisa Fernanda Patiño - Auditora Ambiental', '1032450118', NULL, 4, 'Invitado', 1, NULL, '3208560118', NULL),
(119, 'Germán Darío Alarcón - Soporte Biométrico', '1032450119', 'ACME-CON-119', 1, 'Invitado', 1, NULL, '3208560119', NULL),
(120, 'Iván Darío Mendoza - Contratista Suspendido', '1032450120', NULL, 3, 'Invitado', 2, 'Póliza ARL vencida pendiente de renovación.', '3208560120', NULL);

-- ============================================================================
-- 2. 3 USUARIOS ADICIONALES EN `usuarios` (Hashes BCrypt $2a$10$ de 60 chars)
-- Credenciales de prueba:
--   cvega@acme.com    / Super123*  (Rol 2: Supervisor de Seguridad)
--   dortiz@acme.com   / Guarda123* (Rol 3: Guarda de Seguridad)
--   spardo@wayne.com  / Func123*   (Rol 4: Funcionario de Empresa - Wayne)
-- ============================================================================
INSERT IGNORE INTO usuarios (
    id, nombre, email, password, rol_id, empresa_id,
    codigo_tarjeta_rfid, huella_habilitada, huella_token,
    rostro_habilitado, rostro_token, esta_activo, intentos_fallidos
) VALUES
(10, 'Supervisor Camilo Vega', 'cvega@acme.com', '$2a$10$wuA/dyDFU.ovnOK3Rt/zkuiv1BhrPwyT9W7GuuiYWhlTxn93FMpL.', 2, 1, 'ACME-CARD-010', TRUE, 'FGP-ACME-010', TRUE, 'FACE-ACME-010', TRUE, 0),
(11, 'Guarda Diana Marcela Ortiz', 'dortiz@acme.com', '$2a$10$UiQaQjpKWdXj9dUPACy9COwor2FyFheg9M.yB2.0vDrZHC5.aLu5S', 3, 1, 'ACME-CARD-011', TRUE, 'FGP-ACME-011', FALSE, NULL, TRUE, 0),
(12, 'Funcionario Sebastián Pardo', 'spardo@wayne.com', '$2a$10$1tpLD6ZPtLS2T6mp7RoKR..FkrIXpmlA/f6OhayowSuwwrqKiGp0a', 4, 2, 'ACME-CARD-012', FALSE, NULL, TRUE, 'FACE-ACME-012', TRUE, 0);

-- ============================================================================
-- 3. 8 VISITAS / MOVIMIENTOS ACTIVOS CON FECHA DE HOY (NOW()) EN `visitas`
-- Estados visita: 1=Dentro, 2=Fuera, 3=Aprobado, 6=Pendiente de Aprobacion,
--                 7=Pendiente de Aprobacion por Olvido
-- Puntos acceso: 1=Portería Principal Peatonal, 2=Acceso Vehicular Norte,
--                3=Torniquetes Torre B, 4=Acceso Mixto Sur
-- ============================================================================
INSERT IGNORE INTO visitas (
    id, persona_id, empresa_destino_id, anfitrion_id, registrado_por_id,
    visita_aprobada_por, punto_acceso_entrada_id, punto_acceso_salida_id,
    vehiculo_placa, codigo_pase, es_pase_temporal,
    fecha_programada, fecha_entrada, fecha_salida,
    estado_visita_id, motivo_visita, observaciones, created_at
) VALUES
(
    201,
    (SELECT id FROM personas WHERE documento_identidad = '1032450101'),
    1, NULL, 3, NULL, 1, NULL,
    NULL, 'SEED-TODAY-201', FALSE,
    DATE_SUB(NOW(), INTERVAL 190 MINUTE), DATE_SUB(NOW(), INTERVAL 185 MINUTE), NULL,
    1, 'Jornada de Arquitectura Cloud Piso 10', 'Check-in RFID verificado en Portería Principal', NOW()
),
(
    202,
    (SELECT id FROM personas WHERE documento_identidad = '1032450102'),
    1, NULL, 3, NULL, 2, NULL,
    'ACM-884', 'SEED-TODAY-202', FALSE,
    DATE_SUB(NOW(), INTERVAL 160 MINUTE), DATE_SUB(NOW(), INTERVAL 152 MINUTE), NULL,
    1, 'Monitoreo SOC & Ciberseguridad', 'Ingreso vehicular autorizado Torre Principal', NOW()
),
(
    203,
    (SELECT id FROM personas WHERE documento_identidad = '1032450105'),
    2, 12, 11, 12, 3, NULL,
    NULL, 'SEED-TODAY-203', FALSE,
    DATE_SUB(NOW(), INTERVAL 130 MINUTE), DATE_SUB(NOW(), INTERVAL 124 MINUTE), NULL,
    1, 'Despliegue de Infraestructura Torre Norte', 'Ingreso por Torniquetes Torre B', NOW()
),
(
    204,
    (SELECT id FROM personas WHERE documento_identidad = '1032450109'),
    3, NULL, 11, NULL, 3, NULL,
    NULL, 'SEED-TODAY-204', FALSE,
    DATE_SUB(NOW(), INTERVAL 95 MINUTE), DATE_SUB(NOW(), INTERVAL 90 MINUTE), NULL,
    1, 'Laboratorio de Modelos Predictivos', 'Acceso biométrico validado sin novedad', NOW()
),
(
    205,
    (SELECT id FROM personas WHERE documento_identidad = '1032450115'),
    1, 4, 3, 4, 4, NULL,
    'SRV-415', 'SEED-TODAY-205', FALSE,
    DATE_SUB(NOW(), INTERVAL 70 MINUTE), DATE_SUB(NOW(), INTERVAL 62 MINUTE), NULL,
    1, 'Mantenimiento Preventivo Chiller Torre A', 'Contratista HVAC con herramienta verificada', NOW()
),
(
    206,
    (SELECT id FROM personas WHERE documento_identidad = '1032450116'),
    2, 12, 3, NULL, 1, NULL,
    NULL, 'SEED-TODAY-206', FALSE,
    NOW(), NULL, NULL,
    6, 'Revisión de Controles ISO 27001', 'En espera de confirmación por Coordinador TI Wayne', NOW()
),
(
    207,
    (SELECT id FROM personas WHERE documento_identidad = '1032450112'),
    4, 4, 11, NULL, 4, NULL,
    NULL, 'SEED-TODAY-207', TRUE,
    NOW(), NULL, NULL,
    7, 'Solicitud de Pase Temporal por Olvido de Carnet', 'Trabajadora verificada con documento físico en garita', NOW()
),
(
    208,
    (SELECT id FROM personas WHERE documento_identidad = '1032450117'),
    3, 4, 3, 4, 4, 4,
    'FIB-717', 'SEED-TODAY-208', FALSE,
    DATE_SUB(NOW(), INTERVAL 220 MINUTE), DATE_SUB(NOW(), INTERVAL 210 MINUTE), DATE_SUB(NOW(), INTERVAL 25 MINUTE),
    2, 'Certificación de Tendido de Fibra Piso 2', 'Trabajo concluido y salida registrada en garita Sur', NOW()
);
