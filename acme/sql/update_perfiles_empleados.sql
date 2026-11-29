-- ============================================================================
-- ACME SICA - Actualización Segura de Perfiles de Empleados y Contratistas
-- Archivo: acme/sql/update_perfiles_empleados.sql
--
-- Propósito:
--   1. Verifica y agrega de forma idempotente la columna `descripcion` (TEXT)
--      en `personas` (conservando `url_foto` para la ruta local del avatar) y
--      `descripcion` / `avatar_path` en `usuarios`.
--   2. Asigna a todos los empleados y contratistas una descripción profesional
--      realista acorde a su rol/área (operaciones, sistemas, logística,
--      administración, seguridad, mantenimiento, I+D) y una ruta de avatar local
--      en `/img/avatars/...` para que ningún perfil quede vacío.
-- ============================================================================

USE sica_db;
SET NAMES utf8mb4;

-- ============================================================================
-- 1. EXTENSIÓN SEGURA E IDEMPOTENTE DE ESQUEMA (MySQL 8.x)
-- ============================================================================
SET @col_personas_desc = (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'personas'
      AND COLUMN_NAME = 'descripcion'
);
SET @sql_personas_desc = IF(
    @col_personas_desc = 0,
    'ALTER TABLE personas ADD COLUMN descripcion TEXT NULL AFTER url_foto',
    'SELECT 1'
);
PREPARE stmt_personas_desc FROM @sql_personas_desc;
EXECUTE stmt_personas_desc;
DEALLOCATE PREPARE stmt_personas_desc;

SET @col_usuarios_avatar = (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'avatar_path'
);
SET @sql_usuarios_avatar = IF(
    @col_usuarios_avatar = 0,
    'ALTER TABLE usuarios ADD COLUMN avatar_path VARCHAR(255) NULL AFTER rostro_token',
    'SELECT 1'
);
PREPARE stmt_usuarios_avatar FROM @sql_usuarios_avatar;
EXECUTE stmt_usuarios_avatar;
DEALLOCATE PREPARE stmt_usuarios_avatar;

SET @col_usuarios_desc = (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'usuarios'
      AND COLUMN_NAME = 'descripcion'
);
SET @sql_usuarios_desc = IF(
    @col_usuarios_desc = 0,
    'ALTER TABLE usuarios ADD COLUMN descripcion TEXT NULL AFTER avatar_path',
    'SELECT 1'
);
PREPARE stmt_usuarios_desc FROM @sql_usuarios_desc;
EXECUTE stmt_usuarios_desc;
DEALLOCATE PREPARE stmt_usuarios_desc;

-- ============================================================================
-- 2. PERFILES DE PERSONAS BASE (database/data.sql - IDs 1..6)
-- ============================================================================
UPDATE personas SET
    url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Ingeniero Senior de Sistemas de Control en Acme Corporation. Responsable de la arquitectura de servicios críticos, integración con torniquetes biométricos y continuidad operativa en Torre Principal.'
WHERE documento_identidad = '10102020';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Auditora Externa Senior delegada para revisiones financieras y de cumplimiento normativo en Industrias Wayne. Certificada en controles internos SOX y aseguramiento de procesos corporativos.'
WHERE documento_identidad = '20203030';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-logistica-m.png',
    descripcion = 'Coordinador de abastecimiento y transporte especializado de última milla para Cyberdyne Systems. Gestiona entregas técnicas de hardware y trazabilidad en muelles de carga.'
WHERE documento_identidad = '30304040';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-seguridad-m.png',
    descripcion = 'Extrabajador del área operativa con credencial revocada permanentemente por políticas de seguridad patrimonial. Registro mantenido para control estricto de alertas en porterías.'
WHERE documento_identidad = '40405050';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-sistemas-f.png',
    descripcion = 'Analista de Infraestructura TI y soporte de plataforma en Acme Corporation. Administra redes corporativas, directorios de identidad y monitoreo preventivo de servicios internos.'
WHERE documento_identidad = '50506060';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Contratista líder de obras civiles y cableado estructurado certificado en trabajo en alturas para Stark Tech Solutions. Supervisa adecuaciones físicas en pisos técnicos.'
WHERE documento_identidad = '60607070';

-- ============================================================================
-- 3. PERFILES DE EMPLEADOS Y CONTRATISTAS (seed_20_empleados.sql - Docs 1032450101..120)
-- ============================================================================
UPDATE personas SET
    url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Arquitecto Cloud corporativo especializado en despliegues híbridos de alta disponibilidad, cifrado de datos en tránsito y resiliencia multi-región para la plataforma ACME.'
