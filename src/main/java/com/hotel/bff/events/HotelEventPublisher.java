package com.hotel.bff.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class HotelEventPublisher {

    private static final long SEND_TIMEOUT_SECONDS = 10;
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public HotelEventPublisher(KafkaTemplate<String, String> kafkaTemplate,
                               @Value("${app.kafka.hotel-events-topic}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    public String publish(String type, String key, Map<String, Object> body) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("eventId", UUID.randomUUID().toString());
        event.put("type", type);
        event.put("occurredAt", Instant.now().toString());
        event.put("body", body);

        try {
            String payload = OBJECT_MAPPER.writeValueAsString(event);
            kafkaTemplate.send(topic, key, payload).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            return (String) event.get("eventId");
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "No se pudo publicar el evento " + type + " en Kafka (" + topic + ")",
                    exception);
        }
    }
}
