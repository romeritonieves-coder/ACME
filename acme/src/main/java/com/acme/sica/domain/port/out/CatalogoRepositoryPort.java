package com.acme.sica.domain.port.out;

import com.acme.sica.model.Permiso;
import com.acme.sica.model.PersonaEstadoAcceso;
import com.acme.sica.model.PuntoAcceso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.VisitaEstado;
import com.acme.sica.model.VwPersonasActualmenteDentro;
import com.acme.sica.model.VwSolicitudesPendientes;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para consulta de catálogos operativos (roles, permisos, puntos de acceso,
 * estados de acceso/visita y vistas operativas de evacuación y solicitudes pendientes).
 */
public interface CatalogoRepositoryPort {

    Optional<Rol> findRolById(Integer id);

    List<Rol> findAllRoles();

    List<Permiso> findPermisosByRolId(Integer rolId);

    boolean rolTienePermiso(Integer rolId, String nombrePermiso);

    Optional<PuntoAcceso> findPuntoAccesoById(Integer id);

    List<PuntoAcceso> findAllPuntosAcceso();

    Optional<PersonaEstadoAcceso> findPersonaEstadoByNombre(String nombreEstado);

    Optional<VisitaEstado> findVisitaEstadoByNombre(String nombreEstado);

    List<VwPersonasActualmenteDentro> findPersonasActualmenteDentro();

    List<VwSolicitudesPendientes> findSolicitudesPendientesVista();
}
