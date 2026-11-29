package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.CatalogoRepositoryPort;
import com.acme.sica.model.Permiso;
import com.acme.sica.model.PersonaEstadoAcceso;
import com.acme.sica.model.PuntoAcceso;
import com.acme.sica.model.Rol;
import com.acme.sica.model.VisitaEstado;
import com.acme.sica.model.VwPersonasActualmenteDentro;
import com.acme.sica.model.VwSolicitudesPendientes;
import com.acme.sica.repository.PermisoRepository;
import com.acme.sica.repository.PersonaEstadoAccesoRepository;
import com.acme.sica.repository.PuntoAccesoRepository;
import com.acme.sica.repository.RolRepository;
import com.acme.sica.repository.VisitaEstadoRepository;
import com.acme.sica.repository.VwPersonasActualmenteDentroRepository;
import com.acme.sica.repository.VwSolicitudesPendientesRepository;

import java.util.List;
import java.util.Optional;

/**
 * Adaptador de persistencia JDBC/MySQL que consolida catálogos y vistas operativas en {@link CatalogoRepositoryPort}.
 */
public final class CatalogoJdbcAdapter implements CatalogoRepositoryPort {
    private final RolRepository roles;
    private final PermisoRepository permisos;
    private final PuntoAccesoRepository puntosAcceso;
    private final PersonaEstadoAccesoRepository estadosPersona;
    private final VisitaEstadoRepository estadosVisita;
    private final VwPersonasActualmenteDentroRepository personasDentro;
    private final VwSolicitudesPendientesRepository solicitudesPendientes;

    public CatalogoJdbcAdapter(RolRepository roles,
                               PermisoRepository permisos,
                               PuntoAccesoRepository puntosAcceso,
                               PersonaEstadoAccesoRepository estadosPersona,
                               VisitaEstadoRepository estadosVisita,
                               VwPersonasActualmenteDentroRepository personasDentro,
                               VwSolicitudesPendientesRepository solicitudesPendientes) {
        this.roles = roles;
        this.permisos = permisos;
        this.puntosAcceso = puntosAcceso;
        this.estadosPersona = estadosPersona;
        this.estadosVisita = estadosVisita;
        this.personasDentro = personasDentro;
        this.solicitudesPendientes = solicitudesPendientes;
    }

    @Override
    public Optional<Rol> findRolById(Integer id) {
        return roles.findById(id);
    }

    @Override
    public List<Rol> findAllRoles() {
        return roles.findAll();
    }

    @Override
    public List<Permiso> findPermisosByRolId(Integer rolId) {
        return permisos.findPermisosByRolId(rolId);
    }

    @Override
    public boolean rolTienePermiso(Integer rolId, String nombrePermiso) {
        return permisos.rolTienePermiso(rolId, nombrePermiso);
    }

    @Override
    public Optional<PuntoAcceso> findPuntoAccesoById(Integer id) {
        return puntosAcceso.findById(id);
    }

    @Override
    public List<PuntoAcceso> findAllPuntosAcceso() {
        return puntosAcceso.findAll();
    }

    @Override
    public Optional<PersonaEstadoAcceso> findPersonaEstadoByNombre(String nombreEstado) {
        return estadosPersona.findByNombreEstado(nombreEstado);
    }

    @Override
    public Optional<VisitaEstado> findVisitaEstadoByNombre(String nombreEstado) {
        return estadosVisita.findByNombreEstado(nombreEstado);
    }

    @Override
    public List<VwPersonasActualmenteDentro> findPersonasActualmenteDentro() {
        return personasDentro.findAll();
    }

    @Override
    public List<VwSolicitudesPendientes> findSolicitudesPendientesVista() {
        return solicitudesPendientes.findAll();
    }
}
