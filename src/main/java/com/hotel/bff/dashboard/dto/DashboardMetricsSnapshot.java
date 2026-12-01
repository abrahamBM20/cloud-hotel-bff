package com.hotel.bff.dashboard.dto;

import java.util.List;

public record DashboardMetricsSnapshot(
        String date,
        String asOf,
        Metrics metrics,
        List<Activity> activities
) {
    public record Metrics(
            int reservationsCreated,
            int cancellations,
            int checkIns,
            int checkOuts,
            int paymentsConfirmed
    ) {
    }

    public record Activity(
            String activityId,
            String type,
            String state,
            String reservationId,
            String paymentId,
            String status,
            String occurredAt
    ) {
    }
}
