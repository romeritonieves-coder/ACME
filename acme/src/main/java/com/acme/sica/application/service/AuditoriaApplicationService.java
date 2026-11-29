package com.acme.sica.application.service;

import com.acme.sica.domain.port.in.AuditoriaUseCase;
import com.acme.sica.domain.port.out.BitacoraAuditoriaRepositoryPort;
import com.acme.sica.model.BitacoraAuditoria;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.SessionManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Servicio de aplicación hexagonal para la Bitácora Forense de Auditoría.
 * Depende únicamente de BitacoraAuditoriaRepositoryPort.
 */
public final class AuditoriaApplicationService implements AuditoriaUseCase {
    private final BitacoraAuditoriaRepositoryPort bitacoraPort;
    private final SessionManager sessionManager;

    public AuditoriaApplicationService(BitacoraAuditoriaRepositoryPort bitacoraPort,
                                       SessionManager sessionManager) {
        this.bitacoraPort = bitacoraPort;
        this.sessionManager = sessionManager;
    }

    @Override
    public void registrarEvento(Usuario usuario, String accion, String tabla, Integer registroId,
                                String ipOrigen, Map<String, Object> detalles) {
        BitacoraAuditoria audit = BitacoraAuditoria.builder()
                .usuario(usuario)
                .fechaHora(LocalDateTime.now())
                .accionRealizada(accion)
                .tablaAfectada(tabla)
                .registroIdAfectado(registroId)
                .ipOrigen(ipOrigen == null || ipOrigen.isBlank() ? "127.0.0.1" : ipOrigen)
                .detalles(toJson(detalles))
                .build();
        bitacoraPort.save(audit);
    }

    @Override
    public List<BitacoraAuditoria> obtenerUltimosEventos() {
        sessionManager.requirePermission("AUDITORIA_VER");
        return bitacoraPort.findTop100ByOrderByFechaHoraDesc();
    }

    private static String toJson(Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return "{}";
        }
        return values.entrySet().stream()
                .map(entry -> quote(entry.getKey()) + ":" + quote(String.valueOf(entry.getValue())))
                .collect(Collectors.joining(",", "{", "}"));
    }

    private static String quote(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (char character : value.toCharArray()) {
            switch (character) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (character < 0x20) {
                        json.append(String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
                }
            }
        }
        return json.append('"').toString();
    }
}
