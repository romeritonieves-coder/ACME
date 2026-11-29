package com.acme.sica.dto;

import java.util.List;

public record DashboardSnapshot(
        Long peopleInside,
        Long pendingRequests,
        Long openIncidents,
        Long visitsToday,
        List<RecentVisit> recentVisits,
        List<ActivityItem> recentActivity,
        List<ChartBarItem> accessFlow,
        List<DonutSliceItem> visitsDistribution,
        List<HourlyTrendPoint> hourlyTrend,
        long complexCapacity) {

    public DashboardSnapshot {
        recentVisits = recentVisits == null ? List.of() : List.copyOf(recentVisits);
        recentActivity = recentActivity == null ? List.of() : List.copyOf(recentActivity);
        accessFlow = accessFlow == null ? List.of() : List.copyOf(accessFlow);
        visitsDistribution = visitsDistribution == null ? List.of() : List.copyOf(visitsDistribution);
        hourlyTrend = hourlyTrend == null ? List.of() : List.copyOf(hourlyTrend);
        complexCapacity = complexCapacity <= 0 ? 120L : complexCapacity;
    }

    public DashboardSnapshot(
            Long peopleInside,
            Long pendingRequests,
            Long openIncidents,
            Long visitsToday,
            List<RecentVisit> recentVisits,
            List<ActivityItem> recentActivity,
            List<ChartBarItem> accessFlow,
            List<DonutSliceItem> visitsDistribution) {
        this(peopleInside, pendingRequests, openIncidents, visitsToday, recentVisits, recentActivity,
                accessFlow, visitsDistribution, List.of(), 120L);
    }

    public DashboardSnapshot(
            Long peopleInside,
            Long pendingRequests,
            Long openIncidents,
            Long visitsToday,
            List<RecentVisit> recentVisits,
            List<ActivityItem> recentActivity) {
        this(peopleInside, pendingRequests, openIncidents, visitsToday, recentVisits, recentActivity,
                List.of(), List.of(), List.of(), 120L);
    }

    public record RecentVisit(String person, String company, String state, String entryTime) {
    }

    public record ActivityItem(String timestamp, String title, String detail, String type) {
    }

    public record ChartBarItem(String label, long count) {
    }

    public record DonutSliceItem(String label, long count) {
    }

    public record HourlyTrendPoint(String slot, long count) {
    }
}
