package com.acme.sica.domain.validation;

import com.acme.sica.domain.exception.ValidationException;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validador central estricto de entradas numéricas, identificadores, documentos,
 * teléfonos, NIT, correos, aforos y rangos de fechas para el dominio y la UI de SICA.
 * Nunca propaga NumberFormatException ni DateTimeParseException sin controlar.
 */
public final class InputValidator {
    public static final int MIN_DOC_DIGITS = 6;
    public static final int MAX_DOC_DIGITS = 15;
    public static final int MIN_PHONE_DIGITS = 7;
    public static final int MAX_PHONE_DIGITS = 15;
    public static final int MIN_AFORO = 1;
    public static final int MAX_AFORO = 5000;

    private static final Pattern SIGNED_INTEGER = Pattern.compile("^[+-]?\\d+$");
    private static final Pattern DIGITS_ONLY = Pattern.compile("^\\d+$");
    private static final Pattern HAS_LETTER = Pattern.compile(".*[\\p{L}].*");
    private static final Pattern PHONE_ALLOWED = Pattern.compile("^\\+?[\\d\\s()-]+$");
    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern RFID_PATTERN =
            Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{3,39}$");
    private static final Pattern NIT_PATTERN =
            Pattern.compile("^(?:NIT-)?\\d{6,15}(?:-\\d)?$", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter STRICT_ISO_DATE =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private static final Set<String> VALID_TIPO_PERSONA = Set.of("Trabajador", "Invitado");
    private static final Set<String> VALID_SEVERIDAD = Set.of("Baja", "Media", "Alta", "Critica");
    private static final Set<String> VALID_ESTADO_INCIDENTE = Set.of("Abierto", "En Investigacion", "Cerrado");

    private InputValidator() {
    }

    /**
     * Parsea un entero obligatorio mayor que cero (> 0) desde texto de usuario.
     */
    public static Integer parseRequiredPositiveId(String raw, String fieldKey, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldKey,
                    "El campo " + fieldLabel + " es obligatorio.");
        }
        return parsePositiveIntegerInternal(raw.trim(), fieldKey, fieldLabel);
    }

    /**
     * Parsea un entero opcional mayor que cero (> 0); retorna null si está vacío.
     */
    public static Integer parseOptionalPositiveId(String raw, String fieldKey, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return parsePositiveIntegerInternal(raw.trim(), fieldKey, fieldLabel);
    }

    private static Integer parsePositiveIntegerInternal(String trimmed, String fieldKey, String fieldLabel) {
        if (!SIGNED_INTEGER.matcher(trimmed).matches()) {
            throw new ValidationException(fieldKey,
                    "El campo " + fieldLabel + " solo admite números válidos.");
        }
        final long parsed;
        try {
            parsed = Long.parseLong(trimmed);
        } catch (NumberFormatException overflow) {
            throw new ValidationException(fieldKey,
                    "El valor de " + fieldLabel + " está fuera del rango numérico permitido.");
        }
        if (parsed <= 0) {
            throw new ValidationException(fieldKey,
                    "El campo " + fieldLabel + " debe ser un número entero mayor que cero.");
        }
        if (parsed > Integer.MAX_VALUE) {
            throw new ValidationException(fieldKey,
                    "El valor de " + fieldLabel + " excede el límite máximo permitido.");
        }
        return (int) parsed;
    }

    /**
     * Valida un identificador numérico ya recibido en la capa de aplicación/dominio.
     */
    public static Integer validatePositiveId(Integer value, String fieldKey, String fieldLabel, boolean required) {
        if (value == null) {
            if (required) {
                throw new ValidationException(fieldKey,
                        "El campo " + fieldLabel + " es obligatorio.");
            }
            return null;
        }
        if (value <= 0) {
            throw new ValidationException(fieldKey,
                    "El campo " + fieldLabel + " debe ser un número entero mayor que cero.");
        }
        return value;
    }

    /**
     * Valida estrictamente un documento de identidad: solo dígitos (6 a 15), no negativo ni puros ceros.
     */
    public static String validateDocumentoIdentidad(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldKey,
                    "El campo Documento de identidad es obligatorio.");
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("-")) {
            throw new ValidationException(fieldKey,
                    "El campo Documento de identidad no admite números negativos.");
        }
        if (!DIGITS_ONLY.matcher(trimmed).matches()) {
            throw new ValidationException(fieldKey,
                    "El campo Documento de identidad solo admite números válidos (sin letras ni símbolos).");
        }
        if (trimmed.length() < MIN_DOC_DIGITS || trimmed.length() > MAX_DOC_DIGITS) {
            throw new ValidationException(fieldKey,
                    "El documento de identidad debe tener entre " + MIN_DOC_DIGITS
                            + " y " + MAX_DOC_DIGITS + " dígitos.");
        }
        if (trimmed.chars().allMatch(ch -> ch == '0')) {
            throw new ValidationException(fieldKey,
                    "El documento de identidad no puede ser cero.");
        }
        return trimmed;
    }

    /**
     * Valida un número telefónico: sin letras, no negativo ni cero, entre 7 y 15 dígitos efectivos.
     */
    public static String validateTelefono(String raw, String fieldKey, boolean required) {
        if (raw == null || raw.isBlank()) {
            if (required) {
                throw new ValidationException(fieldKey, "El campo Teléfono es obligatorio.");
            }
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("-")) {
            throw new ValidationException(fieldKey, "El campo Teléfono no admite números negativos.");
        }
        if (HAS_LETTER.matcher(trimmed).matches() || !PHONE_ALLOWED.matcher(trimmed).matches()) {
            throw new ValidationException(fieldKey,
                    "El campo Teléfono solo admite números válidos.");
        }
        String digitsOnly = trimmed.replaceAll("\\D", "");
        if (digitsOnly.length() < MIN_PHONE_DIGITS || digitsOnly.length() > MAX_PHONE_DIGITS) {
            throw new ValidationException(fieldKey,
                    "El campo Teléfono debe contener entre " + MIN_PHONE_DIGITS
                            + " y " + MAX_PHONE_DIGITS + " dígitos.");
        }
        if (digitsOnly.chars().allMatch(ch -> ch == '0')) {
            throw new ValidationException(fieldKey, "El número de teléfono no puede estar compuesto solo por ceros.");
        }
        return trimmed;
    }

    /**
     * Valida el NIT empresarial (ej. 900123456-1, 900123456 o NIT-900123456-1).
     */
    public static String validateNit(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldKey, "El campo NIT es obligatorio.");
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.startsWith("-")) {
            throw new ValidationException(fieldKey, "El campo NIT no admite valores negativos.");
        }
        if (!NIT_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldKey,
                    "El campo NIT solo admite formato numérico válido (6 a 15 dígitos, ej. 900123456-1).");
        }
        String digitsOnly = trimmed.replaceAll("\\D", "");
        if (digitsOnly.chars().allMatch(ch -> ch == '0')) {
            throw new ValidationException(fieldKey, "El campo NIT no puede ser cero.");
        }
        return trimmed;
    }

    /**
     * Valida nombres de personas, usuarios o empresas evitando cadenas vacías o puramente numéricas.
     */
    public static String validateNombre(String raw, String fieldKey, String fieldLabel, int minLen, int maxLen) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldKey, "El campo " + fieldLabel + " es obligatorio.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() < minLen || trimmed.length() > maxLen) {
            throw new ValidationException(fieldKey,
                    "El campo " + fieldLabel + " debe tener entre " + minLen + " y " + maxLen + " caracteres.");
        }
        if (!HAS_LETTER.matcher(trimmed).matches()) {
            throw new ValidationException(fieldKey,
                    "El campo " + fieldLabel + " debe contener letras válidas y no solo números o símbolos.");
        }
        return trimmed;
    }

    public static String validateOptionalContacto(String raw, String fieldKey, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return validateNombre(raw, fieldKey, fieldLabel, 3, 100);
    }

    /**
     * Valida correo electrónico corporativo.
     */
    public static String validateEmail(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldKey, "El campo Correo electrónico es obligatorio.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 100 || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldKey,
                    "Ingrese un correo electrónico válido (ej. usuario@acme.com).");
        }
        return trimmed;
    }

    /**
     * Valida código opcional de tarjeta RFID/NFC.
     */
    public static String validateOptionalRfid(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (!RFID_PATTERN.matcher(trimmed).matches()) {
            throw new ValidationException(fieldKey,
                    "El código de tarjeta RFID debe tener entre 4 y 40 caracteres alfanuméricos o guiones.");
        }
        return trimmed;
    }

    /**
     * Valida referencia opcional de fotografía/avatar: acepta ruta de recurso local (/img/...),
     * ruta/URI de archivo de imagen en disco (.png/.jpg/.jpeg/.gif/.bmp) o URL HTTP/HTTPS válida.
     */
    public static String validateOptionalFotoRef(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 255) {
            throw new ValidationException(fieldKey, "La ruta o URL de fotografía no puede exceder 255 caracteres.");
        }
        if (trimmed.startsWith("/img/")) {
            if (!hasSupportedImageExtension(trimmed)) {
                throw new ValidationException(fieldKey,
                        "El avatar local debe ser una imagen válida (.png, .jpg, .jpeg o .gif).");
            }
            return trimmed;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return validateOptionalHttpUrl(trimmed, fieldKey);
        }
        if (hasSupportedImageExtension(trimmed)
                && (lower.startsWith("file:") || trimmed.contains("/") || trimmed.contains("\\"))) {
            return trimmed;
        }
        throw new ValidationException(fieldKey,
                "Ingrese una ruta de avatar (/img/avatars/...), seleccione una imagen local o use una URL http(s)://.");
    }

    private static boolean hasSupportedImageExtension(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        int queryIdx = lower.indexOf('?');
        if (queryIdx > 0) {
            lower = lower.substring(0, queryIdx);
        }
        return lower.endsWith(".png") || lower.endsWith(".jpg")
                || lower.endsWith(".jpeg") || lower.endsWith(".gif") || lower.endsWith(".bmp");
    }

    /**
     * Valida descripción profesional opcional de persona/empleado (máximo 1000 caracteres).
     */
    public static String validateOptionalDescripcion(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 1000) {
            throw new ValidationException(fieldKey,
                    "La descripción del perfil no puede superar 1000 caracteres.");
        }
        return trimmed;
    }

    /**
     * Valida URL opcional HTTP/HTTPS para fotografía.
     */
    public static String validateOptionalHttpUrl(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 255) {
            throw new ValidationException(fieldKey, "La URL de fotografía no puede exceder 255 caracteres.");
        }
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
                    || uri.getHost() == null || uri.getHost().isBlank()) {
                throw new ValidationException(fieldKey,
                        "La URL de fotografía debe comenzar con http:// o https:// y tener un dominio válido.");
            }
            return trimmed;
        } catch (IllegalArgumentException invalidUri) {
            throw new ValidationException(fieldKey,
                    "La URL de fotografía tiene un formato inválido.");
        }
    }

    /**
     * Valida y parsea aforo o capacidad máxima desde texto o entero (1 .. 5000).
     */
    public static int parseAforo(String raw, String fieldKey) {
        Integer parsed = parseRequiredPositiveId(raw, fieldKey, "Aforo máximo");
        return validateAforo(parsed, fieldKey);
    }

    public static int validateAforo(int aforo, String fieldKey) {
        if (aforo < MIN_AFORO || aforo > MAX_AFORO) {
            throw new ValidationException(fieldKey,
                    "El aforo debe estar entre " + MIN_AFORO + " y " + MAX_AFORO + " personas.");
        }
        return aforo;
    }

    /**
     * Parsea una fecha opcional en formato estricto AAAA-MM-DD verificando coherencia de calendario.
     */
    public static LocalDate parseOptionalIsoDate(String raw, String fieldKey, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            LocalDate date = LocalDate.parse(trimmed, STRICT_ISO_DATE);
            if (date.getYear() < 2000 || date.getYear() > 2100) {
                throw new ValidationException(fieldKey,
                        "El año en " + fieldLabel + " debe estar entre 2000 y 2100.");
            }
            return date;
        } catch (DateTimeParseException ex) {
            throw new ValidationException(fieldKey,
                    "El campo " + fieldLabel + " debe tener una fecha válida en formato AAAA-MM-DD.");
        }
    }

    /**
     * Verifica coherencia cronológica entre fecha de entrada y salida.
     */
    public static void validateCoherentTimestamps(LocalDateTime entrada, LocalDateTime salida, String fieldKey) {
        if (entrada != null && salida != null && salida.isBefore(entrada)) {
            throw new ValidationException(fieldKey,
                    "La fecha/hora de salida no puede ser anterior a la fecha/hora de entrada.");
        }
    }

    public static String validateTipoPersona(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            return "Invitado";
        }
        String trimmed = raw.trim();
        for (String valid : VALID_TIPO_PERSONA) {
            if (valid.equalsIgnoreCase(trimmed)) {
                return valid;
            }
        }
        throw new ValidationException(fieldKey,
                "El tipo de persona debe ser 'Trabajador' o 'Invitado'.");
    }

    public static String validateSeveridad(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            return "Media";
        }
        String trimmed = raw.trim();
        for (String valid : VALID_SEVERIDAD) {
            if (valid.equalsIgnoreCase(trimmed)) {
                return valid;
            }
        }
        throw new ValidationException(fieldKey,
                "La severidad debe ser Baja, Media, Alta o Critica.");
    }

    public static String validateEstadoIncidente(String raw, String fieldKey) {
        if (raw == null || raw.isBlank()) {
            throw new ValidationException(fieldKey, "El estado del incidente es obligatorio.");
        }
        String trimmed = raw.trim();
        for (String valid : VALID_ESTADO_INCIDENTE) {
            if (valid.equalsIgnoreCase(trimmed)) {
                return valid;
            }
        }
        throw new ValidationException(fieldKey,
                "El estado del incidente debe ser Abierto, En Investigacion o Cerrado.");
    }
}
