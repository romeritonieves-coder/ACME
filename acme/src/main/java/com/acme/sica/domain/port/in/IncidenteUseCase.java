package com.acme.sica.domain.port.in;

import com.acme.sica.dto.IncidenteDto;
import com.acme.sica.model.Usuario;

import java.util.List;

/**
 * Puerto de entrada para registro y gestión de Incidentes de seguridad.
 */
public interface IncidenteUseCase {

    List<IncidenteDto> listarTodos();

    IncidenteDto registrarIncidente(IncidenteDto dto, Usuario usuarioOperador);

    IncidenteDto actualizarEstado(Integer incidenteId, String nuevoEstado, String accionesTomadas, Usuario usuarioOperador);

    void eliminarIncidente(Integer incidenteId, Usuario usuarioOperador);
}
