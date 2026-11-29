-- ============================================================================
-- ACME SICA - Script de Llenado Completo para Demo Ejecutiva del Dashboard
-- Archivo: acme/sql/seed_dashboard_demo.sql
--
-- Verificado contra:
--   - database/schema.sql y database/data.sql
--   - DashboardRepository.java, VisitaRepository.java e IncidenteRepository.java
--
-- Características:
--   - Usa exclusivamente INSERT IGNORE (sin DELETE ni TRUNCATE) para respetar
--     todas las llaves foráneas existentes.
--   - Inserta 38 personas activas (empleados y contratistas).
--   - Inserta 42 visitas registradas HOY (CURDATE() / NOW()) entre 06:00 y 20:00:
--       * 28 en estado 'Dentro'  (~25% en el medidor de Capacidad y Ocupación)
--       * 6  en estado 'Pendiente de Aprobacion' / 'Pendiente de Aprobacion por Olvido'
--       * 4  en estado 'Aprobado'
--       * 4  en estado 'Fuera' (finalizadas hoy)
--     repartidas en Portería Principal Peatonal, Torniquetes Torre B,
--     Acceso Vehicular Norte y Acceso Mixto Sur.
--   - Inserta 4 incidentes activos adicionales ('Abierto' / 'En Investigacion').
-- ============================================================================

USE sica_db;
SET NAMES utf8mb4;

-- ============================================================================
-- 0. GARANTÍA IDEMPOTENTE DE CATÁLOGOS BASE
-- ============================================================================
INSERT IGNORE INTO persona_estados_acceso (id, nombre_estado) VALUES
(1, 'Activo'),
(2, 'Con Prohibicion de Ingreso');

INSERT IGNORE INTO visita_estados (id, nombre_estado) VALUES
(1, 'Dentro'),
(2, 'Fuera'),
(3, 'Aprobado'),
(4, 'Rechazado'),
(5, 'Expirado'),
(6, 'Pendiente de Aprobacion'),
(7, 'Pendiente de Aprobacion por Olvido'),
(8, 'Cerrada por Sistema (Salida Olvidada)');

INSERT IGNORE INTO puntos_acceso (id, nombre, tipo, esta_activo) VALUES
(1, 'Portería Principal Peatonal', 'Peatonal', TRUE),
(2, 'Acceso Vehicular Norte', 'Vehicular', TRUE),
(3, 'Torniquetes Torre B', 'Peatonal', TRUE),
(4, 'Acceso Mixto Sur', 'Mixto', TRUE);

