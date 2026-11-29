package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.EmpresaUseCase;
import com.acme.sica.infrastructure.config.AppContainer;
import com.acme.sica.model.Empresa;

import java.util.List;

/**
 * Controlador de Empresas: consume exclusivamente {@link EmpresaUseCase}.
 */
public final class EmpresasController {
    private final EmpresaUseCase empresaUseCase;

    public EmpresasController(AppContainer container) {
        this(container.empresaUseCase());
    }

    public EmpresasController(EmpresaUseCase empresaUseCase) {
        this.empresaUseCase = empresaUseCase;
    }

    public EmpresasController(SicaApplicationContext context) {
        this(context.appContainer().empresaUseCase());
    }

    public List<Empresa> listar() {
        return empresaUseCase.listar();
    }

    public Empresa guardar(Empresa empresa) {
        return empresa.getId() == null
                ? empresaUseCase.crear(empresa)
                : empresaUseCase.actualizar(empresa);
    }

    public void eliminar(Integer id) {
        empresaUseCase.eliminar(id);
    }
}