WHERE documento_identidad = '1032450101';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-seguridad-f.png',
    descripcion = 'Líder de Ciberseguridad y gobierno de accesos. Dirige las políticas Zero-Trust, gestión de vulnerabilidades y respuesta ante incidentes en el Centro de Comando ACME.'
WHERE documento_identidad = '1032450102';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-investigacion.png',
    descripcion = 'Ingeniero de Datos encargado de los pipelines analíticos de telemetría de acceso, pronóstico de ocupación horaria y tableros ejecutivos en tiempo real.'
WHERE documento_identidad = '1032450103';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Analista Financiera de planeación y control presupuestal en Acme Corporation. Administra contratos con proveedores de seguridad física y tecnología.'
WHERE documento_identidad = '1032450104';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Especialista DevOps responsable de automatización CI/CD, observabilidad de contenedores y despliegue seguro de servicios internos en Industrias Wayne.'
WHERE documento_identidad = '1032450105';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-operaciones-f.png',
    descripcion = 'Gerente de Proyectos PMP enfocada en transformación operativa, coordinación interempresarial y seguimiento de hitos estratégicos en Torre Norte.'
WHERE documento_identidad = '1032450106';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Ingeniero Electrónico de sistemas embebidos y controladores RFID/NFC. Supervisa la calibración de lectoras de proximidad y sensores ópticos de acceso.'
WHERE documento_identidad = '1032450107';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Coordinadora Legal corporativa especializada en protección de datos personales (Habeas Data biométrico), contratos mercantiles y cumplimiento regulatorio.'
WHERE documento_identidad = '1032450108';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-investigacion.png',
    descripcion = 'Investigador en Inteligencia Artificial aplicada a visión por computador, verificación facial antifraude y detección temprana de anomalías perimetrales.'
WHERE documento_identidad = '1032450109';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-sistemas-f.png',
    descripcion = 'Ingeniera QA Automation encargada de pruebas de regresión automatizadas, validación de reglas de negocio y aseguramiento de calidad de software crítico.'
WHERE documento_identidad = '1032450110';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Administrador de Redes y telecomunicaciones en Cyberdyne Systems. Gestiona segmentación VLAN para dispositivos IoT de seguridad, enlaces redundantes y firewalls.'
WHERE documento_identidad = '1032450111';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-operaciones-f.png',
    descripcion = 'Diseñadora Industrial de dispositivos ergonómicos y quioscos interactivos de autogestión para recepción corporativa en Stark Tech Solutions.'
WHERE documento_identidad = '1032450112';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-operaciones-m.png',
    descripcion = 'Ingeniero Mecatrónico de planta encargado del mantenimiento de barreras vehiculares automatizadas, actuadores neumáticos y esclusas peatonales.'
WHERE documento_identidad = '1032450113';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-logistica-f.png',
    descripcion = 'Analista de Operaciones y flujo logístico en complejo empresarial. Coordina programación de visitas corporativas, asignación de salas y control de capacidad.'
WHERE documento_identidad = '1032450114';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Especialista externo en climatización de precisión (HVAC) y enfriamiento líquido para centros de cómputo de misión crítica en Torre Principal.'
WHERE documento_identidad = '1032450115';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-seguridad-f.png',
    descripcion = 'Consultora líder ISO/IEC 27001 encargada de auditorías de seguridad de la información, evaluación de controles físicos en garitas y gestión de riesgos.'
WHERE documento_identidad = '1032450116';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Técnico certificador de enlaces troncales de fibra óptica monomodo e interconexión de cuartos de telecomunicaciones entre torres del complejo.'
WHERE documento_identidad = '1032450117';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Auditora Ambiental encargada de inspecciones de eficiencia energética, manejo integral de residuos electrónicos y sostenibilidad del campus ACME.'
WHERE documento_identidad = '1032450118';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Especialista de soporte biométrico certificado en terminales dactilares ópticos y cámaras de reconocimiento facial para control de acceso físico.'
WHERE documento_identidad = '1032450119';

UPDATE personas SET
    url_foto = '/img/avatars/avatar-logistica-m.png',
    descripcion = 'Contratista de servicios técnicos generales con ingreso temporalmente suspendido hasta la actualización y validación de póliza ARL vigente por RRHH.'
WHERE documento_identidad = '1032450120';

