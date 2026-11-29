package com.acme.sica.domain.port.in;

import com.acme.sica.model.Empresa;

import java.util.List;

/**
 * Puerto de entrada para administración del directorio de Empresas del complejo ACME.
 */
public interface EmpresaUseCase {

    List<Empresa> listar();

    Empresa crear(Empresa empresa);

    Empresa actualizar(Empresa empresa);

    void eliminar(Integer empresaId);
}
