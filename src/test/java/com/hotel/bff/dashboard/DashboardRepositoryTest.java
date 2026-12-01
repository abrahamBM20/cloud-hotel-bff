package com.hotel.bff.dashboard;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DashboardRepositoryTest {

    @Test
    void readsDailyMetricsAndRecentActivitiesDirectlyFromDynamoDb() {
        DynamoDbClient dynamoDbClient = mock(DynamoDbClient.class);
        Instant now = Instant.parse("2026-12-01T02:30:00Z");
        when(dynamoDbClient.getItem(any(GetItemRequest.class))).thenReturn(GetItemResponse.builder()
                .item(Map.of(
                        "reservationsCreated", number("3"),
                        "cancellations", number("1"),
                        "checkIns", number("2"),
                        "checkOuts", number("1"),
                        "paymentsConfirmed", number("4")))
                .build());
        when(dynamoDbClient.query(any(QueryRequest.class))).thenReturn(QueryResponse.builder()
                .items(List.of(Map.of(
                        "activityId", string("reservation:r-1:created"),
                        "type", string("reservation.created"),
                        "state", string("CONFIRMED"),
                        "reservationId", string("r-1"),
                        "status", string("PENDIENTE"),
                        "occurredAt", string("2026-12-01T02:00:00Z"))))
                .build());

        DashboardRepository repository = new DashboardRepository(
                dynamoDbClient,
                "hotel-kpi-dashboard",
                Clock.fixed(now, ZoneOffset.UTC));
        var result = repository.getDashboard();

        assertEquals("2026-11-30", result.date());
        assertEquals(3, result.metrics().reservationsCreated());
        assertEquals(4, result.metrics().paymentsConfirmed());
        assertEquals("r-1", result.activities().get(0).reservationId());

        var getRequest = org.mockito.ArgumentCaptor.forClass(GetItemRequest.class);
        verify(dynamoDbClient).getItem(getRequest.capture());
        assertEquals("hotel-kpi-dashboard", getRequest.getValue().tableName());
        assertEquals("METRICS#2026-11-30", getRequest.getValue().key().get("pk").s());

        var queryRequest = org.mockito.ArgumentCaptor.forClass(QueryRequest.class);
        verify(dynamoDbClient).query(queryRequest.capture());
        assertEquals("ACTIVITY#HOTEL", queryRequest.getValue()
                .expressionAttributeValues().get(":activityPk").s());
        assertEquals(false, queryRequest.getValue().scanIndexForward());
    }

    private static AttributeValue string(String value) {
        return AttributeValue.builder().s(value).build();
    }

    private static AttributeValue number(String value) {
        return AttributeValue.builder().n(value).build();
    }
}