-- ============================================================================
-- 4. PERFILES DE DEMO EJECUTIVA (seed_dashboard_demo.sql - Docs 1045800301..338)
-- ============================================================================
UPDATE personas SET url_foto = '/img/avatars/avatar-ejecutivo.png',
    descripcion = 'Director General de Planta en Acme Corporation. Supervisa la operación integral del complejo industrial, protocolos de continuidad de negocio y coordinación ejecutiva de seguridad.'
WHERE documento_identidad = '1045800301';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-f.png',
    descripcion = 'Arquitecta de Software empresarial líder del ecosistema SICA. Diseña componentes desacoplados bajo Arquitectura Hexagonal, alta concurrencia y estándares de calidad.'
WHERE documento_identidad = '1045800302';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Líder de Ingeniería de Confiabilidad (SRE). Garantiza acuerdos de nivel de servicio (SLA 99.95%), monitoreo proactivo de bases de datos MySQL y respuesta inmediata.'
WHERE documento_identidad = '1045800303';

UPDATE personas SET url_foto = '/img/avatars/avatar-investigacion.png',
    descripcion = 'Científica de Datos enfocada en modelado estadístico de flujos peatonales y vehiculares, detección de patrones atípicos y optimización de tiempos en portería.'
WHERE documento_identidad = '1045800304';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-m.png',
    descripcion = 'Especialista de Seguridad Ofensiva (Red Team). Ejecuta simulaciones autorizadas de intrusión lógica y física para fortalecer los controles del complejo ACME.'
WHERE documento_identidad = '1045800305';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-f.png',
    descripcion = 'Analista de Cumplimiento y Gobierno Corporativo. Verifica la trazabilidad forense de la bitácora de auditoría y la segregación de funciones RBAC.'
WHERE documento_identidad = '1045800306';

UPDATE personas SET url_foto = '/img/avatars/avatar-operaciones-m.png',
    descripcion = 'Ingeniero de Automatización Industrial encargado de sistemas SCADA, integración PLC de puertas motorizadas y telemetría energética del campus.'
WHERE documento_identidad = '1045800307';

UPDATE personas SET url_foto = '/img/avatars/avatar-operaciones-f.png',
    descripcion = 'Product Owner de soluciones digitales internas. Prioriza mejoras de experiencia de usuario para guardas, anfitriones corporativos y brigadas de emergencia.'
WHERE documento_identidad = '1045800308';

UPDATE personas SET url_foto = '/img/avatars/avatar-operaciones-m.png',
    descripcion = 'Ingeniero Estructural Senior en Industrias Wayne. Dirige evaluaciones sismorresistentes, mantenimiento de fachadas y seguridad física de edificaciones.'
WHERE documento_identidad = '1045800309';

UPDATE personas SET url_foto = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Gerente Financiera Regional en Industrias Wayne. Lidera la estrategia fiscal, tesorería corporativa y comités de inversión en infraestructura.'
WHERE documento_identidad = '1045800310';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-m.png',
    descripcion = 'Analista SOC Nivel 3 especializado en correlación de eventos SIEM, análisis forense digital y contención de amenazas avanzadas en tiempo real.'
WHERE documento_identidad = '1045800311';

UPDATE personas SET url_foto = '/img/avatars/avatar-logistica-f.png',
    descripcion = 'Coordinadora de Logística Corporativa encargada del control de flota vehicular, agendamiento de muelles de recibo y despacho intersedes.'
WHERE documento_identidad = '1045800312';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Desarrollador Backend Java especializado en persistencia transaccional JDBC, optimización de consultas SQL e integración de servicios empresariales.'
WHERE documento_identidad = '1045800313';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-f.png',
    descripcion = 'Especialista en Infraestructura Cloud y contenedores Docker. Administra entornos reproducibles de base de datos, respaldos cifrados y recuperación ante desastres.'
WHERE documento_identidad = '1045800314';

UPDATE personas SET url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Jefe de Mantenimiento Electromecánico en Cyberdyne Systems. Coordina planes preventivos de ascensores, plantas de emergencia y subestaciones.'
WHERE documento_identidad = '1045800315';

UPDATE personas SET url_foto = '/img/avatars/avatar-investigacion.png',
    descripcion = 'Investigadora Principal del Laboratorio de Robótica Autónoma en Torre B. Desarrolla sistemas de navegación segura y sensores colaborativos.'
WHERE documento_identidad = '1045800316';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Ingeniero de Firmware para hardware criptográfico y tarjetas inteligentes ISO 14443A. Optimiza tiempos de lectura sin contacto en torniquetes.'
WHERE documento_identidad = '1045800317';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-f.png',
    descripcion = 'Líder de Aseguramiento de Calidad (QA). Define matrices de validación de entrada, pruebas unitarias automatizadas y certificación funcional pre-producción.'
