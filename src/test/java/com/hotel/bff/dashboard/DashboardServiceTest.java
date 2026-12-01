package com.hotel.bff.dashboard;

import com.hotel.bff.dashboard.dto.DashboardMetricsSnapshot;
import com.hotel.bff.rooms.RoomService;
import com.hotel.bff.rooms.dto.RoomDto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardServiceTest {

    @Test
    void readsMetricsFromRepositoryAndCalculatesOccupancyFromRoomsService() {
        DashboardRepository dashboardRepository = mock(DashboardRepository.class);
        RoomService roomService = mock(RoomService.class);
        when(dashboardRepository.getDashboard()).thenReturn(new DashboardMetricsSnapshot(
                "2026-12-01",
                "2026-12-01T12:00:00Z",
                new DashboardMetricsSnapshot.Metrics(3, 1, 2, 1, 4),
                List.of()));
        when(roomService.getAll()).thenReturn(List.of(
                new RoomDto("1", "101", "DOUBLE", BigDecimal.TEN, false, null, null),
                new RoomDto("2", "102", "DOUBLE", BigDecimal.TEN, true, null, null)));

        DashboardService service = new DashboardService(dashboardRepository, roomService);
        var response = service.getDashboard();

        assertEquals(3, response.metrics().reservationsCreated());
        assertEquals(2, response.occupancy().totalRooms());
        assertEquals(1, response.occupancy().occupiedRooms());
        assertEquals(50.0, response.occupancy().occupancyRate());
    }
}
