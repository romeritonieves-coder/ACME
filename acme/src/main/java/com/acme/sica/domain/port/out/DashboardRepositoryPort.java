package com.acme.sica.domain.port.out;

import com.acme.sica.dto.DashboardSnapshot;

import java.util.List;

/**
 * Puerto de salida para métricas agregadas y series analíticas del Dashboard ejecutivo.
 */
public interface DashboardRepositoryPort {

    long countPeopleInside();

    long countPendingRequests(String hostName, String companyName, boolean companyScoped);

    long countOpenIncidents();

    long countVisitsToday(Integer userId, Integer companyId, boolean companyScoped);

    List<DashboardSnapshot.RecentVisit> findRecentVisits(Integer userId, Integer companyId, boolean companyScoped);

    List<DashboardSnapshot.ChartBarItem> findAccessFlowByPoint(Integer userId, Integer companyId, boolean companyScoped);

    List<DashboardSnapshot.DonutSliceItem> findVisitsDistribution(Integer userId, Integer companyId, boolean companyScoped);

    List<DashboardSnapshot.HourlyTrendPoint> findHourlyAccessTrend(Integer userId, Integer companyId, boolean companyScoped);
}