WHERE documento_identidad = '1045800318';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Administrador de Bases de Datos (DBA) MySQL. Gestiona afinamiento de índices, vistas operativas de evacuación, triggers de auditoría inmutable y seguridad.'
WHERE documento_identidad = '1045800319';

UPDATE personas SET url_foto = '/img/avatars/avatar-operaciones-f.png',
    descripcion = 'Especialista en Telemetría IoT y redes de sensores industriales. Monitorea variables ambientales y alertas tempranas en cuartos técnicos 24/7.'
WHERE documento_identidad = '1045800320';

UPDATE personas SET url_foto = '/img/avatars/avatar-ejecutivo.png',
    descripcion = 'Director de Investigación y Desarrollo (I+D) en Stark Tech Solutions. Lidera programas de innovación tecnológica, patentes industriales y alianzas estratégicas.'
WHERE documento_identidad = '1045800321';

UPDATE personas SET url_foto = '/img/avatars/avatar-investigacion.png',
    descripcion = 'Ingeniera Aeroespacial especializada en simulación computacional de materiales compuestos y pruebas de estrés mecánico en laboratorios de Torre Sur.'
WHERE documento_identidad = '1045800322';

UPDATE personas SET url_foto = '/img/avatars/avatar-operaciones-m.png',
    descripcion = 'Diseñador Senior CAD/CAM encargado de modelado paramétrico 3D, manufactura aditiva de prototipos y documentación técnica de ingeniería.'
WHERE documento_identidad = '1045800323';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-f.png',
    descripcion = 'Analista de Seguridad y Salud en el Trabajo (SST). Lidera planes de evacuación, señalización táctica, simulacros multiempresa y brigadas de emergencia.'
WHERE documento_identidad = '1045800324';

UPDATE personas SET url_foto = '/img/avatars/avatar-sistemas-m.png',
    descripcion = 'Especialista en Redes Industriales OT/IT. Administra protocolos determinísticos, conmutadores rugerizados y enlaces seguros de telecontrol.'
WHERE documento_identidad = '1045800325';

UPDATE personas SET url_foto = '/img/avatars/avatar-ejecutivo.png',
    descripcion = 'Ejecutiva de Relaciones Corporativas Internacionales en Stark Tech Solutions. Coordina misiones empresariales, visitas diplomáticas y convenios globales.'
WHERE documento_identidad = '1045800326';

UPDATE personas SET url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Contratista certificado en redes eléctricas de media y alta tensión. Ejecuta termografía infrarroja y mantenimiento preventivo en subestaciones del complejo.'
WHERE documento_identidad = '1045800327';

UPDATE personas SET url_foto = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Consultora externa de auditoría financiera y tributaria asignada a revisiones trimestrales de cumplimiento contable en empresas alojadas.'
WHERE documento_identidad = '1045800328';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-m.png',
    descripcion = 'Especialista externo en sistemas CCTV IP, analítica de video LPR para lectura de placas vehiculares e integración de domos perimetrales.'
WHERE documento_identidad = '1045800329';

UPDATE personas SET url_foto = '/img/avatars/avatar-logistica-f.png',
    descripcion = 'Ejecutiva logística proveedora de infraestructura física para centros de datos, gabinetes de alta densidad y suministros ópticos certificados.'
WHERE documento_identidad = '1045800330';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-m.png',
    descripcion = 'Inspector externo de seguridad física y vulnerabilidad perimetral. Evalúa protocolos de control en garitas, rondas y barreras vehiculares.'
WHERE documento_identidad = '1045800331';

UPDATE personas SET url_foto = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Asesora jurídica externa en derecho corporativo, propiedad intelectual y acuerdos de confidencialidad (NDA) para proyectos tecnológicos.'
WHERE documento_identidad = '1045800332';

UPDATE personas SET url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Ingeniero especialista en sistemas de potencia ininterrumpida (UPS), bancos de baterías estacionarias y transferencia automática de energía.'
WHERE documento_identidad = '1045800333';

UPDATE personas SET url_foto = '/img/avatars/avatar-operaciones-f.png',
    descripcion = 'Arquitecta preventa de soluciones Cloud empresariales acreditada para sesiones técnicas con equipos de tecnología alojados en Torre B.'
WHERE documento_identidad = '1045800334';

