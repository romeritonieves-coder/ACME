package com.acme.sica.application.service;

import com.acme.sica.domain.exception.DomainException;
import com.acme.sica.domain.model.CapacidadComplejo;
import com.acme.sica.domain.port.in.DashboardUseCase;
import com.acme.sica.domain.port.out.BitacoraAuditoriaRepositoryPort;
import com.acme.sica.domain.port.out.DashboardRepositoryPort;
import com.acme.sica.domain.port.out.NotificacionRepositoryPort;
import com.acme.sica.domain.port.out.TransactionPort;
import com.acme.sica.dto.DashboardSnapshot;
import com.acme.sica.model.BitacoraAuditoria;
import com.acme.sica.model.Usuario;
import com.acme.sica.security.SessionManager;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Servicio de aplicación hexagonal para métricas ejecutivas y series gráficas del Dashboard.
 * Consume únicamente puertos de salida y valida el aforo mediante CapacidadComplejo.
 */
public final class DashboardApplicationService implements DashboardUseCase {
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final DashboardRepositoryPort dashboardPort;
    private final NotificacionRepositoryPort notificacionPort;
    private final BitacoraAuditoriaRepositoryPort auditoriaPort;
    private final TransactionPort transactionPort;
    private final SessionManager sessions;
    private final CapacidadComplejo capacidadComplejo;

    public DashboardApplicationService(DashboardRepositoryPort dashboardPort,
                                       NotificacionRepositoryPort notificacionPort,
                                       BitacoraAuditoriaRepositoryPort auditoriaPort,
                                       TransactionPort transactionPort,
                                       SessionManager sessions) {
        this(dashboardPort, notificacionPort, auditoriaPort, transactionPort, sessions,
                CapacidadComplejo.porDefecto());
    }

    public DashboardApplicationService(DashboardRepositoryPort dashboardPort,
                                       NotificacionRepositoryPort notificacionPort,
                                       BitacoraAuditoriaRepositoryPort auditoriaPort,
                                       TransactionPort transactionPort,
                                       SessionManager sessions,
                                       CapacidadComplejo capacidadComplejo) {
        this.dashboardPort = dashboardPort;
        this.notificacionPort = notificacionPort;
        this.auditoriaPort = auditoriaPort;
        this.transactionPort = transactionPort;
        this.sessions = sessions;
        this.capacidadComplejo = capacidadComplejo == null ? CapacidadComplejo.porDefecto() : capacidadComplejo;
    }

    @Override
    public DashboardSnapshot load() {
        Usuario user = requireCurrentUser();
        boolean companyScoped = isCompanyUser(user);
        Integer companyId = user.getEmpresa() == null ? null : user.getEmpresa().getId();

        Long peopleInside = sessions.hasPermission("EVACUACION_VER")
                ? Math.max(0L, dashboardPort.countPeopleInside()) : null;
        Long pendingRequests = sessions.hasPermission("ACCESO_APROBAR")
                ? Math.max(0L, dashboardPort.countPendingRequests(user.getNombre(),
                        user.getEmpresa() == null ? null : user.getEmpresa().getNombre(), companyScoped))
                : null;
        Long openIncidents = sessions.hasPermission("INCIDENTES_VER")
                ? Math.max(0L, dashboardPort.countOpenIncidents()) : null;

        boolean canSeeVisits = sessions.hasPermission("ACCESO_CHECKIN")
                || sessions.hasPermission("ACCESO_CHECKOUT")
                || sessions.hasPermission("ACCESO_SOLICITAR")
                || sessions.hasPermission("ACCESO_APROBAR");
        Long visitsToday = canSeeVisits
                ? Math.max(0L, dashboardPort.countVisitsToday(user.getId(), companyId, companyScoped)) : null;
        List<DashboardSnapshot.RecentVisit> recentVisits = canSeeVisits
                ? dashboardPort.findRecentVisits(user.getId(), companyId, companyScoped) : List.of();

        List<DashboardSnapshot.ChartBarItem> accessFlow = dashboardPort.findAccessFlowByPoint(
                user.getId(), companyId, companyScoped);
        List<DashboardSnapshot.DonutSliceItem> visitsDistribution = dashboardPort.findVisitsDistribution(
                user.getId(), companyId, companyScoped);
        List<DashboardSnapshot.HourlyTrendPoint> hourlyTrend = dashboardPort.findHourlyAccessTrend(
                user.getId(), companyId, companyScoped);

        List<DashboardSnapshot.ActivityItem> activity = sessions.hasPermission("AUDITORIA_VER")
                ? loadAuditActivity()
                : loadNotifications(user.getId());

        if (!transactionPort.isConnectionHealthy()) {
            throw new DomainException("No se pudo verificar la conexión activa con la base de datos.");
        }

        return new DashboardSnapshot(
                peopleInside,
                pendingRequests,
                openIncidents,
                visitsToday,
                recentVisits,
                activity,
                accessFlow,
                visitsDistribution,
                hourlyTrend,
                capacidadComplejo.comoLong()
        );
    }

    private List<DashboardSnapshot.ActivityItem> loadAuditActivity() {
        return auditoriaPort.findTop10ByOrderByFechaHoraDesc().stream()
                .map(this::toActivity)
                .toList();
    }

    private List<DashboardSnapshot.ActivityItem> loadNotifications(Integer userId) {
        return notificacionPort.findTop10ByDestinatarioUsuarioIdOrderByFechaCreacionDesc(userId).stream()
                .map(notification -> new DashboardSnapshot.ActivityItem(
                        notification.getFechaCreacion() == null ? ""
                                : notification.getFechaCreacion().format(TIMESTAMP_FORMAT),
                        notification.getTipo(),
                        notification.getMensaje(),
                        notification.getTipo()))
                .toList();
    }

    private DashboardSnapshot.ActivityItem toActivity(BitacoraAuditoria audit) {
        return new DashboardSnapshot.ActivityItem(
                audit.getFechaHora() == null ? "" : audit.getFechaHora().format(TIMESTAMP_FORMAT),
                audit.getAccionRealizada(),
                (audit.getTablaAfectada() == null ? "" : audit.getTablaAfectada())
                        + (audit.getUsuario() == null ? " · Sistema" : " · " + audit.getUsuario().getNombre()),
                audit.getAccionRealizada());
    }

    private Usuario requireCurrentUser() {
        Usuario user = sessions.getCurrentUser();
        if (user == null) {
            throw new SecurityException("Se requiere una sesión activa.");
        }
        return user;
    }

    private static boolean isCompanyUser(Usuario user) {
        return user.getRol() != null
                && "Funcionario de Empresa".equalsIgnoreCase(user.getRol().getNombreRol());
    }
}
