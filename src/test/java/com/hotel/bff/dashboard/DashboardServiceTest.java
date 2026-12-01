package com.hotel.bff.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.bff.rooms.RoomService;
import com.hotel.bff.rooms.dto.RoomDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DashboardServiceTest {

    @Test
    void loadsProtectedMetricsAndCalculatesOccupancyFromRoomsService() throws Exception {
        LambdaClient lambdaClient = mock(LambdaClient.class);
        RoomService roomService = mock(RoomService.class);
        String dashboardJson = """
                {"date":"2026-06-01","asOf":"2026-06-01T12:00:00Z",
                 "metrics":{"reservationsCreated":3,"cancellations":1,"checkIns":2,
                 "checkOuts":1,"paymentsConfirmed":4},"activities":[]}
                """;
        when(lambdaClient.invoke(any(InvokeRequest.class))).thenReturn(InvokeResponse.builder()
                .statusCode(200)
                .payload(SdkBytes.fromUtf8String("{\"statusCode\":200,\"body\":"
                        + new ObjectMapper().writeValueAsString(dashboardJson) + "}"))
                .build());
        when(roomService.getAll()).thenReturn(List.of(
                new RoomDto("1", "101", "DOUBLE", BigDecimal.TEN, false, null, null),
                new RoomDto("2", "102", "DOUBLE", BigDecimal.TEN, true, null, null)));

        DashboardService service = new DashboardService(
                lambdaClient, roomService, "reservation-query", "private-token");
        var response = service.getDashboard();

        assertEquals(3, response.metrics().reservationsCreated());
        assertEquals(2, response.occupancy().totalRooms());
        assertEquals(1, response.occupancy().occupiedRooms());
        assertEquals(50.0, response.occupancy().occupancyRate());

        ArgumentCaptor<InvokeRequest> request = ArgumentCaptor.forClass(InvokeRequest.class);
        verify(lambdaClient).invoke(request.capture());
        assertEquals("reservation-query", request.getValue().functionName());
        var event = new ObjectMapper().readTree(request.getValue().payload().asUtf8String());
        assertEquals("/admin/dashboard", event.path("path").asText());
        assertEquals("private-token",
                event.path("headers").path("x-internal-query-token").asText());
    }
}