UPDATE personas SET url_foto = '/img/avatars/avatar-mantenimiento-m.png',
    descripcion = 'Técnico especialista en unidades manejadoras de aire y control de humedad relativa para salas de servidores y laboratorios electrónicos.'
WHERE documento_identidad = '1045800335';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-f.png',
    descripcion = 'Auditora externa acreditada en certificaciones SOC 2 Tipo II para verificación de controles de disponibilidad, confidencialidad y acceso físico.'
WHERE documento_identidad = '1045800336';

UPDATE personas SET url_foto = '/img/avatars/avatar-logistica-m.png',
    descripcion = 'Operador certificado de transporte seguro de valores y custodia documental con protocolo especial de ingreso por Acceso Vehicular Norte.'
WHERE documento_identidad = '1045800337';

UPDATE personas SET url_foto = '/img/avatars/avatar-seguridad-f.png',
    descripcion = 'Asesora especializada en prevención de riesgos laborales (ARL), capacitación de brigadistas e inspección de puntos de encuentro para evacuación.'
WHERE documento_identidad = '1045800338';

-- ============================================================================
-- 5. COBERTURA GARANTIZADA PARA CUALQUIER REGISTRO ADICIONAL SIN FOTO/DESCRIPCIÓN
-- ============================================================================
UPDATE personas
SET url_foto = CASE
        WHEN tipo_persona = 'Trabajador' AND MOD(id, 4) = 0 THEN '/img/avatars/avatar-ejecutivo.png'
        WHEN tipo_persona = 'Trabajador' AND MOD(id, 4) = 1 THEN '/img/avatars/avatar-sistemas-m.png'
        WHEN tipo_persona = 'Trabajador' AND MOD(id, 4) = 2 THEN '/img/avatars/avatar-operaciones-f.png'
        WHEN tipo_persona = 'Trabajador' THEN '/img/avatars/avatar-seguridad-m.png'
        WHEN MOD(id, 3) = 0 THEN '/img/avatars/avatar-logistica-m.png'
        WHEN MOD(id, 3) = 1 THEN '/img/avatars/avatar-administracion-f.png'
        ELSE '/img/avatars/avatar-mantenimiento-m.png'
    END
WHERE url_foto IS NULL OR TRIM(url_foto) = '';

UPDATE personas
SET descripcion = CASE
        WHEN tipo_persona = 'Trabajador' THEN CONCAT('Colaborador corporativo acreditado en el complejo ACME (', nombre, '). Cuenta con autorización operativa para actividades técnicas y administrativas en su sede asignada.')
        ELSE CONCAT('Visitante / contratista externo registrado en SICA (', nombre, '). Ingreso sujeto a validación en portería y trazabilidad de seguridad.')
    END
WHERE descripcion IS NULL OR TRIM(descripcion) = '';

-- ============================================================================
-- 6. PERFILES DE USUARIOS OPERADORES DEL SISTEMA (`usuarios`)
-- ============================================================================
UPDATE usuarios SET
    avatar_path = '/img/avatars/avatar-ejecutivo.png',
    descripcion = 'Administrador General de la plataforma SICA con privilegios completos de configuración, auditoría forense y gobierno de seguridad.'
WHERE email = 'admin@acme.com';

UPDATE usuarios SET
    avatar_path = '/img/avatars/avatar-seguridad-m.png',
    descripcion = 'Supervisor táctico de seguridad física encargado de monitoreo de incidentes, autorizaciones extraordinarias y coordinación de evacuación.'
WHERE email IN ('supervisor@acme.com', 'cvega@acme.com');

UPDATE usuarios SET
    avatar_path = '/img/avatars/avatar-operaciones-m.png',
    descripcion = 'Oficial operativo de portería responsable de validación documental, lectura RFID/NFC, control vehicular y registro temprano de novedades.'
WHERE email IN ('guarda@acme.com', 'dortiz@acme.com');

UPDATE usuarios SET
    avatar_path = '/img/avatars/avatar-administracion-f.png',
    descripcion = 'Funcionario enlace de empresa alojada facultado para pre-registrar invitados corporativos y aprobar solicitudes de ingreso en tiempo real.'
WHERE email IN ('funcionario@acme.com', 'spardo@wayne.com');

UPDATE usuarios SET
    avatar_path = '/img/avatars/avatar-operaciones-f.png',
    descripcion = 'Directora de Recursos Humanos responsable del enrolamiento biométrico, emisión de credenciales RFID y administración del directorio de personal.'
WHERE email = 'rrhh@acme.com';