-- ============================================================================
-- 1. 38 PERSONAS ACTIVAS (EMPLEADOS Y CONTRATISTAS) EN `personas`
-- Columnas reales: (id, nombre, documento_identidad, codigo_tarjeta_rfid,
--   empresa_id, tipo_persona ['Trabajador'|'Invitado'], estado_acceso_id,
--   motivo_restriccion, telefono, url_foto)
-- ============================================================================
INSERT IGNORE INTO personas (
    id, nombre, documento_identidad, codigo_tarjeta_rfid,
    empresa_id, tipo_persona, estado_acceso_id, motivo_restriccion, telefono, url_foto
) VALUES
(301, 'Martín Alonso Restrepo - Director de Planta', '1045800301', 'ACME-DEMO-301', 1, 'Trabajador', 1, NULL, '3017000301', NULL),
(302, 'Camila Andrea Gómez - Arquitecta de Software', '1045800302', 'ACME-DEMO-302', 1, 'Trabajador', 1, NULL, '3017000302', NULL),
(303, 'Juan Sebastián Londoño - Líder SRE', '1045800303', 'ACME-DEMO-303', 1, 'Trabajador', 1, NULL, '3017000303', NULL),
(304, 'Valeria Sofía Pineda - Científica de Datos', '1045800304', 'ACME-DEMO-304', 1, 'Trabajador', 1, NULL, '3017000304', NULL),
(305, 'Andrés Felipe Castaño - Especialista Red Team', '1045800305', 'ACME-DEMO-305', 1, 'Trabajador', 1, NULL, '3017000305', NULL),
(306, 'Laura Victoria Henao - Analista de Cumplimiento', '1045800306', 'ACME-DEMO-306', 1, 'Trabajador', 1, NULL, '3017000306', NULL),
(307, 'Carlos Eduardo Nieto - Ingeniero de Automatización', '1045800307', 'ACME-DEMO-307', 1, 'Trabajador', 1, NULL, '3017000307', NULL),
(308, 'Gabriela Morales Ruiz - Product Owner', '1045800308', 'ACME-DEMO-308', 1, 'Trabajador', 1, NULL, '3017000308', NULL),
(309, 'Sergio Alejandro Vargas - Ingeniero Estructural', '1045800309', 'ACME-DEMO-309', 2, 'Trabajador', 1, NULL, '3107000309', NULL),
(310, 'Catalina Jaramillo Vélez - Gerente Financiera', '1045800310', 'ACME-DEMO-310', 2, 'Trabajador', 1, NULL, '3107000310', NULL),
(311, 'Esteban Darío Córdoba - Analista SOC Nivel 3', '1045800311', 'ACME-DEMO-311', 2, 'Trabajador', 1, NULL, '3107000311', NULL),
(312, 'Isabela Trujillo Cano - Coordinadora Logística', '1045800312', 'ACME-DEMO-312', 2, 'Trabajador', 1, NULL, '3107000312', NULL),
(313, 'David Fernando Suárez - Desarrollador Backend', '1045800313', 'ACME-DEMO-313', 2, 'Trabajador', 1, NULL, '3107000313', NULL),
(314, 'Mariana Salazar Duque - Especialista Cloud', '1045800314', 'ACME-DEMO-314', 2, 'Trabajador', 1, NULL, '3107000314', NULL),
(315, 'Jorge Enrique Palacios - Jefe de Mantenimiento', '1045800315', 'ACME-DEMO-315', 3, 'Trabajador', 1, NULL, '3157000315', NULL),
(316, 'Sara Lucía Mendoza - Investigadora Robótica', '1045800316', 'ACME-DEMO-316', 3, 'Trabajador', 1, NULL, '3157000316', NULL),
(317, 'Miguel Ángel Guerrero - Ingeniero de Firmware', '1045800317', 'ACME-DEMO-317', 3, 'Trabajador', 1, NULL, '3157000317', NULL),
(318, 'Ángela Patricia Rojas - Líder de Calidad QA', '1045800318', 'ACME-DEMO-318', 3, 'Trabajador', 1, NULL, '3157000318', NULL),
(319, 'Tomás Cipriano Botero - Administrador DBA', '1045800319', 'ACME-DEMO-319', 3, 'Trabajador', 1, NULL, '3157000319', NULL),
(320, 'Elena Sofía Navarro - Especialista Telemetría', '1045800320', 'ACME-DEMO-320', 3, 'Trabajador', 1, NULL, '3157000320', NULL),
(321, 'Samuel Ignacio Cortés - Director I+D', '1045800321', 'ACME-DEMO-321', 4, 'Trabajador', 1, NULL, '3187000321', NULL),
(322, 'Luciana Giraldo Pérez - Ingeniera Aeroespacial', '1045800322', 'ACME-DEMO-322', 4, 'Trabajador', 1, NULL, '3187000322', NULL),
(323, 'Mateo Alejandro Franco - Diseñador CAD/CAM', '1045800323', 'ACME-DEMO-323', 4, 'Trabajador', 1, NULL, '3187000323', NULL),
(324, 'Sofía Carolina Beltrán - Analista de Seguridad Industrial', '1045800324', 'ACME-DEMO-324', 4, 'Trabajador', 1, NULL, '3187000324', NULL),
(325, 'Cristian Camilo León - Especialista Redes Industriales', '1045800325', 'ACME-DEMO-325', 4, 'Trabajador', 1, NULL, '3187000325', NULL),
(326, 'Verónica Zuluaga Aristizábal - Ejecutiva Corporativa', '1045800326', 'ACME-DEMO-326', 4, 'Trabajador', 1, NULL, '3187000326', NULL),
(327, 'Hernán Darío Quiroga - Contratista Eléctrico Alta Tensión', '1045800327', 'ACME-CON-327', 1, 'Invitado', 1, NULL, '3207000327', NULL),
(328, 'Patricia Elena Serrano - Consultora Auditoría Financiera', '1045800328', 'ACME-CON-328', 2, 'Invitado', 1, NULL, '3207000328', NULL),
(329, 'Gustavo Adolfo Prieto - Contratista CCTV y Control Biométrico', '1045800329', 'ACME-CON-329', 1, 'Invitado', 1, NULL, '3207000329', NULL),
(330, 'Mónica Liliana Fajardo - Proveedora Suministros DataCenter', '1045800330', NULL, 3, 'Invitado', 1, NULL, '3207000330', NULL),
(331, 'Álvaro Javier Medina - Inspector Seguridad Física', '1045800331', NULL, 2, 'Invitado', 1, NULL, '3207000331', NULL),
(332, 'Claudia Marcela Parra - Consultora Legal Corporativa', '1045800332', NULL, 1, 'Invitado', 1, NULL, '3207000332', NULL),
(333, 'Rodrigo Alberto Muñoz - Especialista UPS y Potencia', '1045800333', 'ACME-CON-333', 4, 'Invitado', 1, NULL, '3207000333', NULL),
(334, 'Paola Andrea Reyes - Representante Comercial Cloud', '1045800334', NULL, 3, 'Invitado', 1, NULL, '3207000334', NULL),
(335, 'Fabián Enrique Molina - Contratista Climatización Precisión', '1045800335', 'ACME-CON-335', 1, 'Invitado', 1, NULL, '3207000335', NULL),
(336, ' Lorena Beatriz Delgado - Auditora Externa SOC2', '1045800336', NULL, 4, 'Invitado', 1, NULL, '3207000336', NULL),
(337, 'César Augusto Pedraza - Proveedor Transporte Valores', '1045800337', NULL, 2, 'Invitado', 1, NULL, '3207000337', NULL),
(338, 'Olga Lucía Zambrano - Asesora Riesgos ARL', '1045800338', 'ACME-CON-338', 1, 'Invitado', 1, NULL, '3207000338', NULL);

