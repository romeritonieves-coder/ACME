package com.acme.sica.domain.port.in;

import com.acme.sica.dto.DashboardSnapshot;

/**
 * Puerto de entrada para cargar el estado analítico y KPIs en vivo del Dashboard.
 */
public interface DashboardUseCase {

    DashboardSnapshot load();
}
