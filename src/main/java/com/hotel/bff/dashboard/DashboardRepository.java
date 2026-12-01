package com.hotel.bff.dashboard;

import com.hotel.bff.dashboard.dto.DashboardMetricsSnapshot;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Repository
public class DashboardRepository {

    private static final ZoneId HOTEL_TIME_ZONE = ZoneId.of("America/Santiago");
    private static final int ACTIVITY_LIMIT = 20;
    private static final int QUERY_PAGE_SIZE = 100;

    private final DynamoDbClient dynamoDbClient;
    private final String tableName;
    private final Clock clock;

    @Autowired
    public DashboardRepository(
            DynamoDbClient dynamoDbClient,
            @Value("${app.admin-dashboard.table-name:hotel-kpi-dashboard}") String tableName) {
        this(dynamoDbClient, tableName, Clock.systemUTC());
    }

    DashboardRepository(DynamoDbClient dynamoDbClient, String tableName, Clock clock) {
        this.dynamoDbClient = dynamoDbClient;
        this.tableName = tableName;
        this.clock = clock;
    }

    public DashboardMetricsSnapshot getDashboard() {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalStateException("KPI_TABLE_NAME must be configured for the admin dashboard");
        }

        Instant asOf = clock.instant();
        String date = asOf.atZone(HOTEL_TIME_ZONE).toLocalDate().toString();
        Map<String, AttributeValue> metricsItem = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(Map.of(
                        "pk", stringValue("METRICS#" + date),
                        "sk", stringValue("DAILY")))
                .consistentRead(true)
                .build()).item();

        return new DashboardMetricsSnapshot(
                date,
                asOf.toString(),
                new DashboardMetricsSnapshot.Metrics(
                        numberValue(metricsItem, "reservationsCreated"),
                        numberValue(metricsItem, "cancellations"),
                        numberValue(metricsItem, "checkIns"),
                        numberValue(metricsItem, "checkOuts"),
                        numberValue(metricsItem, "paymentsConfirmed")),
                readActivities(asOf));
    }

    private List<DashboardMetricsSnapshot.Activity> readActivities(Instant asOf) {
        List<DashboardMetricsSnapshot.Activity> activities = new ArrayList<>();
        Map<String, AttributeValue> startKey = Map.of();

        while (activities.size() < ACTIVITY_LIMIT) {
            QueryRequest.Builder request = QueryRequest.builder()
                    .tableName(tableName)
                    .keyConditionExpression("pk = :activityPk")
                    .filterExpression("#state = :confirmed OR #ttl > :currentTime")
                    .expressionAttributeNames(Map.of("#state", "state", "#ttl", "ttl"))
                    .expressionAttributeValues(Map.of(
                            ":activityPk", stringValue("ACTIVITY#HOTEL"),
                            ":confirmed", stringValue("CONFIRMED"),
                            ":currentTime", numberValue((long) asOf.getEpochSecond())))
                    .scanIndexForward(false)
                    .limit(QUERY_PAGE_SIZE);
            if (!startKey.isEmpty()) {
                request.exclusiveStartKey(startKey);
            }

            var response = dynamoDbClient.query(request.build());
            for (Map<String, AttributeValue> item : response.items()) {
                activities.add(toActivity(item));
                if (activities.size() == ACTIVITY_LIMIT) {
                    break;
                }
            }

            startKey = response.lastEvaluatedKey();
            if (startKey == null || startKey.isEmpty()) {
                break;
            }
        }
        return List.copyOf(activities);
    }

    private static DashboardMetricsSnapshot.Activity toActivity(Map<String, AttributeValue> item) {
        return new DashboardMetricsSnapshot.Activity(
                stringValue(item, "activityId"),
                stringValue(item, "type"),
                stringValue(item, "state"),
                stringValue(item, "reservationId"),
                stringValue(item, "paymentId"),
                stringValue(item, "status"),
                stringValue(item, "occurredAt"));
    }

    private static int numberValue(Map<String, AttributeValue> item, String key) {
        if (item == null || !item.containsKey(key) || item.get(key).n() == null) {
            return 0;
        }
        return (int) Double.parseDouble(item.get(key).n());
    }

    private static String stringValue(Map<String, AttributeValue> item, String key) {
        AttributeValue value = item.get(key);
        return value == null ? null : value.s();
    }

    private static AttributeValue stringValue(String value) {
        return AttributeValue.builder().s(value).build();
    }

    private static AttributeValue numberValue(long value) {
        return AttributeValue.builder().n(Long.toString(value)).build();
    }
}
