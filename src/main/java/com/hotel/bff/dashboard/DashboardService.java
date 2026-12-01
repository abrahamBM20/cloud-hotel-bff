package com.hotel.bff.dashboard;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.bff.dashboard.dto.AdminDashboardResponse;
import com.hotel.bff.dashboard.dto.DashboardMetricsSnapshot;
import com.hotel.bff.rooms.RoomService;
import com.hotel.bff.rooms.dto.RoomDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvocationType;

import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DashboardService.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final LambdaClient lambdaClient;
    private final RoomService roomService;
    private final String queryFunctionName;
    private final String queryToken;

    public DashboardService(LambdaClient lambdaClient,
                            RoomService roomService,
                            @Value("${aws.lambda.reservation-query-function-name:reservation-query}")
                            String queryFunctionName,
                            @Value("${app.admin-dashboard.query-token:}") String queryToken) {
        this.lambdaClient = lambdaClient;
        this.roomService = roomService;
        this.queryFunctionName = queryFunctionName;
        this.queryToken = queryToken;
    }

    public AdminDashboardResponse getDashboard() {
        if (queryToken.isBlank()) {
            throw new IllegalStateException("RESERVATIONS_QUERY_TOKEN must be configured for the admin dashboard");
        }

        DashboardMetricsSnapshot snapshot = loadMetrics();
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

    private DashboardMetricsSnapshot loadMetrics() {
        try {
            byte[] requestPayload = OBJECT_MAPPER.writeValueAsBytes(Map.of(
                    "httpMethod", "GET",
                    "path", "/admin/dashboard",
                    "headers", Map.of("x-internal-query-token", queryToken)));
            InvokeResponse response = lambdaClient.invoke(InvokeRequest.builder()
                    .functionName(queryFunctionName)
                    .invocationType(InvocationType.REQUEST_RESPONSE)
                    .payload(SdkBytes.fromByteArray(requestPayload))
                    .build());

            String payload = response.payload() == null ? "" : response.payload().asUtf8String();
            if (response.functionError() != null) {
                LOGGER.error("Dashboard query Lambda {} failed: {}", queryFunctionName, payload);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "No se pudieron consultar las métricas administrativas");
            }

            var proxyResponse = OBJECT_MAPPER.readTree(payload);
            int statusCode = proxyResponse.path("statusCode").asInt(500);
            if (statusCode != 200) {
                LOGGER.error("Dashboard query Lambda {} returned HTTP {}: {}",
                        queryFunctionName, statusCode, proxyResponse.path("body").asText());
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "No se pudieron consultar las métricas administrativas");
            }

            return OBJECT_MAPPER.readValue(proxyResponse.path("body").asText(), DashboardMetricsSnapshot.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("La respuesta de reservation-query no tiene un formato válido", exception);
        }
    }
}
