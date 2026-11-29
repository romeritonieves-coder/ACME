package com.acme.sica.domain.port.out;

import com.acme.sica.model.Empresa;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida para persistencia y consulta de Empresas del complejo ACME.
 */
public interface EmpresaRepositoryPort {

    Optional<Empresa> findById(Integer id);

    Optional<Empresa> findByNombre(String nombre);

    Optional<Empresa> findByNit(String nit);

    List<Empresa> findAll();

    List<Empresa> findByEstaActivaTrue();

    Empresa save(Empresa empresa);

    void deleteById(Integer id);
}
