package com.hotel.bff.dashboard.dto;

import java.util.List;

public record AdminDashboardResponse(
        String date,
        String asOf,
        DashboardMetricsSnapshot.Metrics metrics,
        List<DashboardMetricsSnapshot.Activity> activities,
        Occupancy occupancy
) {
    public record Occupancy(
            int totalRooms,
            int occupiedRooms,
            int availableRooms,
            double occupancyRate
    ) {
    }
}
