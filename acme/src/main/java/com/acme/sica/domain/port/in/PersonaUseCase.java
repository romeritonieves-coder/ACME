package com.acme.sica.domain.port.in;

import com.acme.sica.dto.PersonaDto;
import com.acme.sica.model.Usuario;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de entrada para gestión y consulta del directorio de Personas.
 */
public interface PersonaUseCase {

    Optional<PersonaDto> buscarPorDocumento(String documento);

    Optional<PersonaDto> buscarPorTarjetaRfidODocumento(String codigoTarjeta);

    List<PersonaDto> listarConTarjetaRfid();

    List<PersonaDto> buscarPersonas(String query);

    PersonaDto cambiarEstadoAcceso(Integer personaId, String nuevoEstado, String motivoRestriccion, Usuario operador);

    PersonaDto registrarPersona(PersonaDto dto, Usuario operador);

    PersonaDto actualizarPersona(PersonaDto dto, Usuario operador);

    void eliminarPersona(Integer personaId, Usuario operador);
}
