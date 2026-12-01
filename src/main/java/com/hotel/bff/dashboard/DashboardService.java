package com.hotel.bff.dashboard;

import com.hotel.bff.dashboard.dto.AdminDashboardResponse;
import com.hotel.bff.dashboard.dto.DashboardMetricsSnapshot;
import com.hotel.bff.rooms.RoomService;
import com.hotel.bff.rooms.dto.RoomDto;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DashboardService {

    private final DashboardRepository dashboardRepository;
    private final RoomService roomService;

    public DashboardService(DashboardRepository dashboardRepository, RoomService roomService) {
        this.dashboardRepository = dashboardRepository;
        this.roomService = roomService;
    }

    public AdminDashboardResponse getDashboard() {
        DashboardMetricsSnapshot snapshot = dashboardRepository.getDashboard();
        List<RoomDto> rooms = roomService.getAll();
        int totalRooms = rooms.size();
        int occupiedRooms = (int) rooms.stream()
                .filter(room -> Boolean.FALSE.equals(room.isAvailable()))
                .count();
        int availableRooms = (int) rooms.stream()
                .filter(room -> Boolean.TRUE.equals(room.isAvailable()))
                .count();
        double occupancyRate = totalRooms == 0 ? 0.0 : occupiedRooms * 100.0 / totalRooms;

        return new AdminDashboardResponse(
                snapshot.date(),
                snapshot.asOf(),
                snapshot.metrics(),
                snapshot.activities(),
                new AdminDashboardResponse.Occupancy(
                        totalRooms,
                        occupiedRooms,
                        availableRooms,
                        Math.round(occupancyRate * 10.0) / 10.0));
    }
}
