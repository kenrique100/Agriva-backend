package com.agriva.dashboard.service;

import com.agriva.dashboard.model.DashboardProductivityResponse;
import com.agriva.dashboard.model.DashboardResponse;
import com.agriva.shared.models.enums.Currency;

import java.io.PrintWriter;
import java.util.UUID;

public interface DashboardService {

    DashboardResponse personalDashboard(UUID userId, UUID farmId, String role, Currency displayCurrency);

    DashboardResponse farmDashboard(UUID farmId, UUID requesterUserId, Currency displayCurrency);

    DashboardProductivityResponse productivity(UUID userId, UUID farmId, String role);

    void exportFarmToCsv(UUID farmId, PrintWriter writer, Currency displayCurrency);

    default DashboardResponse personalDashboard(UUID userId, UUID farmId, String role) {
        return personalDashboard(userId, farmId, role, null);
    }

    default DashboardResponse farmDashboard(UUID farmId, UUID requesterUserId) {
        return farmDashboard(farmId, requesterUserId, null);
    }

    default void exportFarmToCsv(UUID farmId, PrintWriter writer) {
        exportFarmToCsv(farmId, writer, null);
    }
}