-- ============================================================================
-- 2. 42 VISITAS REGISTRADAS HOY (CURDATE()) REPARTIDAS ENTRE 06:00 Y 20:00
--   * 28 en estado 'Dentro' (id=1) -> Eleva Personas Dentro y Capacidad ~25%
--   * 6  en estado 'Pendiente...' (id=6 y id=7) -> KPI Solicitudes Pendientes = 6
--   * 4  en estado 'Aprobado' (id=3) -> Pre-registros aprobados de hoy
--   * 4  en estado 'Fuera' (id=2) -> Visitas finalizadas hoy
-- ============================================================================
INSERT IGNORE INTO visitas (
    id, persona_id, empresa_destino_id, anfitrion_id, registrado_por_id,
    visita_aprobada_por, punto_acceso_entrada_id, punto_acceso_salida_id,
    vehiculo_placa, codigo_pase, es_pase_temporal,
    fecha_programada, fecha_entrada, fecha_salida,
    estado_visita_id, motivo_visita, observaciones, created_at
) VALUES
-- --- Bloque 06:00 - 07:59 (5 registros) ---
(501, 301, 1, NULL, 3, NULL, 2, NULL, 'ACM-301', 'DEMO-VIS-501', FALSE, TIMESTAMP(CURDATE(), '06:10:00'), TIMESTAMP(CURDATE(), '06:14:20'), NULL, 1, 'Apertura Directiva Planta Principal', 'Ingreso vehicular validado con RFID', TIMESTAMP(CURDATE(), '06:14:20')),
(502, 302, 1, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-502', FALSE, TIMESTAMP(CURDATE(), '06:25:00'), TIMESTAMP(CURDATE(), '06:28:10'), NULL, 1, 'Jornada Arquitectura Plataforma SICA', 'Check-in peatonal sin novedad', TIMESTAMP(CURDATE(), '06:28:10')),
(503, 309, 2, NULL, 3, NULL, 2, NULL, 'WYN-309', 'DEMO-VIS-503', FALSE, TIMESTAMP(CURDATE(), '06:40:00'), TIMESTAMP(CURDATE(), '06:44:05'), NULL, 1, 'Supervisión Estructural Torre Norte', 'Ingreso vehicular Norte', TIMESTAMP(CURDATE(), '06:44:05')),
(504, 315, 3, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-504', FALSE, TIMESTAMP(CURDATE(), '07:05:00'), TIMESTAMP(CURDATE(), '07:09:30'), NULL, 1, 'Ronda Técnica Mantenimiento Torre B', 'Validación por torniquete', TIMESTAMP(CURDATE(), '07:09:30')),
(505, 327, 1, 4, 3, 4, 4, 4, 'ELC-327', 'DEMO-VIS-505', FALSE, TIMESTAMP(CURDATE(), '06:30:00'), TIMESTAMP(CURDATE(), '06:35:00'), TIMESTAMP(CURDATE(), '11:20:00'), 2, 'Inspección Subestación Eléctrica', 'Contratista finalizó revisión matutina', TIMESTAMP(CURDATE(), '06:35:00')),

-- --- Bloque 08:00 - 09:59 (10 registros - Hora pico de entrada) ---
(506, 303, 1, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-506', FALSE, TIMESTAMP(CURDATE(), '08:00:00'), TIMESTAMP(CURDATE(), '08:03:15'), NULL, 1, 'Operación Centro de Confiabilidad SRE', 'Check-in RFID Portería Principal', TIMESTAMP(CURDATE(), '08:03:15')),
(507, 304, 1, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-507', FALSE, TIMESTAMP(CURDATE(), '08:05:00'), TIMESTAMP(CURDATE(), '08:08:40'), NULL, 1, 'Entrenamiento Modelos Analíticos', 'Check-in RFID Portería Principal', TIMESTAMP(CURDATE(), '08:08:40')),
(508, 305, 1, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-508', FALSE, TIMESTAMP(CURDATE(), '08:10:00'), TIMESTAMP(CURDATE(), '08:12:55'), NULL, 1, 'Pruebas de Penetración Controladas', 'Equipo Red Team autorizado', TIMESTAMP(CURDATE(), '08:12:55')),
(509, 310, 2, NULL, 3, NULL, 2, NULL, 'WYN-310', 'DEMO-VIS-509', FALSE, TIMESTAMP(CURDATE(), '08:15:00'), TIMESTAMP(CURDATE(), '08:19:10'), NULL, 1, 'Comité Financiero Trimestral', 'Ingreso vehicular ejecutiva', TIMESTAMP(CURDATE(), '08:19:10')),
(510, 311, 2, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-510', FALSE, TIMESTAMP(CURDATE(), '08:20:00'), TIMESTAMP(CURDATE(), '08:24:00'), NULL, 1, 'Monitoreo Continuo SOC Torre Norte', 'Ingreso por Torniquetes Torre B', TIMESTAMP(CURDATE(), '08:24:00')),
(511, 316, 3, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-511', FALSE, TIMESTAMP(CURDATE(), '08:30:00'), TIMESTAMP(CURDATE(), '08:33:45'), NULL, 1, 'Calibración Brazos Robóticos Lab 2', 'Ingreso peatonal Torre B', TIMESTAMP(CURDATE(), '08:33:45')),
(512, 321, 4, NULL, 3, NULL, 2, NULL, 'STK-321', 'DEMO-VIS-512', FALSE, TIMESTAMP(CURDATE(), '08:35:00'), TIMESTAMP(CURDATE(), '08:41:12'), NULL, 1, 'Dirección Proyectos I+D Piso 8', 'Ingreso vehicular Norte', TIMESTAMP(CURDATE(), '08:41:12')),
(513, 322, 4, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-513', FALSE, TIMESTAMP(CURDATE(), '08:45:00'), TIMESTAMP(CURDATE(), '08:49:30'), NULL, 1, 'Simulación Aerodinámica Computacional', 'Ingreso peatonal validado', TIMESTAMP(CURDATE(), '08:49:30')),
(514, 328, 2, 4, 3, 4, 1, 1, NULL, 'DEMO-VIS-514', FALSE, TIMESTAMP(CURDATE(), '08:30:00'), TIMESTAMP(CURDATE(), '08:36:00'), TIMESTAMP(CURDATE(), '12:45:00'), 2, 'Revisión Estados Financieros Wayne', 'Visita concluida al mediodía', TIMESTAMP(CURDATE(), '08:36:00')),
(515, 329, 1, 4, 3, 4, 4, NULL, 'CCTV-29', 'DEMO-VIS-515', FALSE, TIMESTAMP(CURDATE(), '09:10:00'), TIMESTAMP(CURDATE(), '09:15:20'), NULL, 1, 'Mantenimiento Cámaras LPR Garita Sur', 'Contratista con equipo técnico registrado', TIMESTAMP(CURDATE(), '09:15:20')),

-- --- Bloque 10:00 - 11:59 (6 registros) ---
(516, 306, 1, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-516', FALSE, TIMESTAMP(CURDATE(), '10:00:00'), TIMESTAMP(CURDATE(), '10:04:18'), NULL, 1, 'Auditoría Interna de Políticas RBAC', 'Ingreso peatonal principal', TIMESTAMP(CURDATE(), '10:04:18')),
(517, 312, 2, NULL, 3, NULL, 4, NULL, 'LOG-312', 'DEMO-VIS-517', FALSE, TIMESTAMP(CURDATE(), '10:15:00'), TIMESTAMP(CURDATE(), '10:21:00'), NULL, 1, 'Coordinación Despachos Regionales', 'Ingreso Mixto Sur', TIMESTAMP(CURDATE(), '10:21:00')),
(518, 317, 3, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-518', FALSE, TIMESTAMP(CURDATE(), '10:35:00'), TIMESTAMP(CURDATE(), '10:39:40'), NULL, 1, 'Compilación Firmware Controladores NFC', 'Torniquetes Torre B', TIMESTAMP(CURDATE(), '10:39:40')),
(519, 330, 3, 4, 3, 4, 4, 4, 'DAT-330', 'DEMO-VIS-519', FALSE, TIMESTAMP(CURDATE(), '10:40:00'), TIMESTAMP(CURDATE(), '10:48:00'), TIMESTAMP(CURDATE(), '13:10:00'), 2, 'Entrega Racks Servidores Piso 2', 'Descargue autorizado y salida verificada', TIMESTAMP(CURDATE(), '10:48:00')),
(520, 333, 4, 4, 3, 4, 4, NULL, 'UPS-333', 'DEMO-VIS-520', FALSE, TIMESTAMP(CURDATE(), '11:10:00'), TIMESTAMP(CURDATE(), '11:16:25'), NULL, 1, 'Prueba de Banco de Baterías UPS Torre Sur', 'Contratista activo en cuarto técnico', TIMESTAMP(CURDATE(), '11:16:25')),
(521, 331, 2, 4, 4, 4, 1, NULL, NULL, 'DEMO-VIS-521', FALSE, TIMESTAMP(CURDATE(), '11:30:00'), NULL, NULL, 3, 'Inspección Programada de Perímetro', 'Pre-registro aprobado pendiente de llegada', TIMESTAMP(CURDATE(), '11:25:00')),

-- --- Bloque 12:00 - 13:59 (5 registros) ---
(522, 307, 1, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-522', FALSE, TIMESTAMP(CURDATE(), '12:15:00'), TIMESTAMP(CURDATE(), '12:19:05'), NULL, 1, 'Turno Tarde Automatización Industrial', 'Ingreso peatonal principal', TIMESTAMP(CURDATE(), '12:19:05')),
(523, 313, 2, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-523', FALSE, TIMESTAMP(CURDATE(), '12:40:00'), TIMESTAMP(CURDATE(), '12:44:50'), NULL, 1, 'Integración Microservicios Pasarela', 'Ingreso Torre B', TIMESTAMP(CURDATE(), '12:44:50')),
(524, 323, 4, NULL, 3, NULL, 2, NULL, 'CAD-323', 'DEMO-VIS-524', FALSE, TIMESTAMP(CURDATE(), '13:05:00'), TIMESTAMP(CURDATE(), '13:11:30'), NULL, 1, 'Modelado Prototipos Mecánicos', 'Ingreso Vehicular Norte', TIMESTAMP(CURDATE(), '13:11:30')),
(525, 332, 1, 4, 3, 4, 1, 1, NULL, 'DEMO-VIS-525', FALSE, TIMESTAMP(CURDATE(), '12:30:00'), TIMESTAMP(CURDATE(), '12:35:00'), TIMESTAMP(CURDATE(), '15:05:00'), 2, 'Asesoría Contratos Corporativos ACME', 'Salida registrada por Portería Principal', TIMESTAMP(CURDATE(), '12:35:00')),
(526, 334, 3, 4, 4, 4, 3, NULL, NULL, 'DEMO-VIS-526', FALSE, TIMESTAMP(CURDATE(), '13:45:00'), NULL, NULL, 3, 'Presentación Arquitectura Nube Híbrida', 'Invitada pre-registrada y aprobada', TIMESTAMP(CURDATE(), '13:30:00')),

-- --- Bloque 14:00 - 15:59 (6 registros) ---
(527, 308, 1, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-527', FALSE, TIMESTAMP(CURDATE(), '14:05:00'), TIMESTAMP(CURDATE(), '14:09:15'), NULL, 1, 'Planeación Sprint Ejecutivo Q4', 'Check-in RFID Portería Principal', TIMESTAMP(CURDATE(), '14:09:15')),
(528, 314, 2, NULL, 3, NULL, 2, NULL, 'CLD-314', 'DEMO-VIS-528', FALSE, TIMESTAMP(CURDATE(), '14:20:00'), TIMESTAMP(CURDATE(), '14:26:40'), NULL, 1, 'Migración Clúster Kubernetes Norte', 'Ingreso vehicular Norte', TIMESTAMP(CURDATE(), '14:26:40')),
(529, 318, 3, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-529', FALSE, TIMESTAMP(CURDATE(), '14:45:00'), TIMESTAMP(CURDATE(), '14:49:10'), NULL, 1, 'Certificación Suite Regresión E2E', 'Torniquetes Torre B', TIMESTAMP(CURDATE(), '14:49:10')),
(530, 335, 1, 4, 3, 4, 4, NULL, 'HVC-335', 'DEMO-VIS-530', FALSE, TIMESTAMP(CURDATE(), '15:10:00'), TIMESTAMP(CURDATE(), '15:15:00'), NULL, 1, 'Ajuste Presión Aire Sala Servidores', 'Contratista climatización en sitio', TIMESTAMP(CURDATE(), '15:15:00')),
(531, 336, 4, 4, 4, 4, 1, NULL, NULL, 'DEMO-VIS-531', FALSE, TIMESTAMP(CURDATE(), '15:30:00'), NULL, NULL, 3, 'Revisión Evidencias Auditoría SOC2', 'Autorización emitida por gerencia', TIMESTAMP(CURDATE(), '15:20:00')),
(532, 330, 3, 4, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-532', FALSE, TIMESTAMP(CURDATE(), '15:45:00'), NULL, NULL, 6, 'Ingreso Adicional Suministros Ópticos', 'Visitante no anunciada en espera de aprobación', TIMESTAMP(CURDATE(), '15:45:00')),

-- --- Bloque 16:00 - 17:59 (5 registros) ---
(533, 319, 3, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-533', FALSE, TIMESTAMP(CURDATE(), '16:05:00'), TIMESTAMP(CURDATE(), '16:10:22'), NULL, 1, 'Mantenimiento Índices Base de Datos', 'Ingreso Torniquetes Torre B', TIMESTAMP(CURDATE(), '16:10:22')),
(534, 324, 4, NULL, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-534', FALSE, TIMESTAMP(CURDATE(), '16:25:00'), TIMESTAMP(CURDATE(), '16:30:05'), NULL, 1, 'Inspección Rutas de Evacuación Piso 8', 'Check-in peatonal principal', TIMESTAMP(CURDATE(), '16:30:05')),
(535, 338, 1, 4, 4, 4, 1, NULL, NULL, 'DEMO-VIS-535', FALSE, TIMESTAMP(CURDATE(), '16:50:00'), NULL, NULL, 3, 'Capacitación Brigada de Emergencias', 'Aprobada para salón múltiple', TIMESTAMP(CURDATE(), '16:40:00')),
(536, 331, 2, 4, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-536', FALSE, TIMESTAMP(CURDATE(), '17:10:00'), NULL, NULL, 6, 'Validación Extraordinaria Control Perimetral', 'Pendiente visto bueno de anfitrión', TIMESTAMP(CURDATE(), '17:10:00')),
(537, 325, 4, 4, 3, NULL, 4, NULL, NULL, 'DEMO-VIS-537', TRUE, TIMESTAMP(CURDATE(), '17:35:00'), NULL, NULL, 7, 'Pase Temporal por Olvido de Carnet RFID', 'Identidad validada en Acceso Mixto Sur', TIMESTAMP(CURDATE(), '17:35:00')),

-- --- Bloque 18:00 - 20:30 (5 registros - Turno vespertino / nocturno) ---
(538, 320, 3, NULL, 3, NULL, 3, NULL, NULL, 'DEMO-VIS-538', FALSE, TIMESTAMP(CURDATE(), '18:10:00'), TIMESTAMP(CURDATE(), '18:14:30'), NULL, 1, 'Guardia Nocturna Telemetría IoT', 'Ingreso Torniquetes Torre B', TIMESTAMP(CURDATE(), '18:14:30')),
(539, 326, 4, NULL, 3, NULL, 2, NULL, 'VIP-326', 'DEMO-VIS-539', FALSE, TIMESTAMP(CURDATE(), '18:40:00'), TIMESTAMP(CURDATE(), '18:45:10'), NULL, 1, 'Sesión Junta Internacional Asia-Pacífico', 'Ingreso Vehicular Norte', TIMESTAMP(CURDATE(), '18:45:10')),
(540, 337, 2, 4, 3, NULL, 2, NULL, 'VAL-337', 'DEMO-VIS-540', FALSE, TIMESTAMP(CURDATE(), '19:05:00'), NULL, NULL, 6, 'Recolección Programada Bóveda Norte', 'Esperando autorización de seguridad corporativa', TIMESTAMP(CURDATE(), '19:05:00')),
(541, 332, 1, 4, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-541', FALSE, TIMESTAMP(CURDATE(), '19:40:00'), NULL, NULL, 6, 'Firma Urgente Otrosí Confidencialidad', 'Solicitada desde recepción principal', TIMESTAMP(CURDATE(), '19:40:00')),
(542, 313, 2, 4, 3, NULL, 1, NULL, NULL, 'DEMO-VIS-542', TRUE, TIMESTAMP(CURDATE(), '20:05:00'), NULL, NULL, 7, 'Reingreso Nocturno con Pase Temporal', 'Pendiente autorización por olvido de credencial', TIMESTAMP(CURDATE(), '20:05:00'));

-- ============================================================================
-- 3. 4 INCIDENTES ACTIVOS ADICIONALES EN `incidentes`
-- Columnas reales: (id, visita_id, reportado_por_id, punto_acceso_id, fecha,
--   severidad ['Baja'|'Media'|'Alta'|'Critica'],
--   estado ['Abierto'|'En Investigacion'|'Cerrado'],
--   descripcion, acciones_tomadas)
-- ============================================================================
INSERT IGNORE INTO incidentes (
    id, visita_id, reportado_por_id, punto_acceso_id, fecha,
    severidad, estado, descripcion, acciones_tomadas
) VALUES
(
    301, 505, 3, 4, TIMESTAMP(CURDATE(), '09:42:00'),
    'Alta', 'Abierto',
    'Activación de sensor perimetral en cuarto de transferencia eléctrica durante maniobra de contratista.',
    'Se aisló preventivamente la esclusa Sur y se desplazó supervisor de ronda para verificación física.'
),
(
    302, 512, 2, 2, TIMESTAMP(CURDATE(), '11:18:00'),
    'Media', 'En Investigacion',
    'Lectura intermitente de tag vehicular UHF en carril 2 de Acceso Vehicular Norte.',
    'Validación manual con lector portátil NFC mientras soporte biométrico revisa antena.'
),
(
    303, 519, 3, 4, TIMESTAMP(CURDATE(), '13:15:00'),
    'Critica', 'Abierto',
    'Intento de ingreso con acompañante no registrado en planilla ARL durante descargue de equipos.',
    'Retención preventiva en garita Sur, notificación inmediata al Centro de Comando y bloqueo temporal.'
),
(
    304, 529, 2, 3, TIMESTAMP(CURDATE(), '16:05:00'),
    'Baja', 'En Investigacion',
    'Doble marcación consecutiva de carnet RFID en Torniquetes Torre B (antipassback activado).',
    'Se verificó identidad del trabajador en cámara cenital y se registró seguimiento en bitácora.'
);

-- ============================================================================
-- 4. EVENTOS RECIENTES EN `bitacora_auditoria` PARA EL FEED DEL DASHBOARD
-- ============================================================================
INSERT IGNORE INTO bitacora_auditoria (
    id, usuario_id, fecha_hora, accion_realizada, tabla_afectada,
    registro_id_afectado, ip_origen, detalles
) VALUES
(501, 1, TIMESTAMP(CURDATE(), '08:00:00'), 'LOGIN_BIOMETRICO_EXITOSO', 'usuarios', 1, '192.168.10.10', '{"metodo": "HUELLA", "mensaje": "Apertura turno Centro de Comando SICA"}'),
(502, 3, TIMESTAMP(CURDATE(), '09:42:10'), 'INCIDENTE_SEGURIDAD_REGISTRADO', 'incidentes', 301, '192.168.10.24', '{"severidad": "Alta", "punto": "Acceso Mixto Sur"}'),
(503, 2, TIMESTAMP(CURDATE(), '13:15:30'), 'ALERTA_CRITICA_PERIMETRO', 'incidentes', 303, '192.168.10.15', '{"severidad": "Critica", "estado": "Abierto"}'),
(504, 3, TIMESTAMP(CURDATE(), '17:35:05'), 'SOLICITUD_PASE_TEMPORAL', 'visitas', 537, '192.168.10.24', '{"documento": "1045800325", "punto": "Acceso Mixto Sur"}'),
(505, 2, TIMESTAMP(CURDATE(), '18:45:12'), 'CHECK_IN_EJECUTIVO_RFID', 'visitas', 539, '192.168.10.15', '{"placa": "VIP-326", "punto": "Acceso Vehicular Norte"}');
