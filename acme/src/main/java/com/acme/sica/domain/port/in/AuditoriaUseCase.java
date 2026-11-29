package com.acme.sica.domain.port.in;

import com.acme.sica.model.BitacoraAuditoria;
import com.acme.sica.model.Usuario;

import java.util.List;
import java.util.Map;

/**
 * Puerto de entrada para consulta y registro en la Bitácora Forense de Auditoría.
 */
public interface AuditoriaUseCase {

    void registrarEvento(Usuario usuario, String accion, String tabla, Integer registroId,
                         String ipOrigen, Map<String, Object> detalles);

    List<BitacoraAuditoria> obtenerUltimosEventos();
}
