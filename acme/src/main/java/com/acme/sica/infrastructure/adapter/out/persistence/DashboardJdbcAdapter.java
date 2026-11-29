package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.DashboardRepositoryPort;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.repository.DashboardRepository;

import java.util.List;

/**
 * Adaptador de persistencia JDBC/MySQL para {@link DashboardRepositoryPort}.
 */
public final class DashboardJdbcAdapter implements DashboardRepositoryPort {
    private final DashboardRepository repository;

    public DashboardJdbcAdapter(DashboardRepository repository) {
        this.repository = repository;
    }

    @Override
    public long countPeopleInside() {
        return repository.countPeopleInside();
    }

    @Override
    public long countPendingRequests(String hostName, String companyName, boolean companyScoped) {
        return repository.countPendingRequests(hostName, companyName, companyScoped);
    }

    @Override
    public long countOpenIncidents() {
        return repository.countOpenIncidents();
    }

    @Override
    public long countVisitsToday(Integer userId, Integer companyId, boolean companyScoped) {
        return repository.countVisitsToday(userId, companyId, companyScoped);
    }

    @Override
    public List<DashboardSnapshot.RecentVisit> findRecentVisits(Integer userId, Integer companyId, boolean companyScoped) {
        return repository.findRecentVisits(userId, companyId, companyScoped);
    }

    @Override
    public List<DashboardSnapshot.ChartBarItem> findAccessFlowByPoint(Integer userId, Integer companyId, boolean companyScoped) {
        return repository.findAccessFlowByPoint(userId, companyId, companyScoped);
    }

    @Override
    public List<DashboardSnapshot.DonutSliceItem> findVisitsDistribution(Integer userId, Integer companyId, boolean companyScoped) {
        return repository.findVisitsDistribution(userId, companyId, companyScoped);
    }

    @Override
    public List<DashboardSnapshot.HourlyTrendPoint> findHourlyAccessTrend(Integer userId, Integer companyId, boolean companyScoped) {
        return repository.findHourlyAccessTrend(userId, companyId, companyScoped);
    }
}
