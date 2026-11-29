package com.acme.sica.controller;

import com.acme.sica.config.SicaApplicationContext;
import com.acme.sica.domain.port.in.DashboardUseCase;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.infrastructure.config.AppContainer;

/**
 * Controlador del Dashboard ejecutivo: consume exclusivamente {@link DashboardUseCase}.
 */
public final class DashboardController {
    private final DashboardUseCase dashboardUseCase;

    public DashboardController(AppContainer container) {
        this(container.dashboardUseCase());
    }

    public DashboardController(DashboardUseCase dashboardUseCase) {
        this.dashboardUseCase = dashboardUseCase;
    }

    public DashboardController(SicaApplicationContext context) {
        this(context.appContainer().dashboardUseCase());
    }

    public DashboardSnapshot load() {
        return dashboardUseCase.load();
    }
}
